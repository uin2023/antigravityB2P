import fs from "node:fs/promises";
import path from "node:path";
import type {
  ChatMessage,
  ContentBlock,
  ContextUsage,
  ConversationModelConfig,
  ConversationSummary,
  EffortLevel,
  TranscriptRawStep,
} from "../../../../protocol/src/index.ts";

const DEFAULT_CONTEXT_WINDOW = 1_000_000;
const EFFORT_SUFFIXES: EffortLevel[] = ["xhigh", "high", "medium", "low", "none"];

/**
 * Splits a full Antigravity model slug (e.g. `claude-opus-5-5-medium` or `gemini-4-neon-high`)
 * into `{ modelId, effort }` matching `groupedModels` family IDs.
 */
export function splitModelSlug(rawModel?: string): ConversationModelConfig | null {
  const trimmed = rawModel?.trim();
  if (!trimmed) return null;
  if (trimmed === "gpt-oss-120b-medium" || trimmed.includes("orchestrator")) {
    return { modelId: trimmed, effort: "medium" };
  }
  for (const suffix of EFFORT_SUFFIXES) {
    if (trimmed.endsWith(`-${suffix}`)) {
      const base = trimmed.slice(0, -(suffix.length + 1));
      if (base) {
        return { modelId: base, effort: suffix };
      }
    }
  }
  return { modelId: trimmed, effort: "medium" };
}

export interface PendingPlanReviewInfo {
  stepIndex: number;
  artifactPath: string;
  planTitle: string;
  summary: string;
  planContent?: string;
}

export interface ParsedTranscriptResult {
  messages: ChatMessage[];
  contextUsage: ContextUsage;
  observedModels: string[];
  rawStepCount: number;
  pendingPlanReview?: PendingPlanReviewInfo;
}

/**
 * Strips Antigravity prompt envelope tags (`<USER_REQUEST>`, `<ADDITIONAL_METADATA>`, `<USER_SETTINGS_CHANGE>`)
 * so mobile renders clean user messages matching the desktop UI.
 */
export function cleanUserInputContent(raw: string): string {
  const userRequestMatch = raw.match(/<USER_REQUEST>\s*([\s\S]*?)\s*<\/USER_REQUEST>/);
  if (userRequestMatch) {
    return userRequestMatch[1].trim();
  }
  return raw
    .replace(/<ADDITIONAL_METADATA>[\s\S]*?<\/ADDITIONAL_METADATA>/g, "")
    .replace(/<USER_SETTINGS_CHANGE>[\s\S]*?<\/USER_SETTINGS_CHANGE>/g, "")
    .trim();
}

function summarizeToolArgs(args?: Record<string, unknown>): string {
  if (!args) return "";
  const entries = Object.entries(args);
  if (entries.length === 0) return "";
  const [firstKey, firstVal] = entries[0];
  const rawStr = typeof firstVal === "string" ? firstVal : JSON.stringify(firstVal);
  const clipped = rawStr.length > 64 ? `${rawStr.slice(0, 61)}...` : rawStr;
  return entries.length === 1 ? `${firstKey}: ${clipped}` : `${firstKey}: ${clipped} (+${entries.length - 1})`;
}

export function parseJsonlLines(text: string): TranscriptRawStep[] {
  const steps: TranscriptRawStep[] = [];
  for (const line of text.split(/\r?\n/)) {
    const trimmed = line.trim();
    if (!trimmed) continue;
    try {
      steps.push(JSON.parse(trimmed) as TranscriptRawStep);
    } catch {
      // Ignore partial/incomplete trailing line during concurrent writes.
    }
  }
  return steps;
}

export function normalizeTranscriptSteps(
  steps: TranscriptRawStep[],
  conversationId: string,
  fullStepsMap?: Map<number, TranscriptRawStep>,
  contextWindowTokens = DEFAULT_CONTEXT_WINDOW,
): ParsedTranscriptResult {
  const hydrated = steps.map((step) => {
    if (step.truncated_fields?.length && fullStepsMap?.has(step.step_index)) {
      return fullStepsMap.get(step.step_index)!;
    }
    return step;
  });

  const messages: ChatMessage[] = [];
  const observedModels = new Set<string>();
  let latestUsage: ContextUsage = {
    usedTokens: 0,
    inputTokens: 0,
    cacheReadTokens: 0,
    outputTokens: 0,
    contextWindowTokens,
    remainingTokens: contextWindowTokens,
    usageRatio: 0,
    source: "unavailable",
  };

  // Track tool output steps (`GENERIC` immediately following `PLANNER_RESPONSE` with `tool_calls`).
  const consumedIndices = new Set<number>();
  let latestPlanReview: PendingPlanReviewInfo | undefined;

  for (let i = 0; i < hydrated.length; i++) {
    if (consumedIndices.has(i)) continue;
    const step = hydrated[i];

    if (step.type === "USER_INPUT") {
      latestPlanReview = undefined;
    }

    if (step.type === "PLANNER_RESPONSE" && Array.isArray(step.tool_calls)) {
      for (const call of step.tool_calls) {
        if ((call.name === "write_file" || call.name === "edit_file") && call.args && typeof call.args === "object") {
          const meta = call.args.ArtifactMetadata as
            | { RequestFeedback?: boolean; UserFacing?: boolean; Summary?: string }
            | undefined;
          const filePath = typeof call.args.Path === "string" ? call.args.Path.trim() : "";
          if (meta?.RequestFeedback === true && filePath) {
            latestPlanReview = {
              stepIndex: step.step_index,
              artifactPath: filePath,
              planTitle: path.basename(filePath),
              summary:
                typeof meta.Summary === "string" && meta.Summary.trim()
                  ? meta.Summary.trim()
                  : `待确认实施计划: ${path.basename(filePath)}`,
              planContent: typeof call.args.Content === "string" ? call.args.Content : undefined,
            };
          }
        }
      }
    }

    if (step.model) {
      observedModels.add(step.model);
    }

    if (
      typeof step.input_tokens === "number" ||
      typeof step.cache_read_tokens === "number" ||
      typeof step.output_tokens === "number"
    ) {
      const inputTokens = step.input_tokens ?? 0;
      const cacheReadTokens = step.cache_read_tokens ?? 0;
      const outputTokens = step.output_tokens ?? 0;
      const usedTokens = inputTokens + cacheReadTokens + outputTokens;
      const remainingTokens = Math.max(0, contextWindowTokens - usedTokens);
      latestUsage = {
        usedTokens,
        inputTokens,
        cacheReadTokens,
        outputTokens,
        contextWindowTokens,
        remainingTokens,
        usageRatio: Math.min(1, usedTokens / Math.max(1, contextWindowTokens)),
        source: "transcript",
      };
    }

    if (step.type === "USER_INPUT") {
      const cleanText = cleanUserInputContent(step.content ?? "");
      if (!cleanText) continue;
      messages.push({
        id: `${conversationId}-step-${step.step_index}`,
        conversationId,
        stepIndex: step.step_index,
        role: "user",
        status: "done",
        createdAt: step.created_at,
        blocks: [
          {
            kind: "markdown",
            id: `${conversationId}-step-${step.step_index}-md`,
            text: cleanText,
          },
        ],
      });
      continue;
    }

    if (step.type === "PLANNER_RESPONSE") {
      const blocks: ContentBlock[] = [];
      const msgStatus =
        step.status === "RUNNING" ? "streaming" : step.status === "ERROR" ? "error" : "done";

      if (step.thinking?.trim()) {
        blocks.push({
          kind: "thinking",
          id: `${conversationId}-step-${step.step_index}-think`,
          text: step.thinking.trim(),
          isStreaming: step.status === "RUNNING",
        });
      }

      if (Array.isArray(step.tool_calls) && step.tool_calls.length > 0) {
        for (let t = 0; t < step.tool_calls.length; t++) {
          const call = step.tool_calls[t];
          // Pair with subsequent GENERIC step if available.
          let output: string | undefined;
          let toolStatus: "running" | "done" | "error" =
            step.status === "RUNNING" ? "running" : "done";

          const candidateIdx = i + 1 + t;
          const candidate = hydrated[candidateIdx];
          if (candidate && candidate.type === "GENERIC" && candidate.source === "MODEL") {
            consumedIndices.add(candidateIdx);
            output = candidate.content;
            if (candidate.status === "RUNNING") toolStatus = "running";
            if (candidate.status === "ERROR") toolStatus = "error";
          }

          blocks.push({
            kind: "tool_call",
            id: `${conversationId}-step-${step.step_index}-tool-${t}`,
            toolName: call.name,
            argsSummary: summarizeToolArgs(call.args),
            argsJson: call.args ? JSON.stringify(call.args, null, 2) : undefined,
            status: toolStatus,
            output,
          });
        }
      }

      if (step.content?.trim()) {
        blocks.push({
          kind: "markdown",
          id: `${conversationId}-step-${step.step_index}-md`,
          text: step.content.trim(),
        });
      }

      if (blocks.length === 0) continue;

      messages.push({
        id: `${conversationId}-step-${step.step_index}`,
        conversationId,
        stepIndex: step.step_index,
        role: "assistant",
        status: msgStatus,
        createdAt: step.created_at,
        modelId: step.model,
        blocks,
        usage:
          typeof step.input_tokens === "number" || typeof step.output_tokens === "number"
            ? {
                inputTokens: step.input_tokens ?? 0,
                cacheReadTokens: step.cache_read_tokens ?? 0,
                outputTokens: step.output_tokens ?? 0,
              }
            : undefined,
      });
    }
  }

  return {
    messages,
    contextUsage: latestUsage,
    observedModels: Array.from(observedModels),
    rawStepCount: hydrated.length,
    pendingPlanReview: latestPlanReview,
  };
}

export async function readConversationTranscript(
  antigravityDataDir: string,
  conversationId: string,
  contextWindowTokens = DEFAULT_CONTEXT_WINDOW,
): Promise<ParsedTranscriptResult> {
  const logsDir = path.join(antigravityDataDir, "brain", conversationId, ".system_generated", "logs");
  const compactPath = path.join(logsDir, "transcript.jsonl");
  const fullPath = path.join(logsDir, "transcript_full.jsonl");

  let compactRaw = "";
  try {
    compactRaw = await fs.readFile(compactPath, "utf8");
  } catch {
    return normalizeTranscriptSteps([], conversationId, undefined, contextWindowTokens);
  }

  const steps = parseJsonlLines(compactRaw);
  const needsFull = steps.some((s) => Array.isArray(s.truncated_fields) && s.truncated_fields.length > 0);
  let fullMap: Map<number, TranscriptRawStep> | undefined;

  if (needsFull) {
    try {
      const fullRaw = await fs.readFile(fullPath, "utf8");
      const fullSteps = parseJsonlLines(fullRaw);
      fullMap = new Map(fullSteps.map((s) => [s.step_index, s]));
    } catch {
      // Fall back to compact steps if transcript_full.jsonl is unavailable.
    }
  }

  const result = normalizeTranscriptSteps(steps, conversationId, fullMap, contextWindowTokens);
  if (result.pendingPlanReview && !result.pendingPlanReview.planContent) {
    try {
      const diskContent = await fs.readFile(result.pendingPlanReview.artifactPath, "utf8");
      result.pendingPlanReview.planContent = diskContent.slice(0, 24000);
    } catch {
      // Plan file might not exist on disk yet or be inaccessible.
    }
  }
  return result;
}

export async function listLocalBrainConversations(
  antigravityDataDir: string,
  limit = 50,
): Promise<ConversationSummary[]> {
  const brainDir = path.join(antigravityDataDir, "brain");
  let entries;
  try {
    entries = await fs.readdir(brainDir, { withFileTypes: true });
  } catch {
    return [];
  }

  const summaries: ConversationSummary[] = [];
  await Promise.all(
    entries.map(async (entry) => {
      if (!entry.isDirectory()) return;
      const convId = entry.name;
      const transcriptPath = path.join(brainDir, convId, ".system_generated", "logs", "transcript.jsonl");
      try {
        const stat = await fs.stat(transcriptPath);
        const fh = await fs.open(transcriptPath, "r");
        let headText = "";
        try {
          const buf = Buffer.alloc(16384);
          const { bytesRead } = await fh.read(buf, 0, buf.length, 0);
          headText = buf.subarray(0, bytesRead).toString("utf8");
        } finally {
          await fh.close();
        }

        let title = `对话 ${convId.slice(0, 8)}`;
        let createTime = stat.birthtime.toISOString();
        for (const line of headText.split(/\r?\n/)) {
          const trimmed = line.trim();
          if (!trimmed) continue;
          try {
            const step = JSON.parse(trimmed) as TranscriptRawStep;
            if (step.created_at && createTime === stat.birthtime.toISOString()) {
              createTime = step.created_at;
            }
            if (step.type === "USER_INPUT" && step.content) {
              const cleaned = cleanUserInputContent(step.content).replace(/\s+/g, " ").trim();
              if (cleaned) {
                title = cleaned.length > 60 ? `${cleaned.slice(0, 57)}...` : cleaned;
                break;
              }
            }
          } catch {
            // Ignore partial line at buffer boundary.
          }
        }

        summaries.push({
          id: convId,
          title,
          summary: title,
          runState: "RUN_STATE_IDLE",
          createTime,
          updateTime: stat.mtime.toISOString(),
          archived: false,
          pinned: false,
          starred: false,
          tags: [],
        });
      } catch {
        // Ignore folders without a transcript.
      }
    }),
  );

  summaries.sort((a, b) => Date.parse(b.updateTime) - Date.parse(a.updateTime));
  return summaries.slice(0, limit);
}

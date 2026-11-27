import type {
  ApprovalDecision,
  ConversationModelConfig,
  ConversationPermissions,
  ConversationRunState,
  ConversationSummary,
  EffortLevel,
  ModelInfo,
  PendingApproval,
  QuotaStatus,
} from "../../../../protocol/src/index.ts";

interface RawAntigravityConversation {
  id: string;
  metadata?: {
    createTime?: string;
    projectId?: string;
    environmentId?: string;
    parentConversationId?: string;
    rootConversationId?: string;
    tags?: string[];
  };
  annotations?: {
    title?: string;
    tags?: string[];
    archived?: boolean;
    pinned?: boolean;
    starred?: boolean;
    conversationGroupId?: string;
  };
  state?: {
    summary?: string;
    runState?: ConversationRunState;
    updateTime?: string;
  };
}

interface RawUserStatusResponse {
  userStatus?: {
    userTier?: {
      id?: string;
      name?: string;
    };
    cascadeModelConfigData?: {
      clientModelConfigs?: Array<{
        label?: string;
        modelId?: string;
        modelOrAlias?: {
          model?: string;
        };
        quotaInfo?: {
          remainingFraction?: number;
          resetTime?: string;
        };
      }>;
      groupedModels?: Record<
        string,
        {
          displayName?: string;
          supportedThinkingLevels?: Array<{
            thinkingSuffix?: string;
            thinkingDisplayName?: string;
          }>;
          defaultThinkingSuffix?: string;
        }
      >;
    };
  };
}

export interface LiveUserStatus {
  models: ModelInfo[];
  modelAliasMap: Map<string, string>;
  defaultModelConfig: ConversationModelConfig;
  quota: QuotaStatus;
}

export interface ConversationServiceClientOptions {
  lsAddress: string;
  csrfToken: string;
}

const VALID_EFFORTS = new Set<string>(["none", "low", "medium", "high", "xhigh"]);

function toEffort(raw?: string): EffortLevel {
  if (raw && VALID_EFFORTS.has(raw)) {
    return raw as EffortLevel;
  }
  return "medium";
}

export class AntigravityConversationClient {
  private lsAddress: string;
  private csrfToken: string;

  constructor(options: ConversationServiceClientOptions) {
    this.lsAddress = options.lsAddress.trim();
    this.csrfToken = options.csrfToken.trim();
  }

  updateConnection(lsAddress: string, csrfToken: string): void {
    this.lsAddress = lsAddress.trim();
    this.csrfToken = csrfToken.trim();
  }

  isConfigured(): boolean {
    return Boolean(this.lsAddress && this.csrfToken);
  }

  private async callConversationService<TResponse>(
    method: string,
    body: Record<string, unknown>,
  ): Promise<TResponse> {
    if (!this.isConfigured()) {
      throw new Error("Antigravity Language Server address or CSRF token is not configured");
    }

    const url = `http://${this.lsAddress}/product.v1.ConversationService/${method}`;
    const response = await fetch(url, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        "Connect-Protocol-Version": "1",
        "x-antigravity-csrf-token": this.csrfToken,
      },
      body: JSON.stringify(body),
      signal: AbortSignal.timeout(8000),
    });

    if (!response.ok) {
      const text = await response.text().catch(() => "");
      throw new Error(`ConversationService/${method} failed (${response.status}): ${text}`);
    }

    return (await response.json()) as TResponse;
  }

  private async callLanguageServer<TResponse>(
    method: string,
    body: Record<string, unknown>,
  ): Promise<TResponse> {
    if (!this.isConfigured()) {
      throw new Error("Antigravity Language Server address or CSRF token is not configured");
    }

    const url = `http://${this.lsAddress}/exa.language_server_pb.LanguageServerService/${method}`;
    const response = await fetch(url, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        "Connect-Protocol-Version": "1",
        "x-codeium-csrf-token": this.csrfToken,
      },
      body: JSON.stringify(body),
      signal: AbortSignal.timeout(10000),
    });

    if (!response.ok) {
      const text = await response.text().catch(() => "");
      throw new Error(`LanguageServerService/${method} failed (${response.status}): ${text}`);
    }

    return (await response.json()) as TResponse;
  }

  async checkConnection(): Promise<boolean> {
    if (!this.isConfigured()) return false;
    try {
      await this.callConversationService("ListConversations", { pageSize: 1, includeArchived: false });
      return true;
    } catch {
      return false;
    }
  }

  async listConversations(pageSize = 50, includeArchived = false): Promise<{
    conversations: ConversationSummary[];
    nextPageToken?: string;
  }> {
    const res = await this.callConversationService<{
      conversations?: RawAntigravityConversation[];
      nextPageToken?: string;
    }>("ListConversations", { pageSize, includeArchived });

    return {
      conversations: (res.conversations ?? []).map((c) => mapRawConversation(c)),
      nextPageToken: res.nextPageToken,
    };
  }

  async getConversation(conversationId: string): Promise<ConversationSummary> {
    const res = await this.callConversationService<
      RawAntigravityConversation | { conversation: RawAntigravityConversation }
    >("GetConversation", { conversationId });
    const raw = "conversation" in res ? res.conversation : res;
    return mapRawConversation(raw);
  }

  async createConversation(params: {
    projectId?: string;
    title?: string;
    model?: string;
    tags?: string[];
    prompt?: string;
  }): Promise<ConversationSummary> {
    const body: Record<string, unknown> = {};
    if (params.projectId) body.projectId = params.projectId;
    if (params.title) body.title = params.title;
    if (params.model) body.model = params.model;
    if (params.tags?.length) body.tags = params.tags;
    if (params.prompt?.trim()) {
      body.prompt = [{ text: params.prompt.trim() }];
    }

    const res = await this.callConversationService<{ conversation: RawAntigravityConversation }>(
      "CreateConversation",
      body,
    );
    return mapRawConversation(res.conversation);
  }

  async updateConversation(
    conversationId: string,
    annotations: {
      title?: string;
      archived?: boolean;
      pinned?: boolean;
      starred?: boolean;
      tags?: string[];
    },
  ): Promise<ConversationSummary> {
    const res = await this.callConversationService<
      RawAntigravityConversation | { conversation: RawAntigravityConversation }
    >("UpdateConversation", { conversationId, annotations });
    const raw = "conversation" in res ? res.conversation : res;
    return mapRawConversation(raw);
  }

  async deleteConversation(conversationId: string): Promise<void> {
    await this.callConversationService("DeleteConversation", { conversationId });
  }

  /**
   * Sends a user message directly into an existing conversation (`cascadeId`)
   * without creating a new conversation.
   */
  async sendUserCascadeMessage(params: {
    conversationId: string;
    text: string;
    modelOrAlias?: string;
  }): Promise<void> {
    const body: Record<string, unknown> = {
      cascadeId: params.conversationId,
      items: [{ text: params.text }],
    };
    if (params.modelOrAlias) {
      body.cascadeConfig = {
        plannerConfig: {
          requestedModel: {
            model: params.modelOrAlias,
          },
        },
      };
    }
    await this.callLanguageServer("SendUserCascadeMessage", body);
  }

  async cancelCascadeInvocation(conversationId: string): Promise<void> {
    await this.callLanguageServer("CancelCascadeInvocation", {
      cascadeId: conversationId,
    });
  }

  async getPendingApprovals(conversationId: string): Promise<PendingApproval[]> {
    interface RawStep {
      type?: string;
      status?: string;
      metadata?: {
        sourceTrajectoryStepInfo?: {
          trajectoryId?: string;
          stepIndex?: number;
        };
      };
      requestedInteraction?: {
        permission?: {
          resource?: { action?: string; target?: string };
          suggestedPersistPattern?: string;
          actionDescription?: string;
        };
        runCommand?: {
          commandLine?: string;
          command?: string;
        };
        askQuestion?: {
          questions?: Array<{
            question?: string;
            options?: Array<{ id?: string; text?: string } | string>;
            isMultiSelect?: boolean;
          }>;
        };
      };
      runCommand?: {
        commandLine?: string;
      };
      generic?: {
        args?: Record<string, unknown>;
      };
      codeAction?: {
        description?: string;
      };
    }

    const res = await this.callLanguageServer<{
      trajectory?: { trajectoryId?: string; steps?: RawStep[] };
    }>("GetCascadeTrajectory", { cascadeId: conversationId });

    const trajectoryId = res.trajectory?.trajectoryId ?? "";
    const steps = res.trajectory?.steps ?? [];
    const approvals: PendingApproval[] = [];

    for (let i = 0; i < steps.length; i++) {
      const step = steps[i];
      if (step.status !== "CORTEX_STEP_STATUS_WAITING") continue;

      const stepInfo = step.metadata?.sourceTrajectoryStepInfo;
      const stepIndex = typeof stepInfo?.stepIndex === "number" ? stepInfo.stepIndex : i;
      const resolvedTrajId = stepInfo?.trajectoryId ?? trajectoryId;
      const reqInt = step.requestedInteraction;

      if (reqInt?.askQuestion?.questions?.length) {
        const questions = reqInt.askQuestion.questions.map((q) => ({
          question: q.question?.trim() || "请选择一项",
          options: (q.options ?? [])
            .map((o) => (typeof o === "string" ? o.trim() : (o.text ?? "").trim()))
            .filter(Boolean),
          isMultiSelect: Boolean(q.isMultiSelect),
        }));
        approvals.push({
          id: `${resolvedTrajId}:${stepIndex}`,
          conversationId,
          trajectoryId: resolvedTrajId,
          stepIndex,
          kind: "ask_question",
          action: "ask_question",
          target: questions.map((q) => q.question).join(" / "),
          description: questions[0]?.question ?? "请选择一项",
          source: "antigravity",
          canRespond: false,
          questions,
        });
      } else if (reqInt?.permission) {
        const perm = reqInt.permission;
        const action = perm.resource?.action ?? "permission";
        const target = perm.resource?.target ?? "";
        const description = perm.actionDescription?.trim() || `${action}: ${target}`.trim();
        approvals.push({
          id: `${resolvedTrajId}:${stepIndex}`,
          conversationId,
          trajectoryId: resolvedTrajId,
          stepIndex,
          kind: "permission",
          action,
          target,
          description,
          suggestedPersistPattern: perm.suggestedPersistPattern,
          source: "antigravity",
          canRespond: false,
        });
      } else if (reqInt?.runCommand || step.type === "CORTEX_STEP_TYPE_RUN_COMMAND") {
        const cmd =
          reqInt?.runCommand?.commandLine ??
          reqInt?.runCommand?.command ??
          step.runCommand?.commandLine ??
          String(step.generic?.args?.CommandLine ?? "");
        approvals.push({
          id: `${resolvedTrajId}:${stepIndex}`,
          conversationId,
          trajectoryId: resolvedTrajId,
          stepIndex,
          kind: "run_command",
          action: "run_command",
          target: cmd,
          description: cmd ? `运行命令: ${cmd}` : "确认执行终端命令",
          source: "antigravity",
          canRespond: false,
        });
      } else {
        const cmdLine = String(step.generic?.args?.CommandLine ?? step.generic?.args?.Path ?? "");
        const desc =
          step.codeAction?.description ??
          (cmdLine ? `待确认操作: ${cmdLine}` : `待确认步骤 (${step.type ?? "action"})`);
        approvals.push({
          id: `${resolvedTrajId}:${stepIndex}`,
          conversationId,
          trajectoryId: resolvedTrajId,
          stepIndex,
          kind: "permission",
          action: step.type ?? "action",
          target: cmdLine,
          description: desc,
          source: "antigravity",
          canRespond: false,
        });
      }
    }

    return approvals;
  }

  async respondToApproval(
    approval: PendingApproval,
    decision: ApprovalDecision,
  ): Promise<void> {
    const allow = decision !== "deny";
    const interaction: Record<string, unknown> = {
      trajectoryId: approval.trajectoryId,
      stepIndex: approval.stepIndex,
    };

    if (approval.kind === "run_command") {
      interaction.runCommand = {
        confirm: allow,
        proposedCommandLine: approval.target,
      };
    } else {
      const scope =
        decision === "allow_always" ? "PERMISSION_SCOPE_GLOBAL" : "PERMISSION_SCOPE_ONCE";
      const permBody: Record<string, unknown> = {
        allow,
        scope,
      };
      if (decision === "allow_always" && approval.suggestedPersistPattern && approval.action) {
        permBody.persistGrants = {
          allow: [`${approval.action}(${approval.suggestedPersistPattern})`],
        };
      }
      interaction.permission = permBody;
    }

    await this.callLanguageServer("HandleCascadeUserInteraction", {
      cascadeId: approval.conversationId,
      interaction,
    });
  }

  async getUserStatus(): Promise<LiveUserStatus> {
    const raw = await this.callLanguageServer<RawUserStatusResponse>("GetUserStatus", {});
    const us = raw.userStatus;
    const grouped = us?.cascadeModelConfigData?.groupedModels ?? {};
    const configs = us?.cascadeModelConfigData?.clientModelConfigs ?? [];

    const modelAliasMap = new Map<string, string>();
    let bestFraction: number | null = null;
    let earliestReset: string | null = null;

    for (const cfg of configs) {
      const alias = cfg.modelOrAlias?.model;
      if (cfg.modelId && alias) {
        modelAliasMap.set(cfg.modelId, alias);
      }
      if (typeof cfg.quotaInfo?.remainingFraction === "number") {
        const pct = cfg.quotaInfo.remainingFraction * 100;
        if (bestFraction === null || pct < bestFraction) {
          bestFraction = pct;
        }
      }
      if (cfg.quotaInfo?.resetTime) {
        if (!earliestReset || Date.parse(cfg.quotaInfo.resetTime) < Date.parse(earliestReset)) {
          earliestReset = cfg.quotaInfo.resetTime;
        }
      }
    }

    const models: ModelInfo[] = Object.entries(grouped).map(([familyId, info]) => {
      const efforts = (info.supportedThinkingLevels ?? [])
        .map((t) => toEffort(t.thinkingSuffix))
        .filter((val, idx, arr) => arr.indexOf(val) === idx);
      return {
        id: familyId,
        displayName: info.displayName ?? familyId,
        provider: "Google Antigravity",
        contextWindowTokens: 1_000_000,
        supportedEfforts: efforts.length ? efforts : ["low", "medium", "high"],
        defaultEffort: toEffort(info.defaultThinkingSuffix),
        available: true,
      };
    });

    // Also include standalone configs (e.g. Orchestrator (Neon/Carbon/Argon), GPT-OSS 120B) not in groupedModels
    const groupedIds = new Set(Object.keys(grouped));
    for (const cfg of configs) {
      const id = cfg.modelId;
      if (!id) continue;
      const belongsToGroup = Array.from(groupedIds).some(
        (gid) => id === gid || id.startsWith(`${gid}-`),
      );
      if (!belongsToGroup && cfg.label && !models.some((m) => m.id === id)) {
        const displayName = cfg.label.startsWith("Orchestrator")
          ? cfg.label.replace("Orchestrator", "编排器")
          : cfg.label;
        models.push({
          id,
          displayName,
          provider: "Google Antigravity",
          contextWindowTokens: 1_000_000,
          supportedEfforts: ["medium"],
          defaultEffort: "medium",
          available: true,
        });
      }
    }

    const defaultModel = models[0];
    const defaultModelConfig: ConversationModelConfig = defaultModel
      ? { modelId: defaultModel.id, effort: defaultModel.defaultEffort }
      : { modelId: "gemini-4-neon", effort: "medium" };

    const refreshInSeconds = earliestReset
      ? Math.max(0, Math.round((Date.parse(earliestReset) - Date.now()) / 1000))
      : null;

    const quota: QuotaStatus = {
      remainingPercent: bestFraction !== null ? Math.round(bestFraction) : null,
      usedTokens: null,
      limitTokens: null,
      resetAt: earliestReset,
      refreshInSeconds,
      planLabel: us?.userTier?.name ?? "Antigravity",
      source: "antigravity",
      updatedAt: new Date().toISOString(),
    };

    return {
      models,
      modelAliasMap,
      defaultModelConfig,
      quota,
    };
  }
}

export function mapRawConversation(
  raw: RawAntigravityConversation,
  extras?: {
    workspaceName?: string;
    workspacePath?: string;
    modelConfig?: ConversationModelConfig;
    permissions?: ConversationPermissions;
  },
): ConversationSummary {
  const title =
    raw.annotations?.title?.trim() ||
    raw.state?.summary?.trim() ||
    `Conversation ${raw.id.slice(0, 8)}`;

  const now = new Date().toISOString();
  return {
    id: raw.id,
    title,
    summary: raw.state?.summary ?? "",
    projectId: raw.metadata?.projectId ?? "outside-of-project",
    workspaceName: extras?.workspaceName,
    workspacePath: extras?.workspacePath,
    runState: raw.state?.runState ?? "RUN_STATE_IDLE",
    createTime: raw.metadata?.createTime ?? now,
    updateTime: raw.state?.updateTime ?? raw.metadata?.createTime ?? now,
    pinned: Boolean(raw.annotations?.pinned),
    starred: Boolean(raw.annotations?.starred),
    archived: Boolean(raw.annotations?.archived),
    tags: raw.annotations?.tags ?? raw.metadata?.tags ?? [],
    modelConfig: extras?.modelConfig,
    permissions: extras?.permissions,
  };
}

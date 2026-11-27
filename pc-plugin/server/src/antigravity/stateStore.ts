import fs from "node:fs/promises";
import path from "node:path";
import type {
  ConversationModelConfig,
  ConversationPermissions,
  EffortLevel,
  ModelInfo,
  QuotaStatus,
  WorkspaceSummary,
} from "../../../../protocol/src/index.ts";

interface PersistedBridgeStore {
  workspaces: WorkspaceSummary[];
  conversationModels: Record<string, ConversationModelConfig>;
  conversationPermissions: Record<string, ConversationPermissions>;
  hookAllowRules: string[];
}

const DEFAULT_PERMISSIONS: ConversationPermissions = {
  toolExecutionPolicy: "request-review",
  sandboxEnabled: true,
  nonWorkspaceFileAccess: "ask",
  internetAccessPolicy: "ask",
  scope: "conversation",
};

const KNOWN_EFFORTS: EffortLevel[] = ["none", "low", "medium", "high"];

function formatModelDisplayName(modelId: string): string {
  return modelId
    .split("-")
    .map((part) => (part.length ? part[0].toUpperCase() + part.slice(1) : part))
    .join(" ");
}

function inferBaseModels(): ModelInfo[] {
  return [
    {
      id: "gemini-4-neon-medium",
      displayName: "Gemini 4 Neon",
      provider: "Google Antigravity",
      contextWindowTokens: 1_000_000,
      supportedEfforts: ["low", "medium", "high"],
      defaultEffort: "medium",
      available: true,
    },
    {
      id: "flash",
      displayName: "Gemini Flash",
      provider: "Google Antigravity",
      contextWindowTokens: 1_000_000,
      supportedEfforts: ["none", "low", "medium", "high"],
      defaultEffort: "medium",
      available: true,
    },
    {
      id: "flash_lite",
      displayName: "Gemini Flash Lite",
      provider: "Google Antigravity",
      contextWindowTokens: 1_000_000,
      supportedEfforts: ["none", "low"],
      defaultEffort: "low",
      available: true,
    },
    {
      id: "pro",
      displayName: "Gemini Pro",
      provider: "Google Antigravity",
      contextWindowTokens: 2_000_000,
      supportedEfforts: ["low", "medium", "high", "xhigh"],
      defaultEffort: "high",
      available: true,
    },
  ];
}

export class BridgeStateStore {
  private readonly storeFilePath: string;
  private readonly antigravityDataDir: string;
  private workspaces = new Map<string, WorkspaceSummary>();
  private conversationModels = new Map<string, ConversationModelConfig>();
  private conversationPermissions = new Map<string, ConversationPermissions>();
  private hookAllowRules = new Set<string>();
  private observedModels = new Set<string>();
  private sessionTokensUsed = 0;
  private sessionStartedAt = new Date().toISOString();

  constructor(stateFilePath: string, antigravityDataDir: string) {
    const dir = path.dirname(stateFilePath);
    this.storeFilePath = path.join(dir, "bridge-store.json");
    this.antigravityDataDir = antigravityDataDir;
  }

  async init(): Promise<void> {
    try {
      const raw = await fs.readFile(this.storeFilePath, "utf8");
      const parsed = JSON.parse(raw) as Partial<PersistedBridgeStore>;
      for (const ws of parsed.workspaces ?? []) {
        this.workspaces.set(ws.rootPath.toLowerCase(), ws);
      }
      for (const [id, cfg] of Object.entries(parsed.conversationModels ?? {})) {
        this.conversationModels.set(id, cfg);
      }
      for (const [id, perm] of Object.entries(parsed.conversationPermissions ?? {})) {
        this.conversationPermissions.set(id, perm);
      }
      for (const rule of parsed.hookAllowRules ?? []) {
        if (typeof rule === "string" && rule.trim()) {
          this.hookAllowRules.add(rule.trim().toLowerCase());
        }
      }
    } catch {
      // Fresh store.
    }
    await this.scanRecentModels();
  }

  private async persist(): Promise<void> {
    await fs.mkdir(path.dirname(this.storeFilePath), { recursive: true });
    const payload: PersistedBridgeStore = {
      workspaces: Array.from(this.workspaces.values()),
      conversationModels: Object.fromEntries(this.conversationModels),
      conversationPermissions: Object.fromEntries(this.conversationPermissions),
      hookAllowRules: Array.from(this.hookAllowRules),
    };
    await fs.writeFile(this.storeFilePath, JSON.stringify(payload, null, 2), "utf8");
  }

  hasHookAllowRule(ruleKey: string): boolean {
    return this.hookAllowRules.has(ruleKey.trim().toLowerCase());
  }

  async addHookAllowRule(ruleKey: string): Promise<void> {
    const norm = ruleKey.trim().toLowerCase();
    if (!norm) return;
    this.hookAllowRules.add(norm);
    await this.persist();
  }

  listHookAllowRules(): string[] {
    return Array.from(this.hookAllowRules);
  }

  async scanRecentModels(): Promise<void> {
    const brainDir = path.join(this.antigravityDataDir, "brain");
    try {
      const dirs = await fs.readdir(brainDir, { withFileTypes: true });
      for (const d of dirs.slice(0, 15)) {
        if (!d.isDirectory()) continue;
        const transcriptPath = path.join(brainDir, d.name, ".system_generated", "logs", "transcript.jsonl");
        try {
          const text = await fs.readFile(transcriptPath, "utf8");
          for (const line of text.split(/\r?\n/)) {
            const match = line.match(/"model"\s*:\s*"([^"]+)"/);
            if (match?.[1]) {
              this.observedModels.add(match[1]);
            }
          }
        } catch {
          // Ignore missing transcript.
        }
      }
    } catch {
      // Ignore if brain dir does not exist yet.
    }
  }

  recordObservedModel(modelId?: string): void {
    if (modelId?.trim()) {
      this.observedModels.add(modelId.trim());
    }
  }

  getModels(): ModelInfo[] {
    const map = new Map<string, ModelInfo>();
    for (const m of inferBaseModels()) {
      map.set(m.id, m);
    }
    for (const id of this.observedModels) {
      if (!map.has(id)) {
        map.set(id, {
          id,
          displayName: formatModelDisplayName(id),
          provider: "Google Antigravity (Observed)",
          contextWindowTokens: 1_000_000,
          supportedEfforts: KNOWN_EFFORTS,
          defaultEffort: "medium",
          available: true,
        });
      }
    }
    return Array.from(map.values());
  }

  getDefaultModelConfig(): ConversationModelConfig {
    return {
      modelId: "gemini-4-neon",
      effort: "medium",
    };
  }

  getConversationModel(conversationId: string): ConversationModelConfig {
    const cfg = this.conversationModels.get(conversationId);
    if (!cfg) return this.getDefaultModelConfig();
    if (cfg.modelId === "gemini-4-neon-medium") {
      return { modelId: "gemini-4-neon", effort: cfg.effort };
    }
    return cfg;
  }

  hasConversationModel(conversationId: string): boolean {
    return this.conversationModels.has(conversationId);
  }

  setConversationModelIfUnset(
    conversationId: string,
    config: ConversationModelConfig,
  ): void {
    if (!this.conversationModels.has(conversationId)) {
      this.conversationModels.set(conversationId, config);
    }
  }

  async setConversationModel(
    conversationId: string,
    config: ConversationModelConfig,
  ): Promise<ConversationModelConfig> {
    this.conversationModels.set(conversationId, config);
    await this.persist();
    return config;
  }

  getConversationPermissions(conversationId: string): ConversationPermissions {
    return this.conversationPermissions.get(conversationId) ?? { ...DEFAULT_PERMISSIONS };
  }

  async setConversationPermissions(
    conversationId: string,
    partial: Partial<ConversationPermissions>,
  ): Promise<ConversationPermissions> {
    const next: ConversationPermissions = {
      ...this.getConversationPermissions(conversationId),
      ...partial,
    };
    this.conversationPermissions.set(conversationId, next);
    await this.persist();
    return next;
  }

  listWorkspaces(): WorkspaceSummary[] {
    return Array.from(this.workspaces.values());
  }

  findWorkspaceByPath(rootPath: string): WorkspaceSummary | undefined {
    const resolved = path.resolve(rootPath).toLowerCase();
    return this.workspaces.get(resolved);
  }

  async upsertWorkspace(rootPath: string, name?: string): Promise<WorkspaceSummary> {
    const resolved = path.resolve(rootPath);
    const key = resolved.toLowerCase();
    const existing = this.workspaces.get(key);
    const ws: WorkspaceSummary = {
      id: existing?.id ?? `ws-${Buffer.from(key).toString("hex").slice(0, 12)}`,
      name: name?.trim() || existing?.name || path.basename(resolved) || resolved,
      rootPath: resolved,
      conversationCount: existing?.conversationCount ?? 0,
      lastActiveAt: new Date().toISOString(),
    };
    this.workspaces.set(key, ws);
    await this.persist();
    return ws;
  }

  recordTokenDelta(tokens: number): void {
    if (tokens > 0) {
      this.sessionTokensUsed += tokens;
    }
  }

  getQuotaStatus(): QuotaStatus {
    return {
      remainingPercent: null,
      usedTokens: this.sessionTokensUsed,
      limitTokens: null,
      resetAt: null,
      refreshInSeconds: null,
      planLabel: "PC Antigravity Session",
      source: "bridge-session",
      updatedAt: new Date().toISOString(),
    };
  }
}

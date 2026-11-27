/**
 * Protocol version shared between the PC Antigravity Bridge Server and Android client.
 */
export const PROTOCOL_VERSION = 1 as const;

/**
 * Theme preference supported by the Android client (system-following + manual toggle).
 */
export type ThemePreference = "system" | "light" | "dark";

/**
 * Payload encoded inside the PC pairing QR code (`bridge2phone://pair?v=1&host=...&port=...&code=...`).
 */
export interface PairingQrPayload {
  v: number;
  host: string;
  port: number;
  code: string;
}

/**
 * Current pairing state exposed by the Bridge Server.
 */
export interface PairingStatus {
  pairedCount: number;
  pairingEnabled: boolean;
  codeExpiresAt?: string;
}

/**
 * Request body sent by Android to exchange a one-time pairing code for a bearer token.
 */
export interface PairRequest {
  code: string;
  deviceName: string;
  platform: "android";
  appVersion?: string;
}

/**
 * Response returned after successful pairing.
 */
export interface PairResponse {
  deviceId: string;
  token: string;
  serverName: string;
  protocolVersion: number;
  capabilities: ServerCapabilities;
}

/**
 * Represents a paired mobile device managed by the PC plugin.
 */
export interface PairedDevice {
  deviceId: string;
  deviceName: string;
  platform: "android";
  pairedAt: string;
  lastSeenAt: string;
  remoteAddress?: string;
  online: boolean;
}

/**
 * Runtime capability flags advertised by the PC Bridge Server so the Android UI
 * only enables controls backed by verified PC capabilities.
 */
export interface ServerCapabilities {
  canListConversations: boolean;
  canCreateConversation: boolean;
  canContinueConversation: boolean;
  canCancelRun: boolean;
  canStreamTranscript: boolean;
  canSwitchModel: boolean;
  canSwitchPermissions: boolean;
  canBrowseFilesystem: boolean;
  hasLiveQuotaRefresh: boolean;
  canRespondApproval: boolean;
}

/**
 * Decision options for responding to an Antigravity pending approval step.
 */
export type ApprovalDecision = "allow_once" | "allow_always" | "deny" | "pass";

export interface ApprovalQuestionItem {
  question: string;
  options: string[];
  isMultiSelect?: boolean;
}

export interface ApprovalQuestionAnswer {
  question: string;
  selectedOptions: string[];
  customText?: string;
}

/**
 * Pending user approval, question, or plan review awaiting response on mobile.
 */
export interface PendingApproval {
  id: string;
  conversationId: string;
  trajectoryId: string;
  stepIndex: number;
  kind: "permission" | "run_command" | "ask_question" | "plan_review" | "generic";
  action: string;
  target: string;
  description: string;
  suggestedPersistPattern?: string;
  source?: "hook" | "antigravity" | "plan";
  canRespond?: boolean;
  questions?: ApprovalQuestionItem[];
  artifactPath?: string;
  planTitle?: string;
  planContent?: string;
}

/**
 * Reasoning effort levels supported across Antigravity models.
 */
export type EffortLevel = "none" | "low" | "medium" | "high" | "xhigh";

/**
 * Model descriptor synced dynamically from the PC Antigravity environment.
 */
export interface ModelInfo {
  id: string;
  displayName: string;
  provider: string;
  contextWindowTokens: number;
  supportedEfforts: EffortLevel[];
  defaultEffort: EffortLevel;
  available: boolean;
}

/**
 * Active model and reasoning effort configuration for a conversation.
 */
export interface ConversationModelConfig {
  modelId: string;
  effort: EffortLevel;
}

/**
 * Tool execution approval policy matching Antigravity desktop settings.
 */
export type ToolExecutionPolicy =
  | "always-proceed"
  | "request-review"
  | "proceed-in-sandbox"
  | "strict";

/**
 * Resource access policy for non-workspace files and internet access.
 */
export type AccessPolicy = "allow" | "ask" | "deny";

/**
 * Per-conversation local permission settings.
 */
export interface ConversationPermissions {
  toolExecutionPolicy: ToolExecutionPolicy;
  sandboxEnabled: boolean;
  nonWorkspaceFileAccess: AccessPolicy;
  internetAccessPolicy: AccessPolicy;
  scope: "conversation" | "project" | "global";
}

/**
 * Context window consumption metrics for a single conversation.
 */
export interface ContextUsage {
  usedTokens: number;
  inputTokens: number;
  cacheReadTokens: number;
  outputTokens: number;
  contextWindowTokens: number;
  remainingTokens: number;
  usageRatio: number;
  source: "transcript" | "estimated" | "unavailable";
}

/**
 * Account-level token quota and refresh countdown status.
 */
export interface QuotaStatus {
  remainingPercent: number | null;
  usedTokens: number | null;
  limitTokens: number | null;
  resetAt: string | null;
  refreshInSeconds: number | null;
  planLabel: string | null;
  source: "antigravity" | "bridge-session" | "unavailable";
  updatedAt: string;
}

/**
 * Workspace/project summary synced from PC Antigravity and local filesystem.
 */
export interface WorkspaceSummary {
  id: string;
  name: string;
  rootPath: string;
  conversationCount: number;
  lastActiveAt?: string;
}

/**
 * Root drive or mount point on the PC filesystem (e.g., C:\, D:\).
 */
export interface FsRootEntry {
  name: string;
  path: string;
  kind: "drive" | "home" | "workspace";
}

/**
 * Directory or file entry returned by the remote file manager API.
 */
export interface FsEntry {
  name: string;
  path: string;
  isDirectory: boolean;
  isHidden: boolean;
  sizeBytes?: number;
  modifiedAt?: string;
  hasChildren?: boolean;
}

/**
 * Breadcrumb segment for the remote file manager path bar.
 */
export interface FsBreadcrumb {
  label: string;
  path: string;
}

/**
 * Directory listing response for the remote file manager.
 */
export interface FsListResponse {
  currentPath: string;
  parentPath: string | null;
  breadcrumbs: FsBreadcrumb[];
  entries: FsEntry[];
}

/**
 * Request to create a new folder in the PC filesystem.
 */
export interface FsMkdirRequest {
  parentPath: string;
  name: string;
}

/**
 * Request to register/create a workspace at a chosen PC path.
 */
export interface CreateWorkspaceRequest {
  rootPath: string;
  name?: string;
  initialPrompt?: string;
  modelConfig?: ConversationModelConfig;
}

/**
 * Conversation run state mirroring `ConversationService.state.runState`.
 */
export type ConversationRunState =
  | "RUN_STATE_IDLE"
  | "RUN_STATE_RUNNING"
  | "RUN_STATE_CANCELLING";

/**
 * Summary metadata for a conversation in the sidebar list or header.
 */
export interface ConversationSummary {
  id: string;
  title: string;
  summary: string;
  projectId: string;
  workspaceName?: string;
  workspacePath?: string;
  runState: ConversationRunState;
  createTime: string;
  updateTime: string;
  pinned: boolean;
  starred: boolean;
  archived: boolean;
  tags: string[];
  modelConfig?: ConversationModelConfig;
  permissions?: ConversationPermissions;
  contextUsage?: ContextUsage;
}

/**
 * Raw step record read from `<appDataDir>/brain/<conversation-id>/.system_generated/logs/transcript.jsonl`.
 */
export interface TranscriptRawStep {
  step_index: number;
  source: "USER_EXPLICIT" | "MODEL" | "SYSTEM" | string;
  type: "USER_INPUT" | "PLANNER_RESPONSE" | "GENERIC" | "SYSTEM_MESSAGE" | string;
  status: "RUNNING" | "DONE" | "ERROR" | string;
  created_at: string;
  model?: string;
  input_tokens?: number;
  cache_read_tokens?: number;
  output_tokens?: number;
  thinking?: string;
  tool_calls?: Array<{
    name: string;
    args?: Record<string, unknown>;
  }>;
  content?: string;
  truncated_fields?: string[];
}

/**
 * Rich content blocks rendered inside a chat message on Android to match PC parity.
 */
export type ContentBlock =
  | {
      kind: "markdown";
      id: string;
      text: string;
    }
  | {
      kind: "thinking";
      id: string;
      text: string;
      isStreaming?: boolean;
      durationMs?: number;
    }
  | {
      kind: "tool_call";
      id: string;
      toolName: string;
      argsSummary: string;
      argsJson?: string;
      status: "running" | "done" | "error";
      output?: string;
    }
  | {
      kind: "artifact";
      id: string;
      title: string;
      path: string;
      summary?: string;
      content?: string;
    }
  | {
      kind: "approval_request";
      id: string;
      actionLabel: string;
      detail: string;
      status: "pending" | "approved" | "rejected";
    };

/**
 * Normalized chat message rendered in the Android chat timeline.
 */
export interface ChatMessage {
  id: string;
  conversationId: string;
  stepIndex: number;
  role: "user" | "assistant" | "system";
  status: "streaming" | "done" | "error";
  createdAt: string;
  modelId?: string;
  blocks: ContentBlock[];
  usage?: {
    inputTokens: number;
    cacheReadTokens: number;
    outputTokens: number;
  };
}

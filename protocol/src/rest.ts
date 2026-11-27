import type {
  ApprovalDecision,
  ChatMessage,
  ContextUsage,
  ConversationModelConfig,
  ConversationPermissions,
  ConversationSummary,
  CreateWorkspaceRequest,
  FsEntry,
  FsListResponse,
  FsMkdirRequest,
  FsRootEntry,
  ModelInfo,
  PairedDevice,
  PairingStatus,
  PairRequest,
  PairResponse,
  PendingApproval,
  QuotaStatus,
  ServerCapabilities,
  WorkspaceSummary,
} from "./types.ts";

/**
 * Canonical REST endpoint paths exposed by the PC Bridge Server.
 */
export const REST_ENDPOINTS = {
  health: "/api/v1/health",
  capabilities: "/api/v1/capabilities",
  pair: "/api/v1/auth/pair",
  devices: "/api/v1/auth/devices",
  deviceById: (deviceId: string) => `/api/v1/auth/devices/${encodeURIComponent(deviceId)}`,
  models: "/api/v1/models",
  quota: "/api/v1/quota",
  workspaces: "/api/v1/workspaces",
  fsRoots: "/api/v1/fs/roots",
  fsList: "/api/v1/fs/list",
  fsMkdir: "/api/v1/fs/mkdir",
  conversations: "/api/v1/conversations",
  conversationById: (id: string) => `/api/v1/conversations/${encodeURIComponent(id)}`,
  conversationMessages: (id: string) => `/api/v1/conversations/${encodeURIComponent(id)}/messages`,
  conversationCancel: (id: string) => `/api/v1/conversations/${encodeURIComponent(id)}/cancel`,
  conversationSettings: (id: string) => `/api/v1/conversations/${encodeURIComponent(id)}/settings`,
  conversationApprovals: (id: string) => `/api/v1/conversations/${encodeURIComponent(id)}/approvals`,
  conversationApprovalById: (id: string, approvalId: string) =>
    `/api/v1/conversations/${encodeURIComponent(id)}/approvals/${encodeURIComponent(approvalId)}`,
} as const;

/**
 * Standard error payload returned by all Bridge Server REST endpoints on 4xx/5xx responses.
 */
export interface ApiErrorResponse {
  code: string;
  message: string;
  details?: Record<string, unknown>;
}

/**
 * GET /api/v1/health
 */
export interface HealthResponse {
  ok: boolean;
  serverName: string;
  version: string;
  protocolVersion: number;
  antigravityConnected: boolean;
  pairing: PairingStatus;
  timestamp: string;
}

/**
 * GET /api/v1/capabilities
 */
export interface CapabilitiesResponse {
  capabilities: ServerCapabilities;
}

/**
 * POST /api/v1/auth/pair
 */
export type PairHttpRequest = PairRequest;
export type PairHttpResponse = PairResponse;

/**
 * GET /api/v1/auth/devices
 */
export interface DevicesListResponse {
  devices: PairedDevice[];
}

/**
 * GET /api/v1/models
 */
export interface ModelsListResponse {
  models: ModelInfo[];
  defaultModelConfig: ConversationModelConfig;
}

/**
 * GET /api/v1/quota
 */
export interface QuotaResponse {
  quota: QuotaStatus;
}

/**
 * GET /api/v1/workspaces
 */
export interface WorkspacesListResponse {
  workspaces: WorkspaceSummary[];
}

/**
 * POST /api/v1/workspaces
 */
export type CreateWorkspaceHttpRequest = CreateWorkspaceRequest;
export interface CreateWorkspaceHttpResponse {
  workspace: WorkspaceSummary;
  conversation?: ConversationSummary;
}

/**
 * GET /api/v1/fs/roots
 */
export interface FsRootsResponse {
  roots: FsRootEntry[];
}

/**
 * GET /api/v1/fs/list?path=...&includeHidden=...
 */
export type FsListHttpResponse = FsListResponse;

/**
 * POST /api/v1/fs/mkdir
 */
export type FsMkdirHttpRequest = FsMkdirRequest;
export interface FsMkdirHttpResponse {
  entry: FsEntry;
}

/**
 * GET /api/v1/conversations
 */
export interface ListConversationsResponse {
  conversations: ConversationSummary[];
  nextPageToken?: string;
}

/**
 * POST /api/v1/conversations
 */
export interface CreateConversationRequest {
  projectId?: string;
  workspacePath?: string;
  title?: string;
  prompt?: string;
  modelConfig?: ConversationModelConfig;
  permissions?: Partial<ConversationPermissions>;
  tags?: string[];
}

export interface CreateConversationResponse {
  conversation: ConversationSummary;
}

/**
 * GET /api/v1/conversations/:id
 */
export interface GetConversationResponse {
  conversation: ConversationSummary;
}

/**
 * PATCH /api/v1/conversations/:id
 */
export interface UpdateConversationRequest {
  title?: string;
  pinned?: boolean;
  starred?: boolean;
  archived?: boolean;
  tags?: string[];
}

export interface UpdateConversationResponse {
  conversation: ConversationSummary;
}

/**
 * DELETE /api/v1/conversations/:id
 */
export interface DeleteConversationResponse {
  deleted: boolean;
  conversationId: string;
}

/**
 * GET /api/v1/conversations/:id/messages
 */
export interface GetMessagesResponse {
  conversationId: string;
  messages: ChatMessage[];
  contextUsage: ContextUsage;
}

/**
 * POST /api/v1/conversations/:id/messages
 */
export interface SendMessageRequest {
  text: string;
  clientMessageId?: string;
  modelConfig?: ConversationModelConfig;
}

export interface SendMessageResponse {
  accepted: boolean;
  conversationId: string;
  stepIndex?: number;
}

/**
 * POST /api/v1/conversations/:id/cancel
 */
export interface CancelRunResponse {
  cancelled: boolean;
  conversationId: string;
}

/**
 * PATCH /api/v1/conversations/:id/settings
 */
export interface UpdateConversationSettingsRequest {
  modelConfig?: ConversationModelConfig;
  permissions?: Partial<ConversationPermissions>;
}

export interface UpdateConversationSettingsResponse {
  conversationId: string;
  modelConfig: ConversationModelConfig;
  permissions: ConversationPermissions;
}

/**
 * GET /api/v1/conversations/:id/approvals
 */
export interface PendingApprovalsResponse {
  conversationId: string;
  approvals: PendingApproval[];
}

/**
 * POST /api/v1/conversations/:id/approvals/:approvalId
 */
export interface RespondApprovalRequest {
  decision: ApprovalDecision;
  answers?: import("./types.ts").ApprovalQuestionAnswer[];
  comment?: string;
}

export interface RespondApprovalResponse {
  resolved: boolean;
  conversationId: string;
  approvalId: string;
}

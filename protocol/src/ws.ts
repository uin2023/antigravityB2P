import type {
  ApprovalDecision,
  ChatMessage,
  ContentBlock,
  ContextUsage,
  ConversationSummary,
  ModelInfo,
  PairedDevice,
  PendingApproval,
  QuotaStatus,
  ServerCapabilities,
  WorkspaceSummary,
} from "./types.ts";

/**
 * WebSocket path exposed by the PC Bridge Server.
 */
export const WS_PATH = "/ws/v1" as const;

/**
 * Messages sent from the Android client to the PC Bridge Server over WebSocket.
 */
export type ClientWsMessage =
  | {
      type: "ping";
      ts: number;
    }
  | {
      type: "subscribe_list";
    }
  | {
      type: "subscribe_conversation";
      conversationId: string;
      afterStepIndex?: number;
    }
  | {
      type: "unsubscribe_conversation";
      conversationId: string;
    }
  | {
      type: "send_message";
      conversationId: string;
      text: string;
      clientMessageId?: string;
    }
  | {
      type: "cancel_run";
      conversationId: string;
    }
  | {
      type: "respond_approval";
      conversationId: string;
      approvalId: string;
      decision: ApprovalDecision;
    };

/**
 * Events pushed from the PC Bridge Server to connected Android clients over WebSocket.
 */
export type ServerWsEvent =
  | {
      type: "pong";
      ts: number;
      serverTime: string;
    }
  | {
      type: "connected";
      deviceId: string;
      serverName: string;
      protocolVersion: number;
      capabilities: ServerCapabilities;
    }
  | {
      type: "conversation_list_updated";
      conversations: ConversationSummary[];
    }
  | {
      type: "conversation_updated";
      conversation: ConversationSummary;
    }
  | {
      type: "conversation_deleted";
      conversationId: string;
    }
  | {
      type: "message_step_upsert";
      conversationId: string;
      message: ChatMessage;
    }
  | {
      type: "message_delta";
      conversationId: string;
      messageId: string;
      blockId: string;
      blockKind: ContentBlock["kind"];
      deltaText: string;
    }
  | {
      type: "context_usage_updated";
      conversationId: string;
      contextUsage: ContextUsage;
    }
  | {
      type: "quota_updated";
      quota: QuotaStatus;
    }
  | {
      type: "models_updated";
      models: ModelInfo[];
    }
  | {
      type: "devices_updated";
      devices: PairedDevice[];
    }
  | {
      type: "workspaces_updated";
      workspaces: WorkspaceSummary[];
    }
  | {
      type: "pending_approvals_updated";
      conversationId: string;
      approvals: PendingApproval[];
    }
  | {
      type: "error";
      code: string;
      message: string;
      conversationId?: string;
    };

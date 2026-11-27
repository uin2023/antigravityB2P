import type { IncomingMessage } from "node:http";
import type { Duplex } from "node:stream";
import { WebSocket, WebSocketServer } from "ws";
import {
  PROTOCOL_VERSION,
  WS_PATH,
  type ApprovalDecision,
  type ClientWsMessage,
  type PairedDevice,
  type ServerCapabilities,
  type ServerWsEvent,
} from "../../../../protocol/src/index.ts";
import type { AuthManager } from "../auth/authManager.ts";

interface ClientSession {
  ws: WebSocket;
  device: PairedDevice;
  subscribedList: boolean;
  subscribedConversations: Set<string>;
}

export interface WsHubHandlers {
  getCapabilities: () => ServerCapabilities;
  onClientSubscribeConversation: (conversationId: string) => void;
  onClientUnsubscribeConversation?: (conversationId: string) => void;
  onClientSendMessage?: (conversationId: string, text: string, clientMessageId?: string) => Promise<void>;
  onClientCancelRun?: (conversationId: string) => Promise<void>;
  onClientRespondApproval?: (
    conversationId: string,
    approvalId: string,
    decision: ApprovalDecision,
  ) => Promise<void>;
  onDevicePresenceChanged?: () => void;
  onListPollTick?: () => Promise<void>;
  onApprovalPollTick?: (subscribedConversationIds: string[]) => Promise<void>;
}

export class WsHub {
  private readonly wss: WebSocketServer;
  private readonly authManager: AuthManager;
  private readonly handlers: WsHubHandlers;
  private clients = new Set<ClientSession>();
  private listPollTimer: NodeJS.Timeout | null = null;
  private approvalPollTimer: NodeJS.Timeout | null = null;

  constructor(authManager: AuthManager, handlers: WsHubHandlers) {
    this.wss = new WebSocketServer({ noServer: true });
    this.authManager = authManager;
    this.handlers = handlers;

    this.wss.on("connection", (ws, req, device: PairedDevice) => {
      const session: ClientSession = {
        ws,
        device,
        subscribedList: false,
        subscribedConversations: new Set(),
      };
      this.clients.add(session);
      this.authManager.touchDevice(device.deviceId, true, req.socket.remoteAddress);

      this.send(ws, {
        type: "connected",
        deviceId: device.deviceId,
        serverName: "Bridge2Phone",
        protocolVersion: PROTOCOL_VERSION,
        capabilities: this.handlers.getCapabilities(),
      });
      this.handlers.onDevicePresenceChanged?.();

      ws.on("message", (raw) => {
        void this.handleMessage(session, raw.toString("utf8"));
      });

      ws.on("close", () => {
        this.clients.delete(session);
        const stillOnline = Array.from(this.clients).some(
          (c) => c.device.deviceId === device.deviceId,
        );
        if (!stillOnline) {
          this.authManager.touchDevice(device.deviceId, false);
        }
        this.handlers.onDevicePresenceChanged?.();
        this.maybeStopListPoller();
        this.maybeStopApprovalPoller();
      });
    });
  }

  handleUpgrade(req: IncomingMessage, socket: Duplex, head: Buffer): void {
    const parsed = new URL(req.url ?? "/", "http://127.0.0.1");
    if (parsed.pathname !== WS_PATH) {
      socket.write("HTTP/1.1 404 Not Found\r\n\r\n");
      socket.destroy();
      return;
    }

    const token =
      parsed.searchParams.get("token") ??
      req.headers.authorization?.replace(/^Bearer\s+/i, "");

    const device = this.authManager.verifyToken(token);
    if (!device) {
      socket.write("HTTP/1.1 401 Unauthorized\r\n\r\n");
      socket.destroy();
      return;
    }

    this.wss.handleUpgrade(req, socket, head, (ws) => {
      this.wss.emit("connection", ws, req, device);
    });
  }

  private async handleMessage(session: ClientSession, raw: string): Promise<void> {
    let msg: ClientWsMessage;
    try {
      msg = JSON.parse(raw) as ClientWsMessage;
    } catch {
      this.send(session.ws, {
        type: "error",
        code: "INVALID_JSON",
        message: "Malformed WebSocket message",
      });
      return;
    }

    switch (msg.type) {
      case "ping":
        this.send(session.ws, {
          type: "pong",
          ts: msg.ts,
          serverTime: new Date().toISOString(),
        });
        break;
      case "subscribe_list":
        session.subscribedList = true;
        this.ensureListPoller();
        break;
      case "subscribe_conversation":
        session.subscribedConversations.add(msg.conversationId);
        this.handlers.onClientSubscribeConversation(msg.conversationId);
        this.ensureApprovalPoller();
        break;
      case "unsubscribe_conversation":
        session.subscribedConversations.delete(msg.conversationId);
        this.handlers.onClientUnsubscribeConversation?.(msg.conversationId);
        this.maybeStopApprovalPoller();
        break;
      case "send_message":
        try {
          await this.handlers.onClientSendMessage?.(
            msg.conversationId,
            msg.text,
            msg.clientMessageId,
          );
        } catch (err) {
          this.send(session.ws, {
            type: "error",
            code: "SEND_FAILED",
            message: err instanceof Error ? err.message : "Failed to send message",
            conversationId: msg.conversationId,
          });
        }
        break;
      case "cancel_run":
        try {
          await this.handlers.onClientCancelRun?.(msg.conversationId);
        } catch (err) {
          this.send(session.ws, {
            type: "error",
            code: "CANCEL_FAILED",
            message: err instanceof Error ? err.message : "Failed to cancel run",
            conversationId: msg.conversationId,
          });
        }
        break;
      case "respond_approval":
        try {
          await this.handlers.onClientRespondApproval?.(
            msg.conversationId,
            msg.approvalId,
            msg.decision,
          );
        } catch (err) {
          this.send(session.ws, {
            type: "error",
            code: "APPROVAL_FAILED",
            message: err instanceof Error ? err.message : "Failed to respond to approval",
            conversationId: msg.conversationId,
          });
        }
        break;
    }
  }

  private ensureListPoller(): void {
    if (this.listPollTimer) return;
    this.listPollTimer = setInterval(() => {
      void this.handlers.onListPollTick?.();
    }, 3000);
  }

  private maybeStopListPoller(): void {
    if (!this.listPollTimer) return;
    const anySubscribed = Array.from(this.clients).some((c) => c.subscribedList);
    if (!anySubscribed) {
      clearInterval(this.listPollTimer);
      this.listPollTimer = null;
    }
  }

  private ensureApprovalPoller(): void {
    if (this.approvalPollTimer) return;
    this.approvalPollTimer = setInterval(() => {
      const ids = new Set<string>();
      for (const client of this.clients) {
        for (const id of client.subscribedConversations) {
          ids.add(id);
        }
      }
      if (ids.size > 0) {
        void this.handlers.onApprovalPollTick?.(Array.from(ids));
      }
    }, 1200);
  }

  private maybeStopApprovalPoller(): void {
    if (!this.approvalPollTimer) return;
    const anyConv = Array.from(this.clients).some((c) => c.subscribedConversations.size > 0);
    if (!anyConv) {
      clearInterval(this.approvalPollTimer);
      this.approvalPollTimer = null;
    }
  }

  broadcastListEvent(event: ServerWsEvent): void {
    for (const client of this.clients) {
      if (client.subscribedList) {
        this.send(client.ws, event);
      }
    }
  }

  broadcastConversationEvent(conversationId: string, event: ServerWsEvent): void {
    for (const client of this.clients) {
      if (client.subscribedConversations.has(conversationId)) {
        this.send(client.ws, event);
      }
    }
  }

  hasOnlineClients(): boolean {
    return this.clients.size > 0;
  }

  broadcastAll(event: ServerWsEvent): void {
    for (const client of this.clients) {
      this.send(client.ws, event);
    }
  }

  disconnectDevice(deviceId: string): void {
    for (const client of Array.from(this.clients)) {
      if (client.device.deviceId === deviceId) {
        client.ws.close(4001, "Device revoked");
        this.clients.delete(client);
      }
    }
    this.maybeStopListPoller();
  }

  private send(ws: WebSocket, event: ServerWsEvent): void {
    if (ws.readyState === WebSocket.OPEN) {
      ws.send(JSON.stringify(event));
    }
  }

  closeAll(): void {
    if (this.listPollTimer) {
      clearInterval(this.listPollTimer);
      this.listPollTimer = null;
    }
    if (this.approvalPollTimer) {
      clearInterval(this.approvalPollTimer);
      this.approvalPollTimer = null;
    }
    for (const client of this.clients) {
      client.ws.close();
    }
    this.clients.clear();
    this.wss.close();
  }
}

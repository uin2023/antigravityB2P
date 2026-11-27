import crypto from "node:crypto";
import fs from "node:fs/promises";
import http, { type IncomingMessage, type ServerResponse } from "node:http";
import path from "node:path";
import { pathToFileURL } from "node:url";
import {
  PROTOCOL_VERSION,
  REST_ENDPOINTS,
  type ApiErrorResponse,
  type ApprovalDecision,
  type ApprovalQuestionAnswer,
  type ApprovalQuestionItem,
  type ConversationModelConfig,
  type ConversationSummary,
  type CreateConversationRequest,
  type CreateWorkspaceHttpRequest,
  type FsMkdirHttpRequest,
  type PairHttpRequest,
  type PendingApproval,
  type RespondApprovalRequest,
  type SendMessageRequest,
  type ServerCapabilities,
  type UpdateConversationRequest,
  type UpdateConversationSettingsRequest,
} from "../../../protocol/src/index.ts";
import {
  AntigravityConversationClient,
  type LiveUserStatus,
} from "./antigravity/conversationClient.ts";
import { BridgeStateStore } from "./antigravity/stateStore.ts";
import {
  listLocalBrainConversations,
  readConversationTranscript,
  splitModelSlug,
} from "./antigravity/transcriptParser.ts";
import { TranscriptWatcher } from "./antigravity/transcriptWatcher.ts";
import { AuthManager } from "./auth/authManager.ts";
import { getLanIpv4Addresses, loadConfig, type BridgeConfig } from "./config.ts";
import { FsService, FsValidationError } from "./fs/fsService.ts";
import { WsHub } from "./ws/wsHub.ts";

function isLoopbackAddress(remoteAddress: string | undefined): boolean {
  if (!remoteAddress) return false;
  return (
    remoteAddress === "127.0.0.1" ||
    remoteAddress === "::1" ||
    remoteAddress === "::ffff:127.0.0.1"
  );
}

function sendJson(res: ServerResponse, status: number, payload: unknown): void {
  const body = JSON.stringify(payload);
  res.writeHead(status, {
    "Content-Type": "application/json; charset=utf-8",
    "Content-Length": Buffer.byteLength(body),
    "Cache-Control": "no-store",
  });
  res.end(body);
}

function sendError(
  res: ServerResponse,
  status: number,
  code: string,
  message: string,
  details?: Record<string, unknown>,
): void {
  const err: ApiErrorResponse = { code, message, details };
  sendJson(res, status, err);
}

async function readJsonBody<T>(req: IncomingMessage): Promise<T> {
  const chunks: Buffer[] = [];
  let total = 0;
  for await (const chunk of req) {
    const buf = Buffer.isBuffer(chunk) ? chunk : Buffer.from(chunk);
    total += buf.length;
    if (total > 2 * 1024 * 1024) {
      throw new Error("Request body too large");
    }
    chunks.push(buf);
  }
  const text = Buffer.concat(chunks).toString("utf8").trim();
  if (!text) return {} as T;
  return JSON.parse(text) as T;
}

export interface BridgeServerInstance {
  server: http.Server;
  config: BridgeConfig;
  authManager: AuthManager;
  stateStore: BridgeStateStore;
  wsHub: WsHub;
  start: () => Promise<{ port: number; lanIps: string[] }>;
  stop: () => Promise<void>;
  getPort: () => number;
}

export async function createBridgeServer(
  configOverrides: Partial<BridgeConfig> = {},
): Promise<BridgeServerInstance> {
  const config = loadConfig(configOverrides);
  const authManager = new AuthManager(config.stateFilePath, config.serverName);
  const stateStore = new BridgeStateStore(config.stateFilePath, config.antigravityDataDir);
  const fsService = new FsService();
  const agyClient = new AntigravityConversationClient({
    lsAddress: config.antigravityLsAddress,
    csrfToken: config.antigravityCsrfToken,
  });

  await authManager.init();
  await stateStore.init();

  let boundPort = config.port;
  let lastListSnapshot = "";
  let cachedUserStatus: { data: LiveUserStatus; fetchedAt: number } | null = null;

  const fetchLiveUserStatus = async (): Promise<LiveUserStatus | null> => {
    if (!agyClient.isConfigured()) return null;
    if (cachedUserStatus && Date.now() - cachedUserStatus.fetchedAt < 5000) {
      return cachedUserStatus.data;
    }
    try {
      const data = await agyClient.getUserStatus();
      cachedUserStatus = { data, fetchedAt: Date.now() };
      return data;
    } catch {
      return cachedUserStatus?.data ?? null;
    }
  };

  const resolveModelAlias = async (modelCfg: ConversationModelConfig): Promise<string | undefined> => {
    const live = await fetchLiveUserStatus();
    if (!live) return undefined;
    return (
      live.modelAliasMap.get(`${modelCfg.modelId}-${modelCfg.effort}`) ??
      live.modelAliasMap.get(modelCfg.modelId)
    );
  };

  const getCapabilities = (): ServerCapabilities => {
    const lsReady = agyClient.isConfigured();
    return {
      canListConversations: lsReady,
      canCreateConversation: lsReady,
      canContinueConversation: lsReady,
      canCancelRun: lsReady,
      canStreamTranscript: true,
      canSwitchModel: true,
      canSwitchPermissions: true,
      canBrowseFilesystem: true,
      hasLiveQuotaRefresh: lsReady,
      canRespondApproval: lsReady,
    };
  };

  let wsHub!: WsHub;
  const approvalSnapshots = new Map<string, string>();
  const latestAgyApprovals = new Map<string, PendingApproval[]>();
  const latestPlanApprovals = new Map<string, PendingApproval | null>();
  const dismissedPlanIds = new Set<string>();
  const pendingHookApprovals = new Map<
    string,
    {
      approval: PendingApproval;
      resolve: (result: {
        decision: ApprovalDecision | "timeout";
        answers?: ApprovalQuestionAnswer[];
        comment?: string;
      }) => void;
      timer: NodeJS.Timeout;
    }
  >();

  const getCombinedApprovals = (conversationId: string): PendingApproval[] => {
    const hookList: PendingApproval[] = [];
    for (const entry of pendingHookApprovals.values()) {
      if (entry.approval.conversationId === conversationId) {
        hookList.push(entry.approval);
      }
    }
    const planItem = latestPlanApprovals.get(conversationId);
    const planList = planItem && !dismissedPlanIds.has(planItem.id) ? [planItem] : [];
    const agyList = latestAgyApprovals.get(conversationId) ?? [];
    const dedupedAgy = agyList.filter(
      (a) => !hookList.some((h) => h.stepIndex === a.stepIndex && h.action === a.action),
    );
    return [...hookList, ...planList, ...dedupedAgy];
  };

  const listAllActiveLocalApprovals = (): PendingApproval[] => {
    const items: PendingApproval[] = [];
    for (const entry of pendingHookApprovals.values()) {
      items.push(entry.approval);
    }
    for (const planItem of latestPlanApprovals.values()) {
      if (planItem && !dismissedPlanIds.has(planItem.id)) {
        items.push(planItem);
      }
    }
    return items;
  };

  const broadcastCombinedApprovals = (
    conversationId: string,
    forceBroadcast = false,
  ): PendingApproval[] => {
    const combined = getCombinedApprovals(conversationId);
    const snap = JSON.stringify(combined);
    if (forceBroadcast || approvalSnapshots.get(conversationId) !== snap) {
      approvalSnapshots.set(conversationId, snap);
      wsHub.broadcastConversationEvent(conversationId, {
        type: "pending_approvals_updated",
        conversationId,
        approvals: combined,
      });
    }
    return combined;
  };

  const syncPlanReviewFromTranscript = async (conversationId: string): Promise<void> => {
    try {
      const parsed = await readConversationTranscript(config.antigravityDataDir, conversationId);
      const review = parsed.pendingPlanReview;
      if (review) {
        const planId = `plan:${conversationId}:${review.stepIndex}`;
        if (!dismissedPlanIds.has(planId)) {
          latestPlanApprovals.set(conversationId, {
            id: planId,
            conversationId,
            trajectoryId: "plan",
            stepIndex: review.stepIndex,
            kind: "plan_review",
            action: "plan_review",
            target: review.artifactPath,
            description: review.summary,
            source: "plan",
            canRespond: true,
            artifactPath: review.artifactPath,
            planTitle: review.planTitle,
            planContent: review.planContent,
          });
          return;
        }
      }
      latestPlanApprovals.set(conversationId, null);
    } catch {
      // Ignore transient transcript read errors.
    }
  };

  const syncApprovals = async (
    conversationId: string,
    forceBroadcast = false,
  ): Promise<PendingApproval[]> => {
    await syncPlanReviewFromTranscript(conversationId);
    if (agyClient.isConfigured()) {
      try {
        const approvals = await agyClient.getPendingApprovals(conversationId);
        latestAgyApprovals.set(conversationId, approvals);
      } catch {
        // Keep last known Antigravity approvals on transient error.
      }
    }
    return broadcastCombinedApprovals(conversationId, forceBroadcast);
  };

  const handleApprovalResponse = async (
    conversationId: string,
    approvalId: string,
    decision: ApprovalDecision,
    answers?: ApprovalQuestionAnswer[],
    comment?: string,
  ): Promise<boolean> => {
    const hookEntry = pendingHookApprovals.get(approvalId);
    if (hookEntry) {
      if (
        decision === "allow_always" &&
        hookEntry.approval.suggestedPersistPattern &&
        hookEntry.approval.action
      ) {
        await stateStore.addHookAllowRule(
          `${hookEntry.approval.action}(${hookEntry.approval.suggestedPersistPattern})`,
        );
      }
      hookEntry.resolve({ decision, answers, comment });
      return true;
    }

    const planApproval = latestPlanApprovals.get(conversationId);
    if (planApproval && planApproval.id === approvalId) {
      dismissedPlanIds.add(approvalId);
      latestPlanApprovals.set(conversationId, null);
      broadcastCombinedApprovals(conversationId, true);

      if (decision === "pass") {
        return true;
      }

      const fileUri = planApproval.artifactPath
        ? pathToFileURL(planApproval.artifactPath).href
        : planApproval.target;
      const trimmedComment = comment?.trim() || "";
      const text =
        decision === "deny"
          ? `Comments on artifact URI: ${fileUri}\n\n${trimmedComment || "请按需求调整方案后再提交确认。"}`
          : `Comments on artifact URI: ${fileUri}\n\nThe user has approved this document.${trimmedComment ? `\n\n${trimmedComment}` : ""}`;
      await sendInConversation(conversationId, text);
      return true;
    }

    let list = latestAgyApprovals.get(conversationId);
    if (!list || !list.some((a) => a.id === approvalId)) {
      await syncApprovals(conversationId);
      list = latestAgyApprovals.get(conversationId) ?? [];
    }
    const target = list.find((a) => a.id === approvalId);
    if (!target) {
      throw new Error(`Pending approval not found: ${approvalId}`);
    }
    if (decision === "pass") {
      return true;
    }
    await agyClient.respondToApproval(target, decision);
    latestAgyApprovals.set(
      conversationId,
      list.filter((a) => a.id !== approvalId),
    );
    broadcastCombinedApprovals(conversationId, true);
    void transcriptWatcher.syncNow(conversationId);
    return true;
  };

  const transcriptWatcher = new TranscriptWatcher(config.antigravityDataDir, {
    onMessageUpsert: (conversationId, message) => {
      stateStore.recordObservedModel(message.modelId);
      const parsedModel = splitModelSlug(message.modelId);
      if (parsedModel) {
        stateStore.setConversationModelIfUnset(conversationId, parsedModel);
      }
      if (message.usage) {
        stateStore.recordTokenDelta(message.usage.outputTokens);
      }
      wsHub.broadcastConversationEvent(conversationId, {
        type: "message_step_upsert",
        conversationId,
        message,
      });
    },
    onContextUsage: (conversationId, contextUsage) => {
      wsHub.broadcastConversationEvent(conversationId, {
        type: "context_usage_updated",
        conversationId,
        contextUsage,
      });
    },
  });

  const enrichConversation = (conv: ConversationSummary): ConversationSummary => {
    const wsTag = conv.tags.find((t) => t.startsWith("workspace:"));
    const tagPath = wsTag ? wsTag.slice("workspace:".length) : undefined;
    const matchedWs = tagPath ? stateStore.findWorkspaceByPath(tagPath) : undefined;
    return {
      ...conv,
      workspacePath: conv.workspacePath ?? matchedWs?.rootPath ?? tagPath,
      workspaceName: conv.workspaceName ?? matchedWs?.name ?? (tagPath ? path.basename(tagPath) : undefined),
      modelConfig: stateStore.getConversationModel(conv.id),
      permissions: stateStore.getConversationPermissions(conv.id),
    };
  };

  const listEnrichedConversations = async (includeArchived = false) => {
    if (agyClient.isConfigured()) {
      try {
        const res = await agyClient.listConversations(50, includeArchived);
        return {
          conversations: res.conversations.map(enrichConversation),
          nextPageToken: res.nextPageToken,
        };
      } catch {
        // Fall through to local brain disk scan if LS is unreachable or restarting.
      }
    }
    const localConvs = await listLocalBrainConversations(config.antigravityDataDir, 50);
    return {
      conversations: localConvs.map(enrichConversation),
      nextPageToken: undefined,
    };
  };

  const sendInConversation = async (
    conversationId: string,
    text: string,
    overrideModelCfg?: ConversationModelConfig,
  ) => {
    const modelCfg = overrideModelCfg ?? stateStore.getConversationModel(conversationId);
    if (overrideModelCfg) {
      await stateStore.setConversationModel(conversationId, overrideModelCfg);
    }
    const modelOrAlias = await resolveModelAlias(modelCfg);
    await agyClient.sendUserCascadeMessage({
      conversationId,
      text: text.trim(),
      modelOrAlias,
    });
    transcriptWatcher.watchConversation(conversationId);
    void transcriptWatcher.syncNow(conversationId);
    try {
      const updated = await agyClient.getConversation(conversationId);
      wsHub.broadcastListEvent({
        type: "conversation_updated",
        conversation: enrichConversation({ ...updated, runState: "RUN_STATE_RUNNING" }),
      });
    } catch {
      // Non-fatal if immediate state fetch fails.
    }
  };

  wsHub = new WsHub(authManager, {
    getCapabilities,
    onClientSubscribeConversation: (conversationId) => {
      transcriptWatcher.watchConversation(conversationId);
      void syncApprovals(conversationId, true);
    },
    onClientUnsubscribeConversation: (conversationId) => {
      transcriptWatcher.unwatchConversation(conversationId);
    },
    onClientSendMessage: async (conversationId, text) => {
      await sendInConversation(conversationId, text);
    },
    onClientCancelRun: async (conversationId) => {
      await agyClient.cancelCascadeInvocation(conversationId);
      try {
        const updated = await agyClient.getConversation(conversationId);
        wsHub.broadcastListEvent({
          type: "conversation_updated",
          conversation: enrichConversation(updated),
        });
      } catch {
        // Ignore transient fetch error.
      }
    },
    onClientRespondApproval: async (conversationId, approvalId, decision) => {
      await handleApprovalResponse(conversationId, approvalId, decision);
    },
    onDevicePresenceChanged: () => {
      wsHub.broadcastAll({
        type: "devices_updated",
        devices: authManager.listDevices(),
      });
    },
    onApprovalPollTick: async (conversationIds) => {
      for (const id of conversationIds) {
        await syncApprovals(id);
      }
    },
    onListPollTick: async () => {
      if (!agyClient.isConfigured()) return;
      try {
        const res = await listEnrichedConversations(false);
        const snap = JSON.stringify(res.conversations);
        if (snap !== lastListSnapshot) {
          lastListSnapshot = snap;
          wsHub.broadcastListEvent({
            type: "conversation_list_updated",
            conversations: res.conversations,
          });
        }
      } catch {
        // Ignore transient LS poll errors.
      }
    },
  });

  const server = http.createServer(async (req, res) => {
    try {
      const url = new URL(req.url ?? "/", `http://${req.headers.host ?? "127.0.0.1"}`);
      const pathname = url.pathname;
      const method = (req.method ?? "GET").toUpperCase();

      // 1. Web Control Panel HTML
      if (method === "GET" && pathname === "/") {
        try {
          const html = await fs.readFile(path.join(config.webUiDir, "index.html"), "utf8");
          res.writeHead(200, { "Content-Type": "text/html; charset=utf-8" });
          res.end(html);
        } catch {
          sendError(res, 404, "WEB_UI_MISSING", "Control panel HTML not found");
        }
        return;
      }

      // 2. Loopback-only Local Panel APIs
      if (pathname.startsWith("/api/local/")) {
        if (!isLoopbackAddress(req.socket.remoteAddress)) {
          sendError(res, 403, "LOOPBACK_ONLY", "Local control panel APIs require loopback access");
          return;
        }

        if (method === "GET" && pathname === "/api/local/panel") {
          const lanIps = getLanIpv4Addresses();
          const preferredHost = url.searchParams.get("host")?.trim() || lanIps[0] || "127.0.0.1";
          const qr = await authManager.buildQrData(preferredHost, boundPort);
          const antigravityConnected = await agyClient.checkConnection();
          sendJson(res, 200, {
            serverName: config.serverName,
            port: boundPort,
            lanIps,
            selectedHost: preferredHost,
            emulatorHost: "10.0.2.2",
            pairingCode: authManager.getCurrentPairingCode(),
            pairingStatus: authManager.getPairingStatus(),
            qrUri: qr.uri,
            qrSvg: qr.svg,
            antigravityConnected,
            devices: authManager.listDevices(),
          });
          return;
        }

        if (method === "POST" && pathname === "/api/local/antigravity-link") {
          const body = await readJsonBody<{ lsAddress?: string; csrfToken?: string }>(req);
          const lsAddress = body.lsAddress?.trim();
          const csrfToken = body.csrfToken?.trim();
          if (!lsAddress || !csrfToken) {
            sendError(res, 400, "INVALID_REQUEST", "lsAddress and csrfToken are required");
            return;
          }
          agyClient.updateConnection(lsAddress, csrfToken);
          cachedUserStatus = null;
          void listEnrichedConversations(false)
            .then((resList) => {
              const snap = JSON.stringify(resList.conversations);
              if (snap !== lastListSnapshot) {
                lastListSnapshot = snap;
                wsHub.broadcastListEvent({
                  type: "conversation_list_updated",
                  conversations: resList.conversations,
                });
              }
            })
            .catch(() => {});
          sendJson(res, 200, { linked: true, lsAddress });
          return;
        }

        if (method === "POST" && pathname === "/api/local/rotate-code") {
          const rotated = authManager.rotatePairingCode();
          sendJson(res, 200, rotated);
          return;
        }

        if (method === "POST" && pathname === "/api/local/hook-approvals") {
          const body = await readJsonBody<{
            conversationId?: string;
            stepIndex?: number;
            kind?: "permission" | "run_command" | "ask_question" | "plan_review" | "generic";
            action?: string;
            target?: string;
            description?: string;
            suggestedPersistPattern?: string;
            questions?: ApprovalQuestionItem[];
            artifactPath?: string;
            planTitle?: string;
            planContent?: string;
            timeoutMs?: number;
          }>(req);
          const conversationId = body.conversationId?.trim();
          const action = body.action?.trim();
          if (!conversationId || !action) {
            sendError(res, 400, "INVALID_REQUEST", "conversationId and action are required");
            return;
          }

          const pattern = body.suggestedPersistPattern?.trim();
          const ruleKey = pattern ? `${action}(${pattern})` : "";
          if (body.kind !== "ask_question" && body.kind !== "plan_review" && ruleKey && stateStore.hasHookAllowRule(ruleKey)) {
            sendJson(res, 200, { status: "decided", decision: "allow_always", cached: true });
            return;
          }

          if (!wsHub.hasOnlineClients()) {
            sendJson(res, 200, { status: "pass", reason: "no_online_phone" });
            return;
          }

          const approvalId = `hook:${crypto.randomUUID()}`;
          const approval: PendingApproval = {
            id: approvalId,
            conversationId,
            trajectoryId: "hook",
            stepIndex: typeof body.stepIndex === "number" ? body.stepIndex : 0,
            kind: body.kind ?? "permission",
            action,
            target: body.target ?? "",
            description: body.description?.trim() || `${action}: ${body.target ?? ""}`.trim(),
            suggestedPersistPattern: pattern || undefined,
            source: "hook",
            canRespond: true,
            questions: body.questions,
            artifactPath: body.artifactPath,
            planTitle: body.planTitle,
            planContent: body.planContent,
          };

          const timeoutMs = Math.max(1000, Math.min(body.timeoutMs ?? 150_000, 170_000));
          const result = await new Promise<{
            decision: ApprovalDecision | "timeout";
            answers?: ApprovalQuestionAnswer[];
            comment?: string;
          }>((resolve) => {
            let settled = false;
            const finish = (outcome: {
              decision: ApprovalDecision | "timeout";
              answers?: ApprovalQuestionAnswer[];
              comment?: string;
            }) => {
              if (settled) return;
              settled = true;
              clearTimeout(timer);
              pendingHookApprovals.delete(approvalId);
              broadcastCombinedApprovals(conversationId, true);
              resolve(outcome);
            };
            const timer = setTimeout(() => finish({ decision: "timeout" }), timeoutMs);
            pendingHookApprovals.set(approvalId, { approval, resolve: finish, timer });
            res.once("close", () => {
              if (!res.writableEnded) finish({ decision: "timeout" });
            });
            broadcastCombinedApprovals(conversationId, true);
          });

          if (res.writableEnded) return;
          if (result.decision === "timeout") {
            sendJson(res, 200, { status: "timeout" });
            return;
          }
          sendJson(res, 200, {
            status: "decided",
            decision: result.decision,
            answers: result.answers,
            comment: result.comment,
          });
          return;
        }

        if (method === "GET" && pathname === "/api/local/approvals") {
          sendJson(res, 200, { approvals: listAllActiveLocalApprovals() });
          return;
        }

        const localApprovalRespondMatch = pathname.match(/^\/api\/local\/approvals\/([^/]+)$/);
        if (method === "POST" && localApprovalRespondMatch) {
          const approvalId = decodeURIComponent(localApprovalRespondMatch[1]);
          const body = await readJsonBody<{
            conversationId?: string;
            decision?: ApprovalDecision;
            answers?: ApprovalQuestionAnswer[];
            comment?: string;
          }>(req);
          if (!body.decision || !["allow_once", "allow_always", "deny", "pass"].includes(body.decision)) {
            sendError(res, 400, "INVALID_REQUEST", "decision must be allow_once, allow_always, deny, or pass");
            return;
          }
          let resolvedConvId = body.conversationId?.trim();
          if (!resolvedConvId) {
            resolvedConvId = pendingHookApprovals.get(approvalId)?.approval.conversationId;
          }
          if (!resolvedConvId) {
            for (const [cid, planItem] of latestPlanApprovals.entries()) {
              if (planItem && planItem.id === approvalId) {
                resolvedConvId = cid;
                break;
              }
            }
          }
          if (!resolvedConvId) {
            sendError(res, 404, "APPROVAL_NOT_FOUND", `Pending approval not found: ${approvalId}`);
            return;
          }
          await handleApprovalResponse(
            resolvedConvId,
            approvalId,
            body.decision,
            body.answers,
            body.comment,
          );
          sendJson(res, 200, { resolved: true, conversationId: resolvedConvId, approvalId });
          return;
        }

        const localDeviceMatch = pathname.match(/^\/api\/local\/devices\/([^/]+)$/);
        if (method === "DELETE" && localDeviceMatch) {
          const deviceId = decodeURIComponent(localDeviceMatch[1]);
          const revoked = await authManager.revokeDevice(deviceId);
          if (revoked) {
            wsHub.disconnectDevice(deviceId);
            wsHub.broadcastAll({ type: "devices_updated", devices: authManager.listDevices() });
          }
          sendJson(res, 200, { revoked, deviceId });
          return;
        }

        sendError(res, 404, "NOT_FOUND", "Unknown local endpoint");
        return;
      }

      // 3. Public v1 Endpoints (health & pairing)
      if (method === "GET" && pathname === REST_ENDPOINTS.health) {
        const antigravityConnected = await agyClient.checkConnection();
        sendJson(res, 200, {
          ok: true,
          serverName: config.serverName,
          version: "0.1.0",
          protocolVersion: PROTOCOL_VERSION,
          antigravityConnected,
          pairing: authManager.getPairingStatus(),
          timestamp: new Date().toISOString(),
        });
        return;
      }

      if (method === "POST" && pathname === REST_ENDPOINTS.pair) {
        const body = await readJsonBody<PairHttpRequest>(req);
        const result = await authManager.pair(
          body,
          req.socket.remoteAddress,
          getCapabilities(),
        );
        if (!result) {
          sendError(res, 401, "INVALID_PAIRING_CODE", "Pairing code is invalid or expired");
          return;
        }
        wsHub.broadcastAll({ type: "devices_updated", devices: authManager.listDevices() });
        sendJson(res, 200, result);
        return;
      }

      // 4. Bearer Auth Middleware for all remaining /api/v1/* endpoints
      const authHeader = req.headers.authorization;
      const token = authHeader?.startsWith("Bearer ") ? authHeader.slice(7) : undefined;
      const callerDevice = authManager.verifyToken(token);
      if (!callerDevice) {
        sendError(res, 401, "UNAUTHORIZED", "Valid Bearer token is required");
        return;
      }

      if (method === "GET" && pathname === REST_ENDPOINTS.capabilities) {
        sendJson(res, 200, { capabilities: getCapabilities() });
        return;
      }

      if (method === "GET" && pathname === REST_ENDPOINTS.devices) {
        sendJson(res, 200, { devices: authManager.listDevices() });
        return;
      }

      const deviceMatch = pathname.match(/^\/api\/v1\/auth\/devices\/([^/]+)$/);
      if (method === "DELETE" && deviceMatch) {
        const deviceId = decodeURIComponent(deviceMatch[1]);
        const revoked = await authManager.revokeDevice(deviceId);
        if (!revoked) {
          sendError(res, 404, "DEVICE_NOT_FOUND", "Device not found");
          return;
        }
        wsHub.disconnectDevice(deviceId);
        wsHub.broadcastAll({ type: "devices_updated", devices: authManager.listDevices() });
        sendJson(res, 200, { revoked: true, deviceId });
        return;
      }

      if (method === "GET" && pathname === REST_ENDPOINTS.models) {
        const live = await fetchLiveUserStatus();
        sendJson(res, 200, {
          models: live?.models.length ? live.models : stateStore.getModels(),
          defaultModelConfig: live?.defaultModelConfig ?? stateStore.getDefaultModelConfig(),
        });
        return;
      }

      if (method === "GET" && pathname === REST_ENDPOINTS.quota) {
        const live = await fetchLiveUserStatus();
        if (live) {
          const refreshInSeconds = live.quota.resetAt
            ? Math.max(0, Math.round((Date.parse(live.quota.resetAt) - Date.now()) / 1000))
            : live.quota.refreshInSeconds;
          sendJson(res, 200, {
            quota: {
              ...live.quota,
              refreshInSeconds,
              updatedAt: new Date().toISOString(),
            },
          });
          return;
        }
        sendJson(res, 200, { quota: stateStore.getQuotaStatus() });
        return;
      }

      if (method === "GET" && pathname === REST_ENDPOINTS.workspaces) {
        sendJson(res, 200, { workspaces: stateStore.listWorkspaces() });
        return;
      }

      if (method === "POST" && pathname === REST_ENDPOINTS.workspaces) {
        const body = await readJsonBody<CreateWorkspaceHttpRequest>(req);
        if (!body.rootPath?.trim()) {
          sendError(res, 400, "INVALID_REQUEST", "rootPath is required");
          return;
        }
        const workspace = await stateStore.upsertWorkspace(body.rootPath, body.name);
        let conversation: ConversationSummary | undefined;
        if (agyClient.isConfigured() && body.initialPrompt?.trim()) {
          const modelSlug = body.modelConfig
            ? (await resolveModelAlias(body.modelConfig)) ?? `${body.modelConfig.modelId}-${body.modelConfig.effort}`
            : undefined;
          const created = await agyClient.createConversation({
            title: body.name ? `${body.name}` : path.basename(workspace.rootPath),
            model: modelSlug,
            prompt: body.initialPrompt,
            tags: [`workspace:${workspace.rootPath}`, "bridge2phone"],
          });
          conversation = enrichConversation(created);
          wsHub.broadcastListEvent({ type: "conversation_updated", conversation });
        }
        wsHub.broadcastAll({ type: "workspaces_updated", workspaces: stateStore.listWorkspaces() });
        sendJson(res, 201, { workspace, conversation });
        return;
      }

      // 5. Remote File Manager APIs
      if (method === "GET" && pathname === REST_ENDPOINTS.fsRoots) {
        const roots = await fsService.getRoots(stateStore.listWorkspaces());
        sendJson(res, 200, { roots });
        return;
      }

      if (method === "GET" && pathname === REST_ENDPOINTS.fsList) {
        const targetPath = url.searchParams.get("path") ?? "";
        const includeHidden = url.searchParams.get("includeHidden") === "true";
        const listing = await fsService.listDirectory(targetPath, includeHidden);
        sendJson(res, 200, listing);
        return;
      }

      if (method === "POST" && pathname === REST_ENDPOINTS.fsMkdir) {
        const body = await readJsonBody<FsMkdirHttpRequest>(req);
        if (!body.parentPath || !body.name) {
          sendError(res, 400, "INVALID_REQUEST", "parentPath and name are required");
          return;
        }
        const entry = await fsService.mkdir(body.parentPath, body.name);
        sendJson(res, 201, { entry });
        return;
      }

      // 6. Conversations APIs
      if (method === "GET" && pathname === REST_ENDPOINTS.conversations) {
        const includeArchived = url.searchParams.get("includeArchived") === "true";
        const result = await listEnrichedConversations(includeArchived);
        sendJson(res, 200, result);
        return;
      }

      if (method === "POST" && pathname === REST_ENDPOINTS.conversations) {
        const body = await readJsonBody<CreateConversationRequest>(req);
        if (!agyClient.isConfigured()) {
          sendError(res, 503, "ANTIGRAVITY_UNAVAILABLE", "Antigravity Language Server not connected");
          return;
        }
        const tags = [...(body.tags ?? [])];
        if (body.workspacePath?.trim()) {
          const wsTag = `workspace:${path.resolve(body.workspacePath.trim())}`;
          if (!tags.includes(wsTag)) tags.push(wsTag);
        }
        const modelSlug = body.modelConfig
          ? (await resolveModelAlias(body.modelConfig)) ?? `${body.modelConfig.modelId}-${body.modelConfig.effort}`
          : undefined;
        const created = await agyClient.createConversation({
          projectId: body.projectId,
          title: body.title,
          model: modelSlug,
          tags,
          prompt: body.prompt,
        });
        if (body.modelConfig) {
          await stateStore.setConversationModel(created.id, body.modelConfig);
        }
        if (body.permissions) {
          await stateStore.setConversationPermissions(created.id, body.permissions);
        }
        const enriched = enrichConversation(created);
        wsHub.broadcastListEvent({ type: "conversation_updated", conversation: enriched });
        sendJson(res, 201, { conversation: enriched });
        return;
      }

      const convSettingsMatch = pathname.match(/^\/api\/v1\/conversations\/([^/]+)\/settings$/);
      if (method === "PATCH" && convSettingsMatch) {
        const id = decodeURIComponent(convSettingsMatch[1]);
        const body = await readJsonBody<UpdateConversationSettingsRequest>(req);
        const modelConfig = body.modelConfig
          ? await stateStore.setConversationModel(id, body.modelConfig)
          : stateStore.getConversationModel(id);
        const permissions = body.permissions
          ? await stateStore.setConversationPermissions(id, body.permissions)
          : stateStore.getConversationPermissions(id);
        if (agyClient.isConfigured()) {
          try {
            const conv = await agyClient.getConversation(id);
            wsHub.broadcastListEvent({
              type: "conversation_updated",
              conversation: enrichConversation(conv),
            });
          } catch {
            // Non-fatal if conversation metadata is unavailable.
          }
        }
        sendJson(res, 200, { conversationId: id, modelConfig, permissions });
        return;
      }

      const convMessagesMatch = pathname.match(/^\/api\/v1\/conversations\/([^/]+)\/messages$/);
      if (convMessagesMatch) {
        const id = decodeURIComponent(convMessagesMatch[1]);
        if (method === "GET") {
          const modelCfg = stateStore.getConversationModel(id);
          const live = await fetchLiveUserStatus();
          const modelList = live?.models.length ? live.models : stateStore.getModels();
          const modelInfo = modelList.find((m) => m.id === modelCfg.modelId);
          const parsed = await readConversationTranscript(
            config.antigravityDataDir,
            id,
            modelInfo?.contextWindowTokens,
          );
          for (const modelId of parsed.observedModels) {
            stateStore.recordObservedModel(modelId);
          }
          const latestModel = parsed.observedModels[parsed.observedModels.length - 1];
          const parsedLatestModel = splitModelSlug(latestModel);
          if (parsedLatestModel && !stateStore.hasConversationModel(id)) {
            stateStore.setConversationModelIfUnset(id, parsedLatestModel);
          }
          sendJson(res, 200, {
            conversationId: id,
            messages: parsed.messages,
            contextUsage: parsed.contextUsage,
          });
          return;
        }
        if (method === "POST") {
          const body = await readJsonBody<SendMessageRequest>(req);
          if (!body.text?.trim()) {
            sendError(res, 400, "INVALID_REQUEST", "text is required");
            return;
          }
          if (!agyClient.isConfigured()) {
            sendError(res, 503, "ANTIGRAVITY_UNAVAILABLE", "Antigravity Language Server not connected");
            return;
          }
          await sendInConversation(id, body.text.trim(), body.modelConfig);
          sendJson(res, 202, { accepted: true, conversationId: id });
          return;
        }
      }

      const convApprovalRespondMatch = pathname.match(
        /^\/api\/v1\/conversations\/([^/]+)\/approvals\/([^/]+)$/,
      );
      if (method === "POST" && convApprovalRespondMatch) {
        const id = decodeURIComponent(convApprovalRespondMatch[1]);
        const approvalId = decodeURIComponent(convApprovalRespondMatch[2]);
        const body = await readJsonBody<RespondApprovalRequest>(req);
        if (!body.decision || !["allow_once", "allow_always", "deny", "pass"].includes(body.decision)) {
          sendError(res, 400, "INVALID_REQUEST", "decision must be allow_once, allow_always, deny, or pass");
          return;
        }
        if (!agyClient.isConfigured() && !pendingHookApprovals.has(approvalId)) {
          sendError(res, 503, "ANTIGRAVITY_UNAVAILABLE", "Antigravity Language Server not connected");
          return;
        }
        await handleApprovalResponse(id, approvalId, body.decision, body.answers, body.comment);
        sendJson(res, 200, { resolved: true, conversationId: id, approvalId });
        return;
      }

      const convApprovalsMatch = pathname.match(/^\/api\/v1\/conversations\/([^/]+)\/approvals$/);
      if (method === "GET" && convApprovalsMatch) {
        const id = decodeURIComponent(convApprovalsMatch[1]);
        const approvals = await syncApprovals(id);
        sendJson(res, 200, { conversationId: id, approvals });
        return;
      }

      const convCancelMatch = pathname.match(/^\/api\/v1\/conversations\/([^/]+)\/cancel$/);
      if (method === "POST" && convCancelMatch) {
        const id = decodeURIComponent(convCancelMatch[1]);
        if (agyClient.isConfigured()) {
          await agyClient.cancelCascadeInvocation(id);
          try {
            const updated = await agyClient.getConversation(id);
            wsHub.broadcastListEvent({
              type: "conversation_updated",
              conversation: enrichConversation(updated),
            });
          } catch {
            // Ignore transient fetch error.
          }
        }
        sendJson(res, 200, { cancelled: true, conversationId: id });
        return;
      }

      const convByIdMatch = pathname.match(/^\/api\/v1\/conversations\/([^/]+)$/);
      if (convByIdMatch) {
        const id = decodeURIComponent(convByIdMatch[1]);
        if (!agyClient.isConfigured()) {
          sendError(res, 503, "ANTIGRAVITY_UNAVAILABLE", "Antigravity Language Server not connected");
          return;
        }
        if (method === "GET") {
          const conv = await agyClient.getConversation(id);
          sendJson(res, 200, { conversation: enrichConversation(conv) });
          return;
        }
        if (method === "PATCH") {
          const body = await readJsonBody<UpdateConversationRequest>(req);
          const updated = await agyClient.updateConversation(id, body);
          const enriched = enrichConversation(updated);
          wsHub.broadcastListEvent({ type: "conversation_updated", conversation: enriched });
          sendJson(res, 200, { conversation: enriched });
          return;
        }
        if (method === "DELETE") {
          await agyClient.deleteConversation(id);
          transcriptWatcher.unwatchConversation(id, true);
          wsHub.broadcastListEvent({ type: "conversation_deleted", conversationId: id });
          sendJson(res, 200, { deleted: true, conversationId: id });
          return;
        }
      }

      sendError(res, 404, "NOT_FOUND", `Route not found: ${method} ${pathname}`);
    } catch (err) {
      if (err instanceof FsValidationError) {
        sendError(res, 400, "INVALID_REQUEST", err.message);
        return;
      }
      const message = err instanceof Error ? err.message : "Internal server error";
      sendError(res, 500, "INTERNAL_ERROR", message);
    }
  });

  server.on("upgrade", (req, socket, head) => {
    wsHub.handleUpgrade(req, socket, head);
  });

  return {
    server,
    config,
    authManager,
    stateStore,
    wsHub,
    getPort: () => boundPort,
    start: async () => {
      await new Promise<void>((resolve, reject) => {
        server.once("error", reject);
        server.listen(config.port, config.host, () => {
          server.off("error", reject);
          const addr = server.address();
          if (addr && typeof addr === "object") {
            boundPort = addr.port;
          }
          resolve();
        });
      });
      return {
        port: boundPort,
        lanIps: getLanIpv4Addresses(),
      };
    },
    stop: async () => {
      for (const entry of Array.from(pendingHookApprovals.values())) {
        entry.resolve({ decision: "timeout" });
      }
      pendingHookApprovals.clear();
      transcriptWatcher.stopAll();
      wsHub.closeAll();
      await new Promise<void>((resolve) => {
        server.close(() => resolve());
      });
    },
  };
}

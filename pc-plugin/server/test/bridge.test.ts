import assert from "node:assert/strict";
import fs from "node:fs/promises";
import http from "node:http";
import os from "node:os";
import path from "node:path";
import test from "node:test";
import WebSocket from "ws";
import { parsePairingQrUri } from "../../../protocol/src/index.ts";
import {
  normalizeTranscriptSteps,
  splitModelSlug,
} from "../src/antigravity/transcriptParser.ts";
import { createBridgeServer } from "../src/server.ts";

test("splitModelSlug parses Antigravity model slugs accurately", () => {
  assert.deepEqual(splitModelSlug("gemini-4-neon-high"), {
    modelId: "gemini-4-neon",
    effort: "high",
  });
  assert.deepEqual(splitModelSlug("gemini-4-hydrogen-xhigh"), {
    modelId: "gemini-4-hydrogen",
    effort: "xhigh",
  });
  assert.deepEqual(splitModelSlug("claude-opus-5-5-medium"), {
    modelId: "claude-opus-5-5",
    effort: "medium",
  });
  assert.deepEqual(splitModelSlug("gpt-oss-120b-medium"), {
    modelId: "gpt-oss-120b-medium",
    effort: "medium",
  });
  assert.equal(splitModelSlug(undefined), null);
});

test("Bridge2Phone Server end-to-end integration with mock Antigravity LS", async (t) => {
  const tempRoot = await fs.mkdtemp(path.join(os.tmpdir(), "b2p-test-"));
  const dataDir = path.join(tempRoot, "agy-data");
  const stateFile = path.join(tempRoot, "state.json");
  const convId = "conv-test-1234";
  const logsDir = path.join(dataDir, "brain", convId, ".system_generated", "logs");
  await fs.mkdir(logsDir, { recursive: true });

  // Mock Antigravity Language Server
  const rpcLog: Array<{ path: string; body: Record<string, unknown> }> = [];
  const mockConversations = new Map<string, Record<string, unknown>>([
    [
      convId,
      {
        id: convId,
        metadata: {
          createTime: "2026-11-26T12:00:00Z",
          projectId: "proj-1",
          rootConversationId: convId,
        },
        annotations: { title: "Existing Conv", pinned: false, starred: false, archived: false },
        state: { summary: "Initial", runState: "RUN_STATE_IDLE", updateTime: "2026-11-26T12:00:00Z" },
      },
    ],
  ]);

  const mockLs = http.createServer(async (req, res) => {
    const chunks: Buffer[] = [];
    for await (const c of req) chunks.push(Buffer.isBuffer(c) ? c : Buffer.from(c));
    const body = JSON.parse(Buffer.concat(chunks).toString("utf8") || "{}") as Record<string, unknown>;
    const urlPath = req.url ?? "";
    rpcLog.push({ path: urlPath, body });

    const reply = (obj: unknown) => {
      res.writeHead(200, { "Content-Type": "application/json" });
      res.end(JSON.stringify(obj));
    };

    if (urlPath.endsWith("/ListConversations")) {
      return reply({ conversations: Array.from(mockConversations.values()) });
    }
    if (urlPath.endsWith("/GetConversation")) {
      const id = String(body.conversationId ?? "");
      return reply({ conversation: mockConversations.get(id) });
    }
    if (urlPath.endsWith("/CreateConversation")) {
      const id = `conv-created-${mockConversations.size + 1}`;
      const conv = {
        id,
        metadata: { createTime: new Date().toISOString(), projectId: "proj-1", tags: body.tags ?? [] },
        annotations: { title: body.title ?? "New Conv", tags: body.tags ?? [] },
        state: { summary: "", runState: "RUN_STATE_IDLE", updateTime: new Date().toISOString() },
      };
      mockConversations.set(id, conv);
      return reply({ conversation: conv });
    }
    if (urlPath.endsWith("/UpdateConversation")) {
      const id = String(body.conversationId ?? "");
      const existing = mockConversations.get(id) as Record<string, Record<string, unknown>>;
      existing.annotations = { ...existing.annotations, ...(body.annotations as Record<string, unknown>) };
      return reply({ conversation: existing });
    }
    if (urlPath.endsWith("/DeleteConversation")) {
      mockConversations.delete(String(body.conversationId ?? ""));
      return reply({});
    }
    if (urlPath.endsWith("/GetUserStatus")) {
      return reply({
        userStatus: {
          userTier: { name: "Google AI Pro" },
          cascadeModelConfigData: {
            clientModelConfigs: [
              {
                label: "Gemini 4 Neon (High)",
                modelId: "gemini-4-neon-high",
                modelOrAlias: { model: "MODEL_PLACEHOLDER_M532" },
                quotaInfo: {
                  remainingFraction: 0.82,
                  resetTime: new Date(Date.now() + 3600_000).toISOString(),
                },
              },
            ],
            groupedModels: {
              "gemini-4-neon": {
                displayName: "Gemini 4 Neon",
                supportedThinkingLevels: [
                  { thinkingSuffix: "low", thinkingDisplayName: "Low" },
                  { thinkingSuffix: "medium", thinkingDisplayName: "Medium" },
                  { thinkingSuffix: "high", thinkingDisplayName: "High" },
                ],
                defaultThinkingSuffix: "medium",
              },
            },
          },
        },
      });
    }
    if (urlPath.endsWith("/SendUserCascadeMessage")) {
      return reply({});
    }
    if (urlPath.endsWith("/CancelCascadeInvocation")) {
      return reply({});
    }
    if (urlPath.endsWith("/GetCascadeTrajectory")) {
      const hasApproved = rpcLog.some((r) => r.path.endsWith("/HandleCascadeUserInteraction"));
      return reply({
        trajectory: {
          trajectoryId: "traj-test-1",
          steps: hasApproved
            ? []
            : [
                {
                  type: "CORTEX_STEP_TYPE_CODE_ACTION",
                  status: "CORTEX_STEP_STATUS_WAITING",
                  metadata: {
                    sourceTrajectoryStepInfo: {
                      trajectoryId: "traj-test-1",
                      stepIndex: 42,
                    },
                  },
                  requestedInteraction: {
                    permission: {
                      resource: { action: "write_file", target: "d:\\bridge2phone\\demo.txt" },
                      suggestedPersistPattern: "d:\\bridge2phone",
                      actionDescription: "Writing demo.txt",
                    },
                  },
                },
              ],
        },
      });
    }
    if (urlPath.endsWith("/HandleCascadeUserInteraction")) {
      return reply({});
    }
    res.writeHead(404);
    res.end();
  });

  await new Promise<void>((resolve) => mockLs.listen(0, "127.0.0.1", resolve));
  const mockLsAddr = mockLs.address();
  const mockLsPort = typeof mockLsAddr === "object" && mockLsAddr ? mockLsAddr.port : 0;

  const initialStep = {
    step_index: 0,
    source: "USER_EXPLICIT",
    type: "USER_INPUT",
    status: "DONE",
    created_at: "2026-11-26T12:00:00Z",
    content:
      "<USER_REQUEST>\nHello Bridge2Phone\n</USER_REQUEST>\n<ADDITIONAL_METADATA>\nignore\n</ADDITIONAL_METADATA>",
  };
  await fs.writeFile(
    path.join(logsDir, "transcript.jsonl"),
    JSON.stringify(initialStep) + "\n",
    "utf8",
  );

  const instance = await createBridgeServer({
    host: "127.0.0.1",
    port: 0,
    antigravityDataDir: dataDir,
    stateFilePath: stateFile,
    antigravityLsAddress: `127.0.0.1:${mockLsPort}`,
    antigravityCsrfToken: "test-csrf",
  });

  const { port } = await instance.start();
  const baseUrl = `http://127.0.0.1:${port}`;

  t.after(async () => {
    await instance.stop();
    await new Promise<void>((resolve) => mockLs.close(() => resolve()));
    await fs.rm(tempRoot, { recursive: true, force: true });
  });

  // 1. Health & Loopback Panel
  const healthRes = await fetch(`${baseUrl}/api/v1/health`);
  assert.equal(healthRes.status, 200);
  const health = (await healthRes.json()) as { ok: boolean; antigravityConnected: boolean };
  assert.equal(health.ok, true);
  assert.equal(health.antigravityConnected, true);

  const panelRes = await fetch(`${baseUrl}/api/local/panel`);
  assert.equal(panelRes.status, 200);
  const panel = (await panelRes.json()) as {
    pairingCode: string;
    qrUri: string;
    qrSvg: string;
  };
  assert.match(panel.pairingCode, /^\d{6}$/);
  assert.ok(panel.qrSvg.includes("<svg"));
  const parsedQr = parsePairingQrUri(panel.qrUri);
  assert.equal(parsedQr?.code, panel.pairingCode);

  // 2. Pairing & Bearer Auth
  const badPair = await fetch(`${baseUrl}/api/v1/auth/pair`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ code: "000000", deviceName: "Test Phone", platform: "android" }),
  });
  assert.equal(badPair.status, 401);

  const unauthModels = await fetch(`${baseUrl}/api/v1/models`);
  assert.equal(unauthModels.status, 401);

  const goodPair = await fetch(`${baseUrl}/api/v1/auth/pair`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({
      code: panel.pairingCode,
      deviceName: "Pixel Emulator",
      platform: "android",
    }),
  });
  assert.equal(goodPair.status, 200);
  const pairData = (await goodPair.json()) as { token: string; deviceId: string };
  const authHeaders = {
    Authorization: `Bearer ${pairData.token}`,
    "Content-Type": "application/json",
  };

  // 3. Real Models & Quota from GetUserStatus
  const modelsRes = await fetch(`${baseUrl}/api/v1/models`, { headers: authHeaders });
  assert.equal(modelsRes.status, 200);
  const modelsJson = (await modelsRes.json()) as { models: Array<{ id: string }> };
  assert.equal(modelsJson.models[0].id, "gemini-4-neon");

  const quotaRes = await fetch(`${baseUrl}/api/v1/quota`, { headers: authHeaders });
  assert.equal(quotaRes.status, 200);
  const quotaJson = (await quotaRes.json()) as {
    quota: { remainingPercent: number; planLabel: string; source: string; refreshInSeconds: number };
  };
  assert.equal(quotaJson.quota.remainingPercent, 82);
  assert.equal(quotaJson.quota.planLabel, "Google AI Pro");
  assert.equal(quotaJson.quota.source, "antigravity");
  assert.ok(quotaJson.quota.refreshInSeconds > 3500);

  // 4. Send 2 messages inside existing convId -> MUST use SendUserCascadeMessage, NEVER CreateConversation!
  const send1 = await fetch(`${baseUrl}/api/v1/conversations/${convId}/messages`, {
    method: "POST",
    headers: authHeaders,
    body: JSON.stringify({
      text: "First follow-up",
      modelConfig: { modelId: "gemini-4-neon", effort: "high" },
    }),
  });
  assert.equal(send1.status, 202);

  const send2 = await fetch(`${baseUrl}/api/v1/conversations/${convId}/messages`, {
    method: "POST",
    headers: authHeaders,
    body: JSON.stringify({ text: "Second follow-up" }),
  });
  assert.equal(send2.status, 202);

  const sendRpcs = rpcLog.filter((r) => r.path.endsWith("/SendUserCascadeMessage"));
  const createRpcs = rpcLog.filter((r) => r.path.endsWith("/CreateConversation"));
  assert.equal(sendRpcs.length, 2);
  assert.equal(createRpcs.length, 0);
  assert.equal(sendRpcs[0].body.cascadeId, convId);
  assert.equal(sendRpcs[1].body.cascadeId, convId);

  // Cancel run
  const cancelRes = await fetch(`${baseUrl}/api/v1/conversations/${convId}/cancel`, {
    method: "POST",
    headers: authHeaders,
    body: "{}",
  });
  assert.equal(cancelRes.status, 200);
  assert.ok(rpcLog.some((r) => r.path.endsWith("/CancelCascadeInvocation") && r.body.cascadeId === convId));

  // 5. Remote File Manager & HTTP 400 validation error
  const mkdirRes = await fetch(`${baseUrl}/api/v1/fs/mkdir`, {
    method: "POST",
    headers: authHeaders,
    body: JSON.stringify({ parentPath: tempRoot, name: "my-workspace" }),
  });
  assert.equal(mkdirRes.status, 201);

  const badMkdirRes = await fetch(`${baseUrl}/api/v1/fs/mkdir`, {
    method: "POST",
    headers: authHeaders,
    body: JSON.stringify({ parentPath: tempRoot, name: "../bad" }),
  });
  assert.equal(badMkdirRes.status, 400);

  // Workspace creation & tag enrichment
  const wsPath = path.join(tempRoot, "my-workspace");
  const createWsRes = await fetch(`${baseUrl}/api/v1/workspaces`, {
    method: "POST",
    headers: authHeaders,
    body: JSON.stringify({ rootPath: wsPath, name: "DemoWS", initialPrompt: "Hello WS" }),
  });
  assert.equal(createWsRes.status, 201);
  const wsData = (await createWsRes.json()) as {
    workspace: { name: string };
    conversation?: { workspaceName?: string; workspacePath?: string };
  };
  assert.equal(wsData.workspace.name, "DemoWS");
  assert.equal(wsData.conversation?.workspaceName, "DemoWS");

  // 6. Transcript Parser verification
  const parsedTranscript = normalizeTranscriptSteps(
    [
      initialStep,
      {
        step_index: 1,
        source: "MODEL",
        type: "PLANNER_RESPONSE",
        status: "DONE",
        created_at: "2026-11-26T12:00:02Z",
        model: "gemini-4-neon-medium",
        input_tokens: 1000,
        cache_read_tokens: 500,
        output_tokens: 200,
        thinking: "Checking workspace files",
        tool_calls: [{ name: "list_dir", args: { path: "d:\\bridge2phone" } }],
        content: "Here is the summary.",
      },
      {
        step_index: 2,
        source: "MODEL",
        type: "GENERIC",
        status: "DONE",
        created_at: "2026-11-26T12:00:03Z",
        content: "protocol/\npc-plugin/",
      },
    ],
    convId,
  );
  assert.equal(parsedTranscript.messages.length, 2);
  assert.equal(parsedTranscript.contextUsage.usedTokens, 1700);

  // 7. WebSocket handshake, live transcript push, AND device revoke closes WS!
  const ws = new WebSocket(`ws://127.0.0.1:${port}/ws/v1?token=${pairData.token}`);
  const events: Array<{ type: string; [key: string]: unknown }> = [];

  await new Promise<void>((resolve, reject) => {
    const timer = setTimeout(() => reject(new Error("WebSocket test timed out")), 6000);
    ws.on("error", (err) => {
      clearTimeout(timer);
      reject(err);
    });
    ws.on("message", (raw) => {
      const ev = JSON.parse(raw.toString("utf8")) as {
        type: string;
        message?: { stepIndex: number };
      };
      events.push(ev);

      if (ev.type === "connected") {
        ws.send(JSON.stringify({ type: "ping", ts: 12345 }));
        ws.send(JSON.stringify({ type: "subscribe_conversation", conversationId: convId }));
        setTimeout(() => {
          const newStep = {
            step_index: 1,
            source: "MODEL",
            type: "PLANNER_RESPONSE",
            status: "DONE",
            created_at: "2026-11-26T12:00:05Z",
            model: "gemini-4-neon-medium",
            input_tokens: 1200,
            output_tokens: 50,
            content: "Live streamed reply!",
          };
          void fs.appendFile(
            path.join(logsDir, "transcript.jsonl"),
            JSON.stringify(newStep) + "\n",
            "utf8",
          );
        }, 150);
      }

      if (ev.type === "message_step_upsert" && ev.message?.stepIndex === 1) {
        clearTimeout(timer);
        resolve();
      }
    });
  });

  assert.ok(events.some((e) => e.type === "pong"));
  assert.ok(events.some((e) => e.type === "context_usage_updated"));

  // 8. Pending Approval Detection & HandleCascadeUserInteraction
  const approvalsRes = await fetch(`${baseUrl}/api/v1/conversations/${convId}/approvals`, {
    headers: authHeaders,
  });
  assert.equal(approvalsRes.status, 200);
  const approvalsJson = (await approvalsRes.json()) as {
    approvals: Array<{ id: string; action: string; description: string }>;
  };
  assert.equal(approvalsJson.approvals.length, 1);
  assert.equal(approvalsJson.approvals[0].id, "traj-test-1:42");
  assert.equal(approvalsJson.approvals[0].action, "write_file");

  const approveRes = await fetch(
    `${baseUrl}/api/v1/conversations/${convId}/approvals/${encodeURIComponent(approvalsJson.approvals[0].id)}`,
    {
      method: "POST",
      headers: authHeaders,
      body: JSON.stringify({ decision: "allow_always" }),
    },
  );
  assert.equal(approveRes.status, 200);
  const interactionRpc = rpcLog.find((r) => r.path.endsWith("/HandleCascadeUserInteraction"));
  assert.ok(interactionRpc, "Expected HandleCascadeUserInteraction RPC");
  assert.equal(interactionRpc.body.cascadeId, convId);
  const interactionObj = interactionRpc.body.interaction as {
    trajectoryId: string;
    stepIndex: number;
    permission: { allow: boolean; scope: string; persistGrants?: { allow: string[] } };
  };
  assert.equal(interactionObj.trajectoryId, "traj-test-1");
  assert.equal(interactionObj.stepIndex, 42);
  assert.equal(interactionObj.permission.allow, true);
  assert.equal(interactionObj.permission.scope, "PERMISSION_SCOPE_GLOBAL");
  assert.deepEqual(interactionObj.permission.persistGrants?.allow, ["write_file(d:\\bridge2phone)"]);

  // 8b. PreToolUse Hook Approval Bridge (allow_once, deny, allow_always cached, offline pass)
  // Phone ws is currently online and subscribed to convId.
  const hookAllowOncePromise = fetch(`${baseUrl}/api/local/hook-approvals`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({
      conversationId: convId,
      stepIndex: 77,
      kind: "permission",
      action: "write_file",
      target: "C:\\outside\\demo_hook.txt",
      description: "写入工作区外文件: demo_hook.txt",
      suggestedPersistPattern: "C:\\outside",
      timeoutMs: 10000,
    }),
  });

  // Wait for WS broadcast of hook approval
  const hookApprovalEvent = await new Promise<{
    approvals: Array<{ id: string; source?: string; canRespond?: boolean }>;
  }>((resolve, reject) => {
    const timer = setTimeout(() => reject(new Error("hook approval WS timeout")), 4000);
    const onMsg = (raw: WebSocket.RawData) => {
      const ev = JSON.parse(raw.toString("utf8")) as {
        type: string;
        approvals?: Array<{ id: string; source?: string; canRespond?: boolean }>;
      };
      if (ev.type === "pending_approvals_updated" && ev.approvals?.some((a) => a.source === "hook")) {
        clearTimeout(timer);
        ws.off("message", onMsg);
        resolve({ approvals: ev.approvals });
      }
    };
    ws.on("message", onMsg);
  });

  const hookItem = hookApprovalEvent.approvals.find((a) => a.source === "hook");
  assert.ok(hookItem);
  assert.equal(hookItem.canRespond, true);

  const hookRespRes = await fetch(
    `${baseUrl}/api/v1/conversations/${convId}/approvals/${encodeURIComponent(hookItem.id)}`,
    {
      method: "POST",
      headers: authHeaders,
      body: JSON.stringify({ decision: "allow_always" }),
    },
  );
  assert.equal(hookRespRes.status, 200);
  const hookAllowJson = (await (await hookAllowOncePromise).json()) as {
    status: string;
    decision: string;
  };
  assert.equal(hookAllowJson.status, "decided");
  assert.equal(hookAllowJson.decision, "allow_always");

  // Second request matching the same always-allow rule MUST resolve immediately from cache!
  const hookCachedRes = await fetch(`${baseUrl}/api/local/hook-approvals`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({
      conversationId: convId,
      stepIndex: 78,
      kind: "permission",
      action: "write_file",
      target: "C:\\outside\\second.txt",
      suggestedPersistPattern: "C:\\outside",
    }),
  });
  const hookCachedJson = (await hookCachedRes.json()) as {
    status: string;
    decision: string;
    cached?: boolean;
  };
  assert.equal(hookCachedJson.status, "decided");
  assert.equal(hookCachedJson.decision, "allow_always");
  assert.equal(hookCachedJson.cached, true);

  // Deny flow
  const hookDenyPromise = fetch(`${baseUrl}/api/local/hook-approvals`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({
      conversationId: convId,
      stepIndex: 79,
      kind: "run_command",
      action: "run_command",
      target: "whoami",
      description: "执行命令: whoami",
      timeoutMs: 10000,
    }),
  });
  await new Promise((r) => setTimeout(r, 80));
  const pendingNow = (await (
    await fetch(`${baseUrl}/api/v1/conversations/${convId}/approvals`, { headers: authHeaders })
  ).json()) as { approvals: Array<{ id: string; source?: string }> };
  const denyItem = pendingNow.approvals.find((a) => a.source === "hook");
  assert.ok(denyItem);
  const denyResp = await fetch(
    `${baseUrl}/api/v1/conversations/${convId}/approvals/${encodeURIComponent(denyItem.id)}`,
    {
      method: "POST",
      headers: authHeaders,
      body: JSON.stringify({ decision: "deny" }),
    },
  );
  assert.equal(denyResp.status, 200);
  const hookDenyJson = (await (await hookDenyPromise).json()) as {
    status: string;
    decision: string;
  };
  assert.equal(hookDenyJson.status, "decided");
  assert.equal(hookDenyJson.decision, "deny");

  // 8c. Ask Question Hook Approval (single/multi-select answers + pass to PC)
  const askPromise = fetch(`${baseUrl}/api/local/hook-approvals`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({
      conversationId: convId,
      stepIndex: 81,
      kind: "ask_question",
      action: "ask_question",
      description: "请选择要启用的功能",
      questions: [
        {
          question: "请选择要启用的功能",
          options: ["(Recommended) 手机审批", "暗色主题", "多设备同步"],
          isMultiSelect: true,
        },
      ],
      timeoutMs: 10000,
    }),
  });
  await new Promise((r) => setTimeout(r, 80));
  const askList = (await (
    await fetch(`${baseUrl}/api/v1/conversations/${convId}/approvals`, { headers: authHeaders })
  ).json()) as {
    approvals: Array<{ id: string; kind: string; questions?: Array<{ question: string; options: string[] }> }>;
  };
  const askItem = askList.approvals.find((a) => a.kind === "ask_question");
  assert.ok(askItem);
  assert.equal(askItem.questions?.length, 1);

  const askAnswerRes = await fetch(
    `${baseUrl}/api/v1/conversations/${convId}/approvals/${encodeURIComponent(askItem.id)}`,
    {
      method: "POST",
      headers: authHeaders,
      body: JSON.stringify({
        decision: "allow_once",
        answers: [
          {
            question: "请选择要启用的功能",
            selectedOptions: ["(Recommended) 手机审批", "多设备同步"],
            customText: "优先支持平板",
          },
        ],
      }),
    },
  );
  assert.equal(askAnswerRes.status, 200);
  const askOutcome = (await (await askPromise).json()) as {
    status: string;
    decision: string;
    answers?: Array<{ selectedOptions: string[]; customText?: string }>;
  };
  assert.equal(askOutcome.status, "decided");
  assert.equal(askOutcome.answers?.[0]?.selectedOptions.length, 2);
  assert.equal(askOutcome.answers?.[0]?.customText, "优先支持平板");

  // 8d. Plan Review Detection from Transcript & Proceed Approval -> SendUserCascadeMessage
  const planPath = path.join(tempRoot, "demo_plan.md");
  await fs.writeFile(planPath, "# Demo Plan\n\n- Step 1\n- Step 2\n", "utf8");
  const planStep = {
    step_index: 90,
    source: "MODEL",
    type: "PLANNER_RESPONSE",
    status: "DONE",
    created_at: "2026-11-26T12:05:00Z",
    tool_calls: [
      {
        name: "write_file",
        args: {
          Path: planPath,
          Content: "# Demo Plan\n\n- Step 1\n- Step 2\n",
          ArtifactMetadata: {
            RequestFeedback: true,
            UserFacing: true,
            Summary: "测试实施计划摘要",
          },
        },
      },
    ],
  };
  await fs.appendFile(path.join(logsDir, "transcript.jsonl"), JSON.stringify(planStep) + "\n", "utf8");

  const planApprovalsRes = await fetch(`${baseUrl}/api/v1/conversations/${convId}/approvals`, {
    headers: authHeaders,
  });
  const planApprovalsJson = (await planApprovalsRes.json()) as {
    approvals: Array<{ id: string; kind: string; planTitle?: string; planContent?: string }>;
  };
  const planItem = planApprovalsJson.approvals.find((a) => a.kind === "plan_review");
  assert.ok(planItem, "Expected plan_review approval from transcript");
  assert.equal(planItem.planTitle, "demo_plan.md");
  assert.ok(planItem.planContent?.includes("# Demo Plan"));

  const sendsBeforePlan = rpcLog.filter((r) => r.path.endsWith("/SendUserCascadeMessage")).length;
  const approvePlanRes = await fetch(
    `${baseUrl}/api/v1/conversations/${convId}/approvals/${encodeURIComponent(planItem.id)}`,
    {
      method: "POST",
      headers: authHeaders,
      body: JSON.stringify({ decision: "allow_once", comment: "直接开始" }),
    },
  );
  assert.equal(approvePlanRes.status, 200);
  const sendsAfterPlan = rpcLog.filter((r) => r.path.endsWith("/SendUserCascadeMessage"));
  assert.equal(sendsAfterPlan.length, sendsBeforePlan + 1);
  const sentItems = sendsAfterPlan[sendsAfterPlan.length - 1].body.items as Array<{ text: string }>;
  assert.ok(sentItems[0].text.includes("The user has approved this document."));
  assert.ok(sentItems[0].text.includes("直接开始"));

  // 8e. Dual-End PC Panel Approval (PC browser panel resolves hook approval & syncs phone WS)
  const dualHookPromise = fetch(`${baseUrl}/api/local/hook-approvals`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({
      conversationId: convId,
      stepIndex: 95,
      kind: "run_command",
      action: "run_command",
      target: "git status",
      description: "执行命令: git status",
      timeoutMs: 10000,
    }),
  });
  await new Promise((r) => setTimeout(r, 80));

  const localApprovalsRes = await fetch(`${baseUrl}/api/local/approvals`);
  assert.equal(localApprovalsRes.status, 200);
  const localApprovalsJson = (await localApprovalsRes.json()) as {
    approvals: Array<{ id: string; action: string }>;
  };
  const dualItem = localApprovalsJson.approvals.find((a) => a.action === "run_command");
  assert.ok(dualItem, "Expected active hook approval on /api/local/approvals");

  const phoneClearedPromise = new Promise<void>((resolve, reject) => {
    const t = setTimeout(() => reject(new Error("phone WS sync timeout")), 4000);
    const onMsg = (raw: WebSocket.RawData) => {
      const ev = JSON.parse(raw.toString("utf8")) as {
        type: string;
        approvals?: Array<{ id: string }>;
      };
      if (
        ev.type === "pending_approvals_updated" &&
        !ev.approvals?.some((a) => a.id === dualItem.id)
      ) {
        clearTimeout(t);
        ws.off("message", onMsg);
        resolve();
      }
    };
    ws.on("message", onMsg);
  });

  const pcResolveRes = await fetch(
    `${baseUrl}/api/local/approvals/${encodeURIComponent(dualItem.id)}`,
    {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ decision: "allow_once" }),
    },
  );
  assert.equal(pcResolveRes.status, 200);
  const dualHookOutcome = (await (await dualHookPromise).json()) as {
    status: string;
    decision: string;
  };
  assert.equal(dualHookOutcome.status, "decided");
  assert.equal(dualHookOutcome.decision, "allow_once");
  await phoneClearedPromise;

  // 9. Multi-Device Simultaneous Connection + Cross-Device Sync + Revoke
  const panel2 = (await (await fetch(`${baseUrl}/api/local/panel`)).json()) as { pairingCode: string };
  const pair2 = (await (
    await fetch(`${baseUrl}/api/v1/auth/pair`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ code: panel2.pairingCode, deviceName: "Second Phone", platform: "android" }),
    })
  ).json()) as { token: string; deviceId: string };

  const ws2 = new WebSocket(`ws://127.0.0.1:${port}/ws/v1?token=${pair2.token}`);
  await new Promise<void>((resolve, reject) => {
    const t2 = setTimeout(() => reject(new Error("ws2 timeout")), 4000);
    ws2.on("message", (raw) => {
      const ev = JSON.parse(raw.toString("utf8")) as { type: string };
      if (ev.type === "connected") {
        clearTimeout(t2);
        resolve();
      }
    });
  });

  const devicesList = (await (
    await fetch(`${baseUrl}/api/v1/auth/devices`, { headers: authHeaders })
  ).json()) as { devices: Array<{ deviceId: string; online: boolean }> };
  assert.equal(devicesList.devices.length, 2);
  assert.equal(devicesList.devices.filter((d) => d.online).length, 2);

  // Revoking Device 2 from Device 1 MUST close ws2 with 4001!
  const ws2Closed = new Promise<number>((resolve) => ws2.once("close", (code) => resolve(code)));
  const revoke2 = await fetch(`${baseUrl}/api/v1/auth/devices/${pair2.deviceId}`, {
    method: "DELETE",
    headers: authHeaders,
  });
  assert.equal(revoke2.status, 200);
  assert.equal(await ws2Closed, 4001);

  // Revoking Device 1 from loopback panel MUST close ws1 with 4001!
  const closedPromise = new Promise<number>((resolve) => {
    ws.once("close", (code) => resolve(code));
  });
  const revokeRes = await fetch(`${baseUrl}/api/local/devices/${pairData.deviceId}`, {
    method: "DELETE",
  });
  assert.equal(revokeRes.status, 200);
  const closeCode = await closedPromise;
  assert.equal(closeCode, 4001);

  // Offline phone MUST pass immediately without hanging
  const offlineHookRes = await fetch(`${baseUrl}/api/local/hook-approvals`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({
      conversationId: convId,
      stepIndex: 80,
      kind: "run_command",
      action: "run_command",
      target: "hostname",
    }),
  });
  const offlineHookJson = (await offlineHookRes.json()) as { status: string; reason?: string };
  assert.equal(offlineHookJson.status, "pass");
  assert.equal(offlineHookJson.reason, "no_online_phone");
});

import fs from "node:fs/promises";
import http from "node:http";
import os from "node:os";
import path from "node:path";
import { createBridgeServer } from "../pc-plugin/server/src/server.ts";

const DEMO_PORT = Number(process.env.DEMO_PORT || 8766);
const DEMO_CTRL_PORT = Number(process.env.DEMO_CTRL_PORT || 8767);

const DEMO_CONVERSATIONS = [
  {
    id: "demo-conv-payment",
    title: "Refactor Payment Webhook API",
    summary: "Adding idempotency keys & exponential retry queue for Stripe webhooks",
    workspace: "D:\\Projects\\payment-service",
    prompt: "Refactor the payment webhook handler to enforce idempotency keys and exponential backoff retries.",
    thinking:
      "Reviewed src/webhooks/stripe.ts and found duplicate delivery race conditions when two retries arrive within 50ms. I will introduce a Redis SETNX idempotency guard and extract retry scheduling into src/jobs/retryQueue.ts.",
    tools: [
      { name: "read_file", args: { Path: "src/webhooks/stripe.ts" }, output: "Read 184 lines" },
      { name: "edit_file", args: { Path: "src/webhooks/stripe.ts" }, output: "Updated handleWebhook()" },
      { name: "run_command", args: { CommandLine: "npm test -- webhook" }, output: "14 passed, 0 failed" },
    ],
    reply:
      "Refactored `handleWebhook()` in `src/webhooks/stripe.ts` with Redis idempotency locks (`SET NX EX 86400`) and extracted backoff scheduling to `src/jobs/retryQueue.ts`.\n\n```ts\nconst acquired = await redis.set(`wh:${event.id}`, \"1\", \"EX\", 86400, \"NX\");\nif (!acquired) return { status: 200, deduplicated: true };\n```",
  },
  {
    id: "demo-conv-compose",
    title: "Optimize Compose LazyColumn Jank",
    summary: "Stabilizing item keys and hoisting remember blocks for 120fps scroll",
    workspace: "D:\\Projects\\compose-ui-kit",
    prompt: "Profile ChatScreen LazyColumn recompositions and eliminate scroll frame drops.",
    thinking: "Inspecting LazyColumn item lambdas and unstable lambda allocations.",
    tools: [
      { name: "read_file", args: { Path: "ui/chat/ChatScreen.kt" }, output: "Read 312 lines" },
      { name: "edit_file", args: { Path: "ui/chat/ChatScreen.kt" }, output: "Added stable keys & contentType" },
    ],
    reply: "Added stable `key` and `contentType` parameters to `LazyColumn` items and memoized Markdown segment parsing.",
  },
  {
    id: "demo-conv-postgres",
    title: "Investigate PostgreSQL Slow Queries",
    summary: "Adding composite index on orders(user_id, created_at) to cut p99 to 12ms",
    workspace: "D:\\Projects\\analytics-api",
    prompt: "Why is GET /v1/orders taking 1.4s on production?",
    thinking: "Running EXPLAIN ANALYZE on the primary orders query.",
    tools: [
      { name: "read_file", args: { Path: "sql/orders_query.sql" }, output: "Read 48 lines" },
      { name: "run_command", args: { CommandLine: "psql -c \"EXPLAIN ANALYZE ...\"" }, output: "Seq Scan cost=48210.00" },
    ],
    reply: "Found a sequential scan on `orders` (2.4M rows). Adding `CREATE INDEX CONCURRENTLY idx_orders_user_created ON orders(user_id, created_at DESC)` reduces p99 latency from 1.42s to 11.8ms.",
  },
  {
    id: "demo-conv-docker",
    title: "Setup Multi-Stage Docker CI/CD",
    summary: "Configured BuildKit layer caching and automated release artifact checksums",
    workspace: "D:\\Projects\\infra-pipelines",
    prompt: "Create a multi-stage Dockerfile with BuildKit cache mounts and release automation.",
    thinking: "Structuring builder and distroless runtime stages.",
    tools: [
      { name: "read_file", args: { Path: "Dockerfile" }, output: "Read 64 lines" },
      { name: "edit_file", args: { Path: ".github/workflows/release.yml" }, output: "Added SHA256SUMS step" },
    ],
    reply: "Configured multi-stage Docker build with `--mount=type=cache` and distroless runtime, cutting image size from 940MB to 118MB.",
  },
  {
    id: "demo-conv-graphql",
    title: "Migrate GraphQL Auth Directives",
    summary: "Replaced legacy @requireRole middleware with field-level schema directives",
    workspace: "D:\\Projects\\api-gateway",
    prompt: "Migrate @requireRole directives to GraphQL v16 schema transformer.",
    thinking: "Checking custom directive resolvers.",
    tools: [{ name: "read_file", args: { Path: "src/directives/auth.ts" }, output: "Read 92 lines" }],
    reply: "Migrated all 18 `@requireRole` annotations to `mapSchema` transformers with zero breaking schema changes.",
  },
  {
    id: "demo-conv-redis",
    title: "Fix Redis Cache Stampede",
    summary: "Added singleflight coalescing + jittered TTL on hot catalog keys",
    workspace: "D:\\Projects\\catalog-service",
    prompt: "Prevent origin DB spikes when hot product keys expire simultaneously.",
    thinking: "Designing singleflight in-memory coalescing + 15% TTL jitter.",
    tools: [{ name: "edit_file", args: { Path: "src/cache/productCache.ts" }, output: "Added singleflight" }],
    reply: "Implemented request coalescing for concurrent cache misses and +/-15% TTL jitter.",
  },
];

async function main() {
  const tempRoot = await fs.mkdtemp(path.join(os.tmpdir(), "b2p-demo-"));
  const dataDir = path.join(tempRoot, "antigravity");
  const stateFile = path.join(tempRoot, "bridge-state.json");
  const workspaceDir = path.join(tempRoot, "Projects", "payment-service");
  await fs.mkdir(path.join(workspaceDir, "src", "webhooks"), { recursive: true });
  await fs.mkdir(path.join(tempRoot, "Projects", "compose-ui-kit"), { recursive: true });
  await fs.mkdir(path.join(tempRoot, "Projects", "analytics-api"), { recursive: true });
  await fs.mkdir(path.join(tempRoot, "Projects", "infra-pipelines"), { recursive: true });
  await fs.mkdir(path.join(tempRoot, "Projects", "api-gateway"), { recursive: true });
  await fs.mkdir(path.join(tempRoot, "Projects", "catalog-service"), { recursive: true });

  const planFile = path.join(dataDir, "brain", "demo-conv-payment", "implementation_plan.md");
  await fs.mkdir(path.dirname(planFile), { recursive: true });
  await fs.writeFile(
    planFile,
    [
      "# Payment Webhook Refactoring Plan",
      "",
      "## Goals",
      "- Enforce Redis `SET NX` idempotency locks for incoming Stripe webhook events.",
      "- Offload failed deliveries into an exponential-backoff retry queue.",
      "- Add integration tests covering duplicate bursts and dead-letter alerts.",
      "",
      "## Verification",
      "- Run `npm test -- webhook` (14 integration specs).",
      "- Verify zero duplicate charges under 50 concurrent replay requests.",
    ].join("\n"),
    "utf8",
  );

  for (const conv of DEMO_CONVERSATIONS) {
    const logsDir = path.join(dataDir, "brain", conv.id, ".system_generated", "logs");
    await fs.mkdir(logsDir, { recursive: true });
    const steps = [
      {
        step_index: 0,
        source: "USER_EXPLICIT",
        type: "USER_INPUT",
        status: "DONE",
        created_at: "2026-11-27T10:00:00Z",
        content: `<USER_REQUEST>\n${conv.prompt}\n</USER_REQUEST>`,
      },
      {
        step_index: 1,
        source: "MODEL",
        type: "PLANNER_RESPONSE",
        status: "DONE",
        created_at: "2026-11-27T10:00:04Z",
        model: "gemini-4-neon-medium",
        thinking: conv.thinking,
        tool_calls: conv.tools.map((t) => ({ name: t.name, args: t.args })),
        content: conv.reply,
        input_tokens: 18400,
        cache_read_tokens: 112000,
        output_tokens: 1420,
      },
    ];
    await fs.writeFile(
      path.join(logsDir, "transcript.jsonl"),
      steps.map((s) => JSON.stringify(s)).join("\n") + "\n",
      "utf8",
    );
  }

  const mockLs = http.createServer((req, res) => {
    let raw = "";
    req.on("data", (c) => (raw += c));
    req.on("end", () => {
      const urlPath = req.url ?? "";
      const reply = (obj) => {
        res.writeHead(200, { "Content-Type": "application/json" });
        res.end(JSON.stringify(obj));
      };
      if (urlPath.endsWith("/ListConversations")) {
        return reply({
          conversations: DEMO_CONVERSATIONS.map((c, idx) => ({
            id: c.id,
            metadata: {
              createTime: `2026-11-27T0${9 - Math.min(idx, 5)}:00:00Z`,
              tags: [`workspace:${c.workspace}`],
            },
            annotations: { title: c.title },
            state: {
              summary: c.summary,
              runState: "RUN_STATE_IDLE",
              updateTime: `2026-11-27T1${5 - idx}:20:00Z`,
            },
          })),
        });
      }
      if (urlPath.endsWith("/GetConversation")) {
        const body = raw ? JSON.parse(raw) : {};
        const c = DEMO_CONVERSATIONS.find((x) => x.id === body.conversationId) ?? DEMO_CONVERSATIONS[0];
        return reply({
          id: c.id,
          metadata: { createTime: "2026-11-27T09:00:00Z", tags: [`workspace:${c.workspace}`] },
          annotations: { title: c.title },
          state: { summary: c.summary, runState: "RUN_STATE_IDLE", updateTime: "2026-11-27T15:20:00Z" },
        });
      }
      if (urlPath.endsWith("/GetUserStatus")) {
        return reply({
          userStatus: {
            userTier: { name: "Google AI Pro" },
            cascadeModelConfigData: {
              clientModelConfigs: [
                {
                  label: "Gemini 4 Neon",
                  modelId: "gemini-4-neon",
                  modelOrAlias: { model: "gemini-4-neon" },
                  quotaInfo: { remainingFraction: 0.78, resetTime: new Date(Date.now() + 2820_000).toISOString() },
                },
                {
                  label: "Gemini 4 Carbon",
                  modelId: "gemini-4-carbon",
                  modelOrAlias: { model: "gemini-4-carbon" },
                  quotaInfo: { remainingFraction: 0.78 },
                },
                {
                  label: "Gemini 4 Hydrogen",
                  modelId: "gemini-4-hydrogen",
                  modelOrAlias: { model: "gemini-4-hydrogen" },
                  quotaInfo: { remainingFraction: 0.78 },
                },
                {
                  label: "Orchestrator (Neon)",
                  modelId: "gemini-4-neon-orchestrator",
                  modelOrAlias: { model: "gemini-4-neon-orchestrator" },
                  quotaInfo: { remainingFraction: 0.78 },
                },
                {
                  label: "Orchestrator (Carbon)",
                  modelId: "gemini-4-carbon-orchestrator",
                  modelOrAlias: { model: "gemini-4-carbon-orchestrator" },
                  quotaInfo: { remainingFraction: 0.78 },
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
                "gemini-4-carbon": {
                  displayName: "Gemini 4 Carbon",
                  supportedThinkingLevels: [
                    { thinkingSuffix: "low", thinkingDisplayName: "Low" },
                    { thinkingSuffix: "medium", thinkingDisplayName: "Medium" },
                    { thinkingSuffix: "high", thinkingDisplayName: "High" },
                  ],
                  defaultThinkingSuffix: "medium",
                },
                "gemini-4-hydrogen": {
                  displayName: "Gemini 4 Hydrogen",
                  supportedThinkingLevels: [
                    { thinkingSuffix: "low", thinkingDisplayName: "Low" },
                    { thinkingSuffix: "medium", thinkingDisplayName: "Medium" },
                  ],
                  defaultThinkingSuffix: "medium",
                },
              },
            },
          },
        });
      }
      if (urlPath.endsWith("/GetCascadeTrajectory")) {
        return reply({ trajectory: { trajectoryId: "demo-traj-1", steps: [] } });
      }
      return reply({});
    });
  });

  await new Promise((r) => mockLs.listen(0, "127.0.0.1", r));
  const mockLsPort = mockLs.address().port;

  const instance = await createBridgeServer({
    host: "127.0.0.1",
    port: DEMO_PORT,
    serverName: "Dev-Workstation",
    antigravityDataDir: dataDir,
    stateFilePath: stateFile,
    antigravityLsAddress: `127.0.0.1:${mockLsPort}`,
    antigravityCsrfToken: "demo-csrf",
  });
  await instance.stateStore.upsertWorkspace(workspaceDir, "payment-service");
  await instance.start();

  // Trigger helper endpoint so capture script can push English demo cards cleanly
  const ctrlServer = http.createServer(async (req, res) => {
    let bodyRaw = "";
    req.on("data", (c) => (bodyRaw += c));
    req.on("end", async () => {
      if (req.method === "POST" && req.url === "/trigger") {
        const body = bodyRaw ? JSON.parse(bodyRaw) : {};
        let payload;
        if (body.type === "permission") {
          payload = {
            conversationId: "demo-conv-payment",
            stepIndex: 201,
            kind: "run_command",
            action: "run_command",
            target: "docker compose -f docker-compose.prod.yml up -d",
            description: "Run production container stack check",
            suggestedPersistPattern: "docker compose",
            timeoutMs: 60000,
          };
        } else if (body.type === "question") {
          payload = {
            conversationId: "demo-conv-payment",
            stepIndex: 202,
            kind: "ask_question",
            action: "ask_question",
            description: "Which retry strategy should handle failed Stripe webhooks?",
            questions: [
              {
                question: "Which retry strategy should handle failed Stripe webhooks?",
                isMultiSelect: true,
                options: [
                  "(Recommended) Exponential backoff with jitter (max 5 retries)",
                  "Dead-letter queue with Slack alert",
                  "Persist raw payload to PostgreSQL audit table",
                ],
              },
            ],
            timeoutMs: 60000,
          };
        } else {
          const planContent = await fs.readFile(planFile, "utf8");
          payload = {
            conversationId: "demo-conv-payment",
            stepIndex: 203,
            kind: "plan_review",
            action: "plan_review",
            planTitle: "implementation_plan.md",
            description: "Enforce Redis idempotency locks and exponential backoff retries for Stripe webhooks.",
            planContent,
            timeoutMs: 60000,
          };
        }
        void fetch(`http://127.0.0.1:${DEMO_PORT}/api/local/hook-approvals`, {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify(payload),
        }).catch(() => {});
        res.writeHead(200, { "Content-Type": "application/json" });
        res.end(JSON.stringify({ triggered: body.type }));
        return;
      }
      res.writeHead(404);
      res.end();
    });
  });
  await new Promise((r) => ctrlServer.listen(DEMO_CTRL_PORT, "127.0.0.1", r));

  const code = instance.authManager.getCurrentPairingCode();
  console.log(`DEMO_READY port=${DEMO_PORT} ctrl=${DEMO_CTRL_PORT} code=${code}`);

  const cleanup = async () => {
    ctrlServer.close();
    await instance.stop();
    mockLs.close();
    await fs.rm(tempRoot, { recursive: true, force: true });
    process.exit(0);
  };
  process.on("SIGINT", () => void cleanup());
  process.on("SIGTERM", () => void cleanup());
}

void main();

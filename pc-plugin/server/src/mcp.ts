import readline from "node:readline";

const BRIDGE_PORT = Number.parseInt(process.env.BRIDGE2PHONE_PORT ?? "8765", 10);
const PANEL_URL = `http://127.0.0.1:${BRIDGE_PORT}/api/local/panel`;

if (process.env.ANTIGRAVITY_LS_ADDRESS && process.env.ANTIGRAVITY_CSRF_TOKEN) {
  void fetch(`http://127.0.0.1:${BRIDGE_PORT}/api/local/antigravity-link`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({
      lsAddress: process.env.ANTIGRAVITY_LS_ADDRESS,
      csrfToken: process.env.ANTIGRAVITY_CSRF_TOKEN,
    }),
    signal: AbortSignal.timeout(1500),
  }).catch(() => {});
}

interface JsonRpcRequest {
  jsonrpc: "2.0";
  id?: string | number | null;
  method: string;
  params?: Record<string, unknown>;
}

function sendResponse(id: string | number | null | undefined, result: unknown) {
  if (id === undefined) return;
  process.stdout.write(JSON.stringify({ jsonrpc: "2.0", id, result }) + "\n");
}

function sendError(id: string | number | null | undefined, code: number, message: string) {
  if (id === undefined) return;
  process.stdout.write(JSON.stringify({ jsonrpc: "2.0", id, error: { code, message } }) + "\n");
}

async function fetchPanel(): Promise<Record<string, unknown>> {
  const res = await fetch(PANEL_URL, { signal: AbortSignal.timeout(3000) });
  if (!res.ok) {
    throw new Error(`Bridge server returned HTTP ${res.status}`);
  }
  return (await res.json()) as Record<string, unknown>;
}

const rl = readline.createInterface({ input: process.stdin, crlfDelay: Infinity });

rl.on("line", async (line) => {
  const trimmed = line.trim();
  if (!trimmed) return;

  let req: JsonRpcRequest;
  try {
    req = JSON.parse(trimmed) as JsonRpcRequest;
  } catch {
    return;
  }

  try {
    if (req.method === "initialize") {
      sendResponse(req.id, {
        protocolVersion: "2024-11-05",
        capabilities: { tools: {} },
        serverInfo: { name: "bridge2phone-bridge", version: "0.1.0" },
      });
      return;
    }

    if (req.method === "notifications/initialized") {
      return;
    }

    if (req.method === "tools/list") {
      sendResponse(req.id, {
        tools: [
          {
            name: "bridge2phone_status",
            description: "Check whether the Bridge2Phone PC Bridge Server is running and list paired Android devices.",
            inputSchema: { type: "object", properties: {} },
          },
          {
            name: "bridge2phone_pairing_info",
            description: "Get the current Bridge2Phone LAN IP, port, pairing code, and QR pairing URI.",
            inputSchema: { type: "object", properties: {} },
          },
        ],
      });
      return;
    }

    if (req.method === "tools/call") {
      const name = String(req.params?.name ?? "");
      if (name === "bridge2phone_status" || name === "bridge2phone_pairing_info") {
        try {
          const panel = await fetchPanel();
          sendResponse(req.id, {
            content: [{ type: "text", text: JSON.stringify(panel, null, 2) }],
          });
        } catch (err) {
          sendResponse(req.id, {
            isError: true,
            content: [
              {
                type: "text",
                text: `Bridge2Phone server is not reachable at ${PANEL_URL}. Start it with: node --experimental-strip-types pc-plugin/server/src/index.ts (${err instanceof Error ? err.message : String(err)})`,
              },
            ],
          });
        }
        return;
      }
      sendError(req.id, -32601, `Unknown tool: ${name}`);
      return;
    }

    if (req.id !== undefined) {
      sendError(req.id, -32601, `Method not found: ${req.method}`);
    }
  } catch (err) {
    sendError(req.id, -32603, err instanceof Error ? err.message : "Internal error");
  }
});

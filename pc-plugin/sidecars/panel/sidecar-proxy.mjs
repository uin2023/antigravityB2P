import { spawn } from "node:child_process";
import fs from "node:fs";
import http from "node:http";
import net from "node:net";
import os from "node:os";
import path from "node:path";
import { fileURLToPath } from "node:url";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const SIDECAR_PORT = Number(process.env.ANTIGRAVITY_SIDECAR_WEB_PORT || 8766);
const TARGET_HOST = "127.0.0.1";
const TARGET_PORT = Number(process.env.BRIDGE2PHONE_PORT || 8765);

const OFFLINE_HTML = `<!DOCTYPE html>
<html lang="zh-CN">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>Bridge2Phone</title>
  <style>
    body {
      margin: 0; padding: 32px 20px;
      font-family: -apple-system, BlinkMacSystemFont, "PingFang SC", "Microsoft YaHei", sans-serif;
      background: #141413; color: #F0EEE6; display: flex; justify-content: center;
    }
    .card {
      max-width: 460px; width: 100%; background: #1B1A18;
      box-shadow: 0 0 0 1px #2C2B28, 0 1px 2px rgba(0, 0, 0, 0.24);
      border-radius: 12px; padding: 20px;
    }
    h2 {
      margin: 0 0 8px; font-family: Georgia, "Noto Serif SC", serif;
      font-weight: 400; font-size: 20px; color: #F0EEE6; letter-spacing: -0.01em;
    }
    p { margin: 0 0 16px; color: #A8A59B; font-size: 13.5px; line-height: 1.55; }
    code {
      font-family: ui-monospace, Consolas, monospace; font-size: 12.5px;
      background: #111110; color: #F0B79C; padding: 2px 6px; border-radius: 6px;
    }
    button {
      background: #D97757; color: #141413; border: none; border-radius: 8px;
      padding: 8px 16px; font-weight: 500; cursor: pointer; font-size: 13px;
      transition: background 150ms cubic-bezier(0.2, 0, 0, 1);
    }
    button:hover { background: #E28566; }
  </style>
</head>
<body>
  <div class="card">
    <h2>Bridge2Phone 正在后台启动…</h2>
    <p>正在拉起本地桥接服务（<code>127.0.0.1:${TARGET_PORT}</code>），几秒后会自动显示二维码与双端审批卡片。</p>
    <button onclick="location.reload()">立即重试</button>
  </div>
  <script>setTimeout(() => location.reload(), 2000);</script>
</body>
</html>`;

let bridgeChild = null;
let stopping = false;

function isPortListening(port, host = "127.0.0.1", timeoutMs = 300) {
  return new Promise((resolve) => {
    const socket = net.createConnection({ port, host });
    const done = (ok) => {
      socket.removeAllListeners();
      socket.destroy();
      resolve(ok);
    };
    socket.setTimeout(timeoutMs);
    socket.once("connect", () => done(true));
    socket.once("timeout", () => done(false));
    socket.once("error", () => done(false));
  });
}

function resolveServerEntry() {
  const hintPath = path.join(__dirname, "bridge-server-path.json");
  try {
    const raw = fs.readFileSync(hintPath, "utf8");
    const parsed = JSON.parse(raw);
    if (parsed?.serverEntry && fs.existsSync(parsed.serverEntry)) {
      return parsed.serverEntry;
    }
  } catch {
    // Ignore missing/invalid hint file.
  }

  const localEntry = path.resolve(__dirname, "../../server/src/index.ts");
  const localProtocol = path.resolve(__dirname, "../../../protocol/src/index.ts");
  if (fs.existsSync(localEntry) && fs.existsSync(localProtocol)) {
    return localEntry;
  }

  const fallback = "d:\\bridge2phone\\pc-plugin\\server\\src\\index.ts";
  return fs.existsSync(fallback) ? fallback : null;
}

async function ensureBridgeServerRunning() {
  if (stopping || bridgeChild) return;
  const alive = await isPortListening(TARGET_PORT, TARGET_HOST);
  if (alive) return;

  const entry = resolveServerEntry();
  if (!entry) {
    console.error("Bridge2Phone server entry not found.");
    return;
  }

  const logDir = path.join(os.homedir(), ".bridge2phone");
  fs.mkdirSync(logDir, { recursive: true });
  const logFd = fs.openSync(path.join(logDir, "bridge-server.log"), "a");

  bridgeChild = spawn(
    process.execPath,
    ["--experimental-strip-types", entry],
    {
      env: { ...process.env },
      cwd: path.dirname(entry),
      windowsHide: true,
      stdio: ["ignore", logFd, logFd],
    },
  );
  fs.closeSync(logFd);

  bridgeChild.on("exit", (code) => {
    bridgeChild = null;
    if (!stopping) {
      console.error(`Bridge2Phone background server exited (code=${code}); retrying in 5s.`);
      setTimeout(() => {
        void ensureBridgeServerRunning();
      }, 5000).unref();
    }
  });
}

async function syncAntigravityLink() {
  if (stopping) return;
  const lsAddress = process.env.ANTIGRAVITY_LS_ADDRESS?.trim();
  const csrfToken = process.env.ANTIGRAVITY_CSRF_TOKEN?.trim();
  if (!lsAddress || !csrfToken) return;
  try {
    await fetch(`http://${TARGET_HOST}:${TARGET_PORT}/api/local/antigravity-link`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ lsAddress, csrfToken }),
      signal: AbortSignal.timeout(1500),
    });
  } catch {
    // Ignore if bridge server is still starting.
  }
}

const server = http.createServer((req, res) => {
  const reqUrl = req.url || "/";
  const headers = { ...req.headers, host: `${TARGET_HOST}:${TARGET_PORT}` };

  const proxyReq = http.request(
    {
      hostname: TARGET_HOST,
      port: TARGET_PORT,
      path: reqUrl,
      method: req.method || "GET",
      headers,
    },
    (proxyRes) => {
      const respHeaders = { ...proxyRes.headers };
      const ct = String(respHeaders["content-type"] || "");
      if (ct.includes("text/html")) {
        respHeaders["cache-control"] = "no-store";
      }
      res.writeHead(proxyRes.statusCode || 200, respHeaders);
      proxyRes.pipe(res, { end: true });
    },
  );

  proxyReq.on("error", () => {
    void ensureBridgeServerRunning();
    if (res.headersSent) return;
    if (reqUrl.startsWith("/api/")) {
      res.writeHead(503, { "Content-Type": "application/json; charset=utf-8" });
      res.end(
        JSON.stringify({
          error: {
            code: "BRIDGE_OFFLINE",
            message: `Bridge2Phone server is starting on 127.0.0.1:${TARGET_PORT}`,
          },
        }),
      );
      return;
    }
    res.writeHead(200, { "Content-Type": "text/html; charset=utf-8" });
    res.end(OFFLINE_HTML);
  });

  req.pipe(proxyReq, { end: true });
});

server.listen(SIDECAR_PORT, "127.0.0.1", () => {
  console.error(`Bridge2Phone sidecar proxy listening on http://127.0.0.1:${SIDECAR_PORT}`);
  void ensureBridgeServerRunning().then(() => syncAntigravityLink());
  setInterval(() => {
    void syncAntigravityLink();
  }, 15000).unref();
});

function shutdown() {
  stopping = true;
  if (bridgeChild) {
    bridgeChild.kill();
    bridgeChild = null;
  }
  server.close(() => process.exit(0));
  setTimeout(() => process.exit(0), 1500).unref();
}

process.on("SIGINT", shutdown);
process.on("SIGTERM", shutdown);

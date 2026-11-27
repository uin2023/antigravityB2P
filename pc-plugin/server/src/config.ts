import os from "node:os";
import path from "node:path";

export interface BridgeConfig {
  host: string;
  port: number;
  serverName: string;
  antigravityLsAddress: string;
  antigravityCsrfToken: string;
  antigravityDataDir: string;
  stateFilePath: string;
  webUiDir: string;
}

export function loadConfig(overrides: Partial<BridgeConfig> = {}): BridgeConfig {
  const defaultDataDir = path.join(os.homedir(), ".gemini", "antigravity");
  const defaultStateFile = path.join(
    os.homedir(),
    ".gemini",
    "bridge2phone",
    "state.json",
  );
  const parsedPort = Number.parseInt(process.env.BRIDGE2PHONE_PORT ?? "8765", 10);

  return {
    host: overrides.host ?? process.env.BRIDGE2PHONE_HOST ?? "0.0.0.0",
    port: overrides.port ?? (Number.isInteger(parsedPort) ? parsedPort : 8765),
    serverName: overrides.serverName ?? os.hostname(),
    antigravityLsAddress:
      overrides.antigravityLsAddress ?? process.env.ANTIGRAVITY_LS_ADDRESS ?? "",
    antigravityCsrfToken:
      overrides.antigravityCsrfToken ?? process.env.ANTIGRAVITY_CSRF_TOKEN ?? "",
    antigravityDataDir:
      overrides.antigravityDataDir ??
      process.env.ANTIGRAVITY_DATA_DIR ??
      defaultDataDir,
    stateFilePath:
      overrides.stateFilePath ??
      process.env.BRIDGE2PHONE_STATE_FILE ??
      defaultStateFile,
    webUiDir:
      overrides.webUiDir ??
      path.resolve(import.meta.dirname, "..", "..", "web-ui"),
  };
}

function ipPriority(ip: string): number {
  if (ip.startsWith("192.168.")) return 0;
  if (ip.startsWith("10.")) return 1;
  if (/^172\.(1[6-9]|2\d|3[0-1])\./.test(ip)) return 2;
  return 3;
}

/**
 * Returns non-internal IPv4 addresses sorted with private LAN subnets first.
 */
export function getLanIpv4Addresses(): string[] {
  const interfaces = os.networkInterfaces();
  const candidates: string[] = [];

  for (const entries of Object.values(interfaces)) {
    if (!entries) continue;
    for (const entry of entries) {
      if (entry.family === "IPv4" && !entry.internal && entry.address) {
        candidates.push(entry.address);
      }
    }
  }

  return Array.from(new Set(candidates)).sort((a, b) => ipPriority(a) - ipPriority(b));
}

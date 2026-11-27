export * from "./types.ts";
export * from "./rest.ts";
export * from "./ws.ts";

import { PROTOCOL_VERSION, type PairingQrPayload } from "./types.ts";

const PAIRING_URI_SCHEME = "bridge2phone:";
const PAIRING_URI_HOST = "pair";

/**
 * Encodes PC pairing parameters into a QR-scannable URI.
 */
export function buildPairingQrUri(host: string, port: number, code: string): string {
  const trimmedHost = host.trim();
  const trimmedCode = code.trim();
  if (!trimmedHost) {
    throw new Error("Pairing host must not be empty");
  }
  if (!Number.isInteger(port) || port < 1 || port > 65535) {
    throw new Error(`Invalid pairing port: ${port}`);
  }
  if (!trimmedCode) {
    throw new Error("Pairing code must not be empty");
  }

  const params = new URLSearchParams({
    v: String(PROTOCOL_VERSION),
    host: trimmedHost,
    port: String(port),
    code: trimmedCode,
  });

  return `bridge2phone://pair?${params.toString()}`;
}

/**
 * Parses a scanned QR URI into a validated {@link PairingQrPayload}, or returns `null` if invalid.
 */
export function parsePairingQrUri(uri: string): PairingQrPayload | null {
  let parsed: URL;
  try {
    parsed = new URL(uri.trim());
  } catch {
    return null;
  }

  if (parsed.protocol !== PAIRING_URI_SCHEME || parsed.hostname !== PAIRING_URI_HOST) {
    return null;
  }

  const versionRaw = parsed.searchParams.get("v") ?? String(PROTOCOL_VERSION);
  const v = Number.parseInt(versionRaw, 10);
  const host = parsed.searchParams.get("host")?.trim() ?? "";
  const portRaw = parsed.searchParams.get("port") ?? "";
  const port = Number.parseInt(portRaw, 10);
  const code = parsed.searchParams.get("code")?.trim() ?? "";

  if (!Number.isInteger(v) || v < 1) {
    return null;
  }
  if (!host || !code) {
    return null;
  }
  if (!Number.isInteger(port) || port < 1 || port > 65535) {
    return null;
  }

  return { v, host, port, code };
}

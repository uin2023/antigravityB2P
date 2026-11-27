import crypto from "node:crypto";
import fs from "node:fs/promises";
import path from "node:path";
import QRCode from "qrcode";
import {
  PROTOCOL_VERSION,
  buildPairingQrUri,
  type PairedDevice,
  type PairingStatus,
  type PairRequest,
  type PairResponse,
  type ServerCapabilities,
} from "../../../../protocol/src/index.ts";

interface StoredDevice extends PairedDevice {
  tokenHash: string;
}

interface PersistedAuthState {
  devices: StoredDevice[];
}

export class AuthManager {
  private readonly stateFilePath: string;
  private readonly serverName: string;
  private pairingCode: string;
  private codeExpiresAt: string;
  private devices = new Map<string, StoredDevice>();
  private tokenIndex = new Map<string, string>(); // tokenHash -> deviceId

  constructor(stateFilePath: string, serverName: string) {
    this.stateFilePath = stateFilePath;
    this.serverName = serverName;
    this.pairingCode = this.generateCode();
    this.codeExpiresAt = this.nextExpiry();
  }

  async init(): Promise<void> {
    try {
      const raw = await fs.readFile(this.stateFilePath, "utf8");
      const parsed = JSON.parse(raw) as Partial<PersistedAuthState>;
      if (Array.isArray(parsed.devices)) {
        for (const d of parsed.devices) {
          if (d && d.deviceId && d.tokenHash) {
            const normalized: StoredDevice = { ...d, online: false };
            this.devices.set(d.deviceId, normalized);
            this.tokenIndex.set(d.tokenHash, d.deviceId);
          }
        }
      }
    } catch {
      // Fresh state file; will be written on first pair.
    }
  }

  private generateCode(): string {
    return String(crypto.randomInt(100000, 999999));
  }

  private nextExpiry(): string {
    return new Date(Date.now() + 15 * 60 * 1000).toISOString();
  }

  private hashToken(token: string): string {
    return crypto.createHash("sha256").update(token).digest("hex");
  }

  private async persist(): Promise<void> {
    await fs.mkdir(path.dirname(this.stateFilePath), { recursive: true });
    const payload: PersistedAuthState = {
      devices: Array.from(this.devices.values()),
    };
    await fs.writeFile(this.stateFilePath, JSON.stringify(payload, null, 2), "utf8");
  }

  getPairingStatus(): PairingStatus {
    return {
      pairedCount: this.devices.size,
      pairingEnabled: true,
      codeExpiresAt: this.codeExpiresAt,
    };
  }

  getCurrentPairingCode(): string {
    if (Date.now() > Date.parse(this.codeExpiresAt)) {
      this.rotatePairingCode();
    }
    return this.pairingCode;
  }

  rotatePairingCode(): { code: string; expiresAt: string } {
    this.pairingCode = this.generateCode();
    this.codeExpiresAt = this.nextExpiry();
    return { code: this.pairingCode, expiresAt: this.codeExpiresAt };
  }

  async buildQrData(host: string, port: number): Promise<{ uri: string; svg: string }> {
    const code = this.getCurrentPairingCode();
    const uri = buildPairingQrUri(host, port, code);
    const svg = await QRCode.toString(uri, {
      type: "svg",
      margin: 1,
      color: {
        dark: "#141413",
        light: "#FAF9F5",
      },
    });
    return { uri, svg };
  }

  async pair(
    req: PairRequest,
    remoteAddress: string | undefined,
    capabilities: ServerCapabilities,
  ): Promise<PairResponse | null> {
    const expectedCode = this.getCurrentPairingCode();
    if (!req.code || req.code.trim() !== expectedCode) {
      return null;
    }

    const deviceId = crypto.randomUUID();
    const token = crypto.randomBytes(32).toString("hex");
    const tokenHash = this.hashToken(token);
    const now = new Date().toISOString();

    const stored: StoredDevice = {
      deviceId,
      deviceName: req.deviceName?.trim() || "Android Device",
      platform: "android",
      pairedAt: now,
      lastSeenAt: now,
      remoteAddress,
      online: false,
      tokenHash,
    };

    this.devices.set(deviceId, stored);
    this.tokenIndex.set(tokenHash, deviceId);
    await this.persist();

    // Rotate single-use pairing code after successful pairing.
    this.rotatePairingCode();

    return {
      deviceId,
      token,
      serverName: this.serverName,
      protocolVersion: PROTOCOL_VERSION,
      capabilities,
    };
  }

  verifyToken(token: string | undefined): PairedDevice | null {
    if (!token) return null;
    const hash = this.hashToken(token.trim());
    const deviceId = this.tokenIndex.get(hash);
    if (!deviceId) return null;
    const stored = this.devices.get(deviceId);
    if (!stored) return null;
    return this.toPublicDevice(stored);
  }

  listDevices(): PairedDevice[] {
    return Array.from(this.devices.values()).map((d) => this.toPublicDevice(d));
  }

  async revokeDevice(deviceId: string): Promise<boolean> {
    const existing = this.devices.get(deviceId);
    if (!existing) return false;
    this.devices.delete(deviceId);
    this.tokenIndex.delete(existing.tokenHash);
    await this.persist();
    return true;
  }

  touchDevice(deviceId: string, online: boolean, remoteAddress?: string): void {
    const existing = this.devices.get(deviceId);
    if (!existing) return;
    existing.online = online;
    existing.lastSeenAt = new Date().toISOString();
    if (remoteAddress) {
      existing.remoteAddress = remoteAddress;
    }
  }

  private toPublicDevice(d: StoredDevice): PairedDevice {
    return {
      deviceId: d.deviceId,
      deviceName: d.deviceName,
      platform: d.platform,
      pairedAt: d.pairedAt,
      lastSeenAt: d.lastSeenAt,
      remoteAddress: d.remoteAddress,
      online: d.online,
    };
  }
}

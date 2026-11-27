import { createBridgeServer } from "./server.ts";

async function main() {
  const instance = await createBridgeServer();
  const { port, lanIps } = await instance.start();
  const code = instance.authManager.getCurrentPairingCode();

  console.log("=== Bridge2Phone PC Bridge Server ===");
  console.log(`Control Panel : http://127.0.0.1:${port}`);
  console.log(`LAN Addresses : ${lanIps.length ? lanIps.map((ip) => `${ip}:${port}`).join(", ") : "none detected"}`);
  console.log(`Emulator Host : 10.0.2.2:${port}`);
  console.log(`Pairing Code  : ${code}`);
  console.log(`Antigravity   : ${instance.config.antigravityLsAddress || "(not set in env)"}`);

  const shutdown = async () => {
    await instance.stop();
    process.exit(0);
  };

  process.on("SIGINT", () => void shutdown());
  process.on("SIGTERM", () => void shutdown());
}

void main();

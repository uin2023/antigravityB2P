---
name: bridge2phone
description: Start, inspect, and troubleshoot the Bridge2Phone PC Bridge Server for connecting the Bridge2Phone Android client over LAN IP or QR code.
---

# Bridge2Phone PC Bridge

Use this skill when the user wants to start the Bridge2Phone server, view the QR pairing code, check paired Android devices, or connect an Android emulator.

## Starting the Bridge Server

Run from `d:\bridge2phone\pc-plugin\server`:

```powershell
node --experimental-strip-types src/index.ts
```

Default port is `8765` (override with `BRIDGE2PHONE_PORT`).

## PC Control Panel & QR Pairing

Once running, open the loopback control panel in a browser:

- `http://127.0.0.1:8765`

The panel displays:
- Scannable pairing QR code (`bridge2phone://pair?v=1&host=...&port=8765&code=...`)
- 6-digit pairing code and a button to rotate the code
- LAN IP address selector
- Android Emulator connection address: `10.0.2.2:8765` (or `127.0.0.1:8765` after `adb reverse tcp:8765 tcp:8765`)
- Paired devices list with one-click revoke

## MCP Tools

When the `bridge2phone-bridge` MCP server is active, you can call:
- `bridge2phone_status`: check whether the Bridge Server is running and reachable on loopback.
- `bridge2phone_pairing_info`: fetch the active pairing URL, LAN IP, port, and paired device count.

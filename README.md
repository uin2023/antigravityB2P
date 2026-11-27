<div align="center">

<h1>Bridge2Phone</h1>

<p><strong>Antigravity in your pocket.</strong><br/>Full-duplex conversation sync · Real-time dual-end approvals &amp; interactive cards · Multi-device support · Silent Windows autostart</p>

<p>
  <strong>English</strong> · <a href="./README.zh-CN.md">简体中文</a> · <a href="./README.ja.md">日本語</a>
</p>

<p>
  <a href="https://github.com/uin2023/antigravityB2P/releases"><img src="https://img.shields.io/github/v/release/uin2023/antigravityB2P?label=Release&color=D97757&style=flat-square" alt="Latest Release" /></a>
  <img src="https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android 8.0+" />
  <img src="https://img.shields.io/badge/Node.js-22%2B-339933?style=flat-square&logo=nodedotjs&logoColor=white" alt="Node.js 22+" />
  <img src="https://img.shields.io/badge/Platform-Windows%20%2B%20Android-191918?style=flat-square" alt="Platform" />
</p>

<p>
  <a href="https://github.com/uin2023/antigravityB2P/releases/latest">Download APK</a>
  · <a href="./dist/Bridge2Phone-pc-plugin-v0.1.0.zip">PC Plugin</a>
  · <a href="#screenshots">Screenshots</a>
  · <a href="#quick-start">Quick Start</a>
  · <a href="#features">Features</a>
  · <a href="#usage-guide">Guide</a>
  · <a href="#faq">FAQ</a>
</p>

</div>

---

## Why Bridge2Phone?

When you step away from your desk, **Antigravity** on your PC often pauses on a shell command confirmation, an out-of-workspace file permission, a multiple-choice question, or an implementation plan awaiting review.

**Bridge2Phone** extends your PC Antigravity session to your Android phone over LAN:
- **Same conversation, live in-place** — full history sync, Markdown, syntax-highlighted code blocks with copy, GFM tables, LaTeX, collapsible Thinking & Tool Call cards, and Artifact reader, continuing right inside the active thread without spawning duplicate chats.
- **Native mobile interactive cards** — approve/deny commands, answer single/multi-select questions, or review full implementation plans directly from your phone, while staying synced with Antigravity's built-in Sidecar panel and local Web control panel.

---

## Screenshots

### Dual-End Approvals · Interactive Questions · Plan Review

<table>
  <tr>
    <td align="center" width="25%">
      <img src="./docs/images/approval-permission.png" alt="Command & File Approval Card" width="100%" /><br/>
      <sub><b>Command / File Approval</b><br/>Deny · Always Allow · Allow · Pass to PC</sub>
    </td>
    <td align="center" width="25%">
      <img src="./docs/images/approval-question.png" alt="Interactive Question Card" width="100%" /><br/>
      <sub><b>Interactive Question Card</b><br/>Single / Multi-select · Recommended · Custom</sub>
    </td>
    <td align="center" width="25%">
      <img src="./docs/images/approval-plan.png" alt="Plan Review Card" width="100%" /><br/>
      <sub><b>Plan Review Card</b><br/>View Full Plan · Feedback · Approve</sub>
    </td>
    <td align="center" width="25%">
      <img src="./docs/images/plan-reader.png" alt="Full Markdown Plan Reader" width="100%" /><br/>
      <sub><b>Markdown Plan Reader</b><br/>Full-height bottom sheet reader</sub>
    </td>
  </tr>
</table>

### Model Orchestrator · History & Quota · Multi-Device · Workspace Explorer

<table>
  <tr>
    <td align="center" width="25%">
      <img src="./docs/images/chat-models.png" alt="Real PC Models & Orchestrator" width="100%" /><br/>
      <sub><b>Models &amp; Orchestrator</b><br/>Gemini &amp; Orchestrator (Neon/Carbon/Argon)</sub>
    </td>
    <td align="center" width="25%">
      <img src="./docs/images/drawer-quota.png" alt="History Sync & Token Quota" width="100%" /><br/>
      <sub><b>History &amp; Token Quota</b><br/>Search, pin, star, live quota countdown</sub>
    </td>
    <td align="center" width="25%">
      <img src="./docs/images/devices-manager.png" alt="Multi-Device Connection Manager" width="100%" /><br/>
      <sub><b>Multi-PC &amp; Multi-Phone</b><br/>Switch PC hosts &amp; manage paired phones</sub>
    </td>
    <td align="center" width="25%">
      <img src="./docs/images/workspace-explorer.png" alt="Remote PC Workspace Explorer" width="100%" /><br/>
      <sub><b>Remote PC File Explorer</b><br/>Browse drives, mkdir, create workspaces</sub>
    </td>
  </tr>
</table>

---

## Quick Start

### `1` · Install PC Plugin & Enable Silent Autostart

Make sure **Node.js 22+** is installed on Windows, then run once in PowerShell (no admin privileges required):

```powershell
powershell -ExecutionPolicy Bypass -File d:\bridge2phone\pc-plugin\enable-autostart.ps1
```

This single command will:
- Install the Antigravity plugin (including `PreToolUse` Hook and built-in Sidecar UI panel);
- Register a silent Windows Startup shortcut (no console window popup);
- Start the Bridge2Phone server immediately in the background (`127.0.0.1:8765`).

> To run manually instead: `node --experimental-strip-types d:\bridge2phone\pc-plugin\server\src\index.ts`

### `2` · Install Android APK & Scan QR Code

1. Download `Bridge2Phone-v0.1.0.apk` from [GitHub Releases](https://github.com/uin2023/antigravityB2P/releases/latest).
2. Open **[http://127.0.0.1:8765](http://127.0.0.1:8765)** in your PC browser (or restart Antigravity and open **Bridge2Phone** from the right-hand side pane **`+`** menu).
3. Connect your phone to the same LAN/Wi-Fi, open Bridge2Phone, and tap **Scan PC QR Code**.

### `3` · Chat & Approve Anywhere

- Open any existing conversation to continue chatting in-place via `SendUserCascadeMessage`.
- Whenever a command, file access, multiple-choice prompt, or plan review triggers, respond right on your phone—or from the PC panel—with instant cross-device sync.

---

## Features

- **Full-Duplex Real-Time Sync**: WebSocket streaming updates for Markdown, code blocks, GFM tables, LaTeX, collapsible Thinking & Tool Call cards, Artifact viewer, and context-window remaining ring.
- **All 6 Interactive & Approval Flows**:
  - `run_command`, `write_file`, `edit_file`, `delete_file` → **Deny / Always Allow / Allow / Pass to PC**;
  - `ask_question` → **Single/Multi-select, Recommended badge, custom text, Submit, Pass to PC**;
  - `plan_review` (`Proceed`) → **View Full Plan, Request Changes, Approve & Execute**.
- **Multi-Device Support**: Save and switch between multiple PC hosts on Android; pair multiple phones simultaneously on PC and revoke devices remotely.
- **Offline History Fallback & Auto-Link**: Reads local `brain/` transcripts immediately even if Windows autostart launches before Antigravity, then automatically links live LS credentials once Antigravity starts.
- **Editorial Clay Dual Theme**: Warm parchment Light (`#FAF9F5`) and warm charcoal Dark (`#141413`) surfaces, terracotta accents (`#B5552F` / `#D97757`), tri-family typography (`Serif` / `Sans` / `Mono`), `1.5dp` linear stroke icons, de-boxed lists, and Folio Relay branding.

---

## Usage Guide

### Opening the PC Control Panel
- **Browser**: Visit [http://127.0.0.1:8765](http://127.0.0.1:8765) (loopback-only).
- **Inside Antigravity**: Restart Antigravity after installing the plugin, then click **`+` → Bridge2Phone** in the right-hand auxiliary pane.

### What is "Pass to PC" (转电脑)?
Tool approvals and `ask_question` prompts are intercepted via Antigravity's official `PreToolUse` Hook before the desktop modal renders. You can answer directly on your phone or in the Bridge2Phone PC panel; tapping **Pass to PC** hands control back to Antigravity's native chat prompt immediately. Implementation plan reviews (`Proceed`) work simultaneously on both phone and desktop.

### Managing the Background Service

```powershell
# Tail background server logs
Get-Content "$env:USERPROFILE\.bridge2phone\bridge-server.log" -Tail 50 -Wait

# Disable Windows autostart and stop background server
powershell -ExecutionPolicy Bypass -File d:\bridge2phone\pc-plugin\disable-autostart.ps1
```

---

## Architecture

```mermaid
flowchart LR
    Phone["Android App (Compose)"] <-->|"LAN REST + WebSocket"| Server["PC Bridge Server (127.0.0.1:8765)"]
    Sidecar["Antigravity Sidecar Panel"] <-->|"Loopback Proxy"| Server
    Hook["PreToolUse Hook (hooks.json)"] <-->|"Approval & Question Long-Poll"| Server
    Server <-->|"ConversationService & LanguageServerService"| AGY["PC Antigravity"]
```

<details>
<summary><b>Repository Structure</b></summary>

- [`protocol/`](./protocol/src/index.ts) — Shared REST, WebSocket, and domain types (`@bridge2phone/protocol`)
- [`pc-plugin/`](./pc-plugin/plugin.json) — Antigravity plugin, MCP server, Bridge Server, `PreToolUse` Hook, Sidecar UI panel, Web UI, and Windows autostart scripts
- [`android-app/`](./android-app/app/build.gradle.kts) — Native Android app (Kotlin + Jetpack Compose)
- [`scripts/`](./scripts/capture-demo-screenshots.ps1) — Automated English demo screenshot capture suite
- [`docs/RELEASE_v0.1.0.md`](./docs/RELEASE_v0.1.0.md) — Trilingual v0.1.0 release notes

</details>

---

## FAQ

<details>
<summary><b>1. QR scan fails to connect?</b></summary>

- Ensure phone and PC are on the same LAN subnet (no guest Wi-Fi AP isolation).
- In the PC control panel (`http://127.0.0.1:8765`), select your active Wi-Fi/Ethernet adapter IP in the **LAN IP** dropdown.
- Allow Node.js inbound connections on port `8765` in Windows Firewall.

</details>

<details>
<summary><b>2. Android Emulator direct connection?</b></summary>

Tap **Emulator Direct (10.0.2.2:8765)** on the Connect screen and enter the 6-digit pairing code shown on the PC panel (or forward via `adb reverse tcp:8765 tcp:8765`).

</details>

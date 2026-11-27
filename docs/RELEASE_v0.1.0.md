<div align="center">

<h2>Bridge2Phone v0.1.0</h2>
<p><strong>Antigravity in your pocket</strong> · Full-duplex sync, real-time mobile &amp; desktop approvals, multi-device support</p>
<p><a href="#english">English</a> · <a href="#简体中文">简体中文</a> · <a href="#日本語">日本語</a></p>

</div>

---

## Screenshots

<table>
  <tr>
    <td align="center" width="25%">
      <img src="https://raw.githubusercontent.com/uin2023/antigravityB2P/main/docs/images/approval-permission.png" alt="Command & File Approval" width="100%" /><br/>
      <sub><b>Approval Card</b></sub>
    </td>
    <td align="center" width="25%">
      <img src="https://raw.githubusercontent.com/uin2023/antigravityB2P/main/docs/images/approval-question.png" alt="Interactive Question" width="100%" /><br/>
      <sub><b>Interactive Question</b></sub>
    </td>
    <td align="center" width="25%">
      <img src="https://raw.githubusercontent.com/uin2023/antigravityB2P/main/docs/images/approval-plan.png" alt="Plan Review" width="100%" /><br/>
      <sub><b>Plan Review</b></sub>
    </td>
    <td align="center" width="25%">
      <img src="https://raw.githubusercontent.com/uin2023/antigravityB2P/main/docs/images/devices-manager.png" alt="Multi-Device Manager" width="100%" /><br/>
      <sub><b>Multi-Device Manager</b></sub>
    </td>
  </tr>
</table>

---

## Release Assets

| Asset | Description | Platform |
| :--- | :--- | :--- |
| `Bridge2Phone-v0.1.0.apk` | Signed Android APK (Release build) | Android 8.0+ (API 26+) |
| `Bridge2Phone-pc-plugin-v0.1.0.zip` | PC Antigravity plugin, Bridge Server &amp; Windows autostart scripts | Windows 10/11 (Node.js 22+) |
| `SHA256SUMS.txt` | SHA-256 checksums for all release artifacts | All |

---

## English

### Highlights
- **Full-Duplex Conversation Sync**: Real-time streaming Markdown, syntax-highlighted code blocks with copy, GFM tables, LaTeX, collapsible Thinking & Tool Call cards, and Artifact viewer — continuing in-place inside existing conversations.
- **Real-Time Dual-End Approvals & Interactive Cards** (`PreToolUse` Hook):
  - **Command & File Permissions** (`run_command`, `write_file`, `edit_file`, `delete_file`): Deny / Always Allow / Allow / Pass to PC.
  - **Interactive Questions** (`ask_question`): Single/multi-select, Recommended badge, custom text input, Submit, Pass to PC.
  - **Plan Review** (`plan_review`): Full Markdown bottom-sheet reader, optional feedback, Approve & Execute or Request Changes.
  - **Simultaneous Sync**: Actionable from both the Android app and the PC Sidecar / Web control panel (`http://127.0.0.1:8765`).
- **Multi-Device Support**: Save & switch multiple PC hosts on Android; connect multiple phones simultaneously on PC and revoke devices remotely.
- **Silent Windows Autostart & Local Fallback**: Installs as an Antigravity Sidecar + Windows hidden startup task, reads local `brain/` history even before Antigravity opens, and auto-links credentials once Antigravity starts.

### Quick Start
1. **Install PC plugin & enable autostart** (PowerShell, no admin required):
   ```powershell
   powershell -ExecutionPolicy Bypass -File d:\bridge2phone\pc-plugin\enable-autostart.ps1
   ```
2. **Open PC control panel**: Visit `http://127.0.0.1:8765` in your browser, or restart Antigravity and open **Bridge2Phone** from the right-hand side pane **`+`** menu.
3. **Install `Bridge2Phone-v0.1.0.apk`** on your Android phone, connect to the same LAN/Wi-Fi, and tap **Scan PC QR Code**.

---

## 简体中文

### 核心亮点
- **全双工实时对话与富文本同步**：原位同步 PC 端全部历史对话与流式输出，支持 Markdown、代码高亮一键复制、GFM 表格、LaTeX、可折叠思考过程与工具调用卡片、Artifact 文档阅读。
- **双端实时审批与交互卡片**（基于官方 `PreToolUse` Hook）：
  - **命令与文件审批**（`run_command` / `write_file` / `edit_file` / `delete_file`）：支持「拒绝 / 始终允许 / 允许 / 转电脑」。
  - **带选项追问**（`ask_question`）：支持单选/多选、`推荐` 徽标、补充说明与「转电脑」。
  - **实施计划确认**（`plan_review`）：支持展开阅读完整 Markdown 计划、填写修改建议、一键「批准执行」或「退回修改」。
  - **PC 侧边栏 & 浏览器同步**：手机端与 PC 面板同时显示，任一端点击后另一端立即同步消除。
- **多设备连接与后台自启**：支持多电脑主机切换与多手机同时连接；支持 Antigravity 侧边栏自动拉起与 Windows 无黑框静默开机自启。

### 3 步快速上手
1. **安装 PC 插件并开启后台自启**：
   ```powershell
   powershell -ExecutionPolicy Bypass -File d:\bridge2phone\pc-plugin\enable-autostart.ps1
   ```
2. **打开 PC 控制面板**：浏览器访问 `http://127.0.0.1:8765`，或重启 Antigravity 后在右侧辅助面板 **`+` 菜单 → Bridge2Phone** 打开。
3. **手机安装 `Bridge2Phone-v0.1.0.apk`**，在同一局域网下点击 **「扫描 PC 二维码」** 即可连接。

---

## 日本語

### 主なハイライト
- **フルデュプレックス会話同期**：既存の会話をそのまま継続し、Markdown、コードブロック、GFM テーブル、LaTeX、思考プロセス＆ツール呼び出しカード、Artifact ビューアをリアルタイム同期します。
- **双方向承認＆インタラクティブカード**（公式 `PreToolUse` Hook ベース）：
  - **コマンド＆ファイル承認**：拒否 / 常に許可 / 許可 / PC へ渡す。
  - **選択式質問**（`ask_question`）：単一/複数選択、推奨バッジ、自由記述、送信、PC へ渡す。
  - **実装計画レビュー**（`plan_review`）：Markdown 全文表示、修正依頼、承認して実行。
  - **PC パネル同時同期**：スマホアプリと PC サイドカー / Web パネル（`http://127.0.0.1:8765`）のどちらからでも即時処理できます。
- **マルチデバイス＆サイレント自動起動**：複数 PC ホスト切り替えと複数スマホ同時接続に対応。Windows サイレント自動起動と Antigravity 自動リンク機能を搭載。

### クイックスタート
1. **PC プラグインをインストールして自動起動を有効化**：
   ```powershell
   powershell -ExecutionPolicy Bypass -File d:\bridge2phone\pc-plugin\enable-autostart.ps1
   ```
2. **PC コントロールパネルを開く**：ブラウザで `http://127.0.0.1:8765` を開くか、Antigravity 再起動後に右ペインの **`+` メニュー → Bridge2Phone** を開きます。
3. **`Bridge2Phone-v0.1.0.apk` を Android にインストール**し、同じ LAN / Wi-Fi 上で **QR スキャン** をタップして接続します。

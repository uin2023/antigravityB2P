<div align="center">

<h1>Bridge2Phone</h1>

<p><strong>把电脑上的 Antigravity，装进口袋里。</strong><br/>全双工历史同步 · 双端实时审批与选项卡片 · 多设备连接 · Windows 静默开机自启</p>

<p>
  <a href="https://github.com/uin2023/antigravityB2P/releases"><img src="https://img.shields.io/github/v/release/uin2023/antigravityB2P?label=Release&color=D97757&style=flat-square" alt="Latest Release" /></a>
  <img src="https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android 8.0+" />
  <img src="https://img.shields.io/badge/Node.js-22%2B-339933?style=flat-square&logo=nodedotjs&logoColor=white" alt="Node.js 22+" />
  <img src="https://img.shields.io/badge/Platform-Windows%20%2B%20Android-191918?style=flat-square" alt="Platform" />
</p>

<p>
  <a href="https://github.com/uin2023/antigravityB2P/releases/latest">下载 APK</a>
  · <a href="./dist/Bridge2Phone-pc-plugin-v0.1.0.zip">下载 PC 插件</a>
  · <a href="https://github.com/uin2023/antigravityB2P/releases">Releases</a>
  · <a href="#界面预览">界面预览</a>
  · <a href="#3-步快速上手">快速上手</a>
  · <a href="#使用教程">使用教程</a>
  · <a href="#常见问题">常见问题</a>
</p>

</div>

---

## 为什么用 Bridge2Phone？

离开电脑去倒杯水、躺下休息，或者出门在外时，PC 上的 **Antigravity** 经常会停在「等待允许执行命令」「等待工作区外文件权限」「请你做个单选/多选」或「等待批准实施计划」。

以前你只能走回电脑前点一下鼠标。**Bridge2Phone** 通过本地局域网把 PC 端 Antigravity 完整映射到手机上：
- 手机和电脑看到**同一份实时对话**（含 Markdown、代码高亮、GFM 表格、LaTeX、思考过程、工具调用与 Artifact 文档），**原地续聊**绝不新开重复对话。
- 遇到需要审批、选择题或确认计划时，**手机直接弹出原生交互卡片**；同时 PC 侧边栏与浏览器面板也会同步显示，**哪边顺手点哪边**。

---

## 界面预览

### 双端审批 · 选项追问 · 计划审阅

<table>
  <tr>
    <td align="center" width="25%">
      <img src="./docs/images/approval-permission.png" alt="文件与命令审批卡片" width="100%" /><br/>
      <sub><b>命令 / 文件审批</b><br/>拒绝 · 始终允许 · 允许 · 转电脑</sub>
    </td>
    <td align="center" width="25%">
      <img src="./docs/images/approval-question.png" alt="带选项追问卡片" width="100%" /><br/>
      <sub><b>带选项追问卡片</b><br/>单选 / 多选 · 推荐徽标 · 补充输入</sub>
    </td>
    <td align="center" width="25%">
      <img src="./docs/images/approval-plan.png" alt="实施计划确认卡片" width="100%" /><br/>
      <sub><b>实施计划待批准</b><br/>查看全文 · 修改建议 · 批准执行</sub>
    </td>
    <td align="center" width="25%">
      <img src="./docs/images/plan-reader.png" alt="计划全文阅读器" width="100%" /><br/>
      <sub><b>计划 Markdown 全文</b><br/>底部抽屉沉浸阅读完整方案</sub>
    </td>
  </tr>
</table>

### 模型编排 · 历史配额 · 多设备 · 工作区管理

<table>
  <tr>
    <td align="center" width="25%">
      <img src="./docs/images/chat-models.png" alt="真实模型与编排器选择" width="100%" /><br/>
      <sub><b>真实模型与编排器</b><br/>Gemini / 编排器 (Neon/Carbon/Argon)</sub>
    </td>
    <td align="center" width="25%">
      <img src="./docs/images/drawer-quota.png" alt="历史对话与配额倒计时" width="100%" /><br/>
      <sub><b>历史同步与 Token 配额</b><br/>搜索、置顶、星标、实时配额倒计时</sub>
    </td>
    <td align="center" width="25%">
      <img src="./docs/images/devices-manager.png" alt="多设备连接与主机切换" width="100%" /><br/>
      <sub><b>多电脑 / 多手机管理</b><br/>一键切换主机、远程断开已连设备</sub>
    </td>
    <td align="center" width="25%">
      <img src="./docs/images/workspace-explorer.png" alt="远程 PC 文件与工作区管理" width="100%" /><br/>
      <sub><b>远程 PC 文件管理器</b><br/>浏览磁盘目录、新建文件夹与工作区</sub>
    </td>
  </tr>
</table>

---

## 3 步快速上手

### `1` · 安装 PC 插件并开启后台自启

确保 PC 已安装 **Node.js 22+**（推荐 v26+），在 PowerShell 执行下面一行命令（无需管理员权限）：

```powershell
powershell -ExecutionPolicy Bypass -File d:\bridge2phone\pc-plugin\enable-autostart.ps1
```

该脚本会自动完成：
- 安装 Antigravity 插件（含 `PreToolUse` Hook 与内置侧边栏面板）；
- 添加 Windows 开机静默自启快捷方式（无黑框）；
- 立即在后台启动 Bridge2Phone 桥接服务（默认端口 `8765`）。

> 若只想临时手动启动：运行 `node --experimental-strip-types d:\bridge2phone\pc-plugin\server\src\index.ts`

### `2` · 手机安装 APK 并扫码配对

1. 前往 [GitHub Releases](https://github.com/uin2023/antigravityB2P/releases) 下载并安装 `Bridge2Phone-v0.1.0.apk`。
2. 在 PC 浏览器打开 **[http://127.0.0.1:8765](http://127.0.0.1:8765)**（或在重启 Antigravity 后从右侧辅助面板 **`+` 菜单** 打开 **Bridge2Phone**）。
3. 手机与电脑连接同一 Wi-Fi / 局域网，打开 App 点击 **「扫描 PC 二维码」** 对准屏幕二维码即可完成配对。

### `3` · 开始远程对话与双端审批

- 打开任意已有对话直接输入内容，消息会通过 `SendUserCascadeMessage` **原位续聊**，不会多出重复会话。
- 遇到需要授权或做选择题的步骤，手机顶部输入框上方会立刻浮出卡片，直接点击即可放行。

---

## 核心能力

- **全双工实时同步**：WebSocket 增量推送流式回复、思考过程、工具调用折叠卡片、代码一键复制、GFM 表格、LaTeX 公式、Artifact 文档弹窗与上下文占用环形图。
- **6 类交互与审批全覆盖**：
  - `run_command`（非沙盒命令）、`write_file` / `edit_file` / `delete_file`（工作区外文件）→ **拒绝 / 始终允许 / 允许 / 转电脑**；
  - `ask_question`（单选/多选追问）→ **点选 / 推荐徽标 / 补充说明 / 提交选择 / 转电脑**；
  - `plan_review`（实施计划 `Proceed`）→ **查看全文 / 退回修改 / 批准执行**。
- **多设备自由切换**：手机端可保存多台 PC 主机并随时切换；PC 端支持多部手机同时在线、实时广播同步状态，并支持任意一端远程断开设备。
- **离线历史兜底与自动认领**：即使 Windows 开机自启先于 Antigravity 启动，服务也会自动读取本地 `brain/` 历史对话记录；待 Antigravity 启动后，插件会自动回环注入凭证，无需重启桥接服务。
- **Anthropic 暖色圆润双主题**：完整支持深色 (`#191918`) 与浅色 (`#FAF9F5`) 主题切换、陶土橙主色 (`#D97757` / `#E08666`)、统一 `16dp` 圆角与分级触感反馈。

---

## 使用教程

### 1. 打开 PC 后台控制面板的两种方式
- **浏览器直达**：随时访问 [http://127.0.0.1:8765](http://127.0.0.1:8765)（仅限本机回环访问，外网无法打开）。
- **Antigravity 内置侧边栏**：运行完 `enable-autostart.ps1` 后重启 Antigravity，点击右侧辅助面板 **`+` 菜单 → Bridge2Phone** 即可内嵌打开。

### 2. 什么是「转电脑」？为什么桌面和手机有时表现不同？
- **工具审批与选择题**：为了避免触发 Antigravity 对外部子进程代批的 403 安全限制，Bridge2Phone 通过官方 `PreToolUse` Hook 在弹窗前接管。你可以在**手机 App**、**Antigravity 侧边栏**或**浏览器面板**任意一端点击；若当时想回到 Antigravity 聊天框原生弹窗处理，点一下右上角 **「转电脑」**，原生弹窗会立刻弹出。
- **实施计划确认（`Proceed`）**：手机端与 Antigravity 聊天框原生 `Proceed` 按钮**天然同时可用**，任一端点击批准都会立即生效并同步消除另一端。

### 3. 日常管理命令

```powershell
# 查看后台运行日志
Get-Content "$env:USERPROFILE\.bridge2phone\bridge-server.log" -Tail 50 -Wait

# 取消开机自启并停止后台服务
powershell -ExecutionPolicy Bypass -File d:\bridge2phone\pc-plugin\disable-autostart.ps1
```

---

## 系统架构

```mermaid
flowchart LR
    Phone["Android 客户端 (Compose)"] <-->|"LAN REST + WebSocket"| Server["PC Bridge Server (127.0.0.1:8765)"]
    Sidecar["Antigravity 侧边栏 (Sidecar)"] <-->|"本地回环"| Server
    Hook["PreToolUse Hook (hooks.json)"] <-->|"审批 / 选项长轮询"| Server
    Server <-->|"ConversationService & LanguageServerService"| AGY["PC Antigravity"]
```

<details>
<summary><b>目录结构一览（点击展开）</b></summary>

- [`protocol/`](./protocol/src/index.ts) — 共享 REST、WebSocket 与领域模型定义（`@bridge2phone/protocol`）
- [`pc-plugin/`](./pc-plugin/plugin.json) — PC 端 Antigravity 插件、MCP 服务、Bridge Server、`PreToolUse` Hook、Sidecar 面板、Web 控制面板与开机自启脚本
- [`android-app/`](./android-app/app/build.gradle.kts) — 原生 Android 客户端（Kotlin + Jetpack Compose）
- [`docs/PHASE1_CAPABILITY_MATRIX.md`](./docs/PHASE1_CAPABILITY_MATRIX.md) — 接口实测能力矩阵与协议说明
- [`docs/RELEASE_v0.1.0.md`](./docs/RELEASE_v0.1.0.md) — v0.1.0 发布说明

</details>

---

## 常见问题

<details>
<summary><b>1. 手机扫码后连接失败怎么办？</b></summary>

- 确认手机和电脑连接在同一个局域网（非开启了 AP 隔离的访客 Wi-Fi）。
- 在 PC 控制面板（`http://127.0.0.1:8765`）的「局域网 IP」下拉框中，确认选中的是当前正在使用的无线/有线网卡 IP（而不是虚拟网卡 IP）。
- 确认 Windows 防火墙允许 Node.js 访问专用/局域网网络（端口 `8765`）。

</details>

<details>
<summary><b>2. 手机连上后历史记录是空的？</b></summary>

请重新运行一次 `enable-autostart.ps1` 更新后台服务：最新版已支持直接读取本地 `brain/` 目录作为历史记录兜底，并在 Antigravity 启动后自动回环认领实时连接。

</details>

<details>
<summary><b>3. Android 模拟器如何直连？</b></summary>

在 Android App 连接页直接点击 **「模拟器直连 (10.0.2.2:8765)」**，并输入 PC 控制面板上显示的 6 位配对码即可；若通过 USB 端口转发，也可执行 `adb reverse tcp:8765 tcp:8765`。

</details>

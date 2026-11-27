<div align="center">

<h1>Bridge2Phone</h1>

<p><strong>把电脑上的 Antigravity，装进口袋里。</strong><br/>全双工历史同步 · 双端实时审批与选项卡片 · 多设备连接 · Windows 静默开机自启</p>

<p>
  <a href="./README.md">English</a> · <strong>简体中文</strong> · <a href="./README.ja.md">日本語</a>
</p>

<p>
  <a href="https://github.com/uin2023/antigravityB2P/releases"><img src="https://img.shields.io/github/v/release/uin2023/antigravityB2P?label=Release&color=D97757&style=flat-square" alt="Latest Release" /></a>
  <img src="https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android 8.0+" />
  <img src="https://img.shields.io/badge/Node.js-22%2B-339933?style=flat-square&logo=nodedotjs&logoColor=white" alt="Node.js 22+" />
  <img src="https://img.shields.io/badge/Platform-Windows%20%2B%20Android-191918?style=flat-square" alt="Platform" />
</p>

<p>
  <a href="https://github.com/uin2023/antigravityB2P/releases/latest">下载 APK</a>
  · <a href="./dist/Bridge2Phone-pc-plugin-v0.1.0.zip">下载 PC 插件</a>
  · <a href="#界面预览">界面预览</a>
  · <a href="#3-步快速上手">快速上手</a>
  · <a href="#核心能力">核心能力</a>
  · <a href="#使用教程">使用教程</a>
  · <a href="#常见问题">常见问题</a>
</p>

</div>

---

## 为什么用 Bridge2Phone？

离开电脑去倒杯水、躺下休息，或者出门在外时，PC 上的 **Antigravity** 经常会停在「等待允许执行命令」「等待工作区外文件权限」「请你做个单选/多选」或「等待批准实施计划」。

**Bridge2Phone** 通过本地局域网把 PC 端 Antigravity 完整映射到手机上：
- **同一段对话原位续聊** — 完整同步历史记录、Markdown、代码高亮复制、GFM 表格、LaTeX、可折叠思考过程与工具调用卡片、Artifact 文档阅读，绝不生成重复会话。
- **手机原生交互卡片** — 直接在手机上点选允许/拒绝命令、回答单选/多选追问、审阅实施计划全文并批准执行，同时与 Antigravity 侧边栏及 PC 控制面板实时同步。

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

确保 PC 已安装 **Node.js 22+**，在 PowerShell 执行下面一行命令（无需管理员权限）：

```powershell
powershell -ExecutionPolicy Bypass -File d:\bridge2phone\pc-plugin\enable-autostart.ps1
```

该脚本会自动完成：
- 安装 Antigravity 插件（含 `PreToolUse` Hook 与内置侧边栏面板）；
- 添加 Windows 开机静默自启快捷方式（无黑框）；
- 立即在后台启动 Bridge2Phone 桥接服务（默认端口 `8765`）。

> 若只想临时手动启动：运行 `node --experimental-strip-types d:\bridge2phone\pc-plugin\server\src\index.ts`

### `2` · 手机安装 APK 并扫码配对

1. 前往 [GitHub Releases](https://github.com/uin2023/antigravityB2P/releases/latest) 下载并安装 `Bridge2Phone-v0.1.0.apk`。
2. 在 PC 浏览器打开 **[http://127.0.0.1:8765](http://127.0.0.1:8765)**（或在重启 Antigravity 后从右侧辅助面板 **`+` 菜单** 打开 **Bridge2Phone**）。
3. 手机与电脑连接同一 Wi-Fi / 局域网，打开 App 点击 **「扫描 PC 二维码」** 对准屏幕二维码即可完成配对。

### `3` · 开始远程对话与双端审批

- 打开任意已有对话直接输入内容，消息会通过 `SendUserCascadeMessage` **原位续聊**。
- 遇到需要授权、做选择题或确认实施计划的步骤，手机底部输入框上方会立刻浮出卡片，直接点击即可放行。

---

## 核心能力

- **全双工实时同步**：WebSocket 增量推送流式回复、思考过程、工具调用折叠卡片、代码一键复制、GFM 表格、LaTeX 公式、Artifact 文档弹窗与上下文占用环形图。
- **6 类交互与审批全覆盖**：
  - `run_command`、`write_file` / `edit_file` / `delete_file` → **拒绝 / 始终允许 / 允许 / 转电脑**；
  - `ask_question` → **单选/多选、推荐徽标、补充说明、提交选择、转电脑**；
  - `plan_review`（实施计划 `Proceed`）→ **查看全文 / 退回修改 / 批准执行**。
- **多设备自由切换**：手机端可保存多台 PC 主机并随时切换；PC 端支持多部手机同时在线、实时广播同步状态，并支持任意一端远程断开设备。
- **离线历史兜底与自动认领**：即使 Windows 开机自启先于 Antigravity 启动，服务也会自动读取本地 `brain/` 历史对话记录；待 Antigravity 启动后自动回环注入凭证，无需重启。
- **Editorial Clay 暖调双主题**：暖羊皮纸浅色 (`#FAF9F5`) 与暖石炭深色 (`#141413`) 界面、陶土红主色 (`#B5552F` / `#D97757`)、三族字体排版（`Serif` / `Sans` / `Mono`）、`1.5dp` 线性图标、去盒子化列表与双页折桥标志。

---

## 使用教程

### 打开 PC 后台控制面板的两种方式
- **浏览器直达**：随时访问 [http://127.0.0.1:8765](http://127.0.0.1:8765)（仅限本机回环访问）。
- **Antigravity 内置侧边栏**：运行完 `enable-autostart.ps1` 后重启 Antigravity，点击右侧辅助面板 **`+` 菜单 → Bridge2Phone** 即可内嵌打开。

### 日常管理命令

```powershell
# 查看后台运行日志
Get-Content "$env:USERPROFILE\.bridge2phone\bridge-server.log" -Tail 50 -Wait

# 取消开机自启并停止后台服务
powershell -ExecutionPolicy Bypass -File d:\bridge2phone\pc-plugin\disable-autostart.ps1
```

---

## 常见问题

<details>
<summary><b>1. 手机扫码后连接失败怎么办？</b></summary>

- 确认手机和电脑连接在同一个局域网（非开启了 AP 隔离的访客 Wi-Fi）。
- 在 PC 控制面板（`http://127.0.0.1:8765`）的「局域网 IP」下拉框中，确认选中的是当前正在使用的无线/有线网卡 IP。
- 确认 Windows 防火墙允许 Node.js 访问局域网端口 `8765`。

</details>

<details>
<summary><b>2. Android 模拟器如何直连？</b></summary>

在 Android App 连接页直接点击 **「模拟器直连 (10.0.2.2:8765)」**，并输入 PC 控制面板上显示的 6 位配对码即可；若通过 USB 端口转发，可执行 `adb reverse tcp:8765 tcp:8765`。

</details>

# Bridge2Phone

将 **PC 端 Antigravity** 无缝延伸到 **Android 手机端** 的全双工远程桥接方案：支持多设备连接、双端实时审批与选项交互、富文本输出、远程工作区文件管理以及模型/配额实时同步。

---

## 核心特性

- **全双工实时对话**：同步 PC 端全部历史对话与流式输出（Markdown、代码高亮复制、GFM 表格、LaTeX、折叠思考过程、工具调用卡片、Artifact 文档阅读），原位续聊、随时停止生成。
- **多设备连接与切换**：
  - 手机端支持保存并一键切换多台 PC 主机；
  - PC 端支持多部手机同时在线配对与实时同步，并在控制面板或手机端集中管理/断开设备。
- **双端实时审批与交互卡片**（基于 Antigravity 官方 `PreToolUse` Hook：[`hooks.json`](file:///d:/bridge2phone/pc-plugin/hooks.json)）：
  - **命令与文件审批**（`run_command` / `write_file` / `edit_file` / `delete_file`）：支持「允许」「始终允许」「拒绝」及「转电脑原生弹窗」。
  - **带选项追问**（`ask_question`）：支持单选/多选、`推荐` 徽标、自定义补充输入与「转电脑」。
  - **实施计划确认**（`plan_review`）：支持展开阅读完整 Markdown 计划、填写修改建议、一键「批准执行」或「退回修改」。
  - **PC 侧边栏 & 浏览器同步**：既可在手机端操作，也可在 Antigravity 内置侧边栏面板（[`sidecars/panel/`](file:///d:/bridge2phone/pc-plugin/sidecars/panel/sidecar.json)）或 PC 浏览器控制面板（`http://127.0.0.1:8765`）同时点击，任意一端处理后另一端自动同步消除。
- **远程文件与工作区管理**：浏览 PC 磁盘/目录、新建文件夹与创建工作区，真实同步 PC 模型列表（含编排器 Neon/Carbon/Argon）与推理强度、单对话本地权限及上下文/Token 配额状态。

---

## 目录结构

- [`protocol/`](file:///d:/bridge2phone/protocol/src/index.ts) — 共享 REST、WebSocket 与领域模型定义（`@bridge2phone/protocol`）
- [`pc-plugin/`](file:///d:/bridge2phone/pc-plugin/plugin.json) — PC 端 Antigravity 插件、MCP 服务、Bridge Server、`PreToolUse` Hook、Sidecar 面板与 Web 控制面板
- [`android-app/`](file:///d:/bridge2phone/android-app/app/build.gradle.kts) — 原生 Android 客户端（Kotlin + Jetpack Compose，Anthropic 暖色圆润双主题 + 分级质感触感）
- [`docs/PHASE1_CAPABILITY_MATRIX.md`](file:///d:/bridge2phone/docs/PHASE1_CAPABILITY_MATRIX.md) — 接口实测能力矩阵与协议说明

---

## 快速开始

### 1. 安装 / 更新为 Antigravity 插件（含 Hook 与侧边栏面板）

```powershell
powershell -ExecutionPolicy Bypass -File d:\bridge2phone\pc-plugin\install-plugin.ps1
```

安装后重启（或重新加载）Antigravity，即可在右侧辅助面板 **`+` 菜单** 中直接打开 **Bridge2Phone** 面板。

### 2. 启动 PC 端 Bridge Server

```powershell
node --experimental-strip-types d:\bridge2phone\pc-plugin\server\src\index.ts
```

启动后也可在 PC 浏览器打开 `http://127.0.0.1:8765`（仅限本机回环访问，展示扫码配对二维码、6 位配对码、局域网 IP、已配对设备与双端审批卡片）。

### 3. Android 客户端与虚拟机调试

- 调试包位置：[`app-debug.apk`](file:///d:/bridge2phone/android-app/app/build/outputs/apk/debug/app-debug.apk)
- **Android 模拟器连接**：在 App 连接页点击 **「模拟器直连 (10.0.2.2:8765)」**，输入 PC 控制面板中的 6 位配对码即可完成配对。
- **真机局域网连接**：手机与 PC 处于同一局域网时，直接点击 **「扫描 PC 二维码」** 对准 PC 控制面板二维码即可自动配对。

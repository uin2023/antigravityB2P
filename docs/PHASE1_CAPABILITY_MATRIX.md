# Phase 1: Antigravity 接口探明与共享协议定稿

## 1. 已确认的用户偏好

- **主题模式**：浅色（暖纸感 `#FAF9F5`）+ 深色（暖炭黑 `#191918`）双模式，支持跟随系统与手动切换，统一陶土橙 `#D97757` / `#E08666` 强调色。
- **配对方式**：支持手动输入 `IP:Port` + PC 端 Web 控制面板生成二维码扫码配对。
- **二维码 URI 规范**：`bridge2phone://pair?v=1&host=<lan-ip>&port=<port>&code=<6-digit-or-token>`，由 [`buildPairingQrUri`](file:///d:/bridge2phone/protocol/src/index.ts) 与 [`parsePairingQrUri`](file:///d:/bridge2phone/protocol/src/index.ts) 统一编解码。

---

## 2. 本机实测验证结果

### 2.1 `product.v1.ConversationService`（已实测连通）

通过本机环境变量 `ANTIGRAVITY_LS_ADDRESS` 与 `x-antigravity-csrf-token` 实测调用 `POST http://$ANTIGRAVITY_LS_ADDRESS/product.v1.ConversationService/ListConversations`，返回真实对话对象，包含：
- `id`: 对话 UUID
- `metadata`: `createTime`、`projectId`、`rootConversationId`（及可选 `environmentId`、`parentConversationId`、`tags`）
- `annotations`: `title`（及可选 `tags`、`archived`、`pinned`、`starred`、`conversationGroupId`）
- `state`: `summary`、`runState`（`RUN_STATE_IDLE` / `RUN_STATE_RUNNING` / `RUN_STATE_CANCELLING`）、`updateTime`

已确认的 `ConversationService` 方法（来自 `conversations` skill）：
- `ListConversations`
- `GetConversation`
- `CreateConversation`（支持 `projectId`、`title`、`model`、`tags`、`prompt`）
- `UpdateConversation`（支持 `title`、`archived`、`pinned`、`starred`、`tags`、`conversationGroupId`）
- `DeleteConversation`

### 2.2 Transcript 实时日志结构（已实测验证）

实测读取 `<appDataDir>\brain\<conversation-id>\.system_generated\logs\transcript.jsonl`（与 `transcript_full.jsonl`），确认每行 JSON 包含以下字段：
- `step_index` (number)
- `source` (`"USER_EXPLICIT"` | `"MODEL"` | `"SYSTEM"`)
- `type` (`"USER_INPUT"` | `"PLANNER_RESPONSE"` | `"GENERIC"` | `"SYSTEM_MESSAGE"`)
- `status` (`"RUNNING"` | `"DONE"` | `"ERROR"`)
- `created_at` (ISO 8601)
- `model`（例如 `"gemini-4-neon-medium"`）
- `input_tokens`、`cache_read_tokens`、`output_tokens`
- `thinking`（模型思考过程文本）
- `tool_calls`（`[{ name, args }]`）
- `content`（正文内容；当字段过长时 `transcript.jsonl` 附带 `truncated_fields`，完整内容在 `transcript_full.jsonl`）

---

## 3. 能力矩阵与透明兜底策略

Bridge Server 通过 `GET /api/v1/capabilities` 下发 `ServerCapabilities`，Android 端根据能力标志动态渲染交互控件，**不伪造任何虚假状态或配额数据**：

| 功能域 | 真实数据源 / 接口 | Phase 2 实现方式 | 能力标志 (`ServerCapabilities`) |
| :--- | :--- | :--- | :--- |
| 对话列表与元数据同步 | `ConversationService/ListConversations` & `GetConversation` | 定时/事件驱动同步 + WS `conversation_list_updated` | `canListConversations` |
| 创建新对话（含工作区） | `ConversationService/CreateConversation` | 直接调用官方 RPC 并推送新对话事件 | `canCreateConversation` |
| 管理对话（重命名/置顶/星标/归档/删除） | `ConversationService/UpdateConversation` & `DeleteConversation` | 直接调用官方 RPC 并实时广播 | `canListConversations` |
| 对话内容与流式增量同步 | `transcript.jsonl` + `transcript_full.jsonl` | 文件增量监听（Offset Watcher）+ 解析 `thinking` / `tool_calls` / `markdown` | `canStreamTranscript` |
| 向已有对话继续发送消息 / 取消运行 | 待 Phase 2 结合 Antigravity 官方 CLI/SDK 或本地适配确认 | 若本地官方接口支持直发则直连；否则在能力标志中如实标记 | `canContinueConversation`, `canCancelRun` |
| 真实模型与推理强度列表 | 从 `transcript.jsonl` 历史 `model` 字段 + 本地配置读取 | 动态聚合本机实际出现/配置的模型与强度档位，可配置同步 | `canSwitchModel` |
| 单对话本地权限控制 | 对应 Antigravity 全局/项目设置策略 | 读取当前权限并支持会话级/项目级桥接策略同步 | `canSwitchPermissions` |
| 远程类文件管理器（浏览磁盘/新建目录/建工作区） | PC 本地文件系统（Node.js `fs/promises`） | 受控盘符根目录 + 路径规范化校验 + 面包屑 + `mkdir` | `canBrowseFilesystem` |
| 上下文余量显示 | `transcript.jsonl` 中最新 `input_tokens + cache_read_tokens + output_tokens` | 与模型上下文窗口上限对比计算 `ContextUsage` | —（随消息实时下发） |
| 账户 Token 用量与刷新倒计时 | Antigravity 本地状态或 Bridge 会话累计统计 | 优先读取本机公开配额状态；若本地未暴露倒计时字段，则标注 `source: "bridge-session"` 或 `"unavailable"` | `hasLiveQuotaRefresh` |

---

## 4. Phase 1 交付物清单

- [protocol/package.json](file:///d:/bridge2phone/protocol/package.json)
- [protocol/tsconfig.json](file:///d:/bridge2phone/protocol/tsconfig.json)
- [protocol/src/types.ts](file:///d:/bridge2phone/protocol/src/types.ts)
- [protocol/src/rest.ts](file:///d:/bridge2phone/protocol/src/rest.ts)
- [protocol/src/ws.ts](file:///d:/bridge2phone/protocol/src/ws.ts)
- [protocol/src/index.ts](file:///d:/bridge2phone/protocol/src/index.ts)
- [docs/PHASE1_CAPABILITY_MATRIX.md](file:///d:/bridge2phone/docs/PHASE1_CAPABILITY_MATRIX.md)

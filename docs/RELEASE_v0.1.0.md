# Bridge2Phone v0.1.0 正式发布

将 **PC 端 Antigravity** 无缝延伸到 **Android 手机端** 的全双工远程桥接伴侣：支持局域网扫码配对、多设备连接、双端实时审批与选项交互、Markdown/LaTeX 富文本同步以及 Windows 静默开机自启。

---

## 核心亮点

- **全双工实时对话与富文本同步**
  - 原位同步 PC 端全部历史对话与流式输出，支持 Markdown、代码高亮一键复制、GFM 表格、LaTeX 公式、可折叠思考过程、工具调用详情及 Artifact 文档阅读。
  - 支持随时中止生成（Stop）、搜索对话、按工作区过滤、置顶、星标、归档与删除。
- **双端实时审批与交互卡片**（基于 Antigravity 官方 `PreToolUse` Hook）
  - **终端命令与工作区外文件审批**（`run_command` / `write_file` / `edit_file` / `delete_file`）：手机端直接点「允许 / 始终允许 / 拒绝」，支持「转电脑原生弹窗」。
  - **带选项追问卡片**（`ask_question`）：支持单选、多选、`推荐` 徽标、自定义补充输入与「转电脑」。
  - **实施计划确认卡片**（`plan_review`）：支持展开阅读完整 Markdown 计划、填写修改建议、一键「批准执行」或「退回修改」。
  - **PC 侧边栏 & 浏览器同步**：手机端、Antigravity 内置侧边栏面板与 PC 浏览器控制面板（`http://127.0.0.1:8765`）同时显示待处理卡片，任一端点击后另一端立即同步消除。
- **多设备连接与主机切换**
  - Android 端支持保存多台 PC 主机并一键切换，支持查看当前 PC 在线设备数并远程断开任意已配对设备。
  - PC 端支持多部手机同时扫码连接、实时广播同步状态。
- **远程 PC 文件管理、模型与配额**
  - 浏览 PC 磁盘与目录、新建文件夹与创建工作区。
  - 实时同步 PC 端可用模型（含编排器 Neon / Carbon / Argon）与推理强度、单对话本地权限、上下文窗口剩余环形图与账户 Token 配额倒计时。
- **后台托管与开机自启**
  - 支持 Antigravity Sidecar 侧边栏自动拉起，以及 Windows 无黑框静默开机自启；独立启动时自动兜底扫描本地历史记录并在 Antigravity 启动后自动回环认领。

---

## 发布附件说明

| 文件 | 说明 | 适用平台 |
| :--- | :--- | :--- |
| `Bridge2Phone-v0.1.0.apk` | 已签名 Android 安装包（Release 构建） | Android 8.0+ (API 26+) |
| `Bridge2Phone-pc-plugin-v0.1.0.zip` | PC 端 Antigravity 插件、Bridge Server 与开机自启脚本包 | Windows 10/11 (Node.js 22+) |
| `SHA256SUMS.txt` | 安装包与插件压缩包 SHA-256 校验值 | 通用 |

---

## 快速上手

### 1. 安装 PC 端插件并启用后台自启

在仓库根目录或解压后的 `pc-plugin` 目录运行一次（无需管理员权限）：

```powershell
powershell -ExecutionPolicy Bypass -File d:\bridge2phone\pc-plugin\enable-autostart.ps1
```

该脚本会自动完成：
1. 安装 Antigravity 插件（含 `PreToolUse` Hook 与内置侧边栏面板）；
2. 添加 Windows 开机静默自启快捷方式；
3. 立即在后台拉起 Bridge2Phone 服务（日志位于 `%USERPROFILE%\.bridge2phone\bridge-server.log`）。

> 如需取消开机自启并停止后台服务，运行：
> `powershell -ExecutionPolicy Bypass -File d:\bridge2phone\pc-plugin\disable-autostart.ps1`

### 2. 打开 PC 控制面板

- **浏览器方式**：访问 [http://127.0.0.1:8765](http://127.0.0.1:8765)（仅限本机回环访问）。
- **Antigravity 内置方式**：重启或重载 Antigravity 后，在右侧辅助面板 **`+` 菜单** 中打开 **Bridge2Phone**。

### 3. 安装手机端并扫码配对

1. 在 Android 手机安装 `Bridge2Phone-v0.1.0.apk`（首次安装需允许浏览器/文件管理器安装未知应用）。
2. 确保手机与 PC 处于同一局域网，打开 App 点击 **「扫描 PC 二维码」** 对准 PC 控制面板二维码即可完成配对。
3. 若使用 Android 模拟器调试，可点击 **「模拟器直连 (10.0.2.2:8765)」** 并输入 6 位配对码。

---

## 支持的交互与审批矩阵

| 场景 | Hook / 来源 | 手机端操作 | 电脑端同步 |
| :--- | :--- | :--- | :--- |
| 非沙盒命令 (`run_command`) | `PreToolUse` | 拒绝 / 始终允许 / 允许 / 转电脑 | Sidecar 面板 & 浏览器面板同步 |
| 外部文件写入 (`write_file`) | `PreToolUse` | 拒绝 / 始终允许 / 允许 / 转电脑 | Sidecar 面板 & 浏览器面板同步 |
| 外部文件编辑 (`edit_file`) | `PreToolUse` | 拒绝 / 始终允许 / 允许 / 转电脑 | Sidecar 面板 & 浏览器面板同步 |
| 外部文件删除 (`delete_file`) | `PreToolUse` | 拒绝 / 始终允许 / 允许 / 转电脑 | Sidecar 面板 & 浏览器面板同步 |
| 带选项追问 (`ask_question`) | `PreToolUse` | 单选 / 多选 / 补充输入 / 提交 / 转电脑 | Sidecar 面板 & 浏览器面板同步 |
| 实施计划确认 (`plan_review`) | Transcript 解析 | 查看全文 / 修改意见 / 批准执行 / 退回修改 | 与 Antigravity 原生 Proceed 同步 |

---

## 常见问题

- **手机端扫码后提示连接失败？**
  - 检查手机与 PC 是否在同一局域网（非访客隔离网络），以及 Windows 防火墙是否放行了 Node.js 的 `8765` 端口入站连接；可在 PC 控制面板下拉切换正确的局域网网卡 IP。
- **如何查看或重置已配对设备？**
  - 可在 PC 控制面板直接点击设备旁的「断开」，或在手机端右上角设备管理抽屉中管理/移除已配对设备。

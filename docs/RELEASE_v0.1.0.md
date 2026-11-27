<div align="center">

<h2>Bridge2Phone v0.1.0 · 正式发布</h2>
<p>把电脑上的 Antigravity，装进口袋里 —— 全双工实时同步、双端审批与选项交互、多设备连接与开机自启</p>

</div>

---

## 核心亮点

- **全双工实时对话与富文本同步**：原位同步 PC 端全部历史对话与流式输出，支持 Markdown、代码高亮一键复制、GFM 表格、LaTeX 公式、可折叠思考过程、工具调用详情及 Artifact 文档阅读。
- **双端实时审批与交互卡片**（基于 Antigravity 官方 `PreToolUse` Hook）：
  - **命令与文件审批**（`run_command` / `write_file` / `edit_file` / `delete_file`）：手机端直接点「允许 / 始终允许 / 拒绝」，支持一键「转电脑」。
  - **带选项追问卡片**（`ask_question`）：支持单选、多选、`推荐` 徽标、自定义补充输入与「转电脑」。
  - **实施计划确认卡片**（`plan_review`）：支持展开阅读完整 Markdown 计划、填写修改建议、一键「批准执行」或「退回修改」。
  - **PC 侧边栏 & 浏览器同步**：手机端、Antigravity 内置侧边栏面板与 PC 浏览器控制面板（`http://127.0.0.1:8765`）同时显示待处理卡片，任一端点击后另一端立即同步消除。
- **多设备连接与主机切换**：Android 端支持保存并一键切换多台 PC 主机；PC 端支持多部手机同时在线配对、实时广播与远程断开。
- **远程 PC 文件管理、模型与配额**：浏览磁盘目录、新建文件夹与创建工作区，实时同步 PC 模型（含编排器 Neon / Carbon / Argon）、推理强度与 Token 配额倒计时。
- **后台托管与开机自启**：支持 Sidecar 侧边栏自动拉起与 Windows 无黑框静默开机自启；独立启动时自动扫描本地历史记录兜底，Antigravity 启动后自动回环认领。

---

## 界面预览

<table>
  <tr>
    <td align="center" width="25%">
      <img src="https://raw.githubusercontent.com/uin2023/antigravityB2P/main/docs/images/approval-permission.png" alt="命令与文件审批" width="100%" /><br/>
      <sub><b>命令 / 文件审批</b></sub>
    </td>
    <td align="center" width="25%">
      <img src="https://raw.githubusercontent.com/uin2023/antigravityB2P/main/docs/images/approval-question.png" alt="带选项追问卡片" width="100%" /><br/>
      <sub><b>带选项追问</b></sub>
    </td>
    <td align="center" width="25%">
      <img src="https://raw.githubusercontent.com/uin2023/antigravityB2P/main/docs/images/approval-plan.png" alt="计划确认卡片" width="100%" /><br/>
      <sub><b>实施计划待批准</b></sub>
    </td>
    <td align="center" width="25%">
      <img src="https://raw.githubusercontent.com/uin2023/antigravityB2P/main/docs/images/devices-manager.png" alt="多设备管理" width="100%" /><br/>
      <sub><b>多设备管理</b></sub>
    </td>
  </tr>
</table>

---

## 发布附件

| 文件 | 说明 | 适用平台 |
| :--- | :--- | :--- |
| `Bridge2Phone-v0.1.0.apk` | 已签名 Android 安装包（Release 构建） | Android 8.0+ (API 26+) |
| `Bridge2Phone-pc-plugin-v0.1.0.zip` | PC 端 Antigravity 插件、Bridge Server 与开机自启脚本包 | Windows 10/11 (Node.js 22+) |
| `SHA256SUMS.txt` | 安装包与插件压缩包 SHA-256 校验值 | 通用 |

---

## 3 步快速安装使用

1. **安装 PC 端插件并开启后台自启**（解压插件包或进入仓库后在 PowerShell 运行）：
   ```powershell
   powershell -ExecutionPolicy Bypass -File d:\bridge2phone\pc-plugin\enable-autostart.ps1
   ```
2. **打开 PC 控制面板**：浏览器访问 [http://127.0.0.1:8765](http://127.0.0.1:8765)，或重启 Antigravity 后在右侧辅助面板 **`+` 菜单 → Bridge2Phone** 打开。
3. **手机安装 `Bridge2Phone-v0.1.0.apk` 并扫码配对**：确保手机与 PC 在同一局域网，点击 **「扫描 PC 二维码」** 即可连接。

> 如需取消开机自启并停止后台服务：`powershell -ExecutionPolicy Bypass -File d:\bridge2phone\pc-plugin\disable-autostart.ps1`

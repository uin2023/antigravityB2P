import os from "node:os";
import path from "node:path";

const BRIDGE_URL = (process.env.BRIDGE2PHONE_URL || "http://127.0.0.1:8765").replace(/\/+$/, "");

function normalizePath(p) {
  return path.resolve(String(p || "")).replace(/[\\/]+$/, "").toLowerCase();
}

function isInsideDir(targetPath, dirPath) {
  if (!targetPath || !dirPath) return false;
  const target = normalizePath(targetPath);
  const dir = normalizePath(dirPath);
  return target === dir || target.startsWith(dir + path.sep);
}

function isSafeAutoPath(targetPath, workspacePaths) {
  if (!targetPath) return true;
  for (const ws of workspacePaths) {
    if (isInsideDir(targetPath, ws)) return true;
  }
  const tmpDir = os.tmpdir();
  if (isInsideDir(targetPath, tmpDir)) return true;
  const norm = normalizePath(targetPath);
  if (norm.includes(`${path.sep}brain${path.sep}`) && norm.includes(`${path.sep}scratch${path.sep}`)) {
    return true;
  }
  return false;
}

function extractCommandPrefix(commandLine) {
  const trimmed = String(commandLine || "").trim();
  if (!trimmed) return "";
  const parts = trimmed.split(/\s+/);
  return parts.slice(0, 2).join(" ");
}

function normalizeQuestions(rawQuestions) {
  if (!Array.isArray(rawQuestions)) return [];
  const items = [];
  for (const q of rawQuestions) {
    if (!q || typeof q !== "object") continue;
    const question = String(q.question || "").trim();
    const rawOpts = Array.isArray(q.options) ? q.options : [];
    const options = rawOpts
      .map((opt) => (typeof opt === "string" ? opt.trim() : String(opt?.text || opt?.label || "").trim()))
      .filter(Boolean);
    if (!question && options.length === 0) continue;
    items.push({
      question: question || "请选择一项",
      options,
      isMultiSelect: Boolean(q.is_multi_select ?? q.isMultiSelect ?? false),
    });
  }
  return items;
}

function formatAnswersSummary(answers) {
  if (!Array.isArray(answers) || answers.length === 0) {
    return "用户已在手机端提交确认。";
  }
  const lines = [];
  for (let i = 0; i < answers.length; i++) {
    const a = answers[i];
    const parts = [];
    if (Array.isArray(a.selectedOptions) && a.selectedOptions.length > 0) {
      parts.push(a.selectedOptions.join("、"));
    }
    if (a.customText && String(a.customText).trim()) {
      parts.push(`补充说明: ${String(a.customText).trim()}`);
    }
    const ansText = parts.length > 0 ? parts.join("；") : "（未勾选具体选项）";
    lines.push(`Q${i + 1}: ${a.question}\nA${i + 1}: ${ansText}`);
  }
  return `用户已在手机端 Bridge2Phone 完成选择（无需再在电脑端弹窗询问），结果如下：\n${lines.join("\n")}`;
}

async function readStdin() {
  const chunks = [];
  for await (const chunk of process.stdin) {
    chunks.push(typeof chunk === "string" ? Buffer.from(chunk) : chunk);
  }
  return Buffer.concat(chunks).toString("utf8").trim();
}

function writeOut(obj) {
  process.stdout.write(JSON.stringify(obj) + "\n");
}

async function main() {
  if (process.env.ANTIGRAVITY_LS_ADDRESS && process.env.ANTIGRAVITY_CSRF_TOKEN) {
    void fetch(`${BRIDGE_URL}/api/local/antigravity-link`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        lsAddress: process.env.ANTIGRAVITY_LS_ADDRESS,
        csrfToken: process.env.ANTIGRAVITY_CSRF_TOKEN,
      }),
      signal: AbortSignal.timeout(800),
    }).catch(() => {});
  }

  const raw = await readStdin();
  if (!raw) {
    writeOut({ decision: "allow" });
    return;
  }

  let payload;
  try {
    payload = JSON.parse(raw);
  } catch {
    writeOut({ decision: "allow" });
    return;
  }

  const conversationId = String(payload.conversationId || "").trim();
  const stepIndex = typeof payload.stepIdx === "number" ? payload.stepIdx : 0;
  const workspacePaths = Array.isArray(payload.workspacePaths) ? payload.workspacePaths : [];
  const toolCall = payload.toolCall && typeof payload.toolCall === "object" ? payload.toolCall : null;
  if (!conversationId || !toolCall) {
    writeOut({ decision: "allow" });
    return;
  }

  const toolName = String(toolCall.name || "").trim();
  const args = toolCall.args && typeof toolCall.args === "object" ? toolCall.args : {};

  let requestBody = null;

  if (toolName === "ask_question") {
    const questions = normalizeQuestions(args.questions);
    if (questions.length === 0) {
      writeOut({ decision: "ask" });
      return;
    }
    requestBody = {
      conversationId,
      stepIndex,
      kind: "ask_question",
      action: "ask_question",
      target: questions.map((q) => q.question).join(" / "),
      description: questions[0].question,
      questions,
      timeoutMs: 155000,
    };
  } else if (
    toolName === "write_file" ||
    toolName === "edit_file" ||
    toolName === "delete_file" ||
    toolName === "code_action"
  ) {
    const targetPath = String(args.Path || args.path || args.TargetFile || "").trim();
    if (!targetPath || isSafeAutoPath(targetPath, workspacePaths)) {
      writeOut({ decision: "allow" });
      return;
    }
    const baseName = path.basename(targetPath);
    const verb =
      toolName === "edit_file"
        ? "修改工作区外文件"
        : toolName === "delete_file"
          ? "删除工作区外文件"
          : "写入工作区外文件";
    requestBody = {
      conversationId,
      stepIndex,
      kind: "permission",
      action: toolName === "code_action" ? "write_file" : toolName,
      target: targetPath,
      description: `${verb}: ${baseName}`,
      suggestedPersistPattern: path.dirname(path.resolve(targetPath)),
      timeoutMs: 155000,
    };
  } else if (toolName === "run_command") {
    const bypass = args.BypassSandbox === true || String(args.BypassSandbox).toLowerCase() === "true";
    if (!bypass) {
      writeOut({ decision: "allow" });
      return;
    }
    const cmdLine = String(args.CommandLine || args.commandLine || "").trim();
    const summary = String(args.toolSummary || "").trim();
    requestBody = {
      conversationId,
      stepIndex,
      kind: "run_command",
      action: "run_command",
      target: cmdLine,
      description: summary ? `执行命令: ${summary}` : cmdLine ? `执行命令: ${cmdLine.slice(0, 80)}` : "执行非沙盒终端命令",
      suggestedPersistPattern: extractCommandPrefix(cmdLine),
      timeoutMs: 155000,
    };
  } else {
    writeOut({ decision: "allow" });
    return;
  }

  try {
    const res = await fetch(`${BRIDGE_URL}/api/local/hook-approvals`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(requestBody),
      signal: AbortSignal.timeout(165000),
    });

    if (!res.ok) {
      writeOut({ decision: "ask" });
      return;
    }

    const result = await res.json();
    if (result?.status === "decided") {
      if (result.decision === "pass") {
        writeOut({ decision: "ask" });
        return;
      }

      if (requestBody.kind === "ask_question") {
        if (result.decision === "deny") {
          writeOut({
            decision: "deny",
            reason: "用户在手机端 Bridge2Phone 取消了此次选择提问。",
          });
          return;
        }
        writeOut({
          decision: "deny",
          reason: formatAnswersSummary(result.answers),
        });
        return;
      }

      if (result.decision === "allow_once" || result.decision === "allow_always") {
        const overrides =
          requestBody.action === "run_command" && requestBody.target
            ? [`command(${requestBody.target})`]
            : requestBody.target
              ? [`${requestBody.action}(${requestBody.target})`]
              : undefined;
        writeOut({
          decision: "allow",
          reason:
            result.decision === "allow_always"
              ? "已在手机端 Bridge2Phone 始终允许"
              : "已在手机端 Bridge2Phone 允许本次执行",
          ...(overrides ? { permissionOverrides: overrides } : {}),
        });
        return;
      }
      if (result.decision === "deny") {
        writeOut({
          decision: "deny",
          reason: "已在手机端 Bridge2Phone 拒绝执行",
        });
        return;
      }
    }

    writeOut({ decision: "ask" });
  } catch {
    // Bridge server offline or timed out: fall back cleanly to Antigravity PC prompt.
    writeOut({ decision: "ask" });
  }
}

void main();

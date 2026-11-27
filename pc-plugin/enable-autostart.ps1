$ErrorActionPreference = "Stop"

$ScriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path

# 1. Install / update Antigravity plugin (includes Hook + auto-starting Sidecar)
& powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $ScriptDir "install-plugin.ps1")
if ($LASTEXITCODE -ne 0) {
    throw "install-plugin.ps1 failed with exit code $LASTEXITCODE"
}

# 2. Register per-user Windows Startup shortcut (silent VBS launcher)
$StartupDir = [Environment]::GetFolderPath("Startup")
$ShortcutPath = Join-Path $StartupDir "Bridge2Phone.lnk"
$VbsPath = Join-Path $ScriptDir "start-bridge-hidden.vbs"

$wsh = New-Object -ComObject WScript.Shell
$shortcut = $wsh.CreateShortcut($ShortcutPath)
$shortcut.TargetPath = "$env:SystemRoot\System32\wscript.exe"
$shortcut.Arguments = "//B `"$VbsPath`""
$shortcut.WorkingDirectory = $ScriptDir
$shortcut.Description = "Bridge2Phone PC Bridge Background Service"
$shortcut.Save()

# 3. Restart any older Bridge2Phone background server and launch latest in background
$oldProcs = Get-CimInstance Win32_Process -Filter "Name = 'node.exe'" | Where-Object {
    $_.CommandLine -match "pc-plugin[\\/]server[\\/]src[\\/]index\.ts"
}
foreach ($p in $oldProcs) {
    Stop-Process -Id $p.ProcessId -Force -ErrorAction SilentlyContinue
}
Start-Sleep -Milliseconds 300
Start-Process -FilePath "$env:SystemRoot\System32\wscript.exe" -ArgumentList "//B `"$VbsPath`"" -WindowStyle Hidden

Write-Host ""
Write-Host "Bridge2Phone 插件与开机自启已配置完成：" -ForegroundColor Green
Write-Host "  - 开机自启快捷方式: $ShortcutPath"
Write-Host "  - 后台日志路径:     $env:USERPROFILE\.bridge2phone\bridge-server.log"
Write-Host "  - 本机控制面板:     http://127.0.0.1:8765"

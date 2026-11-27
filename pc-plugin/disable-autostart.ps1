$ErrorActionPreference = "Stop"

$StartupDir = [Environment]::GetFolderPath("Startup")
$ShortcutPath = Join-Path $StartupDir "Bridge2Phone.lnk"

if (Test-Path $ShortcutPath) {
    Remove-Item -Force $ShortcutPath
    Write-Host "Removed startup shortcut: $ShortcutPath"
} else {
    Write-Host "No startup shortcut found at: $ShortcutPath"
}

$procs = Get-CimInstance Win32_Process -Filter "Name = 'node.exe'" | Where-Object {
    $_.CommandLine -match "pc-plugin[\\/]server[\\/]src[\\/]index\.ts"
}
foreach ($p in $procs) {
    Stop-Process -Id $p.ProcessId -Force -ErrorAction SilentlyContinue
    Write-Host "Stopped Bridge2Phone background server PID=$($p.ProcessId)"
}

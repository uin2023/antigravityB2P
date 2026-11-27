$ErrorActionPreference = "Stop"

$SourceDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$TargetDir = Join-Path $env:USERPROFILE ".gemini\config\plugins\bridge2phone"

Write-Host "Installing Bridge2Phone plugin to $TargetDir ..."
New-Item -ItemType Directory -Force -Path $TargetDir | Out-Null

$ItemsToCopy = @("plugin.json", "mcp_config.json", "hooks.json", "hooks", "sidecars", "assets", "skills", "web-ui", "server")
foreach ($item in $ItemsToCopy) {
    $src = Join-Path $SourceDir $item
    if (Test-Path $src) {
        Copy-Item -Recurse -Force $src $TargetDir
    }
}

$PanelSidecarDir = Join-Path $TargetDir "sidecars\panel"
if (Test-Path $PanelSidecarDir) {
    $HintJson = @{ serverEntry = (Join-Path $SourceDir "server\src\index.ts") } | ConvertTo-Json
    Set-Content -Path (Join-Path $PanelSidecarDir "bridge-server-path.json") -Value $HintJson -Encoding UTF8
}

Write-Host "Bridge2Phone plugin installed. Note: protocol/ is referenced relative to the repo or copied if needed."
Write-Host "To run from the repo directly, execute: node --experimental-strip-types $SourceDir\server\src\index.ts"

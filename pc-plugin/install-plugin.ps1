$ErrorActionPreference = "Stop"

$SourceDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$TargetDir = Join-Path $env:USERPROFILE ".gemini\config\plugins\bridge2phone"

Write-Host "Installing Bridge2Phone plugin to $TargetDir ..."
New-Item -ItemType Directory -Force -Path $TargetDir | Out-Null

# Top-level manifest & config files
foreach ($file in @("plugin.json", "mcp_config.json", "hooks.json")) {
    $srcFile = Join-Path $SourceDir $file
    if (Test-Path $srcFile) {
        Copy-Item -Force $srcFile (Join-Path $TargetDir $file)
    }
}

# Sync non-server subdirectories cleanly without triggering PowerShell nested-folder copy quirks
foreach ($dir in @("assets", "hooks", "sidecars", "skills", "web-ui")) {
    $srcDir = Join-Path $SourceDir $dir
    $dstDir = Join-Path $TargetDir $dir
    if (Test-Path $srcDir) {
        # Remove any accidental nested duplicate directory from earlier Copy-Item runs
        $nested = Join-Path $dstDir $dir
        if (Test-Path $nested) {
            Remove-Item -Recurse -Force $nested -ErrorAction SilentlyContinue
        }
        New-Item -ItemType Directory -Force -Path $dstDir | Out-Null
        Get-ChildItem -Path $srcDir -Force | ForEach-Object {
            $childDst = Join-Path $dstDir $_.Name
            if ($_.PSIsContainer) {
                New-Item -ItemType Directory -Force -Path $childDst | Out-Null
                Copy-Item -Recurse -Force (Join-Path $_.FullName "*") $childDst
            } else {
                Copy-Item -Force $_.FullName $childDst
            }
        }
    }
}

# Sync server code while preserving installed node_modules
$srcServer = Join-Path $SourceDir "server"
$dstServer = Join-Path $TargetDir "server"
if (Test-Path $srcServer) {
    New-Item -ItemType Directory -Force -Path $dstServer | Out-Null
    $nestedServer = Join-Path $dstServer "server"
    if (Test-Path $nestedServer) {
        Remove-Item -Recurse -Force $nestedServer -ErrorAction SilentlyContinue
    }
    foreach ($subDir in @("src", "test")) {
        $s = Join-Path $srcServer $subDir
        $d = Join-Path $dstServer $subDir
        if (Test-Path $s) {
            if (Test-Path $d) { Remove-Item -Recurse -Force $d }
            Copy-Item -Recurse -Force $s $d
        }
    }
    foreach ($srvFile in @("package.json", "package-lock.json")) {
        $sf = Join-Path $srcServer $srvFile
        if (Test-Path $sf) {
            Copy-Item -Force $sf (Join-Path $dstServer $srvFile)
        }
    }
}

$PanelSidecarDir = Join-Path $TargetDir "sidecars\panel"
if (Test-Path $PanelSidecarDir) {
    $HintJson = @{ serverEntry = (Join-Path $SourceDir "server\src\index.ts") } | ConvertTo-Json
    Set-Content -Path (Join-Path $PanelSidecarDir "bridge-server-path.json") -Value $HintJson -Encoding UTF8
}

Write-Host "Bridge2Phone plugin installed cleanly to $TargetDir."
Write-Host "To run from the repo directly, execute: node --experimental-strip-types $SourceDir\server\src\index.ts"

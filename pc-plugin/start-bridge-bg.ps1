$ErrorActionPreference = "Stop"

$Port = if ($env:BRIDGE2PHONE_PORT) { [int]$env:BRIDGE2PHONE_PORT } else { 8765 }
$ScriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$ServerEntry = Join-Path $ScriptDir "server\src\index.ts"

# Exit quietly if already listening
$client = New-Object System.Net.Sockets.TcpClient
try {
    $iar = $client.BeginConnect("127.0.0.1", $Port, $null, $null)
    if ($iar.AsyncWaitHandle.WaitOne(300, $false) -and $client.Connected) {
        $client.EndConnect($iar)
        exit 0
    }
} catch {
    # Port not listening yet
} finally {
    $client.Dispose()
}

$LogDir = Join-Path $env:USERPROFILE ".bridge2phone"
New-Item -ItemType Directory -Force -Path $LogDir | Out-Null
$LogFile = Join-Path $LogDir "bridge-server.log"

$psi = New-Object System.Diagnostics.ProcessStartInfo
$psi.FileName = "node"
$psi.Arguments = "--experimental-strip-types `"$ServerEntry`""
$psi.WorkingDirectory = Split-Path -Parent $ServerEntry
$psi.UseShellExecute = $false
$psi.CreateNoWindow = $true
$psi.WindowStyle = [System.Diagnostics.ProcessWindowStyle]::Hidden
$psi.RedirectStandardOutput = $true
$psi.RedirectStandardError = $true

$proc = [System.Diagnostics.Process]::Start($psi)
if ($proc) {
    $stdoutTask = $proc.StandardOutput.ReadToEndAsync()
    $stderrTask = $proc.StandardError.ReadToEndAsync()
    "[$(Get-Date -Format 'yyyy-MM-dd HH:mm:ss')] Started Bridge2Phone server (PID=$($proc.Id))" | Out-File -FilePath $LogFile -Append -Encoding utf8
    $proc.WaitForExit()
    if ($stdoutTask.Result) { $stdoutTask.Result | Out-File -FilePath $LogFile -Append -Encoding utf8 }
    if ($stderrTask.Result) { $stderrTask.Result | Out-File -FilePath $LogFile -Append -Encoding utf8 }
}

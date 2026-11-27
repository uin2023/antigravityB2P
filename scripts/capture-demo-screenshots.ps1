$ErrorActionPreference = "Stop"

$SdkDir = "$env:LOCALAPPDATA\Android\Sdk"
$Adb = "$SdkDir\platform-tools\adb.exe"
$Emulator = "$SdkDir\emulator\emulator.exe"
$RepoDir = "d:\bridge2phone"
$OutDir = "$RepoDir\docs\images"
$DemoPort = 8766
$CtrlPort = 8767

New-Item -ItemType Directory -Force -Path $OutDir | Out-Null

# 1. Start isolated English demo mock server
Write-Host "[1/5] Starting isolated English demo server..."
$logOut = Join-Path $env:TEMP "b2p-demo-stdout.log"
$logErr = Join-Path $env:TEMP "b2p-demo-stderr.log"
$emuOut = Join-Path $env:TEMP "b2p-emu-stdout.log"
$emuErr = Join-Path $env:TEMP "b2p-emu-stderr.log"
Remove-Item -Force -ErrorAction SilentlyContinue $logOut, $logErr, $emuOut, $emuErr
$demoProc = Start-Process -FilePath "node" `
    -ArgumentList "--experimental-strip-types `"$RepoDir\scripts\demo-mock-server.mjs`"" `
    -RedirectStandardOutput $logOut -RedirectStandardError $logErr `
    -WindowStyle Hidden -PassThru

try {
    $pairingCode = $null
    for ($i = 0; $i -lt 30; $i++) {
        if (Test-Path $logOut) {
            $txt = Get-Content -Raw $logOut -ErrorAction SilentlyContinue
            if ($txt -match "DEMO_READY port=\d+ ctrl=\d+ code=(\d{6})") {
                $pairingCode = $Matches[1]
                break
            }
        }
        Start-Sleep -Milliseconds 300
    }
    if (-not $pairingCode) { throw "Demo server failed to start. Check $logErr" }
    Write-Host "      Demo server ready (port=$DemoPort, code=$pairingCode)"

    # 2. Ensure Android emulator is running
    Write-Host "[2/5] Checking Android emulator..."
    $devList = (& $Adb devices 2>$null) -join "`n"
    if (-not ($devList -match "(emulator-\d+)\s+device")) {
        Write-Host "      Booting Bridge2Phone_Pixel emulator (logs redirected)..."
        Start-Process -FilePath $Emulator -ArgumentList "-avd Bridge2Phone_Pixel -gpu auto" `
            -RedirectStandardOutput $emuOut -RedirectStandardError $emuErr -WindowStyle Hidden | Out-Null
        & $Adb wait-for-device
        $devList = (& $Adb devices 2>$null) -join "`n"
        if (-not ($devList -match "(emulator-\d+)\s+device")) {
            throw "No online emulator found after boot."
        }
    }
    $Serial = $Matches[1]
    for ($w = 0; $w -lt 60; $w++) {
        $boot = ("" + (& $Adb -s $Serial shell getprop sys.boot_completed 2>$null)).Trim()
        if ($boot -eq "1") { break }
        Start-Sleep -Seconds 2
    }
    Write-Host "      Emulator $Serial online and booted."

    & $Adb -s $Serial reverse tcp:$DemoPort tcp:$DemoPort | Out-Null
    & $Adb -s $Serial shell am force-stop com.bridge2phone.app | Out-Null
    & $Adb -s $Serial shell pm clear com.bridge2phone.app | Out-Null
    & $Adb -s $Serial shell am start -W -n com.bridge2phone.app/.MainActivity | Out-Null
    Start-Sleep -Seconds 2

    function Dump-UiXml {
        & $Adb -s $Serial shell uiautomator dump /sdcard/b2p_ui.xml | Out-Null
        $tmpXml = Join-Path $env:TEMP "b2p_ui.xml"
        & $Adb -s $Serial pull /sdcard/b2p_ui.xml $tmpXml | Out-Null
        return (Get-Content -Raw -Encoding UTF8 $tmpXml)
    }

    function Tap-Node([string]$xml, [string]$pattern) {
        if ($xml -match "$pattern[^>]*bounds=`"\[(\d+),(\d+)\]\[(\d+),(\d+)\]`"") {
            $cx = [math]::Round(([int]$Matches[1] + [int]$Matches[3]) / 2)
            $cy = [math]::Round(([int]$Matches[2] + [int]$Matches[4]) / 2)
            & $Adb -s $Serial shell input tap $cx $cy
            return $true
        }
        return $false
    }

    function Save-Screen([string]$name) {
        & $Adb -s $Serial shell screencap -p "/sdcard/$name" | Out-Null
        & $Adb -s $Serial pull "/sdcard/$name" (Join-Path $OutDir $name) | Out-Null
        Write-Host "      Captured $name"
    }

    # 3. Switch to Dark mode and pair using numeric Manual IP fields (10.0.2.2 : 8766 + 6-digit code)
    Write-Host "[3/5] Pairing app with English demo server..."
    $xml = Dump-UiXml
    [void](Tap-Node $xml 'text="深色"')
    Start-Sleep -Milliseconds 400

    $xml = Dump-UiXml
    $editMatches = [regex]::Matches($xml, 'class="android\.widget\.EditText"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"')
    if ($editMatches.Count -lt 3) {
        throw "Expected at least 3 EditTexts on ConnectScreen, found $($editMatches.Count)"
    }

    # Port field (index 1)
    $portBox = $editMatches[1]
    $px = [math]::Round(([int]$portBox.Groups[1].Value + [int]$portBox.Groups[3].Value) / 2)
    $py = [math]::Round(([int]$portBox.Groups[2].Value + [int]$portBox.Groups[4].Value) / 2)
    & $Adb -s $Serial shell input tap $px $py
    Start-Sleep -Milliseconds 250
    & $Adb -s $Serial shell input keyevent 123 # MOVE_END
    1..5 | ForEach-Object { & $Adb -s $Serial shell input keyevent 67 } # DEL
    & $Adb -s $Serial shell input text "$DemoPort"
    Start-Sleep -Milliseconds 250

    # Pairing code field (index 2)
    $codeBox = $editMatches[2]
    $cx = [math]::Round(([int]$codeBox.Groups[1].Value + [int]$codeBox.Groups[3].Value) / 2)
    $cy = [math]::Round(([int]$codeBox.Groups[2].Value + [int]$codeBox.Groups[4].Value) / 2)
    & $Adb -s $Serial shell input tap $cx $cy
    Start-Sleep -Milliseconds 250
    & $Adb -s $Serial shell input text "$pairingCode"
    Start-Sleep -Milliseconds 300
    & $Adb -s $Serial shell input keyevent 4 # hide soft keyboard
    Start-Sleep -Milliseconds 400

    $xml2 = Dump-UiXml
    if (-not (Tap-Node $xml2 'text="手动连接"')) {
        throw "Could not find 手动连接 button"
    }
    Start-Sleep -Seconds 3

    # 4. Capture all 8 real English demo screenshots
    Write-Host "[4/5] Capturing 8 real English demo screenshots..."
    Invoke-RestMethod -Method Post -Uri "http://127.0.0.1:$CtrlPort/trigger" -ContentType "application/json" -Body '{"type":"permission"}' | Out-Null
    Start-Sleep -Seconds 2
    Save-Screen "approval-permission.png"
    $xml = Dump-UiXml; [void](Tap-Node $xml 'text="允许"'); Start-Sleep -Seconds 1

    Invoke-RestMethod -Method Post -Uri "http://127.0.0.1:$CtrlPort/trigger" -ContentType "application/json" -Body '{"type":"question"}' | Out-Null
    Start-Sleep -Seconds 2
    Save-Screen "approval-question.png"
    $xml = Dump-UiXml; [void](Tap-Node $xml 'text="取消"'); Start-Sleep -Seconds 1

    Invoke-RestMethod -Method Post -Uri "http://127.0.0.1:$CtrlPort/trigger" -ContentType "application/json" -Body '{"type":"plan"}' | Out-Null
    Start-Sleep -Seconds 2
    Save-Screen "approval-plan.png"
    $xml = Dump-UiXml; [void](Tap-Node $xml 'text="查看全文"'); Start-Sleep -Seconds 1
    Save-Screen "plan-reader.png"
    & $Adb -s $Serial shell input keyevent 4; Start-Sleep -Milliseconds 800
    $xml = Dump-UiXml; [void](Tap-Node $xml 'text="批准执行"'); Start-Sleep -Milliseconds 1200

    # Open model bar & dropdown
    $xml = Dump-UiXml
    if (Tap-Node $xml 'content-desc="模型与强度"') {
        Start-Sleep -Milliseconds 700
        $xml = Dump-UiXml
    }
    [void](Tap-Node $xml 'text="Gemini 4 Neon"'); Start-Sleep -Milliseconds 900
    Save-Screen "chat-models.png"
    & $Adb -s $Serial shell input keyevent 4; Start-Sleep -Milliseconds 600
    $xml = Dump-UiXml; [void](Tap-Node $xml 'content-desc="模型与强度"'); Start-Sleep -Milliseconds 500

    # Drawer & Quota
    $xml = Dump-UiXml; [void](Tap-Node $xml 'content-desc="打开对话列表"'); Start-Sleep -Seconds 1
    Save-Screen "drawer-quota.png"

    # Device manager (from drawer)
    $xml = Dump-UiXml; [void](Tap-Node $xml 'content-desc="设备管理"'); Start-Sleep -Seconds 1
    Save-Screen "devices-manager.png"
    & $Adb -s $Serial shell input keyevent 4; Start-Sleep -Milliseconds 700

    # Workspace picker (re-open drawer -> tap 创建工作区)
    $xml = Dump-UiXml; [void](Tap-Node $xml 'content-desc="打开对话列表"'); Start-Sleep -Milliseconds 800
    $xml = Dump-UiXml; [void](Tap-Node $xml 'content-desc="创建工作区"'); Start-Sleep -Milliseconds 1500
    Save-Screen "workspace-explorer.png"

    Write-Host "[5/5] ALL 8 REAL ENGLISH DEMO SCREENSHOTS CAPTURED TO $OutDir"
} finally {
    if ($demoProc -and -not $demoProc.HasExited) { Stop-Process -Id $demoProc.Id -Force -ErrorAction SilentlyContinue }
    Remove-Item -Force -ErrorAction SilentlyContinue $logOut, $logErr
}

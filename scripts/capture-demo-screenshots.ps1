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
$logOut = Join-Path $env:TEMP "b2p-demo-stdout.log"
$logErr = Join-Path $env:TEMP "b2p-demo-stderr.log"
Remove-Item -Force -ErrorAction SilentlyContinue $logOut, $logErr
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
    Write-Host "Demo server ready (port=$DemoPort, code=$pairingCode)"

    # 2. Ensure Android emulator is running
    $devList = & $Adb devices 2>$null
    $emuProc = $null
    if (-not ($devList -match "emulator-\d+\s+device")) {
        Write-Host "Starting Bridge2Phone_Pixel emulator..."
        $emuProc = Start-Process -FilePath $Emulator -ArgumentList "-avd Bridge2Phone_Pixel -gpu auto" -PassThru
        & $Adb wait-for-device
        while ((& $Adb shell getprop sys.boot_completed 2>$null).Trim() -ne "1") {
            Start-Sleep -Seconds 2
        }
    }

    & $Adb reverse tcp:$DemoPort tcp:$DemoPort | Out-Null
    & $Adb shell am force-stop com.bridge2phone.app | Out-Null
    & $Adb shell pm clear com.bridge2phone.app | Out-Null
    & $Adb shell am start -n com.bridge2phone.app/.MainActivity | Out-Null
    Start-Sleep -Seconds 2

    function Dump-UiXml {
        & $Adb shell uiautomator dump /sdcard/b2p_ui.xml | Out-Null
        $tmpXml = Join-Path $env:TEMP "b2p_ui.xml"
        & $Adb pull /sdcard/b2p_ui.xml $tmpXml | Out-Null
        return (Get-Content -Raw -Encoding UTF8 $tmpXml)
    }

    function Tap-Node([string]$xml, [string]$pattern) {
        if ($xml -match "$pattern[^>]*bounds=`"\[(\d+),(\d+)\]\[(\d+),(\d+)\]`"") {
            $cx = [math]::Round(([int]$Matches[1] + [int]$Matches[3]) / 2)
            $cy = [math]::Round(([int]$Matches[2] + [int]$Matches[4]) / 2)
            & $Adb shell input tap $cx $cy
            return $true
        }
        return $false
    }

    function Save-Screen([string]$name) {
        & $Adb shell screencap -p "/sdcard/$name" | Out-Null
        & $Adb pull "/sdcard/$name" (Join-Path $OutDir $name) | Out-Null
        Write-Host "Captured $name"
    }

    # 3. Pair emulator with Demo Server (127.0.0.1:8766)
    $xml = Dump-UiXml
    if (Tap-Node $xml 'text="10\.0\.2\.2:8765"|text="模拟器直连') {
        Start-Sleep -Milliseconds 400
    }
    # Fill host = 127.0.0.1, port = 8766, code = $pairingCode via Connect screen fields
    if ($xml -match 'class="android\.widget\.EditText"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"') {
        $matchesAll = [regex]::Matches($xml, 'class="android\.widget\.EditText"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"')
        if ($matchesAll.Count -ge 3) {
            foreach ($idx in @(0,1,2)) {
                $m = $matchesAll[$idx]
                $cx = [math]::Round(([int]$m.Groups[1].Value + [int]$m.Groups[3].Value) / 2)
                $cy = [math]::Round(([int]$m.Groups[2].Value + [int]$m.Groups[4].Value) / 2)
                & $Adb shell input tap $cx $cy
                Start-Sleep -Milliseconds 150
                & $Adb shell input keyevent KEYCODE_MOVE_END
                1..24 | ForEach-Object { & $Adb shell input keyevent KEYCODE_DEL }
                $val = switch ($idx) { 0 { "127.0.0.1" } 1 { "$DemoPort" } 2 { $pairingCode } }
                & $Adb shell input text $val
            }
            $xml2 = Dump-UiXml
            [void](Tap-Node $xml2 'text="连接|配对|立即连接"')
            Start-Sleep -Seconds 3
        }
    }

    # 4. Capture all 8 real English demo screenshots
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
    & $Adb shell input keyevent 4; Start-Sleep -Milliseconds 700
    $xml = Dump-UiXml; [void](Tap-Node $xml 'text="批准执行"'); Start-Sleep -Seconds 1

    # Model dropdown
    $xml = Dump-UiXml; [void](Tap-Node $xml 'text="Gemini 4 Neon"'); Start-Sleep -Seconds 1
    Save-Screen "chat-models.png"
    & $Adb shell input keyevent 4; Start-Sleep -Milliseconds 600

    # Device manager
    $xml = Dump-UiXml; [void](Tap-Node $xml 'content-desc="设备管理"|content-desc="Device"'); Start-Sleep -Seconds 1
    Save-Screen "devices-manager.png"
    & $Adb shell input keyevent 4; Start-Sleep -Milliseconds 600

    # Drawer & Workspace picker
    $xml = Dump-UiXml; [void](Tap-Node $xml 'content-desc="菜单"|content-desc="Menu"'); Start-Sleep -Seconds 1
    Save-Screen "drawer-quota.png"
    $xml = Dump-UiXml; [void](Tap-Node $xml 'content-desc="选择工作区"|content-desc="工作区"'); Start-Sleep -Seconds 1
    Save-Screen "workspace-explorer.png"

    Write-Host "ALL 8 REAL ENGLISH DEMO SCREENSHOTS CAPTURED TO $OutDir"
} finally {
    if ($demoProc -and -not $demoProc.HasExited) { Stop-Process -Id $demoProc.Id -Force -ErrorAction SilentlyContinue }
    Remove-Item -Force -ErrorAction SilentlyContinue $logOut, $logErr
}

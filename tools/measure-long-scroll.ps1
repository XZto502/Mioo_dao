param(
    [string]$Serial,
    [string]$ThreadId = "69655993",
    [int]$Windows = 12,
    [int]$Swipes = 20,
    [switch]$ReverseBurst,
    [string]$OutputDir = "app/build/perf-run/before",
    [string]$Adb = (Join-Path $env:LOCALAPPDATA "Android\Sdk\platform-tools\adb.exe")
)

$ErrorActionPreference = "Stop"
$Package = "com.mioo.dao.beta"
if (-not (Test-Path -LiteralPath $Adb)) { throw "adb not found: $Adb" }
if (!$Serial) {
    $devices = @(& $Adb devices | Where-Object { $_ -match "\sdevice$" })
    if ($devices.Count -ne 1) { throw "Specify one connected device" }
    $Serial = ($devices[0] -split "\s+")[0]
}
$Root = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
$TargetDir = Join-Path $Root $OutputDir
New-Item -ItemType Directory -Force -Path $TargetDir | Out-Null
if ($Windows -lt 1 -or $Swipes -lt 1) { throw "Positive window and swipe counts required" }

function Invoke-AdbText([string[]]$CommandParts) {
    $lines = & $Adb -s $Serial @CommandParts 2>&1
    if ($LASTEXITCODE -ne 0) { throw "adb failed: $($CommandParts -join ' ')`n$($lines -join "`n")" }
    return ($lines -join "`n")
}

function Get-Foreground {
    $window = Invoke-AdbText @("shell", "dumpsys", "window")
    $match = [regex]::Match($window, "mCurrentFocus=Window\{[^}]*\s([\w.]+)/([\w.$]+)")
    if ($match.Success) { return "$($match.Groups[1].Value)/$($match.Groups[2].Value)" }
    return ""
}

function Assert-TargetForeground([string]$Stage) {
    $focused = Get-Foreground
    if (-not $focused.StartsWith("$Package/", [StringComparison]::Ordinal)) {
        throw "Stopped at ${Stage}: target app left foreground (focused: '$focused')."
    }
}

function Get-Memory {
    $dump = Invoke-AdbText @("shell", "dumpsys", "meminfo", $Package)
    $pss = $null
    $heap = $null
    if ($dump -match "(?m)^\s*TOTAL\s+(\d+)") { $pss = [int64]$Matches[1] }
    if ($dump -match "(?m)^\s*Java Heap:\s*(\d+)") { $heap = [int64]$Matches[1] }
    return [pscustomobject]@{ PssKb = $pss; JavaHeapKb = $heap }
}

$startedAt = Get-Date
$safeThreadId = [regex]::Replace($ThreadId, '[^0-9A-Za-z_-]', '')
$runName = "long-scroll_${safeThreadId}_$($startedAt.ToString('yyyyMMdd_HHmmss'))"
$RunDir = Join-Path $TargetDir $runName
New-Item -ItemType Directory -Force -Path $RunDir | Out-Null
$meta = [ordered]@{
    Package = $Package
    ThreadId = $ThreadId
    StartedAt = $startedAt.ToString('o')
    Windows = $Windows
    SwipesPerWindow = $Swipes
    Gesture = if ($ReverseBurst) {
        "x=540, alternate 2050->620 and 620->2050 every two swipes, 180ms, 80ms pause"
    } else {
        "x=540, forward half the windows, reverse half, 2050->620 and 620->2050, 650ms, 350ms pause"
    }
    ScreenResolution = (Invoke-AdbText @("shell", "wm", "size")).Trim()
    AppVersion = ((Invoke-AdbText @("shell", "dumpsys", "package", $Package) | Select-String 'versionName=' | Select-Object -First 1).ToString().Trim())
}
$meta | ConvertTo-Json -Depth 4 | Set-Content -LiteralPath (Join-Path $RunDir "metadata.json") -Encoding utf8

Assert-TargetForeground "on startup"
if (!$meta.ScreenResolution.Contains("1080x2400")) { throw "This gesture sequence is calibrated for 1080x2400" }
$tree = Invoke-AdbText @("exec-out","uiautomator","dump","/dev/tty")
if (!$tree.Contains("No.$ThreadId") -or !$tree.Contains('com.mioo.dao.beta')) { throw "Open the first page of No.$ThreadId in Beta first" }
$initialMemory = Get-Memory
$windowCount = $Windows
$duration = if ($ReverseBurst) { 180 } else { 650 }
$pause = if ($ReverseBurst) { 80 } else { 350 }
$windowRows = [System.Collections.Generic.List[object]]::new()
for ($window = 1; $window -le $windowCount; $window++) {
    Assert-TargetForeground "before window $window"
    $windowStart = Get-Date
    $memBefore = Get-Memory
    $null = Invoke-AdbText @("shell", "dumpsys", "gfxinfo", $Package, "reset")
    $directionUp = $window -le [math]::Ceiling($windowCount / 2)
    $gestureNo = 0
    while ($gestureNo -lt $Swipes) {
        Assert-TargetForeground "window $window gesture $($gestureNo + 1)"
        if ($ReverseBurst) { $directionUp = ($gestureNo % 4) -lt 2 }
        if ($directionUp) { $y1 = 2050; $y2 = 620 } else { $y1 = 620; $y2 = 2050 }
        $null = Invoke-AdbText @("shell", "input", "swipe", "540", "$y1", "540", "$y2", "$duration")
        $gestureNo++
        Start-Sleep -Milliseconds $pause
    }
    if ($ReverseBurst) { Start-Sleep -Seconds 1 }
    Assert-TargetForeground "after window $window gestures"
    $raw = Invoke-AdbText @("shell", "dumpsys", "gfxinfo", $Package, "framestats")
    $rawPath = Join-Path $RunDir ("window_{0:D2}_framestats.txt" -f $window)
    Set-Content -LiteralPath $rawPath -Value $raw -Encoding utf8
    $memAfter = Get-Memory
    $frameCount = [int][regex]::Match($raw, 'Total frames rendered: (\d+)').Groups[1].Value
    $jankCount = [int][regex]::Match($raw, 'Janky frames: (\d+)').Groups[1].Value
    if ($frameCount -eq 0) { throw "No app frames measured" }
    $view = Invoke-AdbText @("exec-out","uiautomator","dump","/dev/tty")
    if (!$view.Contains('thread_reading_list')) { throw "Reading list not visible after window $window" }
    # Use the full window. Android only retains the most recent ~120 individual frame rows.
    $result = [pscustomobject]@{
        Forward = if ($ReverseBurst) { $null } else { $directionUp }
        FirstVisible = [regex]::Match($view, 'text="No\.(\d+)"').Groups[1].Value
        Frames = $frameCount
        Janky = $jankCount
        JankPercent = [math]::Round(100 * $jankCount / $frameCount, 2)
        WindowP50 = [int][regex]::Match($raw, '50th percentile: (\d+)ms').Groups[1].Value
        WindowP90 = [int][regex]::Match($raw, '90th percentile: (\d+)ms').Groups[1].Value
        WindowP95 = [int][regex]::Match($raw, '95th percentile: (\d+)ms').Groups[1].Value
        WindowP99 = [int][regex]::Match($raw, '99th percentile: (\d+)ms').Groups[1].Value
        MissedDeadlines = [int][regex]::Match($raw, 'Number Frame deadline missed: (\d+)').Groups[1].Value
        Window = $window
        Phase = if ($window -le [Math]::Ceiling($windowCount / 3.0)) { "early" } elseif ($window -le [Math]::Ceiling(2 * $windowCount / 3.0)) { "middle" } else { "late" }
        StartedAt = $windowStart.ToString('o')
        ElapsedSeconds = [Math]::Round(((Get-Date) - $windowStart).TotalSeconds, 2)
        GestureCount = $gestureNo
        PssBeforeKb = $memBefore.PssKb
        PssAfterKb = $memAfter.PssKb
        JavaHeapBeforeKb = $memBefore.JavaHeapKb
        JavaHeapAfterKb = $memAfter.JavaHeapKb
        RawFile = [IO.Path]::GetFileName($rawPath)
    }
    $windowRows.Add($result)
    $result | ConvertTo-Json -Compress | Add-Content -LiteralPath (Join-Path $RunDir "windows.jsonl") -Encoding utf8
    Write-Host ("Window {0}/{1}: {2} frames, P95 {3} ms, jank {4}%" -f $window, $windowCount, $frameCount, $result.WindowP95, $result.JankPercent)
}
$windowRows | Export-Csv -NoTypeInformation -Encoding utf8 -LiteralPath (Join-Path $RunDir "windows.csv")
$total = ($windowRows | Measure-Object Frames -Sum).Sum
$janky = ($windowRows | Measure-Object Janky -Sum).Sum
$summary = [ordered]@{
    Package = $Package
    ThreadId = $ThreadId
    StartedAt = $startedAt.ToString('o')
    FinishedAt = (Get-Date).ToString('o')
    WindowCount = $windowRows.Count
    TotalFrames = $total
    JankyFrames = $janky
    JankPercent = [math]::Round(100 * $janky / $total, 3)
    InitialPssKb = $initialMemory.PssKb
    InitialJavaHeapKb = $initialMemory.JavaHeapKb
}
$summary | ConvertTo-Json | Set-Content -LiteralPath (Join-Path $RunDir "summary.json") -Encoding utf8
Write-Host "Summary saved to $RunDir"
Write-Host ($summary | ConvertTo-Json)

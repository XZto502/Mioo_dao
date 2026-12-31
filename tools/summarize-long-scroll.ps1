# Recompute percentiles from the full per-window histograms. Individual frame
# records are a rolling sample, so use them only to estimate the display rate.
$ErrorActionPreference = "Stop"
$root = Join-Path $PSScriptRoot "../app/build/perf-run"
$folders = Get-ChildItem $root -Filter windows.csv -Recurse |
    Group-Object { $_.Directory.Parent.Name } |
    ForEach-Object { $_.Group | Sort-Object LastWriteTime -Descending | Select-Object -First 1 } |
    Sort-Object LastWriteTime
if (!$folders) { throw "No completed scroll measurements in $root" }
function Get-ScrollStatistics($Name,$windows) {
    if (!$windows.Count) { return }
    $frames = ($windows | Measure-Object Frames -Sum).Sum
    $jank = ($windows | Measure-Object Janky -Sum).Sum
    $bins = @{}
    $rates = [System.Collections.Generic.List[int]]::new()
    $missed = ($windows | Measure-Object MissedDeadlines -Sum).Sum
    foreach ($row in $windows) {
        $detail=Get-Content -LiteralPath $row.Path
        $line=$detail | Where-Object { $_ -match '^HISTOGRAM:' } | Select-Object -First 1
        $header=$detail | Where-Object { $_ -match '^Flags,.*FrameInterval,' } | Select-Object -First 1
        if ($header) {
            $field=[array]::IndexOf($header.Split(','),'FrameInterval')
            foreach ($sample in $detail) {
                if ($sample -notmatch '^0,\d+,') {continue}
                $interval=[long]($sample.Split(',')[$field])
                if ($interval -gt 0) {$rates.Add([math]::Round(1000000000/$interval))}
            }
        }
        foreach ($entry in [regex]::Matches($line,'(\d+)ms=(\d+)')) {
            $bins[[int]$entry.Groups[1].Value] += [int]$entry.Groups[2].Value
        }
    }
    $histogramFrames = ($bins.Values | Measure-Object -Sum).Sum
    $from32=0; $from50=0; $cum=0; $p50=$null; $p90=$null; $p95=$null; $p99=$null
    foreach ($t in $bins.Keys | Sort-Object) {
        $cum+=$bins[$t]
        if ($cum -ge 0.50*$histogramFrames -and !$p50) {$p50=$t}
        if ($cum -ge 0.90*$histogramFrames -and !$p90) {$p90=$t}
        if ($cum -ge 0.95*$histogramFrames -and !$p95) {$p95=$t}
        if ($cum -ge 0.99*$histogramFrames -and !$p99) {$p99=$t}
        if($t -ge 32){$from32+=$bins[$t]}
        if($t -ge 50){$from50+=$bins[$t]}
    }
    if ($histogramFrames -ne $frames) { throw "Incomplete frame histogram: $Name" }
    [PSCustomObject]@{
        Run=$Name; Frames=$frames; Hist=$histogramFrames; Janky=$jank; Rate=[math]::Round(100*$jank/$frames,3)
        Hz=($rates | Group-Object | Sort-Object Count -Descending | Select-Object -First 1).Name
        Missed=$missed; P50=$p50; P90=$p90; P95=$p95; P99=$p99; M32=$from32; M50=$from50
        Start=[math]::Round($windows[0].PssBeforeKb/1024,1)
        Peak=[math]::Round(($windows|Measure-Object PssAfterKb -Maximum).Maximum/1024,1)
        End=[math]::Round($windows[-1].PssAfterKb/1024,1)
        HeapBeforeEnd=[math]::Round($windows[-1].JavaHeapBeforeKb/1024,1)
    }
}
$runs=@{}
$stats = @(foreach ($file in $folders) {
    $runName = $file.Directory.Parent.Name
    $rows = @(Import-Csv $file.FullName | ForEach-Object { $_ | Add-Member -PassThru -NotePropertyName Path -NotePropertyValue (Join-Path $file.DirectoryName $_.RawFile) })
    $runs[$runName]=$rows
    Get-ScrollStatistics $runName $rows
    foreach ($phase in 'early','middle','late') {
        if ($rows.Count -ge 6) { Get-ScrollStatistics ("$runName-"+$phase) @($rows | Where-Object Phase -eq $phase) }
    }
})
foreach($name in $runs.Keys) {
    if ($runs[$name] -and $runs["$name-warm"]) { $stats+= Get-ScrollStatistics ("$name-all") ($runs[$name]+$runs["$name-warm"]) }
}
$stats | Export-Csv -Path (Join-Path $root "comparison.csv") -NoTypeInformation -Encoding utf8
$stats | ConvertTo-Csv -NoTypeInformation

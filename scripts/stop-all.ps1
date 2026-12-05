# stop-all.ps1 - Stop the website services that were started by start-all.ps1.
#
# Usage:  powershell -ExecutionPolicy Bypass -File D:\workBuddyCache\webSite\scripts\stop-all.ps1
#
# Only touches the processes listening on the website ports. Docker containers
# (MySQL / Redis / Kafka) are left running.

$ports = 8080, 8081, 8082, 8083, 9000, 5173
foreach ($p in $ports) {
    $conns = Get-NetTCPConnection -LocalPort $p -State Listen -ErrorAction SilentlyContinue
    if (-not $conns) {
        Write-Host "[idle]   port $p"
        continue
    }
    foreach ($pid_ in ($conns | Select-Object -Unique OwningProcess | ForEach-Object { $_.OwningProcess })) {
        $proc = Get-Process -Id $pid_ -ErrorAction SilentlyContinue
        if ($proc) {
            Stop-Process -Id $pid_ -Force -ErrorAction SilentlyContinue
            Write-Host "[stop]   port $p  ($($proc.ProcessName), pid $pid_)"
        }
    }
}

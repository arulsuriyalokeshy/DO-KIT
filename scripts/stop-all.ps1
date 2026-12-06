$ProjectRoot = Split-Path -Parent $PSScriptRoot
$PidFile = Join-Path $ProjectRoot ".dokit-runtime\pids.json"

if (Test-Path $PidFile) {
    $entries = Get-Content $PidFile -Raw | ConvertFrom-Json
    foreach ($entry in $entries) {
        try {
            $proc = Get-Process -Id $entry.pid -ErrorAction SilentlyContinue
            if ($proc) {
                Stop-Process -Id $entry.pid -Force -ErrorAction SilentlyContinue
                Write-Host "Stopped $($entry.name) (PID $($entry.pid))"
            }
        } catch { }
    }
    Remove-Item $PidFile -Force -ErrorAction SilentlyContinue
}

# Also clean up any processes bound to DOKit ports (8080-8085, 5173)
$Ports = @(8080, 8081, 8082, 8083, 8084, 8085, 5173)
foreach ($port in $Ports) {
    $conns = Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue
    foreach ($c in $conns) {
        if ($c.OwningProcess -gt 0) {
            Stop-Process -Id $c.OwningProcess -Force -ErrorAction SilentlyContinue
            Write-Host "Freed port $port (PID $($c.OwningProcess))"
        }
    }
}

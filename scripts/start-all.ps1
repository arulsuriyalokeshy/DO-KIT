 param(
    [switch]$SkipBuild
)

$ErrorActionPreference = "Stop"
$ProjectRoot = Split-Path -Parent $PSScriptRoot
$RuntimeDir = Join-Path $ProjectRoot ".dokit-runtime"
$LogsDir = Join-Path $RuntimeDir "logs"
$DataDir = Join-Path $RuntimeDir "data"
$StorageDir = Join-Path $RuntimeDir "storage"
$PidFile = Join-Path $RuntimeDir "pids.json"

New-Item -ItemType Directory -Force -Path $LogsDir, $DataDir, $StorageDir | Out-Null

# Stop any previously running DOKit services first
$StopScript = Join-Path $PSScriptRoot "stop-all.ps1"
if (Test-Path $StopScript) {
    & $StopScript | Out-Null
}

if (-not $SkipBuild) {
    Write-Host "[1/3] Building all backend microservices with Maven..." -ForegroundColor Cyan
    Push-Location $ProjectRoot
    try {
        & mvn package -DskipTests
        if ($LASTEXITCODE -ne 0) {
            throw "Maven build failed with exit code $LASTEXITCODE"
        }
    } finally {
        Pop-Location
    }
}

$FrontendDir = Join-Path $ProjectRoot "dokit-frontend"
if (-not (Test-Path (Join-Path $FrontendDir "node_modules"))) {
    Write-Host "[2/3] Installing React frontend dependencies..." -ForegroundColor Cyan
    Push-Location $FrontendDir
    try {
        & npm install
        if ($LASTEXITCODE -ne 0) {
            throw "npm install failed"
        }
    } finally {
        Pop-Location
    }
}

$env:DOKIT_DATA_DIR = $DataDir -replace '\\', '/'
$env:DOKIT_STORAGE_PATH = $StorageDir -replace '\\', '/'

$Services = @(
    @{ Name = "auth-service";        Port = 8081; Jar = "auth-service\target\auth-service-1.0.0.jar" },
    @{ Name = "metadata-service";    Port = 8083; Jar = "metadata-service\target\metadata-service-1.0.0.jar" },
    @{ Name = "notification-service";Port = 8085; Jar = "notification-service\target\notification-service-1.0.0.jar" },
    @{ Name = "processing-service";  Port = 8084; Jar = "processing-service\target\processing-service-1.0.0.jar" },
    @{ Name = "file-upload-service"; Port = 8082; Jar = "file-upload-service\target\file-upload-service-1.0.0.jar" },
    @{ Name = "api-gateway";         Port = 8080; Jar = "api-gateway\target\api-gateway-1.0.0.jar" }
)

Write-Host "[3/3] Starting DOKit microservices (No-Docker standalone mode)..." -ForegroundColor Cyan
$Pids = @()

foreach ($svc in $Services) {
    $JarPath = Join-Path $ProjectRoot $svc.Jar
    if (-not (Test-Path $JarPath)) {
        throw "JAR not found: $JarPath. Run without -SkipBuild first."
    }
    $OutLog = Join-Path $LogsDir "$($svc.Name).out.log"
    $ErrLog = Join-Path $LogsDir "$($svc.Name).err.log"

    $proc = Start-Process -FilePath "java" `
        -ArgumentList "-Xms128m", "-Xmx512m", "-jar", $JarPath `
        -WorkingDirectory $ProjectRoot `
        -RedirectStandardOutput $OutLog `
        -RedirectStandardError $ErrLog `
        -WindowStyle Hidden `
        -PassThru

    $Pids += @{ name = $svc.Name; port = $svc.Port; pid = $proc.Id }
    Write-Host "  -> Started $($svc.Name) (PID $($proc.Id), Port $($svc.Port))"
}

# Start Vite Frontend
$UiOut = Join-Path $LogsDir "dokit-frontend.out.log"
$UiErr = Join-Path $LogsDir "dokit-frontend.err.log"
$npmCmd = (Get-Command npm.cmd -ErrorAction SilentlyContinue).Source
if (-not $npmCmd) { $npmCmd = "npm" }

$uiProc = Start-Process -FilePath $npmCmd `
    -ArgumentList "run", "dev", "--", "--port", "5173" `
    -WorkingDirectory $FrontendDir `
    -RedirectStandardOutput $UiOut `
    -RedirectStandardError $UiErr `
    -WindowStyle Hidden `
    -PassThru

$Pids += @{ name = "dokit-frontend"; port = 5173; pid = $uiProc.Id }
Write-Host "  -> Started dokit-frontend (PID $($uiProc.Id), Port 5173)"

$Pids | ConvertTo-Json | Set-Content -Path $PidFile -Encoding UTF8

Write-Host "`nWaiting for services to pass health checks..." -ForegroundColor Yellow
$Deadline = (Get-Date).AddSeconds(180)
$Pending = [System.Collections.Generic.List[hashtable]]::new()
foreach ($s in $Services) { $Pending.Add($s) }

while ($Pending.Count -gt 0 -and (Get-Date) -lt $Deadline) {
    Start-Sleep -Seconds 3
    for ($i = $Pending.Count - 1; $i -ge 0; $i--) {
        $s = $Pending[$i]
        try {
            $resp = Invoke-RestMethod -Uri "http://127.0.0.1:$($s.Port)/actuator/health" -TimeoutSec 4 -ErrorAction Stop
            if ($resp.status -eq "UP") {
                Write-Host "  [UP] $($s.Name) on :$($s.Port)" -ForegroundColor Green
                $Pending.RemoveAt($i)
            }
        } catch {
            # still booting
        }
    }
}

if ($Pending.Count -gt 0) {
    Write-Warning "Some services did not report UP within 180s:"
    foreach ($s in $Pending) {
        Write-Warning "  - $($s.Name) (see $LogsDir\$($s.Name).out.log)"
    }
    exit 1
}

# Wait briefly for Vite frontend if still warming up
$UiDeadline = (Get-Date).AddSeconds(20)
$UiReady = $false
while (-not $UiReady -and (Get-Date) -lt $UiDeadline) {
    try {
        $r = Invoke-WebRequest -Uri "http://127.0.0.1:5173" -UseBasicParsing -TimeoutSec 2 -ErrorAction Stop
        if ($r.StatusCode -eq 200) { $UiReady = $true }
    } catch {
        Start-Sleep -Seconds 1
    }
}
if ($UiReady) {
    Write-Host "  [UP] dokit-frontend on :5173" -ForegroundColor Green
} else {
    Write-Warning "dokit-frontend did not respond on :5173 within 20s (see $UiOut)"
}

Write-Host "`nAll DOKit services are UP and running!" -ForegroundColor Green
Write-Host "  Dashboard UI : http://localhost:5173"
Write-Host "  API Gateway  : http://localhost:8080"
Write-Host "  Logs Folder  : $LogsDir"
Write-Host "  To stop all  : .\scripts\stop-all.ps1"
exit 0

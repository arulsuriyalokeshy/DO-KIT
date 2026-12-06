$ErrorActionPreference = "Stop"
$Gateway = "http://127.0.0.1:8080"
$Frontend = "http://127.0.0.1:5173"

function Assert-True($cond, $msg) {
    if (-not $cond) { throw "ASSERTION FAILED: $msg" }
}

Write-Host "=== DOKit Live End-to-End Verification ===" -ForegroundColor Cyan

# 0. Verify React frontend is reachable and serving HTML + proxying /api
Write-Host "[0] Verifying React frontend and Vite API proxy..."
$UiResp = Invoke-WebRequest -Uri $Frontend -UseBasicParsing -TimeoutSec 5
Assert-True ($UiResp.StatusCode -eq 200 -and $UiResp.Content -match "DOKit") "Frontend UI check failed"
try {
    Invoke-RestMethod -Uri "$Frontend/api/documents" -Method Get -ErrorAction Stop
    throw "Expected 401 via Vite proxy"
} catch {
    $proxyStatus = $_.Exception.Response.StatusCode.value__
    Assert-True ($proxyStatus -eq 401) "Expected 401 via Vite proxy, got $proxyStatus"
}
Write-Host "  OK (Frontend 200 & Vite -> Gateway proxy verified)" -ForegroundColor Green

# 1. Verify unauthenticated request is blocked by Gateway
Write-Host "[1] Verifying Gateway rejects unauthenticated access..."
try {
    Invoke-RestMethod -Uri "$Gateway/api/documents" -Method Get -ErrorAction Stop
    throw "Expected 401 Unauthorized"
} catch {
    $status = $_.Exception.Response.StatusCode.value__
    Assert-True ($status -eq 401) "Expected 401, got $status"
    Write-Host "  OK (401 Unauthorized)" -ForegroundColor Green
}

# 2. Register & Login
$Email = "e2e_$(Get-Random)@dokit.ai"
$RegBody = @{ email = $Email; password = "Password123!"; fullName = "E2E Verifier" } | ConvertTo-Json
Write-Host "[2] Registering user $Email via Gateway..."
$RegResp = Invoke-RestMethod -Uri "$Gateway/api/auth/register" -Method Post -ContentType "application/json" -Body $RegBody
Assert-True ($RegResp.success -eq $true) "Register failed"
$Token = $RegResp.data.accessToken
$RefreshToken = $RegResp.data.refreshToken
Assert-True (-not [string]::IsNullOrWhiteSpace($Token)) "Access token missing"
Write-Host "  OK (User ID: $($RegResp.data.user.id))" -ForegroundColor Green

$Headers = @{ Authorization = "Bearer $Token" }

# 3. Verify /api/auth/me & Refresh token
Write-Host "[3] Verifying /api/auth/me and token refresh..."
$MeResp = Invoke-RestMethod -Uri "$Gateway/api/auth/me" -Method Get -Headers $Headers
Assert-True ($MeResp.data.email -eq $Email) "Email mismatch in /me"
$RefreshResp = Invoke-RestMethod -Uri "$Gateway/api/auth/refresh" -Method Post -ContentType "application/json" -Body (@{ refreshToken = $RefreshToken } | ConvertTo-Json)
Assert-True ($RefreshResp.success -eq $true) "Refresh failed"
Write-Host "  OK" -ForegroundColor Green

# 4. Upload document via multipart form
Write-Host "[4] Uploading sample document via Gateway -> File Upload Service..."
$TempTxt = Join-Path $env:TEMP "dokit-e2e-sample.txt"
@"
DOKit AI-Powered Document Intelligence Platform Verification.

Apache Kafka provides event-driven communication across microservices.
Spring Cloud Gateway enforces JWT authentication and sliding-window rate limiting.
Apache Tika extracts document text and Apache PDFBox generates analytical PDF reports.
"@ | Set-Content -Path $TempTxt -Encoding UTF8

$Boundary = [System.Guid]::NewGuid().ToString()
$LF = "`r`n"
$FileBytes = [System.IO.File]::ReadAllBytes($TempTxt)
$BodyLines = (
    "--$Boundary",
    "Content-Disposition: form-data; name=`"file`"; filename=`"dokit-e2e-sample.txt`"",
    "Content-Type: text/plain",
    "",
    [System.Text.Encoding]::UTF8.GetString($FileBytes),
    "--$Boundary--"
) -join $LF

$UploadResp = Invoke-RestMethod -Uri "$Gateway/api/documents/upload" -Method Post `
    -Headers $Headers -ContentType "multipart/form-data; boundary=$Boundary" -Body $BodyLines
Assert-True ($UploadResp.success -eq $true) "Upload failed"
$DocId = $UploadResp.data.documentId
Write-Host "  OK (Document ID: $DocId)" -ForegroundColor Green

# 5. Poll status until COMPLETED
Write-Host "[5] Polling document status until COMPLETED..."
$Status = ""
for ($i = 0; $i -lt 20; $i++) {
    $StResp = Invoke-RestMethod -Uri "$Gateway/api/documents/$DocId/status" -Method Get -Headers $Headers
    $Status = $StResp.data.status
    if ($Status -eq "COMPLETED" -or $Status -eq "FAILED") { break }
    Start-Sleep -Milliseconds 500
}
Assert-True ($Status -eq "COMPLETED") "Expected COMPLETED, got $Status"
Write-Host "  OK (Status: $Status)" -ForegroundColor Green

# 6. Check metadata, keywords, summary, history, extracted text
Write-Host "[6] Verifying metadata stats, history timeline, and extracted text..."
$DocResp = Invoke-RestMethod -Uri "$Gateway/api/documents/$DocId" -Method Get -Headers $Headers
Assert-True ($DocResp.data.wordCount -gt 20) "Expected wordCount > 20, got $($DocResp.data.wordCount)"
Assert-True (-not [string]::IsNullOrWhiteSpace($DocResp.data.topKeywords)) "Keywords empty"
Assert-True (-not [string]::IsNullOrWhiteSpace($DocResp.data.summary)) "Summary empty"

$HistResp = Invoke-RestMethod -Uri "$Gateway/api/documents/$DocId/history" -Method Get -Headers $Headers
Assert-True ($HistResp.data.Count -ge 3) "Expected >=3 history entries, got $($HistResp.data.Count)"

$TextResp = Invoke-RestMethod -Uri "$Gateway/api/documents/$DocId/text" -Method Get -Headers $Headers
Assert-True ($TextResp.data -match "Apache PDFBox") "Extracted text missing expected phrase"
Write-Host "  OK (Words: $($DocResp.data.wordCount), Keywords: $($DocResp.data.topKeywords))" -ForegroundColor Green

# 7. Download PDF Report
Write-Host "[7] Downloading generated PDF report..."
$OutPdf = Join-Path $env:TEMP "dokit-e2e-report.pdf"
Invoke-WebRequest -Uri "$Gateway/api/documents/$DocId/report" -Headers $Headers -OutFile $OutPdf
$PdfBytes = [System.IO.File]::ReadAllBytes($OutPdf)
$PdfHeader = [System.Text.Encoding]::ASCII.GetString($PdfBytes, 0, 5)
Assert-True ($PdfHeader -eq "%PDF-") "Downloaded report is not a valid PDF (header=$PdfHeader)"
Write-Host "  OK (PDF size: $($PdfBytes.Length) bytes)" -ForegroundColor Green

# 8. Check notifications & mark as read
Write-Host "[8] Checking Notification Service..."
$NotifList = @()
for ($i = 0; $i -lt 10; $i++) {
    $Notifs = Invoke-RestMethod -Uri "$Gateway/api/notifications" -Method Get -Headers $Headers
    $NotifList = @($Notifs.data)
    if ($NotifList.Count -ge 1) { break }
    Start-Sleep -Milliseconds 300
}
Assert-True ($NotifList.Count -ge 1) "Expected >=1 notification (raw=$($Notifs | ConvertTo-Json -Compress))"
$NotifId = $NotifList[0].id
Invoke-RestMethod -Uri "$Gateway/api/notifications/$NotifId/read" -Method Put -Headers $Headers | Out-Null
$Unread = Invoke-RestMethod -Uri "$Gateway/api/notifications/unread/count" -Method Get -Headers $Headers
Assert-True ($Unread.data -eq 0) "Expected 0 unread notifications after markRead, got $($Unread.data)"
Write-Host "  OK" -ForegroundColor Green

# 9. Test Retry & Delete
Write-Host "[9] Testing retry and delete..."
$RetryResp = Invoke-RestMethod -Uri "$Gateway/api/documents/$DocId/retry" -Method Post -Headers $Headers
Assert-True ($RetryResp.success -eq $true) "Retry failed"
Start-Sleep -Seconds 2
Invoke-RestMethod -Uri "$Gateway/api/documents/$DocId" -Method Delete -Headers $Headers | Out-Null
Write-Host "  OK" -ForegroundColor Green

# 10. Cleanup temp files & Logout
Remove-Item $TempTxt, $OutPdf -Force -ErrorAction SilentlyContinue
Invoke-RestMethod -Uri "$Gateway/api/auth/logout" -Method Post -Headers $Headers | Out-Null

Write-Host "`nALL END-TO-END CHECKS PASSED!" -ForegroundColor Green

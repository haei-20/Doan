# Bật backend và mở ra Internet qua ngrok để điện thoại dùng 4G gọi được API.
#
# Cách dùng (PowerShell, tại thư mục repo):
#   .\run-public.ps1                      # lấy domain từ api.baseUrl trong local.properties
#   .\run-public.ps1 -Domain ten.ngrok-free.app
#   .\run-public.ps1 -NgrokPath D:\tools\ngrok.exe   # chỉ rõ file ngrok.exe
#
# Máy tính phải bật suốt lúc điện thoại đi test. Đóng cửa sổ này (hoặc Ctrl+C) là tắt ngrok;
# backend chạy ở cửa sổ riêng, đóng cửa sổ đó để tắt backend.

param(
    [string]$Domain,
    [int]$Port = 8000,
    [string]$NgrokPath
)

$ErrorActionPreference = "Stop"
$root = $PSScriptRoot

# 1. Domain ngrok
if (-not $Domain) {
    $props = Join-Path $root "local.properties"
    if (Test-Path $props) {
        $line = Get-Content $props | Where-Object { $_ -match '^\s*api\.baseUrl\s*=' } | Select-Object -First 1
        if ($line -match 'https://([^/\s]+ngrok[^/\s]*)') {
            $Domain = $Matches[1]
        }
    }
}
if (-not $Domain) {
    Write-Host "Chưa có domain ngrok. Đặt api.baseUrl=https://<domain>.ngrok-free.app/ trong local.properties" -ForegroundColor Red
    Write-Host "hoặc chạy: .\run-public.ps1 -Domain <domain>.ngrok-free.app" -ForegroundColor Red
    exit 1
}

# 2. ngrok: ưu tiên -NgrokPath, rồi %LOCALAPPDATA%\ngrok\ngrok.exe (bản tải từ ngrok.com),
#    rồi lệnh ngrok trong PATH, cuối cùng bản cài bằng winget
$ngrok = $NgrokPath
if (-not $ngrok) {
    $local = Join-Path $env:LOCALAPPDATA "ngrok\ngrok.exe"
    if (Test-Path $local) { $ngrok = $local }
}
if (-not $ngrok) {
    $ngrok = (Get-Command ngrok -ErrorAction SilentlyContinue).Source
}
if (-not $ngrok) {
    $ngrok = Get-ChildItem "$env:LOCALAPPDATA\Microsoft\WinGet\Packages\Ngrok.Ngrok*\ngrok.exe" -ErrorAction SilentlyContinue |
        Select-Object -First 1 -ExpandProperty FullName
}
if (-not $ngrok) {
    Write-Host "Không tìm thấy ngrok. Cài bằng: winget install Ngrok.Ngrok" -ForegroundColor Red
    exit 1
}

# 3. PostgreSQL (dịch vụ Windows, thường tự chạy)
$pg = Get-Service "postgresql*" -ErrorAction SilentlyContinue | Select-Object -First 1
if ($pg -and $pg.Status -ne "Running") {
    Write-Host "PostgreSQL ($($pg.Name)) đang tắt, thử bật..." -ForegroundColor Yellow
    Start-Service $pg.Name
}

# 4. Backend (cửa sổ riêng)
$backend = Join-Path $root "backend"
$python = Join-Path $backend ".venv\Scripts\python.exe"
if (-not (Test-Path $python)) {
    Write-Host "Không thấy $python (môi trường ảo của backend)" -ForegroundColor Red
    exit 1
}

$running = $false
try {
    Invoke-WebRequest "http://127.0.0.1:$Port/health" -UseBasicParsing -TimeoutSec 2 | Out-Null
    $running = $true
} catch { }

if ($running) {
    Write-Host "Backend đã chạy sẵn ở cổng $Port" -ForegroundColor Green
} else {
    Write-Host "Bật backend ở cổng $Port (cửa sổ mới)..."
    Start-Process -FilePath $python -WorkingDirectory $backend `
        -ArgumentList "-m", "uvicorn", "app.main:app", "--host", "127.0.0.1", "--port", "$Port"

    $ok = $false
    for ($i = 0; $i -lt 30 -and -not $ok; $i++) {
        Start-Sleep -Seconds 1
        try {
            Invoke-WebRequest "http://127.0.0.1:$Port/health" -UseBasicParsing -TimeoutSec 2 | Out-Null
            $ok = $true
        } catch { }
    }
    if (-not $ok) {
        Write-Host "Backend không lên sau 30 giây, xem lỗi ở cửa sổ backend" -ForegroundColor Red
        exit 1
    }
    Write-Host "Backend đã chạy" -ForegroundColor Green
}

# 5. ngrok (chạy ở cửa sổ này)
Write-Host ""
Write-Host "API công khai: https://$Domain/  (thử: https://$Domain/health)" -ForegroundColor Cyan
Write-Host "Nhấn Ctrl+C để tắt ngrok." -ForegroundColor Cyan
& $ngrok http "--url=https://$Domain" $Port

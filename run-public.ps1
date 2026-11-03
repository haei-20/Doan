# Bật backend và mở ra Internet qua ngrok để điện thoại dùng 4G gọi được API.
#
# Cách dùng (PowerShell, tại thư mục repo):
#   .\run-public.ps1                                 # lấy cấu hình từ local.properties
#   .\run-public.ps1 -Domain ten.ngrok-free.dev
#   .\run-public.ps1 -NgrokPath D:\ngrok\ngrok.exe
#
# local.properties (không commit) có thể khai báo:
#   api.baseUrl=https://<domain>.ngrok-free.dev/     -> domain ngrok
#   ngrok.path=D:/ngrok/ngrok.exe                    -> file ngrok.exe
#
# Nếu ngrok đã chạy sẵn cho domain này (ở cửa sổ khác), script chỉ bật backend
# đúng cổng ngrok đang chuyển tới, không mở thêm ngrok.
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

function Get-LocalProperty([string]$key) {
    $props = Join-Path $root "local.properties"
    if (-not (Test-Path $props)) { return $null }
    $line = Get-Content $props -Encoding UTF8 |
        Where-Object { $_ -match ("^\s*" + [regex]::Escape($key) + "\s*=") } |
        Select-Object -First 1
    if ($line) { return ($line -split "=", 2)[1].Trim() }
    return $null
}

function Test-Backend([int]$p) {
    try {
        Invoke-WebRequest "http://127.0.0.1:$p/health" -UseBasicParsing -TimeoutSec 2 | Out-Null
        return $true
    } catch {
        return $false
    }
}

# 1. Domain ngrok
if (-not $Domain) {
    $baseUrl = Get-LocalProperty "api.baseUrl"
    if ($baseUrl -match 'https://([^/\s]+ngrok[^/\s]*)') {
        $Domain = $Matches[1]
    }
}
if (-not $Domain) {
    Write-Host "Chưa có domain ngrok. Đặt api.baseUrl=https://<domain>.ngrok-free.dev/ trong local.properties" -ForegroundColor Red
    Write-Host "hoặc chạy: .\run-public.ps1 -Domain <domain>.ngrok-free.dev" -ForegroundColor Red
    exit 1
}

# 2. ngrok đã chạy sẵn cho domain này chưa (API cục bộ của ngrok ở cổng 4040)
$existingPort = $null
try {
    $tunnels = (Invoke-RestMethod "http://127.0.0.1:4040/api/tunnels" -TimeoutSec 2).tunnels
    $tunnel = $tunnels | Where-Object { $_.public_url -eq "https://$Domain" } | Select-Object -First 1
    if ($tunnel -and $tunnel.config.addr -match ':(\d+)$') {
        $existingPort = [int]$Matches[1]
    }
} catch { }

if ($existingPort) {
    Write-Host "ngrok đã chạy sẵn: https://$Domain -> cổng $existingPort" -ForegroundColor Green
    $Port = $existingPort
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

if (Test-Backend $Port) {
    Write-Host "Backend đã chạy sẵn ở cổng $Port" -ForegroundColor Green
} else {
    Write-Host "Bật backend ở cổng $Port (cửa sổ mới)..."
    Start-Process -FilePath $python -WorkingDirectory $backend `
        -ArgumentList "-m", "uvicorn", "app.main:app", "--host", "127.0.0.1", "--port", "$Port"

    $ok = $false
    for ($i = 0; $i -lt 30 -and -not $ok; $i++) {
        Start-Sleep -Seconds 1
        $ok = Test-Backend $Port
    }
    if (-not $ok) {
        Write-Host "Backend không lên sau 30 giây, xem lỗi ở cửa sổ backend" -ForegroundColor Red
        exit 1
    }
    Write-Host "Backend đã chạy" -ForegroundColor Green
}

Write-Host ""
Write-Host "API công khai: https://$Domain/  (thử: https://$Domain/health)" -ForegroundColor Cyan

if ($existingPort) {
    Write-Host "Giữ nguyên cửa sổ ngrok và cửa sổ backend trong lúc test." -ForegroundColor Cyan
    exit 0
}

# 5. Tìm ngrok.exe: -NgrokPath, ngrok.path trong local.properties,
#    %LOCALAPPDATA%\ngrok\ngrok.exe, lệnh ngrok trong PATH, bản cài bằng winget
$candidates = @(
    $NgrokPath,
    (Get-LocalProperty "ngrok.path"),
    (Join-Path $env:LOCALAPPDATA "ngrok\ngrok.exe")
)
$ngrok = $candidates | Where-Object { $_ -and (Test-Path $_) } | Select-Object -First 1
if (-not $ngrok) {
    $ngrok = (Get-Command ngrok -ErrorAction SilentlyContinue).Source
}
if (-not $ngrok) {
    $ngrok = Get-ChildItem "$env:LOCALAPPDATA\Microsoft\WinGet\Packages\Ngrok.Ngrok*\ngrok.exe" -ErrorAction SilentlyContinue |
        Select-Object -First 1 -ExpandProperty FullName
}
if (-not $ngrok) {
    Write-Host "Không tìm thấy ngrok.exe. Đặt ngrok.path=... trong local.properties hoặc dùng -NgrokPath" -ForegroundColor Red
    exit 1
}

# 6. ngrok (chạy ở cửa sổ này)
Write-Host "Nhấn Ctrl+C để tắt ngrok." -ForegroundColor Cyan
& $ngrok http "--url=https://$Domain" $Port

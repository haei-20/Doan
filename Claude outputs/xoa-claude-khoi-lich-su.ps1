# Xoa cac dong chu ky Claude (Co-Authored-By: Claude..., Claude-Session: ...,
# "Generated with [Claude Code]") khoi message cua MOI commit tren GitHub haei-20/Doan,
# roi force push.
#
# Chay:
#   powershell -ExecutionPolicy Bypass -File "D:\my_git\Doan\Claude outputs\xoa-claude-khoi-lich-su.ps1"
#
# Script lam viec tren ban clone rieng o D:\my_git\Doan-clean, khong dung vao D:\my_git\Doan.
# Truoc khi force push, script sao luu toan bo repo vao D:\my_git\Doan-backup-<thoi gian>.git
# va hoi lai; go khac "YES" la dung, GitHub khong bi thay doi.

$RepoUrl   = "https://github.com/haei-20/Doan.git"
$WorkRepo  = "D:\my_git\Doan"
$Root      = "D:\my_git"
$Stamp     = Get-Date -Format "yyyyMMdd-HHmmss"
$BackupDir = Join-Path $Root "Doan-backup-$Stamp.git"
$CleanDir  = Join-Path $Root "Doan-clean"
$RulesFile = Join-Path $Root "claude-rules-$Stamp.txt"

function Step($text) { Write-Host ""; Write-Host "==> $text" -ForegroundColor Cyan }

function Fail($text) {
    Write-Host ""
    Write-Host "DUNG: $text" -ForegroundColor Red
    exit 1
}

function Git-Run {
    & git @args
    if ($LASTEXITCODE -ne 0) { Fail "lenh 'git $($args -join ' ')' loi (ma $LASTEXITCODE)" }
}

# ---------------------------------------------------------------------------
Step "Kiem tra cong cu"

if (-not (Get-Command git -ErrorAction SilentlyContinue)) { Fail "khong tim thay git" }
if (-not (Get-Command python -ErrorAction SilentlyContinue)) { Fail "khong tim thay python" }

& python -c "import git_filter_repo" 2>$null
if ($LASTEXITCODE -ne 0) {
    Write-Host "Cai git-filter-repo..."
    & python -m pip install --user git-filter-repo
    if ($LASTEXITCODE -ne 0) { Fail "khong cai duoc git-filter-repo" }
}

# ---------------------------------------------------------------------------
Step "Kiem tra $WorkRepo da commit va push het chua"

Push-Location $WorkRepo
# Bo qua thu muc "Claude outputs" (chua chinh script nay, khong dua len Git)
$dirty = (& git status --porcelain -- . ":!Claude outputs")
& git fetch origin --quiet
$ahead = (& git rev-list --count "@{u}..HEAD" 2>$null)
Pop-Location

if ($dirty) {
    Write-Host ($dirty -join "`n")
    Fail "$WorkRepo con thay doi chua commit (xem danh sach tren). Commit va push truoc, roi chay lai."
}
if ($ahead -and [int]$ahead -gt 0) {
    Fail "$WorkRepo co $ahead commit chua push. Chay 'git push' truoc, roi chay lai."
}

if (Test-Path $CleanDir) {
    Fail "$CleanDir da ton tai (lan chay truoc?). Xoa hoac doi ten thu muc do roi chay lai."
}

# ---------------------------------------------------------------------------
Step "Sao luu toan bo repo vao $BackupDir (repo lon, co the mat vai phut)"
Git-Run clone --mirror $RepoUrl $BackupDir

Step "Clone ban lam viec vao $CleanDir"
Git-Run clone --no-checkout $RepoUrl $CleanDir
Set-Location $CleanDir

# Tao nhanh local cho moi nhanh tren GitHub de viet lai ca cac nhanh phu
$remoteBranches = & git for-each-ref --format="%(refname:strip=3)" refs/remotes/origin
foreach ($b in $remoteBranches) {
    if ($b -eq "HEAD") { continue }
    & git show-ref --verify --quiet "refs/heads/$b"
    if ($LASTEXITCODE -ne 0) { Git-Run branch --quiet --track $b "origin/$b" }
}

$before = (& git log --all -i -E --grep="co-authored-by:[[:space:]]*claude|claude-session:|generated with \[claude code\]" --oneline | Measure-Object -Line).Lines
Write-Host "So commit co chu ky Claude: $before"
if ($before -eq 0) {
    Write-Host "Khong co gi de xoa." -ForegroundColor Green
    exit 0
}

# ---------------------------------------------------------------------------
Step "Viet lai message cua moi commit"

$rules = @'
regex:(?im)^co-authored-by:[ \t]*claude.*(\r?\n|$)==>
regex:(?im)^claude-session:.*(\r?\n|$)==>
regex:(?im)^.*generated with \[claude code\].*(\r?\n|$)==>
'@
# UTF-8 khong BOM: BOM lam hong quy tac o dong dau
[IO.File]::WriteAllText($RulesFile, $rules, (New-Object Text.UTF8Encoding $false))

& python -m git_filter_repo --force --replace-message $RulesFile
if ($LASTEXITCODE -ne 0) { Fail "git filter-repo loi" }

$after = (& git log --all -i -E --grep="co-authored-by:[[:space:]]*claude|claude-session:|generated with \[claude code\]" --oneline | Measure-Object -Line).Lines
Write-Host "Con lai sau khi xoa: $after commit"
if ($after -ne 0) { Fail "van con chu ky Claude; chua push gi. Ban sao luu: $BackupDir" }

Write-Host ""
Write-Host "Tac gia / nguoi commit con trong lich su:"
& git log --all --format="  %an <%ae>  |  %cn <%ce>" | Sort-Object -Unique

$branches = & git for-each-ref --format="%(refname:short)" refs/heads
Write-Host ""
Write-Host "Cac nhanh se bi force push: $($branches -join ', ')"

# ---------------------------------------------------------------------------
Step "Xac nhan"
Write-Host "Force push se thay toan bo lich su tren GitHub. Moi may khac (ke ca may chay backend) phai clone lai." -ForegroundColor Yellow
Write-Host "Ban sao luu de khoi phuc: $BackupDir" -ForegroundColor Yellow
$answer = Read-Host "Go YES de force push len GitHub"
if ($answer -ne "YES") {
    Write-Host "Da dung, GitHub khong bi thay doi. Ban da viet lai van o $CleanDir." -ForegroundColor Yellow
    exit 0
}

# filter-repo go remote origin de tranh push nham; them lai
& git remote remove origin 2>$null
Git-Run remote add origin $RepoUrl
Git-Run push --force --all origin
Git-Run push --force --tags origin

Remove-Item $RulesFile -ErrorAction SilentlyContinue

Step "Xong"
Write-Host "Da xoa chu ky Claude khoi lich su tren GitHub." -ForegroundColor Green
Write-Host ""
Write-Host "Viec tiep theo tren MOI may co repo (D:\my_git\Doan va may chay backend):"
Write-Host "  - Cach an toan: clone lai, roi chep local.properties tu thu muc cu sang."
Write-Host "  - Hoac trong thu muc cu (MAT moi thay doi chua push):"
Write-Host "      git fetch origin"
Write-Host "      git reset --hard origin/main"
Write-Host ""
Write-Host "Khoi phuc lich su cu neu can:"
Write-Host "  cd $BackupDir"
Write-Host "  git push --force --mirror $RepoUrl"

# Starts everything MabiGo needs on this PC (development): MySQL 8, API + admin panel,
# Reverb (real time), queue worker and scheduler. Run it again at any time: whatever is
# already running is left alone. Stop everything with:  .\start-mabigo.ps1 -Stop
#
#   .\start-mabigo.ps1                 start
#   .\start-mabigo.ps1 -Simulate       also move 10 fake drivers around Mabinay (Live Map demo)
#   .\start-mabigo.ps1 -Stop           stop

param([switch]$Stop, [switch]$Simulate)

$ErrorActionPreference = 'Stop'
$tools = if ($env:MABIGO_TOOLS) { $env:MABIGO_TOOLS } else { 'D:\devtools\mabigo' }
$php = if ($env:MABIGO_PHP) { $env:MABIGO_PHP } else { 'D:\devtools\php84\php.exe' }
$api = Join-Path $PSScriptRoot 'mabigo-api'
$logs = Join-Path $api 'storage\logs'
$env:PHPRC = Join-Path $tools 'php'

$services = [ordered]@{
    api      = 'artisan serve --host=0.0.0.0 --port=8000 --no-reload'
    reverb   = 'artisan reverb:start --host=0.0.0.0 --port=8080'
    queue    = 'artisan queue:work --sleep=1 --tries=3'
    schedule = 'artisan schedule:work'
}
if ($Simulate) { $services['simulate'] = 'artisan mabigo:simulate-drivers' }

function Get-MabiGoProcess([string]$match) {
    Get-CimInstance Win32_Process -Filter "Name='php.exe'" | Where-Object { $_.CommandLine -like "*$match*" }
}

function Test-Port([int]$port) {
    [bool](Get-NetTCPConnection -State Listen -LocalPort $port -ErrorAction SilentlyContinue)
}

if ($Stop) {
    foreach ($m in 'artisan serve --host=0.0.0.0 --port=8000', '-S 0.0.0.0:8000', 'artisan reverb:start', 'artisan queue:work --sleep=1', 'artisan schedule:work', 'artisan mabigo:simulate-drivers') {
        Get-MabiGoProcess $m | ForEach-Object { Stop-Process -Id $_.ProcessId -Force -Confirm:$false -ErrorAction SilentlyContinue }
    }
    & $php (Join-Path $api 'artisan') mabigo:simulate-drivers --stop
    & (Join-Path $tools 'mysql\bin\mysqladmin.exe') -uroot -h127.0.0.1 -P3307 shutdown
    Write-Host 'MabiGo stopped.'
    return
}

if (-not (Test-Port 3307)) {
    Start-Process -FilePath (Join-Path $tools 'mysql\bin\mysqld.exe') -ArgumentList "--defaults-file=$tools\my.ini" -WindowStyle Hidden
    foreach ($i in 1..30) { if (Test-Port 3307) { break }; Start-Sleep -Seconds 1 }
}
if (-not (Test-Port 3307)) { throw 'MySQL 8 did not start on port 3307.' }

foreach ($name in $services.Keys) {
    $key = ($services[$name] -split ' ')[1]
    if (Get-MabiGoProcess "artisan $key") { Write-Host "$name is already running"; continue }
    Start-Process -FilePath $php -ArgumentList $services[$name] -WorkingDirectory $api -WindowStyle Hidden `
        -RedirectStandardOutput (Join-Path $logs "dev-$name.out.log") -RedirectStandardError (Join-Path $logs "dev-$name.err.log")
    Write-Host "$name started"
}

foreach ($i in 1..20) { if (Test-Port 8000) { break }; Start-Sleep -Milliseconds 500 }
$lan = (Get-NetIPAddress -AddressFamily IPv4 | Where-Object { $_.PrefixOrigin -eq 'Dhcp' } | Select-Object -First 1).IPAddress
Write-Host ''
Write-Host 'Landing page : http://localhost:8000'
Write-Host 'Admin panel  : http://localhost:8000/admin   (ADMIN_EMAIL / ADMIN_PASSWORD in mabigo-api\.env)'
Write-Host "Phones (Wi-Fi): http://${lan}:8000"

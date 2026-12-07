# Starts the STRRS React frontend (Vite dev server) on port 5173.
$ErrorActionPreference = 'Stop'

$root = Split-Path -Parent $PSScriptRoot
Set-Location -LiteralPath (Join-Path $root 'frontend')

$npm = Get-Command npm.cmd -ErrorAction SilentlyContinue
if (-not $npm) {
    $npm = Get-Command npm -ErrorAction SilentlyContinue
}
if (-not $npm) {
    Write-Host 'npm was not found. Install Node.js 18+ and reopen the terminal.' -ForegroundColor Red
    Read-Host 'Press Enter to close'
    exit 1
}

if (-not (Test-Path -LiteralPath 'node_modules')) {
    Write-Host 'Installing frontend dependencies (first run only)...' -ForegroundColor Yellow
    & $npm.Source install --no-audit --no-fund
    if ($LASTEXITCODE -ne 0) {
        Write-Host 'npm install failed. Check your network connection and retry.' -ForegroundColor Red
        Read-Host 'Press Enter to close'
        exit 1
    }
}

Write-Host '=== STRRS frontend ===' -ForegroundColor Cyan
Write-Host 'Open: http://localhost:5173'
Write-Host ''

& $npm.Source run dev

if ($LASTEXITCODE -ne 0) {
    Write-Host ''
    Write-Host "Frontend stopped with exit code $LASTEXITCODE." -ForegroundColor Red
    Read-Host 'Press Enter to close'
}

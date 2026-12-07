# One-click launcher for STRRS.
# Starts the Spring Boot backend (H2 dev profile) and the Vite frontend,
# waits until both respond, then opens http://localhost:5173.
param(
    [switch]$NoBrowser,
    [int]$TimeoutSeconds = 180
)

$ErrorActionPreference = 'Stop'

$root = Split-Path -Parent $MyInvocation.MyCommand.Path
$backendScript = Join-Path $root 'scripts\run-backend.ps1'
$frontendScript = Join-Path $root 'scripts\run-frontend.ps1'

function Test-Port([int]$Port) {
    return [bool](Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue | Select-Object -First 1)
}

function Test-Backend {
    try {
        $response = Invoke-RestMethod -Uri 'http://localhost:8080/actuator/health' -TimeoutSec 2
        return $response.status -eq 'UP'
    } catch {
        return $false
    }
}

function Test-Frontend {
    try {
        $response = Invoke-WebRequest -Uri 'http://localhost:5173/' -UseBasicParsing -TimeoutSec 2
        return $response.StatusCode -eq 200 -and $response.Content -match 'id="root"'
    } catch {
        return $false
    }
}

function Start-Console([string]$ScriptPath) {
    $arguments = '-NoExit -NoLogo -ExecutionPolicy Bypass -File "{0}"' -f $ScriptPath
    Start-Process -FilePath 'powershell.exe' -ArgumentList $arguments -WorkingDirectory $root | Out-Null
}

Write-Host ''
Write-Host '  STRRS - Smart Traffic Rule Reasoning System' -ForegroundColor Cyan
Write-Host '  -------------------------------------------' -ForegroundColor DarkGray

$backendUp = Test-Backend
$frontendUp = Test-Frontend

if ($backendUp) {
    Write-Host '[ok] Backend already running on http://localhost:8080' -ForegroundColor Green
} elseif (Test-Port 8080) {
    Write-Host '[!!] Port 8080 is in use by another program.' -ForegroundColor Red
    Write-Host '     Close it (or set SERVER_PORT) and run this script again.'
} else {
    Write-Host '[..] Starting backend (first start can take 20-60 seconds)...'
    Start-Console $backendScript
}

if ($frontendUp) {
    Write-Host '[ok] Frontend already running on http://localhost:5173' -ForegroundColor Green
} elseif (Test-Port 5173) {
    Write-Host '[!!] Port 5173 is in use by another program.' -ForegroundColor Red
    Write-Host '     Close it and run this script again.'
} else {
    Write-Host '[..] Starting frontend...'
    Start-Console $frontendScript
}

$deadline = (Get-Date).AddSeconds($TimeoutSeconds)
while ((Get-Date) -lt $deadline -and -not ($backendUp -and $frontendUp)) {
    if (-not $backendUp) { $backendUp = Test-Backend }
    if (-not $frontendUp) { $frontendUp = Test-Frontend }
    if (-not ($backendUp -and $frontendUp)) { Start-Sleep -Seconds 2 }
}

Write-Host ''
if ($backendUp -and $frontendUp) {
    Write-Host '[ok] Backend  : http://localhost:8080' -ForegroundColor Green
    Write-Host '[ok] API docs : http://localhost:8080/swagger-ui.html' -ForegroundColor Green
    Write-Host '[ok] App      : http://localhost:5173' -ForegroundColor Green
    Write-Host ''
    Write-Host 'Demo accounts'
    Write-Host '  admin@strrs.local / Admin@123'
    Write-Host '  user@strrs.local  / User@123'
    Write-Host ''
    if (-not $NoBrowser) {
        Start-Process 'http://localhost:5173'
    }
} else {
    Write-Host '[!!] One or both services did not start in time.' -ForegroundColor Red
    Write-Host '     Check the backend/frontend console windows for the error.'
    if (-not $backendUp) { Write-Host '     Backend  : http://localhost:8080/actuator/health did not return UP' }
    if (-not $frontendUp) { Write-Host '     Frontend : http://localhost:5173 did not return the app' }
    exit 1
}
exit 0

# Starts the STRRS backend with the H2 "dev" profile (no MySQL required).
$ErrorActionPreference = 'Stop'

$root = Split-Path -Parent $PSScriptRoot
Set-Location -LiteralPath (Join-Path $root 'backend')

$maven = Join-Path $root 'tools\apache-maven-3.9.9\bin\mvn.cmd'
if (-not (Test-Path -LiteralPath $maven)) {
    $onPath = Get-Command mvn -ErrorAction SilentlyContinue
    if (-not $onPath) {
        Write-Host 'Maven was not found. Install Maven 3.9+ or restore tools\apache-maven-3.9.9.' -ForegroundColor Red
        Read-Host 'Press Enter to close'
        exit 1
    }
    $maven = $onPath.Source
}

Write-Host '=== STRRS backend ===' -ForegroundColor Cyan
Write-Host 'Profile : dev (H2 in-memory, seeded automatically)'
Write-Host 'API     : http://localhost:8080'
Write-Host 'Swagger : http://localhost:8080/swagger-ui.html'
Write-Host 'Health  : http://localhost:8080/actuator/health'
Write-Host ''

& $maven spring-boot:run '-Dspring-boot.run.profiles=dev'

if ($LASTEXITCODE -ne 0) {
    Write-Host ''
    Write-Host "Backend stopped with exit code $LASTEXITCODE." -ForegroundColor Red
    Read-Host 'Press Enter to close'
}

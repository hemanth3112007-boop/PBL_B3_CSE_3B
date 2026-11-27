# SkillLoop AI - Single Unified Platform Launcher (:8080)
$ErrorActionPreference = "Stop"

Write-Host "============================================================" -ForegroundColor Cyan
Write-Host "  SkillLoop AI - Starting Single Unified Platform (:8080)" -ForegroundColor Cyan
Write-Host "============================================================" -ForegroundColor Cyan
Write-Host ""

if (Test-Path "$PSScriptRoot\frontend\package.json") {
    Write-Host "[1/2] Building Frontend and syncing into Spring Boot static resources..." -ForegroundColor Green
    Push-Location "$PSScriptRoot\frontend"
    npm run build
    Pop-Location

    Remove-Item "$PSScriptRoot\src\main\resources\static\assets\index-*.js" -ErrorAction SilentlyContinue
    Remove-Item "$PSScriptRoot\src\main\resources\static\assets\index-*.css" -ErrorAction SilentlyContinue
    Copy-Item -Path "$PSScriptRoot\frontend\dist\*" -Destination "$PSScriptRoot\src\main\resources\static\" -Recurse -Force
}

Write-Host "[2/2] Launching Unified SkillLoop AI Server on http://localhost:8080..." -ForegroundColor Green
Write-Host "  - Web Application UI: http://localhost:8080" -ForegroundColor White
Write-Host "  - Backend REST API:   http://localhost:8080/api" -ForegroundColor White
Write-Host "  - Swagger Docs:       http://localhost:8080/swagger-ui.html" -ForegroundColor White
Write-Host "  - H2 Database:        http://localhost:8080/h2-console" -ForegroundColor White
Write-Host "============================================================" -ForegroundColor Cyan

Start-Process "http://localhost:8080"
Set-Location $PSScriptRoot
.\mvnw.cmd spring-boot:run

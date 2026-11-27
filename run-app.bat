@echo off
cd /d "%~dp0"
echo ============================================================
echo   SkillLoop AI - Starting Single Unified Platform (:8080)
echo ============================================================
echo.

if exist "target\skillloop-backend-0.0.1-SNAPSHOT.jar" (
    echo Launching Unified SkillLoop AI JAR on http://localhost:8080 ...
    start "" http://localhost:8080
    java -jar target\skillloop-backend-0.0.1-SNAPSHOT.jar
    exit /b 0
)

if exist "frontend\package.json" (
    echo [1/2] Building Frontend and syncing into Spring Boot static resources...
    pushd frontend
    call npm run build
    if errorlevel 1 (
        popd
        echo Frontend build failed. Aborting.
        exit /b 1
    )
    popd
    del /q "src\main\resources\static\assets\index-*.js" 2>nul
    del /q "src\main\resources\static\assets\index-*.css" 2>nul
    xcopy /e /i /y "frontend\dist\*" "src\main\resources\static\" >nul
)

echo [2/2] Launching Unified SkillLoop AI Server on http://localhost:8080 ...
start "" http://localhost:8080
call mvnw.cmd spring-boot:run

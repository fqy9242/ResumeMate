@echo off
setlocal

set "ROOT=%~dp0"
set "BACKEND_DIR=%ROOT%ResumeMate-backend"
set "FRONTEND_DIR=%ROOT%ResumeMate-frontend"
set "BACKEND_PORT=8080"
set "REDIS_PORT=6379"

if not exist "%BACKEND_DIR%\pom.xml" (
    echo Backend project not found: %BACKEND_DIR%
    pause
    exit /b 1
)

if not exist "%FRONTEND_DIR%\package.json" (
    echo Frontend project not found: %FRONTEND_DIR%
    pause
    exit /b 1
)

echo Starting ResumeMate backend and frontend...
echo Backend:  %BACKEND_DIR%
echo Frontend: %FRONTEND_DIR%
if "%OPENAI_API_KEY%"=="" (
    echo OPENAI_API_KEY is not set in this command window. AI calls will fall back to local rules.
) else (
    echo OPENAI_API_KEY detected. Backend will try to call the configured AI model.
)
echo.

netstat -ano | findstr /R /C:":%REDIS_PORT% .*LISTENING" >nul
if not errorlevel 1 (
    echo Redis is already running on port %REDIS_PORT%.
) else (
    where redis-server >nul 2>nul
    if errorlevel 1 (
        echo redis-server was not found in PATH. Redis cache and MQ will be unavailable until Redis is installed or started manually.
    ) else (
        start "ResumeMate Redis" cmd /k "redis-server"
        echo Redis server has been launched on port %REDIS_PORT%.
    )
)
echo.

netstat -ano | findstr /R /C:":8080 .*LISTENING" >nul
if not errorlevel 1 (
    set "BACKEND_PORT=8081"
    echo Port 8080 is already in use. Backend will use port 8081.
    echo.
)

start "ResumeMate Backend" /D "%BACKEND_DIR%" cmd /k "mvn -pl ResumeMate-web -am spring-boot:run -Dspring-boot.run.arguments=--server.port=%BACKEND_PORT%"
start "ResumeMate Frontend" /D "%FRONTEND_DIR%" cmd /k "set VITE_BACKEND_URL=http://127.0.0.1:%BACKEND_PORT%&& npm install && npm run dev"

echo Startup commands have been launched in separate windows.
echo Close those windows or press Ctrl+C inside them to stop the services.
pause

@echo off
setlocal EnableExtensions EnableDelayedExpansion

set "ROOT=%~dp0"
set "BACKEND_DIR=%ROOT%ResumeMate-backend"
set "FRONTEND_DIR=%ROOT%ResumeMate-frontend"
set "BACKEND_PORT=8080"
set "FRONTEND_PORT=5173"
set "REDIS_PORT=6379"
set "MYSQL_PORT=3306"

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

if "%DB_URL%"=="" (
    if "%DB_USERNAME%"=="" set "DB_USERNAME=root"
    if "%DB_PASSWORD%"=="" set "DB_PASSWORD=123456"
    netstat -ano | findstr /R /C:":%MYSQL_PORT% .*LISTENING" >nul
    if not errorlevel 1 (
        echo MySQL is already running on port %MYSQL_PORT%.
    ) else (
        set "MYSQL_SERVICE="
        for %%S in (MySQL92 MySQL80 MySQL57 MySQL mysql) do (
            sc query "%%S" >nul 2>nul
            if not errorlevel 1 if not defined MYSQL_SERVICE set "MYSQL_SERVICE=%%S"
        )
        if defined MYSQL_SERVICE (
            echo MySQL is not running on port %MYSQL_PORT%. Trying to start service !MYSQL_SERVICE!...
            net start "!MYSQL_SERVICE!" >nul 2>nul
            timeout /t 3 /nobreak >nul
            netstat -ano | findstr /R /C:":%MYSQL_PORT% .*LISTENING" >nul
            if errorlevel 1 (
                echo Failed to start MySQL service !MYSQL_SERVICE!.
                echo Please run this script as administrator, or start MySQL manually:
                echo   net start !MYSQL_SERVICE!
                pause
                exit /b 1
            ) else (
                echo MySQL service !MYSQL_SERVICE! has been started.
            )
        ) else (
            echo MySQL is not listening on port %MYSQL_PORT%, and no known MySQL service was found.
            echo Please start MySQL manually or set DB_URL to your MySQL connection string.
            pause
            exit /b 1
        )
    )
    where mysql >nul 2>nul
    if not errorlevel 1 (
        mysql -u"!DB_USERNAME!" "-p!DB_PASSWORD!" -e "CREATE DATABASE IF NOT EXISTS resumemate DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;" >nul 2>nul
        if errorlevel 1 (
            echo Could not verify or create database resumemate with DB_USERNAME=!DB_USERNAME!.
            echo Backend will still try to connect with application.yml settings.
        ) else (
            echo Database resumemate is ready.
        )
    )
) else (
    echo DB_URL is set. Skipping local MySQL port check.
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

:find_frontend_port
netstat -ano | findstr /R /C:":%FRONTEND_PORT% .*LISTENING" >nul
if not errorlevel 1 (
    set /a FRONTEND_PORT+=1
    goto find_frontend_port
)

start "ResumeMate Backend" /D "%BACKEND_DIR%" cmd /k "mvn -pl ResumeMate-web -am spring-boot:run -Dspring-boot.run.arguments=--server.port=%BACKEND_PORT%"
start "ResumeMate Frontend" /D "%FRONTEND_DIR%" cmd /k "set VITE_BACKEND_URL=http://127.0.0.1:%BACKEND_PORT%&& npm install && npm run dev -- --host 127.0.0.1 --port %FRONTEND_PORT%"

echo Startup commands have been launched in separate windows.
echo Frontend URL: http://127.0.0.1:%FRONTEND_PORT%/
echo Backend URL:  http://127.0.0.1:%BACKEND_PORT%/
echo Backend log:  %BACKEND_DIR%\ResumeMate-web\logs\resumemate.log
echo Close those windows or press Ctrl+C inside them to stop the services.
pause

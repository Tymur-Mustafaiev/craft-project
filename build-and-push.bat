@echo off
setlocal enabledelayedexpansion

REM ==== Конфигурация ====
set DOCKER_USER=tymurmustafaiev
set VERSION=latest

REM ==== Сервисы ====
set SERVICES=chatgpt-service content-generation-orchestrator gemini-service formatting-service document-orchestrator

echo Building and pushing services for DockerHub user: %DOCKER_USER%

for %%S in (%SERVICES%) do (
    echo ================================
    echo Building service: %%S
    echo ================================

    REM Заходим в папку сервиса
    cd %%S

    REM Собираем jar (без тестов, чтобы быстрее)
    call gradlew build -x test

    if %ERRORLEVEL% neq 0 (
        echo Build failed for %%S
        exit /b %ERRORLEVEL%
    )

    REM Собираем Docker-образ
    docker build -t %DOCKER_USER%/%%S:%VERSION% .

    if %ERRORLEVEL% neq 0 (
        echo Docker build failed for %%S
        exit /b %ERRORLEVEL%
    )

    REM Пушим в DockerHub
    docker push %DOCKER_USER%/%%S:%VERSION%

    if %ERRORLEVEL% neq 0 (
        echo Docker push failed for %%S
        exit /b %ERRORLEVEL%
    )

    REM Возвращаемся в корень проекта
    cd ..
)

echo ================================
echo ✅ All services built and pushed!
echo ================================

endlocal
pause

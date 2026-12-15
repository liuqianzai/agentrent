@echo off
setlocal EnableExtensions
chcp 65001 >nul
cd /d "%~dp0"

rem 仅设置运行环境路径；数据库参数默认以 application.yml 为准
set "JAVA17_HOME=D:\jdk17-java17"
set "NODE20_DIR=E:\nvm\v20.20.2"

rem 若存在 .env.local，则按需覆盖（其中写了 DB_* 才会覆盖 application.yml）
if exist ".env.local" (
    for /f "usebackq eol=# tokens=1,* delims==" %%A in (".env.local") do (
        if not "%%~A"=="" set "%%~A=%%~B"
    )
)

set "JAVA_HOME=%JAVA17_HOME%"

if defined DB_HOST (
    if not defined DB_PORT set "DB_PORT=3306"
    if not defined DB_NAME set "DB_NAME=agent_rent"
)
if defined DB_HOST (
    set "DB_URL=jdbc:mysql://%DB_HOST%:%DB_PORT%/%DB_NAME%?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true"
)

echo ==================================================
echo   AgentRent 一键启动开发环境
echo   JDK 17 : %JAVA_HOME%
echo   Node 20: %NODE20_DIR%
if defined DB_URL (
    echo   数据库 : 使用 .env.local 覆盖配置
) else (
    echo   数据库 : 使用 application.yml 配置
)
echo ==================================================
echo.

echo [1/2] 正在启动 Spring Boot 3 后端服务 (端口 8080)...
start "AgentRent Backend (8080)" cmd /k "cd /d "%~dp0agent-rent-backend" && mvn spring-boot:run"

echo [2/2] 正在启动 Vue 3 前端开发服务 (端口 5173)...
start "AgentRent Frontend (5173)" cmd /k "set "PATH=%NODE20_DIR%;C:\Windows\System32;C:\Windows" && cd /d "%~dp0agent-rent-frontend" && "%NODE20_DIR%\node.exe" "%NODE20_DIR%\node_modules\npm\bin\npm-cli.js" run dev"

echo.
echo 服务窗口已分别拉起：
echo   前端地址: http://localhost:5173
echo   后端地址: http://localhost:8080
echo.
pause

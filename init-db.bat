@echo off
setlocal EnableExtensions
chcp 65001 >nul
cd /d "%~dp0"

set "DB_HOST=localhost"
set "DB_PORT=3306"
set "DB_NAME=agent_rent"
set "DB_USER=root"
set "DB_PASS=root"
set "MYSQL_BIN=C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe"

if exist ".env.local" (
    for /f "usebackq eol=# tokens=1,* delims==" %%A in (".env.local") do (
        if not "%%~A"=="" set "%%~A=%%~B"
    )
)

if not exist "%MYSQL_BIN%" (
    set "MYSQL_BIN=mysql"
)

echo ==================================================
echo   AgentRent 数据库初始化脚本
echo   目标: %DB_HOST%:%DB_PORT% / %DB_NAME% (用户: %DB_USER%)
echo ==================================================

set "MYSQL_PWD=%DB_PASS%"

echo [1/2] 正在导入表结构 sql\schema.sql ...
"%MYSQL_BIN%" --default-character-set=utf8mb4 -h"%DB_HOST%" -P"%DB_PORT%" -u"%DB_USER%" < "sql\schema.sql"
if errorlevel 1 (
    echo.
    echo [失败] 导入 schema.sql 失败，请检查 MySQL 服务是否启动，以及 .env.local 中的 DB_USER / DB_PASS 是否正确。
    pause
    exit /b 1
)

echo [2/2] 正在导入预置演示数据 sql\seed.sql ...
"%MYSQL_BIN%" --default-character-set=utf8mb4 -h"%DB_HOST%" -P"%DB_PORT%" -u"%DB_USER%" < "sql\seed.sql"
if errorlevel 1 (
    echo.
    echo [失败] 导入 seed.sql 失败。
    pause
    exit /b 1
)

echo.
echo [完成] 数据库初始化成功！演示账号密码均为 123456（admin / seller_lin / buyer_chen）。
echo.
pause

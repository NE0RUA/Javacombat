@echo off
chcp 65001 >nul
cd /d "%~dp0"
echo [JavaCombat] Starting local server on http://localhost:3000 ...
start "JavaCombat Server" cmd /k "node server/index.js"
timeout /t 2 /nobreak >nul
start "" "http://localhost:3000"

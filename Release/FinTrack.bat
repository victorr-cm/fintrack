@echo off
rem FinTrack launcher (Windows). Runs from this folder, so samples\ and fintrack-data\ are next to the jar.
cd /d "%~dp0"
where java >nul 2>nul || (echo Java 17 or later is required: https://adoptium.net & pause & exit /b 1)
java -jar FinTrack.jar %*
pause

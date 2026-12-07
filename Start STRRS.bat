@echo off
title STRRS Launcher
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0start-strrs.ps1"
if errorlevel 1 (
    echo.
    echo STRRS did not start. Read the message above, then press any key to close.
    pause >nul
)

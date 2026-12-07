@echo off
title STRRS Stop
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0stop-strrs.ps1"
pause

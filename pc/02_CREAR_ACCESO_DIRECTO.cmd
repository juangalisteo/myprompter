@echo off
setlocal
chcp 65001 >nul
title MyPrompter - Crear acceso directo
rem Pone el icono de MyPrompter en el escritorio. Si mueves la carpeta, abre este archivo otra vez.
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0APP\crear_acceso_directo.ps1"
if errorlevel 1 echo   No se pudo crear el acceso directo.
echo.
pause

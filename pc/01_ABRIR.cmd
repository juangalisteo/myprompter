@echo off
setlocal
chcp 65001 >nul
title MyPrompter
python -c "import http.server" >nul 2>&1
if errorlevel 1 (
 echo.
 echo   No se encuentra Python. Instala Python 3.13 desde python.org, marcando
 echo   "Add Python to PATH", y vuelve a abrir este archivo.
 echo.
 pause
 exit /b 1
)
where pythonw >nul 2>&1
if errorlevel 1 goto ventana
start "" pythonw -s "%~dp0APP\interfaz.py"
exit /b 0
:ventana
python -s "%~dp0APP\interfaz.py"

@echo off
if "%~1"=="" (
  echo Uso: iniciar-cliente-alpha.cmd "caminho\cliente.properties"
  exit /b 1
)
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0tools\launch-local.ps1" -Mode PrivateClient -EndpointConfig "%~f1"
exit /b %ERRORLEVEL%

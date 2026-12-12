@echo off
chcp 65001 >nul
echo Installation du certificat TVO puis de TVO...
net session >nul 2>&1
if %errorlevel% neq 0 (
  echo Demande des droits administrateur...
  powershell -Command "Start-Process '%~f0' -Verb RunAs"
  exit /b
)
certutil -addstore -f Root "%~dp0tvo-cert.cer"
certutil -addstore -f TrustedPublisher "%~dp0tvo-cert.cer"
echo Certificat installe. Lancement de l'installeur TVO...
start "" "%~dp0TVO-Windows-Setup.exe"

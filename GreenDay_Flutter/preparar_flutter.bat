@echo off
setlocal
cd /d "%~dp0"
echo =============================================
echo GreenDay Flutter - preparacao do aplicativo
echo =============================================
where flutter >nul 2>nul
if errorlevel 1 (
  echo ERRO: Flutter nao foi encontrado no PATH.
  echo Instale o Flutter e reinicie o VS Code.
  pause
  exit /b 1
)
if not exist web\index.html (
  echo Criando plataformas Android e Web...
  flutter create --platforms=android,web .
  if errorlevel 1 goto erro
)
if exist android\app\src\main\AndroidManifest.xml (
  powershell -NoProfile -ExecutionPolicy Bypass -File scripts\configurar_android.ps1
  if errorlevel 1 goto erro
)
call flutter pub get
if errorlevel 1 goto erro
echo.
echo Preparacao concluida.
echo Chrome: flutter run -d chrome --dart-define=GREENDAY_SERVER_URL=http://localhost:8080
echo Emulador Android: flutter run --dart-define=GREENDAY_SERVER_URL=http://10.0.2.2:8080
echo Celular fisico: informe o IP local do computador.
echo.
pause
exit /b 0
:erro
echo Ocorreu um erro. Confira a instalacao com flutter doctor.
pause
exit /b 1

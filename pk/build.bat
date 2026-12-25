@echo off
setlocal
cd /d "%~dp0"
if exist build rmdir /s /q build
mkdir build
javac --release 8 -encoding UTF-8 -d build Calculation17.java Form17.java QrTransmission17.java QrCode10.java
if errorlevel 1 (
  echo Ошибка компиляции. Проверьте сообщения выше.
  pause
  exit /b 1
)
copy /Y stoika_icon.png build\stoika_icon.png >nul
if errorlevel 1 (
  echo Не удалось добавить иконку компании в приложение.
  pause
  exit /b 1
)
(
  echo Manifest-Version: 1.0
  echo Main-Class: Form17
  echo Implementation-Version: v0.2.4_dev
  echo.
) > manifest.mf
jar cfm Stoika.jar manifest.mf -C build .
if errorlevel 1 (
  echo Не удалось собрать Stoika.jar.
  pause
  exit /b 1
)
rmdir /s /q build
del manifest.mf
echo Готово: Stoika.jar обновлён.
echo Для запуска: Run_Stoika.bat
pause
endlocal

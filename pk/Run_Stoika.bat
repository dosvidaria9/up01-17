@echo off
cd /d "%~dp0"
java -jar Stoika.jar
if errorlevel 1 pause

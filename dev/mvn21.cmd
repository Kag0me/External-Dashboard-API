@echo off
setlocal
if defined XFC_JDK21 set "JAVA_HOME=%XFC_JDK21%"
if not defined XFC_JDK21 if exist "D:\jdk-21.0.13.1+2\bin\javac.exe" set "JAVA_HOME=D:\jdk-21.0.13.1+2"
set "PATH=%JAVA_HOME%\bin;%PATH%"
cd /d "%~dp0.."
call mvn -B -ntp %*
exit /b %ERRORLEVEL%

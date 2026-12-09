@echo off
setlocal
set "GAME_JAR=%~dp0dist\ThuThanh.jar"
if not exist "%GAME_JAR%" (
    echo ThuThanh.jar is missing. Run build.ps1 first. 1>&2
    exit /b 1
)
set "GAME_JAVA=java.exe"
if defined JAVA_HOME set "GAME_JAVA=%JAVA_HOME%\bin\java.exe"
"%GAME_JAVA%" -jar "%GAME_JAR%"
exit /b %ERRORLEVEL%

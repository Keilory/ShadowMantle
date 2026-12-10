@echo off
setlocal

set "APP_HOME=%~dp0"
set "WRAPPER_JAR=%APP_HOME%gradle\wrapper\gradle-wrapper.jar"
set "WRAPPER_URL=https://raw.githubusercontent.com/gradle/gradle/v9.9.2/gradle/wrapper/gradle-wrapper.jar"
set "EXPECTED_WRAPPER_SHA256=621008afc4f5d59357fcf06ffa644dd5aade5e091bdc363742710445f73cdaf8"

if not exist "%WRAPPER_JAR%" (
    echo Bootstrapping Gradle Wrapper 9.9.2...
    powershell -NoProfile -Command "$ErrorActionPreference = 'Stop'; Invoke-WebRequest -UseBasicParsing -Uri '%WRAPPER_URL%' -OutFile '%WRAPPER_JAR%'"
    if errorlevel 1 goto fail
)

powershell -NoProfile -Command "$ErrorActionPreference = 'Stop'; $hash = (Get-FileHash -LiteralPath $env:WRAPPER_JAR -Algorithm SHA256).Hash.ToLowerInvariant(); if ($hash -ne '%EXPECTED_WRAPPER_SHA256%') { Write-Error ('Gradle Wrapper JAR checksum mismatch. Actual: ' + $hash); exit 1 }"
if errorlevel 1 goto fail

if defined JAVA_HOME (
    set "JAVA_EXE=%JAVA_HOME%\bin\java.exe"
) else (
    set "JAVA_EXE=java.exe"
)

"%JAVA_EXE%" -jar "%WRAPPER_JAR%" %*
set "EXIT_CODE=%ERRORLEVEL%"
if not "%EXIT_CODE%"=="0" goto fail
endlocal & exit /b 0

:fail
set "EXIT_CODE=%ERRORLEVEL%"
if "%EXIT_CODE%"=="0" set "EXIT_CODE=1"
endlocal & exit /b %EXIT_CODE%

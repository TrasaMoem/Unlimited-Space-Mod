@echo off
setlocal EnableExtensions
title Unlimited Space - dev client
set "PROJECT_DIR=%~dp0"
cd /d "%PROJECT_DIR%"

set "WORLD=%~1"
set "VISUAL=%~2"

rem --- JDK for the Gradle client itself (read from gradle.properties: org.gradle.java.home) ---
set "JDK="
for /f "usebackq tokens=1,* delims==" %%a in ("%PROJECT_DIR%gradle.properties") do (
    if /i "%%a"=="org.gradle.java.home" set "JDK=%%b"
)
if defined JDK set "JDK=%JDK:\\=\%"
if defined JDK if exist "%JDK%\bin\java.exe" set "JAVA_HOME=%JDK%"
if not defined JAVA_HOME if exist "%USERPROFILE%\.jdks\openjdk-25.0.1\bin\java.exe" set "JAVA_HOME=%USERPROFILE%\.jdks\openjdk-25.0.1"

set "EXTRA="
if /I "%VISUAL%"=="v" set "EXTRA=%EXTRA% -PvisualRun"
if not "%WORLD%"=="" set "EXTRA=%EXTRA% -PquickPlayWorld=%WORLD%"

echo Starting Unlimited Space client...
echo   world: "%WORLD%"   visual: "%VISUAL%"
echo   java home: "%JAVA_HOME%"
echo.

rem --no-daemon: the build runs in this process tree, independent of any background Gradle daemon.
rem Output is shown here AND saved to Play_last.log (so a failure is always inspectable).
powershell -NoProfile -ExecutionPolicy Bypass -Command "& { & '%PROJECT_DIR%gradlew.bat' --no-daemon runClient --console=plain %EXTRA% 2>&1 | Tee-Object -FilePath '%PROJECT_DIR%Play_last.log'; exit $LASTEXITCODE }"
set "RC=%ERRORLEVEL%"

echo.
if not "%RC%"=="0" (
    echo Client/gradle exited with error code %RC%.
    echo Full output saved to Play_last.log
) else (
    echo Client closed normally.
)
pause
endlocal

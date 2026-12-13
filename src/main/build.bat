@echo off
rem Builds KOTH Client. Pass "install" to also copy the jar to %USERPROFILE%\KothJar\KothClient.jar.
setlocal
cd /d "%~dp0..\.."

if not defined KOTH_JDK set "KOTH_JDK=C:\Program Files\Java\jdk-25.0.5.1"
if exist "%KOTH_JDK%\bin\java.exe" (
    set "JAVA_HOME=%KOTH_JDK%"
) else (
    echo JDK 25 not found at "%KOTH_JDK%". Set KOTH_JDK to your JDK 25 folder.
    pause
    exit /b 1
)

set "TASK=build"
if /i "%~1"=="install" set "TASK=installJar"

call "%CD%\gradlew.bat" %TASK% -x test
if errorlevel 1 (
    echo.
    echo Build failed. If it failed in processResources, delete build\resources\main and run again.
    pause
    exit /b 1
)

echo.
echo Build finished. Jar: build\libs\*-koth-gui.jar
if /i "%TASK%"=="installJar" echo Copied to %USERPROFILE%\KothJar\KothClient.jar
pause

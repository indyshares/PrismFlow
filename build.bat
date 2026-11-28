@echo off
setlocal enabledelayedexpansion

pushd "%~dp0" >nul
set "RAW_ARG=%~1"
set "MODE=%~1"
if "%MODE%"=="" set "MODE=debug"

set "GRADLE_CMD="
where gradle >nul 2>&1
if %ERRORLEVEL%==0 (
    set "GRADLE_CMD=gradle"
) else if exist ".\gradlew.bat" (
    set "GRADLE_CMD=.\gradlew.bat"
) else (
    for /d %%D in ("%USERPROFILE%\.gradle\wrapper\dists\gradle-*\*\gradle-*\bin") do (
        if exist "%%~fD\gradle.bat" set "GRADLE_CMD=%%~fD\gradle.bat"
    )
)

if "%GRADLE_CMD%"=="" (
    echo.
    echo ==============================================================
    echo [PrismFlow] Gradle was not found on this Windows computer.
    echo ==============================================================
    echo.
    echo You have two easy ways to build the APK:
    echo   1. Open this folder in Android Studio -^> Build -^> Build APK^(s^)
    echo   2. Install Gradle ^(e.g. winget install Gradle.Gradle^) and run build.bat again.
    echo.
    pause
    popd
    exit /b 1
)

echo [PrismFlow] Using: %GRADLE_CMD%

if /I "%MODE%"=="debug" (
    echo [PrismFlow] Building Debug APK...
    call :run_gradle :app:assembleDebug
    if errorlevel 1 goto :fail
    echo.
    echo [PrismFlow] SUCCESS! APK saved in:
    echo   %CD%\app\build\outputs\apk\debug\app-debug.apk
) else if /I "%MODE%"=="release" (
    echo [PrismFlow] Building Release APK...
    call :run_gradle :app:assembleRelease
    if errorlevel 1 goto :fail
    echo.
    echo [PrismFlow] SUCCESS! Release APK saved in:
    echo   %CD%\app\build\outputs\apk\release\
) else if /I "%MODE%"=="bundle" (
    echo [PrismFlow] Building Release App Bundle ^(.aab^)...
    call :run_gradle :app:bundleRelease
    if errorlevel 1 goto :fail
    echo.
    echo [PrismFlow] SUCCESS! Bundle saved in:
    echo   %CD%\app\build\outputs\bundle\release\
) else if /I "%MODE%"=="aab" (
    echo [PrismFlow] Building Release App Bundle ^(.aab^)...
    call :run_gradle :app:bundleRelease
    if errorlevel 1 goto :fail
    echo.
    echo [PrismFlow] SUCCESS! Bundle saved in:
    echo   %CD%\app\build\outputs\bundle\release\
) else if /I "%MODE%"=="test" (
    echo [PrismFlow] Running Unit and Robolectric Tests...
    call :run_gradle :app:testDebugUnitTest
    if errorlevel 1 goto :fail
) else if /I "%MODE%"=="verify" (
    echo [PrismFlow] Running Tests + Building Debug APK...
    call :run_gradle :app:testDebugUnitTest :app:assembleDebug
    if errorlevel 1 goto :fail
    echo.
    echo [PrismFlow] SUCCESS! APK saved in:
    echo   %CD%\app\build\outputs\apk\debug\app-debug.apk
) else if /I "%MODE%"=="clean" (
    echo [PrismFlow] Cleaning build outputs...
    call "%GRADLE_CMD%" :app:clean
    if errorlevel 1 goto :fail
) else (
    echo Usage: build.bat [debug^|release^|bundle^|test^|verify^|clean]
    if "%RAW_ARG%"=="" pause
    popd
    exit /b 1
)

echo.
if "%RAW_ARG%"=="" pause
popd
exit /b 0

:run_gradle
call "%GRADLE_CMD%" %*
if not errorlevel 1 exit /b 0
echo [PrismFlow] Initial Gradle run failed; retrying without incremental/configuration cache...
call "%GRADLE_CMD%" %* -Pkotlin.incremental=false --no-configuration-cache
exit /b %ERRORLEVEL%

:fail
echo.
echo [PrismFlow] Build failed. Check the messages above.
pause
popd
exit /b 1

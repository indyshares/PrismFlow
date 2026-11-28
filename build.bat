@echo off
setlocal enabledelayedexpansion

pushd "%~dp0" >nul
set "MODE=%~1"
if "%MODE%"=="" set "MODE=debug"

where gradle >nul 2>&1
if %ERRORLEVEL%==0 (
    set "GRADLE_CMD=gradle"
) else if exist ".\gradlew.bat" (
    set "GRADLE_CMD=.\gradlew.bat"
) else (
    echo Error: Neither gradle nor gradlew.bat was found.
    popd
    exit /b 1
)

if /I "%MODE%"=="debug" (
    echo [PrismFlow] Building Debug APK...
    call :run_gradle :app:assembleDebug
    if errorlevel 1 goto :fail
    echo [PrismFlow] Output: app\build\outputs\apk\debug\
) else if /I "%MODE%"=="release" (
    echo [PrismFlow] Building Release APK...
    call :run_gradle :app:assembleRelease
    if errorlevel 1 goto :fail
    echo [PrismFlow] Output: app\build\outputs\apk\release\
) else if /I "%MODE%"=="bundle" (
    echo [PrismFlow] Building Release App Bundle ^(.aab^)...
    call :run_gradle :app:bundleRelease
    if errorlevel 1 goto :fail
    echo [PrismFlow] Output: app\build\outputs\bundle\release\
) else if /I "%MODE%"=="aab" (
    echo [PrismFlow] Building Release App Bundle ^(.aab^)...
    call :run_gradle :app:bundleRelease
    if errorlevel 1 goto :fail
    echo [PrismFlow] Output: app\build\outputs\bundle\release\
) else if /I "%MODE%"=="test" (
    echo [PrismFlow] Running Unit and Robolectric Tests...
    call :run_gradle :app:testDebugUnitTest
    if errorlevel 1 goto :fail
) else if /I "%MODE%"=="verify" (
    echo [PrismFlow] Running Tests + Building Debug APK...
    call :run_gradle :app:testDebugUnitTest :app:assembleDebug
    if errorlevel 1 goto :fail
    echo [PrismFlow] Output: app\build\outputs\apk\debug\
) else if /I "%MODE%"=="clean" (
    echo [PrismFlow] Cleaning build outputs...
    call %GRADLE_CMD% :app:clean
    if errorlevel 1 goto :fail
) else (
    echo Usage: build.bat [debug^|release^|bundle^|test^|verify^|clean]
    popd
    exit /b 1
)

popd
exit /b 0

:run_gradle
call %GRADLE_CMD% %*
if not errorlevel 1 exit /b 0
echo [PrismFlow] Initial Gradle run failed; retrying without incremental/configuration cache...
call %GRADLE_CMD% %* -Pkotlin.incremental=false --no-configuration-cache
exit /b %ERRORLEVEL%

:fail
popd
exit /b 1

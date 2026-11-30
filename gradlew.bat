@echo off
setlocal
set DIRNAME=%~dp0
if exist "%DIRNAME%gradle\wrapper\gradle-wrapper.jar" (
    java -Xmx64m -Xms64m -jar "%DIRNAME%gradle\wrapper\gradle-wrapper.jar" %*
) else (
    where gradle >nul 2>nul
    if %ERRORLEVEL% EQU 0 (
        gradle %*
    ) else (
        echo Gradle wrapper JAR not found. Open in Android Studio or run: gradle wrapper --gradle-version 8.7
        exit /b 1
    )
)

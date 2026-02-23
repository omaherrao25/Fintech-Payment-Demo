@REM Maven Wrapper for Windows
@echo off
setlocal

set "MAVEN_PROJECTBASEDIR=%~dp0"
set "MAVEN_CMD=mvn"

where mvn >nul 2>&1
if %ERRORLEVEL% equ 0 (
    %MAVEN_CMD% %*
) else (
    echo Maven not found. Please install Maven.
    exit /b 1
)

endlocal

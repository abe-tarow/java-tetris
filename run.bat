@echo off
setlocal
cd /d "%~dp0"

set "JAVAC_CMD="
set "JAVA_CMD="

where javac >nul 2>&1
if not errorlevel 1 (
    set "JAVAC_CMD=javac"
    set "JAVA_CMD=java"
)

if not defined JAVAC_CMD if defined JAVA_HOME (
    if exist "%JAVA_HOME%\bin\javac.exe" (
        set "JAVAC_CMD=%JAVA_HOME%\bin\javac.exe"
        set "JAVA_CMD=%JAVA_HOME%\bin\java.exe"
    )
)

if not defined JAVAC_CMD (
    for /d %%D in ("C:\Program Files\Eclipse Adoptium\jdk-21*") do (
        if exist "%%D\bin\javac.exe" (
            set "JAVAC_CMD=%%D\bin\javac.exe"
            set "JAVA_CMD=%%D\bin\java.exe"
        )
    )
)

if not defined JAVAC_CMD (
    echo [ERROR] OpenJDK 21 not found. Make sure JDK 21 is installed.
    pause
    exit /b 1
)

if not exist out mkdir out
"%JAVAC_CMD%" --release 21 -encoding UTF-8 -cp "lib/*" -d out src\tetris\*.java
if errorlevel 1 (
    echo [ERROR] Failed to compile with OpenJDK 21.
    pause
    exit /b 1
)

"%JAVA_CMD%" -cp "out;lib/*" tetris.TetrisApp
endlocal

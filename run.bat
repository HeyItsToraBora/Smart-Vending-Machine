@echo off
REM Compiles and runs the Smart Vending Machine.
REM Usage: run.bat            (menu)
REM        run.bat --demo
REM        run.bat --benchmark [--quick]
cd /d "%~dp0"
if not exist out mkdir out
javac -d out src\vending\*.java test\vending\*.java
if errorlevel 1 (
    echo Compilation failed. Make sure a JDK is installed and javac is on PATH.
    pause
    exit /b 1
)
java -cp out vending.Main %*
if "%~1"=="" pause

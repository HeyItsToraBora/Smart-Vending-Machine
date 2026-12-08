@echo off
REM Compiles and runs the tests.
cd /d "%~dp0"
if not exist out mkdir out
javac -d out src\vending\*.java test\vending\*.java
if errorlevel 1 (
    echo Compilation failed.
    pause
    exit /b 1
)
java -cp out vending.TestRunner
pause

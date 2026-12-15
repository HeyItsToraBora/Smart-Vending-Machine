@echo off
REM Compiles the project and opens the HTML/CSS interface in your browser.
REM Keep this window open while you use the GUI; close it to stop the server.
cd /d "%~dp0"
if not exist out mkdir out
javac -d out src\vending\*.java test\vending\*.java
if errorlevel 1 (
    echo Compilation failed. Make sure a JDK is installed and javac is on PATH.
    pause
    exit /b 1
)
java -cp out vending.Main --gui

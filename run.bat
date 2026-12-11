@echo off
rem EduNavigator one-click start for Windows. Double-click this file or run it from a terminal.
setlocal
cd /d "%~dp0"

where java >nul 2>nul
if errorlevel 1 (
  echo Java was not found. Install JDK 17 or later from https://adoptium.net and run this file again.
  pause
  exit /b 1
)

if not exist "target\edunavigator.jar" (
  echo First run: building EduNavigator. This needs internet once and takes about a minute...
  where mvn >nul 2>nul
  if errorlevel 1 (
    call "%~dp0mvnw.cmd" -q -B -DskipTests package
  ) else (
    call mvn -q -B -DskipTests package
  )
  if not exist "target\edunavigator.jar" (
    echo Build failed. See the messages above, or open the folder in an IDE as a Maven project.
    pause
    exit /b 1
  )
)

java -jar "%~dp0target\edunavigator.jar" %*
pause

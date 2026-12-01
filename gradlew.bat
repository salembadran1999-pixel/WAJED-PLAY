@echo off
setlocal
set GRADLE_VERSION=8.13
set GRADLE_HOME_BASE=%USERPROFILE%\.gradle\manual-distributions
set GRADLE_HOME=%GRADLE_HOME_BASE%\gradle-%GRADLE_VERSION%
if not exist "%GRADLE_HOME%\bin\gradle.bat" (
  if not exist "%GRADLE_HOME_BASE%" mkdir "%GRADLE_HOME_BASE%"
  echo Downloading pinned Gradle %GRADLE_VERSION% (first run only)...
  powershell -NoProfile -ExecutionPolicy Bypass -Command "Invoke-WebRequest -Uri 'https://services.gradle.org/distributions/gradle-%GRADLE_VERSION%-bin.zip' -OutFile '%GRADLE_HOME_BASE%\gradle-%GRADLE_VERSION%-bin.zip'; Expand-Archive -Path '%GRADLE_HOME_BASE%\gradle-%GRADLE_VERSION%-bin.zip' -DestinationPath '%GRADLE_HOME_BASE%' -Force"
  if not exist "%GRADLE_HOME%\bin\gradle.bat" exit /b 1
)
call "%GRADLE_HOME%\bin\gradle.bat" %*
exit /b %ERRORLEVEL%

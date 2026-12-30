@echo off
setlocal EnableExtensions DisableDelayedExpansion
pushd "%~dp0" || exit /b 1
if not defined JAVA_HOME if exist "D:\android-tools\jdk21\bin\java.exe" set "JAVA_HOME=D:\android-tools\jdk21"
if not defined ANDROID_HOME if defined ANDROID_SDK_ROOT set "ANDROID_HOME=%ANDROID_SDK_ROOT%"
if not defined ANDROID_HOME if exist "D:\android-tools\sdk" set "ANDROID_HOME=D:\android-tools\sdk"
if not defined ANDROID_HOME set "ANDROID_HOME=%LOCALAPPDATA%\Android\Sdk"
if not defined GRADLE_USER_HOME if exist "D:\android-tools\gradle-home" set "GRADLE_USER_HOME=D:\android-tools\gradle-home"
if not exist "target\android-tmp" mkdir "target\android-tmp"
set "TEMP=%CD%\target\android-tmp"
set "TMP=%TEMP%"
set "edition=Standard"
if /i "%~1"=="-Private" set "edition=Personal"
if /i "%~2"=="-Private" set "edition=Personal"
set "network="
if /i "%~1"=="-Offline" set "network=-Offline"
if /i "%~2"=="-Offline" set "network=-Offline"
"%SystemRoot%\System32\WindowsPowerShell\v1.0\powershell.exe" -NoProfile -ExecutionPolicy RemoteSigned -File "%~dp0android\package.ps1" -Edition %edition% %network%
set "result=%errorlevel%"
popd
if "%~1"=="" pause
exit /b %result%

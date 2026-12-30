@echo off
setlocal EnableExtensions DisableDelayedExpansion
set "interactive="
if "%~1"=="" set "interactive=1"
pushd "%~dp0" || goto :noDirectory
echo MoMoMedia - Windows release
if not "%~2"=="" goto :usage
if /i "%~1"=="-BuildOnly" goto :build
if /i "%~1"=="-Private" goto :private
if /i "%~1"=="-KeysOnly" goto :keysOnly
if /i "%~1"=="-ConfigureKeys" goto :configure
if not defined interactive goto :usage

:configure
echo Quran text, tafsir and audio work without keys. Gemini is only for AI explanations.
echo Private builds contain an extractable Gemini key. Never share them.
"%SystemRoot%\System32\choice.exe" /C YN /M "Build a PRIVATE player and installer with Gemini"
if errorlevel 3 goto :failed
if errorlevel 2 goto :build
if not errorlevel 1 goto :failed

:private
set "CARGO_TARGET_DIR=%CD%\target\private"
echo PRIVATE BUILD - The player and installer will contain your Gemini key.
echo [1/2] Building private MoMoMedia.exe
"%SystemRoot%\System32\WindowsPowerShell\v1.0\powershell.exe" -NoProfile -ExecutionPolicy RemoteSigned -File "%~dp0build.ps1" -PrivatePlayer
if errorlevel 1 goto :failed
goto :installer

:build
set "CARGO_TARGET_DIR=%CD%\target"
echo [1/2] Building MoMoMedia.exe
cargo build --locked --release -p momo-media
if errorlevel 1 goto :failed

:installer
set "MOMO_MEDIA_EXE=%CARGO_TARGET_DIR%\release\MoMoMedia.exe"
echo [2/2] Building MoMoMedia-Setup.exe
cargo build --locked --release -p momo-installer
if errorlevel 1 goto :failed
echo Player    "%MOMO_MEDIA_EXE%"
echo Installer "%CARGO_TARGET_DIR%\release\MoMoMedia-Setup.exe"

:done
popd
if defined interactive pause
exit /b 0

:keysOnly
echo Changing an embedded key requires rebuilding. Run build.cmd -Private.
popd
exit /b 2

:usage
echo Usage: build.cmd [-Private ^| -BuildOnly ^| -ConfigureKeys]
popd
exit /b 2

:failed
popd
:noDirectory
echo MoMoMedia stopped. Check the error above.
if defined interactive pause
exit /b 1

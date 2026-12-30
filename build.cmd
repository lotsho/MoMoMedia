@echo off
setlocal EnableExtensions DisableDelayedExpansion
set "interactive="
if "%~1"=="" set "interactive=1"
pushd "%~dp0" || goto :noDirectory
echo MoMoMedia - Windows release
if not "%~2"=="" goto :usage
if /i "%~1"=="-BuildOnly" goto :build
if /i "%~1"=="-KeysOnly" goto :configure
if /i "%~1"=="-ConfigureKeys" goto :configure
if not defined interactive goto :usage

:configure
echo Quran text, tafsir and audio work without keys. Gemini is only for AI explanations.
echo Press N to skip or keep a saved key.
call :credential Gemini
if errorlevel 1 goto :failed
if defined interactive goto :build
echo Optional UmmahAPI key for higher request limits only.
call :credential Ummah
if errorlevel 1 goto :failed
if /i "%~1"=="-KeysOnly" goto :done

:build
set "CARGO_TARGET_DIR=%CD%\target"
set "MOMO_MEDIA_EXE=%CARGO_TARGET_DIR%\release\MoMoMedia.exe"
echo [1/2] Building MoMoMedia.exe
cargo build --locked --release -p momo-media
if errorlevel 1 goto :failed
echo [2/2] Building MoMoMedia-Setup.exe
cargo build --locked --release -p momo-installer
if errorlevel 1 goto :failed
echo Player    "%MOMO_MEDIA_EXE%"
echo Installer "%CARGO_TARGET_DIR%\release\MoMoMedia-Setup.exe"

:done
popd
if defined interactive pause
exit /b 0

:credential
"%SystemRoot%\System32\choice.exe" /C YN /M "Add or replace your %~1 API key"
if errorlevel 3 exit /b 1
if errorlevel 2 exit /b 0
if not errorlevel 1 exit /b 1
echo Enter the API key at the Windows password prompt.
rem Windows prompts directly so the key never enters a batch variable or argument.
"%SystemRoot%\System32\cmdkey.exe" /generic:MoMoMedia.%~1 /user:%~1 /pass
exit /b %errorlevel%

:usage
echo Usage: build.cmd [-ConfigureKeys ^| -BuildOnly ^| -KeysOnly]
popd
exit /b 2

:failed
popd
:noDirectory
echo MoMoMedia stopped. Check the error above.
if defined interactive pause
exit /b 1

[CmdletBinding()]
param(
    [switch] $ConfigureKeys,
    [switch] $KeysOnly
)

$ErrorActionPreference = 'Stop'

if ($ConfigureKeys -or $KeysOnly) {
    foreach ($provider in 'Gemini', 'Ummah') {
        $choice = Read-Host "Add or replace the $provider API key for this Windows user? [y/N]"
        if ($choice -notin 'y', 'yes') { continue }
        Write-Host 'Enter the API key at the Windows password prompt.'
        # /pass with no value makes Windows prompt. Never pass a key as an argument.
        & "$env:SystemRoot\System32\cmdkey.exe" "/generic:MoMoMedia.$provider" "/user:$provider" /pass
        if ($LASTEXITCODE -ne 0) { throw "Could not store the $provider credential." }
    }
}
if ($KeysOnly) { return }

Push-Location -LiteralPath $PSScriptRoot
try {
    cargo build --locked --release -p momo-media
    if ($LASTEXITCODE -ne 0) { throw 'Player build failed.' }
    cargo build --locked --release -p momo-installer
    if ($LASTEXITCODE -ne 0) { throw 'Installer build failed.' }
} finally {
    Pop-Location
}

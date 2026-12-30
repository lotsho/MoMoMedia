[CmdletBinding()]
param(
    [switch] $ConfigureKeys,
    [switch] $KeysOnly,
    [switch] $PrivatePlayer
)

if ($PrivatePlayer) {
    $ErrorActionPreference = 'Stop'
    Set-Location -LiteralPath $PSScriptRoot
    $env:CARGO_TARGET_DIR = Join-Path $PSScriptRoot 'target\private'
    $secret = Read-Host 'Enter your Gemini API key (hidden)' -AsSecureString
    try {
        $key = [System.Net.NetworkCredential]::new('', $secret).Password.Trim()
        if ($key -cnotmatch '^[A-Za-z0-9._-]{20,256}$') {
            throw 'Invalid key format. Paste the raw API key without quotes or backslashes.'
        }
        # Only the temporary path goes to Cargo. A fresh path forces recompilation on rotation.
        $env:MOMO_GEMINI_FILE = [IO.Path]::GetTempFileName()
        try {
            [IO.File]::WriteAllText($env:MOMO_GEMINI_FILE, $key, [Text.Encoding]::ASCII)
            cargo build --locked --release -p momo-media --features private-gemini
            $status = $LASTEXITCODE
        } finally {
            [IO.File]::Delete($env:MOMO_GEMINI_FILE)
        }
    } finally {
        $secret.Dispose()
        $key = $null
    }
    exit $status
}

# Keep the previous PowerShell entry point for existing automation.
$mode = if ($KeysOnly) { '-KeysOnly' } elseif ($ConfigureKeys) { '-ConfigureKeys' } else { '-BuildOnly' }
& "$PSScriptRoot\build.cmd" $mode
exit $LASTEXITCODE

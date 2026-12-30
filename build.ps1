[CmdletBinding()]
param(
    [switch] $ConfigureKeys,
    [switch] $KeysOnly
)

# Keep the previous PowerShell entry point for existing automation.
$mode = if ($KeysOnly) { '-KeysOnly' } elseif ($ConfigureKeys) { '-ConfigureKeys' } else { '-BuildOnly' }
& "$PSScriptRoot\build.cmd" $mode
exit $LASTEXITCODE

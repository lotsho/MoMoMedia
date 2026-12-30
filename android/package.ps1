param(
    [ValidateSet('Standard', 'Personal')] [string] $Edition = 'Standard',
    [switch] $Offline
)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$personal = $Edition -eq 'Personal'
$folder = if ($personal) { 'target\android-private' } else { 'dist' }
$output = Join-Path $root $folder
$name = if ($personal) { 'MoMoMedia-private.apk' } else { 'MoMoMedia.apk' }
$destination = Join-Path $output $name
$variant = $Edition.ToLowerInvariant()
$apk = Join-Path $PSScriptRoot "build\outputs\apk\$variant\debug\MoMoMedia-$variant-debug.apk"
$gradleArgs = @('-p', $PSScriptRoot, "assemble${Edition}Debug")
if ($Offline) { $gradleArgs += '--offline' }
[IO.Directory]::CreateDirectory($output) | Out-Null
$wroteKey = $false
try {
    if ($personal) {
        Write-Warning 'The APK and intermediate files contain an extractable Gemini key. Keep them private.'
        $secret = Read-Host 'Gemini API key (hidden)' -AsSecureString
        $key = [Net.NetworkCredential]::new('', $secret).Password.Trim()
        if ($key -cnotmatch '^[A-Za-z0-9._-]{20,256}$') { throw 'Enter a raw Gemini key.' }
        $keyDir = Join-Path $output 'key'
        [IO.Directory]::CreateDirectory($keyDir) | Out-Null
        $keyFile = Join-Path $keyDir 'gemini.key'
        [IO.File]::WriteAllText($keyFile, $key, [Text.Encoding]::ASCII)
        $wroteKey = $true
    }
    & "$PSScriptRoot\gradlew.bat" @gradleArgs
    if ($LASTEXITCODE -ne 0) { throw 'Android build failed.' }
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $package = [IO.Compression.ZipFile]::OpenRead($apk)
    try {
        $hasKey = $null -ne $package.GetEntry('assets/gemini.key')
        if ($hasKey -ne $personal) { throw 'APK key configuration mismatch.' }
    } finally {
        $package.Dispose()
    }
    Copy-Item -LiteralPath $apk -Destination $destination -Force
    Write-Host "APK saved to $destination"
} finally {
    if ($wroteKey) { [IO.File]::Delete($keyFile) }
    if ($personal -and $secret) { $secret.Dispose() }
    $key = $null
}

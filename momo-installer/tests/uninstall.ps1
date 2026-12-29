# Run with Windows PowerShell. Only exercise file cleanup in an isolated fixture.
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot '..\src\uninstall.ps1')

$root = [IO.Directory]::CreateDirectory(
    [IO.Path]::Combine([IO.Path]::GetTempPath(), 'MoMoMediaTest-' + [guid]::NewGuid())
).FullName
$install = Join-Path $root "Custom [media] & user's files"
$desktop = Join-Path $root 'Desktop'
$programs = Join-Path $root 'Programs'
$menu = Join-Path $programs 'MoMoMedia'
$player = Join-Path $install 'MoMoMedia.exe'
$uninstaller = Join-Path $install 'MoMoMedia-Uninstall.exe'
$icon = Join-Path $install 'mo-icon.ico'
$shortcut = Join-Path $desktop 'MoMoMedia.lnk'
$playLink = Join-Path $menu 'MoMoMedia.lnk'
$removeLink = Join-Path $menu 'Uninstall MoMoMedia.lnk'
$other = Join-Path $install 'notes.txt'
$nested = Join-Path $install 'Music\keep.mp3'
$otherMenu = Join-Path $menu 'other.txt'

function Assert-MoMoMediaTest($Condition, $Message) {
    if (!$Condition) { throw $Message }
}

try {
    foreach ($dir in @($install, $desktop, $menu, [IO.Path]::GetDirectoryName($nested))) {
        [void][IO.Directory]::CreateDirectory($dir)
    }
    foreach ($file in @($player, $uninstaller, $icon, $other, $nested, $otherMenu)) {
        [IO.File]::WriteAllText($file, 'fixture')
    }
    $shell = New-Object -ComObject WScript.Shell
    foreach ($path in @($shortcut, $playLink, $removeLink)) {
        $link = $shell.CreateShortcut($path)
        $link.TargetPath = if ($path -eq $shortcut) { $other }
                           elseif ($path -eq $playLink) { $player }
                           else { $uninstaller }
        $link.Save()
    }

    foreach ($invalid in @('', $desktop)) {
        $rejected = $false
        try { Remove-MoMoMediaFiles $invalid $uninstaller $desktop $programs }
        catch { $rejected = $true }
        Assert-MoMoMediaTest $rejected 'Missing or mismatched registration accepted.'
        Assert-MoMoMediaTest ([IO.File]::Exists($player)) 'Removed files before validation.'
    }

    $lock = [IO.File]::Open($player, 'Open', 'Read', 'None')
    try {
        $failed = $false
        try { Remove-MoMoMediaFiles $install $uninstaller $desktop $programs }
        catch { $failed = $true }
        Assert-MoMoMediaTest $failed 'Cleanup silently succeeded with a locked player.'
        Assert-MoMoMediaTest ([IO.File]::Exists($uninstaller)) 'Cannot retry uninstall.'
    } finally {
        $lock.Dispose()
    }

    Remove-MoMoMediaFiles $install $uninstaller $desktop $programs
    foreach ($file in @($other, $nested, $otherMenu)) {
        Assert-MoMoMediaTest ([IO.File]::ReadAllText($file) -eq 'fixture') "Changed $file"
    }
    Assert-MoMoMediaTest ([IO.File]::Exists($shortcut)) 'Removed a shortcut to another target.'
    foreach ($file in @($player, $uninstaller, $icon, $playLink, $removeLink)) {
        Assert-MoMoMediaTest (![IO.File]::Exists($file)) "Left behind $file"
    }

    # A dedicated installation with no unrelated files should disappear entirely.
    $dedicated = Join-Path $root 'MoMoMedia'
    [void][IO.Directory]::CreateDirectory($dedicated)
    $exe = Join-Path $dedicated 'MoMoMedia-Uninstall.exe'
    [IO.File]::WriteAllText($exe, 'fixture')
    Remove-MoMoMediaFiles $dedicated $exe $null $null
    Assert-MoMoMediaTest (![IO.Directory]::Exists($dedicated)) 'Empty install folder remains.'
    Write-Output 'Uninstall regression tests passed.'
} finally {
    if ([IO.Path]::GetDirectoryName($root) -eq [IO.Path]::GetTempPath().TrimEnd('\') -and
        [IO.Path]::GetFileName($root) -match '^MoMoMediaTest-[0-9a-f-]{36}$') {
        Remove-Item -LiteralPath $root -Recurse -Force
    }
}

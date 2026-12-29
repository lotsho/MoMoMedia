function Remove-PulseShortcut($Path, $Target) {
    if ([IO.File]::Exists($Path)) {
        $shell = New-Object -ComObject WScript.Shell
        if ($shell.CreateShortcut($Path).TargetPath -eq $Target) {
            [IO.File]::Delete($Path)
        }
    }
}

function Remove-PulseEmptyFolder($Path) {
    # Never follow a directory junction or remove a folder's contents.
    if (![IO.Directory]::Exists($Path)) { return }
    if ([IO.File]::GetAttributes($Path) -band [IO.FileAttributes]::ReparsePoint) { return }
    if (![IO.Directory]::GetFileSystemEntries($Path).Length) {
        [IO.Directory]::Delete($Path, $false)
    }
}

function Remove-PulseFiles($Location, $Uninstaller, $Desktop, $Programs) {
    if ([string]::IsNullOrWhiteSpace($Location) -or
        ![IO.Path]::IsPathRooted($Location) -or
        [IO.Path]::Combine($Location, 'PulseMedia-Uninstall.exe') -cne $Uninstaller) {
        throw 'The uninstaller does not match the registered PulseMedia installation.'
    }
    if ([IO.File]::GetAttributes($Location) -band [IO.FileAttributes]::ReparsePoint) {
        throw 'Cannot safely remove files through a directory link.'
    }

    $player = [IO.Path]::Combine($Location, 'PulseMedia.exe')
    [IO.File]::Delete($player)
    [IO.File]::Delete([IO.Path]::Combine($Location, 'mo-icon.ico'))
    if ($Desktop) {
        Remove-PulseShortcut ([IO.Path]::Combine($Desktop, 'PulseMedia.lnk')) $player
    }
    if ($Programs) {
        $menu = [IO.Path]::Combine($Programs, 'PulseMedia')
        if ([IO.Directory]::Exists($menu) -and
            !([IO.File]::GetAttributes($menu) -band [IO.FileAttributes]::ReparsePoint)) {
            Remove-PulseShortcut ([IO.Path]::Combine($menu, 'PulseMedia.lnk')) $player
            Remove-PulseShortcut ([IO.Path]::Combine($menu, 'Uninstall PulseMedia.lnk')) $Uninstaller
            Remove-PulseEmptyFolder $menu
        }
    }
    [IO.File]::Delete($Uninstaller)
    Remove-PulseEmptyFolder $Location
}

function Invoke-PulseUninstall {
    $ErrorActionPreference = 'Stop'
    Add-Type -AssemblyName System.Windows.Forms
    try {
        $parent = Get-Process -Id $env:PULSE_UNINSTALL_PID -ErrorAction SilentlyContinue
        if ($parent -and !$parent.WaitForExit(15000)) {
            throw 'The uninstaller is still running.'
        }
        $key = 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Uninstall\PulseMedia'
        $location = (Get-ItemProperty -LiteralPath $key -Name InstallLocation).InstallLocation
        Remove-PulseFiles $location $env:PULSE_UNINSTALL_EXE (
            [Environment]::GetFolderPath('Desktop')
        ) ([Environment]::GetFolderPath('Programs'))
        Remove-Item -LiteralPath $key -Force
        $message = 'PulseMedia has been uninstalled.'
    } catch {
        $message = 'Uninstall could not finish. ' + $_.Exception.Message
    }
    [void][System.Windows.Forms.MessageBox]::Show($message, 'PulseMedia Uninstall')
}

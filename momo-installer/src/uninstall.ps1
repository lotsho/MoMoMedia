function Remove-MoMoMediaShortcut($Path, $Target) {
    if ([IO.File]::Exists($Path)) {
        $shell = New-Object -ComObject WScript.Shell
        if ($shell.CreateShortcut($Path).TargetPath -eq $Target) {
            [IO.File]::Delete($Path)
        }
    }
}

function Remove-MoMoMediaEmptyFolder($Path) {
    # Never follow a directory junction or remove a folder's contents.
    if (![IO.Directory]::Exists($Path)) { return }
    if ([IO.File]::GetAttributes($Path) -band [IO.FileAttributes]::ReparsePoint) { return }
    if (![IO.Directory]::GetFileSystemEntries($Path).Length) {
        [IO.Directory]::Delete($Path, $false)
    }
}

function Remove-MoMoMediaFiles($Location, $Uninstaller, $Desktop, $Programs) {
    if ([string]::IsNullOrWhiteSpace($Location) -or
        ![IO.Path]::IsPathRooted($Location) -or
        [IO.Path]::Combine($Location, 'MoMoMedia-Uninstall.exe') -cne $Uninstaller) {
        throw 'The uninstaller does not match the registered MoMoMedia installation.'
    }
    if ([IO.File]::GetAttributes($Location) -band [IO.FileAttributes]::ReparsePoint) {
        throw 'Cannot safely remove files through a directory link.'
    }

    $player = [IO.Path]::Combine($Location, 'MoMoMedia.exe')
    [IO.File]::Delete($player)
    [IO.File]::Delete([IO.Path]::Combine($Location, 'mo-icon.ico'))
    if ($Desktop) {
        Remove-MoMoMediaShortcut ([IO.Path]::Combine($Desktop, 'MoMoMedia.lnk')) $player
    }
    if ($Programs) {
        $menu = [IO.Path]::Combine($Programs, 'MoMoMedia')
        if ([IO.Directory]::Exists($menu) -and
            !([IO.File]::GetAttributes($menu) -band [IO.FileAttributes]::ReparsePoint)) {
            Remove-MoMoMediaShortcut ([IO.Path]::Combine($menu, 'MoMoMedia.lnk')) $player
            Remove-MoMoMediaShortcut ([IO.Path]::Combine($menu, 'Uninstall MoMoMedia.lnk')) $Uninstaller
            Remove-MoMoMediaEmptyFolder $menu
        }
    }
    [IO.File]::Delete($Uninstaller)
    Remove-MoMoMediaEmptyFolder $Location
}

function Invoke-MoMoMediaUninstall {
    $ErrorActionPreference = 'Stop'
    Add-Type -AssemblyName System.Windows.Forms
    try {
        $parent = Get-Process -Id $env:MOMO_UNINSTALL_PID -ErrorAction SilentlyContinue
        if ($parent -and !$parent.WaitForExit(15000)) {
            throw 'The uninstaller is still running.'
        }
        $key = 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Uninstall\MoMoMedia'
        $location = (Get-ItemProperty -LiteralPath $key -Name InstallLocation).InstallLocation
        Remove-MoMoMediaFiles $location $env:MOMO_UNINSTALL_EXE (
            [Environment]::GetFolderPath('Desktop')
        ) ([Environment]::GetFolderPath('Programs'))
        Remove-Item -LiteralPath $key -Force
        $message = 'MoMoMedia has been uninstalled.'
    } catch {
        $message = 'Uninstall could not finish. ' + $_.Exception.Message
    }
    [void][System.Windows.Forms.MessageBox]::Show($message, 'MoMoMedia Uninstall')
}

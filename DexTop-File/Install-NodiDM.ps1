$ErrorActionPreference = 'Stop'
$installDir = Join-Path $env:LOCALAPPDATA 'Programs\NodiDM'
New-Item -ItemType Directory -Force -Path $installDir | Out-Null
$srcDir = if (Test-Path "$PSScriptRoot\build\NodiDM.exe") { "$PSScriptRoot\build" } else { $PSScriptRoot }
Copy-Item "$srcDir\NodiDM.exe" "$installDir\NodiDM.exe" -Force
Copy-Item "$srcDir\NodiDM-Host.exe" "$installDir\NodiDM-Host.exe" -Force
(Get-Item "$installDir\NodiDM.exe").LastWriteTimeUtc = [DateTime]::UtcNow
# Create Desktop shortcut & refresh Windows shell icon cache
$lnkPath = Join-Path ([Environment]::GetFolderPath('Desktop')) 'NodiDM.lnk'
$ws = New-Object -ComObject WScript.Shell
$lnk = $ws.CreateShortcut($lnkPath)
$lnk.TargetPath = "$installDir\NodiDM.exe"
$lnk.WorkingDirectory = $installDir
$lnk.IconLocation = "$installDir\NodiDM.exe,0"
$lnk.Save()
(Get-Item $lnkPath).LastWriteTimeUtc = [DateTime]::UtcNow
ie4uinit.exe -show

Write-Output "NodiDM installed successfully to $installDir (Desktop shortcut ready)."

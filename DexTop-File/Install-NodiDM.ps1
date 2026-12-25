$ErrorActionPreference = 'Stop'
$installDir = Join-Path $env:LOCALAPPDATA 'NodiDM'
New-Item -ItemType Directory -Force -Path $installDir | Out-Null
$srcDir = if (Test-Path "$PSScriptRoot\build\NodiDM.exe") { "$PSScriptRoot\build" } else { $PSScriptRoot }
Copy-Item "$srcDir\NodiDM.exe" "$installDir\NodiDM.exe" -Force
Copy-Item "$srcDir\NodiDM-Host.exe" "$installDir\NodiDM-Host.exe" -Force
# Create Desktop shortcut
$ws = New-Object -ComObject WScript.Shell
$lnk = $ws.CreateShortcut((Join-Path ([Environment]::GetFolderPath('Desktop')) 'NodiDM.lnk'))
$lnk.TargetPath = "$installDir\NodiDM.exe"
$lnk.WorkingDirectory = $installDir
$lnk.IconLocation = "$installDir\NodiDM.exe,0"
$lnk.Save()

Write-Output "NodiDM installed successfully to $installDir (Desktop shortcut ready)."

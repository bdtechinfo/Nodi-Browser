$ErrorActionPreference = 'Stop'
$installDir = Join-Path $env:LOCALAPPDATA 'NodiDM'
$binDir = Join-Path $installDir 'bin'
New-Item -ItemType Directory -Force -Path $binDir | Out-Null

# Copy NodiDM.exe, NodiDM-Host.exe, and any bundled bin/ tools
$srcDir = if (Test-Path "$PSScriptRoot\build\NodiDM.exe") { "$PSScriptRoot\build" } else { $PSScriptRoot }
Copy-Item "$srcDir\NodiDM.exe" "$installDir\NodiDM.exe" -Force
Copy-Item "$srcDir\NodiDM-Host.exe" "$installDir\NodiDM-Host.exe" -Force
if (Test-Path "$srcDir\bin\yt-dlp.exe") { Copy-Item "$srcDir\bin\yt-dlp.exe" "$binDir\yt-dlp.exe" -Force }
if (Test-Path "$srcDir\bin\ffmpeg.exe") { Copy-Item "$srcDir\bin\ffmpeg.exe" "$binDir\ffmpeg.exe" -Force }

# Auto-download yt-dlp.exe if not bundled
if (!(Test-Path "$binDir\yt-dlp.exe")) {
  Write-Output 'Downloading yt-dlp.exe media engine...'
  [Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
  Invoke-WebRequest -Uri 'https://github.com/yt-dlp/yt-dlp/releases/latest/download/yt-dlp.exe' -OutFile "$binDir\yt-dlp.exe" -UseBasicParsing
}

# Register Firefox Native Messaging Host (PS 5.1 & 7+ compatible)
$manifest = Join-Path $installDir 'io.nodi.dm.json'
$json = @{name='io.nodi.dm';description='NodiDM Windows';path="$installDir\NodiDM-Host.exe";type='stdio';allowed_extensions=@('nodidm@bdtechinfo.github.io')} | ConvertTo-Json
[System.IO.File]::WriteAllText($manifest, $json, (New-Object System.Text.UTF8Encoding($false)))
$ffKey = 'HKCU:\Software\Mozilla\NativeMessagingHosts\io.nodi.dm'
if (!(Test-Path $ffKey)) { New-Item -Path $ffKey -Force | Out-Null }
Set-Item -Path $ffKey -Value $manifest

# Create Desktop shortcut
$ws = New-Object -ComObject WScript.Shell
$lnk = $ws.CreateShortcut((Join-Path ([Environment]::GetFolderPath('Desktop')) 'NodiDM.lnk'))
$lnk.TargetPath = "$installDir\NodiDM.exe"
$lnk.WorkingDirectory = $installDir
$lnk.IconLocation = "$installDir\NodiDM.exe,0"
$lnk.Save()

Write-Output "NodiDM installed successfully to $installDir (Desktop shortcut + Firefox host ready)."

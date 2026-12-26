$ErrorActionPreference='Stop'
$hostExe = Join-Path $PSScriptRoot 'build\NodiDM-Host.exe'
if (-not (Test-Path $hostExe)) {
  throw "NodiDM-Host.exe not found at $hostExe. Build DexTop-File first."
}
$hostPath = (Resolve-Path $hostExe).Path
$manifest = Join-Path $PSScriptRoot 'build\io.nodi.dm.json'
$json = [ordered]@{
  name = 'io.nodi.dm'
  description = 'NodiDM Windows'
  path = $hostPath
  type = 'stdio'
  allowed_extensions = @('nodidm@bdtechinfo.github.io', 'nodidm-addon@bdtechinfo.github.io')
} | ConvertTo-Json -Depth 3
[System.IO.File]::WriteAllText($manifest, $json + "`n", (New-Object System.Text.UTF8Encoding($false)))
$key = 'HKCU:\Software\Mozilla\NativeMessagingHosts\io.nodi.dm'
if (-not (Test-Path $key)) {
  New-Item -Path $key -Force | Out-Null
}
Set-Item -Path $key -Value $manifest
if ((Get-Item $key).GetValue('') -ne $manifest) {
  throw 'Host registration failed'
}
Write-Output "NodiDM registered for this Windows user: $manifest"

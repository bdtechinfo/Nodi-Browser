$ErrorActionPreference='Stop'
$hostPath=(Resolve-Path "$PSScriptRoot\build\NodiDM-Host.exe").Path
$manifest=Join-Path $PSScriptRoot 'build\io.nodi.dm.json'
$json = @{name='io.nodi.dm';description='NodiDM Windows';path=$hostPath;type='stdio';allowed_extensions=@('nodidm@bdtechinfo.github.io')} | ConvertTo-Json
[System.IO.File]::WriteAllText($manifest, $json, (New-Object System.Text.UTF8Encoding($false)))
$key='HKCU:\Software\Mozilla\NativeMessagingHosts\io.nodi.dm'
if(Test-Path $key){
 if((Get-Item $key).GetValue('') -ne $manifest){throw 'A different NodiDM host is already registered.'}
}else{
 New-Item -Path $key -Force | Out-Null
 Set-Item -Path $key -Value $manifest
}
if((Get-Item $key).GetValue('') -ne $manifest){throw 'Host registration failed'}
Write-Output 'NodiDM registered for this Windows user.'

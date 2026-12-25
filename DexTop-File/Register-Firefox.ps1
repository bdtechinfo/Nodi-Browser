$ErrorActionPreference='Stop'
$hostPath=(Resolve-Path "$PSScriptRoot\build\NodiDM-Host.exe").Path
$manifest=Join-Path $PSScriptRoot 'build\io.nodi.dm.json'
@{name='io.nodi.dm';description='NodiDM 0.31';path=$hostPath;type='stdio';allowed_extensions=@('nodidm@bdtechinfo.github.io')} | ConvertTo-Json | Set-Content $manifest -Encoding utf8NoBOM
$key='HKCU:\Software\Mozilla\NativeMessagingHosts\io.nodi.dm'
if(Test-Path $key){
 if((Get-Item $key).GetValue('') -ne $manifest){throw 'A different NodiDM host is already registered.'}
}else{
 New-Item -Path $key -Force | Out-Null
 Set-Item -Path $key -Value $manifest
}
if((Get-Item $key).GetValue('') -ne $manifest){throw 'Host registration failed'}
Write-Output 'NodiDM registered for this Windows user.'

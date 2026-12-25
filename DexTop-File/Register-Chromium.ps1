param(
 [Parameter(Mandatory)][ValidateSet('Chrome','Edge')][string]$Browser,
 [Parameter(Mandatory)][ValidatePattern('^[a-p]{32}$')][string]$ExtensionId
)
$ErrorActionPreference='Stop'
$hostPath=(Resolve-Path -LiteralPath "$PSScriptRoot\build\NodiDM-Host.exe").Path
$manifest=Join-Path $PSScriptRoot "build\io.nodi.dm.$Browser.json"
$vendor=if($Browser -eq 'Chrome'){'Google\Chrome'}else{'Microsoft\Edge'}
$key="HKCU:\Software\$vendor\NativeMessagingHosts\io.nodi.dm"
if((Test-Path $key) -and (Get-Item $key).GetValue('') -ne $manifest){
 throw 'Another NodiDM host is already registered for this browser.'
}
$origins=@("chrome-extension://$ExtensionId/")
if(Test-Path $manifest){
 $old=Get-Content -LiteralPath $manifest -Raw | ConvertFrom-Json
 if($old.name -ne 'io.nodi.dm' -or $old.path -ne $hostPath){throw 'Unexpected manifest'}
 $origins+=@($old.allowed_origins | Where-Object {$_ -cmatch '^chrome-extension://[a-p]{32}/$'})
}
$origins=@($origins | Select-Object -Unique)
$json = @{name='io.nodi.dm';description='NodiDM Windows';path=$hostPath;type='stdio';allowed_origins=$origins} | ConvertTo-Json
[System.IO.File]::WriteAllText($manifest, $json, (New-Object System.Text.UTF8Encoding($false)))
if(!(Test-Path $key)){New-Item -Path $key -Force | Out-Null}
Set-Item -Path $key -Value $manifest
if((Get-Item $key).GetValue('') -ne $manifest){throw 'Registration failed'}
Write-Output "NodiDM registered for $Browser."

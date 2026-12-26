$ErrorActionPreference='Stop'
$compiler="$env:WINDIR\Microsoft.NET\Framework64\v4.0.30319\csc.exe"
$target=Join-Path $PSScriptRoot 'build'
New-Item -ItemType Directory -Force $target | Out-Null
& $compiler /nologo /target:winexe /optimize+ "/resource:$PSScriptRoot\..\Project\res\mipmap-xxxhdpi\nodi.png,NodiBrand.png" "/win32icon:$PSScriptRoot\src\nodi.ico" /reference:System.Windows.Forms.dll /reference:System.Web.Extensions.dll /reference:System.IO.Compression.dll "/resource:$PSScriptRoot\src\UpdatePublic.xml,UpdatePublic.xml" /reference:System.Drawing.dll /reference:System.Security.dll "/out:$target\NodiDM.exe" "$PSScriptRoot\src\Shared.cs" "$PSScriptRoot\src\Engine.cs" "$PSScriptRoot\src\NodiIcons.cs" "$PSScriptRoot\src\NodiStore.cs" "$PSScriptRoot\src\BrowserBridge.cs" "$PSScriptRoot\src\App.cs" "$PSScriptRoot\src\Updater.cs"
if($LASTEXITCODE){throw 'Desktop build failed'}
& $compiler /nologo /target:exe /optimize+ "/resource:$PSScriptRoot\..\Project\res\mipmap-xxxhdpi\nodi.png,NodiBrand.png" "/win32icon:$PSScriptRoot\src\nodi.ico" /reference:System.Web.Extensions.dll /reference:System.Security.dll "/out:$target\NodiDM-Host.exe" "$PSScriptRoot\src\Shared.cs" "$PSScriptRoot\src\Host.cs"
if($LASTEXITCODE){throw 'Native host build failed'}

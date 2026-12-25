param([Parameter(Mandatory)][string]$OutputZip)
$ErrorActionPreference='Stop'
$zip=[IO.Path]::GetFullPath($OutputZip)
$app=Join-Path $PSScriptRoot 'build\NodiDM.exe'
$hostExe=Join-Path $PSScriptRoot 'build\NodiDM-Host.exe'
foreach($f in $app,$hostExe){if(!(Test-Path -LiteralPath $f -PathType Leaf)){throw "Build both EXEs first."}}
$v=[Diagnostics.FileVersionInfo]::GetVersionInfo($app).FileVersion
if($v -notmatch '^([0-9]+\.[0-9]+)\.0\.0$' -or [Diagnostics.FileVersionInfo]::GetVersionInfo($hostExe).FileVersion -ne $v){throw "EXE versions do not match."}
$version=$Matches[1]
if([IO.Path]::GetFileName($zip) -cne "NodiDM-Windows-$version.zip"){throw "Incorrect package name for version $version"}
if((Test-Path -LiteralPath $zip) -or (Test-Path -LiteralPath "$zip.sig")){throw "Refusing to overwrite an existing release."}
Add-Type -AssemblyName System.IO.Compression
Add-Type -AssemblyName System.IO.Compression.FileSystem
$archive=[IO.Compression.ZipFile]::Open($zip,[IO.Compression.ZipArchiveMode]::Create)
try {
 foreach($name in 'NodiDM.exe','NodiDM-Host.exe'){
  $null=[IO.Compression.ZipFileExtensions]::CreateEntryFromFile($archive,(Join-Path $PSScriptRoot "build\$name"),"build/$name")
 }
 foreach($name in 'Install-NodiDM.ps1','README.md'){
  $null=[IO.Compression.ZipFileExtensions]::CreateEntryFromFile($archive,(Join-Path $PSScriptRoot $name),$name)
 }
}finally{$archive.Dispose()}
if ($PSVersionTable.PSVersion.Major -ge 7) {
 & "$PSScriptRoot\Sign-Update.ps1" -Archive $zip
} else {
 & "$PSScriptRoot\Sign-Update-Jdk.ps1" -ProtectedKeyPath (Join-Path $PSScriptRoot '..\History\NodiDM-Signing\windows-key.dpapi') -InputZip $zip -OutputSig "$zip.sig"
}
$sig=[IO.File]::ReadAllBytes("$zip.sig")
if($sig.Length -ne 384){throw "Invalid signature size"}
$rsa=[Security.Cryptography.RSACryptoServiceProvider]::new()
try{
 $rsa.PersistKeyInCsp=$false
 $rsa.FromXmlString([IO.File]::ReadAllText((Join-Path $PSScriptRoot 'src\UpdatePublic.xml')))
 if(!$rsa.VerifyData([IO.File]::ReadAllBytes($zip),[Security.Cryptography.CryptoConfig]::MapNameToOID('SHA256'),$sig)){throw "Signature verification failed"}
}finally{$rsa.Dispose()}
Get-FileHash -LiteralPath $zip,"$zip.sig"

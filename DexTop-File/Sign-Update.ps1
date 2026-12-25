param([Parameter(Mandatory)][string]$Archive)
$ErrorActionPreference='Stop'
$path=(Resolve-Path -LiteralPath $Archive).Path
$key=Join-Path $PSScriptRoot '..\History\NodiDM-Signing\windows-key.dpapi'
$encrypted=[IO.File]::ReadAllBytes($key)
$private=[Security.Cryptography.ProtectedData]::Unprotect($encrypted,$null,[Security.Cryptography.DataProtectionScope]::CurrentUser)
$rsa=[Security.Cryptography.RSA]::Create()
try{
 $count=0
 $rsa.ImportPkcs8PrivateKey($private,[ref]$count)
 $data=[IO.File]::ReadAllBytes($path)
 $signature=$rsa.SignData($data,[Security.Cryptography.HashAlgorithmName]::SHA256,[Security.Cryptography.RSASignaturePadding]::Pkcs1)
 [IO.File]::WriteAllBytes("$path.sig",$signature)
}finally{
 [Array]::Clear($private,0,$private.Length)
 $rsa.Dispose()
}

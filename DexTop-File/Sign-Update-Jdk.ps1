param(
    [Parameter(Mandatory=$true)][string]$ProtectedKeyPath,
    [Parameter(Mandatory=$true)][string]$InputZip,
    [string]$OutputSig = "$InputZip.sig",
    [string]$EntropyPath = ""
)
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Security

if (!(Test-Path $ProtectedKeyPath)) { throw "Protected key file not found: $ProtectedKeyPath" }
if (!(Test-Path $InputZip)) { throw "Input ZIP not found: $InputZip" }

$java = (Get-Command java.exe -ErrorAction Stop).Source
$signerSrc = Join-Path $PSScriptRoot 'SignUpdate.java'
if (!(Test-Path $signerSrc)) { throw "Missing SignUpdate.java next to Sign-Update.ps1" }

$entropy = $null
if ($EntropyPath -and (Test-Path $EntropyPath)) {
    $entropy = [System.IO.File]::ReadAllBytes($EntropyPath)
}

$protected = [System.IO.File]::ReadAllBytes($ProtectedKeyPath)
$plain = [System.Security.Cryptography.ProtectedData]::Unprotect(
    $protected,
    $entropy,
    [System.Security.Cryptography.DataProtectionScope]::CurrentUser
)
try {
    $b64 = [Convert]::ToBase64String($plain)
    $psi = New-Object System.Diagnostics.ProcessStartInfo
    $psi.FileName = $java
    $psi.Arguments = "`"$signerSrc`" `"$InputZip`" `"$OutputSig`""
    $psi.UseShellExecute = $false
    $psi.RedirectStandardInput = $true
    $psi.RedirectStandardError = $true
    $psi.CreateNoWindow = $true
    $proc = [System.Diagnostics.Process]::Start($psi)
    $proc.StandardInput.Write($b64)
    $proc.StandardInput.Close()
    $b64 = $null
    $err = $proc.StandardError.ReadToEnd()
    $proc.WaitForExit()
    if ($proc.ExitCode -ne 0) { throw "Signing failed ($($proc.ExitCode)): $err" }
    Write-Output "Signature written to: $OutputSig ($((Get-Item $OutputSig).Length) bytes)"
} finally {
    [Array]::Clear($plain, 0, $plain.Length)
    $b64 = $null
}

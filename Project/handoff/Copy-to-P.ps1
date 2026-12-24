param([Parameter(Mandatory)][string]$DestinationRoot)
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path -LiteralPath $DestinationRoot).Path
$target = Join-Path $root (Split-Path -Leaf $PSScriptRoot)
if (Test-Path -LiteralPath $target) { throw "Already exists. Nothing overwritten: $target" }
function Test-NodiFiles([string]$dir) {
  foreach ($line in Get-Content -LiteralPath (Join-Path $PSScriptRoot 'SHA256SUMS.txt') -Encoding UTF8) {
    if ($line -notmatch '^([a-f0-9]{64})  (.+)$') { throw 'Invalid checksum file' }
    $expected = $Matches[1]
    $file = Join-Path $dir $Matches[2]
    if ((Get-FileHash -LiteralPath $file -Algorithm SHA256).Hash -ne $expected) { throw "Checksum failed: $file" }
  }
}
Test-NodiFiles $PSScriptRoot
[System.IO.Directory]::CreateDirectory($root) | Out-Null
New-Item -ItemType Directory -Path $target | Out-Null
Get-ChildItem -Force -LiteralPath $PSScriptRoot | ForEach-Object { Copy-Item -LiteralPath $_.FullName -Destination $target -Recurse }
Test-NodiFiles $target
Write-Output "Verified: $target"

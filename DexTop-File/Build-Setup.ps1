param(
 [string]$OutputExe = '',
 [string]$SignedFirefox = '',
 [switch]$UseExistingBuild
)
$ErrorActionPreference = 'Stop'
$compiler = "$env:WINDIR\Microsoft.NET\Framework64\v4.0.30319\csc.exe"
$target = Join-Path $PSScriptRoot 'build'

$muxer = Join-Path $target 'bin\ffmpeg.exe'
$extractor = Join-Path $target 'bin\yt-dlp.exe'
foreach ($name in $muxer, $extractor) {
 if (!(Test-Path -LiteralPath $name -PathType Leaf)) {
  throw "Missing bundled media tool: $name"
 }
}
& $muxer -v error -nostdin -f lavfi -i anullsrc=r=48000:cl=stereo -t 0.1 -c:a libopus -movflags empty_moov+frag_keyframe -f mp4 -y NUL
if ($LASTEXITCODE) { throw 'Bundled FFmpeg failed the Opus to MP4 test. Replace it before packaging.' }

if (!$UseExistingBuild) { & "$PSScriptRoot\build.ps1" }

$appExe = Join-Path $target 'NodiDM.exe'
$hostExe = Join-Path $target 'NodiDM-Host.exe'
$fileVer = [Diagnostics.FileVersionInfo]::GetVersionInfo($appExe).FileVersion
if ($fileVer -notmatch '^([0-9]+\.[0-9]+)\.0\.0$') {
 throw "Unexpected EXE version: $fileVer"
}
$version = $Matches[1]
if ([Diagnostics.FileVersionInfo]::GetVersionInfo($hostExe).FileVersion -ne $fileVer) {
 throw 'Desktop and bridge versions do not match.'
}
if ([string]::IsNullOrWhiteSpace($OutputExe)) {
 $OutputExe = Join-Path $target "NodiDM-Setup-$version.exe"
}
$outFull = [IO.Path]::GetFullPath($OutputExe)
$outParent = [IO.Path]::GetDirectoryName($outFull)
if ($outParent) { New-Item -ItemType Directory -Force $outParent | Out-Null }

$uninstExe = Join-Path $target 'Uninstall-NodiDM.exe'
& $compiler /nologo /target:winexe /optimize+ /define:UNINSTALLER_ONLY `
 "/win32icon:$PSScriptRoot\src\nodi.ico" `
 "/win32manifest:$PSScriptRoot\src\setup.manifest" `
 /reference:System.Windows.Forms.dll /reference:System.Drawing.dll `
 "/out:$uninstExe" `
 "$PSScriptRoot\src\Shared.cs" "$PSScriptRoot\src\NodiIcons.cs" "$PSScriptRoot\src\Setup.cs"
if ($LASTEXITCODE) { throw 'Uninstaller build failed' }

$payloadZip = Join-Path $target "Payload-$PID.zip"
if (Test-Path -LiteralPath $payloadZip) { Remove-Item -LiteralPath $payloadZip -Force }

Add-Type -AssemblyName System.IO.Compression
Add-Type -AssemblyName System.IO.Compression.FileSystem
$archive = [IO.Compression.ZipFile]::Open($payloadZip, [IO.Compression.ZipArchiveMode]::Create)
try {
 foreach ($name in 'NodiDM.exe', 'NodiDM-Host.exe', 'Uninstall-NodiDM.exe') {
  $null = [IO.Compression.ZipFileExtensions]::CreateEntryFromFile(
   $archive, (Join-Path $target $name), $name, [IO.Compression.CompressionLevel]::Optimal
  )
 }
 $null = [IO.Compression.ZipFileExtensions]::CreateEntryFromFile(
  $archive, (Join-Path $PSScriptRoot 'README.md'), 'README.md', [IO.Compression.CompressionLevel]::Optimal
 )
 $root = Split-Path $PSScriptRoot -Parent
 if (!$SignedFirefox) {
  $exactXpi = Join-Path $root "NodiDM-Firefox-$version-signed.xpi"
  $relXpi = Join-Path $root "Releases\0.41\NodiDM-Firefox-0.41-signed.xpi"
  if (Test-Path -LiteralPath $exactXpi -PathType Leaf) { $SignedFirefox = $exactXpi }
  elseif (Test-Path -LiteralPath $relXpi -PathType Leaf) { $SignedFirefox = $relXpi }
  else { throw "No Mozilla-signed Firefox XPI found for bundling." }
 }
 $xpi = [IO.Compression.ZipFile]::OpenRead((Resolve-Path -LiteralPath $SignedFirefox).Path)
 try {
  if (!$xpi.GetEntry('META-INF/mozilla.rsa')) { throw 'Mozilla signature missing' }
  $reader = [IO.StreamReader]::new($xpi.GetEntry('manifest.json').Open())
  try { $manifest = $reader.ReadToEnd() | ConvertFrom-Json } finally { $reader.Dispose() }
  if ($manifest.browser_specific_settings.gecko.id -notin @('nodidm@bdtechinfo.github.io','nodidm-addon@bdtechinfo.github.io')) { throw 'Firefox ID mismatch' }
 } finally { $xpi.Dispose() }

 $null = [IO.Compression.ZipFileExtensions]::CreateEntryFromFile(
  $archive, (Resolve-Path -LiteralPath $SignedFirefox).Path, 'Extensions/Firefox/NodiDM-Firefox.xpi', [IO.Compression.CompressionLevel]::Optimal
 )
 $null = [IO.Compression.ZipFileExtensions]::CreateEntryFromFile(
  $archive, (Join-Path $root 'docs\index.html'), 'Connect.html', [IO.Compression.CompressionLevel]::Optimal
 )
 $null = [IO.Compression.ZipFileExtensions]::CreateEntryFromFile(
  $archive, (Join-Path $root 'docs\privacy.html'), 'Privacy.html', [IO.Compression.CompressionLevel]::Optimal
 )
 foreach ($browser in 'Chrome', 'Edge') {
  $dir = Join-Path $root "$($browser)_Extensions\src"
  if ((Get-Content "$dir\manifest.json" -Raw | ConvertFrom-Json).version -ne $version) { throw "$browser version mismatch" }
  foreach ($name in 'manifest.json', 'background.js', 'content.js', 'popup.js', 'about.html', 'popup.html', 'icon16.png', 'icon32.png', 'icon48.png', 'icon96.png', 'icon128.png') {
   $null = [IO.Compression.ZipFileExtensions]::CreateEntryFromFile(
    $archive, (Join-Path $dir $name), "Extensions/$browser/$name", [IO.Compression.CompressionLevel]::Optimal
   )
  }
 }
 foreach ($tool in 'ffmpeg.exe', 'yt-dlp.exe') {
  $toolPath = Join-Path $target "bin\$tool"
  if (Test-Path -LiteralPath $toolPath -PathType Leaf) {
   $null = [IO.Compression.ZipFileExtensions]::CreateEntryFromFile(
    $archive, $toolPath, "bin/$tool", [IO.Compression.CompressionLevel]::Optimal
   )
  }
 }
} finally {
 $archive.Dispose()
}

try {
 & $compiler /nologo /target:winexe /optimize+ `
  "/win32icon:$PSScriptRoot\src\nodi.ico" `
  "/win32manifest:$PSScriptRoot\src\setup.manifest" `
  "/resource:$payloadZip,Payload.zip" `
  /reference:System.Windows.Forms.dll /reference:System.Drawing.dll /reference:System.IO.Compression.dll `
  "/out:$outFull" `
  "$PSScriptRoot\src\Shared.cs" "$PSScriptRoot\src\NodiIcons.cs" "$PSScriptRoot\src\Setup.cs"
 if ($LASTEXITCODE) { throw 'Setup installer build failed' }
} finally {
 if (Test-Path -LiteralPath $payloadZip) { Remove-Item -LiteralPath $payloadZip -Force }
}

$fi = Get-Item -LiteralPath $outFull
$hash = (Get-FileHash -LiteralPath $outFull -Algorithm SHA256).Hash.ToLowerInvariant()
Write-Output ("Built {0} ({1:N2} MB, SHA256={2})" -f $fi.FullName, ($fi.Length / 1MB), $hash)

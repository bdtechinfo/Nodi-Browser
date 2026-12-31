param([string]$Sdk = "$env:LOCALAPPDATA\Android\Sdk", [string]$Keystore = "debug.jks", [switch]$Unsigned, [switch]$PlayStore, [switch]$Bundle, [string]$OutApk = "", [string]$OutBundle = "")
$ErrorActionPreference = 'Stop'
function Invoke-Checked($exe) {
    & $exe @args
    if ($LASTEXITCODE -ne 0) { throw "$exe failed ($LASTEXITCODE)" }
}
Push-Location "$PSScriptRoot/Project"
try {
    $bt = "$Sdk/build-tools/35.0.0"
    $android = "$Sdk/platforms/android-35/android.jar"
    $libs = "lib/zxing-core.jar;lib/webkit-1.14.0.jar"
    if (!$Unsigned -and !(Test-Path $Keystore)) { throw "Restore the original private debug.jks (or pass -Keystore) before building." }
    $version = ([xml](Get-Content AndroidManifest.xml -Raw)).manifest.versionName
    if ($version -notmatch '^\d+(\.\d+)+$') { throw 'Expected numeric versionName' }
    $work = (New-Item -ItemType Directory -Path "out/$([guid]::NewGuid())" -Force).FullName
    $classes = New-Item -ItemType Directory "$work/classes"
    $sources = (Get-ChildItem src/*.java).FullName
    Invoke-Checked javac -encoding UTF-8 '-proc:none' --release 8 -cp "$android;$libs" -d $classes.FullName @sources
    Invoke-Checked jar cf "$work/code.jar" -C $classes.FullName .
    if (Test-Path -LiteralPath 'tests/LongName.java') {
        Invoke-Checked javac -encoding UTF-8 '-proc:none' -cp "$classes;$libs" -d $work tests/LongName.java tests/FeaturesCheck.java tests/Check.java tests/LocalTransferTest.java
        foreach ($test in 'LongName','FeaturesCheck','LocalTransferTest') {
            Invoke-Checked java -ea -cp "$work;$classes;$libs" "io.nodi.browser.$test"
        }
    } else { Write-Host 'Optional maintainer QA suite is not present.' }
    $manifestPath = "AndroidManifest.xml"
    if ($PlayStore -or $Bundle) {
        $PlayStore = $true
        $mXml = [xml](Get-Content AndroidManifest.xml -Raw)
        $ns = New-Object System.Xml.XmlNamespaceManager($mXml.NameTable)
        $ns.AddNamespace('android', 'http://schemas.android.com/apk/res/android')
        $usesSdk = $mXml.SelectSingleNode('//uses-sdk')
        if ($usesSdk) { $usesSdk.SetAttribute('targetSdkVersion', 'http://schemas.android.com/apk/res/android', '36') }
        foreach ($node in @($mXml.SelectNodes('//uses-permission[@android:name="android.permission.REQUEST_INSTALL_PACKAGES" or @android:name="android.permission.RECEIVE_BOOT_COMPLETED"]', $ns))) {
            $null = $node.ParentNode.RemoveChild($node)
        }
        foreach ($node in @($mXml.SelectNodes('//service[@android:name=".UpdateJob"] | //provider[@android:name=".UpdateFile"]', $ns))) {
            $null = $node.ParentNode.RemoveChild($node)
        }
        $manifestPath = "$work/AndroidManifest.play.xml"
        $mXml.Save($manifestPath)
    }
    Invoke-Checked "$bt/d8.bat" --min-api 29 --lib $android --output $work "$work/code.jar" lib/zxing-core.jar lib/webkit-1.14.0.jar
    Invoke-Checked "$bt/aapt2.exe" compile --dir res -o "$work/res.zip"
    Invoke-Checked "$bt/aapt2.exe" link -A assets -I $android --manifest $manifestPath -o "$work/raw.apk" "$work/res.zip"
    Invoke-Checked jar uf "$work/raw.apk" -C $work classes.dex
    Invoke-Checked "$bt/zipalign.exe" -f 4 "$work/raw.apk" "$work/aligned.apk"
    if ($Unsigned) {
        $apk = if ($OutApk) { $OutApk } elseif ($PlayStore) { "out/Nodi-Browser-$version-playstore-unsigned.apk" } else { "out/Nodi-Browser-$version-unsigned.apk" }
        Copy-Item "$work/aligned.apk" $apk -Force
        Get-FileHash $apk | Format-List
        return
    }
    # With no environment variable, apksigner prompts locally.
    $signOptions = @()
    if ($env:NODI_STORE_PASSWORD) { $signOptions += @('--ks-pass','env:NODI_STORE_PASSWORD') }
    if ($env:NODI_KEY_PASSWORD) { $signOptions += @('--key-pass','env:NODI_KEY_PASSWORD') }
    Invoke-Checked "$bt/apksigner.bat" sign --ks $Keystore @signOptions --out "$work/signed.apk" "$work/aligned.apk"
    $cert = Invoke-Checked "$bt/apksigner.bat" verify --print-certs "$work/signed.apk"
    if ($cert -notcontains 'Signer #1 certificate SHA-256 digest: 0d530fd1b95500d38eec171012c6c30096bd6a8b266d875165a2fa85ccbfa69c') { throw 'Unexpected signing certificate' }
    $apk = if ($OutApk) { $OutApk } elseif ($PlayStore) { "out/Nodi-Browser-$version-playstore.apk" } else { "out/Nodi-Browser-$version.apk" }
    Copy-Item "$work/signed.apk" $apk -Force
    Get-FileHash $apk | Format-List

    if ($Bundle) {
        $bundleTool = "out/play61/bundletool.jar"
        if (!(Test-Path $bundleTool)) { $bundleTool = "out/bundletool.jar" }
        if (!(Test-Path $bundleTool)) { throw "Missing bundletool.jar in Project/out/ (required for -Bundle AAB packaging)." }
        Invoke-Checked "$bt/aapt2.exe" link --proto-format -A assets -I $android --manifest $manifestPath -o "$work/proto.apk" "$work/res.zip"
        Add-Type -AssemblyName System.IO.Compression
        Add-Type -AssemblyName System.IO.Compression.FileSystem
        $baseDir = New-Item -ItemType Directory "$work/base-src"
        [System.IO.Compression.ZipFile]::ExtractToDirectory("$work/proto.apk", $baseDir.FullName)
        $manifestDir = New-Item -ItemType Directory "$work/base-src/manifest"
        Move-Item "$work/base-src/AndroidManifest.xml" "$manifestDir/AndroidManifest.xml" -Force
        $dexDir = New-Item -ItemType Directory "$work/base-src/dex"
        Copy-Item "$work/classes.dex" "$dexDir/classes.dex" -Force

        $baseZip = "$work/base.zip"
        $zf = [System.IO.Compression.ZipFile]::Open($baseZip, [System.IO.Compression.ZipArchiveMode]::Create)
        try {
            $prefixLen = $baseDir.FullName.TrimEnd('\','/').Length + 1
            foreach ($f in Get-ChildItem -Path $baseDir.FullName -Recurse -File) {
                $rel = $f.FullName.Substring($prefixLen).Replace('\','/')
                [void][System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile($zf, $f.FullName, $rel, [System.IO.Compression.CompressionLevel]::Optimal)
            }
        } finally { $zf.Dispose() }

        Invoke-Checked java -jar $bundleTool build-bundle "--modules=$baseZip" "--output=$work/unsigned.aab"
        Invoke-Checked java -jar $bundleTool validate "--bundle=$work/unsigned.aab" | Out-Null

        if ($Unsigned) {
            $aabOut = if ($OutBundle) { $OutBundle } else { "out/Nodi-Browser-$version-playstore-unsigned.aab" }
            Copy-Item "$work/unsigned.aab" $aabOut -Force
            Get-FileHash $aabOut | Format-List
            return
        }
        $alias = if ($env:NODI_KEY_ALIAS) { $env:NODI_KEY_ALIAS } else { 'debug' }
        $jsArgs = @('-keystore', $Keystore, '-sigalg', 'SHA256withRSA', '-digestalg', 'SHA-256')
        if ($env:NODI_STORE_PASSWORD) { $jsArgs += @('-storepass:env', 'NODI_STORE_PASSWORD') }
        if ($env:NODI_KEY_PASSWORD)   { $jsArgs += @('-keypass:env', 'NODI_KEY_PASSWORD') }
        $jsArgs += @('-signedjar', "$work/signed.aab", "$work/unsigned.aab", $alias)
        Invoke-Checked jarsigner @jsArgs | Out-Null
        Invoke-Checked jarsigner -verify "$work/signed.aab" | Out-Null
        $aabOut = if ($OutBundle) { $OutBundle } else { "out/Nodi-Browser-$version-playstore.aab" }
        Copy-Item "$work/signed.aab" $aabOut -Force
        Get-FileHash $aabOut | Format-List
    }
} finally {
    if ($work -and (Split-Path $work -Parent) -eq "$PSScriptRoot\Project\out") { Remove-Item -LiteralPath $work -Recurse -Force }
    Pop-Location
}

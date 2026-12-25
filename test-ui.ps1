param([switch]$Unsigned)
$ErrorActionPreference='Stop'
Push-Location "$PSScriptRoot/Project"
try {
 $r="$PWD/out/robo"
 $android="$env:LOCALAPPDATA/Android/Sdk/platforms/android-35/android.jar"
 $version=([xml](Get-Content AndroidManifest.xml -Raw)).manifest.versionName
 $apk="$PWD/out/Nodi-Browser-$version.apk"
 if($Unsigned){$apk="$PWD/out/Nodi-Browser-$version-unsigned.apk"}
 if(!(Test-Path $apk)){throw "Build the APK first"}
 if(!(Test-Path "$r/sdk")){throw "Run tests/android-deps.py inside Project/out/robo first"}
 New-Item -ItemType Directory "$r/classes/com/android/tools" -Force | Out-Null
 @("android_resource_apk=$apk","android_merged_manifest=$PWD/AndroidManifest.xml","android_merged_assets=$PWD/assets","android_merged_resources=$PWD/res","android_custom_package=io.nodi.browser") | ForEach-Object { $_.Replace('\','/') } | Set-Content "$r/classes/com/android/tools/test_config.properties" -Encoding ascii
 $cp="$r/classes;$r/lib/*;lib/*"
 $sources=(Get-ChildItem src/*.java,tests/android/*.java).FullName
 javac -encoding UTF-8 -proc:none -cp "$android;$cp" -d "$r/classes" @sources
 if($LASTEXITCODE){throw 'Compilation failed'}
 java -Xmx1800m "-Djava.io.tmpdir=$r" "-Drobolectric.dependency.dir=$r/sdk" "-Drobolectric.offline=true" -cp "$cp;$r/sdk/*" org.junit.runner.JUnitCore io.nodi.browser.BrowserTest io.nodi.browser.VisualTest io.nodi.browser.PublishTest io.nodi.browser.UpdateSelectionTest
 if($LASTEXITCODE){throw 'Android simulation failed'}
} finally { Pop-Location }

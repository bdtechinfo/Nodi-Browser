# Windows Verification Guide · 0.41

Run from the repository root with JDK 17, Android SDK 35, Build-Tools 35.0.0, Node.js, and `.NET Framework 4.8`:

```powershell
./build.ps1 -Unsigned
./test-ui.ps1 -Unsigned
node Project/tests/player-sources.cjs
./DexTop-File/build.ps1
```

If `Project/out/robo` is not initialized yet, bootstrap Robolectric offline dependencies once with Python 3:

```powershell
New-Item -ItemType Directory -Force Project/out/robo | Out-Null
Push-Location Project/out/robo
try { python ../../tests/android-deps.py } finally { Pop-Location }
```

## Verifying Release Checksums

```powershell
Push-Location Releases/0.41
try {
  foreach ($entry in Get-Content SHA256SUMS.txt) {
    $expected, $name = $entry -split '  ', 2
    if ((Get-FileHash -LiteralPath $name).Hash.ToLowerInvariant() -ne $expected.ToLowerInvariant()) {
      throw "Checksum mismatch: $name"
    }
  }
} finally { Pop-Location }
```

See [TESTS-0.41.md](TESTS-0.41.md) for the complete 0.41 test matrix across Android 16 Device Hub, Windows 8-segment engine, Setup Wizard, and Chrome/Edge/Firefox video downloads.

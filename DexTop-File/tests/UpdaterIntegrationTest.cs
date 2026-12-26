using System;
using System.IO;
using System.IO.Compression;
using System.Security.Cryptography;
using System.Text;
using System.Web.Script.Serialization;

class UpdaterIntegrationTest {
    static void Assert(bool cond, string msg) {
        if (!cond) throw new Exception("FAIL: " + msg);
    }
    static void AssertThrowsIO(Action a, string msg) {
        try { a(); } catch (IOException) { return; }
        throw new Exception("FAIL (expected IOException): " + msg);
    }
    static string Sha256Digest(byte[] data) {
        using (var h = SHA256.Create())
            return "sha256:" + BitConverter.ToString(h.ComputeHash(data)).Replace("-", "").ToLowerInvariant();
    }
    static Updater.Release Win(string v, string zipDigest, string sigDigest, int sigSize = 384) {
        string name = "NodiDM-Windows-" + v + ".zip";
        string url = "https://github.com/bdtechinfo/Nodi-Browser/releases/download/v" + v + "/";
        return new Updater.Release {
            tag_name = "v" + v,
            assets = new[] {
                new Updater.Asset { name = name, browser_download_url = url + name, size = 100, digest = zipDigest },
                new Updater.Asset { name = name + ".sig", browser_download_url = url + name + ".sig", size = sigSize, digest = sigDigest }
            }
        };
    }
    static byte[] MakeZip(params Tuple<string, byte[]>[] entries) {
        using (var ms = new MemoryStream()) {
            using (var zip = new ZipArchive(ms, ZipArchiveMode.Create, true)) {
                foreach (var e in entries) {
                    var entry = zip.CreateEntry(e.Item1);
                    using (var s = entry.Open()) s.Write(e.Item2, 0, e.Item2.Length);
                }
            }
            return ms.ToArray();
        }
    }
    static void Main(string[] args) {
        string appExePath = Path.GetFullPath(args[0]);
        string hostExePath = Path.GetFullPath(args[1]);
        string privXmlPath = Path.GetFullPath(args[2]);
        string tempRoot = Path.GetFullPath(args[3]);
        var json = new JavaScriptSerializer();
        string okHash = "sha256:" + new string('a', 64);

        // 1. Parse null assets bad metadata check
        AssertThrowsIO(() => Updater.Parse(json.Serialize(new { tag_name = "v9.9", assets = (object)null })), "null assets");
        AssertThrowsIO(() => Updater.Parse(json.Serialize(Win("9.9", "bad-digest", okHash))), "bad zip digest");
        AssertThrowsIO(() => Updater.Parse(json.Serialize(Win("9.9", okHash, okHash, 128))), "bad sig size");
        Console.WriteLine("OK: bad metadata & null-assets checks");

        // 2. Real Latest() page loop & 5-page cap via injected Reader
        var prevReader = Updater.Reader;
        try {
            Updater.Reader = (url, limit) => {
                var batch = new Updater.Release[url.EndsWith("page=1") ? 100 : 1];
                if (url.EndsWith("page=1")) {
                    for (int i = 0; i < 100; i++) batch[i] = new Updater.Release { tag_name = "v0.10", assets = new Updater.Asset[0] };
                } else {
                    batch[0] = Win("9.8", okHash, okHash);
                }
                return Encoding.UTF8.GetBytes(json.Serialize(batch));
            };
            var latestFound = Updater.Latest();
            Assert(latestFound != null && latestFound.Version == "9.8", "Latest() page 2 pick");

            Updater.Reader = (url, limit) => {
                var full = new Updater.Release[100];
                for (int i = 0; i < 100; i++) full[i] = new Updater.Release { tag_name = "v0.10", assets = new Updater.Asset[0] };
                return Encoding.UTF8.GetBytes(json.Serialize(full));
            };
            AssertThrowsIO(() => Updater.Latest(), "Latest() 5-page cap enforced");
            Console.WriteLine("OK: Latest() real page loop & 5-page cap");

            // 2b. Real Fetch() size & digest enforcement
            byte[] payload = Encoding.UTF8.GetBytes("nodi-windows-fetch-test");
            var asset = new Updater.Asset {
                name = "NodiDM-Windows-9.8.zip",
                browser_download_url = "https://github.com/bdtechinfo/Nodi-Browser/releases/download/v9.8/NodiDM-Windows-9.8.zip",
                size = payload.Length,
                digest = Sha256Digest(payload)
            };
            Updater.Reader = (url, limit) => payload;
            Assert(Updater.Fetch(asset).Length == payload.Length, "Fetch() valid payload");

            Updater.Reader = (url, limit) => new byte[payload.Length - 1];
            AssertThrowsIO(() => Updater.Fetch(asset), "Fetch() truncated rejected");

            byte[] tamperedPayload = (byte[])payload.Clone();
            tamperedPayload[0] ^= 1;
            Updater.Reader = (url, limit) => tamperedPayload;
            AssertThrowsIO(() => Updater.Fetch(asset), "Fetch() tampered rejected");
            Console.WriteLine("OK: Fetch() valid, truncated, and tampered enforcement");
        } finally {
            Updater.Reader = prevReader;
        }

        // 3. No downgrade check
        Assert(Updater.Select(new[] { Win(Shared.Version, okHash, okHash), Win("0.10", okHash, okHash) }, null) == null, "no downgrade");
        Console.WriteLine("OK: no-downgrade check");

        // 4. Good and bad RSA-SHA256 signatures with ephemeral key
        byte[] appBytes = File.ReadAllBytes(appExePath);
        byte[] hostBytes = File.ReadAllBytes(hostExePath);
        byte[] goodZip = MakeZip(
            Tuple.Create("build/NodiDM.exe", appBytes),
            Tuple.Create("build/NodiDM-Host.exe", hostBytes),
            Tuple.Create("../evil.exe", Encoding.ASCII.GetBytes("nope"))
        );
        byte[] goodSig;
        using (var rsa = new RSACryptoServiceProvider(new CspParameters { ProviderType = 24 })) {
            rsa.PersistKeyInCsp = false;
            rsa.FromXmlString(File.ReadAllText(privXmlPath));
            goodSig = rsa.SignData(goodZip, CryptoConfig.MapNameToOID("SHA256"));
        }
        Assert(goodSig.Length == 384, "RSA-3072 sig length");
        Updater.Verify(goodZip, goodSig);
        byte[] tampered = (byte[])goodZip.Clone();
        tampered[0] ^= 0x01;
        AssertThrowsIO(() => Updater.Verify(tampered, goodSig), "tampered zip signature");
        byte[] badSig = (byte[])goodSig.Clone();
        badSig[0] ^= 0xFF;
        AssertThrowsIO(() => Updater.Verify(goodZip, badSig), "corrupted signature");
        Assert(Sha256Digest(goodZip) != Sha256Digest(tampered), "digest mismatch detection");
        Console.WriteLine("OK: RSA-SHA256 good/bad signature & digest mismatch checks");

        // 5. ZIP extraction: build/ paths, unsafe ../ entry ignored, wrong version rejected
        string extractDir = Path.Combine(tempRoot, "extract-ok");
        Directory.CreateDirectory(extractDir);
        File.WriteAllBytes(Path.Combine(extractDir, "release.zip"), goodZip);
        File.WriteAllBytes(Path.Combine(extractDir, "release.sig"), goodSig);
        Updater.Extract(extractDir, Shared.Version);
        Assert(File.Exists(Path.Combine(extractDir, "NodiDM.exe")), "extracted NodiDM.exe");
        Assert(File.Exists(Path.Combine(extractDir, "NodiDM-Host.exe")), "extracted NodiDM-Host.exe");
        Assert(!File.Exists(Path.Combine(tempRoot, "evil.exe")), "traversal entry not extracted");

        string badVerDir = Path.Combine(tempRoot, "extract-badver");
        Directory.CreateDirectory(badVerDir);
        File.WriteAllBytes(Path.Combine(badVerDir, "release.zip"), goodZip);
        File.WriteAllBytes(Path.Combine(badVerDir, "release.sig"), goodSig);
        AssertThrowsIO(() => Updater.Extract(badVerDir, "9.9"), "wrong FileVersion rejected");

        // 6. Missing entry rejected
        byte[] missingZip = MakeZip(Tuple.Create("build/NodiDM.exe", appBytes));
        byte[] missingSig;
        using (var rsa = new RSACryptoServiceProvider(new CspParameters { ProviderType = 24 })) {
            rsa.PersistKeyInCsp = false;
            rsa.FromXmlString(File.ReadAllText(privXmlPath));
            missingSig = rsa.SignData(missingZip, CryptoConfig.MapNameToOID("SHA256"));
        }
        string missingDir = Path.Combine(tempRoot, "extract-missing");
        Directory.CreateDirectory(missingDir);
        File.WriteAllBytes(Path.Combine(missingDir, "release.zip"), missingZip);
        File.WriteAllBytes(Path.Combine(missingDir, "release.sig"), missingSig);
        AssertThrowsIO(() => Updater.Extract(missingDir, Shared.Version), "missing NodiDM-Host.exe rejected");
        Console.WriteLine("OK: ZIP extraction (build/ paths, ../ traversal ignored, wrong version & missing entry rejected)");
        Console.WriteLine("ALL INTEGRATION CHECKS PASSED");
    }
}

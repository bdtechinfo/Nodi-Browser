from pathlib import Path
import json, re, zipfile

root = Path(__file__).resolve().parents[1]
src = root / 'Firefox_Extensions' / 'src'
base = json.loads((src / 'manifest.json').read_text(encoding='utf8'))


def build_target_files(target: str, store_safe: bool, version_override: str | None = None) -> dict[str, bytes]:
    files = {
        f.name: f.read_bytes()
        for f in src.iterdir()
        if f.is_file() and f.suffix in ('.js', '.html', '.png', '.json')
    }
    manifest = json.loads(json.dumps(base))
    if version_override:
        manifest['version'] = version_override
    if target != 'Firefox':
        manifest.pop('browser_specific_settings')
        manifest['background'] = {'service_worker': 'background.js'}
        manifest['description'] = 'NodiDM video downloads for Windows.'
        for name in ('background.js', 'content.js', 'popup.js'):
            files[name] = b'var browser = chrome;\n' + files[name]
        files['about.html'] = (
            files['about.html']
            .replace(b'Unified Desktop PC &amp; Android', b'Windows PC')
            .replace(b' and Android (<code>nodidm://</code>)', b'')
        )
        files['popup.html'] = files['popup.html'].replace(
            b'Firefox Desktop (PC) &amp; Firefox Android', b'Windows PC'
        )

    if store_safe:
        # Remove redundant http://127.0.0.1/* when http://*/* already covers loopback
        manifest['host_permissions'] = [
            h for h in manifest['host_permissions'] if h != 'http://127.0.0.1/*'
        ]
        # Exclude restricted Google/YouTube streaming domains explicitly in manifest
        for cs in manifest.get('content_scripts', []):
            cs['exclude_matches'] = [
                '*://*.youtube.com/*',
                '*://youtube.com/*',
                '*://youtu.be/*',
                '*://*.youtube-nocookie.com/*',
                '*://youtube-nocookie.com/*',
            ]

        # Transform content.js: zero YouTube / youtu.be / yt-dlp logic or strings
        cjs = files['content.js'].decode('utf8')
        cjs = re.sub(
            r'  function parseYtId\(href\)\{[\s\S]*?function inspectYouTube\(\)\{[\s\S]*?\n  \}\n',
            '',
            cjs,
            count=1,
        )
        cjs = re.sub(
            r'    const yt=inspectYouTube\(\);\n    if\(yt\?\.\w+\)return yt\.watchUrl;\n',
            '',
            cjs,
            count=1,
        )
        cjs = re.sub(
            r'    const yt=inspectYouTube\(\);\n    if\(yt\)\{[\s\S]*?\n      return;\n    \}\n',
            '',
            cjs,
            count=1,
        )
        cjs = cjs.replace(
            "message.textContent='Stream engine unavailable on PC. Install yt-dlp in NodiDM or open in Nodi Browser for Android.';",
            "message.textContent='Stream muxing unavailable on PC. Start NodiDM on Windows or open in Nodi Browser for Android.';",
        )
        cjs = cjs.replace('    const ytId=parseYtId(location.href);\n', '')
        cjs = cjs.replace('[ytId,urls.map(', '[urls.map(')
        cjs = cjs.replace('choices.hidden=urls.length<2||!!ytId;', 'choices.hidden=urls.length<2;')
        cjs = cjs.replace('      const yt=inspectYouTube();\n', '')
        cjs = re.sub(
            r"        yt:yt&&!yt\.error\?\{[^\n]+\}:null,\n        ytError:yt\?\.error\|\|'',\n",
            '',
            cjs,
            count=1,
        )
        files['content.js'] = cjs.encode('utf8')

        # Transform background.js: remove googlevideo reference and enforce restricted-domain skip
        bjs = files['background.js'].decode('utf8')
        bjs = bjs.replace('googlevideo\\.com\\/videoplayback|', '')
        bjs = bjs.replace(
            'if (PC_ENDPOINTS.some(base=>d.url.startsWith(base)) || SEGMENT_OR_JUNK_RE.test(d.url)) return;',
            'if (PC_ENDPOINTS.some(base=>d.url.startsWith(base)) || SEGMENT_OR_JUNK_RE.test(d.url) || /(^|[/.])(youtube\\.com|youtu\\.be|youtube-nocookie\\.com|googlevideo\\.com)(?:[/:]|$)/i.test(page + " " + d.url)) return;',
        )
        files['background.js'] = bjs.encode('utf8')

        # Transform popup.js: block restricted domains cleanly and remove yt branches
        pjs = files['popup.js'].decode('utf8')
        pjs = pjs.replace(
            "if(!tab||tab.incognito){status.textContent='Unavailable in private tabs.';return}",
            "if(!tab||tab.incognito){status.textContent='Unavailable in private tabs.';return}\n  if(/^https?:\\/\\/(?:[^/]+\\.)?(?:youtube\\.com|youtu\\.be|youtube-nocookie\\.com)(?:\\/|$)/i.test(tab.url||'')){status.textContent='Restricted streaming platform — downloading is disabled per store policy.';return}",
        )
        pjs = re.sub(
            r"  if\(reply\?\.yt\?\.error\)\{[\s\S]*?main\.append\(makeCopyBtn\('Copy video link',reply\.yt\.watchUrl\)\);return;\n  \}\n",
            '',
            pjs,
            count=1,
        )
        pjs = pjs.replace('reply?.ytError?reply.ytError:', '')
        files['popup.js'] = pjs.encode('utf8')

        # Transform about.html: keep only Privacy/Guide, Windows companion, and Open-Source repo (no raw cross-store extension ZIP links)
        ahtml = files['about.html'].decode('utf8')
        ahtml = re.sub(r'<a class="btn" href="[^"]*releases\?q=(?:firefox|chrome|edge|android)-v"[^>]*>[^<]*</a>\r?\n?', '', ahtml)
        files['about.html'] = ahtml.encode('utf8')

    files['manifest.json'] = (json.dumps(manifest, indent=2) + '\n').encode('utf8')
    return files


def write_verified_zip(archive: Path, files: dict[str, bytes]) -> None:
    archive.parent.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(archive, 'w', zipfile.ZIP_DEFLATED) as z:
        for name, data in sorted(files.items()):
            z.writestr(name, data)
    with zipfile.ZipFile(archive) as z:
        assert not z.testzip() and set(z.namelist()) == set(files)
        assert all(z.read(name) == data for name, data in files.items())


# 1. Direct GitHub / Windows Setup / Portable unpacked & ZIP packages (100% full features preserved)
for target in ('Firefox', 'Chrome', 'Edge'):
    files = build_target_files(target, store_safe=False)
    manifest = json.loads(files['manifest.json'])
    folder = root / f'{target}_Extensions' / 'src'
    folder.mkdir(parents=True, exist_ok=True)
    if target != 'Firefox':
        for name, data in files.items():
            (folder / name).write_bytes(data)
    archive = root / f"NodiDM-{target}-{manifest['version']}.zip"
    write_verified_zip(archive, files)
    print(archive.name)

# 2. Official Store-Safe Submission Packages (Chrome Web Store, Edge Add-ons, Firefox AMO)
store_dir = root / 'Store-Submission'
if store_dir.is_dir():
    ver = base['version']
    cws_files = build_target_files('Chrome', store_safe=True)
    cws_zip = store_dir / 'Chrome-Web-Store' / f'NodiDM-Chrome-WebStore-{ver}.zip'
    write_verified_zip(cws_zip, cws_files)
    print(cws_zip.relative_to(root))

    edge_files = build_target_files('Edge', store_safe=True)
    edge_zip = store_dir / 'Edge-Addons' / f'NodiDM-Edge-Addons-{ver}.zip'
    write_verified_zip(edge_zip, edge_files)
    print(edge_zip.relative_to(root))

    amo_files = build_target_files('Firefox', store_safe=False)
    amo_zip = store_dir / 'Firefox-AMO' / f'NodiDM-Firefox-AMO-{ver}.zip'
    write_verified_zip(amo_zip, amo_files)
    print(amo_zip.relative_to(root))

    amo_safe_files = build_target_files('Firefox', store_safe=True)
    backup = store_dir / 'Firefox-AMO' / 'Backup-only'
    backup.mkdir(exist_ok=True)
    amo_safe_zip = backup / f'NodiDM-Firefox-AMO-StoreSafe-{ver}.zip'
    write_verified_zip(amo_safe_zip, amo_safe_files)
    print(amo_safe_zip.relative_to(root))

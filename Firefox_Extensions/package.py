from pathlib import Path
import json,zipfile,shutil
root=Path(__file__).resolve().parents[1]
src=root/'Firefox_Extensions'/'src'
base=json.loads((src/'manifest.json').read_text(encoding='utf8'))
for target in ('Firefox','Chrome','Edge'):
    files={f.name:f.read_bytes() for f in src.iterdir() if f.is_file()}
    manifest=json.loads(json.dumps(base))
    if target!='Firefox':
        manifest.pop('browser_specific_settings')
        manifest['background']={'service_worker':'background.js'}
        manifest['description']='NodiDM video downloads for Windows.'
        for name in ('background.js','content.js','popup.js'):
            files[name]=b'var browser = chrome;\n'+files[name]
        files['about.html']=files['about.html'].replace(b'Unified Desktop PC &amp; Android',b'Windows PC').replace(b' and Android (<code>nodidm://</code>)',b'')
        files['popup.html']=files['popup.html'].replace(b'Firefox Desktop (PC) &amp; Firefox Android',b'Windows PC')
    files['manifest.json']=(json.dumps(manifest,indent=2)+'\n').encode()
    folder=root/(target+'_Extensions')/'src'
    folder.mkdir(parents=True,exist_ok=True)
    if target!='Firefox':
        for name,data in files.items():(folder/name).write_bytes(data)
    archive=root/f"NodiDM-{target}-{manifest['version']}.zip"
    with zipfile.ZipFile(archive,'w',zipfile.ZIP_DEFLATED) as z:
        for name,data in sorted(files.items()):z.writestr(name,data)
    with zipfile.ZipFile(archive) as z:
        assert not z.testzip() and set(z.namelist())==set(files)
        assert all(z.read(name)==data for name,data in files.items())
    if target=='Firefox':shutil.copy2(archive,root/f"NodiDM-Firefox-{manifest['version']}-unsigned.xpi")
    print(archive.name)

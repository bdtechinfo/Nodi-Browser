"""Create a new portable handoff snapshot without copying private signing keys."""
import hashlib,pathlib,shutil,sys,tempfile,zipfile,xml.etree.ElementTree as ET
P=pathlib.Path
project=P(__file__).resolve().parents[1]
v=ET.parse(project/'AndroidManifest.xml').getroot().get('{http://schemas.android.com/apk/res/android}versionName')
shared=P(sys.argv[1]).resolve() if len(sys.argv)>1 else project.parent/'Releases'/v
name='Nodi-Workspace-'+v
def digest(path):return hashlib.sha256(path.read_bytes()).hexdigest()
with tempfile.TemporaryDirectory() as tmp:
 root=P(tmp)/name
 root.mkdir()
 shutil.copy2(project/'handoff'/'Copy-to-P.ps1',root)
 for file in ['LICENSE','AGENTS.md','README.md','BACKLOG.csv','CHANGELOG.md','START-HERE.md','DEVELOPMENT.md','WINDOWS-TESTS.md',
              f'TESTS-{v}.md','build.ps1','test-ui.ps1','test-video.ps1','.gitignore','.gitattributes']:
  shutil.copy2(project.parent/file,root/file)
 for image in (project.parent/'docs'/'screens').glob('*.png'):
  target=root/'docs'/'screens'
  target.mkdir(parents=True,exist_ok=True)
  shutil.copy2(image,target/image.name)
 for directory in ['DexTop-File','Firefox_Extensions']:
  shutil.copytree(project.parent/directory,root/directory,ignore=shutil.ignore_patterns('build','*.exe','*.zip','node_modules'))
 for doc in (project.parent/'docs'/'history').glob('TESTS-*.md'):
  target=root/'docs'/'history'
  target.mkdir(parents=True,exist_ok=True)
  shutil.copy2(doc,target/doc.name)
 code=root/'Project'
 code.mkdir()
 for folder in ['src','res','lib','tests','replica','assets','tools','handoff']:
  shutil.copytree(project/folder,code/folder,ignore=shutil.ignore_patterns('__pycache__','*.jks','*.keystore','*.pem','.env*','*.key','*.p12','*.pfx','recording-*.md','recon.md','manifest.csv','features.csv'))
 for file in ['README.md','AndroidManifest.xml','build.sh','.gitignore']:
  shutil.copy2(project/file,code/file)
 out=root/'Releases'/v
 out.mkdir(parents=True)
 checks=shared/'SHA256SUMS.txt'
 expected={line[66:]:line[:64].lower() for line in checks.read_text(encoding='utf-8-sig').splitlines() if line}
 names={f'Nodi-Browser-{v}.apk',f'Nodi-source-{v}.zip',f'TESTS-{v}.md'}
 if (shared/f'NodiDM-Windows-{v}.zip').exists():
  names.update([f'NodiDM-Windows-{v}.zip',f'NodiDM-Firefox-{v}.zip',f'NodiDM-{v}.exe'])
 if (shared/f'NodiDM-Windows-{v}.zip.sig').exists():names.add(f'NodiDM-Windows-{v}.zip.sig')
 if set(expected)!=names:raise ValueError('Check release file list before exporting')
 for filename in sorted(names):
  file=shared/filename
  if digest(file)!=expected[filename]:raise ValueError('Checksum mismatch for '+filename)
  if file.suffix=='.zip':
   with zipfile.ZipFile(file) as z:
    if z.testzip() or any(n.lower().endswith(('.jks','.pem','.key','.keystore','.p12','.env')) for n in z.namelist()):
     raise ValueError('Check contents of source archive')
  shutil.copy2(file,out/file.name)
 shutil.copy2(checks,out/checks.name)
 hashes={p.relative_to(root).as_posix():digest(p) for p in sorted(root.rglob('*')) if p.is_file()}
 assert len(set(f.casefold() for f in hashes))==len(hashes)
 (root/'SHA256SUMS.txt').write_text(''.join(f'{h}  {f}\n' for f,h in hashes.items()))
 result=shared/(name+'.zip')
 with zipfile.ZipFile(result,'x',compression=zipfile.ZIP_DEFLATED) as z:
  for p in root.rglob('*'):
   if p.is_file():z.write(p,p.relative_to(root.parent))
 with zipfile.ZipFile(result) as z:
  assert not z.testzip()
  z.extractall(P(tmp)/'check')
 for path,h in hashes.items():assert digest(P(tmp)/'check'/name/path)==h
 print(result,len(hashes),result.stat().st_size,digest(result))

import subprocess as sp,xml.etree.ElementTree as ET,pathlib,concurrent.futures as cf,zipfile
for folder in ["lib","sdk"]:pathlib.Path(folder).mkdir(exist_ok=True)
def download(g,a,v,typ,dir='lib'):
 f=f'{a}-{v}.{typ}'
 name=pathlib.Path(dir)/f
 if not name.exists():
  url=('https://dl.google.com/dl/android/maven2/' if g.startswith('androidx') else 'https://repo.maven.apache.org/maven2/')+f'{g.replace(".","/")}/{a}/{v}/{f}'
  sp.run(['curl','-fsSL','--retry','1',url,'-o',str(name)],check=True)
 return name
def fetch(row):
 g,a,v,t=row
 try:
  f=download(g,a,v,t)
  if t=='aar':f.with_suffix('.jar').write_bytes(zipfile.ZipFile(f).read('classes.jar'))
  if g!='org.robolectric':return []
  pom=ET.parse(download(g,a,v,'pom'))
  deps=[]
  for dep in pom.findall('{*}dependencies/{*}dependency'):
   vals=[dep.findtext('{*}'+k) for k in ['groupId','artifactId','version','type']]
   if vals[3]==None:vals[3]='jar'
   deps.append(tuple(vals))
  return deps
 except Exception as e:print(row,e);return []
pool=cf.ThreadPoolExecutor(12)
sdk=pool.submit(download,'org.robolectric','android-all-instrumented','14-robolectric-10818077-i7','jar','sdk')
todo={('org.robolectric','robolectric','4.14.1','jar')}
for line in ['junit junit 4.13.2','org.hamcrest hamcrest-core 1.3','com.google.guava failureaccess 1.0.2','com.google.guava guava 33.3.1-jre','org.ow2.asm asm-analysis 9.7.1','org.ow2.asm asm-tree 9.7.1','org.ow2.asm asm-util 9.7.1','org.ow2.asm asm-commons 9.7.1','org.ow2.asm asm 9.7.1','com.google.code.findbugs jsr305 3.0.2']:
 todo.add(tuple(line.split()+['jar']))
done=set()
while todo:
 done|=todo
 todo={x for result in pool.map(fetch,todo) for x in result}-done
print(sdk.result())
download("org.robolectric","android-all-instrumented","15-robolectric-12650502-i7","jar","sdk")

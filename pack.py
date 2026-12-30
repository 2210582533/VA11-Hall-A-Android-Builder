import os,sys,zipfile as z,struct as st,hashlib,secrets,subprocess as sp
from pathlib import Path as P
os.chdir(P(__file__).resolve().parent)
g=P(sys.argv[1])
sdk=P(os.getenv('ANDROID_HOME',r'D:\Software\sdk'))
jdk=P(os.getenv('JAVA_HOME_LOCAL',r'D:\Software\jdk-17'))
os.environ['JAVA_HOME']=str(jdk)
b=sdk/'build-tools/36.1.0'
lib=sdk/'platforms/android-36/android.jar'
def run(*args):sp.run(list(map(str,args)),check=True)
assert hashlib.sha256(P('runner.apk').read_bytes()).hexdigest()=='4218528405f70f4aa59a7d577cd2cb4862e526ca555da3207f4a350bdd4f2d6e'
assert (g/'data.win').is_file()
P('build').mkdir(exist_ok=True)
run(jdk/'bin/javac.exe','-encoding','UTF-8','--release','8','-cp',lib,'-d','build','BootActivity.java','CrashReports.java')
run(b/'d8.bat','--lib',lib,'--min-api','26','--output','build',*P('build').rglob('*.class'))
def manifest(v):
 def enc(x):return x.encode('utf-16le')
 v=bytearray(v.replace(enc('butterscotch.porthub'),enc('butterscotch.va11app')).replace(enc('.MainActivity'),enc('.BootActivity')))
 def i(p):return st.unpack_from('<I',v,p)[0]
 def h(p):return st.unpack_from('<H',v,p)[0]
 def string(idx):
  if idx==0xffffffff:return ''
  p=8+i(28)+i(36+4*idx)
  return v[p+2:p+2+2*h(p)].decode('utf-16le')
 p=8;out=v[:8];skip=False
 while p<len(v):
  end=p+i(p+4)
  if h(p)==258:
   tag=string(i(p+20)); attrs={string(i(j+4)):j for j in range(p+36,p+36+20*h(p+28),20)}
   name=string(i(attrs['name']+16)) if 'name' in attrs else ''
   if tag=='uses-permission' and name!='android.permission.VIBRATE' and not name.endswith('DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION'):skip=True
   if name.endswith('PortHubLaunchActivity'):st.pack_into('<I',v,attrs['exported']+16,0)
   if tag=='uses-sdk':st.pack_into('<I',v,attrs['minSdkVersion']+16,26)
  if not skip:out+=v[p:end]
  if h(p)==259:skip=False
  p=end
 st.pack_into('<I',out,4,len(out))
 return out
with z.ZipFile('build/local.zip','w',z.ZIP_DEFLATED,compresslevel=1) as o:
 for f in [g/'data.win',g/'options.ini',*(f for d in ['scripts','sounds','answer'] for f in (g/d).rglob('*') if f.is_file())]:
  o.write(f,f.relative_to(g))
with z.ZipFile('runner.apk') as src,z.ZipFile('build/temp.apk','w') as dst:
 for e in src.infolist():
  f=e.filename
  if f.startswith('META-INF/') or (f.startswith('lib/') and not f.startswith('lib/arm64-v8a/')):continue
  v=src.read(e)
  if f=='AndroidManifest.xml':v=manifest(v)
  if f=='resources.arsc':v=v.replace(b'Butterscotch (PortHub)',b'VA-11 HALL-A'.ljust(22))
  dst.writestr(f,v,compress_type=e.compress_type)
 dst.write('build/classes.dex','classes2.dex')
 dst.write('build/local.zip','assets/local.zip')
run(b/'zipalign.exe','-f','-P','16','4','build/temp.apk','build/aligned.apk')
if not P('local.p12').exists():
 if not P('local.pass').exists():P('local.pass').write_text(secrets.token_hex(24))
 run(jdk/'bin/keytool.exe','-genkeypair','-keystore','local.p12','-alias','local','-keyalg','RSA','-validity','10000','-storepass:file','local.pass','-dname','CN=Local Build')
run(b/'apksigner.bat','sign','--ks','local.p12','--ks-pass','file:local.pass','--out','VA11.apk','build/aligned.apk')
run(b/'apksigner.bat','verify','VA11.apk')

"""Check tracked public source and nested starter; never print matching contents."""
from pathlib import Path
import subprocess,re,zipfile,io,json,hashlib
root=Path(__file__).resolve().parents[1]
if (root/'.git').exists():
 names=subprocess.check_output(['git','ls-files','-z'],cwd=root).decode().split('\0');paths=[root/n for n in names if n]
else:
 paths=[p for p in root.rglob('*') if p.is_file() and not any(s in p.relative_to(root).parts for s in ['build','.gradle','.git','.android','__pycache__'])]
patterns=[rb'github_pat_[A-Za-z0-9_]{15,}',rb'gh[pousr]_(?!SYNTHETIC_)[A-Za-z0-9_]{25,}',rb'-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----',rb'[A-Za-z]:[\\/]+Users[\\/]']
def check(name,data):
 assert not any(re.search(p,data) for p in patterns),'Private content in '+name
 assert not any(s in Path(name).parts for s in ['.android','.gradle','build']),'Local build data in '+name
 assert Path(name).suffix.lower() not in ['.jks','.keystore','.enc'],'Key material in '+name
 assert Path(name).suffix.lower()!='.p12' or name=='app/src/androidTest/assets/synthetic-signing.p12','Unexpected signing fixture'
 if name.endswith('.zip'):
  with zipfile.ZipFile(io.BytesIO(data)) as z:
   for nested in z.namelist():
    assert not nested.startswith('/') and '..' not in nested.split('/'),'Unsafe archive path'
    check('starter/'+nested,z.read(nested))
for p in paths:check(p.relative_to(root).as_posix(),p.read_bytes())
bundle=root/'app/src/main/assets/engine-starter.zip';report=json.loads((root/'docs/engine-starter.json').read_text());assert hashlib.sha256(bundle.read_bytes()).hexdigest()==report['sha256']
with zipfile.ZipFile(bundle) as z:
 assert set(z.namelist())==set(report['files'])
 for n in z.namelist():assert hashlib.sha256(z.read(n)).hexdigest()==report['files'][n]
print('Public source and starter checks passed ('+str(len(paths))+' files)')

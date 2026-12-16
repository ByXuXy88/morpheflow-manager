"""Bundle an audited allowlist of engine files; never include the owner's profiles or keys."""
from pathlib import Path
import hashlib,json,re,sys,zipfile
engine=Path(sys.argv[1]).resolve()
project=Path(__file__).resolve().parents[1]
names=['scripts/'+name for name in ['build.mjs','profiles.mjs','policy.mjs','source-policy.mjs','recovery.mjs','list-profiles.mjs','client-link.mjs','generate-clients.mjs','download_original.py','original_bundle.py','original_identity.py','latest_original.py','native_libraries.py','check-profile.mjs','incident-policy.mjs','local-candidate-policy.mjs','finalize-local.mjs','mozilla_original.py']]
names+=['scripts/'+name for name in ['original-recovery.mjs','catalog-recovery.mjs','patch-review.mjs']]
names+=['vendor/morpheflow/'+name for name in ['LICENSE','downloader.py','apkpure_fetcher.py']]
names+=['test/'+name for name in ['policy.test.mjs','sources.test.mjs','dedup.test.mjs','test_native_libraries.py','test_latest_original.py','test_original_identity.py','test_original_bundle.py','test_download_retry.py','incidents.test.mjs','local-candidate.test.mjs','test_mozilla_original.py','test_original_provider_boundary.py']]
names+=['test/'+name for name in ['recovery.test.mjs','original-recovery.test.mjs','catalog-recovery.test.mjs','patch-review.test.mjs']]
names+=['requirements.txt','package.json','.morpheflow/engine.json']
files={name:(engine/name).read_bytes() for name in names}
workflow=(engine/'.github/workflows/reddit.yml').read_text(encoding='utf-8').replace('default: reddit','default: enabled').replace("    if: github.event_name == 'workflow_dispatch' || vars.AUTOMATION_ENABLED == 'true'\n",'')
if '.morpheflow/check-request.json' not in workflow:
    assert 'on:\n  workflow_dispatch:' in workflow and not re.search(r'^  push:',workflow,re.M)
    workflow=workflow.replace('on:\n  workflow_dispatch:',"on:\n  push:\n    branches: [main]\n    paths:\n      - '.morpheflow/check-request.json'\n  workflow_dispatch:",1)
marker=json.loads(files['.morpheflow/engine.json']);marker['automaticCheckRequests']=True
marker['patchChangeReviews']=True
files['.morpheflow/engine.json']=(json.dumps(marker,separators=(',',':'))+'\n').encode()
files['.github/workflows/reddit.yml']=workflow.encode()
files['.github/workflows/validate.yml']=(engine/'.github/workflows/validate.yml').read_bytes()
files['profiles/.gitkeep']=b''
files['MORPHEFLOW-README.md']='''MorpheFlow: automatización privada

Preparado desde MorpheFlow Manager. Elige tus propias apps y selecciones desde la app.
El motor comprueba cada seis horas las publicaciones estables de tus fuentes y busca el original compatible más reciente. No selecciona parches nuevos automáticamente. Cuando cambian los parches efectivos, abre la propuesta en Revisión de actualizaciones de Manager. Hasta que se apruebe esa compilación exacta, permanece fuera de Obtainium.

La clave exportada de Morphe se conserva como secretos KEYSTORE_BASE64 y KEYSTORE_PASSWORD de Actions, con alias morphe. No subas claves, APKs ni accesos como archivos del repositorio. No cambies de clave si ya instalaste apps con ella.

Consulta las ejecuciones en Actions. Una combinación incompatible, una firma distinta o una bajada de versión detienen la compilación sin publicar una actualización.

Créditos: motor Morphe (MorpheApp); descargador MorpheFlow (wiwek13, licencia MIT en vendor/morpheflow/LICENSE); MorpheFlow Manager, MIT (licencia incluida). Las apps y los parches pertenecen a sus autores. Mantén privado este repositorio.
'''.encode()
files['MORPHEFLOW-LICENSE']=(project/'LICENSE').read_bytes()
files['.gitignore']=b'build/\ntools/\n*.p12\n*.jks\n*.keystore\n.env\n__pycache__/\n'
for name,data in files.items():
    assert not re.search(rb'github_pat_[A-Za-z0-9_]{10,}|gh[pousr]_[A-Za-z0-9_]{20,}|-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----',data),name
out=project/'app/src/main/assets/engine-starter.zip';out.parent.mkdir(parents=True,exist_ok=True)
with zipfile.ZipFile(out,'w',zipfile.ZIP_DEFLATED) as archive:
    for name,data in sorted(files.items()):
        info=zipfile.ZipInfo(name,(2026,11,30,0,0,0));info.compress_type=zipfile.ZIP_DEFLATED;archive.writestr(info,data)
(project/'docs/engine-starter.json').write_text(json.dumps({'sha256':hashlib.sha256(out.read_bytes()).hexdigest(),'files':{n:hashlib.sha256(d).hexdigest() for n,d in sorted(files.items())}},indent=2),encoding='utf-8')
print(json.dumps({'files':len(files),'bytes':out.stat().st_size,'sha256':hashlib.sha256(out.read_bytes()).hexdigest()}))

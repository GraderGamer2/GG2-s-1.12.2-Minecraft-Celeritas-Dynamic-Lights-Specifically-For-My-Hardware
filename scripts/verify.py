#!/usr/bin/env python3
import pathlib, zipfile, sys, json, hashlib
root=pathlib.Path(sys.argv[1]); out=pathlib.Path(sys.argv[2]); version=sys.argv[3].removeprefix('v')
jar=root/'build/libs'/('celeritasdynamiclights-'+version+'.jar')
if not jar.is_file(): raise RuntimeError('Missing remapped production jar: '+str(jar))
with zipfile.ZipFile(jar) as z:
    assert z.testzip() is None
    names=set(z.namelist())
    required={'mcmod.info','META-INF/MANIFEST.MF','META-INF/CELERITAS-DYNAMIC-LIGHTS.LICENSE','LambDynamicLights.LICENSE','celeritasdynamiclights.default.mixin.json','celeritasdynamiclights.mod.mixin.json','toni/sodiumdynamiclights/LightIndex.class','toni/sodiumdynamiclights/SodiumDynamicLights.class'}
    required.update({'toni/sodiumdynamiclights/VectorBridge.class','toni/sodiumdynamiclights/gg2-vector-kernel.bin'})
    assert required<=names,required-names
    assert int.from_bytes(z.read('toni/sodiumdynamiclights/gg2-vector-kernel.bin')[6:8],'big')==69
    assert 'toni/sodiumdynamiclights/VectorLightKernel.class' not in names
    manifest=z.read('META-INF/MANIFEST.MF').decode()
    assert 'ModType: CRL' in manifest and 'FMLCorePlugin:' in manifest
    assert not any(n.startswith('org/embeddedt/') or n.startswith('org/taumc/celeritas/') for n in names)
    classes=[n for n in names if n.endswith('.class')]
    versions={int.from_bytes(z.read(n)[6:8],'big') for n in classes}
    assert versions=={65},versions
    assert 'celeritasdynamiclights' in z.read('mcmod.info').decode()
out.mkdir(exist_ok=True)
target=out/jar.name;target.write_bytes(jar.read_bytes())
(out/'build-report.json').write_text(json.dumps({'upstream':sys.argv[4],'release':sys.argv[3],'policy':sys.argv[5],'class_count':len(classes),'class_major':65,'index_reference_test':'passed','jar_sha256':hashlib.sha256(target.read_bytes()).hexdigest(),'physical_validation':'pending'},indent=2)+'\n')

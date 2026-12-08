#!/usr/bin/env python3
import json, pathlib, subprocess, sys
root=pathlib.Path(sys.argv[1]).resolve(strict=True)
policy=pathlib.Path(__file__).resolve().parents[1]
spec=json.loads((policy/'patches/series.json').read_text())
assert spec['schema']==1 and spec['patches']
pending={}; seen=set(); report=[]
for p in spec['patches']:
    rel=pathlib.PurePosixPath(p['path'])
    if rel.is_absolute() or '..' in rel.parts or p['id'] in seen: raise ValueError(p['id'])
    seen.add(p['id']); target=root.joinpath(*rel.parts)
    if not target.is_file() or not target.resolve().is_relative_to(root): raise ValueError(str(rel))
    s=pending.get(target,target.read_text())
    if not p['before'] or p['before']==p['after'] or s.count(p['before'])!=1 or p['after'] in s: raise ValueError('Upstream drift: '+p['id'])
    pending[target]=s.replace(p['before'],p['after'],1)
    report.append({'id':p['id'],'path':p['path']})
helpers={}
for name in ('LightIndex.java','VectorBridge.java'):
    new=root/'src/main/java/toni/sodiumdynamiclights'/name
    if new.exists() or not new.parent.resolve().is_relative_to(root): raise ValueError('Upstream owns new helper path')
    helpers[new]=(policy/'runtime'/name).read_text()
for target,s in pending.items(): target.write_text(s)
for target,s in helpers.items(): target.write_text(s)
subprocess.run(['git','-C',str(root),'diff','--check'],check=True)
pathlib.Path(sys.argv[2]).write_text(json.dumps(report,indent=2)+'\n')

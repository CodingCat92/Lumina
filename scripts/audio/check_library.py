"""Decode the exact shipped Ogg files and check duration, levels, references and integrity."""
import json,pathlib,subprocess,hashlib
import numpy as np
ROOT=pathlib.Path(__file__).resolve().parents[2]; directory=ROOT/'app/src/main/assets/audio'
tracks=json.loads((directory/'catalog.json').read_text()); rows=[]
assert len(tracks)==len({t['id'] for t in tracks})==79
assert {p.name for p in directory.glob('*.ogg')}=={t['file'] for t in tracks}
for t in tracks:
 path=directory/t['file']
 data=subprocess.check_output(['ffmpeg','-v','error','-i',str(path),'-f','f32le','-ac','2','-ar','32000','-'])
 x=np.frombuffer(data,dtype='<f4').reshape(-1,2)
 assert len(x)>0 and np.isfinite(x).all() and .001<float(np.max(np.abs(x)))<1,t['id']
 assert abs(len(x)/32000-t['seconds'])<.1,t['id']
 rows.append(dict(id=t['id'],sha256=hashlib.sha256(path.read_bytes()).hexdigest(),decoded_seconds=round(len(x)/32000,3),peak=round(float(np.max(abs(x))),5),rms=round(float(np.sqrt(np.mean(x*x))),5),loop_boundary_difference=round(float(np.max(abs(x[-1]-x[0]))),5)))
(ROOT/'docs/audio/DECODE-CHECKS.json').write_text(json.dumps(rows,indent=2)+'\n')
print('Decoded',len(rows),'files; durations consistent; no clipping or silent files. Peak:',max(r['peak'] for r in rows))

"""Download a pinned CC0 orchestral palette; raw samples remain outside the APK."""
import urllib.request, urllib.parse, pathlib, hashlib, json, concurrent.futures
REV='440300901dfe9275fd84e0b7763af1f8443ae62e'
ROOT=pathlib.Path(__file__).resolve().parents[2]
CACHE=ROOT/'.audio-samples'; CACHE.mkdir(exist_ok=True)
paths={
 'strings': [f'Strings/Violin Section/susVib/VlnEns_susVib_{n}_v1.wav' for n in ['A3','C4','E4','G4']],
 'cello': [f'Strings/Cello Section/susvib/susvib_{n}_v1_1.wav' for n in ['D2','A2','C3','E3']],
 'horn': [f'Brass/F Horn/sus/MOHorn_sus_{n}_v2_1.wav' for n in ['D2','F2','A2','C3']],
 'flute': [f'Woodwinds/Flute/susvib/LDFlute_susvib_{n}_v1_1.wav' for n in ['C4','E4','A4']],
 'harp': [f'Strings/Harp/KSHarp_{n}_mf.wav' for n in ['D4','F4','A4','C5','E5','G5']],
 'bell': [f'Percussion/Glock/glock_medium_{n}.wav' for n in ['C5','G5','C6']],
 'timpani': ['Percussion/Timpani/Timpani3_Hit_v3_rr1_Sum.wav'],
}
def fetch(item):
 inst,path=item; out=CACHE/(inst+'_'+path.split('/')[-1]); url=f'https://raw.githubusercontent.com/sgossner/VSCO-2-CE/{REV}/'+urllib.parse.quote(path)
 if not out.exists(): urllib.request.urlretrieve(url,out)
 return dict(instrument=inst,file=out.name,source=path,sha256=hashlib.sha256(out.read_bytes()).hexdigest())
with concurrent.futures.ThreadPoolExecutor(max_workers=6) as pool:
 items=list(pool.map(fetch,[(i,p) for i,ps in paths.items() for p in ps]))
(ROOT/'docs/audio/SAMPLES.json').write_text(json.dumps({'repository':'https://github.com/sgossner/VSCO-2-CE','revision':REV,'license':'CC0-1.0','samples':items},indent=2)+'\n')
urllib.request.urlretrieve(f'https://raw.githubusercontent.com/sgossner/VSCO-2-CE/{REV}/LICENSE',ROOT/'docs/licenses/VSCO-2-CE-CC0.txt')
print('Downloaded',len(items),'CC0 samples')

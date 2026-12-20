"""Lumina: original score and sound design. Python 3 + NumPy/SciPy + FFmpeg.
Run fetch_samples.py first. No remote service or generator is used by the app.
"""
import pathlib,json,re,subprocess,hashlib,warnings
import numpy as np
from scipy.io import wavfile
from scipy import signal
warnings.filterwarnings('ignore',category=wavfile.WavFileWarning)
ROOT=pathlib.Path(__file__).resolve().parents[2]; OUT=ROOT/'app/src/main/assets/audio'; TMP=ROOT/'.audio-render'; TMP.mkdir(exist_ok=True)
SR=32000; rng=np.random.default_rng(20261214); bank={}; catalog=[]; checks=[]
for f in sorted((ROOT/'.audio-samples').glob('*.wav')):
 kind=f.name.split('_')[0]; sr,x=wavfile.read(f); maxval=np.iinfo(x.dtype).max if np.issubdtype(x.dtype,np.integer) else 1
 x=x.astype(np.float32)/maxval
 if x.ndim==1: x=np.stack([x,x],axis=1)
 x=signal.resample_poly(x,SR,sr).astype(np.float32); x/=max(float(np.max(abs(x))),.001)
 # VSCO uses different octave naming for harp and the remaining instruments.
 n=re.search(r'_([A-G]#?)(\d)_',f.name)
 note=50 if n is None else {'C':0,'D':2,'E':4,'F':5,'G':7,'A':9,'B':11}[n[1][0]]+('#' in n[1])+12*(int(n[2])+(1 if kind=='harp' else 2))
 bank.setdefault(kind,[]).append((note,x))
def note(kind,pitch,seconds,velocity=.5,pan=0):
 root,x=min(bank[kind],key=lambda z:abs(z[0]-pitch)); ratio=2**((pitch-root)/12)
 count=min(int(seconds*SR),int((len(x)-1)/ratio)); positions=np.arange(count)*ratio
 y=np.column_stack([np.interp(positions,np.arange(len(x)),x[:,c]) for c in range(2)]).astype(np.float32)
 attack=min(count//3,int(SR*(.07 if kind in ['strings','cello','horn','flute'] else .004)))
 release=min(count//3,int(SR*(.3 if kind in ['strings','cello','horn','flute'] else .1)))
 y[:attack]*=np.linspace(0,1,attack)[:,None]; y[-release:]*=np.linspace(1,0,release)[:,None]
 y[:,0]*=np.sqrt((1-pan)/2); y[:,1]*=np.sqrt((1+pan)/2)
 return y*velocity

def add(buf,kind,pitch,start,duration,velocity=.5,pan=0):
 y=note(kind,pitch,duration,velocity,pan); at=int(start*SR); n=min(len(y),len(buf)-at)
 if n>0: buf[at:at+n]+=y[:n]

def choir(buf,chord,start,seconds,level):
 # Gentle wordless "o" vowel. Spread the voices in pitch, vibrato and stereo.
 t=np.arange(int(seconds*SR))/SR
 env=np.minimum(1,t/.75)*np.minimum(1,(seconds-t)/.8)
 i=int(start*SR)
 for j,p in enumerate(chord):
  f=440*2**((p-69)/12)
  for side in range(2):
   phase=2*np.pi*f*(1+(side-.5)*.006)*t+.12*np.sin(2*np.pi*(4.7+.13*j)*t+side)
   y=sum(np.sin(h*phase)*(.65/h+np.exp(-((f*h-520)/140)**2)+.32*np.exp(-((f*h-960)/190)**2)) for h in range(1,7))
   buf[i:i+len(t),side]+=level*env*y

def hall(x,wet=.25):
 # Stereo diffuse room with early reflections and a band-limited late tail.
 size=int(2.6*SR); t=np.arange(size)/SR; out=x.copy()
 for ch in range(2):
  ir=rng.normal(size=size)*np.exp(-t*3.2); ir=signal.sosfilt(signal.butter(2,4500,fs=SR,output='sos'),ir); ir[:int(.035*SR)]=0
  ir/=np.sqrt(np.sum(ir*ir)); ir*=wet*.3
  for delay,gain in [(.047,.16),(.083,.1),(.137,.08),(.221,.04)]: ir[int((delay+ch*.007)*SR)]+=gain*wet
  out[:,ch]+=signal.fftconvolve(x[:,1-ch],ir)[:len(x)]
 return out

def write(id,title,channel,x,description,loop=False,wet=.28):
 x=hall(x,wet)
 if loop:
  # Render a four-second tail beyond a bar-aligned loop; fold it into its start.
  tail=4*SR; x[:-tail][:tail]+=x[-tail:]; x=x[:-tail]
 else:
  edge=min(int(.08*SR),len(x)//4); x[:edge]*=np.linspace(0,1,edge)[:,None]; x[-int(.5*SR):]*=np.linspace(1,0,min(int(.5*SR),len(x)))[:,None]
 x-=x.mean(axis=0)
 rms=np.sqrt(np.mean(x*x)); target={'MUSIC':.095,'AMBIENCE':.065,'EFFECT':.095}[channel]
 x*=min(target/max(rms,1e-8),.82/max(np.max(abs(x)),1e-8))
 path=TMP/(id+'.wav'); wavfile.write(path,SR,(np.clip(x,-1,1)*32767).astype(np.int16))
 subprocess.run(['ffmpeg','-hide_banner','-loglevel','error','-y','-i',str(path),'-c:a','libvorbis','-q:a','5',str(OUT/(id+'.ogg'))],check=True)
 catalog.append(dict(id=id,title=title,channel=channel,file=id+'.ogg',seconds=round(len(x)/SR,3),description=description,license='Composizione e sound design originali Lumina; campioni VSCO 2 CE (CC0-1.0).',imported=False))
 checks.append(dict(id=id,peak=round(float(np.max(abs(x))),5),rms=round(float(np.sqrt(np.mean(x*x))),5),seconds=round(len(x)/SR,3)))
 print(id,round(len(x)/SR,1),'s',flush=True)

# Original six-note germ D–A–G–F–E–D, developed in 4/4 across three sections.
# Octave placement, countermelody, harmony and rhythm are written for this project.
progressions=[(50,[62,65,69]),(46,[62,65,70]),(53,[60,65,69]),(48,[60,64,67]),(43,[62,67,70]),(50,[62,65,69]),(46,[62,65,70]),(45,[61,64,69])]
phrases=[[(74,0,1.5),(81,1.5,.5),(79,2,1),(77,3,1)],[(76,0,2),(74,2,2)],[(77,0,1),(79,1,1),(81,2,2)],[(79,0,1.5),(76,1.5,.5),(72,2,2)],[(74,0,1),(77,1,1),(82,2,1.5),(81,3.5,.5)],[(79,0,1),(77,1,1),(74,2,2)],[(77,0,1.5),(74,1.5,.5),(70,2,2)],[(73,0,1),(76,1,1),(81,2,2)]]
for idx,(id,title,bars,bpm,style) in enumerate([
 ('music_lumina','Lumina · Il sapere è un mondo da esplorare',24,76,'theme'),
 ('music_study','Tra le pagine del cielo',16,64,'study'),
 ('music_workshop','L’officina delle costellazioni',16,72,'workshop'),
 ('music_mystery','Il respiro dei Custodi',16,66,'mystery'),
 ('music_challenge','Oltre il portale',16,88,'challenge'),
 ('music_triumph','La luce delle scoperte',16,80,'triumph')]):
 beat=60/bpm; duration=bars*4*beat; x=np.zeros((int((duration+4)*SR),2),np.float32)
 for bar in range(bars):
  bass,chord=progressions[bar%8]; start=bar*4*beat; section=bar//8
  majestic=style in ['challenge','triumph'] or style=='theme' and section==1
  # Last phrase returns to D to make a complete musical arc.
  if bar==bars-1: bass,chord=50,[62,65,69]
  add(x,'cello',bass,start,4.2*beat,.22 if style=='study' else .32,-.15)
  for j,p in enumerate(chord): add(x,'strings',p+(12 if j==2 else 0),start+.04*j,4.1*beat,.1 if style=='study' else .14,-.5+j*.5)
  pattern=[0,2,1,2,0,1,2,1] if bar%2==0 else [0,1,2,1,0,2,1,2]
  for j,c in enumerate(pattern):
   if (style=='study' and j%2) or (style=='mystery' and j not in [0,3,6]): continue
   add(x,'harp',chord[c]+(12 if j in [3,7] else 0),start+j*.5*beat,2.1,.16 if style=='study' else .23,(-1)**j*.45)
  if style!='study' and (style!='workshop' or bar%2==0):
   for p,t,d in phrases[bar%8]:
    if bar==bars-1: p=74
    add(x,'horn' if majestic else 'flute',p-(12 if majestic else 0),start+t*beat,d*beat+.15,.3 if majestic else .22,.12)
  if style in ['mystery','triumph'] or style=='theme' and 6<=bar<=18:
   choir(x,chord,start,4.35*beat,.028 if majestic else .019)
  if style=='challenge':
   for pulse in [0,1.5,2,3.5]: add(x,'cello',bass+12,start+pulse*beat,.38,.3,.2)
  if majestic:
   for j,p in enumerate(chord): add(x,'horn',p-12,start,3.9*beat,.1,-.3+j*.3)
   add(x,'timpani',50,start,2,.14,0)
   if bar%2==1: add(x,'timpani',50,start+3*beat,1.2,.09,.15)
  if bar%4==0 and style!='study': add(x,'bell',chord[0]+24,start+.03,3,.1,.4)
 if style=='theme':
  knots=np.array([0,5,8,12,15,16,19,23,24])*beat*4
  x*=np.interp(np.arange(len(x))/SR,knots,[.61,.78,.9,1,1.14,.86,.75,.48,.61])[:,None]
 descriptions=['Tema di Lumina per flauto, arpa, archi, corni e coro sintetico senza parole.','Archi e arpa per la lettura.','Arpeggi e risposte del flauto per accompagnare la progettazione.','Voci eteree sintetiche e flauto per i Custodi.','Violoncelli ritmici, corni e timpani per le sfide.','Orchestra e coro sintetico per celebrare i traguardi.']
 write(id,title,'MUSIC',x,descriptions[idx],True,.4)

settings=['Foresta incantata','Biblioteca arcana','Rovine dimenticate','Isole celesti','Terre di fuoco','Regno sommerso','Montagne dei cristalli','Deserto delle meraviglie','Cittadella delle stelle','Giardini della conoscenza']
for k,title in enumerate(settings):
 duration=36; n=(duration+4)*SR; t=np.arange(n)/SR; noise=rng.normal(size=(duration*SR,2)).astype(np.float32)
 cutoff=[900,300,550,1400,240,450,700,1100,380,1000][k]
 x=signal.sosfilt(signal.butter(2,cutoff,fs=SR,output='sos'),np.concatenate([noise[-SR:],noise,noise[:4*SR]]),axis=0)[SR:].astype(np.float32)*.06
 x*= (.6+.25*np.sin(t*2*np.pi*2/duration+k)+.1*np.sin(t*2*np.pi*5/duration))[:,None]
 x[-4*SR:]=0  # Reserve the extension for event/reverb tails, not a duplicated dry bed.
 # Sparse physical-inspired droplets, crystal decays, soft foliage and air.
 for j in range(35):
  at=int(rng.uniform(0,duration)*SR); length=int(SR*rng.uniform(.15,1.3)); u=np.arange(length)/SR
  if k in [1,6,8]:
   p=int(rng.choice([74,77,81,86,89])); add(x,'bell' if k!=1 else 'harp',p,at/SR,2,.018, float(rng.uniform(-.8,.8)))
  else:
   f=rng.uniform(500,1800) if k in [0,5,9] else rng.uniform(80,400)
   y=np.sin(2*np.pi*(f*u+120*(1-np.exp(-u*12))))*np.exp(-u*8)*np.minimum(u*80,1)*.025
   if k in [2,3,4,7]: y=signal.sosfilt(signal.butter(2,1800,fs=SR,output='sos'),rng.normal(size=length))*np.sin(np.pi*np.arange(length)/length)**2*.02
   x[at:at+length,0]+=y; x[at:at+length,1]+=y*.75
 # Periodic filtered air crosses the seam continuously; transient tails wrap in write().
 write('ambience_'+str(k),title+' · atmosfera','AMBIENCE',x,'Paesaggio sonoro originale costruito con aria, risonanze e dettagli radi. Non una registrazione sul campo.',True,.6)

events={'navigate':'Passo arcano','select':'Sigillo scelto','page':'Pagina di pergamena','open':'Portale aperto','save':'Memoria custodita','correct':'Scintilla di comprensione','retry':'Un nuovo punto di vista','hint':'Sussurro di luce','solution':'La chiave del mistero','unit':'Una nuova scoperta','chapter':'Un mondo illuminato','level':'Ascesa del Custode','evolution':'La grande trasformazione','achievement':'Traguardo conquistato','crystal':'Cristallo luminoso','spell':'Incanto della conoscenza','fenn':'Fenn · ingegno arcano','drako':'Drako · cristallo e coraggio','nyx':'Nyx · stelle lontane','milo':'Milo · radici e crescita','nami':'Nami · acqua e meraviglia'}
# Motifs use semitone offsets and a distinct pace for each action.
motifs={
 'navigate':([7,12],.09),'page':([0],.1),'select':([19],.06),'save':([7,14,19],.11),
 'correct':([12,16,19],.145),'retry':([7,12],.34),'hint':([19,14,16],.24),
 'solution':([7,12,16,19],.17),'open':([0,7,12,19,24],.13),
 'spell':([24,19,16,12,19,26],.11),'crystal':([24,31],.09),
 'fenn':([12,19,17,21],.14),'nyx':([19,14,12],.35),'drako':([0,7,12],.29),
 'milo':([0,5,7],.34),'nami':([12,19,24,21,19],.16),
 'unit':([0,7,12],.23),'chapter':([0,7,12,16,19],.18),'level':([7,12,19,24],.14),
 'achievement':([12,16,19,14,19],.125),'evolution':([0,4,7,12,16,19,24],.18)
}
for event,title in events.items():
 for v in range(1,4):
  grand=event in ['unit','chapter','level','evolution','achievement']; duration=5.5 if grand else 2.4
  x=np.zeros((int(duration*SR),2),np.float32); base=[62,65,57][v-1]
  offsets,step=motifs[event]; step*=[1,.94,1.1][v-1]
  if event in ['navigate','select','page','save']:
   for j,offset in enumerate(offsets): add(x,'harp',base+offset,j*step,.65,.07 if event=='page' else .23,-.2+j*.2)
   length=int((.44 if event=='page' else .13)*SR); breath=signal.sosfilt(signal.butter(2,[900,4500],btype='bandpass',fs=SR,output='sos'),rng.normal(size=length))*.025*np.sin(np.pi*np.arange(length)/length)**2
   x[:length]+=breath[:,None]*(3 if event=='page' else .6)
  elif grand:
   if event=='evolution': choir(x,[base,base+4,base+7],.12,4,.055)
   for j,p in enumerate(base+d for d in offsets):
    add(x,'harp',p,step*j,2.5,.32,-.5+j*.16); add(x,'bell',p+12,step*j,3,.12,.3)
   for j,p in enumerate([base,base+4,base+7]): add(x,'horn',p,.6,3,.17,-.3+j*.3); add(x,'strings',p+12,.55,3.5,.15,-.5+j*.5)
   add(x,'timpani',50,.6,2,.13)
  else:
   instrument={'drako':'horn','nyx':'flute','milo':'cello','nami':'harp','fenn':'flute','retry':'harp'}.get(event,'bell')
   seq=[base+d for d in offsets]
   if event=='drako': add(x,'bell',base+24,.4,1.8,.18,.5)
   if event=='nami':
    t=np.arange(SR)/SR
    x[:SR]+=(.07*np.sin(2*np.pi*(640*t+24*(1-np.exp(-14*t))))*np.exp(-7*t))[:,None]
   for j,p in enumerate(seq): add(x,instrument,p-(12 if instrument in ['horn','cello'] else 0),j*step,1.5,.24 if instrument!='bell' else .2,-.4+j*.22)
   add(x,'harp',base,.04,1.8,.15,-.3)
  write(f'{event}_{v}',f'{title} · {v}','EFFECT',x,'Variante originale. Feedback non punitivo e volume controllato.',False,.4)
(OUT/'catalog.json').write_text(json.dumps(catalog,ensure_ascii=False,indent=2)+'\n')
(ROOT/'docs/audio/RENDER-CHECKS.json').write_text(json.dumps(checks,indent=2)+'\n')
print('TOTAL',len(catalog))

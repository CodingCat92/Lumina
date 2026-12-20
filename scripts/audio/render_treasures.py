"""Generate three original stereo variations each for the vault, forge and spell impact.
Run after render_library.py. No samples or network are required for these nine cues.
"""
import json
from pathlib import Path
import subprocess
import numpy as np

root = Path(__file__).resolve().parents[2] / "app/src/main/assets/audio"
sr = 32000
file = root / "catalog.json"
events = {"chest": "Serratura incantata", "forge": "Incudine degli antichi", "battle": "Sigillo infranto"}
catalog = [t for t in json.loads(file.read_text()) if t["id"].split("_")[0] not in events]
rng = np.random.default_rng(1287)
for event, name in events.items():
    for num, base in enumerate((293.665, 349.228, 440.0), 1):
        output = np.zeros((sr * 4, 2))

        def strike(start, freq, gain, decay, ratios=(1, 2.013, 3.04), pan=0, noise=.05):
            offset = int(sr * start)
            t = np.arange(len(output) - offset) / sr
            sound = noise * rng.standard_normal(len(t)) * np.exp(-110 * t)
            for i, ratio in enumerate(ratios):
                # Higher modes die away faster. The two sides of the metal detune on the initial impact.
                cycles = freq * ratio * (t + .00082 * (1 - np.exp(-57 * t)))
                sound += np.sin(2 * np.pi * cycles) * np.exp(-(1 + .68*i) * t / decay) / (1 + i*.79)
            output[offset:] += (gain * sound * (1 - np.exp(-1800*t)))[:,None] * np.sqrt([1-pan,1+pan])

        if event == "chest":
            for j, r in enumerate((2.72, 4.12, .48)):
                strike(.03+j*.113, base*r, .72, .077, (1, 1.21, 3.46), -.28+j*.21, .53)
            motif = (0, 7, 12, 16, 19, 26)
        elif event == "forge":
            for beat in (0, .48):
                strike(beat, base*1.9, .88, .37, (1, 1.53, 2.785, 3.9, 5.41), .22, .45)
                strike(beat, base*.198, 1.07, .12, (1,1.52,2.1), -.17, .27)
            motif = (0, 12, 19)
        else:
            t = np.arange(sr)/sr
            air = np.sin(2*np.pi*base*(.4*t+2.55*t*t)) * np.sin(np.pi*t)**4
            output[:sr] += air[:,None] * np.stack((1-t,t),axis=1)
            strike(.53, base*.23, 1.1, .34, (1,2.02,4,6.1), .08,.38)
            motif = (7, 14, 19, 24)
        for j, semitones in enumerate(motif):
            strike(.57+j*.102, base*2**(semitones/12), .32, .53, pan=.42*(-1)**j)
        for k, decay in ((.043,.18),(.093,.14),(.167,.11),(.282,.084)):
            d = int(k*sr)
            output[d:] += output[:-d,::-1] * decay
        output[-sr:] *= np.linspace(1,0,sr)[:,None]
        output *= .54 / abs(output).max()
        key = f"{event}_{num}"
        subprocess.run(["ffmpeg","-v","error","-y","-f","f32le","-ar",str(sr),"-ac","2","-i","-",
                        "-c:a","libvorbis","-q:a","5",str(root / (key+".ogg"))],
                       input=output.astype("<f4").tobytes(),check=True)
        catalog.append(dict(id=key,title=f"{name} · {num}",channel="EFFECT",file=key+".ogg",seconds=4.0,
                            description="Percussioni metalliche e risonanze armoniche di Lumina.",
                            license="Sintesi sonora originale Lumina",imported=False))
file.write_text(json.dumps(catalog,ensure_ascii=False,indent=2)+"\n")


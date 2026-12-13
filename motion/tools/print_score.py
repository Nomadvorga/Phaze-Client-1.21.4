# /// script
# requires-python = ">=3.12,<3.13"
# dependencies = ["numpy==2.5.5", "scipy==1.18.1", "pillow==13.0.0"]
# ///
"""Build the background grain, fonts, branding and music for the 2D compositions."""
import json
from pathlib import Path
from shutil import copyfile
import numpy as np
from PIL import Image
from scipy import signal
from scipy.io import wavfile
from score import Session, band, drive, env, exp, hz, place, room, sin, time, SR, TAU

ROOT = Path(__file__).resolve().parents[1]
PUBLIC = ROOT / 'public2d'
OUT = ROOT / 'out'
CUE = json.loads((ROOT / 'src/print/timing.json').read_text())


def artwork():
    PUBLIC.mkdir(exist_ok=True)
    OUT.mkdir(exist_ok=True)
    copyfile(ROOT.parent/'src/main/resources/assets/phaze/textures/menu/phaze_brand.png', PUBLIC/'mark.png')
    for name in ['archivo-black', 'silkscreen']:
        copyfile(ROOT/f'node_modules/@fontsource/{name}/files/{name}-latin-400-normal.woff2',PUBLIC/f'{name}.woff2')
    grain = np.random.default_rng(57).normal(128, 46, (480,480)).clip(0,255).astype('uint8')
    Image.fromarray(grain).save(PUBLIC/'paper.png')


class Groove(Session):
    """A syncopated D-major groove with clipped electric piano and an arcade lead."""
    def note(self, bus, on, pitch, length, amp, timbre, pan=0):
        t=time(self.b*length)
        p=TAU*hz(pitch)*t
        if timbre=='key':
            sound=sin(p+1.55*sin(2.01*p)*exp(-t*14))+.21*sin(3.99*p)*exp(-t*8)
            sound*=exp(-4.4*t)*env(t,.003,.036)
        elif timbre=='bass':
            p-=.8*exp(-t*50)
            sound=sin(p+.54*sin(p)*exp(-t*6))+.37*sin(2*p)+.16*sin(3*p)*exp(-t*14)
            sound=drive(sound,1.34)*env(t,.003,.035)*exp(-1.38*t)
        else:
            p+=.058*sin(TAU*6*t)
            sound=signal.square(p,.37)*.44+sin(p*.998)*.52+.18*signal.sawtooth(p*2,.5)
            sound=band(sound,165,5100)*env(t,.0019,.038)*exp(-4.7*t)
        place(bus,on*self.b,sound,amp,pan)

    def harmony(self):
        # Dmaj9, F#m7, Gmaj9, A6. The top voice carries the motif into the sky change.
        chords=[(38,[54,57,61,64]), (30,[52,57,61,66]), (31,[54,57,59,62]), (33,[52,57,61,66])]
        phrases=[[(0,74),(.75,78),(1.5,81),(2.5,76)],
                 [(.5,81),(1,78),(1.75,76),(2.5,73),(3.5,76)],
                 [(0,71),(.75,74),(1.5,78),(2,81),(3,83)],
                 [(0,81),(.75,76),(1.5,73),(2.5,69),(3.25,73)]]
        for bar,degree in enumerate([0,1,2,3,0,2,3,2,1,3,0,0]):
            root,voicing=chords[degree]
            start=bar*4
            rhythm=[(0,.81,0), (1.25,.38,12), (1.75,.47,7), (2.5,.66,0), (3.5,.42,12)]
            if bar%2: rhythm=[(0,1.28,0),(1.5,.77,7),(2.5,.36,12),(3.,.45,7),(3.65,.28,0)]
            if bar==11: rhythm=[(0,2.25,0)]
            for beat,length,step in rhythm:
                self.note(self.low,start+beat,root+step,length,.344,'bass')
            for beat in ([0,.73,1.48,2.76,3.46] if bar<11 else [0]):
                for i,p in enumerate(voicing):
                    self.note(self.bed,start+beat+.014*i,p,.58 if beat else 1.84,.101,'key',(i-1.5)*.31)
            melody=phrases[degree] if bar<11 else [(0,74),(.25,81),(.5,86)]
            for idx,(beat,pitch) in enumerate(melody):
                if bar in [1,3,5,8] and idx==2: pitch+=12
                self.note(self.lead,start+beat,pitch,.67,.117,'chip',.17*sin(idx*2))
                self.note(self.lead,start+beat+.017,pitch-12,1.31,.127,'key',-.25*sin(idx*2))
            if 3<=bar<=10:
                for i in range(8):
                    self.note(self.bed,start+i*.5+.27,voicing[i%4]+12,.16,.048,'chip',(-1)**i*.73)

    def drums(self):
        for bar in range(12):
            start=bar*4
            for beat in ([0] if bar==11 else [0,1.5,2,3.5] if bar%2 else [0,.75,2,2.75]):
                self.kick((start+beat)*self.b,.88 if beat%1==0 else .61)
            if bar==11: continue
            for beat in [1,3]:
                self.snare((start+beat)*self.b,.71)
                self.snare((start+beat+.035)*self.b,.27)
            for n in range(16):
                at=start+n*.25+(n%2)*.038
                if bar in [0,1,6,10] and n%2: continue
                self.hat(at*self.b,[.041,.023,.079,.035][n%4],.45*sin(n),26 if n%8==6 else 101)
            if bar in [2,5,7,9]:
                for j in range(3): self.snare((start+3.49+j/6)*self.b,.17+.084*j)

    def pop(self, frame, pitch, scale, pan=0, descend=False):
        t=time(.137)
        phase=TAU*hz(pitch)*(t+(.032 if descend else -.013)*(1-exp(-t*48)))
        pop=sin(phase+.31*sin(phase*1.9))*exp(-t*34.)
        place(self.fx,frame/CUE['fps'],pop*env(t,.0007),scale,pan)

    def foley(self):
        for i,f in enumerate([CUE['hit'],*CUE['combo']]):
            self.sweep(f-3,.18,.145,1)
            self.hit(f,.89 if i==0 else .75,.05)
            self.pop(f+1,51+i*2,.39,descend=True)
            self.pop(f+5,74+i*3,.209,.16)
        for j,f in enumerate([0,25,CUE['faceoff'],CUE['keys'],CUE['sprint'],CUE['jump'],CUE['cape'],CUE['sky'],CUE['waypoint'],CUE['logo']]):
            self.sweep(f,.33,.094,(-1)**j,soft=True)
        for j,f in enumerate(CUE['press']):
            t=time(.09)
            click=(self.noise(t,1200,9600)*.59+sin(TAU*t*(680+j*90)))*exp(-106*t)
            place(self.fx,f/60,click*env(t,.0002),.32,.4*sin(j))
            self.pop(f,65+j*2,.19)
        for f in range(400,973,12):
            if 460<=f<506: continue
            t=time(.12)
            taps=self.noise(t,126,546)*exp(-t*60)*env(t,.001)
            place(self.fx,f/60,taps,.088,(-1)**(f//12)*.32)
        for f in range(524,655,29): self.sweep(f,.31,.056,.75,soft=True)
        for f,note in zip(CUE['tints'],[74,79,81]):
            self.sweep(f,.25,.084,soft=True)
            self.ping(f,[note,note+7],.117)
        for f,notes in [(0,[62,69]),(425,[62,66]),(463,[69,74,81]),(825,[66,73,78]),(973,[69,73,76]),(1000,[62,69,74]),(1075,[78,81])]:
            self.ping(f,notes,.127)

    def finish(self):
        lead=self.lead+room(self.lead,.71,94)*.19
        lag=round(self.b*SR*.75)
        lead[lag:]+=.25*self.lead[:-lag,::-1]
        song=self.beat+(.98*self.low+self.bed)*(1-.69*self.duck[:,None])+lead
        fx=self.fx+.15*room(self.fx,.44,17)
        fade=np.clip((self.length-self.t)/.55,0,1)
        cut=np.interp(self.t*60,[0,63,69,74,75,271,275,387,399,400,971,975,997,1000,1199],
                      [.86,.91,.21,.08,1.,.94,.62,.83,.48,1.,.96,.32,.14,1.,.81])
        music=band(song,29,18200)*(fade*cut*.82)[:,None]
        fx=band(fx,32,18500)*(fade*.95)[:,None]
        combined=np.abs(music+fx)
        gain=.91*np.tanh(1.17*combined)/np.maximum(combined,1.e-10)
        return music*gain,fx*gain


if __name__ == '__main__':
    artwork()
    session=Groove(CUE)
    session.drums()
    session.harmony()
    session.foley()
    music,sfx=session.finish()
    for path,a in [(PUBLIC/'mix.wav',music+sfx),(OUT/'Phaze-2D-Music.wav',music),(OUT/'Phaze-2D-SFX.wav',sfx)]:
        wavfile.write(path,SR,(np.clip(a,-1.,1.)*32767).round().astype('int16'))
        print(f'{path.name}  {len(a)/SR:g}s  peak {20*np.log10(abs(a).max()):.1f} dBFS')

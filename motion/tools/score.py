"""Original 150 BPM electronic score and synchronised Foley. No samples or network I/O."""
from math import pi
import numpy as np
from scipy import signal, ndimage
from scipy.io import wavfile

SR = 48000
TAU = 2*pi
exp = np.exp
sin = np.sin


def time(seconds):
    return np.arange(round(seconds*SR))/SR


def hz(note):
    return 440*2**((note-69)/12)


def env(t, attack=.002, release=.022):
    return np.clip(t/attack,0.,1.)*np.clip((t[-1]-t)/release,0.,1.)


def band(sound, low, high):
    sos=signal.butter(2,[low, high],fs=SR,btype='bandpass',output='sos')
    return signal.sosfilt(sos,sound,axis=0)


def drive(x, amount):
    return np.tanh(x*amount)/np.tanh(amount)


def place(track, start, sound, vol, pan=0):
    n=round(start*SR)
    if n < 0:
        sound=sound[-n:]
        n=0
    sound=sound[:max(0,len(track)-n)]
    if sound.ndim == 1:
        sound=sound[:,None]
    track[n:n+len(sound)]+=sound*(vol*np.sqrt([1-pan,1+pan]))


def room(track, length, seed):
    rng=np.random.default_rng(seed)
    wet=np.zeros_like(track)
    t=time(length)
    for ch in range(2):
        ir=band(rng.standard_normal(t.shape),290,8400)*exp(-t*5/length)*np.minimum(1.,t*24)
        ir/=np.linalg.norm(ir)
        wet[:,ch]=signal.oaconvolve(track[:,ch],ir)[:len(track)]
    return wet


class Session:
    def __init__(self, cues):
        self.cues=cues
        self.rng=np.random.default_rng(559)
        self.b=cues['beat']/cues['fps']
        self.length=cues['end']/cues['fps']
        self.t=time(self.length)
        self.fx,self.beat,self.low,self.bed,self.lead=[np.zeros((len(self.t),2)) for _ in range(5)]
        self.duck=np.zeros_like(self.t)

    def noise(self,t,low,high):
        n=band(self.rng.standard_normal(t.shape),low,high)
        return n/np.std(n)

    def kick(self,on,amp=1):
        t=time(.376)
        angle=TAU*(44*t+1.38*(1-exp(-t*69))+1.64*(1-exp(-t*19)))
        body=sin(angle)*exp(-t*10.4)
        click=self.noise(t,1000,6600)*exp(-t*305)*.39
        place(self.beat,on,drive(body+click,1.97)*env(t,.00045,.03),amp*.78)
        dt=self.t-on+.006
        self.duck=np.maximum(self.duck,np.clip(dt/.006,0,1)*exp(-np.maximum(0,dt-.039)*14.5))

    def snare(self,on,amp=1):
        t=time(.39)
        fundamental=sin(TAU*(172*t+.64*(1-exp(-t*142))))*exp(-t*24)
        body=.55*fundamental+.20*sin(TAU*329*t)*exp(-t*37)
        for side in [-1,1]:
            snap=self.noise(t,1040,10600)
            burst=sum(np.where(t>a,exp(-(t-a)*235),0) for a in [0,.011,.018,.029])
            clap=snap*(.27*exp(-t*14.8)+.24*burst)
            place(self.beat,on,drive(clap+body,1.2)*env(t,.0007),amp*.36,side*.73)

    def hat(self,on,vol,pan,decay=75):
        t=time(.34)
        metallic=sum(np.sign(sin(TAU*h*t)) for h in (3419,4937,5326,6021,6491,7469))*.11
        h=self.noise(t,7200,15200)+band(metallic,6400,15100)
        place(self.beat,on,h*env(t,.0003)*exp(-decay*t),vol,pan)

    def drums(self):
        b=self.b
        for beat in [0,2,4,5.5,7.25,8,9.5,11,12,13.75,15,16,17.5,19.25,20,21.5,23,24,25.5,
                     26,27.5,29,30,31.5,32,33.5,35,36,37.5,39.25,40,41.5,42.75,44,45.5]:
            self.kick(beat*b,.73 if beat<4 or beat>44 else 1)
        for beat in [3,6,10,14,18,22,25,27,29,31,33,35,37,39,41,43,46]:
            self.snare(beat*b,.83 if beat>24 else .98)
        for beat in [7.5,11.5,15.5,19.75,23.5,24.5,25.5,25.75,35.75,39.75,42.5,43.25]:
            self.snare(beat*b,.27)
        for n in range(12,176):
            if 14<=n<19 or 47<=n<51 or 100<=n<104 or 172<=n:
                continue
            if n%2 and (n//4)%4 not in [2,3]:
                continue
            vol=[.052,.023,.071,.032][n%4]
            self.hat((n*.25+.026*(n%2))*b,vol,sin(n*.61)*.42,23 if n%8==6 else 76+self.rng.uniform(-14,19))
        for n in [7,11,23,35,42]:
            for i in range(6):
                self.hat((n+i/6)*b,.026+.009*i,i*.23-.69,99)
        for pos in [4,16,26,36,44]:
            t=time(1.19)
            for side in [-1,1]:
                place(self.beat,pos*b,self.noise(t,4900,15400)*exp(-4.7*t)*env(t,.005),.057,side*.91)

    def bass(self,on,root,beats,grit):
        t=time(self.b*beats)
        bend=.27*exp(-t*36)
        p=TAU*hz(root)*t
        wave=sin(p-bend)+.32*sin(2*p+bend)+.13*sin(3*p)
        reese=band(signal.sawtooth(p*2.013)+signal.sawtooth(p*1.984),72,630)
        wave+=grit*reese*(.47+.31*sin(t*TAU/self.b))
        place(self.low,on,drive(wave,1.66)*env(t,.012,.045),.369)

    def chord(self,on,pitches,duration,vol,opening):
        t=time(duration)
        texture=np.zeros((len(t),2))
        for pitch in pitches:
            for detune in (-.007,-.003,.001,.006):
                phase=TAU*(hz(pitch)*(1+detune)*t+self.rng.uniform(0,1)+.031*sin(t*TAU*.97))
                w=signal.sawtooth(phase,.08)*.58+sin(phase)*.42
                texture += w[:,None]*np.sqrt([1+detune*109,1-detune*109])
        low=band(texture,150,1170)
        high=band(texture,1200,5500)
        pump=.77-.23*np.cos(t*TAU/self.b)
        output=(low+high*opening)*(pump*env(t,.078,.22))[:,None]
        place(self.bed,on,output,vol)

    def pluck(self,at,note,amp,pan,duration=.51):
        t=time(duration)
        p=TAU*hz(note)*t+.15*sin(TAU*5*t)
        tone=sin(p+1.51*exp(-t*14)*sin(2*p))+.39*sin(2.003*p)*exp(-t*11.)+.22*sin(3.99*p)*exp(-t*19.)
        tone+=.26*signal.sawtooth(p*.998,.48)
        place(self.lead,at,tone*exp(-t*6.9)*env(t,.002,.04),amp,pan)

    def harmony(self):
        # F# minor, voiced to keep the repeating C# high above the sub.
        chords=[(30,[54,61,64,68]), (26,[50,57,61,66]), (33,[52,57,61,68]), (28,[52,59,63,66])]
        pattern=[0,0,1,0,0,1,2,3,0,1,3,0]
        for i,index in enumerate(pattern):
            root,notes=chords[index]
            at=4*i*self.b
            self.chord(at,notes,4.4*self.b,.039 if i<6 else .055,.39 if i<6 else .75)
            if i in [0,11]:
                self.bass(at,root,3.35,.14)
            elif i%2==1:
                self.bass(at,root,1.43,.6)
                self.bass(at+self.b*1.5,root,1.19,.38)
                self.bass(at+self.b*2.76,root+7,.99,.66)
            else:
                self.bass(at,root,1.89,.36)
                self.bass(at+self.b*2.,root+12,.39,.22)
                self.bass(at+self.b*2.5,root,1.43,.44)
        # A three-note hook, answered in the higher octave over the sky reveal.
        melody=[[(0,73),(1.5,76),(2.25,68),(2.75,69)],
                [(0,66),(.75,73),(1.5,76),(2.5,73),(3.25,68)],
                [(0,69),(1.5,73),(2,69),(3,76),(3.75,73)],
                [(0,66),(.75,69),(1.5,73),(2.5,76),(3.5,80)],
                [(0,78),(.5,76),(1.5,73),(2.75,68),(3.25,69)],
                [(0,66),(1.,69),(1.5,73),(2.25,76),(3.,78)],
                [(0,76),(1.5,73),(2.,81),(2.75,80),(3.5,76)],
                [(0,71),(.75,76),(1.5,80),(2.25,78),(3.,76)],
                [(0,78),(.75,76),(1.5,73),(2.5,69),(3.5,73)],
                [(0,78),(.75,76),(1.5,73),(2.25,69),(3.,73)],
                [(0,71),(.75,75),(1.5,76),(2.,80),(2.75,83)],
                [(0,78),(1.5,76),(2.5,73)],[(0,66)]]
        for i,phrase in enumerate(melody):
            for j,(beat,pitch) in enumerate(phrase):
                at=(4*i+beat)*self.b
                self.pluck(at,pitch,.131 if j==0 else .099,.18*sin(i+j*2))
                if 6<=i<11 or j==0:
                    self.pluck(at+.009,pitch-12,.073,-.4*sin(i+j))
        for i in range(96,176):
            root,notes=chords[pattern[i//16]]
            self.pluck(i*.25*self.b,notes[(i+i//3)%4]+12,.049 if i%2==0 else .031,(-1)**i*.61,.145)

    def sweep(self,frame,seconds,volume,pan=1,soft=False):
        t=time(seconds)
        for ch in [-1,1]:
            a=t/seconds
            p=.67*(1-pan*ch*np.cos(pi*a))
            shape=exp(-((a-.61)*4.4)**2)*p*env(t)
            wind=self.noise(t,124,1340)+.23*self.noise(t,2500,10000)*a
            whine=sin(TAU*(344*t-112*t*t/seconds)+.88*sin(94*t))
            place(self.fx,frame/self.cues['fps']-.62*seconds,(wind+(.0 if soft else .44)*whine)*shape,volume,ch*.9)

    def hit(self,frame,volume,pan):
        t=time(.92)
        at=frame/self.cues['fps']
        # Sub impact, mid-range knock, a short high-frequency snap, then chips.
        boom=sin(TAU*(39*t+1.8*(1-exp(-t*37))))*exp(-5.8*t)
        thump=self.noise(t,82,410)*exp(-t*32)+self.noise(t,510,4600)*exp(-t*76)
        place(self.fx,at,drive(.66*boom+.59*thump,1.82)*env(t,.00055),volume*.74,pan)
        for j in range(32):
            t=time(self.rng.uniform(.016,.18))
            freq=self.rng.uniform(650,4800)
            tone=sin(TAU*freq*t+1.9*sin(TAU*freq*2.13*t))*exp(-t*51)
            crack=self.noise(t,2000,9500)*exp(-t*135)
            place(self.fx,at+.012+j**1.75*.0013,(tone+.92*crack)*env(t,.0004,.007),volume*(.105-.0025*j),self.rng.uniform(-.92,.92))

    def ping(self,frame,notes,amp):
        for i,pitch in enumerate(notes):
            t=time(.93)
            ph=TAU*t*hz(pitch)
            ring=sin(ph+.56*sin(ph*2.01)*exp(-t*13))+.31*sin(2.002*ph)*exp(-t*8.)
            place(self.fx,frame/self.cues['fps']+i*.069,ring*env(t,.002)*exp(-t*6.),amp,(i-1)*.21)

    def foley(self):
        cue=self.cues
        for j,frame in enumerate([cue['hit'],*cue['combo']]):
            self.sweep(frame-4,.21,.166,1 if j%2 else -1)
            self.hit(frame,1 if j==0 else .83,(1 if j%2 else -1)*.077)
        for i,frame in enumerate([0,32,48,172,284,383,479,621,858,1054,1092]):
            self.sweep(frame,.34 if i<3 else .58,.126,(-1)**i)
        for i,frame in enumerate([300,312,324,337,351,361,372,384]):
            t=time(.094)
            at=frame/cue['fps']
            clock=TAU*t*(690+i*63)
            click=sin(clock)*exp(-t*91)+self.noise(t,2610,10200)*exp(-t*122)
            place(self.fx,at,click*env(t,.00039),.25,sin(i)*.42)
        for i in range(312,1048,12):
            if 447<=i<=490:
                continue
            t=time(.123)
            shoe=(self.noise(t,135,408)+.47*self.noise(t,2410,6094))*exp(-t*52)*env(t,.0011)
            place(self.fx,i/cue['fps'],shoe,.107 if i<624 else .048,(-1)**(i//12)*.26)
        for f in [428,459,490,529,563,593]:
            self.sweep(f,.48,.042,soft=True)
        for f,note in zip(cue['tints'],[81,80,78]):
            self.sweep(f,.61,.08,soft=True)
            self.ping(f,[note-12,note],.098)
        self.ping(cue['waypoint'],[73,78,85],.19)
        self.ping(1038,[71,76,80],.131)
        self.ping(1104,[66,73,78],.107)
        self.ping(1152,[61,66],.10)
        for end,dur in [(1.45,1.4),(10.4,1.64),(17.52,1.56)]:
            t=time(dur)
            ratio=t/dur
            riser=sum(sin(TAU*hz(42+i)*dur*(2**(3*ratio)-1)/(3*np.log(2))) for i in [0,7,12])*.44
            place(self.fx,end-dur,(riser+self.noise(t,660,7700))*ratio**2*env(t,.09,.056),.117)
        # Low wind during the open landscape, audible above the sustained notes.
        for side in [-1,1]:
            t=time(7.2)
            place(self.fx,10.4,self.noise(t,150,1490)*env(t,.32,.22)*(.016+.006*sin(5*t)),1,side*.9)

    def mix(self):
        echo=np.zeros_like(self.lead)
        for i in range(1,5):
            delay=round(.75*self.b*SR*i)
            echo[delay:]+=self.lead[:-delay,::(-1)**i]*(.46**i)
        lead=self.lead+band(echo,336,6000)+room(self.lead,1.31,13)*.36
        music=(self.low+self.bed)*(1.-.81*self.duck[:,None])+self.beat+lead*(1.-.39*self.duck[:,None])
        fx=self.fx+.204*room(self.fx,.79,23)
        fade=np.clip((self.length-self.t)/.54,0,1)
        before=self.cues['hit']/self.cues['fps']-self.t
        rest=1-np.clip((.19-before)/.105,0,1)*np.clip(before/.003,0,1)
        level=np.interp(self.t/self.b,[0,3.7,4,11.9,12,15.5,16,24,25.8,26,36,42.7,43.9,44,46,50,52],
                        [.40,.63,.81,.76,.51,.69,.86,.80,.47,.84,.72,.76,.33,.75,.60,.32,.1])
        music=band(music,27,18900)*(level*fade*rest)[:,None]
        fx=band(fx,31,18800)*(.97*fade*rest)[:,None]
        # Apply the same soft limiter gain to both stems so they reconstruct the master.
        peaks=ndimage.maximum_filter1d(np.abs(music+fx).max(axis=1),size=1101)
        envelope=ndimage.gaussian_filter1d(np.minimum(1.,1.26/np.maximum(.001,peaks)),sigma=129)
        total=(music+fx)*envelope[:,None]
        gain=envelope[:,None]*np.tanh(1.1*total)*.90/np.where(abs(total)<1e-10,1.,total)
        return music*gain,fx*gain


def make_score(cues,out_dir,public):
    session=Session(cues)
    session.drums()
    session.harmony()
    session.foley()
    music,fx=session.mix()
    out_dir.mkdir(exist_ok=True)
    for path,track in [(out_dir/'Phaze-Music.wav',music),(out_dir/'Phaze-SFX.wav',fx),(public/'mix.wav',music+fx)]:
        wavfile.write(path,SR,(np.clip(track,-1,1)*32767).round().astype('int16'))
        print(f'{path.name} | peak {20*np.log10(np.max(abs(track))):.2f} dBFS | RMS {20*np.log10(np.std(track)):.2f} dBFS')

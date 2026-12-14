# /// script
# dependencies = ["numpy", "scipy"]
# ///
from pathlib import Path
import sys
import numpy as np
from scipy.io.wavfile import write

base = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(base/'tools'))
from score import SR, TAU, time, place, env, sin, exp, band, hz

mix = np.zeros((12*SR, 2))
rng = np.random.default_rng(368)

def bell(f,n,v=.13,pan=0):
    t=time(.95)
    p=TAU*hz(n)*t
    a=(sin(p+2.6*exp(-14*t)*sin(3*p))+sin(p*2.01)*.24)*exp(-6*t)*env(t)
    place(mix,f/60,a,v,pan)
    place(mix,f/60+.185,a,v*.23,-pan)

for bar,(bass,triad) in enumerate([(33,[60,64,71]),(29,[57,60,64]),(36,[60,64,67]),(31,[59,62,69]),(29,[57,60,67]),(36,[55,64,72])]):
    at=bar*2
    for i,n in enumerate(triad):
        t=time(2.15)
        p=TAU*t*hz(n)
        place(mix,at+.03*i,(sin(p)+sin(p*1.004))*env(t,.14,.62)*exp(-t*.89),.064,(i-1)*.52)
    for j in range(8):
        on=at+j/4
        if 1.35<on<2.84 or on>11.3: continue
        if j in [0,3,5]:
            t=time(.39)
            p=TAU*t*hz(bass+(12 if j==3 else 0))
            place(mix,on,np.tanh(1.8*sin(p)+.48*sin(2*p))*env(t,.009,.08),.23)
            place(mix,on,sin(TAU*(50*t-2.8*exp(-t*40)))*exp(-14*t)*env(t),.44)
        t=time(.18)
        noise=rng.normal(size=len(t))
        if j in (2,6):
            place(mix,on,(band(noise,1000,8700)+sin(1180*t)*.55)*env(t)*exp(-22*t),.24)
        place(mix,on,band(noise,6500,12000)*exp(-53*t)*env(t),.1,(-1)**j*.54)
        if j in (0,2,3,6,7): bell(on*60,triad[[2,0,1,0,0,0,1,2][j]]+12,.115,.42*sin(j))

# Slide down the cliff, burst into shards, print the location and collect the gems.
t=time(1.12)
place(mix,.63,sin(TAU*(975*t-352*t*t))*env(t,.12,.28),.092)
for frame in (64,286,553):
    t=time(.49)
    place(mix,frame/60,band(rng.normal(size=len(t)),240,3100)*sin(t/.49*np.pi)**3,.22)
t=time(.6)
place(mix,1.75,(sin(TAU*(38*t-3*exp(-21*t)))+band(rng.normal(size=len(t)),120,4100))*exp(-8*t)*env(t),.62)
for i,n in enumerate([87,81,76,72,69]): bell(106+5*i,n,.17,.63*sin(i*4))
for f,n in [(180,76),(187,83),(303,67),(479,72),(491,76),(503,79),(515,84),(570,72),(580,76),(590,79),(610,84)]:bell(f,n,.25)
for f in range(310,482,10):
    t=time(.084)
    place(mix,f/60,band(rng.normal(size=len(t)),120,1300)*exp(-42*t)*env(t),.31)
mix[-24000:]*=np.linspace(1,0,24000)[:,None]
write(base/'public2d/return.wav',SR,(.91*np.tanh(1.55*mix)*32767).astype('int16'))

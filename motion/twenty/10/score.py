# /// script
# dependencies = ["numpy", "scipy"]
# ///
from pathlib import Path
from shutil import copyfile
import sys
import numpy as np
from scipy.io.wavfile import write

here=Path(__file__).resolve().parent
root=here.parents[1]
sys.path.insert(0,str(root/'tools'))
from score import time,place,band,hz,exp,sin,env,TAU,SR
assets=here/'public'
assets.mkdir(exist_ok=True)
for name in ['mark.png','inter_bold.otf']:
    copyfile(root/'public'/name,assets/name)
for ru in (False,True):
    track=np.zeros((12*SR,2))
    rng=np.random.default_rng(25+ru)
    def pluck(at,key,vol,pan=0):
        t=time(.88)
        p=TAU*t*hz(key)
        a=sin(p+(.56+ru*1.28)*sin(p*2)*exp(-18*t))*exp(-t*(5+ru*3))*env(t)
        place(track,at,a,vol,pan)
        place(track,at+.345,a,vol*.22,-pan)
    for bar,base in enumerate([38,34,41,36,38,38] if ru else [41,36,38,34,36,41]):
        notes=[0,3 if base==38 else 4,7,12,14,19]
        for j in range(8):
            on=bar*2+j*.25
            if on>11.35: break
            if j in (0,4,6) or (ru and j==3):
                t=time(.44)
                place(track,on,(sin(TAU*t*hz(base))*exp(-2*t)+sin(TAU*(56*t-2*exp(-38*t)))*exp(-15*t))*env(t),.29)
            if j%2 or j in (2,6):
                t=time(.14)
                place(track,on,band(rng.normal(size=len(t)),1800 if j%2==0 else 7600,13600)*exp(-t*39)*env(t),.18 if j%2==0 else .082)
            if j in ([0,3,5,6,7] if ru else [0,1,2,4,5,7]):
                pluck(on,base+24+notes[([3,1,0,2,3,0,1,2] if ru else [0,2,3,2,4,3,2,1])[j]],.15,.5*sin(j))
        for i in range(3):pluck(bar*2+i*.026,base+12+notes[i],.125,(i-1)*.45)
    for k,frame in enumerate([20,78,117,180,244,277,360,402,480,570,615] if ru else [12,54,96,144,192,240,288,336,384,432,480,570,615]):
        t=time(.18)
        place(track,frame/60,(sin(TAU*(125*t-1.7*exp(-t*43)))+.48*band(rng.normal(size=len(t)),680,6400))*exp(-24*t)*env(t),.34)
        pluck(frame/60+.036,[77,81,84,89][k%4]+ru*2,.22)
    for f in [165,345,555]:
        t=time(.44)
        place(track,f/60,band(rng.normal(size=len(t)),340,2560)*sin(t/.44*np.pi)**3,.21)
    track[-24000:]*=np.linspace(1,0,24000)[:,None]
    write(assets/('ru.wav' if ru else 'en.wav'),SR,(np.tanh(track*1.42)*29800).astype('int16'))

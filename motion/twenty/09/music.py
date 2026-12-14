from pathlib import Path
import numpy as np
from scipy.io.wavfile import write
from scipy.signal import butter,sosfilt
R=48000; rng=np.random.default_rng(90)
for cave in [False,True]:
 m=np.zeros((12*R,2))
 def sound(at,d,f,v,decay=3,attack=.006,pan=0,kind='bell'):
  i=int(at*R);out=m[i:i+int(d*R)];t=np.arange(len(out))/R;p=t*f*2*np.pi
  if kind=='air':
   s=sosfilt(butter(2,[f,f*3],fs=R,btype='band',output='sos'),rng.normal(size=len(t)));s/=s.std()
  elif kind=='thud':s=np.sin(p-6*np.exp(-t*35))
  else:s=np.sin(p)+.32*np.sin(p*2.003)+.16*np.sin(p*(3 if cave else 4.02))*np.exp(-7*t)
  s*=v*np.exp(-t*decay)*np.minimum(1,t/attack)*np.minimum(1,(d-t)*16)
  out+=s[:,None]*[1-pan,1+pan]
 def hz(n):return 440*2**((n-69)/12)
 for j,base in enumerate([38,34,41,36] if cave else [45,41,48,43]):
  a=j*3
  for n in [0,12,19,27 if j==0 else 28]:sound(a,3.8,hz(base+n),.115 if not n else .053,.25,.24)
  for i,k in enumerate(([12,19,24,19,31,24,26,19] if cave else [24,31,38,36,31,26])):
   sound(a+i*(.375 if cave else .5),1.9,hz(base+k),.14,4 if cave else 2.7,.005 if cave else .04,(-1)**i*.29)
  sound(max(0,a-.45),1,300 if cave else 680,.058,3,.45,kind='air');sound(a,.8,56,.34,6,kind='thud')
  if cave:
   for i in range(1,4):sound(a+i*.75,.36,65,.21,10,kind='thud');sound(a+i*.75+.375,.18,3200,.03,24,kind='air')
  else:sound(a,3.5,182,.026,.39,1,(-1)**j*.5,'air')
 for i,n in enumerate([76,83,88] if cave else [81,88,95]):
  for a in [3,6,9]:sound(a+i*.135,1.8,hz(n),.105,3,.003,i*.35-.35)
 for delay in [.151,.317,.49]:
  k=int(delay*R);m[k:]+=.19*m[:-k,::-1]
 m[-24000:]*=np.linspace(1,0,24000)[:,None]
 write(Path(__file__).parent/'assets'/('mine.wav' if cave else 'forest.wav'),R,np.int16(29000*np.tanh(m*1.6)))

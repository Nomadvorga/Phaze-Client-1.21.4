from pathlib import Path
from PIL import Image,ImageDraw,ImageColor
import random,math,numpy as np,wave
out=Path(__file__).parent/'assets';out.mkdir(exist_ok=True)
r=random.Random(40)
def start(w,h):
 global im,d
 im=Image.new('RGBA',(w,h));d=ImageDraw.Draw(im)
def box(x,y,w,h,c):
 if w*h>0:d.rectangle((x,y,x+w-1,y+h-1),c)
def oval(x,y,w,h,c):d.ellipse((x,y,x+w-1,y+h-1),c)
def save(n):im.save(out/(n+'.png'))
def blend(a,b,t):return tuple(round(x*(1-t)+y*t) for x,y in zip(ImageColor.getrgb(a),ImageColor.getrgb(b)))
def star(x,y,c):box(x-2,y,5,1,c);box(x,y-3,1,7,c);box(x-1,y-1,3,3,c)
ink='#190f29'
for warm in [0,1]:
 start(180,320)
 base,brick,edge,light=('#4d2128','#963e2b','#ce6233','#ffb454') if warm else ('#140f29','#31234c','#584375','#9870ac')
 box(0,0,180,320,base)
 for y in range(0,240,11):
  for x in range(-28 if y%2 else 0,180,28):
   box(x,y,27,10,blend(base,brick,r.uniform(.48,1)));box(x+1,y,25,1,edge)
   for _ in range(5):box(x+r.randrange(24),y+r.randrange(1,10),3,1,brick)
 for k,c in [(10,base),(8,edge),(6,brick),(3,light),(2,base),(0,ink)]:
  oval(30-k,66-k,120+2*k,120+2*k,c);box(30-k,126,120+2*k,89,c)
 for y in range(68,211):
  a=int(math.sqrt(58**2-min(0,y-126)**2));box(90-a,y,2*a+1,1,blend('#321329' if warm else '#241653','#ff7926' if warm else '#45decd',((y-68)/143)**2))
 if not warm:
  oval(91,86,32,32,'#fff8cd');oval(101,81,29,30,'#352c61')
  for _ in range(70):box(r.randint(45,135),r.randint(94,165),1,1,'#dcfdfb')
  for j,c in enumerate(['#387894','#264268','#1b214c']):
   for x in range(34,148,7):
    y=r.randint(132,164)+j*14
    for i in range(29):box(x-i//4,y+i,1+i//4*2,212-y-i,c)
  for x in [54,126]:box(x,84,4,129,base)
  box(31,122,118,4,base)
 else:
  for i in range(17):
   x=36+6*i;y=r.randint(180,199);oval(x,y,13,220-y,'#ffbc35');oval(x+2,y+7,9,215-y,'#fff498')
  for i in range(13):
   a=i*math.pi/12;x=90+64*math.cos(a);y=126-64*math.sin(a)
   d.line((x,y,x+8*math.cos(a),y-8*math.sin(a)),base,2)
 for x in [0,150]:
  for y in [105,151,199]:
   box(x,y,30,7,base);box(x,y,30,2,light);box(x,y+2,30,2,edge)
   for xx in [x+1,x+16]:
    h=r.randrange(14,28);z=y-h
    oval(xx,z,13,h,ink);box(xx,z+6,13,h-6,ink);box(xx+1,z+5,11,h-6,r.choice(['#b53537','#fd9936','#f6d497'] if warm else ['#33659a','#9f42b4','#26838f']));box(xx+3,z,7,4,light);box(xx+2,z+6,2,6,'#ffedcb');box(xx+4,z+10,6,4,'#ffdc99')
 for y in range(209,321,14):
  box(0,y,180,14,base);box(0,y,180,12,brick);box(0,y,180,2,edge)
  for _ in range(17):box(r.randrange(180),y+r.randint(2,11),r.randrange(2,22),1,r.choice([base,edge]))
 if warm:
  for y in range(212,320,7):
   for x in range(27,155,7):box(x,y,7,7,['#ffdfab','#e77b57','#ae3630'][(x//7%2)+(y//7%2)])
  for k,c in enumerate(['#772732','#ffe5ae','#fff6db','#c06a49','#f8be80']):oval(18+k*4,200+k*2,144-8*k,36-4*k,c)
 else:
  for k,c in enumerate([ink,'#aa6589','#5a3767','#ffce81','#322452','#7d4c8a']):oval(23+k*4,199+k*2,134-8*k,34-4*k,c)
  for x in [8,22,151,166]:
   y=r.randint(170,203);box(x,y,7,219-y,'#de8e77');box(x,y,4,217-y,'#ffdbac');oval(x+1,y-10,5,10,'#ff9c42');oval(x+2,y-6,3,6,'#fff8ac')
 for y in range(320):
  a=max(0,min(.98,(105-y)/34,(y-220)/32));c='#321421' if warm else '#100d26'
  for x in range(180):
   v=max(a,.32*(abs(x-90)/90)**3);im.putpixel((x,y),tuple(int(p*(1-v)+q*v) for p,q in zip(im.getpixel((x,y)),ImageColor.getrgb(c))))
 save('oven' if warm else 'shop')
start(56,70)
for i,c in enumerate([ink,ink,'#7754ac','#b5faff','#478ac0','#314a99']):
 oval(i,14+i,56-2*i,56-2*i,c);box(18+i,9,20-2*i,16,c)
for i,c in enumerate(['#5d1daf','#b82bde','#ff5bea']):
 oval(5+i,26+i,46-2*i,39-2*i,c)
oval(5,29,46,14,'#ffb6fc');oval(8,31,40,10,'#f445fe');oval(11,42,34,20,'#da26df');oval(15,45,26,14,'#ad19cf')
for x,y in [(14,34),(35,37),(20,28),(32,22),(36,52),(22,55)]:oval(x,y,4,4,'#ff96ff');box(x,y+1,2,1,'white')
for x,y,w,h in [(7,32,3,12),(10,27,3,5),(13,24,4,3),(45,46,3,6),(42,52,3,3)]:box(x,y,w,h,'white')
star(28,48,'#fffad1');star(39,28,'white')
for x,y,w,h,c in [(18,0,20,10,ink),(20,2,16,7,'#ac4a32'),(20,2,13,4,'#ffc571'),(13,8,30,10,ink),(15,10,26,6,'#8873db'),(16,10,22,3,'#c3ffff'),(16,15,24,3,'#f79d45'),(18,15,16,2,'#fff5a4')]:box(x,y,w,h,c)
oval(23,14,10,10,ink);oval(24,15,8,8,'#fba144');oval(26,16,5,5,'#ffffb7');save('brew')
start(90,56)
for k,c in enumerate(['#411420','#411420','#8d3220','#b8471e','#e47321','#ffac32','#ffca53']):
 oval(k,3+k,90-2*k,53-k*2,c);box(3+k,29,84-2*k,16-k,c)
oval(11,8,67,25,'#ffde76')
for x in (28,47,66):
 for i in range(23):
  w=int(5*math.sin(math.pi*i/23));u=x-int(math.sqrt(i)*3);box(u-w,6+i,2*w+2,1,'#fff4ad');box(u-w,6+i,w+2,1,'#ae401a');box(u-w,6+i,2,1,'#eb761e')
for _ in range(65):
 x,y=r.randrange(8,82),r.randrange(12,46)
 if ((x-45)/37)**2+((y-29)/19)**2<1:box(x,y,2,1,r.choice(['#fff6be','#e3872c']))
save('bread0')
for i in range(1,4):
 for j,c in enumerate(['#a33b21','#ffefa3','#fff9d3',(0,0,0,0)]):
  for y in range(-8,64,15):oval(86-17*i+j*2+y%4,y,65,21,c)
 save('bread'+str(i))
for full in range(2):
 start(10,10)
 for y,row in enumerate(['....####..','...#llmm#.','..#lhllmd#','..#lllmmd#','..#llmmdd#','..#mmddd#.','.#b####...','#wb#......','#bb#......','.##.......']):
  for x,ch in enumerate(row):
   if ch!='.':box(x,y,1,1,dict(zip('#hlmdbw',[ink,'#fffec7','#ffae50','#ef602b','#9c3129','#ffce9e','white'] if full else [ink]+['#70434a']*6))[ch])
 save('food'+str(full))

S=48000
for ru in [0,1]:
 mix=np.zeros(12*S);rng=np.random.default_rng(4)
 def hit(at,f,length,vol,mode='bell',slide=0):
  n=int(at*S);t=np.arange(min(int(length*S),len(mix)-n))/S
  p=2*np.pi*(f*t+slide*t*t/2);sig=np.sin(p)+.3*np.sin(2.003*p)+.14*np.sin((3 if ru else 4.01)*p)
  if mode=='noise':sig=rng.normal(size=len(t))
  if mode=='pluck':sig+=.27*np.sin(3*p)
  mix[n:n+len(t)]+=vol*sig*np.minimum(1,t*400)*np.exp(-5*t/length)
 def hz(m):return 440*2**((m-69)/12)
 for bar,root in enumerate(([53,58,60,53,55,60,53,53] if ru else [50,46,53,48,50,46,48,50])):
  b=bar*1.5;third=3 if root in (50,55) else 4
  for j in range(3):
   hit(b+j*.5,hz(root-12+(7 if j==2 else 0)),.73,.13)
   if ru:
    for m in (third,7,12):hit(b+j*.5+.23,hz(root+m),.28,.049,'pluck')
    hit(b+j*.5+.25,0,.1,.027,'noise')
  for j,m in enumerate(([12,16,19,24,19,16] if ru else [0,7,12,19,15,7])):
   if ru and (j+bar)%3==1:continue
   hit(b+j*.25,hz(root+m+(0 if ru else 12)+(third-4 if m==16 else third-3 if m==15 else 0)),.54 if ru else 1.25,.073)
 if ru:
  for at in [1.5,2,2.5]:
   for j in range(6):hit(at+j*.025,0,.064,.15/(1+j*.4),'noise')
   hit(at,230,.2,.16,'bell',-800)
  for j in range(3):hit(3+j*.15,600+j*200,.45,.15)
  for at in [5,6,7]:hit(at,390,.25,.14,'bell',-860)
 else:
  for at in [.12,.42,1,1.3,1.7,2.1,2.35,8.7]:hit(at,350+120*at,.24,.14,'bell',2200)
  for j in range(3,9):hit(j,1300 if j<5 else 1800,.14,.112)
 for j in range(3):hit(9+j*.12,hz(([77,81,84] if ru else [74,81,86])[j]),1.6,.135)
 mix*=np.clip(np.arange(len(mix))[::-1]/24000,0,1)
 with wave.open(str(out/('ru.wav' if ru else 'en.wav')),'wb') as w:
  w.setparams((1,2,S,0,'NONE','NONE'));w.writeframes((np.tanh(mix*1.5)*30000).astype('<i2').tobytes())

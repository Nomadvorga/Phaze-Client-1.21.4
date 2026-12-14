"""py story.py [preview|EN|RU]  (numpy, Pillow, FFmpeg; Windows fonts)"""
from PIL import Image,ImageDraw,ImageFont,ImageColor
import math, random, sys, wave, subprocess as sp
from pathlib import Path
import numpy as np
from functools import lru_cache
from math import sin,cos,pi
root=Path(__file__).resolve().parent
out=root.parents[1]/'out/stories'
out.mkdir(parents=True,exist_ok=True)
ink='#23182f'; ivory='#fff3cf'; gold='#ffd565'; mint='#65ffe1'
def clip(x):return max(0,min(1,x))
def ease(x):return clip(x)**2*(3-2*clip(x))
def box(x,y,w,h,c):
 if w>0 and h>0:d.rectangle((round(x),round(y),round(x)+round(w)-1,round(y)+round(h)-1),c)
def oval(x,y,w,h,c):d.ellipse((round(x-w),round(y-h),round(x+w),round(y+h)),c)
def star(x,y,s,c=ivory):
 box(x-s,y,2*s+1,1,c);box(x,y-s,1,2*s+1,c);box(x-1,y-1,3,3,c)
def spray(x,y,u):
 if 0<=u<1:
  for i in range(13):
   r=(1-(1-u)**3)*(39+i%4*12);a=i*2.4
   star(x+cos(a)*r,y+sin(a)*r+u*u*28,round(4*(1-u)),[mint,gold,ivory][i%3])
@lru_cache(None)
def setting(ru):
 global d
 b=Image.new('RGB',(270,480));d=ImageDraw.Draw(b);rng=random.Random(7);R=rng.randrange
 stops=[(0,'151533'),(96,'244975'),(256,'56bebe'),(480,'2d132a')] if ru else [(0,'301747'),(94,'a03e78'),(172,'fc7368'),(218,'ffcb73'),(285,'935179'),(480,'221331')]
 for (y,c),(z,k) in zip(stops,stops[1:]):
  for i,val in enumerate(np.linspace(ImageColor.getrgb('#'+c),ImageColor.getrgb('#'+k),z-y)):box(0,y+i,270,1,tuple(map(int,val)))
 if ru:
  oval(202,146,37,37,'#ffe9a4');oval(188,138,33,33,'#37709a')
  for j,c in enumerate(['#335879','#283757','#1a203e']):
   for x in range(-9,270,28):
    y=R(155,202)+j*24;box(x,y,28,160,c);box(x+6,y-10,6,11,c)
    for i in range(3):
     for h in range(5):box(x+3+i*8,y+5+h*11,4,6,rng.choice([c,c,'#ed9960','#7acebd']))
  for x in [0,56,206,259]:box(x,0,12,310,ink);box(x,0,2,310,'#985060')
  box(0,119,270,6,ink);box(0,274,270,66,'#40223e');box(0,274,270,4,'#ffb768')
  for x in [22,245]:
   box(x,0,2,129,ink);oval(x,142,10,12,'#ffc065');oval(x,141,6,9,ivory)
   for i in range(12):box(x-6-i,123+i,14+2*i,1,'#6d3543')
   box(x-18,135,38,3,gold)
 else:
  oval(135,183,44,44,'#fff2a3')
  for i in range(43):box(R(270),R(130,202),R(8,54),R(1,3),'#ffb27b')
  for j,c in enumerate(['#d75c6a','#8c416a','#422858']):
   for x in range(-20,305,30):
    h=R(24,65)+int(abs(x-135)*.24)-j*13
    for y in range(h):box(x-y*.78,212+j*5-h+y,2*y+1,1,c)
  for i in range(255):
   x=R(270);y=R(222,300);box(x,y,R(2,24),1,rng.choice(['#ffe296','#ffae74']) if abs(x-125)<R(12,51) else '#aa527a')
  for x in [0,12,23,247,256,269]:
   h=R(71,157);box(x-2,296-h,5,h,ink)
   for y in range(h):
    w=(y%23)*.53+y*.11;box(x-w,296-h+y,2*w+1,1,ink)
 start=303 if ru else 273
 for i in range(11):
  y=start+21*i;box(0,y,270,21,ink);box(0,y+2,270,19,('#99504a' if ru else '#713956') if i<5 else '#4f2945');box(0,y+2,270,2,'#ffad64' if ru else '#cb6570')
  for j in range(14):box(R(270),R(y+5,y+20),R(4,28),1,rng.choice(['#502445','#79344a']))
  for x in [12,257]:box(x,y+9,3,3,ink)
 return b

# Animal actors. The feet, eyes, ears, paws and scarf have independent tracks.
def actor(x,y,s,kind,t,mood='',look=1,reach=0,walk=0):
 bunny=kind in 'ab';cat=kind=='c';chick=kind=='d'
 base,shade,light,coat={'a':('#fff0d9','#ed9e8a','#ffffff','#00b8ab'),'b':('#ffab55','#b95547','#ffdc8c','#d62c60'),'c':('#625780','#383553','#9786a7','#af542f'),'d':('#ffcf46','#ea732d','#fff58e','#1eaeb4')}[kind]
 def B(a,b,w,h,c):box(x+a*s,y+b*s,w*s,h*s,c)
 for i in (-1,1):
  a=i*6-4;h=walk*max(0,sin(t*18+i*1.57))*4
  B(a,-5-h,9,6,ink);B(a+1,-4-h,7,3,shade)
 y-=s*(.65*sin(t*5)+walk*abs(sin(t*18))*1.8)
 B(-11,-19,22,16,ink);B(-9,-18,18,13,shade);B(-7,-18,13,12,base);B(-4,-13,9,7,light)
 B(-11,-18,22,6,ink);B(-10,-17,20,4,coat);B(-9,-17,17,1,light);B(-8*look-2,-14,4,6,coat)
 for i in (-1,1):
  r=reach if i==look else 0;a=i*(11+r*5)-3
  B(a,-13-r*6,7,8,ink);B(a+1,-12-r*6,5,5,base)
 y-=s*sin(t*4)*.42
 for i in (-1,1):
  if bunny:
   a=i*8-4;h=12+2*sin(t*5+i)-5*(mood=='sad');B(a,-35-h,9,h+5,ink);B(a+1,-33-h,7,h+4,base);B(a+3,-31-h,3,h,'#ff887e')
  if cat:B(i*11-4,-40,9,12,ink);B(i*11-2,-38,5,8,'#e78385')
 if chick:B(-4,-40,5,8,ink);B(-2,-39,3,6,base);B(1,-38,5,5,ink);B(2,-37,3,5,base)
 B(-13,-35,26,19,ink);B(-16,-32,32,14,ink);B(-12,-34,24,17,shade);B(-14,-31,28,12,shade);B(-12,-34,23,14,base);B(-14,-31,27,10,base);B(-11,-34,20,2,light);B(-14,-31,2,8,light)
 if cat:
  B(-10,-44,20,10,ink);B(-8,-43,16,9,'#b45a36');B(-7,-43,12,2,'#ffbc68');B(-9,-39,19,3,'#49304c');B(-16,-36,33,4,ink);B(-14,-35,29,2,'#e19147')
 for i in (-1,1):
  a=i*7+look-2;B(a-1,-22,5,2,'#fa7876')
  if mood in ['happy','shut'] or t%2.33<.095:
   B(a,-25,4,1,ink)
   if mood=='happy':B(a+1,-26,2,1,ink);B(a,-24,1,1,ink);B(a+3,-24,1,1,ink)
  else:
   B(a,-28,4,6,ink);B(a+1,-28,2,2,'white');B(a+2,-24,1,1,'#89538b')
   if mood=='sad':B(a+i,-30,4,1,ink)
 B(look-2,-23,4,2,ink)
 if chick:B(look-3,-24,6,2,'#ef6729')
 if mood in ['happy','wow']:B(look-2,-23,4,4,ink);B(look-1,-21,2,2,'#ff5f72')
 if mood=='sad':B(10,-31,2,4,mint)

@lru_cache(None)
def icon(key):
 rows={'rose':['..kkk.kkk..','.kpppkpppk.','kphhppppppk','kphpprrrppk','kpprrgggrrk','.kprggggrk.','..krrgrrk..','...kkkkk...','.klk.k..klk','..klklkllk.','...klklkk..','....klk....'],
 'love':['.kkk...kkk.','kpppkkkpppk','kphpppppppk','khhpppppppk','kpppppppprk','.kpppppprk.','..kpppprk..','...kpprk...','....krk....','.....k.....'],
 'cookie':['...kkkkk...','..khhhhgk..','.khggkkggk.','khgkgkkgggk','khkkgggggak','khggggkkgak','kgggkgkkgak','kggkkgggaak','.kggggaaak.','..kaaaaak..','...kkkkk...']}[key]
 im=Image.new('RGBA',(11,len(rows)))
 for y,row in enumerate(rows):
  for x,v in enumerate(row):
   if v!='.':im.putpixel((x,y),ImageColor.getrgb(dict(k=ink,p='#ff4165',h=ivory,r='#ab1748',g='#ffb43e',a='#c0632f',l='#55dd87')[v]))
 return im
def stamp(key,x,y,w,h=1,a=0,half=0):
 im=icon(key);im=im.resize((max(1,round(w)),max(1,round(w*h*im.height/11))),0)
 if half:im=im.crop((0 if half<0 else im.width//2,0,im.width//2 if half<0 else im.width,im.height))
 if a:im=im.rotate(a,expand=True)
 canvas.paste(im,(round(x-im.width/2),round(y-im.height/2)),im)

@lru_cache(300)
def typeart(text,size,color,pill):
 font=ImageFont.truetype('C:/Windows/Fonts/ariblk.ttf',size);x,y,w,h=font.getbbox(text);pad=18 if pill else 12
 im=Image.new('RGBA',(w+pad*2,h-y+pad*2+4));q=ImageDraw.Draw(im)
 if pill:q.rounded_rectangle((0,0,im.width-1,im.height-1),im.height//2,pill,ink,4)
 else:q.text((pad,pad-y+4),text,ink,font,stroke_width=max(2,size//14),stroke_fill=ink)
 q.text((pad,pad-y),text,color,font,stroke_width=0 if pill else max(2,size//16),stroke_fill=ink)
 return im
def title(text,y,size,c=ivory,pill=None,x=135,scale=1):
 im=typeart(text,size,c,pill);z=min(494/im.width,scale)
 if z!=1:im=im.resize((int(im.width*z),int(im.height*z)),Image.Resampling.LANCZOS)
 pic.paste(im,(int(2*x-im.width/2),int(2*y-im.height/2)),im)

def flowers(t):
 for i in range(38):
  x=(i*73+t*3)%270;y=i*47%170
  if i%6:box(x,y,1,1,ivory)
  else:star(x,y,2+round(sin(t*4+i)))
 # A row of hovering, rotating drops blocks the surprise until the switch.
 u=ease((t-3.35)/.52);p=ease((t-6.4)/1.45);end=ease((t-9.45)/.5)
 petals=[(135,318),(166,293),(201,290),(222,317),(207,345),(183,368),(158,390),(135,411),(112,390),(87,368),(63,345),(48,317),(69,290),(104,293)]
 for X,Y in petals:
  oval(X,Y,16,4,'#3e1c36')
 x=47+47*p;z=301-125*ease((t-4.7)/1.7)
 for X,k,L in [(x,'a',1),(z,'b',-1)]:
  oval(X,274,34,6,'#371d37');walk=(4.7<t<6.4 and k=='b') or (6.4<t<7.85 and k=='a')
  mood=('sad' if 1.45<t<3.45 else 'happy' if t>6.55 else '') if k=='a' else ('shut' if t<6.48 else 'wow' if t<7.3 else 'happy')
  actor(X,272-abs(sin((t-7.3)*6))*18*(7.3<t<8.35),2.4 if k=='a' else 2.17,k,t,mood,L,1 if 4<t<5.1 or t>7.4 else 0,walk)
 for i,(X,Y) in enumerate(petals):
  if i==7:continue
  w=u+(1-u)*(.13+.87*abs(cos(i+t*4)))
  stamp('rose',X,Y-(1-u)*(30+8*sin(i+t*5)),33*w,(1-.27*u)/w,u*20*sin(i))
 v=clip((t-4.13)/1.25);stamp('rose',87+48*v,227+184*v-117*sin(pi*v),33,1-.27*v,-720*v)
 spray(135,406,(t-5.38)/.65)
 if 7.25<t:
  q=ease((t-7.25)/.52);stamp('love',157-22*q,218-100*q-12*sin(3*t),10+40*q);spray(135,120,(t-7.65)/.74)
 for i in range(16):
  if t>5.4:star(135+101*cos(i*2.4),341+77*sin(i*2.4),max(0,round(3*sin(t*5+i))))

def mystery(t):
 for i in range(89):
  x=(i*97-60*t)%270;y=(i*47+212*t)%268
  if 69<x<204 and abs(y-122)>5:d.line((x,y,x-2,y+8),'#75a4bb')
 oval(135,344,79,22,ink);oval(135,340,77,20,'#86aeae');oval(135,337,77,19,ivory);oval(135,338,65,13,'#c38b7a');oval(135,340,64,12,'#ffcf96')
 for i in range(9):box(103+i*8,334+i*7%12,3,2,'#914638')
 a=ease((t-.25)/.94);b=ease((t-1.2)/.9);c=ease((t-7.26)/.98)
 X=-58+198*a-74*b+12*c;Z=210-18*c
 actor(Z,308-12*abs(sin(t*9))*(8<t<9),3,'d',t,'sad' if 2<t<6.1 else 'happy' if t>7.55 else '',-1,c)
 actor(X,308,3.68,'c',t,'wow' if 1.28<t<2.5 or 5.3<t<6.3 else 'sad' if 6.3<=t<7.35 else 'happy' if t>7.35 else '',1,c,(.25<t<2.1))
 v=ease((t-.98)/.27)
 if v<1:stamp('cookie',135-23*v,304-56*v+4*sin(t*6),74-60*v,1,70*v)
 spray(121,270,(t-1.19)/.41)
 if 1.98<t<4.98:
  u=ease((t-2.33)/1.21);x=128+54*u;y=330-103*u+4*sin(t*8)
  d.line((x,y,x-45,y+41),ink,13);d.line((x,y,x-45,y+41),'#c67a38',6)
  for r,col in [(38,ink),(34,gold),(30,ink)]:d.ellipse((x-r,y-r,x+r,y+r),outline=col,width=5)
  d.arc((x-24,y-24,x+24,y+24),196,257,'white',4);star(x+25,y-24,5)
 if t>=6.24:
  v=ease((t-6.24)/.61);y=277-41*v;w=12+66*v
  for j in [-1,1]:
   bite=ease((t-8.48)/.14);lift=ease((t-8.17)/.3)-ease((t-8.6)/.35)
   stamp('cookie',111+24*v+j*(w/4+32*c),y+13*c+4*sin(t*6)-lift*(20-5*j),w*(1-.32*bite),1,j*21*c,j)
   if 8.5<t<8.93:
    for i in range(6):box(135+j*51+sin(i*7)*22,229+cos(i*5)*10+(t-8.5)**2*360,4,4,gold)
  spray(135,235,(t-7.45)/.48)
  if t>8.4:
   stamp('love',135,184-37*ease((t-8.4)/.42),35+3*sin(t*6));spray(135,152,(t-8.55)/.65)
def frame(ru,f):
 global canvas,d,pic
 t=f/60;canvas=setting(ru).copy();d=ImageDraw.Draw(canvas)
 (mystery if ru else flowers)(t)
 if t>=9.65:
  canvas=Image.blend(canvas,Image.new('RGB',canvas.size,ink),.68*ease((t-9.65)/.32))
  d=ImageDraw.Draw(canvas)
  for i in range(14):star(135+117*cos(2.4*i),233+179*sin(2.4*i),round(3+sin(i+6*t)),gold)
  stamp('cookie' if ru else 'rose',135,111,52,1,13*sin(t*4))
 pic=canvas.resize((540,960),0)
 if t>=9.65:
  title('Phaze',185,112,ivory);title('Client',236,112,gold if ru else mint)
  title('Скачать на Modrinth' if ru else 'Get it on Modrinth',317,36,ink,gold if ru else mint)
 elif ru:
  title('P   P H A Z E   C L I E N T',29,17)
  if t<1.4:title('Последняя…',82,62,gold)
  elif t<4.08:
   title('КТО ВЗЯЛ',71,67);title('ПЕЧЕНЬЕ?',105,70,gold)
   if t>3.12:title('?',157,70,gold,x=209)
  elif t<6.35:
   title('Item Pickup Logger',72,42,mint);title('[Подобрано] Печенье x1',109,32,gold,ink)
   if t>5.32:title('Я?!',389,80,gold)
  else:title('Пополам?',84,71,gold)
 else:
  title('P   P H A Z E   C L I E N T',28,17)
  if t<1.52:title('No peeking!',82,73)
  elif t<2.9:title('Stay still…',82,70,gold)
  elif t<5.82:
   title('Item Physics',76,61);title('ON' if t>=3.35 else 'OFF',117,34,ink,mint if t>=3.35 else '#ff8d82')
  elif t<7.37:title('Okay, look!',76,68,gold)
  else:title('For me?!',65,67)
 return pic

def score(ru,path):
 sr=48000;mix=np.zeros((sr*12,2));rng=np.random.default_rng(26)
 def hit(at,f,length,vol,slide=0,pan=0,noise=0):
  i=int(at*sr);buf=mix[i:i+int(sr*length)];t=np.arange(len(buf))/sr
  p=2*pi*t*(f+.5*slide*t/length);env=np.minimum(t*440,1)*np.exp(-5*t/length)
  sig=(np.sin(p)+.25*np.sin(2.01*p)+.13*np.sin(3*p)+noise*rng.normal(size=len(t)))*env*vol
  buf+=sig[:,None]*[1-pan,1+pan]
 def note(at,n,d,v,pan=0):hit(at,440*2**((n-69)/12),d,v,0,pan)
 chords=([[45,60,64,71],[41,57,60,64],[40,56,59,62],[43,55,59,65],[41,57,60,64],[48,55,64,67]] if ru else [[50,57,66,69],[47,59,62,66],[43,59,62,69],[45,61,64,69],[43,59,62,66],[50,57,66,69]])
 for bar,ch in enumerate(chords):
  for i in range(8):
   at=bar*2+i*.25
   if ru and 5.1<at<6.4:continue
   if not i%4:note(at,ch[0],.89,.19)
   if ru and bar<3:
    if i in [0,3,4,6,7]:note(at+.028*(i%2),ch[[1,1,1,2,3,1,2,1][i]],.32,.145,.18)
   else:note(at,ch[[1,2,3,2,1,3,2,3][i]],.69,.09,.25*(-1)**i)
   if i%2:hit(at,110,.068,.021,noise=1.6)
   if i==2 or i==6:note(at,ch[3]+12,.88,.064,-.2)
 if ru:
  for t in [.42,.65,.87,1.49,1.71,1.93]:hit(t,154,.11,.16,-92,noise=.22)
  for t,f,l,s in [(1.15,540,.26,1210),(2,290,.33,820),(3.15,780,.25,340),(4.08,1080,.34,0),(5.32,425,.52,-380),(6.32,411,.39,540)]:hit(t,f,l,.22,s)
  for t in [7.45,8.49,8.55,8.62]:hit(t,254,.103,.15,-180,noise=1.28)
 else:
  for t in [1.49,1.72,1.95]:hit(t,560,.2,.11,-290)
  hit(3.35,920,.123,.23,-420,noise=.45)
  for i in range(7):hit(3.46+.056*i,532-43*i,.138,.128,-130,i/10-.32)
  hit(4.13,351,.74,.16,1100);hit(4.85,1030,.58,.122,-910);hit(5.38,135,.19,.25,-90,noise=.28)
  for t in [5.68,5.94,6.22,7.29,7.85]:hit(t,260,.16,.135,-110)
 for start in ([8.52,9.68] if ru else [5.38,7.6,9.68]):
  for i,n in enumerate([74,78,81,86]):note(start+i*.083,n-(2 if ru else 0),.73,.135,.12*i-.21)
 mix[7200:]+=mix[:-7200,::-1]*.18;mix[-12000:]*=np.linspace(1,0,12000)[:,None]
 with wave.open(str(path),'wb') as w:
  w.setparams((2,2,sr,0,'NONE',''));w.writeframes((np.tanh(mix*1.7)*30500).astype('<i2').tobytes())

def render(lang):
 ru=lang=='RU';wav=root/(lang+'.wav');score(ru,wav)
 target=out/(lang+'02.mp4')
 cmd='ffmpeg -loglevel error -y -filter_threads 2 -f rawvideo -pix_fmt rgb24 -s 540x960 -r 60 -i - -i'.split()+[str(wav)]+'-vf scale=1080:1920:flags=lanczos:out_color_matrix=bt709 -colorspace bt709 -pix_fmt yuv420p -c:v libx264 -preset veryfast -threads 2 -crf 15 -c:a aac -b:a 192k -movflags +faststart'.split()+[str(target)]
 with sp.Popen(cmd,stdin=sp.PIPE) as p:
  for i in range(720):p.stdin.write(frame(ru,i).tobytes())
  p.stdin.close()
  if p.wait():raise RuntimeError(target)
 wav.unlink()
 sp.run(['ffmpeg','-loglevel','error','-y','-threads','2','-filter_threads','2','-i',str(target),'-vf',r'select=eq(n\,50)+eq(n\,196)+eq(n\,275)+eq(n\,338)+eq(n\,501)+eq(n\,655),scale=225:400,tile=6x1','-frames:v','1',str(root/(lang+'.png'))],check=True)
if __name__=='__main__':
 for lang in sys.argv[1:] or ['EN','RU']:render(lang)

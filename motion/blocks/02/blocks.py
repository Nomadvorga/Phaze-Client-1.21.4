"""py blocks.py [proof | EN | RU]  Pillow, numpy, ffmpeg"""
import math,random,sys,wave,subprocess
from pathlib import Path
from functools import lru_cache
from math import sin,cos,pi
from PIL import Image,ImageDraw,ImageFont,ImageColor
import numpy as np
root=Path(__file__).resolve().parent
out=root.parents[1]/'out/blocks';out.mkdir(exist_ok=True,parents=True)
black='#15132a';white='#fff6dd';gold='#ffce56';cyan='#51ffdb'
def sat(x):return min(1,max(0,x))
def E(x):return sat(x)**2*(3-2*sat(x))
def box(x,y,w,h,c):
 if w>0 and h>0:d.rectangle((round(x),round(y),round(x)+round(w)-1,round(y)+round(h)-1),c)
def poly(points,c):d.polygon([(round(x),round(y)) for x,y in points],c)
def paste(tile,x,y):im.paste(tile,(round(x),round(y)),tile)
def glow(x,y,r,col):
 tile=halo(r,col);paste(tile,x-r,y-r)
@lru_cache(None)
def halo(r,col):
 a=Image.new('RGBA',(2*r,2*r),col);yy,xx=np.ogrid[-r:r,-r:r];a.putalpha(Image.fromarray((np.clip(1-np.hypot(xx,yy)/r,0,1)**2*190).astype('uint8')));return a
def burst(x,y,u,c):
 if 0<=u<1:
  for i in range(21):
   a=i*2.4;r=(1-(1-u)**3)*(21+i%5*11);s=1+4*(1-u);box(x+r*cos(a),y+r*sin(a)+40*u*u,s,s,[white,c,gold][i%3])
tiles={'rock':'43485f 5a6078 363951 51546a','red':'8e3240 a64140 6d2940 bf5141','oak':'98502d bb7137 733733 d9974b','coal':'211839 33225a 16152b 503686','soil':'885133 b16a3e 65342e a65d38','grass':'66ae39 92ce46 419644 b4db4c','ore':'394668 4d6276 238a98 54ffec','brick':'834039 934a3a 703038 b55845','snow':'cef8ff ffffff b7eaf9 e9ffff'}
@lru_cache(None)
def tile(name,n,face):
 key='soil' if name=='grass' and face!=1 else name
 colors=[np.array(ImageColor.getrgb('#'+v)) for v in tiles[key].split()];r=random.Random(name+str(face));a=Image.new('RGB',(16,16));q=ImageDraw.Draw(a)
 def col(i):return tuple(np.minimum(255,colors[i]*[.93,1.28,.59][face]).astype(int))
 q.rectangle((0,0,15,15),col(0))
 for _ in range(54):
  x=r.randrange(16);y=r.randrange(16);q.rectangle((x,y,x+r.randint(1,6 if name=='oak' else 2),y+r.randrange(2)),col(r.choice([0,1,1,2,3])))
 if name=='oak':
  for i in range(0,16,4):q.line((0,i,16,i),col(2))
 if name=='grass' and face!=1:
  for x in range(16):q.line((x,0,x,r.randrange(3,6)),r.choice(['#56a338','#7fbc38','#397938']))
 q.line((0,15,15,15,15,0),col(2));q.line((0,0,15,0),col(1));a=a.resize((n,n),0).convert('RGBA');s=n//3
 if face==1:return a.transform((n+s,s),Image.Transform.AFFINE,(1,1,-s,0,n/s,0))
 if face==2:return a.transform((s,n+s),Image.Transform.AFFINE,(n/s,0,0,1,1,-s))
 return a
def block(x,y,n,name,side=True,top=True):
 if side:paste(tile(name,n,2),x+n,y-n//3)
 if top:paste(tile(name,n,1),x,y-n//3)
 paste(tile(name,n,0),x,y)
def sky(stops):
 for (y,a),(z,b) in zip(stops,stops[1:]):
  for i,c in enumerate(np.linspace(ImageColor.getrgb(a),ImageColor.getrgb(b),z-y)):box(0,y+i,270,1,tuple(map(int,c)))
@lru_cache(None)
def world(mode):
 global im,d
 im=Image.new('RGB',(270,480));d=ImageDraw.Draw(im);r=random.Random(55)
 if mode==0:
  sky([(0,'#110f26'),(160,'#222649'),(315,'#247c88'),(480,'#140e25')]);glow(140,270,110,'#42e5d4')
  for x in range(-20,300,16):
   box(x,0,16,r.randrange(80,211),'#1c1932');box(x,r.randrange(243,316),16,240,'#244358')
  for j in range(3):
   k=28+j*25
   for x in [135-k,135+k-12]:box(x,228-j*38,12,128,'#392840');box(x,228-j*38,3,128,'#794149')
   box(135-k-4,218-j*38,2*k+8,16,'#483046')
  for x in [-25,236]:
   for j in range(8):block(x,310-j*41,41,'rock' if j%3 else 'ore',True)
  for x in [19,219]:
   for j in range(6):block(x,296-32*j,32,'oak')
  for i in range(8):block(-9+i*36,104,36,'oak',False)
  for x in [50,210]:
   box(x,136,3,27,black);glow(x,167,63,'#ff9722');box(x-7,159,17,23,black);box(x-5,162,13,16,'#ff8b1e');box(x-3,164,9,11,'#fffaa7')
  for i in range(7):
   block(i*45-24,324,45,'rock' if i in [0,6] else 'oak',False)
   block(i*45-39,339,45,'oak',False)
   for j in range(3):block(i*45-39,384+45*j,45,'rock' if j!=1 or i!=4 else 'ore',False,False)
 elif mode==1:
  sky([(0,'#240f33'),(154,'#a22745'),(300,'#ff8a34'),(480,'#ffc948')]);glow(124,266,150,'#ffdd65')
  for j in range(2):
   for x in range(-10,300,17):box(x,r.randrange(125,262)+43*j,17,200,['#a43143','#61203f'][j])
  for x in [8,239,60]:box(x,0,9,322,'#ff631c');box(x,0,4,322,'#ffcb42')
  for i in range(9):
   for j in range(r.randrange(1,5)):block(i*35-19,j*35-19,35,'red')
  for i in range(7):block(i*44-30,328,44,'red',True)
  for i in range(6):block(i*44-45,343,44,'red',True)
 else:
  sky([(0,'#344c96'),(160,'#55c8ef'),(300,'#fff5ba'),(480,'#568449')]);box(193,109,38,38,'#fffec7');glow(211,126,83,'#fff592')
  for j in range(14):box(r.randrange(265),r.randrange(80,207),r.randrange(15,80),7,'#bdf6ff')
  for x in range(-10,286,20):box(x,r.randrange(207,275),20,139,'#478479')
  for i in range(5):
   for j in range(3):block(144+33*i,227+33*j,33,'oak',False)
  for j in range(4):
   for i in range(7-2*j):block(115+30*(i+j),199-j*30,30,'brick',False)
  box(171,254,38,72,black);box(220,248,33,33,gold);box(235,248,4,33,black);box(220,263,33,4,black)
  for i in range(8):
   block(i*40-20,326,40,'grass',False);block(i*40-33,339,40,'grass',False);block(i*40-33,379,40,'soil',False)
 return im

# Local skin coordinates are in pixels. Limbs pivot at shoulders and hips.
def player(x,y,s,t,ru,run=0,reach=0,jump=0,face=1):
 hair,trim,cloth,shade,skin,edge=('#501e39','#ffcf44','#eb4255','#96254c','#ffb074','#ba5742') if ru else ('#2e1c36','#ffad31','#0fc6bf','#15557a','#d17b49','#864032')
 y-=s*(jump+run*abs(sin(t*14))*1.2);swing=sin(t*14)*run
 def rect(a,b,w,h,c):box(x+(a if face>0 else -a-w)*s,y+b*s,w*s,h*s,c)
 def limb(a,b,angle,arm):
  def band(l,h,c,z=-2,w=4):
   poly([(x+face*s*(a+u*cos(angle)+v*sin(angle)),y+s*(b-u*sin(angle)+v*cos(angle))) for u,v in [(z,l),(z+w,l),(z+w,h),(z,h)]],c)
  band(0,12,black);band(0,11,cloth if arm else '#364466');band(0,11,shade if arm else '#282445',-2,1)
  if arm:band(4,5,trim);band(7,8,shade);band(8,11,skin);band(8,12,edge,-2,1)
  else:band(5,7,'#435674',0,2);band(9,11,hair);band(11,12,white)
 limb(5,-23,.7*swing+reach*1.45+.09,True)
 limb(2,-12,-.75*swing-.028*jump,False);limb(-2,-12,.75*swing+.035*jump,False)
 rect(-5,-24,9,12,shade);rect(-3,-24,7,11,cloth);rect(-1,-23,1,9,white);rect(-3,-23,7,3,trim);rect(-4,-15,8,2,hair);rect(0,-15,2,2,gold);rect(-4,-20,2,4,shade)
 limb(-5,-23,-.87*swing-.2+reach*.77,True)
 rect(-6,-32,10,8,hair);rect(-4,-30,8,6,skin);rect(-4,-30,1,5,edge);rect(-4,-32,8,3,hair);rect(-4,-29,2,2,hair);rect(-1,-29,2,1,hair)
 for a in [-2,2]:
  rect(a,-27,2,1,white);rect(a+1,-27,1,1,black);rect(a,-26,1,1,edge)
 rect(0,-25,2,.6,black);rect(-6,-32,10,1,shade);rect(-4,-32,8,1,trim)
 if ru:rect(-6,-31,2,3,cloth);rect(-7,-29,2,6,hair);rect(-7,-25,2,1,trim);rect(-6,-28,2,1,gold)
 else:rect(-6,-31,10,1,'#e96f21');rect(-2,-32,4,3,shade);rect(-1,-32,2,2,white);rect(-6,-28,2,2,trim)
 poly([(x+face*s*a,y+s*b) for a,b in [(-6,-32),(-4,-33),(5,-33),(4,-32)]],gold)

def pet(x,y,s,dog,t):
 def B(a,b,w,h,c):box(x+a*s,y+b*s,w*s,h*s,c)
 base='#ffb34e' if dog else '#ff8393';hi=white if dog else '#ffbdba';lo='#9d4434' if dog else '#bc455e'
 for i in [-1,1]:B(i*3-1,-4,2,4,lo);B(i*3-1,-2,2,2,hi)
 B(-5,-9,10,6,base);B(-5,-6,10,2,'#ea3346' if dog else lo);B(0,-6,2,2,gold)
 B(-5,-14,10,8,lo);B(-4,-14,9,8,base);B(-4,-14,9,1,hi)
 for i in [-1,1]:
  B(i*4-1,-16,2,4,lo);B(i*3-1,-11,2,2,black);B(i*3-1,-11,1,1,white)
 B(-2,-9,5,3,hi);B(-1,-8,1,1,lo);B(1,-8,1,1,lo)
 if dog:B(-1,-9,3,1,black);B(0,-7,1,2,'#ff5071');B(5,-8+sin(22*t)*2,3,2,white)

def rail(x,y,w=45):
 for i in range(3):box(x+i*w/3,y-12,8,20,'#50272a');box(x+i*w/3,y-12,6,17,'#e39044')
 for j in [-10,2]:box(x,y+j,w,6,black);box(x,y+j,w,4,'#8194b1');box(x,y+j,w,2,'#e5f5ff')
def cart(x,y,t):
 pet(x+4,y-26-3*abs(sin(t*6)),3.25,False,t)
 for a in [-24,15]:box(x+a,y-9,12,12,black);box(x+a+3,y-6,6,6,'#7886a6')
 box(x-35,y-37,70,30,black);box(x-32,y-34,64,24,'#778ca3');box(x-31,y-32,12,21,'#445276');box(x-37,y-38,74,7,'#ccddec');box(x-11,y-25,25,9,'#596781');box(x-5,y-23,12,5,'#fdb237')
def loot(x,y,key,w,angle=0,tilt=1):
 if w<2:return
 a=Image.new('RGBA',(16,16));q=ImageDraw.Draw(a)
 def R(x,y,w,h,c):q.rectangle((x,y,x+w-1,y+h-1),c)
 if key=='rail':
  for i in [1,6,11]:R(i,0,4,16,'#592831');R(i,1,3,14,'#f9a641')
  for i in [2,10]:R(0,i,16,4,black);R(0,i,16,3,'#8395aa');R(0,i,16,2,white)
 elif key=='torch':R(6,3,4,13,black);R(7,3,2,12,'#b05531');R(5,1,6,6,'#ff621d');R(6,0,4,5,gold);R(7,1,2,4,white)
 elif key=='coal':
  a=tile('coal',16,0).copy();q=ImageDraw.Draw(a);q.line((0,15,0,0,15,0),'#ba86ff');q.line((1,15,15,15,15,1),'#7131be');R(3,3,3,2,'#9050e2');R(7,2,2,1,white)
 elif key=='wood':a=tile('oak',16,0)
 else:
  c=[gold,cyan,'#ff7362'][int(key)];R(1,4,14,8,black);R(3,2,10,12,black);R(2,5,12,6,c);R(4,3,8,10,c);R(4,4,4,2,white);R(3,6,2,2,white);R(10,9,3,2,'#84454d')
 a=a.resize((round(w),max(1,round(w*tilt))),0).rotate(angle,expand=True);paste(a,x-a.width/2,y-a.height/2)

def heart(x,y,s):
 for i,w in enumerate([2,7,7,5,3,1]):
  if i==0:box(x-3.5*s,y,2*s,s,'#ff4960');box(x+1.5*s,y,2*s,s,'#ff4960')
  else:box(x-w*s/2,y+i*s,w*s,s,'#ff354f')
 box(x-2*s,y+s,s,s,white)
def hud(t,ru):
 for i in range(9):
  x=18+26*i;box(x,406,26,26,black);box(x+1,407,24,24,'#6b6376');box(x+2,408,22,21,'#302c41')
  if i==4:
   d.rectangle((x-1,405,x+26,432),outline=white,width=3)
  k=['wood','torch','1',None,('coal' if ru else 'rail') if (3.3<t<5.35 if ru else 5.48<t<6.37) else None,None,'0',None,'2'][i]
  if k:loot(x+13,419,k,17)
 for i in range(9):
  if i<(3 if ru and t<7.56 else 9):heart(24+i*12,388,1.6)
  else:box(20+i*12,389,8,7,'#55233c')
  box(149+i*12,389,8,7,'#702f32');box(151+i*12,388,6,6,'#ffa249')
 box(18,399,234,5,black);box(19,400,149,3,'#a8f452')

def mine(t):
 for i in range(40):box((i*79+t*5)%270,140+(i*37-12*t)%164,1,2,'#ffdd8b')
 # Pig brakes at the missing track. A crate of supplies tumbles down.
 for i in range(8):
  if i!=3 or t>=6.37:rail(-22+i*45,320)
 if t<6.37:d.rectangle((114,309,156,327),outline=gold if t%0.4<.2 else '#ff6741',width=2)
 run=E((t-6.8)/1.15);chase=E((t-7.55)/1.6)
 x=211-46*E((t-3.9)/1.45)+38*E((t-5.7)/.75)-159*E((t-6.73)/.91)+73*chase
 j=sin(pi*sat((t-6.76)/.86));reach=E((t-4.6)/.49)-E((t-6.4)/.32)+.88*chase
 player(x,319,5,t,False,(3.9<t<5.45 or 5.7<t<6.45 or t>6.75),reach,11*j,1 if t>7.45 else -1)
 cx=-36+109*E(t/.86)+142*run
 cart(cx,313+sin(t*36)*run*1.7,t)
 if t>7.76:
  for i in range(5):box(150-i*10,262+i*9,21-2*i,2,white)
 burst(114,313,(t-.77)/.58,gold)
 settle=E((t-3.49)/.55);pickup=E((t-5.02)/.46)
 for i,(a,b,k) in enumerate([(38,361,'0'),(78,359,'wood'),(181,361,'1'),(232,367,'torch'),(137,367,'rail')]):
  p=sat((t-.76-i*.066)/.91);q=pickup if i==4 else E((t-5.6)/.56)
  if not p or q==1:continue
  y=128+p*(b-128)-42*sin(pi*p)-(1-settle)*p*(39+8*sin(t*5+i));xx=135+(a-135)*p
  if i==4 and 4.1<t<5.43:glow(xx,y,42,'#ffbd30')
  w=35*(settle+(1-settle)*(.19+.81*abs(cos(t*5+i))))
  loot(xx+(x-xx)*q,y+(238-y)*q,k,w*(1-q),360*p+(1-settle)*15*sin(t*6+i),35*(1-.46*settle)/w)
 if 5.48<t<6.37:
  a=sat((t-5.9)/.47);loot(x-61+(196-x)*a,222+97*a-48*sin(pi*a),'rail',41,-180*a,1-.6*a)
 burst(146,266,(t-5.37)/.52,cyan);burst(135,318,(t-6.37)/.52,gold)
 if t>8.33:heart(217,192+5*sin(7*t),4)

def portal(t):
 if t>=7.55:
  a=E((t-7.55)/1.03);j=abs(sin((t-8.21)*6));x=-24+118*a
  player(x,331,5.6,t,True,1-a,E((t-8.08)/.58),j*2*a)
  pet(227-71*a,330-36*j*a,4.8,True,t)
  if t>8.43:heart(134,187+6*sin(t*6),5);burst(134,194,(t-8.43)/.65,gold)
  return
 for i in range(62):box((i*71+t*7)%270,(i*59-t*63)%383,2,3,'#ffbd4c')
 for i in range(10):
  y=376+sin(i*5+t*6)*4;box(i*29,y,30,105,'#fd551c');box(i*29,y,30,4,'#ffec5c')
 for i in range(155):box((i*79+t*12)%270,383+(i*29)%97,6+i%13,2+i%4,['#ff8b25','#ffca38','#e5321c'][i%3])
 for i in range(4):
  for j in reversed(range(5)):
   if i in (1,2) and j in (1,2,3):continue
   if i==0 and j==2 and t<5.35:
    d.rectangle((119,209,155,244),outline=gold if t%1<.6 else '#ffa974',width=2);continue
   block(118+i*36,137+j*36,36,'coal',i in [0,3],j==0 or j==4)
 if t>=5.88:
  glow(190,226,111,'#b41dff');box(154,173,72,108,'#7d1edc')
  for i in range(62):box(154+(i*17)%65,173+(i*41-t*26)%102,7,6,['#c941ff','#9230ff','#5c15bd'][i%3])
  for i in range(4):d.rectangle((154+i*6,173+9*i,225-6*i,280-9*i),outline=['#ed93ff','#b94fff','#902afa'][int(t*10+i)%3],width=2)
 u=E((t-1.31)/1.96);v=E((t-4.4)/.84);go=E((t-6.2)/1.11);x=86-57*u+48*v+115*go
 j=sin(pi*sat((t-2.13)/1.03))*10+sin(pi*sat((t-6.17)/1.24))*6+8*go
 if t<7.34:player(x,327,4.7-go*1.25,t,True,1.35<t<3.25 or 4.4<t<5.24 or 6.14<t<7.33,E((t-4.59)/.52)-E((t-5.98)/.29),j,-1 if t<3.24 else 1)
 if t<3.3:
  v=E((t-2.98)/.32);xx=139-107*E((t-1.24)/1.5);yy=320-82*sin(pi*sat((t-1.24)/1.5))-68*v
  glow(xx,yy,43,'#ffa836');loot(xx,yy,'coal',34*(1-v),t*124)
 if 4.52<t<5.35:loot(x+49,232,'coal',32)
 if 5.5<t<6.1:loot(x+57,232,'torch',25,-25)
 burst(40,272,(t-3.25)/.53,cyan);burst(135,228,(t-5.35)/.48,'#ae56ff');burst(176,232,(t-5.88)/.73,'#d478ff')

@lru_cache(None)
def letters(text,size,c,pill):
 font=ImageFont.truetype('C:/Windows/Fonts/ariblk.ttf',size);l,y,w,h=font.getbbox(text);pad=21 if pill else 12
 a=Image.new('RGBA',(w+pad*2,h-y+pad*2+5));q=ImageDraw.Draw(a)
 if pill:q.rounded_rectangle((0,0,a.width-1,a.height-1),10,pill,black,4)
 else:q.text((pad,pad-y+5),text,black,font,stroke_width=size//14)
 q.text((pad,pad-y),text,c,font,stroke_width=0 if pill else max(2,size//16),stroke_fill=black)
 if a.width>498:a=a.resize((498,round(a.height*498/a.width)),1)
 return a
def title(txt,y,size,c=white,pill=None):
 a=letters(txt,size,c,pill);paste(a,270-a.width/2,2*y-a.height/2)
def frame(ru,f):
 global im,d
 t=f/60;base=world((2 if t>=7.55 else 1) if ru else 0);im=base.copy();d=ImageDraw.Draw(im)
 (portal if ru else mine)(t)
 zoom=(E((t-3.32)/.68)-E((t-4.56)/.92))*.45 if not ru else (E((t-7.59)/1.28)-E((t-9.25)/.56))*.34
 if zoom>0:
  im=im.crop((round(58*zoom),round(164*zoom),270-round(58*zoom),480-round(42*zoom))).resize((270,480),0);d=ImageDraw.Draw(im)
 hud(t,ru)
 if ru and 7.15<t<7.94:im=Image.blend(im,Image.new('RGB',im.size,'#f2bcff'),1-abs(t-7.55)/.41)
 if t>=9.66:
  im=Image.blend(im,Image.new('RGB',im.size,black),.78*E((t-9.66)/.25));d=ImageDraw.Draw(im)
  glow(135,115,94,'#9944ff' if ru else '#20bfae');loot(135,114,'coal' if ru else 'rail',57,10*sin(t*4))
  for i in range(32):box((i*57)%270,(i*97-31*t)%480,2,2,[gold,cyan,white][i%3])
 im=im.resize((540,960),0)
 if t>=9.66:
  title('Phaze',183,117);title('Client',234,111,gold if ru else cyan);title('Скачать на Modrinth' if ru else 'Get it on Modrinth',316,37,black,gold if ru else cyan)
 else:
  title('P   P H A Z E   C L I E N T',25,18)
  if ru:
   if t<1.78:title('Домой бы…',73,66)
   elif t<3.3:title('Стой!',73,83,gold)
   elif t<5.52:title('Item Pickup Logger',58,44,cyan);title('[Подобрано] Обсидиан x1',96,32,gold,black)
   elif t<7.46:title('Успела!',76,75,gold)
   elif t>7.66:title('Я дома!',72,80)
  else:
   if t<1.34:title('BRAKE!',71,87,gold)
   elif t<3.03:title('Where’s the rail?',72,58)
   elif t<5.59:title('Item Physics',65,65,cyan);title('ON' if t>3.49 else 'OFF',105,29,black,cyan if t>3.49 else gold)
   elif t<7.08:title('Got it!',71,76,gold)
   else:title('Wait for me!',75,70)
 return im

def audio(ru,wav):
 rate=48000;buf=np.zeros((12*rate,2));rng=np.random.default_rng(22)
 def sound(at,hz,dur,vol,slide=0,noise=0,pan=0):
  p=int(rate*at);dst=buf[p:p+int(dur*rate)];z=np.arange(len(dst))/rate
  phase=2*pi*(hz+slide*z/(2*dur))*z
  sig=np.sin(phase)+.21*np.sin(phase*3)+.12*np.sin(phase*5)+rng.normal(size=len(z))*noise
  dst+=((vol*np.minimum(1,z*550)*np.exp(-4.6*z/dur)*sig)[:,None])*[1-pan,1+pan]
 def pluck(t,m,l,v,p=0):sound(t,440*2**((m-69)/12),l,v,pan=p)
 step=.2 if ru else .1875
 chords=([45,41,38,40,45,48,43,48] if ru else [40,43,45,47,48,45,43,43])
 for b,n in enumerate(chords):
  notes=[0,3 if n in [38,45] or n==40 and not ru else 4,7,12,14]
  for i in range(8):
   t=(b*8+i)*step
   if t>=11.73 or (ru and 7<t<7.65):continue
   if i in [0,4]:pluck(t,n,step*4,.16);sound(t,118,.21,.15,-100)
   if i in [2,6]:sound(t,195,.14,.057,-93,1.35)
   if i%2:sound(t,511,.065,.021,noise=1.9)
   seq=[0,1,2,3,1,2,4,3] if ru else [3,2,0,1,2,4,3,1]
   pluck(t,n+12+notes[seq[i]],.51,.079,.22*cos(i*2))
   if i in [0,3,6] and b>=4:pluck(t,n+24+notes[seq[7-i]],.62,.073,-.2)
 if ru:
  for i in range(66):sound(i*.11,85+i%7*9,.18,.028,70,1.4)
  sound(1.24,236,.66,.18,690);sound(2.72,141,.24,.18,-112,.7)
  sound(3.23,583,.29,.19,440);sound(3.35,1143,.43,.15)
  sound(5.35,134,.28,.3,-80,.62);sound(5.87,227,.21,.16,354,1)
  for i in range(8):sound(5.94+i*.157,128+i*27,.92,.12,310,pan=.38*sin(i))
  sound(7.26,192,1,.14,1150,.3)
  for a in [8.3,8.63]:sound(a,538,.26,.16,-340,.17)
 else:
  for t in [0,.12,.24,.36,.48,.6,.73]+[6.79+.116*i for i in range(21)]:sound(t,133,.097,.15,-88,.39,pan=.39*sin(t*5))
  sound(.71,1340,.52,.12,-934,.3)
  for i in range(5):sound(1.66+.066*i,350+i*113,.25,.11,-175,.34)
  sound(3.49,893,.12,.2,-565)
  for i in range(5):sound(3.93+i*.028,135+i*80,.21,.11,-43,.29)
  sound(5.32,540,.33,.18,648);sound(6.37,224,.31,.23,-166,.4);sound(6.76,309,.47,.18,420)
  for t in [8.29,8.52]:sound(t,788,.26,.166,460)
 for t in [8.46,9.68]:
  for i,m in enumerate([67,71,74,79]):pluck(t+.088*i,m+(5 if ru else 0),.82,.122)
 buf[5210:]+=.16*buf[:-5210,::-1];buf[-8200:]*=np.linspace(1,0,8200)[:,None]
 with wave.open(str(wav),'wb') as w:
  w.setparams((2,2,rate,0,'NONE',''));w.writeframes((np.tanh(1.88*buf)*30300).astype('<i2').tobytes())

def render(lang):
 ru=lang=='RU';wav=root/(lang+'.wav');audio(ru,wav);file=out/(lang+'02.mp4')
 cmd='ffmpeg -loglevel error -y -filter_threads 2 -f rawvideo -pix_fmt rgb24 -s 540x960 -r 60 -i - -i'.split()+[str(wav)]+'-vf scale=1080:1920:flags=lanczos:out_color_matrix=bt709 -colorspace bt709 -pix_fmt yuv420p -c:v libx264 -preset veryfast -threads 2 -crf 15 -c:a aac -b:a 192k -movflags +faststart'.split()+[str(file)]
 with subprocess.Popen(cmd,stdin=subprocess.PIPE) as p:
  for f in range(720):p.stdin.write(frame(ru,f).tobytes())
  p.stdin.close()
  if p.wait():raise RuntimeError(file)
 wav.unlink()
 subprocess.run(['ffmpeg','-y','-loglevel','error','-threads','2','-filter_threads','2','-i',str(file),'-vf',r'select=eq(n\,51)+eq(n\,133)+eq(n\,253)+eq(n\,357)+eq(n\,419)+eq(n\,532)+eq(n\,658),scale=216:384,tile=7x1','-frames:v','1',str(root/(lang+'.png'))],check=True)
if __name__=='__main__':
 for lang in sys.argv[1:] or ['EN','RU']:render(lang)

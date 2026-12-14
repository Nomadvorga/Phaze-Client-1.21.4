from PIL import Image, ImageDraw, ImageColor
import random, math, numpy as np
from pathlib import Path
P=Path(__file__).parent/'assets';P.mkdir(exist_ok=True)
random.seed(490)
r=random.randint
pick=random.choice
Y,X=np.mgrid[:540,:400]
def start():
 global a,d
 a=Image.new('RGBA',(400,540));d=ImageDraw.Draw(a)
def box(x,y,w,h,c):d.rectangle((x,y,x+w-1,y+h-1),c)
def poly(p,c):d.polygon(p,c)
def grad(stops):
 for y in range(540):
  box(0,y,400,1,tuple(int(np.interp(y,list(stops),v)) for v in zip(*map(ImageColor.getrgb,stops.values()))))
def glow(x,y,w,h,c,k=1):
 b=Image.new('RGBA',a.size,c);b.putalpha(Image.fromarray(np.uint8(np.clip(255*k*np.exp(-((X-x)/w)**2-((Y-y)/h)**2),0,255))));a.alpha_composite(b)
def save(name):a.save(P/(name+'.png'))
def pine(x,y,h,c):
 w=max(1,h//37);box(x-w,y-h,w*2,h,c)
 for i in range(2,16):
  b=y-h+h*i//19;u=int(h*(.025+i*.007));v=h//9
  poly([(x,b-v),(x-u,b),(x,b-v//4),(x+u,b)],c)
  for j in range(u):
   z=r(-u,u);box(x+z,b-int((u-abs(z))*.38),r(1,4),r(1,max(2,u//4)),c)
start();grad({0:'#091031',145:'#195170',255:'#83d7c5',313:'#fcd59c',314:'#50a2ab',470:'#071832'})
for i in range(250):box(r(0,400),r(20,217),1,1,pick(['#8dbdbd','#55919e','#effae5']))
glow(215,216,88,83,'#baffeb',.65);d.ellipse((180,181,250,251),'#fffbd6')
for i in range(38):box(r(90,265),r(214,246),r(5,68),r(1,2),'#a5e3cc')
for j in range(2):
 for x in range(0,400,3):
  h=int(260+18*j+12*math.sin(x*.043+j)-abs(x-200)*.25+r(-2,2));box(x,h,3,314-h,['#589da2','#337683'][j])
for i in range(1300):
 y=r(314,458);x=r(0,399);box(x,y,r(2,16),1,pick(['#a3eed1','#ffeac3']) if abs(x-210)<r(1,37) else pick(['#398091','#25556c','#58a4ac']))
save('lake');start()
for i in range(100):
 x=r(0,400);pine(x,313,r(12,28)+abs(x-215)//3,'#205666')
for i in range(60):box(r(0,390),r(311,319),r(4,18),1,'#173d52')
save('ridge');start()
for s in [-1,1]:
 for i in range(22):
  u=r(63,202);x=211+s*u;y=317+u//6;pine(x,y,r(46,93)+int((u-63)*.86),'#102e47');box(x-15,y-8,37,10,'#102e47')
for x in (159,176):box(x,269,4,58,'#12253d')
for j in (280,299):
 for v in (0,1):d.line((161+16*v,j,177-16*v,j+20),'#173149',2)
box(150,272,39,5,'#121e36');box(155,256,28,16,'#431f37');box(157,258,24,11,'#ffbd54')
for x in (162,171,178):box(x,257,2,13,'#7d3932')
poly([(148,256),(169,242),(190,256)],'#111e34');box(167,232,2,14,'#161c33');box(169,233,10,5,'#e36f42');glow(168,263,21,14,'#ff992d',.65)
save('tower');start()
for x,y in [(120,286),(289,247),(202,306),(345,307),(30,229)]:glow(x,y,103,14,'#b8faea',.86)
save('mist');start()
for x,y in [(87,397),(326,385),(53,443),(364,418)]:pine(x,y,r(325,443),'#070f21')
for x in range(0,400,5):
 y=int(448-abs(x-195)*.61+10*math.sin(x*.069));box(x,y,5,540-y,'#070f21');box(x,y,5,r(1,4),'#24505b')
 for _ in range(4):
  h=r(4,18);d.line((x,y,x+r(-7,7),y-h),'#0a1c2c')
  if r(0,3)==0:box(x,y-h,3,3,'#fa9b53')
save('shore')
start();grad({0:'#090920',145:'#333057',243:'#ffad50',300:'#d6552c',380:'#321537',540:'#090921'})
for j,c in enumerate(['#af4340','#682e41','#421e39']):
 for x in range(0,400,8):
  y=r(238,265)+j*21;box(x,y,8,540-y,c);box(x,0,8,r(95,159)-j*15,c)
glow(210,257,95,60,'#ffc653',.8)
for x in range(30,400,42):
 box(x,265,6,120,'#311834');d.line((x,304,x+41,265),'#411934',4);d.line((x,265,x+41,304),'#411934',4);box(x,252,3,14,'#4d2235')
box(0,264,400,7,'#331831');box(0,263,400,2,'#ffbb56');box(0,255,400,2,'#672938');save('mine')
def block(x,y,w,h,ore=False):
 t,l,b=pick([('#826490','#47385f','#282342'),('#766994','#443f69','#21203f'),('#95708b','#564062','#352344')]);v=w//3
 poly([(x,y),(x+v,y-v//2),(x+w+v,y-v//2),(x+w,y)],t);box(x,y,w,h,l);poly([(x+w,y),(x+w+v,y-v//2),(x+w+v,y-v//2+h),(x+w,y+h)],b);box(x,y,w,2,'#a5869f')
 for i in range(w*h//75):box(x+r(0,w-5),y+r(2,h-5),r(2,6),r(2,5),pick([t,b,l,l]))
 if ore:
  for i,j in [(1,2),(2,1),(5,2),(4,4),(3,5),(1,6),(6,6)]:
   q=w//8;xx=x+i*q;yy=y+j*q;box(xx,yy,q,q,'#16aab7');box(xx,yy,q,q-2,'#53ffff');box(xx,yy,3,3,'#ffffff')
  glow(x+w//2,y+w//2,w*.7,w*.7,'#27ffff',.21)
start()
for x in range(0,400,25):
 u=abs(x-185);h=r(85,141)+u//3
 box(x,0,27,h,'#231c3b');box(x,h,8,r(5,42),'#231c3b')
 if u>72:
  for y in range(335,245-(u-72)*2,-29):block(x,y,27,31)
for x in [99,275,282,303,115]:
 y=r(167,224);box(x,y,4,340-y,'#ff8629');box(x,y,2,340-y,'#ffed77');glow(x,y+72,12,92,'#ff791d',.6)
for j in range(4):
 for x in range(-20,410,40):block(x,336+j*37,40,42)
save('walls');start()
for x,y in [(73,322),(284,303),(236,348),(95,377),(166,367),(141,314),(210,287)]:block(x,y,61,61,x in [141,210])
for x in range(0,400,47):
 for y in range(511,426-abs(x-180)//2,-44):block(x,y,48,48)
save('ore');start()
for x in range(0,400,18):
 h=130+abs(x-200)//2+r(-17,29);box(x,0,18,h,'#0f0c24');box(x,h,5,r(8,29),'#0f0c24');box(x,479-abs(x-200)//2+r(-25,21),20,240,'#0f0c24')
for x in [47,70,324,339]:
 box(x,0,16,540,'#100c23');box(x+14,0,3,540,'#352139')
save('rim')

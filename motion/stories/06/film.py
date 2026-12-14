# /// script
# dependencies = ["pillow", "numpy"]
# ///
"""uv run film.py [EN|RU]  (no argument renders both)"""
from PIL import Image,ImageDraw,ImageFont,ImageEnhance,ImageOps
from math import pi,sin,cos
from pathlib import Path
from functools import lru_cache
import numpy as np,random,colorsys,wave,subprocess,sys
here=Path(__file__).resolve().parent
out=here.parents[1]/'out'/'stories'
out.mkdir(parents=True,exist_ok=True)
ink='#201333';cream='#fff6da';gold='#ffdc61';mint='#58ffdf';pink='#ff649e'
def ease(x):
    x=max(0,min(1,x));return x*x*(3-2*x)
def mix(a,b,q):return tuple(round(i+(j-i)*q) for i,j in zip(a,b))
def sky(cols):
    im=Image.new('RGB',(270,480));d=ImageDraw.Draw(im)
    for (y,a),(z,b) in zip(cols,cols[1:]):
        for j in range(y,z):d.line((0,j,269,j),mix(bytes.fromhex(a),bytes.fromhex(b),(j-y)/(z-y)))
    return im
def star(d,x,y,r,c=cream):
    if r>0:d.polygon([(x,y-r),(x+1,y-1),(x+r,y),(x+1,y+1),(x,y+r),(x-1,y+1),(x-r,y),(x-1,y-1)],c)
def box(d,x,y,s=1):
    def paint(a,b,w,h,c):d.rectangle((round(x+a*s),round(y+b*s),round(x+(a+w)*s)-1,round(y+(b+h)*s)-1),c)
    return paint
def stamp(d,x,y,s,rows,colors):
    p=box(d,x,y,s)
    for j,row in enumerate(rows.split('/')):
        for i,k in enumerate(row):
            if k!='.':p(i,j,1,1,colors[int(k)])
def heart(d,x,y,s):stamp(d,x-4.5*s,y,s,'.000.000./012101110/011111110/011111110/.0111110./..01110../...010.../....0....',[ink,'#ff496e',cream])
@lru_cache(None)
def label(txt,n,c,w,style):
    while True:
        f=ImageFont.truetype('ariblk.ttf',n*2);a,b,r,h=f.getbbox(txt)
        if r-a<w*2:break
        n-=1
    im=Image.new('RGBA',(r-a+44,h-b+44));d=ImageDraw.Draw(im)
    if style:
        d.rounded_rectangle((1,6,im.width-2,im.height-1),22,ink)
        d.rounded_rectangle((1,1,im.width-2,im.height-7),22,style,ink,4)
    else:d.text((22-a,27-b),txt,ink,font=f,stroke_width=max(2,n//5),stroke_fill=ink)
    d.text((22-a,20-b),txt,c,font=f,stroke_width=0 if style else max(2,n//6),stroke_fill=ink)
    return im
def text(im,y,txt,n=24,c=cream,w=234,angle=0,style=None,x=135):
    a=label(txt,n,c,w,style)
    if angle:a=a.rotate(angle,Image.Resampling.BICUBIC,expand=True)
    im.paste(a,(round(x*2-a.width/2),round(y*2-a.height/2)),a)
def finish(im,t,ru):
    im=im.resize((540,960),0)
    if t<9.7:text(im,32,'P   PHAZE CLIENT',10,cream)
    else:
        text(im,52,'P',30,cream,style=ink)
        text(im,103,'Phaze Client',35,cream,angle=0 if ru else 3)
        text(im,148,'Скачать на Modrinth' if ru else 'Get it on Modrinth',17,ink,style=gold if ru else mint)
    return im

def runway():
    im=sky([(0,'170d39'),(145,'632181'),(228,'ea5797'),(260,'3e155a'),(480,'120b2f')]);d=ImageDraw.Draw(im);r=random.Random(45)
    for x in range(0,270,9):
        h=r.randrange(140,220);d.rectangle((x,h,x+7,246),'#481858')
        for j in range(h+4,242,7):d.rectangle((x+2,j,x+5,j+2),r.choice(['#a82f85','#672681','#ff99ab']))
    for x in range(0,270,12):
        y=242+r.randint(-5,6);p=box(d,x,y);p(-6,-7,13,25,ink);p(-5,-9,3,3,ink);p(3,-9,3,3,ink);p(-3,-4,2,2,gold);p(3,-4,2,2,mint)
    for s in [-1,1]:
        for k,c in [(60,ink),(54,pink),(49,'#40185e'),(44,'#ae4183')]:
            d.polygon([(135,231),(135+s*k,231),(135+s*(k+175),480),(135,480)],c)
    for y in range(232,481):
        w=44+(y-231)*.7;d.line((135-w,y,135+w,y),mix((248,109,158),(46,14,72),(y-232)/248))
    for y in [236,246,261,283,314,357,415]:
        w=44+(y-231)*.7;d.line((135-w,y,135+w,y),'#ff92ac')
        for s in [-1,1]:d.ellipse((132+s*(w+8),y-2,138+s*(w+8),y+2),cream)
    for i in range(100):star(d,r.randrange(270),r.randrange(225),r.choice([1,1,2,3]),'#fdacd9')
    return im
stage=runway()
def helmet(d,x,y,s,t,q):
    p=box(d,x,y,s);p(-8,-6,16,7,ink);p(-7,-7,14,2,ink);p(-8,0,3,5,ink);p(5,0,3,5,ink)
    for j in range(-6,4):
        for i in range(-7,7):
            if (j>=0 and -5<=i<5) or (j==-6 and abs(i+.5)>6):continue
            u=(i-j*.65+t*10)%10;v=.64 if j==-1 or i>4 or j>0 else .93
            if j==-6 or i==-7 or u<1.6:v=1
            sat=.19 if u<1.6 or j==-6 else .74
            def hue(h):return [255*a for a in colorsys.hsv_to_rgb(h%1,sat,v)]
            p(i,j,1,1,mix(hue(.755),hue(t*.32+i*.052-j*.025),q))
    p(-5,-5,3,1,cream);p(-6,-4,1,1,cream)
    if q:star(d,x+5*s,y-4*s,round(s*(1+sin(t*11))),cream)
def model(d,x,y,s,t,bunny,q,hat,happy):
    a,b=('#f4edff','#a797db') if bunny else ('#ff9955','#ae3944');c=mint if bunny else pink
    d.ellipse((x-9*s,y-1*s,x+9*s,y+1*s),'#682054');p=box(d,x,y,s)
    for i in [-1,1]:
        j=round(i*sin(t*12));p(i*3-2,-5+j,4,5,ink);p(i*3-1,-3+j,2,2,c)
        p(i*6-2,-11-j,4,7,ink);p(i*6-1,-10-j,2,4,b);p(i*6-1,-6-j,2,1,a)
    p(-5,-12,10,8,ink);p(-4,-11,8,6,c);p(-1,-11,2,6,ink);p(-4,-7,8,1,cream)
    p=box(d,x,y+s*(round(sin(t*6))*.5-16),s)
    for i in [-5,2]:
        h=11 if bunny else 5;p(i-1,-4-h,5,h,ink);p(i,-3-h,3,h-1,a);p(i+1,-2-h,1,h-3,pink)
    p(-7,-6,14,12,ink);p(-6,-5,12,10,b);p(-6,-5,11,9,a);p(-4,2,8,3,cream)
    for i in [-4,2]:
        if not bunny:p(i-1,-1,4,3,'#77314b')
        p(i,-1,2,1 if happy or t%2<.12 else 3,ink);p(i,2,2,1,'#ff7380')
    p(-1,1,2,1,ink);p(-1,3,2,1 if happy else 2,ink)
    if hat:helmet(d,x,y+s*(round(sin(t*6))*.5-17),s,t,q)
def bird(d,x,y,s,t,hat,win):
    d.ellipse((x-7*s,y-s,x+7*s,y+s),'#632052');y-=s*abs(sin(t*12))*(2 if win else 1);p=box(d,x,y,s)
    for i in [-3,1]:p(i,-2-round(sin(t*18+i)),3,2,'#ff862f')
    p(-6,-11,12,9,ink);p(-5,-12,10,11,ink);p(-5,-10,10,7,'#ffad23');p(-4,-11,8,9,gold);p(-4,-10,8,6,'#ffec75');p(-2,-13,2,2,gold)
    for i in [-4,2]:
        p(i,-8,2,3,ink);p(i,-8,1,1,cream);p(i,-5,2,1,'#ff9379')
    p(-2,-6,4,1,'#bc4925');p(-1,-5,2,1,'#ff791d')
    for i in [-1,1]:
        h=round(2*sin(t*17));p(i*6-2,-6+h,4,4,ink);p(i*6-1,-5+h,2,2,gold)
    if hat:helmet(d,x,y-10*s,s,t,1)
    if win:
        h=round(80*(1-ease((t-7.55)*2.6)))
        stamp(d,x-s*5.5,y-23*s-h,s,'0....0....0/010.010.010/02101210120/.021111120./.012131210./.0000000000',[ink,gold,cream,pink])
def en(t):
    im=stage.copy();d=ImageDraw.Draw(im,'RGBA');q=ease((t-3.65)*3);run=ease((t-5.35)/2);win=t>=7.55
    for i in [-1,1]:
        x=135+118*i;z=135+int(70*sin(t*3+i)*(1-run));d.polygon([(x-6,0),(x+6,0),(z+66,315),(z-66,315)],(255,223,163,42));d.ellipse((z-66,300,z+66,327),(255,239,171,48))
    for i in range(13):star(d,(71*i+9)%270,155+i*47%191,round(3+3*sin(t*6+i)),cream)
    for i in [-1,1]:
        s=(4+2*ease(t/1.4))*(1-.47*run);x=135+i*(64+77*(1-ease(t/.65))+32*run)
        model(d,x,314-40*run,s,t+i*.27,i==1,q if i==1 else 0,i<0 or t<4.85,win)
    x=260-73*ease((t-3.85)/1.1)-52*run;s=2.5+5.2*run;y=359+7*run
    bird(d,x,y,s,t,t>=5.35,win)
    if 4.85<=t<5.35:
        f=(t-4.85)*2;helmet(d,199-12*f,212+125*f-57*sin(pi*f),6-3.5*f,t,1)
    if win:
        r=random.Random(3)
        for _ in range(96):
            u=r.randrange(270)+9*sin(t*6+_);v=(r.randrange(480)+(t-8)*r.randrange(70,170))%480
            if abs(u-135)>66 or v<178 or v>380:d.rectangle((u,v,u+3,v+5),r.choice([gold,pink,mint,cream]))
    im=finish(im,t,False)
    if t<1.65:
        text(im,81,'BEST FIT',45,cream,angle=4);text(im,123,'WINS!',50,gold,angle=4)
    elif t<2.95:text(im,98,'Same helmet?!',25,ink,style=cream,angle=-4)
    elif t<4.85:
        text(im,78,'Glint Colorizer',26);text(im,119,'Rainbow  ON' if q else 'Rainbow  OFF',18,ink,style=mint if q else cream)
    elif t<6.2:text(im,96,'Hey! My hat!',27,ink,style=cream,angle=4)
    elif t<7.55:text(im,98,'And the winner is…',25,gold)
    elif t<9.7:text(im,95,'THE CHICK?!',39,gold,angle=4)
    return im

def score(lang):
    sr=48000;buf=np.zeros(sr*12);rng=np.random.default_rng(60)
    def tone(t,f,d,v,end=None,noise=False):
        i=round(sr*t);a=buf[i:i+round(d*sr)];x=np.arange(len(a))/sr;u=x/d
        ph=2*pi*x*(f+((end or f)-f)*u/2)
        sig=rng.normal(size=len(a))*.45 if noise else np.sin(ph)+.22*np.sin(2*ph)+.12*np.sin(ph*3.01)
        a+=sig*v*np.exp(-4*u)*np.minimum(1,x*450)*np.minimum(1,20*(1-u))
    def key(t,n,d,v):tone(t,440*2**((n-69)/12),d,v)
    if lang=='EN':
        for k in range(48):
            t=k/4;root=[41,44,46,48,41,44,46,48,46,48,41,41][k//4]
            if 6.2<t<7.55:
                for l in range(4):tone(t+l/16,0,.08,.065+(t-6)*.06,noise=True)
                continue
            if k%2==0:tone(t,139,.26,.35,32);key(t,root,.44,.26)
            if k%4==2:tone(t,0,.18,.22,noise=True)
            tone(t+.125,0,.074,.097,noise=True)
            if k%8 in (0,1,3,5,6):key(t,root+[24,31,0,36,0,31,34,0][k%8],.41,.14)
        tone(1.65,720,.45,.22,130);tone(3.65,1400,.08,.2);tone(4.85,900,.5,.22,105);tone(5.35,335,.2,.28,70)
        for t in [5.5,5.65,8.55,8.7,9.15]:tone(t,1450,.13,.14,2530)
        for t in [3.68,7.56,9.7]:
            for j,n in enumerate([77,81,84,89]):key(t+.075*j,n,.6,.16)
    else:
        for k in range(6):
            chord=[[50,57,62,66,69,76],[45,52,61,64,69,73],[47,54,62,66,71,74],[43,50,59,62,69,74],[45,52,61,64,69,76],[50,57,62,66,69,74]][k]
            for j in range(6):
                t=k*2+j/3;key(t,chord[[0,2,3,5,4,3][j]],1.6,.19);key(t+.11,chord[[0,2,3,5,4,3][j]]+12,1,.047)
            for n in chord[:4]:key(2*k,n,2.3,.086)
        for t in [1.72,8.06]:
            for off in [0,.09]:tone(t+off,0,.13,.35,noise=True);tone(t+off,390,.09,.23,95)
        for j in range(7):key(3.74+j*.18,[74,76,78,81,83,85,86][j],.54,.105)
        for t in [5.38,5.89,6.4]:tone(t,880,.16,.13)
        for t in [6.86,7.13]:tone(t,340,.25,.28,116);tone(t,367,.23,.18,110)
        tone(7.44,173,.48,.48,39);tone(7.45,0,.26,.2,noise=True)
    buf[-12000:]*=np.linspace(1,0,12000);buf=np.tanh(buf*1.65)*.94
    path=here/(lang+'.wav')
    with wave.open(str(path),'wb') as w:w.setparams((1,2,sr,0,'NONE',''));w.writeframes((buf*32767).astype('<i2').tobytes())
    return path
def render(lang,draw):
    audio=score(lang);dest=out/(lang+'06.mp4')
    cmd=['ffmpeg','-y','-loglevel','error','-filter_threads','2','-f','rawvideo','-pix_fmt','rgb24','-s','540x960','-r','60','-i','-','-i',str(audio),'-vf','scale=1080:1920:flags=neighbor','-c:v','libx264','-threads','2','-preset','veryfast','-crf','16','-pix_fmt','yuv420p','-c:a','aac','-b:a','160k','-movflags','+faststart',str(dest)]
    with subprocess.Popen(cmd,stdin=subprocess.PIPE) as p:
        for i in range(720):p.stdin.write(draw(i/60).tobytes())
        p.stdin.close();assert p.wait()==0
    audio.unlink()
    subprocess.run(['ffprobe','-v','error','-show_entries','stream=codec_name,width,height,r_frame_rate,duration,nb_frames',str(dest)],check=True)
    subprocess.run(['ffmpeg','-v','error','-threads','2','-i',str(dest),'-filter_threads','2','-vf','fps=1,scale=180:320,tile=6x2','-frames:v','1','-y',str(here/(lang+'.png'))],check=True)
arg=sys.argv[1] if len(sys.argv)>1 else ''
if arg in ('','EN'):render('EN',en)

def lake():
    im=sky([(0,'241c4a'),(102,'984064'),(178,'ff846b'),(244,'ffd88b'),(245,'ed996e'),(332,'834061'),(480,'201737')]);d=ImageDraw.Draw(im);r=random.Random(12)
    for i in range(104):star(d,r.randrange(270),r.randrange(185),r.choice([1,1,2,3]),'#ffcda2')
    for i in range(16):
        x=r.randrange(270);y=r.randrange(114,212);w=r.randrange(18,64)
        d.rectangle((x-w,y,x,y+2),'#ffae80');d.rectangle((x-w+12,y-3,x-3,y),'#ffae80')
    for z,col in [(66,'#ffab69'),(57,'#ffbf69'),(48,'#ffee9a')]:d.ellipse((135-z,212-z,135+z,212+z),col)
    for i in range(3):
        x=137+10*i;y=147+5*(i%2);d.line((x-4,y,x,y+3,x+4,y-1),'#703457')
    for k,(c,h) in enumerate([('#cc5960','#ed8069'),('#893c5e','#ad4863'),('#442249','#642a52')]):
        for x in range(-25,310,39):
            y=218+k*10-int(abs(x-135)*.45)+r.randrange(-11,12);w=r.randrange(32,63)
            d.polygon([(x-w,245),(x,y),(x+w,245)],c);d.polygon([(x,y),(x+(-w if x<135 else w),245),(x+5,245)],h)
    for i in range(430):
        x=r.randrange(270);y=r.randrange(246,409);w=r.randrange(2,18);d.line((x,y,x+w,y),r.choice(['#fcb67d','#ffdf8a']) if abs(x-130)<r.randrange(10,60) else '#af606a')
    for x in range(0,270,4):
        if abs(x-135)<72:continue
        h=r.randrange(10,36)+int((abs(x-135)-72)*.8)
        for j in range(4):
            y=244-h+j*h//5;w=h//9+j;d.polygon([(x-w,y+h//2),(x,y),(x+w,y+h//2)],'#291c40')
    for i,y in enumerate([305,313,324,339,359,384,415,454]):
        w=(y-245)*.94;z=y+8+i*4+i*i*.18
        d.polygon([(135-w,y),(135+w,y),(139+w+z-y,z),(131-w-z+y,z)],'#331b39')
        d.polygon([(135-w,y),(135+w,y),(135+w+z-y,z-3),(135-w-z+y,z-3)],['#92485a','#813852'][i%2]);d.line((135-w,y,135+w,y),'#f08b6c',2)
        for j in range(6):
            a=r.randint(int(135-w),int(135+w-15));b=r.randint(y+2,int(z-3));d.line((a,b,a+14,b),'#bc625f')
    for side in [0,270]:
        for i in range(45):
            x=side+r.randint(-46,46);y=r.randrange(377,480)+abs(x-side);d.polygon([(side,480),(x,y),(x+8,480)],ink)
            if i%3==0:star(d,x,y,3,gold)
    return im
sunset=lake()
def player(d,x,y,t,smile):
    s=5;p=box(d,x,y,s);hair='#49243d';skin='#ffb278';blue='#188587'
    d.ellipse((x-52,y-8,x+52,y+6),'#451e3b')
    p(-6,-7,12,6,ink);p(-5,-6,10,4,'#393151');p(-7,-4,5,4,ink);p(2,-4,5,4,ink)
    for a in [-6,3]:p(a,-3,3,2,'#b55743');p(a,-3,3,1,'#ffa663')
    p(-5,-14,10,9,ink);p(-4,-13,8,7,blue);p(-3,-11,5,4,'#3ad1af');p(-2,-9,3,2,'#ffeabe')
    for a in [-7,4]:p(a,-13,4,8,ink);p(a+1,-12,2,5,blue);p(a+1,-8,2,2,skin)
    p(-6,-15,12,3,ink);p(-5,-14,10,2,'#ff4e49');p(-5,-13,2,6,'#df3041');p(-5,-9,2,1,gold)
    p=box(d,x,y+round(2*sin(t*4)),s)
    p(-8,-25,16,11,ink);p(-7,-26,14,13,ink);p(-7,-25,14,10,hair);p(-5,-22,11,8,skin);p(-4,-21,10,6,'#ffd39b');p(-4,-23,5,3,hair);p(-5,-23,3,5,hair);p(4,-23,2,2,hair)
    for a in [-2,3]:
        p(a,-19,2,1 if smile or t%2<.12 else 3,ink);p(a,-16,2,1,'#ff9279')
    p(0,-16,2,1 if smile else 2,ink)
    p(-7,-29,14,5,ink);p(-5,-30,10,2,ink);p(-6,-28,12,4,blue);p(-5,-29,10,2,'#4dd8bb');p(-8,-26,16,3,ink);p(-7,-25,14,2,'#46bc9f');p(2,-25,2,2,gold)
def dog(d,x,y,s,t):
    p=box(d,x,y,s);brown='#a74934';fur='#f79238';light='#ffbc55'
    for i in range(5):
        a=5+i;b=-5-i+round(2*sin(t*15+i*.32));p(a,b,3,3,ink);p(a,b,2,2,cream if i>2 else fur)
    p(-6,-10,12,10,ink);p(-5,-9,10,8,fur);p(-3,-7,6,6,cream);p(-5,-9,10,2,'#ec374c');p(-1,-7,2,2,gold)
    for i in [-5,2]:p(i,-4,4,4,ink);p(i+1,-3,2,2,cream)
    p=box(d,x,y+round(s*.35*sin(t*8)),s)
    p(-7,-18,14,9,ink);p(-6,-19,12,11,ink);p(-6,-17,12,7,fur);p(-5,-18,10,9,light)
    for i in [-8,5]:p(i,-18,4,7,ink);p(i+1,-17,2,5,brown)
    p(-1,-18,2,7,cream);p(-4,-13,8,4,cream);p(-2,-13,4,2,ink);p(-1,-11,2,2,pink)
    for i in [-4,2]:p(i,-15,2,3,ink);p(i,-15,1,1,cream)
def scene(t,old=False):
    im=sunset.copy();d=ImageDraw.Draw(im);jump=ease((t-6.65)/.8)
    for i in range(23):star(d,(i*67+12)%270,125+i*71%175,round(2+2*sin(t*4+i)),cream)
    player(d,103-21*jump,351,t,old or t>7.55)
    if old:dog(d,160,345,3.9,t)
    elif jump>0:dog(d,354-178*jump,364-sin(pi*jump)*67,8.6,t)
    if not old and t<5:
        f=ease((t-3.75)/1.25);cool=ImageEnhance.Color(im).enhance(.25)
        cool=ImageOps.colorize(cool.convert('L'),'#101b42','#cbe4f4');im=Image.blend(cool,im,f)
    return im
def photo(im,angle):
    frame=Image.new('RGBA',(232,250),cream);frame.paste(im.crop((27,144,243,360)),(8,8));d=ImageDraw.Draw(frame);heart(d,116,227,2)
    return frame.rotate(angle,0,expand=True)
def ru(t):
    im=scene(min(t,8.06));d=ImageDraw.Draw(im)
    if t<1.75 or 8.06<=t<9.7:
        first=t<1.75;a=photo(scene(0,True) if first else im,5 if first else -5);im=ImageEnhance.Brightness(im).enhance(.49)
        y=round(243+13*sin(t*2)) if first else round(245+210*(1-ease((t-8.06)*3)))
        im.paste(a,(135-a.width//2,y-a.height//2),a)
    elif t<7.98:
        for x,i in [(16,1),(254,-1)]:
            for y,j in [(148,1),(382,-1)]:d.line((x+i*19,y,x,y,x,y+19),cream,3)
    else:heart(d,137,169+round(3*sin(t*5)),4)
    im=finish(im,t,True)
    if t<1.75:text(im,80,'ПОВТОРИМ?',33,gold,angle=4);text(im,407,'5 лет назад',18,ink,style=cream)
    elif t<3.4:text(im,92,'Закат был теплее…',22,ink,style=cream)
    elif t<5.35:
        text(im,75,'Color Correction',25);text(im,112,'Температура',14,cream)
        d=ImageDraw.Draw(im);x=178+130*ease((t-3.75)/1.25);d.line((174,263,365,263),ink,14);d.line((174,263,x,263),gold,9);d.ellipse((x-11,252,x+11,274),cream,ink,3)
    elif t<6.86:
        text(im,82,'Бублик, ко мне!',22,ink,style=cream);text(im,125,str(max(1,3-int((t-5.35)/.51))),27,gold)
    elif t<8.06:text(im,94,'Ой!',30,ink,style=cream,angle=-6)
    elif t<9.7:text(im,81,'Ну ты и вырос!',25,gold,angle=-3)
    for snap in [1.72,8.06]:
        if 0<=t-snap<.2:im=Image.blend(im,Image.new('RGB',im.size,cream),(1-(t-snap)*5)**2)
    return im
if arg in ('','RU'):render('RU',ru)

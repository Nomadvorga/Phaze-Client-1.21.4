# uv run render.py [proof|EN|RU]   (without arguments renders both)
# /// script
# dependencies = ["numpy", "pillow"]
# ///
from PIL import Image,ImageDraw,ImageFont
from math import sin,cos,pi
from pathlib import Path
from functools import lru_cache
import random,sys,subprocess,wave
import numpy as np
root=Path(__file__).resolve().parent
ink='#181330';white='#fff9db';mint='#63ffdc';gold='#ffda54';red='#ff4262'
def box(x,y,w,h,c,b=0):
    x,y,w,h=map(round,(x,y,w,h))
    if min(w,h)<1:return
    if b:d.rectangle((x-b,y-b,x+w+b-1,y+h+b-1),ink)
    d.rectangle((x,y,x+w-1,y+h-1),c)
def dot(x,y,r,c):
    for i in range(-r,r+1):
        a=round((r*r-i*i)**.5);box(x-a,y+i,2*a+1,1,c)
def ease(x):
    x=min(1,max(0,x));return x*x*(3-2*x)
def jump(a,l):return sin(pi*min(1,max(0,(t-a)/l)))
@lru_cache(None)
def typeface(n):return ImageFont.truetype('C:/Windows/Fonts/ariblk.ttf',n)
def text(s,y,n,c=white,x=180,b=2):
    f=typeface(n)
    while f.getlength(s)>333:n-=1;f=typeface(n)
    if b:d.text((x,y+b+1),s,font=f,anchor='mm',fill=ink,stroke_width=b,stroke_fill=ink)
    d.text((x,y),s,font=f,anchor='mm',fill=c,stroke_width=b,stroke_fill=ink)
def tag(s,y,c=mint,n=19,x=180,tail=0):
    w=round(typeface(n).getlength(s)/2)+12;h=n//2+7
    d.rounded_rectangle((x-w-2,y-h-2,x+w+2,y+h+6),8,ink)
    d.rounded_rectangle((x-w,y-h,x+w,y+h),6,c)
    if tail:
        u=x+tail*(w-16);d.polygon([(u-11,y+h),(u+11,y+h),(u+tail*9,y+h+15)],ink);d.polygon([(u-9,y+h-3),(u+9,y+h-3),(u+tail*8,y+h+9)],c)
    text(s,y-1,n,ink,x,0)
def shine(x,y,r,c=white):
    box(x-r,y-1,2*r+1,3,c);box(x-1,y-r,3,2*r+1,c)
def heart(x,y,p=3):
    for j,row in enumerate(['.##...##.','#ww#####.','#########','.#######.','..#####..','...###...','....#....']):
        for i,k in enumerate(row):
            if k!='.':box(x+(i-4)*p,y+j*p,p,p,white if k=='w' else red)
def canvas(im):
    global d
    d=ImageDraw.Draw(im)
def backdrop(ru):
    im=Image.new('RGB',(360,640));canvas(im);rng=random.Random(40);r=rng.randrange
    stops=['150e26','4b2343','ae5447','ffb658','522441','120f29'] if ru else ['170e43','693189','ff7791','ffda87','443679','151638']
    for y in range(640):
        k=y//128; a=y%128/128;box(0,y,360,1,tuple(round(int(stops[k][i:i+2],16)*(1-a)+int(stops[k+1][i:i+2],16)*a) for i in (0,2,4)))
    if ru:
        for j,c in enumerate(['#803951','#51254b','#331b3d']):
            for x in range(0,360,12):
                h=r(40,172)-j*24;box(x,0,12,h,c);box(x,470-h//2,12,200,c)
                if r(3)==0:box(x,0,4,h+26,c)
        for x in [12,310]:
            box(x,0,36,510,'#371932',4);box(x,0,6,510,'#913f39');box(x+13,0,3,510,'#562238')
            for y in (60,330,420):box(x-6,y,48,18,'#54334c',3);box(x,y+4,6,5,'#ea9571')
        for x in [61,293]:
            box(x,0,4,205,ink);box(x-12,203,28,37,'#d45826',4);box(x-9,208,22,26,gold);box(x-5,213,14,17,white);box(x-16,201,36,6,ink);box(x-16,236,36,6,ink)
    else:
        dot(180,309,69,'#ffcf8a');dot(180,309,62,'#fff7b0')
        for i in range(30):box(r(-60,340),r(218,339),r(14,98),r(1,4),'#ffc599')
        for j,c in enumerate(['#b05789','#713e80','#422d68']):
            for x in range(-40,420,67):
                y=r(275,355)+j*34
                for a in range(0,110,4):
                    box(x-a,y+a,2*a+4,115,c);box(x,y+a,a+4,5,['#d27b95','#9f588a','#563779'][j])
                    if a<19:box(x-a,y+a,2*a+4,4,'#ffc5c0')
        for x in range(0,360,12):
            h=r(24,105);box(x,450-h,4,h,ink)
            for i in range(0,h,5):box(x-i//5,450-h+i,i//5*2+4,6,'#292150')
        for x in range(0,360,36):
            box(x,451,36,189,'#292052',1);box(x,450,36,r(22,42),'#766be0');box(x,450,36,r(10,23),'#80dcff');box(x,449,36,9,'#fff8f1')
        for i in range(140):box(r(360),r(490,638),r(2,13),r(2,7),'#3f3068')
    return im
backs=[backdrop(False),backdrop(True)]
def helmet(x,y,p):
    box(x-8*p,y-4*p,16*p,5*p,'#ec7a26',p);box(x-7*p,y-5*p,14*p,4*p,gold);box(x-9*p,y,19*p,p,gold,p);box(x+2*p,y-5*p,4*p,4*p,white,p);box(x-6*p,y-4*p,5*p,p,white)
def cat(x,y,side,alt=False,mood='',reach=0,hat=False,low=0,p=5):
    a,b,c=('#ff7963','#b03156','#ffcc91') if alt else ('#41e8d2','#157798','#99ffe4')
    def tile(i,j,w,h,col,line=0):box(x+(i if side==1 else -i-w)*p,y+j*p,w*p,h*p,col,line*p)
    for i in (-6,1):
        tile(i,-5,5,5,b,1);tile(i,-2,5,1,white)
    y+=low*7*p
    tile(-6,-13,12,9,a,1);tile(-6,-7,12,3,b);tile(0,-12,1,7,c)
    tile(-9,-12,5,7,b,1);tile(-8,-11,3,4,a)
    tile(-7,-14,14,3,gold if alt else red,1);tile(-12,-13+round(sin(t*8)),5,3,gold if alt else red,1)
    tile(5+reach*3,-10-4*reach,5,5,c,1)
    y+=2*sin(t*6+alt)+low*3*p
    for i in (-8,4):tile(i,-30,4,6,a,1);tile(i+1,-29,2,3,'#ff8b94')
    tile(-9,-26,18,12,a,1);tile(-8,-26,16,1,c);tile(-9,-16,18,2,b);tile(-6,-23,14,8,'#fff2cf');tile(-7,-22,1,6,'#ffd1a3')
    for i in (-3,4):
        if mood=='happy' or (t+alt*.7)%2.4<.09:tile(i,-20,3,1,ink);tile(i+1,-21,1,1,ink)
        else:
            tile(i,-21,2,3,ink);tile(i,-21,.8,.8,'white')
            if mood=='fight':tile(i+(-1 if i<0 else 1),-22,2,1,ink)
        tile(i-1,-18,2,1,'#ff9184')
    tile(0,-18,2,2 if mood else 1,ink)
    if mood=='happy':tile(0,-17,2,1,red)
    if hat:helmet(x,y-26*p,p)
def ball(x,y):
    dot(x,y,17,ink);dot(x,y,14,'#92cbff');dot(x-2,y-3,11,'#ffffff')
def burst(x,y,a,c=white):
    if 0<=a<.65:
        for i in range(27):
            u=(95+i%5*44)*a;box(x+u*cos(i*8),y+u*sin(i*8)+170*a*a,9-11*a,9-11*a,[c,white,gold][i%3])
def duel():
    meet=ease((t-5.9)/.64);l=74+39*meet;r=286-39*meet
    if t<2.22:
        text('ONE HEART',100,43);text('EACH!',150,53,gold)
        for x in [l,r]:heart(x,218,4+int(sin(t*11)>0))
    elif t<3.05:text('K.O.!',135,62,gold)
    elif t<5.95:
        tag('AutoGG',100);tag('GG',192,white,36,95,-1)
        if t>4.4:tag('duos?',226,gold,25,264,1)
    elif t<7.2:text('DUOS',119,53,mint)
    elif t<9.55:
        # Giant snow golem drops in behind the ridge.
        y=275-500*(1-ease((t-7.2)/.48))+290*ease((t-8.6)/.65)
        box(63,y+36,234,137,'#b4d1fd',5);box(85,y-69,190,148,white,6);box(85,y-69,190,13,'#ffffff');box(85,y+59,190,20,'#a2cdfa')
        for i in (-1,1):
            x=180+46*i;box(x-12,y-22,24,26,ink);box(x-10,y-19,8,8,'white');box(x-18,y-33,36,9,ink);box(x-8-i*12,y-25,16,7,ink)
        if t<8.6:box(162,y+7,36,28,'#ff7529',4);box(166,y+7,28,7,gold)
        scene.paste(backs[0].crop((0,449,360,640)),(0,449))
        if t>=7.65:text('2 vs 1',104,45,gold)
    for k,x in enumerate([l,r]):
        box(x-47,445,94,5,'#9893dc')
        if k and 2.22<t<3.18:continue
        h=(93*jump(.66,.84) if not k else 52*jump(3.18,.55))+38*jump(5.9,.64)+52*jump(7.87,.72)
        mood='fight' if t<2.22 or 7.2<t<8.6 else ('happy' if not k or t>4.4 else 'o')
        cat(x,449-h,1-2*k,k,mood,int((k and .55<t<1.3) or (not k and 1.6<t<2.3) or 6.23<t<7.25 or 8<t<8.6))
    if t<1.49:ball(327-425*max(0,(t-.56)/.93),404-23*jump(.56,.93))
    if t<2.22:ball(36+245*max(0,(t-1.59)/.63),400-93*jump(.66,.84)-56*jump(1.59,.63)-49*ease((t-1.59)/.63))
    burst(284,349,t-2.22);burst(285,418,t-3.18,mint);burst(180,378,t-6.44,mint)
    if 6.44<t<7.21:heart(177,251-60*(t-6.44),4)
    for k in [-1,1]:
        if 7.72<t<8.6:
            u=ease((t-8.05)/.55);ball(180+k*(124-100*u),393-105*u-115*jump(7.9,.86))
    burst(180,281,t-8.6)
    if 8.6<t<9.55:
        y=290+140*ease((t-8.6)/.63)-66*jump(8.6,.53);box(165,y,30,17,'#ff7729',3);box(169,y,23,5,gold)
        for x in [103,252]:heart(x,238,3)
def duck(x,y,hat=False):
    box(x-20,y-21,36,20,gold,3);box(x-6,y-39,24,24,gold,3);box(x+11,y-26,17,8,'#ff822a',2);box(x+7,y-34,5,7,ink);box(x-16,y-17,16,9,white)
    if hat:helmet(x+5,y-38,2)
def mine():
    speed=140*t+130*max(0,t-4)
    for i in range(8):
        x=i*62-speed%62;box(x,460,20,180,ink);box(x,480,9,160,'#622d39')
    box(0,463,360,12,'#b16a59',3);box(0,463,360,4,'#ffd599')
    x=136+16*sin(t*2);y=432+2*sin(speed*.19);low=ease((t-4.45)/.41)-ease((t-6.45)/.4)
    cat(x,y,1,False,'happy' if t>7 else 'o',0,t<5.22,low,6)
    dx=x+79;dy=y-52-43*jump(.93,.52)-11*abs(sin(7*t))
    if t>.93:duck(dx,dy,t>6.2)
    for u in [-56,68]:
        dot(x+u,444,19,ink);dot(x+u,444,13,'#8685a0');dot(x+u,444,6,ink);box(x+u+8*cos(t*15),443+8*sin(t*15),4,4,white)
    box(x-83,y-48,182,55,'#474568',4);box(x-89,y-50,194,12,'#c5b1ad',4);box(x-83,y-36,182,5,'#736687')
    for u in range(-70,99,36):box(x+u,y-19,7,7,'#e1ada0',2)
    for i in range(11):box(x-75-(t*400+i*13)%80,447+i*2+sin(t*13+i)*7,7,3,gold)
    if t<3.08:
        tag('Duck!',110,white,36,192,1)
        if t>1.25:tag('Утка?',193,gold,24,113,-1)
    elif t<6.4:
        tag('Translator',80);tag('Duck!   →   Пригнись!',148,white,23)
    elif t<9.55:
        if t<7.5:tag('Фух…',128,mint,27,143,-1)
        else:tag('Кря!',166,gold,29,236,1)
    # Low tunnel with a striped lintel, close enough to skim the helmet.
    u=362-(t-4.1)*230
    if 3.95<t<6.65:
        box(u,184,192,114,'#361e36',4)
        for j in range(3):
            for i in range(4):box(u+i*48,186+j*27,46,25,'#814043' if (i+j)%2 else '#6a3440')
        for i in range(8):
            for j in range(7):box(u+24*i+12-j*2,269+j*4,12,4,gold)
    if 5.22<=t<=6.2:
        v=(t-5.22)/.98;helmet(x+v*84,336+(dy-38-336)*v,6-4*v)
    burst(x,298,t-5.22,gold)
    if t>7.5:heart(dx,dy-92+sin(t*6)*6,3)
def frame(ru,f):
    global t,scene
    t=f/60;im=scene=backs[ru].copy();canvas(im)
    for i in range(76):
        x=(i*83-t*(8+i%13 if not ru else 87))%360;y=(i*197+t*(19+i%21 if not ru else -37))%453
        if i%12==0:shine(x,y,round(3+2*sin(t*4+i)),gold if ru else white)
        else:box(x,y,1+i%3,1+i%3,gold if ru else white)
    (mine if ru else duel)()
    if ru:
        z=.29*(ease((t-6.4)/.86)-ease((t-9.14)/.41))
        if z:im=im.crop((round(220*z),round(73*z),360-round(140*z),640-round(567*z))).resize((360,640),Image.Resampling.NEAREST);canvas(im)
    if t>=9.55:
        text('PHAZE',86,53);text('CLIENT',140,50,gold);tag('Скачать на Modrinth' if ru else 'Get it on Modrinth',201,mint,20)
    return im
def proof():
    sheet=Image.new('RGB',(1260,640))
    for ru,ts in enumerate([[.3,1,2.4,3.7,5,6.55,7.9,8.95,10],[.4,1.65,3.9,4.9,5.35,6,6.9,8,10]]):
        for i,s in enumerate(ts):sheet.paste(frame(ru,int(s*60)).resize((140,249)),(i*140,ru*250))
    sheet.crop((0,0,1260,500)).save(root/'proof.png')
def music(ru,path):
    sr=48000;mix=np.zeros(sr*12);rng=np.random.default_rng(707+ru)
    def play(start,hz,length,vol,end=None,noise=0,decay=4):
        i=int(sr*start);s=mix[i:i+int(sr*length)];a=np.arange(len(s))/sr;u=a/length
        phase=2*pi*a*(hz+((end or hz)-hz)*u/2)
        tone=np.sin(phase)+.24*np.sin(phase*2)+.13*np.sin(phase*3)
        s+=vol*((1-noise)*tone+noise*rng.normal(size=len(a)))*np.exp(-decay*u)*np.minimum(1,a*380)*np.minimum(1,(1-u)*20)
    def note(a,key,l,v):play(a,440*2**((key-69)/12),l,v)
    beat=.375 if ru else .4
    tune=([0,7,3,10,7,3,2,7, 0,3,7,12,10,7,5,2] if ru else [7,12,11,7,4,2,4,7, 9,7,4,0,2,4,7,11])
    for i in range(int(12/beat)):
        a=i*beat;base=(50+[0,-2,-4,-5,3,5,7,0][i//4] if ru else 48+[0,-3,5,7,0,5,7,0][i//4]);v=.28 if (ru and 4.43<a<6.3) or (not ru and 2.19<a<3.17) else 1
        note(a,base-12+7*(i%2),beat*1.25,.16*v)
        for j in range(2):
            if (i+j)%5!=2:note(a+j*beat/2,base+12+tune[(i*2+j)%16],beat,.094*v)
        if i%2==0:play(a,150,.18,.17*v,34)
        else:play(a,223,.13,.072*v,120,.7)
        play(a+beat/2,6000,.055,.042*v,4800,.85)
    if ru:
        for i in range(71):play(i*.168,102,.072,.06,72,.48)
        for a in [1.16,1.37,7.5,7.76]:
            for j in [1,2,3,4]:play(a,440*j,.18,.105/j,187*j,0,1.6)
        play(4.46,680,.42,.16,86,.35);play(5.22,1200,.38,.17,1120,.15);play(5.22,2080,.3,.1);play(6.2,330,.17,.16,90)
    else:
        for a in [.56,1.59,8.05]:play(a,740,.41,.19,170,.66)
        for a in [2.22,6.44,7.68,8.6]:play(a,172,.44,.32,34,.33)
        play(.66,320,.28,.13,900);play(4.4,440,.23,.12,740);play(8.97,600,.36,.14,110)
    for a in [3.08,6.24 if ru else 6.44,9.55]:
        for j,k in enumerate([72,79,84]):note(a+.09*j,k+2*ru,.53,.145)
    mix[-12000:]*=np.linspace(1,0,12000)
    with wave.open(str(path),'wb') as w:
        w.setparams((1,2,sr,0,'NONE',''));w.writeframes((np.tanh(mix*1.38)*29300).astype('<i2').tobytes())
def render(ru):
    name='RU07' if ru else 'EN07';wav=root/(name+'.wav');music(ru,wav)
    out=root.parents[1]/'out'/'stories';out.mkdir(parents=True,exist_ok=True)
    cmd='ffmpeg -loglevel error -y -filter_threads 2 -f rawvideo -pix_fmt rgb24 -s 360x640 -r 60 -i - -i'.split()+[str(wav)]+'-vf scale=1080:1920:flags=neighbor,format=yuv420p -c:v libx264 -threads 2 -crf 15 -preset veryfast -c:a aac -b:a 160k -movflags +faststart'.split()+[str(out/(name+'.mp4'))]
    with subprocess.Popen(cmd,stdin=subprocess.PIPE) as p:
        for f in range(720):p.stdin.write(frame(ru,f).tobytes())
        p.stdin.close()
        if p.wait():raise RuntimeError(name)
    wav.unlink()
if 'proof' in sys.argv:proof()
else:
    for i,key in enumerate(['EN','RU']):
        if len(sys.argv)==1 or key in sys.argv:render(i)

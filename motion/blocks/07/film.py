# /// script
# dependencies = ["pillow", "numpy"]
# ///
"""uv run film.py [proof|EN|RU]  •  no argument exports both cuts."""
from pathlib import Path
from functools import lru_cache
from math import sin,cos,pi
import random,subprocess,wave,sys
from PIL import Image,ImageDraw,ImageFont,ImageColor
import numpy as np

home=Path(__file__).resolve().parent
dark='#15132e';milk='#fffadd';sun='#ffdb4d';sea='#54ffd2';rose='#ff527c'
def bind(im):
    global surface,D
    surface=im;D=ImageDraw.Draw(im)
def rect(x,y,w,h,c):
    x,y,w,h=map(round,(x,y,w,h))
    if w>0 and h>0:D.rectangle((x,y,x+w-1,y+h-1),c)
def poly(pts,c):D.polygon([(round(x),round(y)) for x,y in pts],c)
def step(a,b):return max(0,min(1,(T-a)/(b-a)))
def ease(a,b):
    u=step(a,b);return u*u*(3-2*u)
def hop(a,b):return sin(pi*step(a,b))
def spark(x,y,n,c):rect(x-n,y-1,2*n+1,3,c);rect(x-1,y-n,3,2*n+1,c)
@lru_cache(None)
def font(n):return ImageFont.truetype('C:/Windows/Fonts/ariblk.ttf',n)
def title(s,y,n,c=milk,x=180,k=3):
    while font(n).getlength(s)>332:n-=1
    if k:D.text((x,y+k+1),s,font=font(n),anchor='mm',fill=dark,stroke_width=k,stroke_fill=dark)
    D.text((x,y),s,font=font(n),anchor='mm',fill=c,stroke_width=k,stroke_fill=dark)
def plate(s,y,n=20,c=milk,x=180):
    w=round(font(n).getlength(s)/2)+12;h=n//2+7
    rect(x-w-3,y-h-3,w*2+6,h*2+10,dark);rect(x-w,y-h,w*2,h*2,c);rect(x-w,y+h-3,2*w,3,tint(c,.77));title(s,y-2,n,dark,x,0)
@lru_cache(None)
def tint(c,f):return tuple(min(255,round(v*f)) for v in ImageColor.getrgb(c))
colors=dict(turf='#8ed748',rock='#645792',soil='#a86042',aqua='#23cec0',berry='#ed5087',gold='#fba934',basalt='#433a64',azure='#3686ff',ruby='#ef3453',lime='#89e962',wood='#b56939')
@lru_cache(None)
def block(mat,w,seed):
    # Front, top and recessed right face share an eight-texel grid.
    im=Image.new('RGBA',(int(w*1.4)+4,int(w*1.4)+4));pen=ImageDraw.Draw(im);rng=random.Random(seed*71+13);p=w/8
    for side in range(3):
        def point(i,j):
            x,y=[(i,2+j),(i+.375*j,2-.25*j),(8+i*.375,2+j-.25*i)][side]
            return round(x*p),round(y*p)
        for i in range(8):
            for j in range(8):
                m=mat
                if m=='turf' and side!=1 and j>=2+i%3//2:m='soil'
                v=rng.choice([.9,.94,1,1,1.07,1.13])*[1,1.22,.67][side]
                if m in ('basalt','rock','wood') and (j%4==3 or (i+4*(j//4))%8==7):v*=.67
                if m in ('aqua','berry','gold','azure','ruby','lime'):
                    if i==7 or j==7:v*=.66
                    elif i==0 or j==0 or i+j==4:v*=1.28
                pen.polygon([point(i,j),point(i+1,j),point(i+1,j+1),point(i,j+1)],tint(colors[m],round(v,3)))
    return im
def cube(x,y,m,w=40,s=0):
    a=block(m,w,s%6);surface.paste(a,(round(x),round(y-w/4)),a)
def burst(x,y,a,c):
    u=T-a
    if 0<=u<.67:
        for i in range(26):
            r=(82+i%6*35)*u;w=max(1,7-int(u*9));rect(x+r*cos(i*54),y+r*sin(i*54)+165*u*u,w,w,[milk,c,c,sun][i%4])
def sky(cave):
    im=Image.new('RGB',(360,640));bind(im);rng=random.Random(234);r=rng.randrange
    palette=['#201745','#503079','#ad3855','#ff9341','#4e2552'] if cave else ['#263dab','#429bfb','#85e4fa','#ffe6ab','#ce90df']
    for y in range(640):
        i=y//160;v=y%160/160;rect(0,y,360,1,tuple(round(a*(1-v)+b*v) for a,b in zip(ImageColor.getrgb(palette[i]),ImageColor.getrgb(palette[i+1]))))
    if cave:
        for x in range(-20,360,40):
            h=r(3,8)
            for j in range(h):cube(x,40*j-10,'basalt',40,r(6))
        for x in [-24,319]:
            for j in range(13):cube(x,40*j,'rock',40,j)
            for j in [3,7,11]:cube(x-4,40*j,'gold',44)
        for x in range(26,310,26):
            h=r(7,90);rect(x,444-h,26,210,'#4b2a56');rect(x+19,444-h,7,210,'#391f49')
    else:
        rect(230,157,75,75,'#fff3b9');rect(236,163,63,63,'#fffde8')
        for j,c in enumerate(['#76bddb','#5495c3','#46739e']):
            for i in range(0,360,12):
                y=353+58*j+round(5*sin(i*.028+j)+2*sin(i*.063)+r(2))*12;rect(i,y,12,640,c);rect(i,y,12,7,['#bff0ef','#77d5d0','#6bc3af'][j])
        for i in range(40):rect(r(360),r(490,640),r(7,53),3,'#6ba0bd')
    return im
bg=[sky(0),sky(1)]
def clouds():
    for i in range(6):
        x=(i*129+T*(6+i))%510-128;y=113+(i*87)%235
        for j in range(5):
            h=[12,22,34,22,12][j];rect(x+j*21,y-h,22,h,'#ddffff');rect(x+j*21,y,22,6,'#afdbf2')
skins=[('#05dbbd','#126583','#995030','#ef9d64','#271e3c','#4a3053'),('#ff5086','#842357','#ce7948','#ffce94','#602437','#ac3547'),('#3594ff','#343389','#a85e48','#ffba80','#24172c','#533053'),('#ffb526','#b45126','#843f33','#c2784d','#321a30','#70374a')]
def actor(x,y,k,face=1,walk=0,hand=0,joy=0,p=5):
    # Pixel coordinates: hip at y=-12, neck at -24. Each joint has a local transform.
    a,b,shade,skin,hair,glint=skins[k];y+=1.6*sin(6*T+k)
    def part(u,v,ang):
        co=cos(ang);si=sin(ang)
        def q(i,j):return x+face*p*(u+i*co+j*si),y+p*(v+j*co-i*si)
        def tile(i,j,w,h,c):poly([q(i,j),q(i+w,j),q(i+w,j+h),q(i,j+h)],c)
        return tile
    def limb(back,arm,ang):
        f=part((-4.6 if back else 3.5) if arm else (-2.4 if back else 1.8),-22 if arm else -11,ang)
        f(-2.25,-1.3,4.55,12.6,dark);f(-2,-1,4,12,b if arm else '#34315d');f(-1,-1,3,11,a if arm else '#514b80')
        if arm:
            f(-1,0,3,1,milk);f(-2,4,4,1,b);f(-2,7,4,1,milk);f(-2,8,4,3,shade);f(-1,8,3,2,skin)
        else:
            f(-1,4,2,2,'#72639b');f(-2,8,4,2,milk);f(-2,9,4,1,a);f(-2,10,4,1,dark)
    limb(True,False,-walk);limb(False,False,walk);limb(True,True,walk-.18-joy)
    f=part(0,-24,0);f(-4.7,0,9,12.3,dark);f(-4,0,8,11,b);f(-2,0,6,10,a);f(-4,9,8,2,hair);f(0,9,2,1,sun);f(0,1,1,8,milk);f(-2,1,6,2,b);f(-1,3,1,2,milk);f(2,3,1,3,milk);f(-2,7,5,1,b)
    limb(False,True,hand-walk*.65+joy+.15)
    f=part(.6,-32,.07*sin(T*4+k)+joy*.07);f(-6.25,-.3,10.55,8.65,dark);f(-6,0,2,8,hair);f(-6,2,2,1,a);f(-6,5,2,2,shade);f(-4,0,8,8,skin);f(-4,0,8,3,hair);f(-4,2,8,1,a);f(-4,0,3,1,glint);f(1,1,2,1,glint);f(-4,3,1,4,hair);f(-3,3,2,1,hair);f(2,3,1,1,hair);f(-4,7,8,1,shade)
    for i in (-2,2):
        f(i,5,2,1,milk);f(i+1,5,1,1,hair)
        if joy or (T+.3*k)%2.7<.08:f(i,5,2,.55,dark)
    f(0,6.55,2,.6,hair)
def crown(x,y,s):
    for j,row in enumerate(['...y...','y..y..y','yy.y.yy','yyyyyyy','yr y ry'.replace(' ','y'),'ooooooo']):
        for i,ch in enumerate(row):
            if ch!='.':rect(x+(i-3.5)*s,y+(j-6)*s,s+1,s+1,{'y':sun,'o':'#ee8329','r':rose}[ch])
def hud(ru,slot):
    for i in range(9):
        x=36+i*32;rect(x,535,32,32,dark);rect(x+2,537,28,28,'#494061');rect(x+4,539,24,23,'#302946')
        if i==slot:D.rectangle((x-1,534,x+32,568),outline=milk,width=3)
        if i==7:crown(x+16,558,3)
        else:cube(x+6,544,('azure' if ru else 'aqua','turf','rock','wood','ruby','gold','lime','gold','basalt')[i],15,i)
        x=39+i*15
        for j,row in enumerate(['11011','11111','11111','01110','00100']):
            for m,ch in enumerate(row):
                if ch=='1':rect(x+m*2,514+j*2,2,2,rose if (not ru or i<6 or T>8) else dark)
    rect(36,527,288,5,dark);rect(37,528,round(285*min(1,T/9)),3,'#9cff52')
    for j in range(8):rect(213+j*14,515,9,8,'#fb954b');rect(213+j*14,515,5,3,milk)
def island(x,y,w):
    for j in [2,1,0]:
        for i in range(w-j):cube(x+i*40+j*20,y+40*j,['turf','soil','rock'][j],40,i+j)
def en():
    clouds();island(-52,433,4);island(237,433,4)
    # Both sides race to the center. The pink bridge is broken mid-stride.
    for i,a in enumerate([.65,1.13,4.7]):
        if T>=a:cube(108+i*40,433-18*hop(a,a+.22),'aqua',40,i)
        burst(130+40*i,430,a,sea)
    if .84<T<2.94:cube(197,433-14*hop(.84,1.06),'berry')
    if 2.24<T<2.94:
        for i in range(int(15*step(2.24,2.94))):rect(214+int(7*sin(i*2)),433+2*i,5,4,dark)
    burst(215,430,2.94,rose)
    for i,a in enumerate([5.23,5.83]):
        if T>=a:cube(188,393-40*i+40*(1-ease(a,a+.14)),'aqua',40,4+i)
        burst(212,383-i*40,a,sea)
    x=41+114*ease(.2,2.04)+56*ease(4.29,5.32);y=428-33*hop(.34,1.12)-29*hop(1.17,1.93)-44*hop(4.21,5.1)-40*ease(5.12,5.48)-40*ease(5.7,6.09)-32*hop(5.06,5.64)-30*hop(5.63,6.28)-33*hop(7.9,8.53)
    run=sin(T*16)*(.65 if T<2 or 4.2<T<5.1 else .06)
    arm=(1.13+.4*sin(T*23)) if T<1.4 or 2.15<T<3 or 4.39<T<6.07 else .05
    if 2.65<T<3.07:arm=.4+1.16*hop(2.65,3.07)
    if T<9.55:actor(x,y,0,1,run,arm,1.9 if 7.7<T<8.6 else 0)
    if T<3.85:
        u=step(2.94,3.83);actor(318-108*ease(.15,2)+10*ease(2.86,3.08),428-43*hop(.62,1.52)-17*hop(2.86,3.18)+360*u*u,1,-1,.5*sin(T*14) if T<2 or u else 0,1.8 if u else .45)
    burst(211,319,2.86,rose)
    if T<1.38 or 4.34<T<6.1:cube(x+47,y-97,'aqua',21)
    if T<1.37:cube(260-96*ease(.15,2),336-43*hop(.62,1.52),'berry',20)
    if T<2.16:title('RACE FOR',73,40);title('THE CROWN',120,41,sun)
    elif T<3.65:title('LAST BLOCK!',93,40,rose)
    elif T<6.41:
        plate('AutoGG',52,21,sea);plate('<Nova> GG',98,22,milk)
    elif T<7.79:plate('<Pip> gg :)',80,23,milk)
    if T<7.7:
        cy=207+5*sin(4*T)-21*ease(4.6,6.2);cx=209
    else:cy=y-160+36*ease(8.06,8.38)-34*ease(8.98,9.36);cx=x
    if T<9.55:crown(cx,cy,7+3*ease(7.48,8.22))
    burst(210,184,7.9,sun)
    if 8.36<T<9.55:plate('too big.',90,23,milk)
    if T>7.82:
        for i in range(43):rect((i*143+T*14)%360,((T-7.82)*(99+i%7*17)+60*i)%490,4,8,[milk,sun,rose,sea][i%4])
    if T<9.55:hud(False,7 if T>7.8 else 2 if 2.1<T<4 else 0)

def ru():
    if T>=7.38:
        clouds()
        for i in range(9):
            cube(i*40,475,'soil',40,i);cube(i*40,435,'turf',40,i)
        for i in range(5):cube(152,235+i*40,'wood',40,i)
        for i in range(3):
            for j in range(2):cube(112+i*40,215+j*40,'lime',40,i+j)
        for k in range(2):
            side=1-2*k;u=ease(7.38,8.04)
            actor(180-side*(30+40*u),430-220*(1-u)-32*hop(8.34,8.96),2+k,side,.44*sin(T*18)*(1-u),1.52*hop(8.26,9.25),.2)
        burst(180,321,8.68,sun)
        if 7.88<T<9.55:plate('Успели!',108,32,sea)
        if T<9.55:hud(1,6)
        return
    opened=ease(5.25,6.12);lift=210*opened
    rect(91,192,184,259,dark);rect(102,206,156,239,'#82edff');rect(102,352,156,94,'#91ec4f');rect(113,238,55,55,milk)
    for j in range(7):
        cube(58,179+j*40,'rock',40,j);cube(257,179+j*40,'rock',40,j)
    for x in range(105,260,25):
        rect(x,211,13,220-lift,dark);rect(x+2,211,4,218-lift,'#83749d')
    for y in [260,358,418]:
        if y-lift>203:rect(100,y-lift,160,12,dark)
    for i in range(6):cube(58+i*40,174,'basalt',40,i)
    for i in range(2):cube(129+69*i,178,'lime' if T>[5.17,2.11][i] else 'ruby',28)
    # Two switches light two matching locks, then the gate rolls up.
    for i in range(9):
        for j in range(2):cube(40*i,443+40*j,'rock',40,i+j)
    for i,x in enumerate([42,258]):
        y=420+12*ease([5.14,2.1][i],[5.28,2.25][i]);m=['azure','ruby'][i]
        cube(x,y,m,49);rect(x+2,y+1,44,4,milk)
        burst(x+25,y,[5.17,2.11][i],colors[m])
    for i in range(2):
        u=ease(4.1,5.17) if i==0 else ease(.5,2.11);side=1-2*i
        v=ease(6.13,7.36);x=180-side*(37+66*u)*(1-v*.78);y=438-12*u-70*hop(4.1,5.17)*(1-i)-i*54*hop(1.21,2.11)-90*v-49*hop(6.13,7.36)
        run=sin(T*16)*(.64 if 0<u<1 or v>0 else .05)
        actor(x,y,2+i,side if u==1 or v else -side,run,1.35 if i and 2.1<T<4.45 else .11,0,5-2*v)
    lava=581-153*step(0,7.1)
    rect(0,lava,360,240,'#cb243a')
    for i in range(24):
        y=lava+6*sin(i*1.7+T*5);rect(i*15,y,15,43,'#ff7220');rect(i*15,y,15,9,'#ffe955')
        for j in range(5):rect((15*i+j*27+T*24)%360,y+12+j*21,10+7*(i%3),7,['#ffab23','#e84216','#f76814'][j%3])
        rect(i*15,lava-(T*56+i*13)%121,4,5,sun)
    if T<1.55:title('ЛАВА',69,42,sun);title('ПОДНИМАЕТСЯ!',117,32)
    elif T<5.24:
        plate('Kai: Take blue!',69,22,milk)
        if T>=2.88:plate('Translator',112,14,sea);plate('Встань на синюю!',153,21,sea)
    else:title('БЕЖИМ!',92,39,sea)
    hud(True,0 if T>2.88 else 4)
    if T>7.11:surface.paste(Image.blend(surface,Image.new('RGB',surface.size,milk),ease(7.11,7.38)))

def frame(lang,f):
    global T
    T=f/60;im=bg[int(lang and T<7.38)].copy();bind(im)
    (ru if lang else en)()
    if T>=9.55:
        if not lang:
            surface.paste(surface.crop((0,126,360,552)),(0,214))
            actor(211,436,0,1,.07,1.7+.3*sin(T*9));crown(211,277,9)
        rect(0,0,360,208,dark);rect(0,208,360,4,sea)
        title('PHAZE CLIENT',62,41,milk);title('Translator' if lang else 'AutoGG',105,26,sun)
        plate('Скачать на Modrinth' if lang else 'Get it on Modrinth',159,20,sea)
        for i in range(16):spark((47*i+T*13)%360,241+i*31%267,2+round(sin(T*6+i)),milk)
    return im

def score(lang,path):
    sr=48000;mix=np.zeros(sr*12);rand=np.random.default_rng(723+lang)
    def s(a,h,d,v,end=0,noise=0,decay=4):
        out=mix[round(a*sr):round((a+d)*sr)];t=np.arange(len(out))/sr;u=t/d
        phi=2*pi*t*(h+((end or h)-h)*u*.5);waveform=np.sin(phi)+.27*np.sin(3*phi)+.12*np.sin(phi*5)
        out+=v*(waveform*(1-noise)+rand.standard_normal(len(out))*noise)*np.exp(-decay*u)*np.minimum(1,300*t)*np.minimum(1,(1-u)*12)
    def note(a,n,d,v):s(a,440*2**((n-69)/12),d,v)
    beat=.32 if lang else .375
    motif=([0,3,7,12,10,7,6,3,0,7,12,15,14,10,7,2] if lang else [4,7,12,16,14,12,7,9,7,4,2,4,7,11,12,7])
    for i in range(int(12/beat)):
        a=i*beat;base=(50+[0,-2,-5,0,-2,-5,3,8,5,3][i//4] if lang else 48+[0,5,7,0,-3,5,7,0][i//4]);vol=.45 if (lang and 5.2<a<7.3 or not lang and 2.9<a<3.6) else 1
        note(a,base-12+7*(i%2),beat*1.7,.13*vol)
        for j in range(2):
            if (i+j)%4!=1:note(a+j*beat/2,base+12+motif[(2*i+j)%16],beat*1.3,.079*vol)
        s(a,139 if i%2==0 else 211,.17,.125*vol,44,.06 if i%2==0 else .52);s(a+.5*beat,6400,.08,.04,2800,.88)
    if lang:
        for i in range(75):s(i*.096,130+49*(i%8),.17,.035+i*.0006,72,.45)
        for a in [2.11,5.17]:s(a,240,.18,.19,63,.31);s(a+.04,740,.35,.14)
        for i in range(9):s(5.24+i*.098,99,.14,.14,49,.46)
        for a in [1.21,4.1,6.13]:s(a,190,.34,.11,590)
        s(7.09,300,.55,.15,1600,.57);s(8.04,177,.21,.19,40,.22);s(8.68,560,.12,.24,133,.51)
    else:
        for a in [.65,.84,1.13,2.31,2.55,2.77,4.7,5.23,5.83]:s(a,210,.145,.2,60,.33)
        s(2.86,263,.12,.19,76,.28);s(2.94,144,.36,.24,43,.63);s(3.04,700,.7,.092,118,0,1.5);s(8.12,525,.32,.15,72);s(9.05,160,.23,.14,690)
    for a in ([1.55,2.88,7.38,9.55] if lang else [3.65,6.41,7.83,9.55]):
        for j,key in enumerate([76,83,88]):note(a+.085*j,key-2*lang,.42,.121)
    mix[-10000:]*=np.linspace(1,0,10000)
    with wave.open(str(path),'wb') as w:
        w.setparams((1,2,sr,0,'NONE',''));w.writeframes((np.tanh(1.6*mix)*30200).astype('<i2').tobytes())

def export(lang,name):
    dest=home.parents[1]/'out'/'blocks';dest.mkdir(exist_ok=True,parents=True);audio=home/(name+'.wav');score(lang,audio)
    cmd='ffmpeg -loglevel error -y -filter_threads 2 -f rawvideo -pix_fmt rgb24 -s 360x640 -r 60 -i - -i'.split()+[str(audio)]+'-vf scale=1080:1920:flags=neighbor,format=yuv420p -c:v libx264 -threads 2 -crf 15 -preset veryfast -c:a aac -b:a 160k -movflags +faststart'.split()+[str(dest/(name+'.mp4'))]
    with subprocess.Popen(cmd,stdin=subprocess.PIPE) as p:
        for i in range(720):p.stdin.write(frame(lang,i).tobytes())
        p.stdin.close()
        if p.wait():raise RuntimeError(name)
    audio.unlink()
if __name__=='__main__':
    if 'proof' in sys.argv:
        sheet=Image.new('RGB',(8*162,576))
        for i,ts in enumerate([[.25,1.74,2.75,3.46,5.63,7,8.67,10.2],[.25,2.29,3.83,4.55,5.73,6.87,8.53,10.2]]):
            for j,v in enumerate(ts):sheet.paste(frame(i,int(v*60)).resize((162,288)),(162*j,288*i))
        sheet.save(home/'proof.png')
    else:
        for i,key in enumerate(['EN','RU']):
            if len(sys.argv)==1 or key in sys.argv:export(i,key+'07')

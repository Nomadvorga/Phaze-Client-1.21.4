# /// script
# dependencies = ["pillow", "numpy"]
# ///
"""uv run blocks.py [EN|RU]   Requires Arial Black and ffmpeg/ffprobe."""
import sys,random,math,subprocess,wave
from pathlib import Path
from functools import lru_cache
from math import sin,cos,pi
import numpy as np
from PIL import Image,ImageDraw,ImageFont,ImageColor,ImageEnhance,ImageOps
root=Path(__file__).resolve().parent
dest=root.parents[1]/'out'/'blocks';dest.mkdir(parents=True,exist_ok=True)
night='#141633';white='#fff9e4';sun='#ffdc51';teal='#57ffde';coral='#ff536d'
def clamp(t):return min(1,max(0,t))
def move(t,a,b):
    u=clamp((t-a)/(b-a));return u*u*(3-2*u)
def tint(c,f):return tuple(min(255,round(x*f)) for x in ImageColor.getrgb(c))
def rect(d,x,y,w,h,c):d.rectangle((round(x),round(y),round(x+w)-1,round(y+h)-1),c)
def shine(d,x,y,r,c=white):
    if r>0:d.polygon([(x,y-r),(x+1,y-1),(x+r,y),(x+1,y+1),(x,y+r),(x-1,y+1),(x-r,y),(x-1,y-1)],c)
@lru_cache(None)
def banner(s,n,color,maxw,panel,angle):
    while True:
        font=ImageFont.truetype('ariblk.ttf',2*n);a,b,x,y=font.getbbox(s)
        if x-a<=maxw*2:break
        n-=1
    w=x-a+48;h=y-b+40;im=Image.new('RGBA',(w,h));d=ImageDraw.Draw(im)
    if panel:
        rect(d,0,0,w,h,night);rect(d,5,5,w-10,h-15,panel)
    else:d.text((24-a,25-b),s,night,font,stroke_width=max(3,n//4))
    d.text((24-a,17-b),s,color,font,stroke_fill=night,stroke_width=0 if panel else max(2,n//5))
    return im.rotate(angle,2,expand=True)
def title(im,y,s,n=25,c=white,p=None,angle=0,w=231,x=135):
    a=banner(s,n,c,w,p,angle);im.paste(a,(int(x*2-a.width/2),int(y*2-a.height/2)),a)

# Oblique projection. Each block has a seeded 8x8 material and two shaded faces.
@lru_cache(None)
def voxel(c,k,seed):
    r=random.Random(seed);im=Image.new('RGBA',(42,40));d=ImageDraw.Draw(im)
    for i in range(8):
        for j in range(8):
            x=i*4;y=j*4+8
            base='#84504a' if k=='grass' and j>1+(i+seed)%2 else c
            f=r.choice([.85,1,1,1.09,.94]);rect(d,x,y,4,4,tint(base,f*.83))
            rect(d,32+i*1.25,y-i-1,1.25,4,tint(base,f*.57))
            rect(d,x+j*1.25,7-j,4,1,tint(c,1.21*f))
    d.line((0,8,31,8),tint(c,1.35));d.line((0,39,31,39),tint(base,.61));return im
def block(im,x,y,c,k='rock',size=32):
    b=voxel(c,k,int(x*3+y)%5)
    if size!=32:b=b.resize((round(size*42/32),round(size*40/32)),0)
    im.paste(b,(round(x),round(y-size/4)),b)
def vista(ru):
    r=random.Random(606);im=Image.new('RGB',(270,480));d=ImageDraw.Draw(im)
    colors=['432577','fc6883','ffcb79','825275'] if ru else ['1835a5','378cfe','88f2f0','4752ae']
    for y in range(480):
        i=min(2,y//111);f=clamp(y/111-i);a,b=[bytes.fromhex(k) for k in colors[i:i+2]]
        d.line((0,y,269,y),tuple(round(l+(m-l)*f) for l,m in zip(a,b)))
    for j in range(65):shine(d,r.randrange(270),r.randrange(170),r.choice([1,1,2]))
    rect(d,193,102,47,47,'#ffe392');rect(d,197,106,39,39,white)
    for j in range(12):
        x=r.randrange(-40,270);y=r.randrange(105,260);c='#ffbc91' if ru else '#c7f9ff';rect(d,x,y,67,5,c);rect(d,x+17,y-6,26,6,c)
    for j in range(2):
        for x in range(-10,270,17):
            y=r.randrange(176,242)+j*56;rect(d,x,y,17,315-y if y<315 else 1,(['#b95684','#673c78'] if ru else ['#6089dc','#465fbc'])[j]);rect(d,x,y,17,4,'#ffab83' if ru else '#aae6ff')
    for x,y in [(-26,187),(221,194),(58,239),(153,224)]:
        for n in range(3):block(im,x+12*n,y,'#52bd71','grass',12)
        block(im,x+12,y+12,'#96536a',size=12);block(im,x+12,y-12,'#8e5145',size=12)
        for n in range(3):block(im,x+12*n,y-24,'#ff799b' if ru else '#239876',size=12)
        block(im,x+12,y-36,'#ffa578' if ru else '#44bd65',size=12)
    return im
def island(im,x,y,n,c='#6ac742'):
    for i in range(n):
        for j in range(3):block(im,x+i*32+(3-j)*10,y-(3-j)*8,c,'grass')
    for i in range(n):
        for j in range(1,5):block(im,x+i*32,y+j*32,'#834345' if j==1 else '#514766')
        block(im,x+i*32,y,c,'grass')
skies=[vista(False),vista(True)]
@lru_cache(None)
def world(mode):
    im=skies[mode=='art'].copy();d=ImageDraw.Draw(im)
    if mode=='gap':island(im,-57,350,4);island(im,187,350,4)
    else:
        island(im,-37,362,11,'#dd885b' if mode=='art' else '#58c75e')
        if mode=='finish':
            for x in [7,235]:
                for j in range(8):block(im,x,311-j*24,'#404076' if j%2 else '#dbecff',size=24)
            for i in range(11):
                for j in range(2):rect(d,12+i*22,127+j*11,22,11,night if (i+j)%2 else white)
        if mode=='art':
            for x in [0,226]:
                for y in range(300,94,-32):block(im,x,y,'#8c4664')
                for i in range(3):block(im,x-26+i*27,97,'#e55789')
                block(im,x,65,'#f87a96')
    return im

# Skin faces are painted at native texel resolution before posing.
looks=[('#552d30','#b86843','#25cbb6','#1d3557'),('#b43f27','#ffbc84','#fa5254','#492755'),('#24203e','#ffb47c','#ffc635','#4a3573'),('#63243a','#de8c59','#56d2bc','#352351')]
@lru_cache(None)
def part(who,name,blink,glint,phase):
    hair,skin,coat,pants=looks[who];w,h={'head':(8,8),'body':(8,12),'leg':(4,12),'arm':(4,12)}[name]
    base=skin if name=='head' else pants if name=='leg' else coat
    a=Image.new('RGB',(w,h),base);d=ImageDraw.Draw(a)
    def p(x,y,l,b,c):rect(d,x,y,l,b,c)
    if name=='head':
        p(0,0,8,2,hair);p(0,2,1,4,hair);p(7,2,1,4,hair);p(1,2,3,1,hair);p(1,0,3,1,tint(hair,1.42));p(6,2,1,2,hair)
        if who==0:p(0,1,8,1,coat);p(6,1,2,1,sun)
        if who==1:p(0,0,8,2,night);p(1,0,2,1,teal);p(5,0,2,1,teal)
        if who==2:p(0,0,8,2,coat);p(1,1,2,1,white)
        if who==3:p(1,2,2,1,white);p(7,1,1,2,coral)
        for x in [1,5]:
            p(x,4,2,1,white);p(x+who%2,4,1,1,night);p(x,5,2,1,tint(skin,.84))
            if blink:p(x,4,2,1,hair)
        p(3,6,2,1,hair)
    elif name=='body':
        p(0,0,8,2,skin);p(1,1,6,1,white);p(3,2,2,7,tint(coat,.71));p(1,8,6,2,tint(coat,.86));p(0,11,8,1,pants)
        if glint:
            ramp=['#593590','#9751d4','#c792ff','#f6d6ff'] if glint==1 else ['#944523','#ee861b','#ffce28','#fff9af']
            for j in range(11):
                for i in range(8):
                    if 2<=i<6 and j==0:continue
                    u=(i-j+phase)%9;p(i,j,1,1,ramp[3 if u<2 else 0 if i==0 or j==10 else 2 if u<5 else 1])
            p(2,4,4,3,night);p(3,3,2,5,night);p(3,4,2,2,white)
    elif name=='leg':p(0,5,3,2,tint(pants,1.34));p(0,9,4,2,coat);p(0,11,4,1,white);p(2,9,2,1,white)
    else:p(0,3,4,1,white);p(0,6,4,6,skin);p(0,8,4,2,pants);p(1,8,2,1,sun)
    # Project the side and upper planes from the same texture.
    a=a.resize((w*6,h*6),0);b=Image.new('RGBA',(w*6+12,h*6+6));b.paste(a,(0,6))
    side=ImageEnhance.Brightness(a).enhance(.61);top=ImageEnhance.Brightness(a).enhance(1.19)
    for i in range(12):b.paste(side.crop((i*2,0,i*2+1,h*6)),(w*6+i,5-i//2))
    for i in range(6):b.paste(top.crop((0,i*3,w*6,i*3+1)),(10-2*i,i))
    return b
def human(im,id,x,y,s,t,step=0,wavehand=0,glint=0,flip=False):
    def limb(name,dx,dy,ang=0):
        a=part(id,name,name=='head' and (t+id*.63)%2.8<.11,glint if name=='body' else 0,int(t*14)%9 if name=='body' and glint else 0)
        w,h=round(a.width*s/6),round(a.height*s/6);a=a.resize((w,h),0)
        if flip:a=ImageOps.mirror(a)
        px=x+dx*s;py=y+dy*s
        if ang:
            u=math.radians(ang);px+=sin(u)*(h/2-s);py+=(cos(u)-1)*(h/2-s);a=a.rotate(ang,0,expand=True)
        im.paste(a,(round(px-a.width/2),round(py+h/2-a.height/2)),a)
    for side in [-1,1]:limb('leg',side*2,-13,side*step)
    limb('body',0,-25)
    for side in [-1,1]:limb('arm',side*6.5,-25,side*(8+3*sin(5*t+id)+max(0,-step)*.63+(wavehand if side==(1 if not flip else -1) else 0)))
    limb('head',.45*sin(3*t+id),-33+.16*sin(5*t))

def heart(d,x,y,s,c=coral):
    for j,row in enumerate(['0110110','1111111','1111111','0111110','0011100','0001000']):
        for i,b in enumerate(row):
            if b=='1':rect(d,x+(i-3)*s,y+j*s,s,s,c)
    rect(d,x-2*s,y+s,s,s,white)
def overlay(im,t,ru,slot):
    d=ImageDraw.Draw(im);rect(d,25,404,219,27,night)
    for i,c in enumerate(['#9161df','#eeb62c','#60c368','#ee4e7c','#24939d','#fe9449','#5085ce','#ecddc4','#983e53']):
        x=27+24*i;rect(d,x,406,23,23,white if i==slot else '#687494');rect(d,x+2,408,19,19,night)
        block(im,x+3,413,c,size=13)
        if i<10:heart(d,31+10*i,391,1)
        rect(d,147+i*10,391,7,6,'#ffa840');rect(d,147+i*10,391,5,2,white)
    rect(d,26,400,217,2,night);rect(d,26,400,round(16+16*t),2,'#99fa43')
    im=im.resize((540,960),0)
    if t<9.65:title(im,28,'P   PHAZE CLIENT',11)
    else:
        title(im,65,'Phaze Client',34,white,angle=3);title(im,109,'Скачать на Modrinth' if ru else 'Get it on Modrinth',17,night,sun if ru else teal)
    return im
def burst(d,t,x,y):
    r=random.Random(231);u=t%1.42
    for j in range(30):
        a=r.random()*pi*2;l=(1-(1-u/1.42)**3)*r.randrange(37,90);shine(d,x+l*cos(a),y+l*sin(a)+u*u*32,round(5-3.5*u),r.choice([white,sun,teal,coral]))
def en(t):
    close=t<4;mid=4<=t<7.9;gold=t>=2.77
    im=world('lobby' if close else 'gap' if mid else 'finish').copy();d=ImageDraw.Draw(im)
    if mid:
        for i in range(4):
            u=t-(5.1+i*.32)
            if u>=0:block(im,71+[0,3,1,2][i]*32,350-24*(1-move(u,0,.17)),'#ffc322')
        if t>6.23:shine(d,135,339,round(26*(1-move(t,6.23,6.66))))
    if not close and not mid:
        burst(d,t-7.9,59,196);burst(d,t-7.58,215,180)
    for i in range(2):
        sign=2*i-1
        if close:
            x=135+sign*(61+71*(1-move(t,0,.47)));s=5.32;y=341-6*abs(sin(9*t));step=sin(t*14)*25*(1-move(t,.2,.63));arm=77*move(t,2.7,3.14)
        elif mid:
            u=move(t,6.37,7.56);x=135+sign*(99-71*u);s=3.52;y=342-68*sin(pi*u);step=sin(17*t)*33*sin(pi*u);arm=(69+22*sin(19.635*(t-5)))*move(t,4.61,5.07)
        else:
            u=move(t,7.9,8.43);s=4.3+.91*u;x=135+sign*(37+20*u);y=342-abs(sin((t-7.9)*5))*21;step=15*sin(t*9);arm=81+15*sin(t*5)
        d.ellipse((x-s*6,332,x+s*6,346),'#20565d')
        human(im,i,x,y,s,t,step,arm,2 if gold else 1,bool(i))
        if gold:shine(d,x+sign*3*s,y-22*s,round((1+sin(11*t+i))*s),white)
    im=overlay(im,t,False,1 if gold else 0)
    if t<1.78:
        title(im,77,'DUO RACE',37,sun,angle=4);title(im,127,'Gold team?',21,night,white)
    elif t<4:
        title(im,76,'Glint Colorizer',26);title(im,119,'Golden' if gold else 'Purple',20,night,sun if gold else '#d7adff')
    elif t<5.21:title(im,98,'No bridge?!',30,sun,angle=-4)
    elif t<6.58:title(im,98,'Two blocks each!',21,night,white)
    elif t<7.9:title(im,90,'JUMP!',44,sun,angle=4)
    elif t<9.65:title(im,83,'PHOTO FINISH!',31,sun,angle=3)
    return im

@lru_cache(None)
def wall():
    im=world('art').copy();d=ImageDraw.Draw(im)
    rect(d,28,123,214,158,night);rect(d,32,127,206,150,'#ffc168');rect(d,35,130,200,144,night)
    mask=['00000000000000','00111000011100','01111100111110','01111111111110','00111111111100','00011111111000','00001111110000','00000111100000','00000011000000','00000000000000']
    r=random.Random(404)
    for j,row in enumerate(mask):
        for i,b in enumerate(row):
            x=37+i*14;y=132+j*14;c='#ff335c' if b=='1' else '#08a4a2'
            rect(d,x,y,14,14,tint(c,.82));rect(d,x,y,13,13,c);rect(d,x,y,13,1,tint(c,1.2))
            for k in range(6):rect(d,x+r.randrange(11),y+r.randrange(11),2,2,tint(c,r.choice([.92,1.07])))
    return im
def ru(t):
    q=move(t,3.63,5.25);im=wall().copy();d=ImageDraw.Draw(im)
    u=move(t,5.63,6.96);v=move(t,7.18,8.45)
    if t>5.25:
        for i in range(10):shine(d,134+98*cos(i*.628+t),198+70*sin(i*.628+t),round(3+3*sin(6*t+i)),sun)
    for i in [0,1]:
        x=56+43*v-87*(1-move(t,0,.74)) if not i else 314-103*u-40*v
        y=348-(abs(sin((t-7.2)*6))*16 if t>=7.2 else 3*abs(sin(t*8)))
        d.ellipse((x-22,340,x+22,351),'#804257')
        walking=(0<t<.74 and not i) or (5.63<t<6.96 and i) or 0<v<1
        arm=(123 if t<5.5 and not i else 0)+v*84
        human(im,2+i,x,y,3.44,t,sin(t*16)*32 if walking else 5*sin(t*7),arm+sin(t*7)*12,0,bool(i))
    if t>7.44:
        heart(d,133,239-31*v,5);heart(d,133,235-31*v,5,'#ffdc70')
        for i in range(9):heart(d,31+i*26,341-((t-7.44)*86+i*127)%211,2)
    if q<1:im=Image.blend(im.convert('L').convert('RGB'),im,q)
    im=overlay(im,t,True,3 if t>=5.25 else 4)
    if t<1.65:title(im,79,'Тут сюрприз!',25,night,sun,angle=3)
    elif t<2.98:title(im,80,'Где?..',28,night,white,angle=-4)
    elif t<5.6:
        title(im,62,'Color Correction',25);title(im,94,'Насыщенность',14)
        d=ImageDraw.Draw(im);x=119+q*300;rect(d,109,218,322,14,night);rect(d,113,221,x-107,8,sun);rect(d,x-7,213,17,23,white)
    elif t<7.22:title(im,77,'Это мне?',29,night,white,angle=4)
    elif t<9.65:title(im,80,'Лучшему другу!',24,sun,angle=3)
    return im

def music(lang):
    sr=48000;data=np.zeros(sr*12);r=np.random.default_rng(614);race=lang=='EN'
    def note(t,f,len_s,v,typ=0,last=None):
        k=int(sr*t);a=data[k:k+int(sr*len_s)];x=np.arange(len(a))/sr;u=x/len_s;p=2*pi*x*(f+((last or f)-f)*u*.5)
        osc=[lambda:np.sin(p)+.18*np.sin(3*p),lambda:np.tanh(3*np.sin(p))*.84,lambda:r.normal(0,.55,len(x)),lambda:np.sin(p+1.2*np.sin(p*2)*np.exp(-u*9))][typ]()
        a+=v*osc*np.minimum(1,x*380)*np.exp(-4.4*u)*np.minimum(1,40*(1-u))
    def key(t,n,d,v,typ=0):note(t,440*2**((n-69)/12),d,v,typ)
    for i in range(64 if race else 48):
        t=i*(.1875 if race else .25);j=i%8
        if race:
            n=[38,41,43,45,38,41,43,50][i//8]
            if 4<t<5:continue
            if j%2==0:note(t,140,.21,.31,0,43);key(t,n,.35,.21,1)
            if j in (2,6):note(t,0,.18,.23,2)
            note(t+.086,0,.054,.105,2)
            if j!=4:key(t,n+[24,31,36,31,0,34,31,29][j],.24,.134,1)
        else:
            n=[48,43,45,41,43,48][i//8];mid=3 if n==45 else 4
            if j==0:key(t,n-12,2,.24);key(t,n,1.8,.11)
            key(t,n+[12,7,12+mid,19,24,19,12+mid,7][j],1.22,.145,3)
            if t>5:key(t+.1,n+[24,19,24+mid,31,36,31,24+mid,19][j],.54,.075)
            if j%2:note(t,0,.14,.065,2)
    if race:
        note(2.77,450,.48,.24,0,1560);note(4,650,.53,.21,1,100)
        for j in range(4):
            t=5.1+j*.32;note(t,0,.145,.31,2);note(t,237,.19,.35,0,57)
        note(6.38,180,.65,.21,0,1060);note(7.55,140,.31,.35,0,47)
        for t in [7.92,8.48,9.03]:note(t,0,.47,.24,2)
    else:
        note(1.68,690,.32,.15,3,301);note(3.63,0,.1,.24,2)
        for j in range(8):key(3.65+j*.2,[72,76,79,83,84,88,91,95][j],.58,.105)
        for j in range(5):note(5.78+j*.21,128,.11,.21,0,48)
        for t in [7.48,7.71,8.32,8.55]:note(t,123,.28,.345,0,46)
    for t in [7.92 if race else 5.28,9.65]:
        for j,n in enumerate([72,76,79,84]):key(t+.072*j,n+(2 if race else 0),.82,.148,3)
    data[-12000:]*=np.linspace(1,0,12000);path=root/(lang+'.wav')
    with wave.open(str(path),'wb') as w:w.setparams((1,2,sr,0,'NONE',''));w.writeframes((np.tanh(data*1.7)*30100).astype('<i2').tobytes())
    return path
def render(lang,fn):
    audio=music(lang);mp4=dest/(lang+'06.mp4')
    cmd=['ffmpeg','-v','error','-y','-filter_threads','2','-f','rawvideo','-pix_fmt','rgb24','-s','540x960','-r','60','-i','-','-i',str(audio),'-vf','scale=1080:1920:flags=neighbor','-c:v','libx264','-threads','2','-preset','veryfast','-crf','16','-pix_fmt','yuv420p','-c:a','aac','-b:a','160k','-movflags','+faststart',str(mp4)]
    with subprocess.Popen(cmd,stdin=subprocess.PIPE) as p:
        for i in range(720):p.stdin.write(fn(i/60).tobytes())
        p.stdin.close();assert p.wait()==0
    audio.unlink()
    subprocess.run(['ffprobe','-v','error','-show_entries','stream=codec_name,width,height,r_frame_rate,duration,nb_frames',str(mp4)],check=True)
    subprocess.run(['ffmpeg','-v','error','-threads','2','-i',str(mp4),'-filter_threads','2','-vf','fps=1,scale=180:320,tile=6x2','-frames:v','1','-y',str(root/(lang+'.png'))],check=True)
if __name__=='__main__':
    for lang,fn in [('EN',en),('RU',ru)]:
        if len(sys.argv)==1 or lang in sys.argv:render(lang,fn)

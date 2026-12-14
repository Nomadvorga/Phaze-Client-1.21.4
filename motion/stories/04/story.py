"""py story.py preview | EN | RU | all  (Pillow, numpy, ffmpeg)."""
from PIL import Image, ImageDraw, ImageFont
import numpy as np
from math import sin,cos,pi,exp
import random,sys,subprocess,wave
from pathlib import Path
from functools import lru_cache

root=Path(__file__).resolve().parent
out=root.parents[1]/'out'/'stories'
ink='#241634'; milk='#fff5d9'; gold='#ffda58'; mint='#6dffe0'; rose='#ff5167'
def clamp(v): return max(0,min(1,v))
def ease(t,a,b):
    k=clamp((t-a)/(b-a));return k*k*(3-2*k)
def arc(t,a,b):
    k=clamp((t-a)/(b-a));return 4*k*(1-k)
def rect(x,y,w,h,c):
    if w<1 or h<1:return
    x,y=round(x),round(y);d.rectangle((x,y,x+round(w)-1,y+round(h)-1),c)
def star(x,y,s,c):
    rect(x-s,y,2*s+1,1,c);rect(x,y-s,1,2*s+1,c)
def box(x,y,w,h,c,b=ink):
    for i,col in [(0,b),(2,c)]:
        rect(x+i+3,y+i,w-2*i-6,h-2*i,col);rect(x+i,y+i+3,w-2*i,h-2*i-6,col)
def art(x,y,rows,colors,p=2):
    for j,line in enumerate(rows.split('/')):
        for i,k in enumerate(line):
            if k!='.':rect(x+i*p,y+j*p,p,p,colors[int(k)])
def heart(x,y,p):art(x-5*p,y-4*p,'.000..000./0111001110/0121111110/0111111110/.01111110./..011110../...0110.../....00....',[ink,rose,milk],p)

@lru_cache(None)
def backdrop(ru):
    global d
    rng=random.Random(49);r=rng.randint
    keys=['563289','e64e6a','ffad59','ffe09e','da4b65','491843'] if ru else ['110f36','39246b','8056bf','ff99ad','484787','141339']
    colors=np.array([list(bytes.fromhex(k)) for k in keys]);ys=[0,122,210,284,361,480]
    pixels=np.stack([np.interp(np.arange(480),ys,c) for c in colors.T],axis=1)[:,None,:]
    y,x=np.indices((480,270));cx,cy=(191,207) if ru else (83,210)
    dist=np.hypot(x-cx,y-cy)
    pixels=pixels+np.exp(-dist[:,:,None]/48)*[110,92,40]+np.random.default_rng(44).normal(0,2,(480,270,1))
    im=Image.fromarray(pixels.clip(0,255).astype('uint8'));d=ImageDraw.Draw(im)
    for i in range(120):star(r(0,270),r(0,210),r(0,1),rng.choice([milk,'#ffa6cc','#b6acff']))
    for i in range(-51,52):
        w=round((51**2-i*i)**.5);rect(cx-w,cy+i,2*w+1,1,'#fff4a6' if ru else '#fff2df')
    for i in range(16):
        x,y=r(-50,260),r(149,260);c=rng.choice(['#ffb26e','#ffdc94'] if ru else ['#ce82cc','#ffafbb'])
        rect(x,y,r(23,75),2,c);rect(x+12,y-3,r(8,28),4,c)
    for j,c in enumerate(['#e17069','#ac415e','#692559','#401640'] if ru else ['#925393','#573679','#30235d','#1e1945']):
        for x in range(-10,285,17+j*6):
            y=r(220,275)+j*39;w=r(18,35)+j*6
            rect(x,y,w,480-y,c);rect(x+5,y-5,8,6,c)
            if ru:
                rect(x+8,y-r(6,28),1,29,c);rect(x-2,y,w+4,3,c)
            else:
                for k in range(6):rect(x-5+4*k,y-k*3,w+10-8*k if w+10>8*k else 1,3,c)
            for a in range(x+3,x+w-3,7):
                for b in range(y+6,min(480,y+85),10):
                    if r(0,4)<2:rect(a,b,3,5,rng.choice(['#ffae68','#ffdf98'] if ru else ['#ec8baf','#ab81da']))
    if not ru:
        for x in range(270):rect(x,round(134+29*sin(pi*x/270)),1,2,ink)
        for x in range(10,270,42):
            y=round(134+29*sin(pi*x/270));rect(x,y,1,30,ink);rect(x-2,y+21,5,10,rose)
            box(x-7,y+3,15,20,'#ec4162');rect(x-4,y+7,9,12,'#ff9858');rect(x-2,y+7,5,12,'#ffe383')
        for y in [263,282]:rect(0,y,270,5,'#652452');rect(0,y,270,1,'#ff9474')
        for x in range(4,270,38):rect(x,260,6,55,'#471c44');rect(x-2,257,10,4,'#ffa372')
        rect(0,310,270,170,'#161332');rect(0,310,270,13,'#ac4364');rect(0,310,270,3,'#ffbe83');rect(0,327,270,2,'#69214d')
        for x in range(0,270,26):rect(x,313,2,10,'#672049');rect(x+4,316,3,3,'#f99066');rect(x,330,6,10,'#481743')
        for i in range(110):rect(r(0,270),r(352,480),r(3,28),1,rng.choice(['#32215a','#251945','#482769']))
    return im

def actor(x,y,kind,t,run=0,face=1,mood='',ghost=False,hat=False):
    global d
    # local sprite coordinates, ankles anchored on the ground
    layer=Image.new('RGBA',(112,112));old=d;d=ImageDraw.Draw(layer)
    a,b,c={'cat':('#28cbab','#107788',mint),'bear':('#fc794a','#ab364c','#ffba57'),'bun':('#fff0d0','#c38199','#ffffff'),'bird':(gold,'#ef7c29','#ffffaa')}[kind]
    phase=sin(t*22)*run;bob=round(abs(phase)*4+sin(t*5));Y=104-bob
    for s in [-1,1]:
        u=56+s*(10+phase*7);v=104-max(0,s*phase*10)
        box(u-8,v-14,17,14,b);rect(u-5,v-6,11,4,milk)
    if kind=='cat':
        h=round(7*sin(t*8));box(19,Y-23+h,30,11,b);box(16,Y-31+h,13,18,c)
    box(36,Y-39,40,31,b);rect(41,Y-35,30,23,a);rect(48,Y-27,16,15,milk)
    for s in [-1,1]:
        v=Y-27+s*phase*8-(12 if mood=='shock' else 0);box(49+s*21,v,14,16,a)
    scarf='#f64069' if kind in ('bun','cat') else '#3753ab'
    rect(14,Y-36+sin(t*12)*3,24,8,ink);rect(16,Y-34+sin(t*12)*3,20,4,scarf);box(33,Y-40,46,14,scarf);rect(38,Y-37,32,2,'#ffabb1' if scarf=='#f64069' else '#86bfff')
    z=Y-77
    for s in [-1,1]:
        u=56+s*18
        if kind=='bun':box(u-8,z-22,17,34,a);rect(u-4,z-17,8,20,'#ff91a0')
        if kind=='bear':box(u-11,z-10,22,23,b);rect(u-5,z-5,11,11,'#ffab6b')
        if kind=='cat':
            for i in range(6):
                rect(u-4-i*2,z-12+i*3,8+i*4,4,ink);rect(u-2-i*2,z-10+i*3,4+i*4,3,a)
        if kind=='bird':box(49,z-8,13,14,a)
    box(25,z,62,43,b);rect(28,z+3,56,34,a);rect(31,z+3,48,4,c);rect(28,z+7,4,19,c)
    if kind=='cat':
        for u in (45,53,61):rect(u,z+3,5,8,b)
    for s in [-1,1]:
        u=60+14*s;v=z+17
        rect(u-6,v+11,11,4,'#ff8b86' if kind!='bear' else '#e14740')
        if mood=='happy':rect(u-5,v+2,10,3,ink);rect(u-3,v,6,2,ink)
        elif t%2.7<.09 and mood!='shock':rect(u-4,v+5,9,2,ink)
        else:
            if mood=='shock':rect(u-8,v-4,16,17,milk)
            rect(u-3,v,7,10,ink);rect(u-2,v+1,3,3,'white')
    if kind=='bird':box(53,z+24,17,10,'#ff7737')
    elif mood in ('shock','happy','eat'):
        rect(55,z+26,11,9,ink);rect(57,z+31,7,3,rose)
    else:rect(56,z+25,8,4,ink);rect(59,z+28,2,4,ink);rect(55,z+31,10,2,ink)
    if hat:cap(56,z+2)
    d=old
    if face<0:layer=layer.transpose(Image.Transpose.FLIP_LEFT_RIGHT)
    if ghost:layer.putalpha(layer.getchannel('A').point(lambda v:v*.38))
    if kind=='bird':layer=layer.resize((70,70),0)
    im.paste(layer,(round(x-layer.width/2),round(y-layer.height*104/112)),layer)

def cap(x,y):
    box(x-21,y-19,42,21,'#405abe');rect(x-17,y-16,34,4,'#88baff');box(x-30,y-6,60,9,'#253479');star(x,y-11,4,gold)
def burst(t,x,y,colors,n=25):
    if not 0<=t<1:return
    r=random.Random(62)
    for i in range(n):
        u=x+r.uniform(-100,100)*t;v=y+r.uniform(-170,-20)*t+130*t*t
        star(u,v,round((1-t)*3),r.choice(colors))

@lru_cache(256)
def label(s,sz,c,b,width):
    font=ImageFont.truetype('C:/Windows/Fonts/seguibl.ttf',round(sz*2));l,u,r,v=font.getbbox(s);sw=4 if b else 0
    tile=Image.new('RGBA',(r-l+16,v-u+20));pen=ImageDraw.Draw(tile)
    if b:pen.text((8-l,12-u),s,ink,font,stroke_width=sw,stroke_fill=ink)
    pen.text((8-l,7-u),s,c,font,stroke_width=sw,stroke_fill=ink)
    if tile.width>width*2:tile=tile.resize((width*2,round(tile.height*width*2/tile.width)),1)
    return tile
def text(s,y,sz,c=milk,x=135,b=True,width=244,scale=1):
    tile=label(s,sz,c,b,width)
    if scale!=1:tile=tile.resize(tuple(max(1,round(n*scale)) for n in tile.size),1)
    canvas.paste(tile,(round(x*2-tile.width/2),round(y*2-tile.height/2)),tile)
def say(s,x,y,tip):
    tile=label(s,17,ink,False,210);w=tile.width/2+14
    pen=ImageDraw.Draw(canvas);x=max(w/2+7,min(x,263-w/2));u=max(x-w/2+12,min(tip,x+w/2-12))
    pen.polygon([(u*2-19,y*2+22),(u*2+18,y*2+22),(tip*2,y*2+53)],ink)
    pen.rounded_rectangle((x*2-w,y*2-33,x*2+w,y*2+33),17,milk,outline=ink,width=5)
    pen.polygon([(u*2-11,y*2+24),(u*2+10,y*2+24),(tip*2,y*2+43)],milk)
    text(s,y,17,ink,x,False,210)

def bottle(x,y):
    art(x-11,y-14,'...00000.../...01110.../...02220.../...02320.../..0233320../.023333320./02344444420/02454444420/02454444420/02444444420/.024444420./..0000000..',[ink,'#ffb34c',milk,'#71468e','#c864fc','#fff2fa'])
def heading(t,start,a,b,c):
    k=1+.1*sin(16*(t-start))*exp(-5*(t-start));text(a,70,32,scale=k);text(b,106,37,c,scale=k)
def english(t):
    global canvas
    x=55+82*ease(t,3.5,4.68)-58*ease(t,4.85,5.9)+8*ease(t,8,9)
    u=210-22*ease(t,2,3.4)+8*ease(t,6,7)-15*ease(t,8,9)
    y=310-49*arc(t,4.29,5.06)-19*arc(t,6.05,6.53)-11*arc(t,8,8.5)
    v=310-24*arc(t,6.29,6.73)-10*arc(t,8.28,8.77)
    ghost=1.48<=t<6
    actor(u,v,'bear',t,int(2<t<3.4),1 if t<5.7 else -1,'shock' if 4.7<t<8 else 'happy',hat=t<4.65)
    actor(x,y,'cat',t,int(3.5<t<5.9),1,'shock' if 2.7<t<3.6 else 'happy' if t>=6 else '',ghost,hat=t>=6)
    if 4.65<=t<6:
        k=ease(t,4.65,5.08);cap(u*(1-k)+x*k,233*(1-k)+(y-77)*k-25*arc(t,4.65,5.08))
    if t<1.48:bottle(x+33-22*ease(t,.86,1.36),y-27-20*ease(t,.86,1.36))
    if ghost:
        for i in range(9):star(x+37*sin(i*4+t*3),y-(i*37+t*40)%92,1,mint)
    for a in [1.48,6]:burst(t-a,x,269,[mint,milk,'#cc72ff'])
    if t>=8:heart(134,212+4*sin(t*6),3)
    if ghost:
        box(19,349,232,60,'#302048',mint);bottle(42,379)
    canvas=im.resize((540,960),0)
    if t<2:heading(t,0,'STEAL','THE HAT!',gold)
    elif t<6:
        text('Potion HUD',83,29,mint)
    elif t<9.45:heading(t,6,'NICE','HAT!',gold)
    if t<1.43:say('Bet you can’t.',176,182,208)
    if ghost:
        text('Invisibility',379,17,mint if sin(4*pi*t)>0 else '#9fadaf',109,False,101)
        text('0:0'+str(6-int(t)),379,20,gold,201,False,65)
    if 2.6<t<3.7:say('Now!',60,192,58)
    if 4.98<t<6:say('Huh?',194,183,191)
    if 6.72<t<8:say('Keep it.',193,188,195)
    if 8.1<t<9.45:say('Really?',72,169,84)

def roof(x,w):
    rect(x,310,w,170,ink);rect(x+3,326,w-6,154,'#562040');rect(x,310,w,15,'#ff7540');rect(x,310,w,4,'#ffed91')
    for i in range(0,w-12,16):rect(x+i+4,316,7,4,'#ffc44f')
    for j in range(336,480,23):
        for i in range(8+(j%2)*12,w-22,31):rect(x+i,j,19,7,'#79284c')
def carrot(x,y,p):
    art(x,y,'......0.0./.....01010/.....0100./...0000100/..02220010/.02322200./.022420.../022220..../02200...../000.......',[ink,'#91ed4c','#ff7f22',gold,'#ac482a'],p)
def russian(t):
    global canvas
    cam=164*ease(t,0,1.9)+245*ease(t,5.22,7.48)
    for a,w in [(-100,214),(174,127),(408,340)]:roof(round(a-cam),w)
    flag=round(550-cam)
    rect(flag,184,5,126,ink);rect(flag,184,2,126,milk)
    for i in range(8):
        for j in range(4):rect(flag+4+7*i,185+7*j+round(2*sin(t*7+i)),7,7,[ink,milk][(i+j)%2])
    if t<6.94:rect(flag-2,277,105,7,rose);rect(flag,278,105,2,milk)
    x=43+171*ease(t,0,1.9)+388*ease(t,5.14,7.61)-cam
    y=310-65*arc(t,.45,1.56)-74*arc(t,5.39,6.63)-14*arc(t,7.85,8.33)
    a=98+181*ease(t,0,1.8)-cam;b=310-58*arc(t,.23,1.36)
    k=ease(t,4.37,5.18);a=a*(1-k)+(x-7)*k;b=b*(1-k)+(y-92)*k-70*arc(t,4.37,5.18)
    if t>7.35:
        k=ease(t,7.35,8.13);a=a*(1-k)+76*k;b=b*(1-k)+310*k-29*arc(t,7.35,8.13)-19*arc(t,8.6,9.05)
    run=int(t<1.9 or 5.14<t<7.61)
    actor(x,y,'bun',t,run,1 if t<7.65 else -1,'shock' if 1.8<t<3 else 'eat' if 3<t<4 else 'happy')
    actor(a,b,'bird',t,run,-1 if 1.8<t<4.8 else 1,'shock' if 1.7<t<4.5 else 'happy')
    if 2.85<t<3.94:
        k=ease(t,2.85,3.42);carrot(x+14-k*13,280-k*20,3 if t<3.47 else 2)
    for at in [3.47,3.94]:burst(t-at,86,266,[gold,'#ff7d31'],9)
    if t>7.98:heart(130,240+4*sin(t*5),3)
    burst(t-6.94,flag,279,[rose,gold,mint,milk],65)
    if t<6.82:
        box(31,349,208,64,'#331831',gold)
        sat=max(0,3-int(t*1.7)) if t<3.94 else min(7,1+int((t-3.94)*12))-int(max(0,t-5.3)*1.4)
        for row,n in enumerate([sat,7 if t<3.94 else 10]):
            for i in range(10):
                art(209-i*18,369+row*19,'...0000./..012110/..011110/..011110/.001110./030000../030...../00......',[ink,*(([gold,milk,milk] if not row else ['#fc732e','#ffca69',milk]) if i<n else ['#76435c']*3)])
    canvas=im.resize((540,960),0)
    if t<1.9:heading(t,0,'КТО','ПЕРВЫЙ?',gold)
    elif t<5.35:
        text('Saturation',72,32,gold);text('Пора перекусить!' if t<3.94 else 'Теперь прыгнем!',107,21)
    elif t<6.94:text('Давай!',65,31,gold)
    elif t<9.45:heading(t,6.94,'ОБА','ПЕРВЫЕ!',gold)
    if t<6.82:text('Насыщение',360,12,gold,b=False)
    if 1.97<t<3.15:say('Не допрыгну…',132,171,115)
    if 3.43<t<4.52:say('Залезай!',75,170,68)
    if 8.24<t<9.45:say('Ещё раз?',80,195,76)

def frame(t,ru):
    global d,im,canvas
    im=backdrop(ru).copy();d=ImageDraw.Draw(im)
    for i in range(29):star((43*i+9*t)%270,(i*79-12*t)%355,round(1+sin(t*5+i)),gold if ru else milk)
    (russian if ru else english)(t)
    if t<9.45:text('P   PHAZE CLIENT',28,11)
    else:
        c=gold if ru else mint
        text('PHAZE',58,43);text('CLIENT',104,44,c)
        pen=ImageDraw.Draw(canvas);pen.rounded_rectangle((50,709,490,805),46,c,outline=ink,width=7)
        text('Скачать на Modrinth' if ru else 'Get it on Modrinth',379,19,ink,b=False,width=206)
        text('Saturation' if ru else 'Potion HUD',431,15)
    return canvas

if __name__=='__main__' and sys.argv[1]=='preview':
    sheet=Image.new('RGB',(1350,960))
    for j in range(2):
        for i,t in enumerate([.8,2.8,4.85,6.2,10]):sheet.paste(frame(t,j).resize((270,480)),(i*270,j*480))
    sheet.save(root/'preview.png')

def score(ru,path):
    sr=48000;mix=np.zeros(sr*12);rng=np.random.default_rng(121)
    def sound(at,f,length,amp=.14,end=None,noise=0):
        i=round(at*sr);n=min(len(mix)-i,round(length*sr));t=np.arange(n)/sr
        p=2*pi*(f*t+((end or f)-f)*t*t/(2*length))
        tone=np.sin(p)+.24*np.sin(2*p)+.09*np.sin(3*p)
        if noise:tone=tone*(1-noise)+noise*rng.standard_normal(n)
        mix[i:i+n]+=amp*tone*np.exp(-3.5*t/length)*np.minimum(1,t*370)*np.minimum(1,(length-t)*150)
    def note(t,m,d,v):sound(t,440*2**((m-69)/12),d,v)
    step=.2 if ru else .25
    melody=[0,4,7,12,9,7,4,7,5,9,12,14,12,9,7,4] if ru else [0,7,12,10,7,3,7,2,0,3,8,7,3,2,-2,2]
    for i in range(60 if ru else 48):
        t=i*step;key=62 if ru else 60
        bass=([0,5,9,7,0,5,7,0] if ru else [0,-5,-4,-5,-7,0])[i//8]
        if i%2==0:note(t,key-24+bass,step*2,.17)
        if i%4==0:sound(t,145,.18,.19,40)
        if i%4==2:sound(t,200,.106,.095,130,.63)
        if i%2:sound(t,3600,.058,.043,2200,.89)
        if (ru or i%4!=3) and t<11.2:note(t,key+melody[i%16]+(12 if 7<t<9.5 else 0),step*1.6,.085)
    for j,m in enumerate([0,7,12,16 if ru else 15]):note(11.15+j*.1,key+m,.52,.13)
    if ru:
        for t in [.23,.45,4.37,5.39,7.35,7.85,8.6]:sound(t,260,.31,.25,990)
        for t in [1.36,1.56,5.18,6.63,8.13]:sound(t,175,.2,.32,57,.24)
        for t in [3.47,3.94]:
            for j in range(3):sound(t+j*.038,750-j*130,.08,.29,170,.72)
        for i in range(7):note(3.94+i/12,72+i*2,.19,.13)
        sound(1.92,188,.54,.21,59,.28);sound(6.94,450,.31,.3,84,.82)
        for i,m in enumerate([74,78,81,86]):note(7+i*.105,m,.45,.19)
    else:
        for t in [1,1.16,1.32]:sound(t,250,.15,.24,750)
        for t in [1.48,6]:
            sound(t,620,.36,.25,111,.64)
            for i in range(6):note(t+.05*i,76+3*i,.3,.12)
        for t in [2,3,4,5,5.5]:sound(t,1100,.11,.175,870)
        sound(4.29,260,.42,.19,820);sound(4.65,1200,.32,.26,300)
        for t in [6.29,8,8.28]:sound(t,350,.26,.17,970)
    for i in range(3):note(9.45+.095*i,74+i*5,.42,.18)
    mix[-9600:]*=np.linspace(1,0,9600)
    with wave.open(str(path),'wb') as audio:
        audio.setparams((1,2,sr,0,'NONE',''));audio.writeframes((np.tanh(1.55*mix)*29500).astype('<i2').tobytes())

def render(lang):
    ru=lang=='RU';out.mkdir(exist_ok=True,parents=True);wav=root/(lang+'.wav');score(ru,wav)
    args='ffmpeg -loglevel error -y -threads 2 -filter_threads 2 -f rawvideo -pix_fmt rgb24 -s 540x960 -r 60 -i pipe:0 -i'.split()+[str(wav)]
    args+='-vf scale=1080:1920:flags=bicubic -c:v libx264 -threads 2 -preset veryfast -crf 15 -pix_fmt yuv420p -c:a aac -b:a 160k -movflags +faststart'.split()
    with subprocess.Popen(args+[str(out/(lang+'04.mp4'))],stdin=subprocess.PIPE) as proc:
        for n in range(720):proc.stdin.write(frame(n/60,ru).tobytes())
        proc.stdin.close()
        if proc.wait():raise RuntimeError('ffmpeg failed')
    wav.unlink()
if __name__=='__main__':
    for lang in ['EN','RU']:
        if sys.argv[1] in [lang,'all']:render(lang)

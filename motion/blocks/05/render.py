# uv run --with pillow --with numpy python render.py [preview]
from pathlib import Path
import random,sys,wave,subprocess
from math import sin, cos, pi
from functools import lru_cache
import numpy as np
from PIL import Image, ImageDraw, ImageFont, ImageColor, ImageEnhance

base=Path(__file__).resolve().parent
dest=base.parents[1]/'out'/'blocks';dest.mkdir(exist_ok=True,parents=True)
ink='#171329';milk='#fff4d6';sun='#ffcf54';aqua='#4affdb';pink='#ff568e'
N=Image.Resampling.NEAREST
def smooth(a,b):
    p=max(0,min(1,(t-a)/(b-a)));return p*p*(3-2*p)
def rect(x,y,w,h,c):
    if w<=0 or h<=0:return
    x,y=round(x),round(y);d.rectangle((x,y,x+w-1,y+h-1),fill=c)
def rim(x,y,w,h,c,line=2):
    rect(x-line,y-line,w+line*2,h+line*2,ink);rect(x,y,w,h,c)
@lru_cache(None)
def font(s):return ImageFont.truetype('C:/Windows/Fonts/seguibl.ttf',s)
def text(x,y,msg,size,c=milk,b=0):
    while font(size).getlength(msg)>333:size-=1
    if b:d.text((x,y+b),msg,ink,font(size),'mm',stroke_width=b,stroke_fill=ink)
    d.text((x,y),msg,c,font(size),'mm',stroke_width=b,stroke_fill=ink)
def plate(y,msg,size=24,bg=ink,c=milk):
    w=round(font(size).getlength(msg)/2)+12;rim(180-w,y-size//2-7,w*2,size+17,bg,3);text(180,y-2,msg,size,c)
def cross(x,y):
    for w,l,c in [(5,11,ink),(2,9,milk)]:rect(x-l,y-w//2,l*2,w,c);rect(x-w//2,y-l,w,l*2,c)
def spark(x,y,s,c):rect(x-s,y,2*s+1,2,c);rect(x,y-s,2,2*s+1,c)

@lru_cache(None)
def tex(kind,seed=0):
    rnd=random.Random(seed+233);tile=Image.new('RGB',(16,16));p=ImageDraw.Draw(tile)
    def b(x,y,w,h,c):p.rectangle((x,y,x+w-1,y+h-1),c)
    tones={'wood':['#6c3430','#9d5031','#c1723a','#eb9e53'],'brick':['#212039','#353556','#484568','#5d5b83'],'rock':['#2c2148','#48316a','#674480','#81578c'],'grass':['#1a5958','#268675','#6cc86e','#afe364'],'metal':['#132339','#2d4157','#526484','#8f9cb0']}
    if kind in ['book','secret']:
        b(0,0,16,16,'#48232a')
        for y in [0,8]:
            b(0,y,16,1,'#ce8144');b(0,y+7,16,1,'#8c4833')
            for j in range(6):
                x=[1,3,6,9,11,13][j];h=rnd.choice([4,5,6]);c=rnd.choice(['#db5647','#598371','#419db1','#8157a1','#d19a43','#b93756']);b(x,y+7-h,2,h,c);b(x,y+6-h+2,1,1,'#ffd789')
        if kind=='secret':
            for x in [0,5,10,15]:b(x,0,1,16,'#b96a36')
            b(11,9,4,6,'#432333')
    elif kind=='lamp':
        b(0,0,16,16,'#291a34');b(1,1,14,14,'#8a413c');b(2,2,12,12,'#4b2432')
        for x in [3,9]:
            for y in [3,9]:b(x,y,4,4,'#b56036');b(x,y,3,3,'#ea8e4a')
        for i in [1,14]:
            for j in [1,14]:b(i,j,1,1,'#ffcb79')
    else:
        a,l,m,h=tones[kind];b(0,0,16,16,l)
        for i in range(41):b(rnd.randrange(16),rnd.randrange(16),rnd.randrange(1,5),1,rnd.choice([l,m,m,h]))
        for y in range(0,16,4 if kind=='wood' else 8):
            if kind!='grass':b(0,y,16,1,a);b(rnd.randrange(16),y,1,4 if kind=='wood' else 8,a)
        b(0,15,16,1,a);b(15,0,1,16,a)
    return tile

@lru_cache(None)
def block(k,s,seed,top):
    # Parallel projection. Sample the pixel texture independently for each face.
    w=s//3;h=s//6;im=Image.new('RGBA',(s+w,s+h));skin=tex(k,seed);im.paste(skin.resize((s,s),N),(0,h))
    side=ImageEnhance.Brightness(skin).enhance(.53).resize((w,s),N)
    for i in range(w):im.paste(side.crop((i,0,i+1,s)),(s+i,h-round(h*i/w)))
    lid=ImageEnhance.Brightness(tex(top or k,seed)).enhance(1.32).resize((s,h),N)
    for i in range(h):im.paste(lid.crop((0,i,s,i+1)),(w-round(w*i/h),i))
    return im
def cube(x,y,k,s=64,seed=0,top=''):
    img=block(k,s,seed,top);im.paste(img,(round(x),round(y)-s//6),img)

@lru_cache(None)
def skin(role,part,side,blink):
    # Unscaled front skin: head 8x8, torso 8x12, sleeves and legs 4x12.
    a,b,h,hair,skin,shade=[('#1c6382','#1fc8bf','#89fff1','#432639','#ec9b66','#c46749'),('#962e5a','#f35174','#ffbd5c','#50263d','#ffbf89','#de825b'),('#5842ac','#9865ed','#ffca58','#251d36','#b96447','#884438')][role]
    w=8 if part in ['head','torso'] else 4;l=8 if part=='head' else 12;img=Image.new('RGBA',(w+2,l+1));p=ImageDraw.Draw(img)
    def b1(x,y,w,h,c):p.rectangle((x,y+1,x+w-1,y+h),c)
    b1(0,0,w,l,b);b1(w,0,2,l,a);b1(1,-1,w,1,h);b1(w+1,-1,1,1,b)
    if part=='head':
        b1(0,0,8,8,hair);b1(8,0,2,7,hair);b1(1,2,7,6,skin);b1(1,7,7,1,shade);b1(1,2,2,2,hair);b1(4,2,2,1,hair);b1(7,2,1,2,hair);b1(0,0,8,1,b);b1(0,1,2,1,h);b1(8,0,2,1,a);b1(0,5,1,2,shade)
        for i in [2,6]:b1(i,4,2,1,milk);b1(i+side,4,1,1,ink);b1(i,5,1,1,shade)
        if blink:
            for i in [2,6]:b1(i,4,2,1,ink)
        b1(4,6,2,1,'#853e42');b1(8,5,1,2,h)
    elif part=='torso':
        b1(0,0,8,2,a);b1(3,0,2,1,skin);b1(1,1,1,5,h);b1(6,1,1,4,h);b1(1,7,6,3,a);b1(0,10,8,2,ink);b1(3,10,2,1,sun);b1(3,3,2,2,milk)
    elif part=='arm':
        b1(0,3,4,1,h);b1(0,6,4,2,a);b1(0,8,4,4,skin);b1(4,8,2,4,shade);b1(0,10,1,2,shade)
    else:
        b1(0,0,4,12,'#353456');b1(4,0,2,12,'#242137');b1(0,5,3,2,'#484769');b1(0,9,4,2,b);b1(0,11,4,1,milk);b1(4,9,2,3,a)
    return img
def player(x,y,z,role,stride=0,reach=0,cheer=0,face=1):
    x=round(x);y=round(y);d.ellipse((x-10*z,y-2*z,x+10*z,y+z),'#201834')
    y-=round((abs(stride)*2+cheer*3)*z)
    def piece(k,cx,cy,ang=0):
        src=skin(role,k,face,int(k=='head' and (t+role*.6)%2.88<.115));a=src.resize((src.width*z,src.height*z),N)
        tx=round(x+cx*z);ty=round(y+cy*z)
        if ang:
            pad=Image.new('RGBA',(30*z,30*z));pad.paste(a,(15*z-a.width//2,13*z));a=pad.rotate(ang,N);tx-=15*z;ty-=15*z
        else:tx-=a.width//2;ty-=2*z
        im.paste(a,(tx,ty),a)
    piece('leg',-2,-11,-stride*37-cheer*17);piece('leg',2,-11,stride*37+cheer*17)
    piece('arm',-6,-23,stride*44-cheer*138);piece('torso',0,-23);piece('arm',6,-23,-stride*44+reach*96+cheer*138)
    piece('head',.5*face,-31-.3*sin(t*6))

def scenery(ru):
    global im,d
    im=Image.new('RGB',(360,640));d=ImageDraw.Draw(im);rng=random.Random(93)
    palette=['#201433','#91344c','#ffac58'] if ru else ['#0e133d','#563793','#fb7295']
    for y in range(401):
        i=min(1,y//200);v=y/200-i;rect(0,y,360,1,tuple(round(a+(b-a)*v) for a,b in zip(*map(ImageColor.getrgb,palette[i:i+2]))))
    for i in range(130):rect(rng.randrange(360),rng.randrange(250),1,2,'#ffd4ac')
    if ru:
        for x in range(-24,370,48):cube(x,0,'wood',48,x)
        for x in [25,332]:
            rect(x,0,3,130,ink);rim(x-11,111,24,34,'#8e4031');rect(x-7,117,16,21,sun);rect(x-4,119,10,15,milk)
        for j in range(4):
            for i in range(-1,6):cube(18+i*64,160+64*j,'book',64,7*j+i,'wood')
    else:
        d.ellipse((218,144,304,230),'#ffd896')
        for j,c in enumerate(['#733c8e','#422e75','#2c2455']):
            for i in range(-20,380,20):
                q=rng.randrange(193+j*49,280+j*40);rect(i,q,22,410-q,c)
                for v in range(5):rect(i+4,q+9+12*v,6,4,'#d984b4' if v%3 else '#8a80de')
        for i in range(4):cube(67+i*64,345,'metal',64,i)
    for j in range(6):
        for i in range(-2,8):cube(i*60-j*20,425+j*10,'wood' if ru else 'rock',60,i+j)
    for j in range(1,4):
        for i in range(-1,7):cube(i*60-40,475+j*60,'wood' if ru else 'rock',60,i+j)
    for y in range(480,640):ImageDraw.Draw(im,'RGBA').line((0,y,360,y),(15,10,36,min(236,(y-480)*2)))
    return im

def hotbar(ru,sel):
    for i in range(9):
        x=40+i*35;rim(x-16,547,32,32,'#423447');rect(x-14,549,28,3,'#766479')
        if i==sel:d.rectangle((x-18,545,x+18,580),outline=milk,width=3)
        if i in [0,2,4,7]:cube(x-11,555,['wood','brick','secret','brick','lamp','brick','brick','grass'][i],18)
        if i in [1,5]:
            for j in range(6):rect(x-10+j*3,570-j*3,4,4,'#cf8a4d')
            for j in range(5):rect(x-5+j*4,553+abs(j-2)*3,5,5,aqua if i==1 else sun)
        if i in [3,6,8]:rim(x-6,558,13,12,[pink,sun,aqua][i//3-1]);rect(x-3,555,7,4,milk)
    for i in range(10):
        x=24+i*14;rect(x,526,11,6,'#ff3658');rect(x+2,532,7,3,'#ff3658');rect(x+4,535,3,2,'#ff3658');rect(x+5,526,2,2,ink);rect(x+1,527,3,2,milk)
        rect(326-i*14,527,10,8,'#f7994b');rect(323-i*14,533,5,3,milk)
    rect(23,540,314,3,'#43354c');rect(23,540,round(312*min(1,t/7)),3,'#91ed51')

def confetti(start):
    for i in range(84):
        v=t-start-i%9*.05
        if v<0:continue
        v=v%2.2;px=188+sin(i*1.77)*(66+132*v);py=375-(320+i%7*37)*v+230*v*v
        if py<474:rect(px,py,3+i%5,3+i%4,[pink,aqua,sun,milk,'#b783ff'][i%5])

def library():
    opened=smooth(5,6.12);walk=smooth(0,1.56);look=smooth(2.46,3.46);use=smooth(4.32,4.7)-smooth(4.88,5.17)
    # The double bookcase retracts sideways, revealing a candlelit alcove.
    rim(146,224,128,192,'#361e43',4)
    for i in range(2):
        for j in range(3):cube(148+i*55,235+j*55,'brick',55,i+j)
    for i in range(8):
        x=146+16*i;y=229+round(13*sin(i*pi/7));rect(x,y,16,3,ink);rect(x+5,y+2,8,11,[sun,pink,aqua][i%3])
    party=max(0,sin((t-6.14)*7)) if t>6.14 else 0
    player(213+round(35*smooth(6,6.8)),412,4,1,0,0,party,0)
    for j in range(3):
        for i in [0,1]:
            x=146+i*64+(2*i-1)*round(opened*76)
            cube(x,224+j*64,'secret' if i==0 and j==1 else 'book',64,j+i,'wood')
    if t>=5.9:
        rise=smooth(5.9,6.88);x=191;y=round(480-rise*64)
        cube(x-34,y,'wood',68);rim(x-29,y-30,58,24,'#cd5943');rect(x-29,y-30,58,9,milk);rect(x-29,y-16,58,4,'#ffc486')
        for i in range(4):
            a=x-22+14*i;rect(a,y-27,6,11,milk);rect(a,y-35,6,5,'#ff2a57')
        rect(x-2,y-49,6,19,aqua);rect(x-4,y-57,10,9,sun);rect(x-2,y-61+round(2*sin(t*22)),5,10,milk)
        confetti(6.18)
    player(6+walk*85+22*use,458-22*sin(pi*walk)-party*22,5,2,sin(walk*5*pi),use,party)
    if t<1.96:
        plate(102,'Макс, ты где?',30,milk,ink);text(248,215,'?',44,sun,3)
    elif t<5:
        xx=103+look*91;yy=264+look*62;special=xx>=146 and yy>=288
        plate(83,'Waila HUD',21,ink,aqua);rim(22,110,316,55,'#2e223e');cube(31,124,'secret' if special else 'book',31,3,'wood')
        text(199,133,'Резная книжная полка' if special else 'Книжная полка',21,sun if special else milk);text(195,153,'X: 27    Y: 65    Z: 18' if special else 'X: 26    Y: 66    Z: 18',13,milk)
        cross(xx,yy)
        if use>.65:rect(191,324,13,17,'#66e9e0')
    elif t<6.19:text(180,110,'?!',47,sun,3)
    elif t<9.45:plate(119,'С днём рождения!',28,sun,ink)

pattern=[2,0,1]
times=[3.34,4.31,5.42]
def disco():
    solved=t>=5.42;dance=smooth(5.58,6.4);beat=max(0,sin((t-5.5)*pi*4))*dance
    if dance:
        for i in range(3):
            x=54+i*128;end=x+174*sin(t*3+i*2)
            ImageDraw.Draw(im,'RGBA').polygon([(x,137),(end-56,452),(end+56,452)],[ (79,255,239,65),(255,82,181,79),(244,197,75,85)][i])
        for i in range(8):
            for j in range(3):
                x=i*52-18-j*19;y=423+j*16
                d.polygon([(x,y),(x+50,y),(x+32,y+14),(x-18,y+14)],[aqua,'#b35be8',pink,sun,'#407ade'][(i+j+int(t*4))%5])
    # Show the three notes, then repeat them on the actual target blocks.
    active=[i for i,a in enumerate(times) if t>=a];idx=min(2,len(active));aim=120+141*smooth(2.25,3.16)-128*smooth(3.53,4.18)+64*smooth(4.53,5.23)
    for i in range(3):
        x=101+i*64;cube(x,279,'lamp',64,5,'metal');col=[pink,sun,aqua][i];lit=any(i==pattern[k] and a<=t<a+.52 for k,a in enumerate([.48,1.13,1.78])) or any(i==pattern[k] for k in active)
        if solved:col=[aqua,pink,sun][(i+int(t*4))%3]
        if lit:
            for q in [12,36]:
                for j in [12,36]:rect(x+q,279+j,16,16,col);rect(x+q,279+j,9,9,milk)
        rect(x+12,347,40,6,col);rect(x+28,353,7,23,'#ff3548' if lit else '#641932');rect(x+28,374,68 if i<2 else 7,5,'#ff3548' if lit else '#641932')
        if 2.32<=t<5.65 and x<=aim<x+64:
            ImageDraw.Draw(im,'RGBA').rectangle((x,279,x+63,342),'#65ffe84a',aqua,3)
            d.line([(x,279),(x+21,269),(x+84,269),(x+63,279)],aqua,2)
    if t<5.65:
        for j,i in enumerate(pattern):
            x=106+j*68;rim(x,187,51,44,'#352446');rect(x+5,192,41,34,[pink,sun,aqua][i] if t>[.48,1.13,1.78][j] else '#514262')
            text(x+25,207,str(i+1) if t>[.48,1.13,1.78][j] else '?',25,ink)
            if j in active:rect(x+2,231,47,5,aqua)
        for i in range(3):text(133+i*64,309,str(i+1),22,milk,2)
    w=smooth(0,1.1);move=smooth(5.75,6.66);hit=sum(smooth(a-.23,a)-smooth(a,a+.22) for a in times)
    player(-6+w*67+42*move+sin(t*6)*10*dance,459-26*sin(pi*w)-beat*33,5,0,sin(w*5*pi)+dance*sin(t*10)*.56,hit,beat)
    if t>5.72:
        player(406-144*move+cos(t*8)*14*dance,461-28*sin(move*pi)-30*(1-beat),5,1,sin(move*pi*5)+dance*cos(t*9)*.49,0,1-beat,0)
        confetti(5.72)
    if t<2.32:
        text(180,91,'COPY THE',39,milk,3);text(180,134,'BEAT!',49,sun,4)
    elif t<5.65:
        plate(96,'Block Overlay',26,ink,aqua);text(200,145,'0:0'+str(max(1,6-int(t))),29,pink,2);cross(aim,329)
    elif t<9.45:
        text(180,102,'DANCE',48,milk,4);text(180,157,'BREAK!',50,aqua,4)
        for i in range(4):
            x=48+i*87;y=211+sin(t*7+i)*15;c=[pink,sun,aqua,milk][i]
            rim(x,y,10,7,c);rect(x+7,y-15,4,19,c);rect(x+10,y-15,7,5,c)

worlds=[scenery(i) for i in range(2)]
def frame(ru,T):
    global im,d,t
    t=T;im=worlds[ru].copy();d=ImageDraw.Draw(im)
    for i in range(28):
        x=(i*71+t*10)%360;y=(i*115-17*t)%400
        if i%5==0:spark(x,y,round(2+sin(t*5+i)),sun if ru else milk)
        else:rect(x,y,2,2,sun if ru else milk)
    if ru:library()
    else:disco()
    if t<9.45:
        text(180,39,'P   PHAZE CLIENT',15,milk,1);hotbar(ru,6 if ru and t>3 else 2 if ru else 4 if t<5.6 else 8)
    else:
        ImageDraw.Draw(im,'RGBA').rectangle((0,0,360,212),(19,12,41,148));text(180,83,'Phaze',55,milk,4);text(180,141,'Client',57,sun if ru else aqua,4)
        plate(531,'Скачать на Modrinth' if ru else 'Get it on Modrinth',23,sun if ru else aqua,ink)
    return im

def proof():
    sheet=Image.new('RGB',(1440,1024))
    for w in range(2):
        for i,v in enumerate([1.3,3.79,5.37,7.13,10.5]):sheet.paste(frame(w,v).resize((288,512)),(288*i,512*w))
    sheet.save(base/'preview.jpg',quality=92)
if 'preview' in sys.argv:proof();sys.exit()

def soundtrack(ru):
    sr=48000;mix=np.zeros(sr*12);rng=np.random.default_rng(992+ru)
    def hit(at,f,vol,dur,glide=0,noise=0,brass=0):
        i=round(at*sr);v=np.arange(min(round(dur*sr),len(mix)-i))/sr
        phase=2*pi*(f*v+glide*v*v/(2*dur));waveform=np.sin(phase)+.23*np.sin(phase*2.003)+brass*np.sin(phase*3.01)
        env=np.exp(-4*v/dur)*np.minimum(1,v*310)*np.minimum(1,(dur-v)*160)
        mix[i:i+len(v)]+=vol*env*((1-noise)*waveform+noise*rng.normal(size=len(v)))
    def key(at,n,vol=.1,dur=.5):hit(at,440*2**((n-69)/12),vol,dur,brass=.2 if ru else .36)
    if ru:
        for j,n in enumerate([50,45,47,42,43,45,50,54,55,57,55,50]):
            key(j,n-.0,.12,1.1)
            for k,diff in enumerate([12,19,24,19]):key(j+k/4,n+diff,.053,.64)
        for k,n in enumerate([74,73,69,66,71,74,69,66,67,71,73,76,78,81,85,81,83,79,76,73,74,79,78,74]):key(.125+k*.5,n,.081,.74)
        for a in [.11,.39,.7,1.02,1.36]:hit(a,138,.145,.16,-74,.31)
        hit(1.96,410,.12,.24,220);hit(2.98,830,.13,.42,450);hit(4.68,215,.2,.22,-120,.28)
        for k in range(12):hit(5+.086*k,90+6*k,.126,.23,-35,.46)
        hit(6.12,172,.22,.39,-110,.5)
        for k,n in enumerate([74,78,81,86,90]):key(6.18+k*.075,n,.128,.62)
        for k in range(12):hit(6.27+k*.45,153,.105,.18,-98,.14)
    else:
        for k,n in enumerate([48,48,43,46,43,43,48,51,53,46,48,48]):
            for j,m in enumerate([0,12,7,10]):key(k+.25*j,n+m-12,.15 if j%2==0 else .089,.34)
            for j in range(2):
                a=k+j*.5;hit(a,122,.24,.31,-105);hit(a+.25,730,.045,.118,0,.95)
                if j:hit(a,275,.097,.21,-147,.67)
            if k>=6:
                for j,m in enumerate([19,22,24,27]):key(k+.125+.25*j,n+m,.091,.38)
        for a,n in zip([.48,1.13,1.78]+times,[79,72,75]*2):
            key(a,n,.21,.65);key(a,n+12,.075,.32);hit(a,302,.136,.103,-145,.39)
        hit(2.32,480,.102,.24,490);hit(5.62,205,.184,.56,710,.23)
        for k in range(12):hit(5.88+.5*k,825,.046,.16,0,.96)
    for j,n in enumerate([72,79,84]):key(9.45+j*.104,n+2*ru,.133,.75)
    mix[-9600:]*=np.linspace(1,0,9600)
    with wave.open(str(base/'mix.wav'),'wb') as f:
        f.setparams((1,2,sr,0,'NONE',''));f.writeframes((np.tanh(mix*1.97)*29950).astype('<i2').tobytes())

for ru,name in enumerate(['EN05','RU05']):
    soundtrack(ru)
    cmd='ffmpeg -loglevel error -y -filter_threads 2 -f rawvideo -pixel_format rgb24 -video_size 360x640 -framerate 60 -i - -i'.split()+[str(base/'mix.wav')]+ '-vf scale=1080:1920:flags=neighbor -pix_fmt yuv420p -c:v libx264 -threads 2 -preset veryfast -crf 15 -c:a aac -b:a 160k -movflags +faststart'.split()+[str(dest/(name+'.mp4'))]
    proc=subprocess.Popen(cmd,stdin=subprocess.PIPE)
    for j in range(720):proc.stdin.write(frame(ru,j/60).tobytes())
    proc.stdin.close();assert proc.wait()==0
(base/'mix.wav').unlink()

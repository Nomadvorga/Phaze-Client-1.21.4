# uv run --no-project --with pillow --with numpy python blocks.py [preview|RU01|EN01]
import os, sys, wave, subprocess, random
from pathlib import Path
from math import sin,cos,pi,exp
from functools import lru_cache
import numpy as np
from PIL import Image, ImageDraw, ImageColor, ImageFont
os.chdir(Path(__file__).parent)
OUT=Path('../../out/blocks');OUT.mkdir(exist_ok=True,parents=True)
ink='#131127';ivory='#fff5d5';mint='#62ffdf';gold='#ffd142';red='#ff5358'
def ease(a,b):
    z=min(1,max(0,(t-a)/(b-a)));return z*z*(3-2*z)
@lru_cache(None)
def tint(c,k):return tuple(min(255,int(v*k)) for v in ImageColor.getrgb(c))
def rect(a,x,y,w,h,c):a.rectangle((x,y,x+w-1,y+h-1),c)
def r(x,y,w,h,c):rect(d,x,y,w,h,c)
def star(x,y,n,c=ivory):r(x-n,y,2*n+1,2,c);r(x,y-n,2,2*n+1,c)
@lru_cache(None)
def font(n):return ImageFont.truetype('C:/Windows/Fonts/ariblk.ttf',n)
def label(txt,y,n=34,c=ivory,tag=None,x=180,angle=0,limit=320):
    while font(n).getlength(txt)>limit:n-=1
    f=font(n);l,b,h,e=f.getbbox(txt);w=h-l+28;ht=e-b+28
    s=Image.new('RGBA',(w,ht));a=ImageDraw.Draw(s)
    if tag:
        for off,col in [(4,ink),(0,tag)]:a.rounded_rectangle((1,3+off,w-2,ht-8+off),6,col,ink,3)
    for off,col in ([(0,c)] if tag else [(4,ink),(0,c)]):a.text((14-l,12-b+off),txt,col,f,stroke_width=0 if tag else max(2,n//12),stroke_fill=ink)
    paste(im,s,x,y,angle)
def paste(dst,s,x,y,ang=0):
    if ang:s=s.rotate(ang,expand=True,resample=Image.Resampling.NEAREST)
    dst.paste(s,(round(x-s.width/2),round(y-s.height/2)),s)
def cube(a,x,y,w,h,z,c,seed=0,top=None):
    rng=random.Random(seed);v=z//2
    a.polygon([(x,y),(x+z,y-v),(x+w+z,y-v),(x+w,y)],top or tint(c,1.3),ink)
    a.polygon([(x+w,y),(x+w+z,y-v),(x+w+z,y-v+h),(x+w,y+h)],tint(c,.62),ink)
    a.rectangle((x,y,x+w,y+h),c,ink)
    if seed:
        for i in range(w*h//48):
            m=rng.randint(2,6);xx=rng.randint(2,w-m-1);yy=rng.randint(2,h-4)
            rect(a,x+xx,y+yy,m,3,tint(c,rng.choice([.8,.9,1.15])))
        for i in range(z*h//58):
            xx=rng.randint(2,z-3);yy=rng.randint(2,h-6);rect(a,x+w+xx,y+yy-xx//2,3,4,tint(c,rng.choice([.5,.72])))
        for i in range(w//5):
            yy=rng.randrange(2,v);xx=rng.randint(1,w-7)+yy*2;rect(a,x+xx,y-yy,5,2,tint(top or c,rng.choice([1.08,1.22])))
def scene(k):
    global d
    rng=random.Random(345);s=Image.new('RGB',(360,640));d=ImageDraw.Draw(s)
    stops=[['#85ffe1','#047096','#082653','#120f35'],['#251755','#d0497d','#ffad69','#192353'],['#50238b','#ff7574','#ffca73','#403283']][k]
    cols=np.array([ImageColor.getrgb(i) for i in stops]);arr=np.zeros((640,360,3))
    for i in range(3):arr[:,:,i]=np.interp(range(640),[0,185,355,639],cols[:,i])[:,None]
    if not k:
        y,x=np.indices((640,360));arr+=((x+y*.4)%113<36)[:,:,None]*(1-y[:,:,None]/640)*np.array([10,32,26])
    s=Image.fromarray(np.clip(arr+np.random.default_rng(k).normal(0,2,(640,360,1)),0,255).astype('uint8'));d=ImageDraw.Draw(s)
    if k:
        r(190,173,96,96,'#ffec9c')
        for i in range(24):r(rng.randrange(360),rng.randrange(130,279),rng.randrange(20,94),4,'#ffa987')
        for i in range(2):
            for x in range(-10,360,15):
                y=round(226+i*56+52*sin(x/44+i*6)+rng.randrange(40));r(x,y,16,390-y,['#8d3e79','#46265e'][i])
    if k==1:
        for x in [-27,275]:
            for i in range(8):
                for j in range(2):cube(d,x+j*50,417-i*45,50,45,24,'#645684',i+j+2)
        for i in range(5):cube(d,64+i*43,127,43,51,22,'#85709b',i+1)
        for x in [15,298]:
            r(x,110,34,112,'#a5224e');r(x+3,113,28,92,'#e43c52');r(x+8,152,18,18,gold);r(x+13,147,8,28,gold)
        for x in [88,262]:
            r(x,240,16,36,ink);r(x+2,244,12,25,'#ff992b');r(x+5,248,6,16,ivory)
    elif k==2:
        for i in range(214):
            x=rng.randrange(360);y=rng.randrange(364,640);r(x,y,rng.randrange(7,41),2,rng.choice(['#ffdc93','#ffab98']) if 176<x<280 else '#985194')
        for x in [0,305]:
            cube(d,x,231,24,167,15,'#673351',x+1)
            for j in range(4):cube(d,x-42+j*15,190-j*29,105-j*22,35,21,'#643072',j+24,'#cc4d77')
    else:
        for x in range(-12,360,35):
            for i in range(rng.randrange(1,6)):cube(d,x,421-i*36,36,36,16,'#144267',x+i+28)
        for x in [3,32,186,327,349]:
            for j in range(rng.randrange(6,15)):
                a=x+int(5*sin(j));r(a,434-j*16,8,17,'#10aa91');r(a+4,434-j*16,3,16,'#39dfac');r(a+(j%2)*13-10,428-j*16,12,6,'#26b697')
    for row in reversed(range(4)):
        for i in range(-1,3 if k==2 else 7):
            cube(d,i*55-12,470+row*55,55,55,32,['#336180','#704462','#935048'][k],row*11+i+9,['#ffcd89','#ed9a73','#ffbf69'][k])
            if row==0:r(i*55-11,471,54,8,['#bd8760','#ac685e','#c58049'][k])
    if k==0:
        for x in [0,353,224,17,334]:
            for j in range(6):
                y=470-rng.randrange(8,45);r(x+j*4-10,y,5,475-y,'#ef5575');r(x+j*4-10,y,5,6,'#ffad84')
    return s
scenes=[scene(k) for k in range(3)]

# 8x8 head, 8x12 torso and four 4x12 limbs. Local pivots stay fixed as each cuboid swings.
@lru_cache(None)
def part(which,mode,smile):
    p=Image.new('RGBA',(160,160));a=ImageDraw.Draw(p);w=8 if which in ('head','body') else 4;h=8 if which=='head' else 12
    x=80-w*3;y=56 if which=='head' else 74
    def q(i,j,u,v,c):rect(a,x+6*i,y+j*6,u*6,v*6,c)
    skin='#f1a26e' if mode in ['dive','shell'] else '#cb7856' if mode!='watch' else '#ffbd88'
    top={'dive':'#ff7237','shell':'#ff7237','king':'#23be9f','hat':'#23be9f','watch':'#ae2751'}[mode]
    cube(a,x,y,w*6,h*6,16,skin if which=='head' else '#353461' if which=='leg' else top)
    if which=='head':
        q(0,0,8,2,'#40213b');q(0,1,1,4,'#40213b');q(6,1,2,2,'#602c36');q(7,2,1,3,'#40213b');q(2,2,2,1,'#602c36');q(2,6,4,1,'#b76248')
        for i in [1,5]:
            q(i,4,2,1,'white');q(i+1,4,1,1,ink);q(i,5,1,1,'#ef7461')
        if smile:q(2,6,4,1,ink);q(3,6,2,1,ivory)
        else:q(3,6,2,1,'#713644')
        if mode=='king':
            cube(a,x-2,y-6,52,16,16,'#ffc42f');q(3,0,2,1,'#ea254e')
            for i in [0,3,6]:q(i,-3,2,3,gold);q(i,-3,1,1,ivory)
        elif mode=='hat':
            cube(a,x,y-12,48,22,16,'#df8436');q(0,0,8,1,'#9a3834');cube(a,x-10,y+6,68,7,16,'#ffcc54')
        else:
            color={'dive':'#86aacb','shell':'#34d087','watch':'#9189b3'}[mode]
            cube(a,x-3,y-6,54,22,16,color);q(0,0,1,6,color);q(7,0,1,6,color);q(1,0,2,1,ivory);q(5,1,2,1,tint(color,.7))
            if mode=='dive':q(4,-1,1,2,ink);q(3,0,1,2,ink);q(2,1,1,1,ink)
            if mode=='shell':q(4,-1,2,2,'#1b8a70');q(2,1,2,1,'#77f194')
            if mode=='watch':q(3,-3,2,3,red);q(3,2,2,2,gold)
    if which=='body':
        q(0,0,1,12,tint(top,.66));q(7,0,1,12,tint(top,.7));q(2,0,4,2,ink);q(3,2,2,1,ivory);q(3,4,1,4,tint(top,1.24));q(0,9,8,2,'#48263b');q(3,9,2,2,gold);q(1,7,2,1,tint(top,.77))
        if mode in ['dive','shell']:q(1,1,1,8,ink);q(6,1,1,8,ink);q(2,5,4,1,ink);q(3,5,2,1,mint)
    if which=='arm':
        q(0,0,4,2,tint(top,1.25));q(0,6,4,1,ivory);q(0,8,4,1,ink);q(0,9,4,3,skin);q(0,9,1,3,tint(skin,.74));q(1,3,1,2,tint(top,.76))
    if which=='leg':q(0,1,1,7,'#51416d');q(1,5,2,2,'#25204a');q(0,8,4,4,ink);q(0,9,4,1,top);q(0,11,4,1,'#886076')
    return p
def human(x,y,scale,mode,run=0,raisehand=0,lean=0,happy=False,flip=False):
    s=Image.new('RGBA',(340,340));a=ImageDraw.Draw(s)
    def limb(which,xx,yy,angle=0):
        p=part(which,mode,happy);p=p.rotate(round(angle)) if angle else p;s.paste(p,(90+xx,90+yy),p)
    limb('arm',36,-42,run*43+raisehand*90)
    limb('leg',13,25,-run*41);limb('leg',-12,25,run*41);limb('body',0,-48)
    limb('arm',-36,-42,-run*43-raisehand*108);limb('head',0,-78,round(sin(t*4)*4))
    if flip:s=s.transpose(Image.Transpose.FLIP_LEFT_RIGHT)
    n=round(340*scale/6);paste(im,s.resize((n,n),Image.Resampling.NEAREST),x,y,lean)
def item(x,y,s,kind):
    patterns={'crown':['1001001','2102012','2222222','1234321','1111111'],'hat':['001111100','001222100','003333300','122222221','111111111'],'shell':['00111100','01223210','12232221','12333321','12000021','11000011'],'dive':['01111110','12221331','12213321','12111121','11000011'],'fish':['000220000','001111100','102222210','122323411','102222210','001111100','000220000'],'heart':['0110110','1222221','1322221','0122210','0012100','0001000'],'gem':['0011100','0123320','1222321','0122210','0012100','0001000']}
    colors={'crown':[gold,ivory,red],'hat':['#ffae47','#923733',ivory],'shell':['#3bce83','#218678',mint],'dive':['#b1ceec','#7192b7',ivory],'fish':['#ff962f',ivory,ink],'heart':[red,ivory,red],'gem':[mint,ivory,mint]}[kind]
    pat=patterns[kind]
    for j,row in enumerate(pat):
        for i,k in enumerate(row):
            if k!='0':r(round(x+(i-len(row)/2)*s),round(y+(j-len(pat)/2)*s),s,s,[None,ink,*colors][int(k)])
def hot(ru,swapped):
    a=1 if swapped else 0
    for i in range(9):
        x=36+32*i;r(x,538,32,33,ink);r(x+2,540,28,29,'#736782');r(x+4,542,26,27,'#342c48')
        if i==a:d.rectangle((x-2,536,x+33,572),outline=ivory,width=3)
        if i<2:item(x+16,554,3,(['crown','hat'] if ru else ['dive','shell'])[i])
        elif i==7:item(x+16,554,3,'gem')
        elif i in [3,5,8]:cube(d,x+6,548,15,15,6,['#997758','#91788b','#369476'][[3,5,8].index(i)])
    for j in range(10):item(43+14*j,524,2,'heart')
    if not ru:
        for j in range(int(1+9*ease(4.6,5.45)) if swapped else max(1,8-int(t*1.85))):d.ellipse((310-j*14,518,321-j*14,529),'#2a8ed3',mint,2)
def glints(x,y,u):
    for i in range(13):
        a=2*pi*i/13;m=(35+64*u)*(1+i%2*.32);star(x+m*cos(a),y+m*sin(a),max(1,round(5*(1-u))),gold if i%2 else ivory)

def dive():
    swap=t>=3.8
    cube(d,137,464,55,55,32,'#664143',76,'#af7658')
    for j in range(42):
        y=452-(j*71+t*(90+j%5*11))%461;x=150+j*23%52+sin(j+t*4)*5;sz=3+j%9
        d.ellipse((x,y,x+sz,y+sz),outline='#7efbea',width=1);r(x+1,y+1,2,2,'white')
    u=ease(6.32,6.72);a=round(394-65*u)
    cube(d,235,a,80,23,25,'#bc572c',42,'#ffb435');r(237,a+4,77,5,gold)
    if u:r(237,397,76,15,ink)
    cube(d,235,415,80,40,25,'#ab4826',35,'#793522');r(236,419,78,6,gold);r(269,a+16,13,17,ink);r(271,a+17,9,12,gold)
    for j in range(3):star(248+32*j,a-18+7*sin(5*t+j),4,gold)
    x=94-3*ease(0,1.8)+81*ease(3.84,4.85)+23*ease(5.42,6.33)-85*ease(6.34,7.21)
    y=224+99*ease(0,1.86)+42*ease(5.3,6.35)-28*ease(6.38,7.32)+6*sin(t*5)
    lean=-54+42*ease(0,2)-26*ease(3.77,4.25)+36*ease(4.33,5)+18*ease(6.32,7)-15*ease(7,8)
    human(x,y,6.15+1.5*ease(6.55,7.62),'shell' if swap else 'dive',.69*sin(t*9),.14+.58*ease(5.8,6.32),lean,t>7.15)
    if t<1.85:
        label('Is that GOLD?',86,38,gold,angle=3)
    elif t<4.67:
        label('Armor Notifier',76,30,mint);label('Helmet almost broke!',133,23,ivory,'#902342')
        if not swap:
            for j in range(2):
                xx=218+j*79;r(xx-34,213,69,70,ivory if j==0 else ink);r(xx-30,217,61,62,'#262342');item(xx,247,6,'shell' if j else 'dive');r(xx-23,270,46 if j else 4,4,mint if j else red)
        else:glints(x+25,y-79,ease(3.8,4.66))
    if t>6.45:
        for j in range(8):
            m=ease(6.45+j*.14,7.55+j*.14);xx=278+(249+66*sin(j*2.3+t*2)-278)*m;yy=398-(168-j*25+10*sin(j+t*6))*m
            if m:item(xx,yy,4+j%3,'fish')
        if 7.48<t<9.65:label('Gold…fish.',96,44,gold,angle=-4)
    hot(False,swap)
def escape():
    hat=t>=4.07
    if t<6.42:
        m=ease(4.83,6.62);x=58+55*ease(0,1.8)+282*m;y=357+5*sin(t*8)-abs(25*sin(m*10))
        run=sin(t*10)*(.83 if t<1.82 or m else .16);hand=.16+.48*ease(2.6,3.2)-.48*ease(3.35,3.83)
        human(272+68*ease(4.35,5.33),363,5.95,'watch',.17*sin(t*6),.66*(1-ease(4.15,4.75)),0,hat,True)
        for i in range(6):
            yy=round(193-194*ease(4.29,5.45));xx=147+i*20;r(xx,yy,9,246,ink);r(xx+2,yy,4,240,'#76668a')
        for off in [47,201]:r(145,yy+off,115,11,ink);r(146,yy+off,113,4,'#a095aa')
        human(x,y,6.7,'hat' if hat else 'king',run,hand,-6+sin(t*7)*2,hat)
        if t<1.96:
            label('Хочу на рыбалку…',74,29,ivory,angle=3)
            if t>.72:label('А вдруг узнают?',142,23,ink,gold)
        elif t<4.95:
            r(208,45,136,193,ink);r(211,48,130,187,mint);r(214,51,124,181,'#281b4b');label('Paper Doll',73,18,mint,x=276)
            human(276,164+(y-357)*.55,3.65,'hat' if hat else 'king',run,hand,-6+sin(t*7)*2,hat)
            label('Ой, корона!' if not hat else 'Так лучше.',114,23,gold,x=105,angle=3,limit=178)
            if hat:glints(115,249,ease(4.07,4.95))
        else:label('Проходи, рыбак!',104,29,ink,ivory,angle=-3)
    else:
        pull=ease(7.56,8.33);cast=ease(6.42,7.09);q=sin(t*6)
        human(88-10*pull,351+q*3,7,'hat',.08*q,.41+pull*.19,9*pull,t<7.7)
        ax,ay=168+9*pull,361-29*pull+3*q;bx,by=round(165+91*cast-58*pull),round(174+105*cast-86*pull)
        d.line((ax,ay,bx,by),ink,11);d.line((ax,ay,bx,by),'#ee9e41',5)
        xx=round(206+80*cast-20*pull);yy=round(298+154*cast-203*pull+4*q-57*sin(pi*cast))
        d.line((bx,by,xx,yy),ivory,2);r(xx-5,yy-7,11,14,red);r(xx-5,yy,11,6,ivory)
        if t>7.58:
            item(xx,yy+32,10,'crown');star(xx+25,yy+4,6,gold)
            for j in range(10):r(xx+(j-5)*13,450-86*sin(pi*pull)*(j%4+1)/4,5,6,mint)
        if 8.17<t<9.65:label('Опять?!',94,46,gold,angle=-4)
    hot(True,hat)
def frame(ru,f):
    global t,im,d
    t=f/60;im=scenes[0 if not ru else (1 if t<6.42 else 2)].copy();d=ImageDraw.Draw(im)
    for i in range(34):
        x=(i*53+8*sin(i+t))%360;y=(i*67-t*21)%470
        if i%5==0:star(x,y,2,ivory if ru else mint)
        else:r(x,y,2,2,ivory if ru else mint)
    (escape if ru else dive)()
    if t>=9.65:
        dy=round(14*(ease(9.65,9.98)-1));label('Paper Doll' if ru else 'Armor Notifier',50+dy,21,mint);label('Phaze Client',101+dy,42,ivory,angle=3);label('Скачать на Modrinth' if ru else 'Get it on Modrinth',158+dy,22,ink,gold if ru else mint,angle=-2)
    return im
times=[.95,2.58,3.24,4.29,5.52,6.2,6.96,7.95,8.65,10.4]
if 'preview' in sys.argv:
    for ru in [0,1]:
        page=Image.new('RGB',(1080,768))
        for i,time in enumerate(times):page.paste(frame(ru,int(time*60)).resize((216,384)),(216*(i%5),384*(i//5)))
        page.save(('RU01' if ru else 'EN01')+'.png')
    sys.exit()

def music(ru,name):
    rate=48000;pcm=np.zeros((rate*12,2));rng=np.random.default_rng(911+ru)
    def hit(time,hz,length,amp,sweep=0,pan=0,noise=0):
        i=int(time*rate);out=pcm[i:i+round(rate*length)];a=np.arange(len(out))/rate
        phase=2*pi*a*(hz+sweep*a/length*.5)
        v=np.sin(phase)+.3*np.sin(2*phase)+.1*np.sin(4.01*phase)
        if noise:v=(1-noise)*v+noise*rng.normal(size=len(a))
        v*=amp*np.minimum(1,a*490)*np.exp(-4*a/length)*np.minimum(1,(length-a)*260)
        out+=v[:,None]*[1-pan,1+pan]
    def note(time,key,duration,amp,pan=0):hit(time,440*2**((key-69)/12),duration,amp,0,pan)
    beat=.32 if ru else .48
    for j in range(38 if ru else 25):
        at=j*beat;root=([50,45,46,48,50,55,48,53,46,53] if ru else [45,41,50,43,48,41,48])[j//4]
        third=3 if root in [50,45,55] else 4
        note(at,root+(7 if j%2 and ru else 0)-12,beat*1.2,.21)
        hit(at,144,.14,.18,-110)
        hit(at+beat*.5,4400,.09,.044,1100,.4,.91)
        if j%2:hit(at,226,.14,.09,-78,-.15,.62)
        for k,offset in enumerate([0,third,7]):note(at+(.12 if ru else k*.095),root+12+offset,.22 if ru else .84,.072,(k-1)*.26)
        if 1.8<at<2.3 or 7.55<at<8.26:continue
        n=root+12+([12,7,third,7,14,12,7,0] if ru else [7,14,12,third,7,12,19,14])[j%8]
        note(at,n,.28 if ru else .74,.13);note(at+.18,n,.42,.046,.35)
    if ru:
        for j in [0,1,2,3,4,13,14,15,16]:hit(.12+j*.374,142,.12,.23,-60,-.11,.48)
        hit(1.96,930,.38,.26,-770);hit(2.13,520,.36,.2,-350)
        hit(4.07,734,.31,.26,420);hit(4.21,980,.26,.18,260)
        for j in range(8):hit(4.31+j*.132,169+j*23,.19,.15,64,.38,.52)
        hit(6.48,480,.6,.16,-430,.16,.65);hit(7.09,780,.21,.27,-560,.46)
        hit(7.59,133,.85,.23,930,.4,.46);hit(8.17,1120,.23,.22,-880);hit(8.36,610,.51,.26,-470)
    else:
        for j in range(47):hit(.04+j*.253,320+rng.integers(180),.18,.074,386,rng.uniform(-.6,.6))
        for at in [1.85,2.07]:hit(at,914,.34,.29);hit(at+.036,1371,.26,.12)
        hit(3.8,330,.22,.28,440);hit(3.92,640,.36,.2,240)
        for j in range(10):hit(4.59+j*.093,450+j*63,.21,.11,335)
        hit(6.32,182,.28,.24,490,.41,.21);hit(6.64,108,.23,.24,-42,.35,.35)
        for j in range(8):hit(6.45+j*.14,618+j*60,.18,.16,320,.38)
        hit(7.49,650,.42,.17,-480);hit(7.79,310,.54,.21,-164)
    for j in range(4):note(9.65+j*.085,([65,69,72,77] if ru else [72,76,79,84])[j],.79,.2)
    pcm[-12000:]*=np.linspace(1,0,12000)[:,None]
    with wave.open(name+'.wav','wb') as w:
        w.setparams((2,2,rate,0,'NONE',''));w.writeframes((np.tanh(1.65*pcm)*30000).astype('<i2').tobytes())

for ru,name in enumerate(['EN01','RU01']):
    if len(sys.argv)>1 and name not in sys.argv:continue
    music(ru,name);file=str(OUT/(name+'.mp4'))
    cmd=['ffmpeg','-y','-v','error','-filter_threads','2','-f','rawvideo','-pix_fmt','rgb24','-s','360x640','-r','60','-i','-','-i',name+'.wav','-vf','scale=1080:1920:flags=neighbor','-c:v','libx264','-preset','veryfast','-threads','2','-crf','15','-pix_fmt','yuv420p','-c:a','aac','-b:a','224k','-movflags','+faststart',file]
    with subprocess.Popen(cmd,stdin=subprocess.PIPE) as proc:
        for f in range(720):proc.stdin.write(frame(ru,f).tobytes())
        proc.stdin.close();assert proc.wait()==0
    subprocess.run(['ffprobe','-v','error','-show_entries','stream=codec_name,width,height,avg_frame_rate,duration,nb_frames,channels','-of','compact',file],check=True)
    sel='+'.join('eq(n\\,%s)'%round(i*60) for i in times)
    subprocess.run(['ffmpeg','-y','-v','error','-threads','2','-filter_threads','2','-i',file,'-vf',f'select={sel},scale=216:384,tile=5x2','-frames:v','1',name+'.png'],check=True)

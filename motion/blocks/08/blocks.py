# /// script
# dependencies = ["numpy", "pillow"]
# ///
"""uv run blocks.py [preview|EN|RU]. No argument renders both films."""
from pathlib import Path
from functools import lru_cache as cache
import sys, subprocess, random, wave, math
from math import sin,cos,pi
import numpy as np
from PIL import Image, ImageDraw, ImageFont, ImageColor, ImageEnhance

home=Path(__file__).resolve().parent
out=home.parents[1]/'out/blocks'
out.mkdir(parents=True,exist_ok=True)
ink='#151430';white='#fff8da';mint='#55ffdd';gold='#ffcf49';pink='#ff5275'
def r(a,b):return min(1,max(0,(t-a)/(b-a)))
def e(a,b):
    u=r(a,b);return u*u*(3-2*u)
def rect(x,y,w,h,c):
    x,y=round(x),round(y);D.rectangle((x,y,x+round(w)-1,y+round(h)-1),c)
def paste(im,x,y):screen.paste(im,(round(x),round(y)),im)
@cache(None)
def face(n,mono):return ImageFont.truetype('C:/Windows/Fonts/'+('courbd.ttf' if mono else 'ariblk.ttf'),n)
def txt(x,y,s,n,c=white,b=2,width=326,mono=False):
    while face(n,mono).getlength(s)>width:n-=1
    f=face(n,mono);l,u,h,v=f.getbbox(s);x=round(x-(l+h)/2);y=round(y-(u+v)/2)
    if b:D.text((x,y+b+1),s,ink,f,stroke_width=b)
    D.text((x,y),s,c,f,stroke_width=b,stroke_fill=ink)
def panel(x,y,w,h,col=ink):
    rect(x-w/2-2,y-h/2-2,w+4,h+5,ink);rect(x-w/2,y-h/2,w,h,col)
def speech(x,y,s,w):
    panel(x,y,w,36,white);D.polygon([(x-6,y+18),(x-6,y+30),(x+7,y+18)],ink);D.polygon([(x-4,y+17),(x-4,y+25),(x+4,y+17)],white);txt(x,y,s,20,ink,0,w-10)

# Each sprite has three orthographically projected faces, with a pixel grid per face.
colors={'snow':'#e6f6ff','ice':'#75c8eb','blue':'#3585f5','dirt':'#935539','grass':'#82ce48','wood':'#bf7336','log':'#76422e','leaf':'#217479','pink':'#fb6f9d','gold':'#ffc640','stone':'#697192','cake':'#e2945c','roof':'#b43860','pane':'#7df5ec'}
@cache(None)
def texture(mat,top=False):
    rng=random.Random(mat+str(top));im=Image.new('RGB',(16,16),colors[mat]);p=ImageDraw.Draw(im)
    for y in range(16):
        for x in range(16):
            base=mat
            if mat=='grass' and not top and y>rng.randint(2,5):base='dirt'
            if mat=='cake' and (top or y<rng.randint(5,8)):base='snow'
            k=rng.randrange(-20,21)
            if mat in ('ice','blue','pane'):
                k//=2
                if (x+y)%11 in (0,1) and x%9<6:k+=46
                if x==0 or y==0:k+=65
            if mat in ('wood','roof'):k+=(14 if y%4==1 else -34 if y%4==0 or (x+y//4*7)%16==0 else 0)
            if mat=='log':k+=(-22,10,0,-8)[x%4]
            if mat=='snow':k//=2
            p.point((x,y),tuple(max(0,min(255,v+k)) for v in ImageColor.getrgb(colors[base])))
    if mat=='cake' and top:
        for x,y in [(2,2),(12,3),(6,6),(10,12),(2,12)]:p.rectangle((x,y,x+2,y+2),'#ee2448')
    return im
@cache(None)
def prism(mat,w,h,dx,dy,who=0):
    if mat in colors:front=texture(mat);top=texture(mat,True);side=front
    else:
        skin=['#ffaa72','#ba694c','#ffbe82'][who];hair=['#422242','#291c36','#8e3632'][who];coat=['#fb434a','#23d4bd','#8649ed'][who];trim=[gold,'#acfafa','#ff8ada'][who]
        pal=dict(s=skin,h=hair,c=coat,t=trim,w=white,k=ink,b='#344579',d='#252651',p='#e77c62',m=mint)
        rows={'head':['ccttttcc/cccccccc/hhhhhhcc/hshssshh/sspssssh/swkswkss/pssssss p/ssh hsssh'.replace(' ',''), 'hhhhhhhh/hhhhhhht/hhhshhh h/hhsssssh/hssssssh/hwksswkh/pssssssp/ssh hhssh'.replace(' ',''),'hhhhhhhh/hhhhhhhh/hhshhhsh/hssssssh/hssssssh/hwksswkh/hpsss sph/hsshhssh'.replace(' ','')][who],
              'body':'ccttttcc/cccttccc/cwccccwc/cwccccwc/cwccccwc/cccccccc/cccctccc/cccccccc/ccddddcc/cddddddc/dddddddd/ddttdddd',
              'arm':'cccc/cttc/cccc/ccct/cccc/cccc/cttt/tttt/cccc/ssss/ssss/psss',
              'leg':'dddd/bbbb/bbbd/dbbd/dbbb/bbbb/bbdb/bbbb/dddd/ccct/cccc/wwww'}[mat]
        a=rows.split('/');front=Image.new('RGB',(len(a[0]),len(a)))
        front.putdata([ImageColor.getrgb(pal[j]) for j in rows if j!='/']);top=Image.new('RGB',(1,1),pal[rows[0]]);side=front
        if mat=='head':
            side=Image.new('RGB',(8,8),hair);q=ImageDraw.Draw(side);q.rectangle((0,4,2,6),skin);q.rectangle((0,5,1,5),'#da7353')
            if who==0:q.rectangle((0,0,7,1),coat);q.rectangle((4,0,5,1),gold)
    img=Image.new('RGBA',(w+dx,h+dy))
    def shade(src,size,value):return ImageEnhance.Brightness(src.resize(size,Image.Resampling.NEAREST)).enhance(value)
    # Stagger columns and rows to retain hard pixel edges along the oblique axis.
    roof=shade(top,(w,dy),1.11);wall=shade(side,(dx,h),.66)
    for j in range(dy):img.paste(roof.crop((0,j,w,j+1)),(round(dx*(1-j/dy)),j))
    for i in range(dx):img.paste(wall.crop((i,0,i+1,h)),(w+i,round(dy*(1-(i+.5)/dx))))
    img.paste(shade(front,(w,h),.92 if mat in colors else 1),(0,dy));return img
def block(x,y,mat='grass',w=48,h=48,dx=19,dy=11):paste(prism(mat,w,h,dx,dy),x,y-dy)
def player(x,y,z,who=0,walk=0,arm=0,sit=False,left=False,nod=0):
    # Shoulder and hip joints are two pixels inside the 4x12 limb texture.
    def part(mat,i,j,angle=0):
        w,h={'head':(8,8),'body':(8,12),'leg':(4,12),'arm':(4,12)}[mat]
        a=prism(mat,w*z,h*z,(3 if mat=='head' else 2)*z,(2 if mat=='head' else 1)*z,who)
        if mat=='head':a=a.transpose(Image.Transpose.FLIP_LEFT_RIGHT)
        if left:a=a.transpose(Image.Transpose.FLIP_LEFT_RIGHT);i=-i;angle=-angle
        angle=round(angle);cx=a.width/2;cy=a.height-h*z+2*z
        if angle:
            pad=14*z;s=Image.new('RGBA',(pad*2,pad*2));s.paste(a,(round(pad-cx),round(pad-cy)));a=s.rotate(angle);cx=cy=pad
        paste(a,x+i*z-cx,y+j*z-cy)
    if who or arm<22:part('arm',5,-22,(-48+walk*20) if sit else -walk*38-arm*.85)
    part('leg',2,-10,78 if sit else -walk*42);part('leg',-2,-10,91 if sit else walk*42)
    part('body',0,-22);part('arm',-5,-22,48+walk*28 if sit else walk*38+arm)
    part('head',.25,-30+nod)
@cache(None)
def sky(ru):
    cs=['#331e69','#a14aaa','#ff887b','#ffdc83','#a5ddf3'] if ru else ['#100e3e','#343496','#745ee0','#ed97d5','#9dedff']
    ar=np.array([np.interp(np.arange(640),[0,155,278,390,639],v) for v in zip(*map(ImageColor.getrgb,cs))]).T
    return Image.fromarray(np.uint8(np.clip(ar[:,None,:]+np.random.default_rng(11).normal(0,1,(640,360,1)),0,255)))
def backdrop(ru,pan=0,climb=0):
    rng=random.Random(9)
    for j in range(65):
        x,y=rng.randrange(360),rng.randrange(220);rect(x,y,2,2,white)
        if sin(j+4*t)>.89:rect(x-2,y,6,1,white);rect(x,y-2,1,6,white)
    for w,c in [(84,'#ffb379' if ru else '#9989fd'),(70,'#ffda89' if ru else '#bcc6ff'),(56,white)]:rect((71 if ru else 282)-w/2,247-w/2+climb*.07,w,w,c)
    for j in range(11):
        x=(rng.randrange(560)-pan*.07-t*6)%560-140;y=170+rng.randrange(178)+climb*.38
        rect(x,y,106,8,'#ffb091' if ru else '#bf9be4');rect(x+34,y-10,54,10,'#ffd0a7' if ru else '#ebccf9')
    for k,c in enumerate(['#bb5483','#75366b','#352750'] if ru else ['#7860ac','#433891','#262764']):
        for j in range(10):
            x=(j*80-pan*(.08+k*.11))%800-150;y=273+k*55+rng.randrange(65)+climb*.55
            for i in range(8):rect(x-i*13,y+i*14,22+i*26,15,white if i<2 and not ru else c)
            rect(x-91,y+110,204,300,c)
def tree(x,y,mat):
    block(x,y-103,'log',21,107,9,5)
    for k in range(3):block(x-39+12*k,y-95-k*32,mat,93-24*k,40,21,13)
    if mat=='leaf':block(x-15,y-169,'snow',45,12,21,13)
def bar(ru,sel,count=0):
    panel(180,554,272,32,'#494357')
    for i in range(9):
        x=46+i*30;rect(x,540,28,28,'#26243c')
        if i==sel:rect(x-3,537,34,34,white);rect(x,540,28,28,'#50506a')
        mat=(['wood','grass','pink','log','stone','pane','gold'] if ru else ['wood','ice','blue','snow','log','gold','stone'])[i%7]
        if i<7:block(x+3,547,mat,16,16,5,4)
        if i==0 and ru:txt(x+21,562,str(count),12,white,1)
    for j in range(10):
        x=45+j*13;rect(x,520,10,6,pink);rect(x+2,526,6,2,pink);rect(x+4,528,2,2,pink);rect(x+4,520,2,2,ink);rect(x+1,521,2,2,white)
        x=190+j*13;rect(x,520,9,7,'#de7333');rect(x+3,518,7,5,gold);rect(x,527,3,3,white)
    rect(45,533,270,3,ink);rect(45,533,190,2,'#adff5d')
def finish(ru):
    h=round((1-e(9.5,9.85))*-235)
    txt(180,83+h,'PHAZE',57,white,4);txt(180,138+h,'CLIENT',52,gold if ru else mint,4)
    panel(180,196+h,268,43,mint);txt(180,196+h,'Скачать на Modrinth' if ru else 'Get it on Modrinth',22,ink,0,254)
def sparks(at,x,y,amount=36,snow=False):
    rng=random.Random(50);u=t-at
    if 0<=u<1.5:
        for j in range(amount):
            dx=rng.uniform(-210,210);dy=rng.uniform(60,370);c=rng.choice([mint,pink,gold,white]);s=rng.randrange(3,10)
            rect(x+u*dx,y-u*dy+290*u*u,s,s if snow else 4,white if snow else c)

def boat(x,y):
    stroke=sin(t*11)
    block(x-69,y-36,'wood',137,28,26,14);rect(x-58,y-37,116,19,'#6e3931')
    player(x-9,y+13+3*stroke,6,walk=stroke,sit=True,nod=sin(t*7)*.3)
    block(x-83,y-21,'wood',166,27,18,10);block(x-71,y+6,'log',141,8,8,4)
    block(x-85,y-32,'wood',20,21,17,10);block(x+64,y-32,'wood',20,21,17,10)
    xo=x-65+33*stroke;yo=y+22-11*stroke
    D.line((x-13,y-45,xo,yo),ink,10);D.line((x-13,y-45,xo,yo),'#efac5d',6);block(xo-12,yo-6,'wood',24,12,6,3)
def trophy(x,y):
    for i in (-1,1):
        rect(x+i*25-10,y-43,20,20,gold);rect(x+i*25-6,y-39,12,12,ink)
    block(x-24,y-45,'gold',45,28,7,5);block(x-9,y-17,'gold',16,16,5,3);block(x-24,y-4,'log',45,8,7,4);txt(x,y-32,'1',21,ink,0)
def ice():
    a=r(0,2.2);b=r(3.52,6.10);speed=10+29*a+33.48*b
    v=min(t,7.32);p=12*(10*v+29*(1.1*a*a+max(0,v-2.2))+33.48*(1.29*b*b+max(0,v-6.1)))
    backdrop(False,p);cross=e(3.46,4.08)
    for i in range(5):
        xx=(i*286-p*.42)%1430-170;tree(xx,412,'leaf')
    for j in range(12):
        x=(j*54-p)%648-127
        block(x+88,410,'snow',54,52,31,17)
        block(x+42,445,'ice',54,39,54,35)
        block(x-12,480,'blue',54,62,54,35)
        block(x-12,542,'stone',54,62,54,9);block(x-12,604,'blue',54,49,13,5)
    if t<7.32:
        for j in range(18):
            k=(j*.174+t*2)%1;rect(124-182*k,418+cross*36+(j%6)*4-40*sin(k*pi),4+j%3,4,white)
    for j in range(70):
        rect((j*79-p*.13)%360,(j*127+42*t)%490,3,3,white)
    # Checkered timing gate and a deep snowbank beyond it.
    gate=155+(6.12-t)*860
    if -95<gate<430:
        block(gate,267,'log',16,144,9,5)
        for j in range(6):
            for k in range(4):rect(gate+j*12,268+k*11,12,11,white if (k+j)%2 else ink)
    hit=7.32;snow=211+max(0,hit-t)*715
    for j in range(4):
        for k in range(2+(j%2)):block(snow+j*51,407-k*51,'snow',51,51,23,15)
    if t<hit:boat(146+20*cross+16*e(6.3,hit),415+cross*36+2*sin(t*17))
    else:
        u=e(7.79,8.41);player(150,565-130*u,6,arm=28*u,nod=.32*sin(t*8))
        block(110,363-130*u,'snow',64,13,19,12)
        if u>.2:
            rect(174,439-u*134,50,19,'#cc243d');rect(181,439-u*134,7,19,gold);rect(221,433-u*134,17,21,'#ffaa72')
            trophy(232,428-u*132)
        rect(93,470,116,56,'#b6d7ef')
        for j in range(6):block(31+j*54,423+(j%2)*18,'snow',54,60,19,12)
        block(84,384,'snow',54,54,20,12);block(190,398,'snow',54,54,20,12)
        block(32,414,'wood',80,23,14,7)
    sparks(7.32,180,405,96,True);sparks(8.35,174,268,46)
    if t<1.95:
        txt(180,89,'ICE BOAT',49,white,3);txt(180,142,'RECORD',48,mint,3);panel(180,203,196,47);txt(180,203,'70.00 m/s',32,gold,0,188,True)
    elif t<6.13:
        txt(180,85,'Movement Speed',32,white,2);panel(180,147,232,63);txt(180,147,f'{speed:.2f} m/s',38,mint if speed>70 else gold,0,220,True)
        if 2.28<t<3.6:speech(223,212,'Blue ice!',131)
    elif t<7.68:
        txt(180,102,'NEW RECORD!',41,gold,3);txt(180,167,'72.48 m/s',44,white,3)
    elif t<9.5:speech(176,136,'Nailed it.',142)
    else:finish(False)
    bar(False,1 if t<3.46 else 2 if t<7.32 else 5)

def cabin(y):
    for j in range(5):
        for k in range(3):block(153+j*48,y-49*(k+1),'log' if j in (0,4) else 'wood',48,49,17,10)
    block(211,y-123,'log',111,108,15,8);block(218,y-112,'pane',98,92,8,5)
    rect(264,y-113,7,94,'#743c27');rect(218,y-71,98,6,'#743c27')
    for j in range(4):block(127+29*j,y-147-27*j,'roof',268-58*j,27,25,14)
    for j in range(5):
        block(138+48*j,y,'grass',48,48,24,15)
        if 0<j<4:block(138+48*j,y+48,'dirt',48,48,24,11)
    block(234,y+96,'stone',48,48,20,10)
    for j in range(9):
        x=147+25*j;dy=round(14*sin(j*pi/8));rect(x,y-141+dy,23,2,ink);rect(x+5,y-139+dy,9,12,[gold,mint,pink][j%3]);rect(x+7,y-139+dy,4,8,white)
def base():
    # Jump, place plank midair, land. Twelve placements take Y from 64 to 76.
    phase=12*r(2.06,6.62);n=int(phase);f=phase-n;placed=n+int(f>=.52)
    climb=phase*48;backdrop(True,0,climb)
    ground=453+climb;where=ground-576;px=124-33*e(1.6,2.06)+39*e(6.65,7.34)
    if ground<830:
        tree(268,ground-18,'pink');tree(10,ground-22,'pink')
        for j in range(10):
            for k in range(5):block(48*j-48,ground+48*k,'grass' if k==0 else 'dirt')
    for j in range(placed):block(59,ground-48*(j+1),'wood')
    jump=4*f*(1-f);py=449-39*jump-36*sin(pi*r(6.65,7.34));run=sin(16*t) if 1.6<t<2.06 or 6.65<t<7.34 else jump*.59
    cabin(where)
    if where>60:
        wave=116+34*sin(t*13);player(269,where-9-26*abs(sin((t-7)*6))*(t>7),5,2,arm=wave,left=True)
        block(161,where-41,'log',45,42,23,14)
        delivery=e(7.18,8.36)
        if t>=6.55:block(px+18+(155-px-18)*delivery,py-99+26*delivery-28*sin(pi*delivery),'cake',61,30,21,13)
        if t>8.36:
            for j in range(3):
                tip=e(8.36+j*.13,8.98+j*.13)
                rect(243-91*tip,where-88-65*sin(pi*tip),14,11,gold)
                rect(245-91*tip,where-87-65*sin(pi*tip),10,3,white)
    if 2.1<t<6.9:
        for j in range(6):
            cx=139+int(250*e(6.17+j*.033,6.64+j*.044))
            cy=where-300+j*53
            rect(cx,cy,252,55,'#ffcea8' if j<5 else '#ffa7a4')
            rect(cx-12*(j%3),cy,49,53,'#ffcea8' if j<5 else '#ffa7a4')
            rect(cx+55*(j%4),cy+8,83,8,'#ffe5bf')
    player(px,py,5,1,run,arm=jump*34+(108+22*sin(t*15))*e(8.52,8.84),nod=.35*sin(t*6)+1.4*sin(pi*r(8.1,8.6)))
    if not 1.86<t<6.55 and where<=60:block(px+18,py-99,'cake',61,30,21,13)
    if 1.86<t<6.55:block(px+15+8*jump,py-65+7*jump,'wood',26,26,12,8)
    if t<2.05:
        txt(180,85,'Доставка торта',38,white,3);panel(180,159,260,71);txt(180,142,'Лика',18,pink,0);txt(180,172,'X 8   Y 76   Z 12',23,white,0,248,True)
        speech(126,234,'Я на месте!',160)
    elif t<6.94:
        txt(180,79,'Координаты',35,white,3);panel(180,148,254,54);txt(180,148,'X 8     '+ ' '*5 +'Z 12',23,white,0,238,True);txt(170,148,f'Y {64+placed}',24,mint if placed==12 else gold,0,83,True)
        if t<3.85:speech(204,217,'Выше! До 76!',183)
    elif t<9.5:
        txt(180,86,'Чаевые',43,white,3);txt(180,137,'за подъём!',43,gold,3)
    else:finish(True)
    for start,x in [(7.01,73),(7.32,269),(8.56,178),(9.96,331),(10.4,23)]:sparks(start,x,275,44)
    bar(True,0 if t<6.63 else 6,12-placed)
def frame(ru,time):
    global t,screen,D
    t=time;screen=sky(ru).copy();D=ImageDraw.Draw(screen)
    (base if ru else ice)()
    if t<9.5:txt(180,28,'P   PHAZE CLIENT',13,white,1)
    return screen
def preview():
    im=Image.new('RGB',(1296,1536))
    for i in range(2):
        for j,s in enumerate([.35,1.83,2.5,3.91,5,5.9,6.44,7.2,7.61,8.3,9.2,10.85]):im.paste(frame(bool(i),s).resize((216,384)),(216*(j%6),384*(2*i+j//6)))
    im.save(home/'preview.png')
def soundtrack(ru):
    sr=48000;mix=np.zeros(12*sr);rng=np.random.default_rng(25)
    def sound(a,h,d,v,end=None,style='ping'):
        i=int(a*sr);x=np.arange(min(len(mix)-i,int(sr*d)))/sr;u=x/d
        phase=2*pi*x*(h+.5*u*((end or h)-h))
        sig=np.sin(phase)+.22*np.sin(2*phase)+.16*np.sin(3*phase)
        if style=='buzz':sig=np.tanh(2.6*sig)
        if style=='noise':sig=rng.normal(0,.56,len(x))
        mix[i:i+len(x)]+=v*sig*np.minimum(x*350,1)*(1-u)**(1 if style=='buzz' else 2)
    def key(at,midi,v=.1,d=.32,style='ping'):sound(at,440*2**((midi-69)/12),d,v,style=style)
    step=.19 if ru else .15
    for i in range(int(12/step)):
        a=step*i
        if (6.38<a<6.9 if ru else 7.24<a<8.15):continue
        root=([53,48,50,46,53,48,53,53] if ru else [40,43,38,45,40,43,38,45,40,40])[i//8]
        chord=3 if root in (40,50) else 4
        offset=([12,19,24,19,24+chord,19,24,12+chord] if ru else [12,24,19,12,19,24+chord,24,19])[i%8]
        if i%8!=7:key(a,root+offset,.125 if ru else .075,.49 if ru else .25,'ping' if ru else 'buzz')
        if i%4==0:
            key(a,root-12 if ru else root,.22,.59);sound(a,145,.19,.18,44)
        if i%4==2:sound(a,0,.15,.095,style='noise');sound(a,193,.1,.09,110)
        if i%2:sound(a,0,.05,.045,style='noise')
    if ru:
        for j in range(12):
            a=2.06+(j+.52)*.38;sound(a,220+j*10,.105,.2,89);sound(a,0,.09,.1,style='noise');key(a+.03,60+j,.102,.23)
        for j in range(5):key(6.78+.079*j,[65,69,72,77,81][j],.17,.74)
        sound(8.32,0,.45,.18,style='noise')
        for a in [7.01,7.32,8.56,9.96,10.4]:sound(a,980,.13,.105,140);sound(a,0,.32,.13,style='noise')
    else:
        for i in range(25):
            a=i*.29;sound(a,0,.32,.043+i*.0016,style='noise');sound(a,240+i*8,.112,.037,110)
        sound(3.48,205,.65,.11,1050);sound(5.88,480,.24,.07,1420)
        for i in range(4):key(6.12+i*.088,[76,79,83,88][i],.15,.56)
        sound(7.32,108,.41,.42,27);sound(7.32,0,.64,.38,style='noise');sound(7.87,150,.45,.147,660)
        key(8.34,83,.22,.66);key(8.44,88,.17,.67)
    for j in range(3):key(9.54+j*.09,[72,76,79][j]+(5 if ru else 4),.14,.46)
    mix[-11520:]*=np.linspace(1,0,11520);path=home/('ru.wav' if ru else 'en.wav')
    with wave.open(str(path),'wb') as f:
        f.setparams((1,2,sr,0,'NONE',''));f.writeframes((np.tanh(mix*1.55)*29400).astype('<i2').tobytes())
    return path
def render(lang):
    ru=lang=='RU';audio=soundtrack(ru)
    command='ffmpeg -v error -y -f rawvideo -pix_fmt rgb24 -s 360x640 -r 60 -i - -i'.split()+[str(audio)]+'-filter_threads 2 -vf scale=1080:1920:flags=neighbor -c:v libx264 -threads 2 -preset veryfast -crf 15 -pix_fmt yuv420p -c:a aac -b:a 192k -movflags +faststart'.split()+[str(out/(lang+'08.mp4'))]
    with subprocess.Popen(command,stdin=subprocess.PIPE) as enc:
        for i in range(720):enc.stdin.write(frame(ru,i/60).tobytes())
        enc.stdin.close();assert enc.wait()==0
    audio.unlink()
if __name__=='__main__':
    if 'preview' in sys.argv:preview()
    else:
        for lang in sys.argv[1:] or ['EN','RU']:render(lang)

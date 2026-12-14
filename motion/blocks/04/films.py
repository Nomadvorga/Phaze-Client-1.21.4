"""Run py films.py stills | EN | RU | both. Requires Pillow, numpy and ffmpeg."""
from pathlib import Path
from functools import lru_cache as cache
from math import sin,cos,pi,ceil
from PIL import Image,ImageDraw,ImageFont,ImageColor
import numpy as np
import wave,random,subprocess,sys

here=Path(__file__).resolve().parent
output=here.parents[1]/'out'/'blocks'
dark='#21152d';cream='#fff5d6';yellow='#ffe256';aqua='#57ffdf';hot='#ff6238'
def s(t,a,b):
    k=min(1,max(0,(t-a)/(b-a)));return k*k*(3-2*k)
def jump(t,a,b):
    k=min(1,max(0,(t-a)/(b-a)));return 4*k*(1-k)
def r(x,y,w,h,c):
    x,y=round(x),round(y);pen.rectangle((x,y,x+round(w)-1,y+round(h)-1),c)
def poly(coords,c):pen.polygon([(round(x),round(y)) for x,y in coords],fill=c)
@cache(None)
def tone(c,l):return tuple(max(0,min(255,int(z*l))) for z in ImageColor.getrgb(c))
@cache(None)
def lettering(txt,n,c,outline,w):
    font=ImageFont.truetype('C:/Windows/Fonts/seguibl.ttf',n);x,y,X,Y=font.getbbox(txt)
    layer=Image.new('RGBA',(X-x+12,Y-y+14));d=ImageDraw.Draw(layer)
    if outline:d.text((6-x,9-y),txt,dark,font,stroke_width=3,stroke_fill=dark)
    d.text((6-x,5-y),txt,c,font,stroke_width=3 if outline else 0,stroke_fill=dark)
    if layer.width>w:layer=layer.resize((w,round(w*layer.height/layer.width)),1)
    return layer
def text(msg,y,n,c=cream,x=180,w=336,line=True):
    layer=lettering(msg,n,c,line,w);im.paste(layer,(round(x-layer.width/2),round(y-layer.height/2)),layer)
def say(msg,x,y,tip):
    w=lettering(msg,21,dark,False,275).width+12;x=min(350-w/2,max(10+w/2,x))
    poly([(x-14,y+12),(x+14,y+12),(tip,y+36)],dark);pen.rounded_rectangle((x-w/2,y-20,x+w/2,y+20),9,cream,outline=dark,width=3)
    poly([(x-8,y+13),(x+9,y+13),(tip,y+30)],cream);text(msg,y+1,21,dark,x,275,False)

# Local coordinate system: front pixels map to (u,v), depth recedes to the right.
def solid(x,y,w,h,z,c,light=1.28):
    dx,dy=z*.44,-z*.31
    poly([(x,y),(x+dx,y+dy),(x+w+dx,y+dy),(x+w,y)],tone(c,light))
    poly([(x+w,y),(x+w+dx,y+dy),(x+w+dx,y+h+dy),(x+w,y+h)],tone(c,.68));r(x,y,w,h,c)

@cache(None)
def block(kind,seed):
    base={'sand':'#e49448','rock':'#45314e','turf':'#945638','leaf':'#49a346','wood':'#945730','ore':'#542e43'}[kind]
    rng=random.Random(seed*97+ord(kind[0]));pic=Image.new('RGBA',(93,85));d=ImageDraw.Draw(pic)
    for side in range(3):
        for i in range(16):
            for j in range(16):
                c=base
                if kind=='turf' and (side==1 or j<3+int(sin(i*2)*2)):c='#63bd46'
                if kind=='ore' and (i+int(3*sin(j/2)))%10==3:c='#ff6a12'
                k=rng.choice([.86,.95,1,1,1,1.08,1.16]);k*=([1,1.39,.72][side])
                if kind=='wood':k*=.81+.16*(i%3)
                if i==0 or j==0:k*=.91
                def uv(a,b):return [(a*4,20+b*4),(a*4+1.75*b,20-1.25*b),(64+1.75*a,20-1.25*a+b*4)][side]
                d.polygon([uv(i,j),uv(i+1,j),uv(i+1,j+1),uv(i,j+1)],tone(c,k))
    return pic
def tile(x,y,kind,seed=0,size=64):
    pic=block(kind,seed%4)
    if size!=64:pic=pic.resize((round(size*93/64),round(size*85/64)),0)
    im.paste(pic,(round(x),round(y-size*20/64)),pic)

@cache(None)
def sky(desert):
    colors=['#1552a6','#43badd','#fff1ae','#ffb050','#de6951'] if desert else ['#1c1035','#5c204c','#ff6239','#ffb12b','#921332']
    pts=np.array([ImageColor.getrgb(c) for c in colors]);grid=np.stack([np.interp(np.arange(640),[0,155,290,393,640],v) for v in pts.T],axis=1)
    a=np.repeat(grid[:,None,:],360,axis=1);y,x=np.indices((640,360));dist=np.hypot(x-252,y-212)
    a+=np.exp(-dist[:,:,None]/62)*[100,70,66]+np.random.default_rng(16).normal(0,1.6,(640,360,1))
    back=Image.fromarray(a.clip(0,255).astype('uint8'));d=ImageDraw.Draw(back);rng=random.Random(37)
    d.rectangle((219,179,285,245),'#ffffcf' if desert else '#ffdc67')
    for i in range(22):
        x,y=rng.randrange(-80,360),rng.randrange(95,269);c='#ffefc4' if desert else '#fe7659'
        d.rectangle((x,y,x+rng.randrange(22,116),y+3),c)
    for j,c in enumerate(['#eea057','#d27641','#b95135'] if desert else ['#b63740','#782141','#421633']):
        for x in range(-45,380,48):
            y=rng.randrange(245,310)+j*44
            if not desert:y-=rng.randrange(12,115)
            for k in range(4):
                d.rectangle((x-k*12,y+k*18,x+36+k*12,640),c)
                d.rectangle((x-k*12,y+k*18,x+36+k*12,y+k*18+4),tone(c,1.22))
            if not desert:
                d.rectangle((x+8,y,x+15,450),'#ff5719');d.rectangle((x+9,y,x+11,450),'#ffa826')
    return back

def limb(x,y,angle,rows,far=False):
    # A 4x12 face and a four pixel side, pivoted about the joint.
    p=5;ca,sa=cos(angle),sin(angle)
    def uv(u,v,z=0):return (x+(u*ca+v*sa+.44*z)*p,y+(-u*sa+v*ca-.31*z)*p)
    for j,c in enumerate(rows):
        poly([uv(2,j),uv(2,j,4),uv(2,j+1,4),uv(2,j+1)],tone(c,.57))
        poly([uv(-2,j),uv(2,j),uv(2,j+1),uv(-2,j+1)],tone(c,.74 if far else 1))
        if j%3==1:poly([uv(-2,j),uv(-1,j),uv(-1,j+1),uv(-2,j+1)],tone(c,.69))
    return uv(0,11)

def player(x,y,t,desert,stride=0,lift=0,joy=False):
    skin,hair,shirt,mid,scarf=('#bc6842','#402034','#2067af','#3abcc3','#ffb539') if desert else ('#f29d69','#3b1d39','#1a937e','#40efba','#f95150')
    denim='#382f56';shoe='#231930';p=5;x-=5
    y+=abs(stride)*6+round(1.7*sin(t*6));feet=y
    leg=[denim]*6+['#594570',denim,shoe,shoe,scarf,shoe];arm=[shirt,mid,shirt,shirt,scarf,skin,skin,skin,hair,mid,hair,skin]
    limb(x+13,y-116,-stride*.94,arm,True)
    limb(x+10,y-59,stride,leg,True);limb(x-10,y-59,-stride,leg)
    solid(x-20,y-119,40,60,20,shirt);r(x-20,y-72,40,9,hair);r(x-5,y-72,10,9,yellow)
    r(x-10,y-101,20,25,tone(shirt,.8));r(x,y-109,5,38,mid);r(x+6,y-92,10,5,mid)
    r(x-20,y-119,40,10,scarf);r(x-8,y-110,15,6,scarf)
    for i in range(5):r(x-21-6*i,y-116+round(4*sin(i+t*10)),7,10,scarf)
    hand=limb(x-23,y-113,stride*.89*(1-lift)+lift*2.03,arm)
    # 8x8 face texture with matching sides, headband and layered bangs
    hx=x-19;hy=y-159
    solid(hx,hy,40,40,40,hair);r(hx+40,hy+11,8,14,tone(skin,.67))
    colors={'h':hair,'b':tone(hair,1.4),'s':skin,'n':tone(skin,.83),'e':dark,'w':'#fffcdf','a':mid,'f':scarf}
    face=['hhbbhhhh','hbhhhhbh','fffaafff','hshssssh','hwessewe','hnsssssn','hssnnsss','nssssssn']
    if joy or t%2.4<.08:face[4]='heesssee'
    if joy:face[6]='hsseeess'
    for j,row in enumerate(face):
        for i,c in enumerate(row):r(hx+i*p,hy+j*p,p,p,colors[c])
    poly([(hx+40,hy+10),(hx+58,hy-2),(hx+58,hy+3),(hx+40,hy+15)],tone(scarf,.75))
    return hand

def dog(x,y,t):
    fur='#fff1c7';patch='#aa552a'
    for i in range(4):solid(x+12+5*i,y-23-i*4+4*sin(t*17),7,8,5,patch)
    for i in [-12,10]:solid(x+i,y-16,8,16,10,fur)
    solid(x-15,y-32,36,23,18,fur);r(x+6,y-32,14,12,patch);solid(x-16,y-34,28,9,15,'#ff313a')
    solid(x-22,y-54,32,29,24,fur);r(x-22,y-54,12,17,patch)
    for i in [-23,3]:solid(x+i,y-64,8,12,9,patch);r(x+i+2,y-48,5,6,dark)
    solid(x-19,y-39,20,12,7,'#ffe5be');r(x-13,y-40,8,6,dark);r(x-12,y-30,6,7,'#ff7374')

def sparks(x,y,t,c):
    if 0<=t<.9:
        rng=random.Random(19)
        for i in range(27):r(x+t*rng.uniform(-124,124),y+t*rng.uniform(-220,-45)+180*t*t,4,5,rng.choice(c))

def icon(x,y,kind,p=2):
    rows,pal={
        'potion':(['..0000..','..0330..','..0220..','.022220.','02211220','02111120','01211110','.000000.'],[dark,'#ff6312',cream,yellow]),
        'steak':(['...0000.','..011110','.0112210','01121130','01211330','0111330.','033330..','.0000...'],[dark,'#e87639','#ffe291','#983634']),
        'bucket':(['00000000','01111110','02222220','03133310','.031310.','.031310.','.033330.','..0000..'],[dark,cream,'#1fcbff','#85879b']),
        'tree':(['..0000..','.011120.','01111220','02112220','.002200.','...03...','...03...','...00...'],[dark,'#91eb32','#289445','#984433']),
        'heart':(['.00..00.','02200110','02111110','01111110','.011110.','..0110..','...00...'],[dark,'#f93b51','#ffbc98']),
        'food':(['...0000.','..021110','..011110','..01110.','.00200..','0200....','00......'],[dark,hot,cream]),
    }[kind if kind not in ('empty','full') else 'food']
    if kind=='empty':pal=[dark,'#503649','#624f53']
    if kind=='full':pal=[dark,yellow,cream]
    for j,row in enumerate(rows):
        for i,k in enumerate(row):
            if k!='.':r(x+p*i,y+p*j,p,p,pal[int(k)])

def hotbar(t,desert):
    select=(0 if t<4.6 else 1 if t<6.1 else 2) if desert else int(t>=4.1)
    r(16,519,328,40,dark)
    for i in range(9):
        x=19+i*36;r(x,522,34,34,'#a69489');r(x+2,524,30,30,'#42384a')
        if select==i:pen.rectangle((x-2,520,x+35,557),outline=cream,width=3)
    for i,k in enumerate(['steak','bucket','tree'] if desert else ['potion','potion','steak']):
        if (desert and ((i==0 and t>4.38) or (i==2 and t>6.46))) or (not desert and (i==0 or (i==1 and t>5.23))):continue
        icon(24+36*i,527,k,3)
    for i in range(10):
        icon(16+16*i,499,'heart');icon(328-16*i,499,'food' if not desert or i<6 or t>=4.38 else 'empty')
    if desert:
        sat=max(0,4-int(t*1.7)) if t<4.38 else min(7,1+int((t-4.38)*17))
        for i in range(10):icon(328-16*i,480,'full' if i<sat else 'empty')
        text('Насыщение',486,18,yellow,95,160)

def lava(t):
    r(0,386,360,254,'#fa4317')
    for i in range(220):
        x=(i*79+t*(17+i%11))%395-30;y=386+(i*131)%254
        r(x,y,8+i%30,4+i%7,['#fe7825','#c92e1c','#ffb322','#ffcb46'][i%4])
    for i in range(44):
        x=(i*113+8*sin(i+t*2))%360;y=441-(i*107+63*t)%350;r(x,y,3+i%4,5,[yellow,hot,cream][i%3])
    cam=116*s(t,1,3.7)+59*s(t,5.25,6.63)-164*s(t,7,8.72)
    for k in range(4):
        for j in [-2,-1,0,1,2,5,6,7]:tile(j*64-cam-(41-41*s(t,1.1,3.45) if j>2 else 128*(1-s(t,8.24,8.74))),387+k*64,'ore' if k==1 else 'rock',k+j)
    x=49+182*s(t,1,3.7)+114*s(t,5.31,6.7)-285*s(t,7,8.72)-cam
    depth=56*(s(t,1.46,1.87)-s(t,5.87,6.57)+s(t,7,7.42)-s(t,8.25,8.72))
    y=378+depth-44*jump(t,1,1.82)-46*jump(t,5.84,6.6)-31*jump(t,7,7.5)-44*jump(t,8.11,8.72)
    lift=s(t,4.12,4.54)-s(t,5.2,5.47)
    run=1<t<3.71 or 5.35<t<6.63 or 7<t<8.72
    if 7<t<9.32:
        # Facing home, mirror only the player layer.
        global im,pen
        scene=im;im=Image.new('RGBA',scene.size);pen=ImageDraw.Draw(im)
    hand=player(x,y,t,False,.83*sin(t*16)*run,lift,t>6.66)
    if 7<t<9.32:
        hero=im.transpose(Image.Transpose.FLIP_LEFT_RIGHT);im=scene;pen=ImageDraw.Draw(im);im.paste(hero,(round(2*x-360),0),hero)
    if 4.1<t<5.23:icon(hand[0]-8,hand[1]-18+3*sin(31*t),'potion',4)
    if depth>22:
        r(x-42,y-18,84,19,'#ff6a16')
        for i in range(13):r(x-41+i*6,y-24+6*sin(11*t+i),8,8,yellow if i%2 else '#ffbe1b')
    for i in range(6):
        a=t*4.1+i*1.04;u=x+45*sin(a);v=y-27-((t*48+i*24)%138)
        pen.rectangle((u,v,u+6,v+6),outline=yellow,width=2)
    for a in [1.77,5.96,7.4,8.2]:sparks(x,414,t-a,[hot,yellow,cream])
    sparks(x,300,t-5.23,[yellow,cream,aqua])
    carry=s(t,6.54,6.99)-s(t,8.77,9.32)
    u=(317+50*s(t,1.1,3.45)-cam)*(1-carry)+x*carry if t<8.77 else x+91*(1-carry)+15*s(t,9.32,9.7)
    v=378*(1-carry)+(y-162)*carry-31*jump(t,6.54,6.99)-34*jump(t,8.77,9.32)-13*jump(t,9.54,10.04)
    dog(u,v-6*max(0,sin(t*9))*(t<6.5),t)
    if t<1.1:say('Hang on!',95,177,x)
    if 2.9<t<4.21:say('One more sip.',118,207,x)
    if 8.94<t<9.8:say('Good boy!',120,172,74)
    if t>=9.35:icon(112,256+5*sin(t*6),'heart',4)
    if t<2.45:
        text('MY PUP’S',75,46);text('TRAPPED!',122,52,yellow)
    elif t<6.55:
        text('Potion HUD',70,43,yellow)
        pen.rounded_rectangle((12,107,348,163),8,dark,outline='#ffb72c',width=3)
        icon(25,119,'potion',4);text('Fire Resistance',135,23,cream if t>5.23 or sin(12*t)>0 else '#ff8c48',155,193,False)
        text('0:0'+str(ceil(6-t)) if t<5.23 else '2:59',135,25,aqua if t>5.23 else yellow,299,82,False)
    elif t<9.8:text('HOLD TIGHT!',68,42,yellow)

def palm(x,y,k):
    for i in range(4):tile(x+i*k*4,y-(i+1)*32*k,'wood',i,32*k)
    for j in [0,-1]:
        for i in range(-2-j,3+j):tile(x+(i*36+7)*k,y+(-144+j*32+abs(i)*10)*k,'leaf',i+j,38*k)
def water(x,y,w,t):
    poly([(x,y),(x+32,y-23),(x+w+32,y-23),(x+w,y)],'#23dded');r(x,y,w,11,'#0089ca')
    for i in range(13):r(x+18+(i*57+22*t)%(w-27),y-18+i%9*2,12,2,cream if i%3 else '#0084ca')

def desert(t):
    cam=round(284*s(t,0,2.67));x=78+304*s(t,0,2.67)+41*s(t,4.6,5.46)-34*s(t,6,6.54)+88*s(t,7.2,7.86)
    x-=cam;y=393-38*jump(t,.6,1.14)-30*jump(t,1.7,2.17)-68*jump(t,7.2,7.92)+24*s(t,7.84,7.97)
    for i in range(-1,12):
        if i in (1,4,9):
            for k in range(2):tile(i*64-cam,374-k*48,'sand',i+k,48)
        for j in range(4):tile(i*64-cam,405+j*64,'sand',i+j)
    if t<2.62:
        back=im.copy();u=275-cam*.28
        palm(u,376,.76);water(u-48,380,113,t)
        for i in range(186,397,4):
            shift=round((3+15*s(t,1.95,2.6))*sin(33*t+i*.11));a=im.crop((0,i,360,i+4));im.paste(a,(shift,i))
            if (i*17%41)/41<s(t,1.98,2.62) or i%20==2:im.paste(back.crop((0,i,360,i+4)),(0,i))
    if 5.37<t:
        w=34+129*s(t,5.37,5.96);water(161,400,w,t)
    if t>=6.44:
        if t<7.04:icon(271,350,'tree',5)
        else:palm(267,390,.28+.72*s(t,7.04,7.38))
    eating=s(t,3.22,3.6)-s(t,4.37,4.59);placing=jump(t,5.02,5.78)+jump(t,6.12,6.74)
    run=t<2.58 or 4.66<t<5.31 or 7.2<t<7.86
    hand=player(x,y,t,True,sin(t*16)*.78*run,eating+.62*placing,t>7.1)
    if 3.16<t<4.38:icon(hand[0]-8,hand[1]-16+4*sin(33*t),'steak',4)
    if 4.6<t<5.42:icon(hand[0]-8,hand[1]-19,'bucket',4)
    if 5.36<t<5.85:r(179,326+135*(t-5.36),14,70-135*(t-5.36),'#24c7fd')
    if 6.04<t<6.45:icon(hand[0]+105*s(t,6.25,6.45),hand[1]+41*s(t,6.25,6.45)-55*jump(t,6.25,6.45),'tree',4)
    if t>7.82:water(161,409,163,t)
    for a in [3.63,3.99,4.35]:sparks(x+18,y-132,t-a,[hot,cream,yellow])
    sparks(277,318,t-7.07,[aqua,'#65eb42',cream]);sparks(189,391,t-7.92,[aqua,'#20bcff',cream])
    for i in range(18):r((i*87-92*t)%380,(i*71)%156+266,8,2,'#ffda83')
    if t>8.21:
        # A little floating duck paddles up to claim the brand new pool.
        u=326-79*s(t,8.21,9.38);v=379+4*sin(t*7)
        solid(u,v,37,18,15,yellow);solid(u-4,v-18,21,22,16,'#ffdf34');r(u,v-13,5,6,dark);solid(u-13,v-5,14,6,7,hot);r(u+10,v+4,20,8,'#efa723')
        if t>9.23:icon(215,302+4*sin(6*t),'heart',3)
    if t<2.56:
        text('ВИЖУ',74,44);text('ОАЗИС!',121,50,yellow)
    elif t<5.63:
        text('Saturation',81,45,yellow);text('Запас на нуле' if t<4.38 else 'Хватит сил!',132,30)
        if t<3.68:say('Мираж?!',118,182,x)
    elif t<8.26:
        text('СДЕЛАЮ',80,44);text('СВОЙ!',127,52,aqua)
    elif t<9.8:say('Кря!',275,313,u)

def frame(t,ru):
    global im,pen
    im=sky(ru).copy();pen=ImageDraw.Draw(im)
    (desert if ru else lava)(t)
    if t<9.8:
        text('P   PHAZE CLIENT',32,15);hotbar(t,ru)
    else:
        accent=yellow if ru else aqua
        text('PHAZE',76,60);text('CLIENT',137,64,accent)
        pen.rounded_rectangle((25,476,335,533),12,accent,outline=dark,width=5)
        text('Скачать на Modrinth' if ru else 'Get it on Modrinth',506,25,dark,180,288,False)
        text('Saturation' if ru else 'Potion HUD',562,22)
    return im

if __name__=='__main__' and sys.argv[1]=='stills':
    for ru in [False,True]:
        sheet=Image.new('RGB',(1200,854))
        for i,t in enumerate([.36,1.81,3.28,4.34,5.38,6.32,7.34,8.12,9.48,10.4]):sheet.paste(frame(t,ru).resize((240,427)),(i%5*240,i//5*427))
        sheet.save(here/('RU.png' if ru else 'EN.png'))

def soundtrack(ru,file):
    rate=48000;track=np.zeros(rate*12);rng=np.random.default_rng(452)
    def fx(at,f,g,d,v,hiss=0):
        start=round(at*rate);n=min(round(d*rate),len(track)-start);t=np.arange(n)/rate
        p=2*pi*t*(f+(g-f)*t/(2*d));waveform=np.sin(p)+.23*np.sin(3*p)+.16*np.sin(2*p)
        tone=waveform*(1-hiss)+rng.standard_normal(n)*hiss
        track[start:start+n]+=v*tone*np.exp(-3.4*t/d)*np.minimum(1,t*300)*np.minimum(1,(d-t)*160)
    def key(at,midi,d,amp):
        f=440*2**((midi-69)/12);fx(at,f,f,d,amp)
    tune=[4,7,11,12,9,7,4,2,0,7,5,4,2,4,7,9] if ru else [0,3,7,3,0,8,7,2,3,7,10,14,12,10,7,3]
    step=.1875 if ru else 1/6
    for i in range(64 if ru else 72):
        t=i*step;root=65 if ru else 62
        bass=([0,5,7,0,9,5,7,0] if ru else [0,0,-4,-2,0,3,5,7,0])[i//8]
        if not i%4:fx(t,168,37,.21,.22)
        if i%4==2:fx(t,225,105,.17,.12,.56)
        if i%2:fx(t,2400,1230,.062,.049,.8)
        if i%4 in (0,3):key(t,root+bass-24,.34,.16)
        if i%8 not in (2,7) and t<11:key(t,root+tune[i%16]+(12 if 7.5<t<9 else 0),.31,.095)
    if ru:
        for t in [.6,1.7,7.2]:fx(t,250,1080,.4,.23)
        fx(2.03,900,95,.69,.21,.31)
        for t in [3.63,3.99,4.35]:
            for j in range(3):fx(t+j*.04,610,120,.11,.25,.72)
        for i in range(7):key(4.38+i/17,70+i*2,.19,.16)
        for t in [5.37,7.92]:
            fx(t,1900,80,.49,.22,.8)
            for i in range(8):fx(t+.053*i,300+i*54,1240,.105,.126)
        for i in range(4):fx(7.04+i*.082,210+71*i,90,.13,.21,.38)
        for t in [8.38,8.69,9.27]:fx(t,610,206,.24,.22,.12)
    else:
        for t in [.34,.61,9.46,9.69]:fx(t,725,310,.23,.24,.11)
        for t in [1,5.84,7,8.11]:fx(t,179,760,.34,.22)
        for t in [1.77,5.96,7.4,8.2]:fx(t,440,75,.5,.21,.73)
        for t in [2.45,3,4,5]:fx(t,1240,960,.136,.18)
        for i in range(4):fx(4.52+i*.174,260,680,.154,.25)
        for i in range(6):key(5.23+i*.067,73+3*i,.33,.15)
        fx(6.61,300,1330,.45,.18);fx(8.74,135,50,.32,.28,.22)
    for t in [9.8,11.11]:
        for i,m in enumerate([0,7,12,16]):key(t+i*.102,root+m,.59,.141)
    track[-9600:]*=np.linspace(1,0,9600)
    with wave.open(str(file),'wb') as f:
        f.setparams((1,2,rate,0,'NONE',''));f.writeframes((30000*np.tanh(1.75*track)).astype('<i2').tobytes())

def render(lang):
    output.mkdir(exist_ok=True,parents=True);ru=lang=='RU';wav=here/(lang+'.wav');soundtrack(ru,wav)
    video=output/(lang+'04.mp4')
    cmd='ffmpeg -v error -y -threads 2 -filter_threads 2 -f rawvideo -pix_fmt rgb24 -s 360x640 -r 60 -i pipe:0 -i'.split()+[str(wav)]
    cmd+='-vf scale=1080:1920:flags=bicubic -c:v libx264 -threads 2 -preset veryfast -crf 15 -pix_fmt yuv420p -c:a aac -b:a 160k -movflags +faststart'.split()
    with subprocess.Popen(cmd+[str(video)],stdin=subprocess.PIPE) as p:
        for i in range(720):p.stdin.write(frame(i/60,ru).tobytes())
        p.stdin.close()
        if p.wait():raise RuntimeError('Encoding failed')
    wav.unlink()
    picks=[22,109,197,289,323,379,440,487,569,656]
    filt='select='+'+'.join('eq(n\\,%d)'%j for j in picks)+',scale=240:426,tile=5x2'
    subprocess.run(['ffmpeg','-y','-v','error','-threads','2','-filter_threads','2','-i',str(video),'-vf',filt,'-frames:v','1',str(here/(lang+'.png'))],check=True)
if __name__=='__main__':
    for lang in ['EN','RU']:
        if sys.argv[1] in [lang,'both']:render(lang)

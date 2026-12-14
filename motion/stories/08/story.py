# /// script
# dependencies = ["numpy", "pillow"]
# ///
"""uv run story.py [preview|EN|RU]   (no argument renders both)"""
import math,random,sys,wave,subprocess
from pathlib import Path
from functools import lru_cache
import numpy as np
from PIL import Image,ImageDraw,ImageFont,ImageColor
from math import sin,cos,pi
here=Path(__file__).resolve().parent
out=here.parents[1]/'out/stories'
out.mkdir(exist_ok=True,parents=True)
K='#201633'; W='#fff6d5'; G='#ffce4a'; M='#64ffdf'; R='#ff4964'
def ramp(a,b):return min(1,max(0,(t-a)/(b-a)))
def ease(a,b):
    v=ramp(a,b);return v*v*(3-2*v)
def box(x,y,w,h,c):
    if w>0 and h>0:d.rectangle((round(x),round(y),round(x)+round(w)-1,round(y)+round(h)-1),c)
def tile(x,y,w,h,c,b=2):
    box(x-b,y-b,w+b*2,h+b*2,K);box(x,y,w,h,c)
def star(x,y,s,c=W):
    box(x-s,y,s*2+1,1,c);box(x,y-s,1,s*2+1,c);box(x-1,y-1,3,3,c)
@lru_cache(None)
def font(n,mono):return ImageFont.truetype('C:/Windows/Fonts/'+('courbd' if mono else 'ariblk')+'.ttf',n)
def text(x,y,s,n,c=W,b=0,width=334,mono=False):
    n=round(n)
    while font(n,mono).getlength(s)>width:n-=1
    f=font(n,mono);l,u,r,v=f.getbbox(s);xy=(round(x-(l+r)/2),round(y-(u+v)/2))
    if b:d.text((xy[0],xy[1]+b+1),s,K,f,stroke_width=b)
    d.text(xy,s,c,f,stroke_width=b,stroke_fill=K)
def bubble(x,y,s,w):
    d.rounded_rectangle((x-w//2,y-19,x+w//2,y+19),10,W,K,3)
    d.polygon([(x-12,y+17),(x-12,y+30),(x+3,y+17)],K);d.polygon([(x-9,y+15),(x-9,y+24),(x+1,y+15)],W)
    text(x,y,s,20,K,width=w-14)
def stamp(x,y,rows,pal,z=3,flip=False):
    for j,row in enumerate(rows.split('/')):
        for i,a in enumerate(row):
            if a!='.':box(x+(-i-1 if flip else i)*z,y+j*z,z,z,pal[a])
def heart(x,y,z):stamp(x-4.5*z,y,'.kkk.kkk./kwwwkrrrk/kwrrrrrrk/krrrrrrrk/.krrrrrk./..krrrk../...krk.../....k....',dict(k=K,r=R,w=W),z)
def animal(x,y,z,kind,run=0,happy=False,flip=False,reach=0):
    # paws, ringed tail, scarf and head have independent motion
    a,b,c,h={'panda':('#ff7739','#b4382e','#633034',M),'cat':('#8893e0','#525190','#34385c','#ff5764'),'bear':('#ffe3aa','#da8d54','#874033','#fe6985')}[kind]
    f=-1 if flip else 1
    def part(i,j,w,l,col,edge=0):
        xx=x+(i if f==1 else -i-w)*z;yy=y+j*z
        tile(xx,yy,w*z,l*z,col,edge*z)
    if kind!='bear':
        for i in range(6,-1,-1):part(-6-i*2,-7-i*.9+sin(t*9-i*.6)*1.3,3,5,W if i==6 else (a if i%2 else b),.65)
    for i in [-1,1]:part(-2+i*(3+run*3),-4-max(0,-i*run)*2,4,4,c,.8)
    part(-5,-12,10,9,c,1);part(-2,-10,5,6,W);part(-6,-10,3,5,c,.6)
    part(4,-9-reach,4+reach,3,c,.7)
    for i in range(3):part(-9-3*i,-12+sin(t*13+i)*1.2,4,3,h,.5)
    part(-6,-14,13,4,h,1);part(-4,-12,9,1,W)
    y-=z*.45*sin(t*6)
    pal=dict(k=K,a=a,b=b,c=c,w=W,p='#ff9a86')
    face='.kkkk..........kkkk./.kwwkk..kkkk..kkwwk./.kwppkkkkwwkkkkppwk./.kcppaaaaaaaaaappck./.kcaaaaaaaaaaaaaack./.kaawwwaaaaaawwwaak./kaawwwwaaaaawwwwaaak/kaacccccaaacccccaaak/kawcccccaaacccccaaak/kwwcccccwwwcccccwwwk/kwwpwwwweekewwwwpwwk/.kwwwwwwwwwwwwwwwwk./..kkwwwwwwwwwwwwkk../....kkkkkkkkkkkk....'
    pal['e']=K
    if kind!='panda':face=face.replace('ccccc','aaaaa').replace('www','aaa',2)
    stamp(x+f*(-10*z),y-27*z,face,pal,z,flip)
    for i in [-5,4]:
        if happy:part(i,-19,3,1,K);part(i+1,-20,1,1,K)
        elif t%2.73>2.60:part(i,-18,2,1,K)
        else:part(i,-20,2,3,K);part(i,-20,1,1,W)
    if happy:part(-1,-16,3,1,K)
def duck(x,y,z=3):
    stamp(x,y-11*z,'...kk..kk.../..kyykkkykk./.kyyyyyyyyyk/.kyykyyykyyk/krrryyyyyyyk/.kkkyyyyyyk./..kyyyyyyykk/.kyyywwwyyyk/.koyyywwyyk./..kkkkkkkk../...rr..rr...',dict(k=K,y='#ffe552',w=W,o='#ffad32',r='#ff743d'),z)
@lru_cache(None)
def sky(ru):
    stops=[(0,'#24205d'),(142,'#7843ae'),(253,'#ef80ac'),(361,'#ffcc95'),(492,'#37caca'),(639,'#14365b')] if ru else [(0,'#291847'),(138,'#873563'),(255,'#f66b62'),(365,'#ffcc75'),(639,'#32143a')]
    yy,cs=zip(*stops);arr=np.array([np.interp(np.arange(640),yy,s) for s in zip(*map(ImageColor.getrgb,cs))]).T
    return Image.fromarray(np.uint8(np.clip(arr[:,None,:]+np.random.default_rng(31).normal(0,1.8,(640,360,1)),0,255)))
def world(ru,scroll):
    rnd=random.Random(140)
    for i in range(66):
        x,y=rnd.randrange(360),rnd.randrange(264)
        if sin(t*4+i)>.84:star(x,y,3)
        else:box(x,y,1,1,W)
    X=278 if ru else 80
    for j in range(-54,55,3):
        w=round(math.sqrt(55**2-j*j));box(X-w,258+j,w*2,3,'#fff3bc' if j<18 else '#ffdb88')
    for i in range(22):
        x=(rnd.randrange(470)-scroll*.08-t*4)%470-85;y=rnd.randrange(218,320);box(x,y,rnd.randrange(17,95),2,'#ffbd99')
    for layer,col in enumerate(['#af5891','#693d78','#352858'] if ru else ['#c45560','#853452','#4b2347']):
        for i in range(23):
            x=(i*27-scroll*(layer+1)*.11)%621-100;y=292+layer*33+rnd.randrange(58)
            if ru:
                for k in range(12):box(x-k*5,y+k*5,k*10+7,80,col)
            else:
                box(x,y,31,155,col);box(x+4,y-6,18,7,col);box(x+9,y-21,2,16,col)
                for j in range(10):box(x+4+7*rnd.randrange(3),y+7+9*rnd.randrange(8),4,5,'#ff9e54')
    if ru:
        box(0,373,360,100,'#1594b3');box(0,401,360,70,'#27cecb');box(0,429,360,60,'#8df0d3')
        for j in range(65):box((rnd.randrange(420)+sin(t*2+j)*10-scroll*.3)%420-30,374+rnd.randrange(72),rnd.randrange(5,41),2,W if j%4 else M)
        for x in [47,319,620,878,1260]:
            x-=scroll
            for j in range(17):
                xx=x-30*sin(j*.10);box(xx,441-j*9,15,10,'#40204f');box(xx,441-j*9,5,8,'#934470')
            for sign in (-1,1):
                for j in range(11):
                    for k in range(2):box(xx+sign*j*7,291+int(.95*(j-4)**2)-k*4*j,13,23-j,'#163a57' if k else '#14626d')
        for y,c in [(449,W),(455,'#ffdf92'),(479,'#ffa569'),(491,'#d65d65'),(503,'#75365a'),(517,'#422049'),(550,'#241936')]:box(0,y,360,640-y,c)
        for j in range(145):box((rnd.randrange(420)-scroll)%420-30,457+rnd.randrange(145),rnd.randrange(3,17),4,rnd.choice(['#55234c','#ae485d','#ffb368']) if j%5==0 else '#391e40')
    else:
        for y,c in [(454,'#ffdb8d'),(464,'#dd7954'),(502,G),(509,'#582044'),(526,'#26152f')]:box(0,y,360,640-y,c)
        for i in range(8):
            x=(i*74-scroll)%592-75;box(x,465,3,36,'#9d4453');box(x,510,63,4,'#8c3851');box(x,544,48,6,'#43213b');box(x+13,584,57,5,'#381b37')
            for j in range(4):box(x+j*18,455,5,7,'#bd5251')
def sandwich(x,y,z=3):
    stamp(x-z*7,y-5*z,'...kkkkkkkk.../..kwwwwwwwwk../.kwwowwwwowwk./kooooooooooook/krrrrrrrrrrrrk/.kggggggggggk./kyyygyyyygyyyk/kooooooooooook/.kkkkkkkkkkkk.',dict(k=K,o='#ed8532',w=W,r=R,g='#4dcc77',y=G),z)
def train(x):
    tile(x-75,291,640,154,'#13556c',4);box(x-75,292,630,34,'#3ebbbc');box(x-75,293,630,5,M)
    tile(x-69,278,632,10,'#286888',3);box(x-74,392,620,9,G);box(x-74,403,620,4,'#ee7942');box(x-74,431,620,14,'#273051')
    for i in range(3):
        q=x+i*129;tile(q-51,308,102,76,W,4);tile(q-46,314,92,64,'#733454',2);box(q-46,314,92,14,'#ec8561');box(q-46,314,9,64,'#fcb572')
        tile(q-39,440,78,12,'#473751');box(q-33,443,65,3,'#a36a75')
        if i==0:
            animal(q,386,3.45,'bear',happy=t>6.43,flip=True,reach=4 if t>5 else 0);tile(q-54,382,108,8,'#79ece4')
    tile(x-80,336,11,24,R);box(x-78,339,6,12,W)
def chase():
    # Train moves at 5 m/s. Relative displacement is the integral of the speed difference.
    u=ramp(2.7,3.7);v=3+4*u;lead=2*min(t,2.7)+2*u-2*u*u-2*max(0,t-3.7)
    x=220+11*lead+98*max(0,t-8.45)
    scroll=33*t+22*u*u+44*max(0,t-3.7)-77*max(0,t-8.45)
    world(False,scroll);train(x)
    if t<5.55:
        tile(x-65,229,130,39,K);text(x,248,'5.00 m/s',24,G,0,125,True)
    z=4.1;px=91+34*ease(3.7,5.8)+34*ease(8.9,10.4);py=487-abs(sin(t*2*pi*(2 if t<3 else 3)))*8*(1-ease(8.2,8.5))-35*sin(pi*ramp(5.36,6.08))
    for i in range(9):
        k=(t*3+i*.17)%1
        if t<8.6:box(px-27-100*k,480-k*(10+6*(i%4)),12,5,W)
    animal(px,py,z,'panda',sin(2*pi*t*(2 if t<3 else 3))*(1-ease(8.2,8.5)),t>7.9,reach=2)
    p=ease(5.55,6.4);q=ease(7.1,8.05)
    lx=(px+42)*(1-p)+(x-19)*p;ly=(py-45)*(1-p)+372*p-103*sin(pi*p)
    if t<7.1:sandwich(lx,ly,4)
    else:
        sandwich(x-17,370+3*sin(t*6),3);sandwich((x-17)*(1-q)+(px+41)*q,370+q*(py-412)-129*sin(q*pi),3)
    if t<1.95:
        text(180,96,'LAST TRAIN!',45,W,3);bubble(152,177,'Your lunch!',166)
    elif t<5.65:
        text(180,89,'Movement Speed',33,W,2);tile(83,130,194,60,K);text(180,159,f'{v:.2f} m/s',36,M if v>5 else '#ff8469',0,182,True)
        if t<3.18:bubble(99,322,'Too slow!',142)
    elif t<7.12:text(180,118,'CATCH!',58,G,3)
    elif t<9.55:
        bubble(222,166,'Half’s yours!',183)
        if t>8:heart(px,307+sin(t*6)*6,4)
    if t>9.55:cta(False)
def treasure():
    progress=ease(1.42,4.32);travel=progress*792-111*ease(9.45,11.7);world(True,travel)
    px=106+progress*19-43*ease(7.55,8.5)+12*ease(9.45,11.7)
    moving=1.49<t<4.28 or 7.58<t<8.43 or 9.48<t<11.6
    dig=ramp(4.9,6.4);swing=sin(3*pi*dig)**2
    py=478-(7*abs(sin(t*14)) if moving else 0)+swing*7-32*sin(pi*ramp(6.99,7.47))
    if t<6:
        for i in range(2):
            x=349+i*360-travel
            for j in range(4):box(x+j*6,441+j*4,30-j*4,10,'#e56177');box(x+j*6,437+j*4,8,5,'#ffc9a1')
    cx=221+792-travel
    if t<5.19:
        for i in range(-6,7):
            for k in [1,-1]:box(cx+i*5,467+i*k*2,10,6,'#c62746')
    if t>5.1:
        for j in range(3):
            u=ramp(5.12+j*.5,5.51+j*.5)
            for k in range(6):box(206+u*(66+k*9),468-(50+k*6)*sin(pi*u)+k*3,9,7,'#cc6741')
    if t>5.5:
        y=548-76*ease(5.5,6.5);x=221+int(sin(t*45)*3)*(6.45<t<7.06)+111*ease(9.45,11.7)
        if t<7.24:
            tile(x-46,y-51,92,24,G,4);box(x-38,y-45,76,14,'#c45032');box(x-34,y-44,68,3,'#ff9541')
        else:tile(x-46,y-65,92,42,'#743246',4);tile(x-40,y-61,80,36,K)
        for i in range(3):
            a=7.18+i*.32
            if t>=a:
                u=ease(a,a+.87);xx=x-20+(px+74+46*i-x+20)*u;yy=446+40*u-(136-17*i)*sin(pi*u)-abs(sin(14*t+i))*8
                if u<.85:duck(xx,yy,3)
        tile(x-46,y-25,92,29,'#b3452b',3)
        for dx in [-44,36]:box(x+dx,y-24,8,28,G)
        box(x-46,y,92,5,G);tile(x-9,y-33,18,20,G);box(x-3,y-29,6,11,K)
        if y>477:box(163,477,120,80,'#763557');box(163,477,120,15,'#d66954')
        for i in range(3):
            a=7.18+i*.32;u=ease(a,a+.87)
            if u>=.85:duck(x-20+(px+74+46*i-x+20)*u,446+40*u-(136-17*i)*sin(pi*u)-abs(sin(14*t+i))*8,3)
    animal(px,py,4.7,'cat',sin(t*14) if moving else 0,t>7.95,t>9.45)
    if 4.85<t<6.44:
        a=-1.2+1.68*swing
        for k in range(-4,11):tile(px+35+4*k*cos(a),py-40+4*k*sin(a),6,6,'#ef984b',1)
        tile(px+29+42*cos(a),py-47+42*sin(a),23,18,'#a2dedb');box(px+30+42*cos(a),py-45+42*sin(a),20,4,W)
    if t<4.97:
        if t<=1.36:text(180,78,'ГДЕ КЛАД?',47,G,3)
        tile(56,122,248,62,'#ffdf97',3)
        for xx in [47,300]:tile(xx,115,13,77,'#ffc774')
        text(90,151,'X',37,'#cd303f');text(200,151,'42  64  -7',28,K,0,187,True)
        if t>1.36:
            text(180,78,'Координаты',37,W,3);tile(83,205,194,110,K)
            for j,(letter,val) in enumerate(zip('XYZ',[int(20+progress*22),64,-7])):
                text(128,226+j*34,letter,28,G);text(220,226+j*34,str(val),32,M if j or progress==1 else W,mono=True)
        else:bubble(122,266,'Хочу алмазы!',181)
    elif t<7.18:
        if t<6.45:text(180,128,'Тут!',53,M,3)
        else:bubble(227,299,'Кря?',104)
    elif t<9.55:
        text(180,111,'Мама?!',50,G,3)
        if t>8.12:
            for j in range(3):heart(173+j*46,364+8*sin(t*5+j),3)
    else:cta(True)
def cta(ru):
    off=round((1-ease(9.55,9.86))*-240)
    text(180,85+off,'PHAZE',61,W,4);text(180,144+off,'CLIENT',55,G if ru else M,4)
    y=222+off+int(3*sin(6*t));d.rounded_rectangle((43,y-26,317,y+26),24,M,K,4)
    text(180,y,'Скачать на Modrinth' if ru else 'Get it on Modrinth',22,K,width=250)
def frame(ru,seconds):
    global t,d
    t=seconds;im=sky(ru).copy();d=ImageDraw.Draw(im)
    if ru:treasure()
    else:chase()
    if t<9.55:text(180,27,'P   PHAZE CLIENT',12,W,1)
    return im
def score(ru):
    sr=48000;mix=np.zeros(sr*12);rng=np.random.default_rng(16)
    def tone(at,hz,dur,amp,end=None,style='bell'):
        i=round(at*sr);x=np.arange(min(len(mix)-i,int(sr*dur)))/sr;u=x/dur
        p=2*pi*x*(hz+((end or hz)-hz)*u/2)
        sig=np.sin(p)+.25*np.sin(p*2.01)+.11*np.sin(p*3)
        if style=='noise':sig=rng.normal(0,.6,len(x))
        if style=='reed':sig+=.22*np.sin(5*p)
        mix[i:i+len(x)]+=sig*amp*np.minimum(x*240,1)*(1-u)**(2 if style!='reed' else .7)
    def note(a,n,d=.35,v=.13):tone(a,440*2**((n-69)/12),d,v)
    step=.3 if ru else .2
    for k in range(round(12/step)):
        at=k*step
        if (6.34<at<7.24 if ru else 5.54<at<6.39):continue
        base=([50,55,47,45,50] if ru else [48,45,41,43,48,45,41,43])[k//8]
        if k%2==0:note(at,base-12+(7 if k%4 else 0),.46,.2);tone(at,155,.13,.17,47)
        if k%4==2:tone(at,0,.12,.092,style='noise')
        if k%2:tone(at,0,.055,.048,style='noise')
        melody=([12,19,24,26,24,19,16,19] if ru else [12,16,19,24,21,19,26,24]).copy()
        if base in (45,47) and not (ru and base==45):melody=[n-1 if n==16 else n for n in melody]
        if k%8!=3 or ru:note(at,base+melody[k%8],step*1.9,.145)
    if ru:
        for a in (1.42,4.32,9.56):
            for j in range(3):note(a+.08*j,74+j*5,.46,.19)
        for a in (5.15,5.65,6.15):tone(a,195,.14,.28,51);tone(a,0,.23,.2,style='noise')
        for a in (6.62,7.18,7.5,7.82,8.48,8.84):tone(a,540,.12,.2,970,'reed');tone(a+.09,850,.13,.17,510,'reed')
    else:
        for a in (.13,.58,9.05):
            for h in (420,560):tone(a,h,.39,.09,h-40,'reed')
        for a in [i/4 for i in range(12)]+[3+i/6 for i in range(33)]:tone(a,115,.077,.12,70);tone(a,0,.065,.06,style='noise')
        for a in (2.7,5.55,7.1):tone(a,280,.38,.13,920)
        for a in (3.23,6.4,8.05,9.55):note(a,79,.42,.22);note(a+.09,84,.46,.18)
    mix[-12000:]*=np.linspace(1,0,12000)
    path=here/('RU.wav' if ru else 'EN.wav')
    with wave.open(str(path),'wb') as f:
        f.setparams((1,2,sr,0,'NONE',''));f.writeframes((np.tanh(mix*1.55)*29100).astype('<i2').tobytes())
    return path
def render(lang):
    ru=lang=='RU';audio=score(ru)
    cmd='ffmpeg -loglevel error -y -f rawvideo -pix_fmt rgb24 -s 360x640 -r 60 -i - -i'.split()+[str(audio)]+ '-filter_threads 2 -vf scale=1080:1920:flags=neighbor -c:v libx264 -threads 2 -preset veryfast -crf 15 -pix_fmt yuv420p -c:a aac -b:a 192k -movflags +faststart'.split()+[str(out/(lang+'08.mp4'))]
    with subprocess.Popen(cmd,stdin=subprocess.PIPE) as enc:
        for i in range(720):enc.stdin.write(frame(ru,i/60).tobytes())
        enc.stdin.close();assert enc.wait()==0
    audio.unlink()
if __name__=='__main__':
    if 'preview' in sys.argv:
        sheet=Image.new('RGB',(1440,640))
        for row in range(2):
            for i,s in enumerate([.7,2.4,4.52,5.25,6.7,7.59,8.6,11.25]):sheet.paste(frame(bool(row),s).resize((180,320)),(180*i,row*320))
        sheet.save(here/'proof.png')
    else:
        for lang in sys.argv[1:] or ['EN','RU']:render(lang)

# uv run --with pillow --with numpy python films.py [proof|EN03|RU03]
from PIL import Image, ImageDraw, ImageFont, ImageColor
from math import sin, cos, pi
from pathlib import Path
from functools import lru_cache
import numpy as np, random, sys, subprocess, wave

root=Path(__file__).resolve().parent
out=root.parents[1]/'out'/'stories'
ink='#211632'; milk='#fff5d8'; gold='#ffdd63'; mint='#69ffda'; pink='#ff5778'
def ease(a,b):
    v=max(0,min(1,(t-a)/(b-a)))
    return v*v*(3-2*v)
def rect(x,y,w,h,c):
    d.rectangle((round(x),round(y),round(x)+max(1,round(w))-1,round(y)+max(1,round(h))-1),c)
def box(x,y,w,h,c,k=2):
    rect(x-k,y-k,w+2*k,h+2*k,ink);rect(x,y,w,h,c)
def poly(c,*pts): d.polygon(pts,c)
def dot(x,y,r,c): d.ellipse((x-r,y-r,x+r,y+r),c)
def star(x,y,r,c):
    rect(x-r,y,2*r+1,1,c);rect(x,y-r,1,2*r+1,c)
    if r>=4:rect(x-1,y-1,3,3,c)
@lru_cache(None)
def font(n):return ImageFont.truetype('C:/Windows/Fonts/ariblk.ttf',n)
def text(s,y,n,c=milk,x=180,w=320,k=2):
    while font(n).getlength(s)>w:n-=1
    for dy in ([max(1,k),0] if k else [0]):d.text((x,y+dy),s,fill=ink if dy else c,font=font(n),anchor='mm',stroke_width=k,stroke_fill=ink)
def pill(s,y,n,c):
    w=font(n).getlength(s)/2+14
    d.rounded_rectangle((180-w,y-n,180+w,y+n+4),n,ink)
    d.rounded_rectangle((180-w,y-n,180+w,y+n),n,c,ink,2);text(s,y-1,n,ink,k=0)
def heart(x,y,s):
    for j,row in enumerate(['0110110','1111111','1111111','0111110','0011100','0001000']):
        for i,v in enumerate(row):
            if v=='1':rect(x+(i-3)*s,y+j*s,s,s,milk if (i,j)==(1,1) else pink)

@lru_cache(None)
def sky(ru):
    global d
    stops=['#093458','#318eb0','#ffd199','#ff956f','#8d456b'] if ru else ['#190f39','#43227b','#cf5185','#ffad70','#382052']
    yy,xx=np.mgrid[:640,:360]; rad=np.hypot(xx-(258 if ru else 105),yy-265)
    a=np.stack([np.interp(yy,[0,160,305,410,640],ch) for ch in zip(*map(ImageColor.getrgb,stops))],2)
    a+=np.exp(-rad[:,:,None]/68)*[110,68,25]+np.random.default_rng(53).normal(0,2,(640,360,1))
    im=Image.fromarray(a.clip(0,255).astype('uint8'));d=ImageDraw.Draw(im)
    dot(258 if ru else 105,265,68,'#fff3ae' if ru else '#ffe4b3')
    rng=random.Random(24)
    for _ in range(116):star(rng.randrange(360),rng.randrange(245),rng.choice([0,0,0,1,2]),milk)
    return im

def landscape(scroll):
    rng=random.Random(6)
    for i in range(15):
        x=(rng.randrange(600)-scroll*.12)%600-125;y=rng.randrange(170,374)
        for j in range(4):rect(x+j*14,y-j*4,103-j*26,3+j,'#ffe8bb' if ru else '#ed91aa')
    for layer,(c,l) in enumerate([('#ad6682','#ffad88'),('#654572','#bf7695'),('#392c59','#775180')] if ru else [('#8f4078','#f38282'),('#552960','#ad4d80'),('#311d4f','#642c67')]):
        for i in range(9):
            x=(i*80-scroll*(.17+.16*layer))%720-170;y=267+layer*57+rng.randrange(65)
            poly(c,(x-150,545),(x,y),(x+140,545));poly(l,(x,y),(x-80,y+150),(x-15,y+57),(x+8,y+72))
    if ru:
        for i in range(26):
            x=(rng.randrange(750)-scroll*.8)%750-190;y=390+rng.randrange(200)
            for j in range(4):rect(x+j*18,y-9*j,160-j*38,40,'#ffd6b4' if y<470 else '#d58394')
    else:
        for i in range(24):
            x=(i*28-scroll*.76)%672-65;y=rng.randrange(235,396)
            rect(x-3,y,7,470-y,'#20173d')
            for j in range(4):
                w=14+6*j;poly('#231740',(x,y+21*j),(x-w,y+21*j+60),(x+w,y+21*j+60))
    for i in range(27):star((rng.randrange(440)-scroll*.9)%440-30,190+rng.randrange(300)+sin(t*3+i)*7,round(1.5+1.4*sin(i+t*4)),gold)

def ground(x,y,scroll=0):
    rect(x,y,500,300,'#201934');rect(x,y,500,20,'#984567' if ru else '#186575');rect(x,y,500,7,gold if ru else mint)
    for i in range(18):
        u=x+((i*34-scroll)%612)
        if u>x+460:continue
        rect(u,y+7,12,7+i%4*4,'#e87e64' if ru else '#25aca2')
        for j in range(6):rect(u+(j%2)*14,y+35+j*27,25,12,['#352047','#442755','#2a1e40'][(i+j*j)%3])

def crown(x,y,s):
    for j,row in enumerate(['.....k.....','k...kyk...k','yk.kyyyk.ky','yykyyyyykyy','yyyyyryyyyy','yooyrrryooy','yyyyyryyyyy','ooooooooooo']):
        for i,p in enumerate(row):
            if p!='.':rect(x+(i-5.5)*s,y+(j-8)*s,s,s,{'k':milk,'y':gold,'o':'#ef882d','r':'#e32d59'}[p])
    star(x-5*s,y-6*s,4+round(2*sin(t*9)),milk)

def actor(x,y,s,run,face=1,wings=False,smile=False):
    def b(a,h,w,v,c,k=0):box(x+(a if face==1 else -a-w)*s,y+h*s,w*s,v*s,c,k*s)
    main,shade,shine=('#ff6941','#ae3249','#ffb752') if ru else ('#21cbba','#176283','#adffe1')
    if wings:
        for i in range(7):
            a=-11-i*5;h=-21-i*3+sin(t*9)*i*.7
            b(a,h,7,21-i*2,'#483987',1);b(a,h,7,4,'#9283fd');b(a,h,6,1,milk);b(a,h+15-i*2,5,3,mint)
    for i in [-1,1]:
        a=i*(4+run*6);b(a-3,-11,6,10,'#403258',1);b(a-3,-4,8,4,shade,1);b(a-2,-2,7,2,milk)
    b(-8,-25,16,16,shade,1);b(-5,-24,13,12,main);b(4,-22,1,11,shine)
    for i in range(5):b(-10-i*4,-24+sin(t*11-i)*1.5,5,4,gold if i!=4 else '#ff8744')
    b(-9,-26,19,5,gold,1);b(-8,-25,17,1,milk)
    arm=-7-run*6;b(arm-3,-20,6,9,main,1);b(arm-3,-14,6,4,'#ffbc89',1)
    b(-13,-47,26,22,shade,1.3);b(-12,-47,25,18,main);b(-11,-47,22,2,shine)
    b(-7,-41,21,15,'#cd6b54',1);b(-5,-40,19,13,'#ffc18e');b(-7,-41,20,3,'#522839');b(-7,-40,5,6,'#522839');b(1,-40,3,4,'#522839')
    for j in [1,10]:
        b(j,-35,2,2 if smile else 5,ink)
        if smile:b(j-1,-34,4,2,ink)
        else:b(j,-35,1,1,milk)
    b(-3,-31,4,2,'#ff7e75');b(5,-30,3,2,ink)
    if smile:b(4,-31,5,1,ink)
    b(-14,-39,6,8,shade,1);b(-13,-38,4,4,shine)
    if ru:
        for j in [-9,2]:b(j,-48,9,6,'#245277',1);b(j+1,-47,5,2,mint)
    else:b(-12,-49,4,3,main,1)

def pet(x,y,s,bunny=False,happy=False,step=0):
    def b(a,h,w,v,c,k=0):box(x+a*s,y+h*s,w*s,v*s,c,k*s)
    fur=milk if bunny else '#ff763b';shade='#eda89a' if bunny else '#c23e44'
    if not bunny:
        for j in range(6):b(-12-j*3,-10-j*2+sin(t*8)*j*.55,6,8,milk if j>3 else fur)
    for j in [-1,1]:b(-4+j*(5+step*3),-6,6,6,shade,1)
    b(-11,-14,20,11,shade,1);b(-9,-14,17,9,fur);b(-4,-12,10,8,milk)
    b(-10,-14,20,4,'#6a59ce' if bunny else '#e8385e',1);b(-1,-13,4,4,gold)
    for j in [-11,6]:
        h=17+sin(t*6+j)*2 if bunny else 7
        b(j,-28-h,6,h+3,fur,1);b(j+1,-26-h,4,h,pink if bunny else ink)
    b(-12,-29,24,15,fur,1);b(-11,-20,22,6,milk);b(-6,-22,12,6,milk)
    for j in [-8,5]:
        if happy:b(j,-24,3,1,ink);b(j-1,-23,1,2,ink);b(j+3,-23,1,2,ink)
        else:b(j,-25,3,5,ink);b(j,-25,1,2,milk)
        b(j-1,-20,4,2,'#ff8b8b')
    b(-2,-21,4,2,ink);b(-1,-19,2,2,pink if happy else ink)

def chase():
    scroll=132*min(t,5.65)+90*ease(2.65,3.55)
    landscape(scroll);ground(0,445,scroll)
    pan=ease(2.65,3.55); stop=ease(5,5.7)
    x=155+90*ease(0,1.6)+42*pan-26*stop
    y=445-abs(sin(t*11))*(12-12*stop)
    if 1.1<t<3.5:
        u=26-150*pan;v=329+sin(t*11)*6
        for a in [-15,15]:box(u+a,v,15,9,gold,3);rect(u+a+9,v,4,9,ink)
    if t>3:
        fx=-80+183*ease(3,3.88)+27*stop
        fy=445-abs(sin(t*12))*(10-10*stop)-32*sin(pi*ease(6.85,7.46))
        pet(fx,fy,3.65,False,t>7.2,sin(t*12)*(1-stop))
        a=ease(6,6.6);b=ease(7.14,7.84)
        cx=fx+19+51*a-70*b;cy=fy-36-41*a-32*b-36*sin(pi*b)
        reach=ease(5.68,6.03)-ease(7.84,8.23)
        if reach:
            hx=232+(cx+24-232)*reach;hy=390+(cy-6-390)*reach
            for col,width in [(ink,24),('#21cbba',17)]:d.line((244,381,hx,hy),col,width)
            box(hx-8,hy-8,17,17,'#ffc18e')
        crown(cx,cy,5.5)
    actor(x,y,3.5,sin(t*11)*(1-stop),-1 if t>5.59 else 1,False,t>5.9)
    if t<1.45:
        f=ease(.34,1.45);crown(x-244*f,y-166+146*f-64*sin(f*pi),6)
    if t<2.65:
        text('WHO’S',100,52);text('AFTER ME?!',150,54,gold)
    elif t<5.38:
        text('Free Look',107,50,mint);text('Look back mid-run',159,25)
        for i in [-1,1]:
            for j in [-1,1]:
                a=180+i*145;h=345+j*113;rect(min(a,a-i*17),h,18,3,milk);rect(a,min(h,h-j*17),3,18,milk)
    elif t<7.14:text('My crown?!',128,48,gold)
    elif t<9.5:text('Keep it.',125,53,milk)
    if t>7.87:
        for i in range(3):heart(99+i*34,214+9*sin(t*4+i)-15*(i%2),3+i%2)
    for i in range(7):
        a=(i*89-scroll*1.45)%620-100
        for j in range(6):poly('#130f28',(a,640),(a+j*12-30,548+30*sin(i+j)),(a+23,640))

def cake(x,y,lit):
    box(x-33,y-5,66,5,'#ab8bf6');box(x-28,y-36,56,30,'#dc7251');rect(x-28,y-20,56,6,milk);rect(x-28,y-35,56,9,milk)
    for i in range(5):rect(x-26+i*11,y-29,6,6+i%2*4,milk);rect(x-24+i*11,y-41,6,6,pink)
    box(x-3,y-56,6,20,mint,1);rect(x-3,y-51,6,4,'#6a59ce')
    if lit:
        dot(x,y-64,7,'#ff812e');poly(gold,(x-6,y-64),(x+sin(t*12)*5,y-79),(x+6,y-64));dot(x,y-63,4,milk)
    elif t<9:
        for i in range(5):dot(x+sin(i+t*8)*6,y-58-(t-8.34)*(50+i*18),2,milk)

def flight():
    fly=ease(3.54,6.85);land=ease(6,6.94)
    landscape(110*min(t,6.94)+fly*530)
    if t<4.7:
        edge=189-260*ease(3.38,4.67)
        ground(edge-500,402)
        rect(edge-18,402,18,235,'#412145');rect(edge-18,402,18,11,gold)
    island=390-394*ease(5.35,6.96)
    ground(island,446)
    jump=abs(sin((t-7)*6))*22 if t>8.36 else 0
    pet(island+269,446-jump,3.24,True,t>8.35)
    x=47+76*ease(-.3,1.6)+74*ease(3.34,4.7)-109*land
    y=402-10*abs(sin(t*10))*(1-ease(1.15,1.6))-62*sin(pi*ease(3.35,4.9))+44*fly+sin(t*6)*10*sin(pi*fly)
    if 3.45<t<6.85:
        for j in range(15):
            u=(j*61-t*396)%430-70;v=190+(j*53)%303;rect(u,v,13+j*2,2,milk)
    actor(x,y,3,sin(t*10)*(1-ease(1.2,1.6))-.65*sin(pi*fly),1,3.32<t<6.9,t>6.7)
    give=ease(6.78,7.52)
    if give<1:box(x+20,y-49,43,15,'#ffbc89')
    cake(x+57+give*37,y-35+give*35-24*sin(pi*give),t<8.34)
    if t<1.72:
        text('ТОРТ',94,54);text('К ПОЛУНОЧИ!',145,48,gold)
        pill('23:59',510,23,milk)
    elif t<4.32:
        text('Elytra Utility',104,46,mint)
        text('R  —  выбрать элитры' if t<3 else 'ПКМ  —  надеть',153,23)
        for i in range(9):
            a=23+i*35;box(a,508,32,32,'#282046',2)
            if i==(1 if t<2.33 else 6):d.rectangle((a-1,506,a+33,541),outline=gold,width=4)
            if i==6:
                for j in [-1,1]:poly(mint,(a+16,518),(a+16+j*10,514),(a+16+j*9,531),(a+16+j*3,526))
            if i==1:rect(a+8,515,17,9,'#d38a56');rect(a+11,523,11,9,'#bc5e55')
    elif t<6.85:text('Успею…',119,48)
    elif t<9.5:
        text('С днём',96,46);text('рождения!',145,48,gold);pill('00:00',516,22,milk)
    if 8<t<8.4:
        for j in range(3):rect(211-55*ease(8,8.38),373+j*6,18,2,milk)
    if t>=8.36:
        for j in range(84):
            a=(j*135+31*sin(t*3+j))%360;v=((t-8.36)*(133+j%9*25)+j*73)%620
            if v<218 or a<40 or a>320 or v>455:rect(a,v,3,7,[gold,mint,pink,milk][j%4])
        heart(270,223+8*sin(t*5),5)

def frame(lang,time):
    global t,ru,d
    t=time;ru=lang=='RU03';im=sky(ru).copy();d=ImageDraw.Draw(im)
    (flight if ru else chase)()
    if t<9.5:text('P   P H A Z E   C L I E N T',39,11,milk,k=1)
    else:
        text('Phaze Client',96,48,milk);pill('Скачать на Modrinth' if ru else 'Get it on Modrinth',159,19,gold if ru else mint)
    return im

def proof():
    sheet=Image.new('RGB',(8*216,768))
    for i,lang in enumerate(['EN03','RU03']):
        for j,time in enumerate([.14,1.59,2.6,3.95,5.3,6.85,8.7,10.6]):sheet.paste(frame(lang,time).resize((216,384)),(216*j,384*i))
    sheet.save(root/'proof.png')

def score(lang):
    rate=48000;mix=np.zeros(rate*12);rng=np.random.default_rng(233)
    def tone(at,duration,f,gain,end=None,noise=False):
        start=round(at*rate);p=mix[start:start+round(duration*rate)];u=np.arange(len(p))/rate
        phase=2*pi*u*(f+((end or f)-f)*.5*u/duration)
        signal=np.sin(phase)+.22*np.sin(phase*2)+.12*np.sin(phase*3)
        if noise:signal=np.convolve(rng.normal(size=len(u)),np.ones(12)/4,'same')
        p+=signal*gain*np.minimum(1,u/.006)*np.exp(-4*u/duration)*np.minimum(1,(duration-u)*45)
    def note(at,midi,gain=.1,length=.47):tone(at,length,440*2**((midi-69)/12),gain)
    courier=lang=='RU03'
    chords=[(50,54,57),(45,49,52),(47,50,54),(43,47,50),(45,49,52),(50,54,57)] if courier else [(45,48,52),(41,45,48),(40,44,47),(41,45,48),(43,47,50),(48,52,55)]
    melody=([74,76,78,81,83,81,78,76,73,76,81,85,83,81,76,73] if courier else [69,0,72,69,76,0,72,0,69,72,76,77,76,72,0,67])
    for j,ch in enumerate(chords):
        a=j*2
        for m in ch:note(a,m+12,.051,2.5)
        for i in range(8):
            b=a+i/4
            if b>11.6:break
            if i%2==0:
                note(b,ch[0]-12+(7 if i==6 else 0),.17,.57);tone(b,.18,139,.14,36)
            tone(b+.125,.08,0,.03,noise=True)
            if i%4==2:tone(b,.15,0,.069,noise=True)
            m=melody[(j%2)*8+i] if j<3 else ch[[0,1,2,1,2,0,1,2][i]]+12+(12 if i in [4,5] else 0)
            if m:note(b,m,.102);note(b+.17,m,.025)
    if courier:
        for b in [.15,.65,1.15,1.65,2.33,3.22]:tone(b,.106,980,.16,280)
        tone(2.34,.29,580,.17,1280);tone(3.34,.55,250,.2,820)
        for b in [3.48,4.18,5.1,5.9]:tone(b,1.18,0,.105,noise=True)
        tone(6.83,.32,157,.28,61);tone(7.49,.19,400,.15,135);tone(8.03,.56,0,.2,noise=True)
        for i in range(7):tone(8.35+i*.058,.23,350+i*105,.16,1200+i*146)
    else:
        for i in range(20):
            b=i*pi/11;tone(b,.113,115,.175,41);tone(b,.098,0,.064,noise=True)
        tone(.35,.71,1380,.19,335);tone(1.42,.48,170,.16,65);tone(2.65,.8,0,.135,noise=True)
        for b in [3.59,3.77,7.91,8.05]:tone(b,.23,540,.18,1140)
        tone(6.02,.49,500,.145,852);tone(7.18,.61,690,.16,1460)
    for b in ([6.87,8.55,9.5] if courier else [4,7.83,9.5]):
        for i,m in enumerate([76,79,84]):note(b+i*.086,m,.147,.85)
    mix[-12000:]*=np.linspace(1,0,12000)
    path=root/(lang+'.wav')
    with wave.open(str(path),'wb') as f:
        f.setparams((1,2,rate,0,'NONE',''));f.writeframes((np.tanh(1.6*mix)*29300).astype('<i2').tobytes())
    return path

def render(lang):
    out.mkdir(exist_ok=True,parents=True);audio=score(lang)
    cmd='ffmpeg -y -loglevel error -f rawvideo -pix_fmt rgb24 -s 360x640 -r 60 -i - -i'.split()+[str(audio)]+ '-filter_threads 1 -vf scale=1080:1920:flags=neighbor,format=yuv420p -c:v libx264 -threads 2 -preset veryfast -crf 16 -c:a aac -b:a 160k -movflags +faststart'.split()+[str(out/(lang+'.mp4'))]
    with subprocess.Popen(cmd,stdin=subprocess.PIPE) as proc:
        for i in range(720):proc.stdin.write(frame(lang,i/60).tobytes())
        proc.stdin.close()
        if proc.wait():raise RuntimeError(lang)
    audio.unlink()

if __name__=='__main__':
    if 'proof' in sys.argv:proof()
    else:
        for lang in sys.argv[1:] or ['EN03','RU03']:render(lang)

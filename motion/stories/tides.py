# /// script
# dependencies = ["numpy", "pillow"]
# ///
"""The four closing shorts. Run with uv run tides.py [proof|EN09|RU09|EN10|RU10]."""
from pathlib import Path
from functools import lru_cache
from math import sin,cos,pi
import subprocess,sys,random,wave
import numpy as np
from PIL import Image, ImageDraw, ImageFont, ImageColor

root=Path(__file__).resolve().parents[1]
out=root/'out/stories'
out.mkdir(parents=True,exist_ok=True)
review=out/'review'
review.mkdir(exist_ok=True)
mark=Image.open(root/'public/mark.png').convert('RGBA')
ink='#131333'; cream='#fff7de'; gold='#ffcf57'; mint='#74ffe1'; pink='#ff678a'
films={'EN09':'Custom Fog','RU09':'Bright','EN10':'Day Counter','RU10':'Lock Slot'}
def clamp(x): return min(1,max(0,x))
def u(a,b):
    t=clamp((f-a)/(b-a)); return t*t*(3-2*t)
def lerp(a,b,t):return a+(b-a)*t
def tint(a,b,t):return tuple(round(lerp(i,j,t)) for i,j in zip(ImageColor.getrgb(a),ImageColor.getrgb(b)))
def box(x,y,w,h,c):d.rectangle((int(x),int(y),int(x+w-1),int(y+h-1)),fill=c)
def poly(points,c):d.polygon(points,c)
def dot(x,y,r,c):d.ellipse((x-r,y-r,x+r,y+r),fill=c)
def star(x,y,r,c):
    poly([(x,y-r),(x+r*.23,y-r*.22),(x+r*.8,y),(x+r*.23,y+r*.22),(x,y+r),(x-r*.23,y+r*.22),(x-r*.8,y),(x-r*.23,y-r*.22)],c)
@lru_cache(None)
def sky(a,b,h):return Image.frombytes('RGB',(1,h),bytes(q for y in range(h) for q in tint(a,b,y/h))).resize((360,h))
def gradient(a,b,h=640):im.paste(sky(a,b,h),(0,0))
def glow(x,y,r,color,amount=.6):
    fog=Image.new('L',(2*r,2*r)); p=ImageDraw.Draw(fog)
    for j in range(r,0,-2):p.ellipse((r-j,r-j,r+j,r+j),int(255*amount*(1-j/r)**1.6))
    im.paste(color,(int(x)-r,int(y)-r,int(x)+r,int(y)+r),fog)
def fireworks(x,y,t,color):
    if not 0<t<85:return
    for i in range(34):
        a=i*2.4;r=(1-(1-t/85)**3)*(38+i%4*13)
        star(x+r*cos(a),y+r*sin(a)+.007*t*t,4*(1-t/85),color if i%3 else cream)
def heart(x,y,k):
    for j,s in enumerate(['0110110','1111111','1111111','0111110','0011100','0001000']):
        for i,v in enumerate(s):
            if v=='1':box(x+(i-3)*k,y+j*k,k,k,pink if j<3 else '#ed3658')
    box(x-k*2,y+k,k,k,cream)
def sea(reunion):
    t=u(140,344) if reunion else u(175,345)
    gradient('#182453' if reunion else '#09588a','#ffbe8d' if reunion else '#ffe6a3',380)
    for i in range(80):
        x=rng.randrange(360);y=rng.randrange(300)
        if i%8:box(x,y,1,1,cream)
        else:star(x,y,2+sin(f*.06+i),cream)
    sun=277 if reunion else 94
    sy=348-87*t
    glow(sun,sy,127,gold);dot(sun,sy,44,'#fff0b0')
    for n,c in enumerate(['#87699b','#494b81','#23375c'] if reunion else ['#74b4bf','#4387a2','#196188']):
        for i in range(90):
            x=i*4; y=round((333+n*14-(.5+.5*cos(.017*x+n*3))*(72+22*cos(x*.065+n))-rng.random()*8)/4)*4
            box(x,y,4,380-y,c)
            if n==2 and i%2==0:poly([(x-5,y+4),(x,y-19-rng.random()*12),(x+5,y+4)],c)
    box(0,372,360,268,'#173159' if reunion else '#075377')
    for i in range(460):
        y=rng.randrange(372,640);x=rng.randrange(360)+9*sin(i+f*.03);w=rng.randrange(2,20)
        c=rng.choice(['#275682','#203e70'] if reunion else ['#0c6a90','#1988a2'])
        if abs(x-sun)<rng.random()*53:c=rng.choice([gold,'#da807c',cream])
        box(x,y,w,1+i%2,c)
    if reunion:
        # The lighthouse beam sweeps over the approaching boat.
        box(36,226,38,130,cream)
        for y in (245,290,335):box(36,y,38,19,'#ef6853')
        box(62,226,12,130,'#833c61');box(28,219,54,8,ink);box(38,195,34,24,gold)
        poly([(25,195),(55,173),(85,195)],ink);box(53,160,4,21,ink)
        beam=Image.new('RGBA',im.size);by=236+99*sin(.03*f)
        ImageDraw.Draw(beam).polygon([(55,202),(360,by-45),(360,by+60),(55,215)],(255,234,167,52))
        im.paste(beam,mask=beam);glow(54,205,65,gold)
        poly([(-5,315),(88,343),(129,378),(0,383)],'#1c2044')
    else:
        im.paste('#aeccdb',(0,0,360,640),Image.new('L',im.size,int(207*(1-t))))

def bird(x,y,k,c=gold,penguin=False,face=1,hat=False):
    def b(a,b,w,h,col):box(x+k*(a if face==1 else -a-w),y+k*b,w*k,h*k,col)
    b(-9,-10,18,10,ink);b(-10,-9,20,7,ink);b(-7,-19,15,14,ink);b(-6,-20,13,2,ink)
    b(-9,-9,18,7,c);b(-7,-6,14,5,cream);b(-6,-18,13,12,c);b(-6,-19,11,2,c)
    if penguin:b(-4,-15,11,9,cream);b(-9,-11,3,8,c)
    b(-9,-9+sin(f*.08),7,4,'#455087' if penguin else '#f69434');b(-8,-9+sin(f*.08),6,2,c)
    b(1,-15,2,3 if (f+int(k)*5)%114>6 else 1,ink);b(5,-12,6,3,'#ff7a38');b(5,-12,6,1,'#ffb542');b(-2,-12,2,1,pink)
    if penguin:
        b(-5,-1,4,2,'#ff8b40');b(2,-1,4,2,'#ff8b40');b(-8,-10,16,2,mint if face==1 else pink);b(-12,-10,6,2,mint if face==1 else pink)
    if hat:
        b(-9,-20,17,2,'#30557d');b(-7,-21,13,1,cream)
        for i in range(9):b(-5+i,-22-i,10-i,1,'#233859')

def fin():
    sea(False);t=u(175,345); x=122+114*u(0,172)-67*t+25*sin(f*.021);y=337+72*t+5*sin(f*.067)
    bird(x,y,5,hat=True)
    if t<1:
        mist=Image.new('L',im.size);p=ImageDraw.Draw(mist)
        p.rectangle((0,y-101,360,y+4),fill=int(255*(1-t)))
        for j in range(17):p.line((0,y-118+j,360,y-118+j),fill=int(255*(1-t)*clamp(j/16)))
        im.paste('#afcbd9',(0,0,360,640),mist)
        for i in range(19):box((i*61-f*.38)%530-154,232+i*12,(111+i%4*14)*(1-t)+1,2,'#b7d2df' if t<.5 else '#bcd8db')
    for i in range(5):
        a=(i*.2+f/145)%1;w=52+62*a
        yy=y-102*(1-t)
        d.arc((x-w,yy-10-a*13,x+w,yy+4+a*19),1,179,fill=cream,width=1)
    for i in range(3):
        xx=475+i*63-372*u(331,558)
        bird(xx,474+sin(f*.08+i)*5,2.1,face=-1,hat=True)
    if f>382:fireworks(x-4,277,f-382,gold)

def reunion():
    sea(True)
    for i in range(15):
        y=468+i*15;w=111+i*9
        box(180-w,y,2*w,15,ink);box(181-w,y,2*w-3,12,'#8c5363' if i%2 else '#a45e5d');box(181-w,y,2*w-3,2,'#eb9970')
        for j in range(4):box(190-w+rng.randrange(w+30),y+4+j*2,rng.randrange(5,48),1,'#673958')
    a=u(328,466); b=u(439,508);x=453-179*a-65*b;y=432-4*sin(f*.08)+62*b-115*sin(b*pi)
    poly([(x+65*b-60,428),(x+65*b+76,428),(x+65*b+53,456),(x+65*b-35,456)],'#944660');box(x+65*b-63,424,141,9,gold)
    bird(x,y,3.2+.8*b,'#40447d',True,-1)
    bird(123+27*b,493-25*sin(pi*b),4.1,'#262e53',True)
    if f>498:heart(180,367-u(498,560)*28,5+sin(f*.12))
    for i in range(7):fireworks(66+i*44,236+48*sin(i*2),f-467-i*29,[mint,pink,gold][i%3])

def cave():
    t=u(186,326);gradient('#20144b','#8262c2')
    for i in range(18):
        x=i*22;y=rng.randrange(70,245);box(x,0,22,y,'#191238');box(x,y,7,rng.randrange(10,44),'#3a2366')
        for sign in (-1,1):
            x=0 if sign<0 else 360;w=rng.randrange(14,52);box(x-w//2,i*40,w,41,'#352468')
    for i in range(68):
        x=rng.randrange(360);y=rng.randrange(220,532);star(x,y,1.8+sin(f*.07+i),mint)
    box(0,438,360,202,'#271948')
    for x in range(0,360,20):box(x,438,20,rng.randrange(5,23),'#8d65cb')
    for i in range(24):
        x=rng.choice([rng.randrange(0,80),rng.randrange(280,360)]);y=rng.randrange(470,645);h=rng.randrange(25,101)
        poly([(x,y),(x-10,y-h+20),(x,y-h),(x+10,y-h+20),(x+12,y)],'#573bad');poly([(x,y),(x,y-h),(x+10,y-h+20)],'#56d4ea')
    eyes=[]
    for i,(x,y,k) in enumerate([(76,339,3.2),(279,321,3.6),(177,271,4.3)]):
        y+=8*sin(f*.073+i*5)-21*abs(sin(f*.06+i))*u(320,355)
        for s in (-1,1):
            q=sin(f*.22+i)*19
            poly([(x,y+21),(x+s*44,y-11+q),(x+s*61,y-10+q),(x+s*52,y+12+q),(x+s*37,y+10+q),(x+s*28,y+27+q),(x,y+43)],'#201638')
            box(x+s*6*k-6,y-6*k,12,6*k,ink);box(x+s*6*k-4,y-4*k,8,4*k,pink)
        box(x-8*k,y-3*k,16*k,14*k,ink);box(x-7*k,y-2*k,14*k,11*k,'#593788');box(x-4*k,y+4*k,8*k,5*k,'#bd8bdd')
        for s in [-1,1]:eyes.append((x+s*k*4,y,k))
        box(x-k,y+3*k,k*2,k,pink);box(x-k*2,y+5*k,k,2*k,cream);box(x+k,y+5*k,k,2*k,cream)
        poly([(x-18,y-9),(x,y-55),(x+18,y-9)],(mint,pink,gold)[i]);box(x-13,y-22,26,6,cream);dot(x,y-55,5,gold)
    box(109,427,142,9,cream);box(121,389,118,39,'#d65773');box(121,407,118,7,'#ffbd7d');box(121,383,118,13,cream)
    for i in range(6):box(125+19*i,391,10,8+i%3*4,cream)
    for i in range(3):
        x=155+25*i;box(x,359,7,24,(mint,pink,gold)[i]);glow(x,351,41,gold);star(x+3,352,8+sin(f*.28+i)*2,gold)
    im.paste('#090821',(0,0,360,640),Image.new('L',im.size,int(250*(1-t))))
    for i,(x,y,k) in enumerate(eyes):
        if f<abs(i//2-2)*36:continue
        box(x-k,y,2*k,k*(1 if (f+i//2*15)%125<7 else 2.6),cream);box(x,y,k,k,mint)
    for i in range(100):
        x=rng.randrange(360);y=(f-318)*(1.5+i%7*.26)-rng.randrange(410)
        if y>0:box(x+15*sin(i+f*.07),y,4,3+i%5,(gold,mint,pink)[i%3])

def flower(x,y,k):
    for j,row in enumerate(['  pp pp  ',' pprrrpp ','prwwrrrrp','prwrrrdrp',' prrdddp ','  ppppp  ','    g  G ',' GG g GG ','  Gggg   ','    g    ']):
        for i,c in enumerate(row):
            if c!=' ':box(x+(i-4)*k,y+(j-5)*k,k,k,dict(p='#a32050',r='#ff405c',w=cream,d='#d61448',g='#13bc87',G=mint)[c])
def lava():
    gradient('#300f39','#ff572f',436);box(0,414,360,226,'#ff6e28')
    for i in range(18):
        x=i*20;y=rng.randrange(120,327);box(x,0,20,y,'#260e2e');box(x,y,8,19,'#57143c')
        if i in (1,4,14,16):
            box(x,y,14,422-y,'#ff9528');box(x,y,5,424-y,gold)
            for j in range(4):box(x+1,y+(f*2+j*63)%(406-y),10,7,'#fff396')
    for i in range(150):
        x=rng.randrange(360);y=rng.randrange(420,640);box(x+sin(f*.07+i)*11,y,rng.randrange(6,55),rng.randrange(3,10),[gold,'#cc3131','#ffad36'][i%3])
        box(x,420-(f*(1+i%4*.4)+i*83)%409,2,4,gold)
    glow(180,389,212,gold,.79)
    for i in range(5):
        t=clamp((f-i*27)/86);x=53+54*i;y=229+t*205-45*sin(t*pi)
        if t<1:
            box(x-13,y,28,27,ink);box(x-10,y+3,22,21,'#998594');box(x-9,y+5,8,7,'#dec1aa');box(x+3,y+15,8,6,'#63576e')
        fireworks(x,445,f-i*27-86,gold)
    a=u(100,164);b=u(297,311)-u(312,332);x=180+sin(.92*f)*8*b;y=315+13*sin(f*.078)+b*16;k=6+a*10
    if f>=95:
        glow(x,y,117,mint,.31);box(x-k*6,y-k*6,12*k,12*k,ink);box(x-k*6+3,y-k*6+3,12*k-6,12*k-6,mint);box(x-k*6+8,y-k*6+8,12*k-16,12*k-16,'#231b41');flower(x,y,k)
        if f>204:
            xx=x+69;yy=y+69;dot(xx,yy,31,ink);d.arc((xx-11,yy-18,xx+11,yy+15),180,360,gold,5);box(xx-17,yy-4,34,23,gold);box(xx-3,yy+2,6,9,ink)
    for i in range(3):fireworks(125+53*i,311,f-322-i*9,mint)
    if f>413:heart(180,257-17*u(413,465),5)

@lru_cache(None)
def font(n):return ImageFont.truetype(str(root/'public/inter_bold.otf'),n)
def words(s,y,n,c=cream,back=None,width=302):
    n=round(n*3)
    while font(n).getlength(s)>width*3:n-=2
    x=540;y=int(y*3);r=round(n*.78);w=int(font(n).getlength(s)/2)+43
    if back:d.rounded_rectangle((x-w,y-r,x+w,y+r),radius=r,fill=back)
    else:d.text((x,y+10),s,font=font(n),anchor='mm',fill=ink,stroke_width=9,stroke_fill=ink)
    d.text((x,y),s,font=font(n),anchor='mm',fill=c,stroke_width=0 if back else 7,stroke_fill=ink)
def frame(name,num):
    global im,d,rng,f
    f=num;rng=random.Random(321);im=Image.new('RGB',(360,640));d=ImageDraw.Draw(im)
    {'EN09':fin,'RU09':cave,'EN10':reunion,'RU10':lava}[name]()
    ru=name.startswith('RU');accent={'EN09':gold,'RU09':mint,'EN10':gold,'RU10':mint}[name]
    if f>=567:
        a=u(567,589);im.paste(ink,(0,0,360,640),Image.new('L',im.size,round(96*a)))
    im=im.resize((1080,1920),Image.Resampling.NEAREST);d=ImageDraw.Draw(im)
    if f>=576:
        y=109+round(53*(1-u(576,602)));logo=mark.resize((167,167));im.paste(logo,(456,3*y-83),logo)
        words('Phaze Client',y+64,40,accent);words(films[name],y+110,19,cream,ink)
        words('Скачать на Modrinth' if ru else 'Get it on Modrinth',516+3*sin(f*.09),19,ink,accent)
    else:
        words('Phaze Client' if f<150 else films[name],53,15,accent,ink)
        if name=='EN09':
            lines=('IS THAT','A SHARK?!') if f<150 else ('Thin out','the fog…') if f<337 else ('Oh.','QUACK.') if f<449 else ('A whole','quack pack!')
        elif name=='RU09':
            lines=('Кто там','в темноте?!') if f<162 else ('Добавим','света…') if f<316 else ('С ДНЁМ','РОЖДЕНИЯ!')
        elif name=='EN10':
            lines=('“Meet me here','on day 100.”') if f<194 else ('Will you','remember?') if f<365 else ('Wait…',) if f<449 else ('“I promised.”',)
            words('Day '+str(98+int(f>130)+int(f>306)),548,18,ink,accent)
        else:
            lines=('Хлам —','в лаву!') if f<109 else ('Стой! Это же','её цветок!') if f<204 else ('Запру','слот.') if f<300 else ('Опять Q?!',) if f<404 else ('Фух.','Цел!')
            if 287<f<407:words('Q',485,32,ink,cream)
        for i,line in enumerate(lines):words(line,115+46*i+7*(1-u(0,19))+2*sin(f*.067+i),39,accent if i or len(lines)==1 else cream)
    return im

def score(name):
    sr=48000;bus=np.zeros((sr*12,2));index=list(films).index(name);rnd=np.random.default_rng(index)
    def tone(at,hz,sec,amp,pan=0,slide=0,noise=0):
        start=round(at*800);t=np.arange(min(round(sec*sr),len(bus)-start))/sr
        p=2*pi*(hz*t+slide*t*t/(2*sec));a=(np.sin(p)+.27*np.sin(2.003*p)+noise*rnd.normal(size=len(t)))
        a*=amp*np.exp(-t*4/sec)*np.minimum(t*300,1)*np.minimum(1,(sec-t)*150)
        bus[start:start+len(a)]+=a[:,None]*[1-pan,1+pan]
    def note(f,n,d,v,pan=0):tone(f,440*2**((n-69)/12),d,v,pan)
    key=[59,62,57,64][index];step=[24,20,30,18][index];reveal=[337,316,449,320][index]
    for j,at in enumerate(range(0,720,step)):
        if reveal-32<at<reveal or at>680:continue
        bright=at>=reveal;rootnote=key+([0,5,7,0] if bright else [-3,-5,0,2])[j//4%4]
        if j%2==0:note(at,rootnote-12,.95,.21);tone(at,117,.18,.16,slide=-90)
        if j%4==2:tone(at,210,.095,.046,noise=1.9)
        notes=([0,4,7,12,16,12,7,4] if bright else [0,7,3,12,7,10,3,7]);n=rootnote+notes[(j+index)%8]
        note(at,n,.49,.125,.32*sin(j));note(at+step*.76,n+12,.32,.046,-.38*sin(j))
        if bright:note(at+step*.5,n+7,.19,.061,.4)
    for at in [reveal,576]:
        for j,n in enumerate([0,7,12,16,19]):note(at+j*5,key+n,1.15,.13,.18*(j-2))
    if name=='EN09':
        for at in [46,107,163]:tone(at,123,.51,.2,slide=-64)
        for at in [358,381,452,486,531]:
            for h in range(1,6):tone(at,540*h,.18,.14/h,slide=-275*h,noise=.04)
    elif name=='RU09':
        for at in [0,36,72,190]:tone(at,890,.15,.14,slide=-507)
        for i in range(19):tone(320+9*i,650+i*46,.12,.07,.55*sin(i),slide=400)
    elif name=='EN10':
        for at in [130,306]:tone(at,710,1.3,.13)
        for j in range(7):tone(467+29*j,93,.51,.096,.47*sin(j),noise=1.4)
    else:
        for i in range(5):tone(86+i*27,420,.31,.12,slide=-350,noise=.6)
        for at in [205,300,311]:tone(at,166,.12,.27,noise=.25)
        for at in [416,428,481,493]:tone(at,92,.17,.26,slide=-34)
    bus[-18000:]*=np.linspace(1,0,18000)[:,None]
    path=review/(name+'.wav')
    with wave.open(str(path),'wb') as w:
        w.setparams((2,2,sr,0,'NONE','NONE'));w.writeframes((np.tanh(bus*1.77)*30000).astype('<i2').tobytes())
    return path

if __name__=='__main__':
    if 'proof' in sys.argv:
        sheet=Image.new('RGB',(1080,1280))
        for i,name in enumerate(films):
            for j,n in enumerate([90,225,318,386,519,660]):sheet.paste(frame(name,n).resize((180,320)),(j*180,i*320))
        sheet.save(review/'tides.jpg',quality=94)
    else:
        for name in sys.argv[1:] or films:
            cmd=['ffmpeg','-v','error','-y','-f','rawvideo','-pix_fmt','rgb24','-s','1080x1920','-r','60','-i','-','-i',str(score(name)),'-c:v','libx264','-preset','veryfast','-crf','16','-threads','3','-pix_fmt','yuv420p','-c:a','aac','-b:a','256k','-movflags','+faststart',str(out/(name+'.mp4'))]
            with subprocess.Popen(cmd,stdin=subprocess.PIPE) as proc:
                for n in range(720):proc.stdin.write(frame(name,n).tobytes())
            if proc.returncode:raise RuntimeError(name)
            print(name,flush=True)

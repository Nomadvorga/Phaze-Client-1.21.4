# /// script
# dependencies = ["numpy", "pillow"]
# ///
import sys, random, wave, subprocess
from pathlib import Path
from math import sin,cos,pi
from functools import lru_cache
import numpy as np
from PIL import Image,ImageDraw,ImageColor
sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'stories'))
import tides as a
from tides import box,poly,glow,star,words,cream,mint,gold,ink,u,clamp
out=a.root/'out/blocks'; review=out/'review';review.mkdir(parents=True,exist_ok=True)
def shade(c,s):return tuple(min(255,int(v*s)) for v in ImageColor.getrgb(c))
@lru_cache(None)
def tile(c,k,seed):
    r=random.Random(seed);w=k//3;h=k//6
    img=Image.new('RGBA',(k+w,k+h));d=ImageDraw.Draw(img)
    d.polygon([(0,h),(w,0),(k+w,0),(k,h)],shade(c,1.33));d.polygon([(k,h),(k+w,0),(k+w,k),(k,k+h)],shade(c,.57))
    d.rectangle((0,h,k-1,k+h),c)
    for j in range(44):
        x=r.randrange(k-2);y=r.randrange(k-2);q=max(1,k//10)
        d.rectangle((x,y+h,min(k-1,x+q),min(k+h,y+h+q)),shade(c,r.uniform(.77,1.18)))
    d.line((0,h,k,h),shade(c,1.45));d.line((0,k+h-1,k,k+h-1),shade(c,.72))
    return img
def block(x,y,k,c,grass=False):
    t=tile(c,k,int(x)%5);a.im.paste(t,(int(x),int(y-k//6)),t)
    if grass:
        w=k//3;h=k//6
        poly([(x,y),(x+w,y-h),(x+k+w,y-h),(x+k,y)],'#a3d95c');box(x,y,k,5,'#67af4f')
        for i in range(0,k,4):box(x+i,y+3,4,2+(i*7)%7,'#579248')

def player(x,y,k=4,face=1,walk=0,action=0,other=False):
    skin='#e39c65';cloth='#fd6248' if other else '#25e5ba';hair='#512e30' if other else '#20203a'
    def part(cx,cy,w,h,col,angle=0,detail=()):
        def p(i,j):return (x+face*k*(cx+i*cos(angle)-j*sin(angle)),y+k*(cy+i*sin(angle)+j*cos(angle)))
        def r(i,j,l,m,c):poly([p(i,j),p(i+l,j),p(i+l,j+m),p(i,j+m)],c)
        r(-.28,-.22,w+.56,h+.45,'#100f27');r(0,0,w,h,col);r(0,0,1.4,h,shade(col,.72));r(1.4,0,w-1.4,.5,shade(col,1.22))
        for item in detail:r(*item)
    s=.87*sin(f*.135)*walk
    for i in (1,-1):part(i*1.72-2,-12,4,12,'#454471',s*i,[(0,8,4,3,hair),(0,11,4,1,cream),(2,9,2,1,cloth)])
    def arm(i,ang):part(i*5-2,-24,4,12,cloth,ang,[(0,8,4,1,hair),(0,9,4,3,skin),(0,4,4,1,cream)])
    arm(1,-s-action);part(-4,-24,8,12,cloth,detail=[(1,-.1,6,2,hair),(2,2,1,4,cream),(6,2,1,3,cream),(2,8,5,2,shade(cloth,.69)),(0,11,8,1,hair)])
    arm(-1,s+action*.38)
    part(-4.5,-32.5,9,8.5,hair,detail=[(2,3,7,5.5,skin),(2,3,2,2,hair),(5,2,2,2,hair),(4,5,2,1,cream),(5,5,1,1,ink),(7,5,2,1,cream),(8,5,1,1,ink),(0,1,9,1,cloth),(0,3,2,3,gold),(6,7,1.5,.5,'#a45741')])

def sky():
    a.gradient('#183d74','#ffbf83',410);glow(244,218,120,gold);box(217,191,54,54,'#fff7bd')
    for i in range(12):box((i*89-f*.13)%454-80,70+(i*51)%165,68,7,'#ffd3ac')
    for j,c in enumerate(['#946288','#514477','#263757']):
        for i in range(26):
            x=i*15;y=279+59*j+round(43*sin(i*.56+j)+11*cos(4*i));box(x,y,15,640-y,c)
            if j==2:
                for z in range(4):box(x+z*3,y-9*(z+1),30-6*z,15,c)
def cliff(x,y,n):
    for i in range(n):
        for j in reversed(range(9)):block(x+i*36,y+36*j,36,'#875239' if j<2 else '#544b64',j==0)
def fog():
    sky();t=u(154,304);cliff(250,381,4);player(310,380,3,-1,0,1.9+.4*sin(f*.15),True)
    for i in range(5):block(115+i*27,392,27,'#ad7043')
    a.im.paste('#afc6da',(0,0,360,640),Image.new('L',a.im.size,round(249*(1-t))))
    cliff(-29,394,4);w=u(278,479);x=65+w*185
    player(x,393-11*w-abs(sin(f*.135))*6*(277<f<479),4,1,float(277<f<479),u(472,502)*1.8)
    if f>465:a.heart(281,232-20*u(465,537),4)
def mine():
    t=u(156,300);a.gradient('#190f37','#6e4996')
    for i in range(10):
        for j in range(5+i%3):block(i*40-16,j*40,40,'#372a52')
    for i in (0,1,8,9):
        for j in range(5,12):block(i*40-20,j*40,40,'#473b65')
    for i in range(10):
        for j in range(6):block(i*40-17,432+j*40,40,'#534363')
    for i in range(3):
        x=223+38*i;y=394-38*(i%2);block(x,y,38,'#4e577a')
        for j in range(7):box(x+4+(j*13)%26,y+4+(j*9)%29,6,5,mint)
    for i in range(7):star(230+i*14,357+sin(f*.05+i)*45,3+sin(f*.1+i),cream)
    a.im.paste('#0c0a1b',(0,0,360,640),Image.new('L',a.im.size,int(253*(1-t))))
    x=92+99*u(284,408);player(x,431,4,1,float(285<f<404),1.22)
    box(x+59,338,5,22,'#783d28')
    if f<99:glow(x+61,334,91,gold);box(x+57,328,9,12,gold)
    if f>413:
        for i in range(14):
            b=clamp((f-413-i*3)/75);xx=219+85*b*cos(i*5);yy=385-83*sin(pi*b)+38*b
            box(xx,yy,7,7,mint);star(xx,yy,3,cream)
def castle():
    sky();cliff(-8,422,11)
    for i in range(15):
        n=8 if i<3 or i>11 else 5
        for j in range(n):
            t=u(109+j*32+abs(i-7)*7,137+j*32+abs(i-7)*7)
            if t>0 and (j!=n-1 or i%2==0):block(i*24,398-24*j-151*(1-t),24,'#76778b')
        if f>359 and i in (1,13):box(i*24+10,302,8,39,ink);box(i*24+11,305,5,26,gold)
    for i in range(5):
        for j in range(3):block(109+28*i,393-j*28,28,'#965932',j==2)
    box(161,365,34,56,'#572d28');box(165,368,25,51,'#c88548');box(170,371,16,16,gold);box(183,395,4,4,ink)
    x=64+u(380,496)*85;player(x,424,3.2,1,float(380<f<496),1.1*abs(sin(f*.14)) if 114<f<370 else 0)
    if f>463:glow(177,378,64,gold);a.heart(178,302-17*u(463,537),4)
    for i in range(3):a.fireworks(75+i*110,236,f-400-i*54,gold)
def bucket(x,y,k):
    box(x-5*k,y-4*k,10*k,8*k,ink);box(x-4*k,y-3*k,8*k,7*k,'#a6b6ce');box(x-4*k,y-3*k,8*k,3*k,'#376aff');box(x-3*k,y-3*k,4*k,k,'#81eaff');box(x+k,y,2*k,3*k,cream)
    if f>=432:box(x-4*k,y-3*k,8*k,3*k,'#596078')
def fall():
    sky();t=u(211,446);x=93+125*u(120,304);y=313+125*t-26*sin(pi*u(120,252))
    for row in range(3,-1,-1):
        top=314-499*t+324*row
        if top<640:
            if not row:cliff(-28,top,5)
            else:
                for i in range(5):
                    for j in range(9):block(-28+i*36,top+j*36,36,'#544b64')
    cliff(-10,438+422*(1-t),11)
    if .04<t<.99:
        for i in range(26):box((i*87)%360,(i*79-1127*t)%610,1,26*(1-t)+1,cream)
    player(x,y,4,1,.4,1.54);bucket(x+62,y-93,3)
    if f>=432:
        w=25+116*u(432,496);box(x-w,422,w*2,21,'#2562de');box(x-w,422,w*2,4,'#86ffff')
        for i in range(39):
            z=clamp((f-432-i%9)/69);box(x+sin(i*74)*z*152,430-104*sin(pi*z)*(.6+.4*sin(i)),5,6,mint)

def frame(name,n):
    global f
    a.f=f=n;a.im=Image.new('RGB',(360,640));a.d=ImageDraw.Draw(a.im)
    scenes={'EN09':(fog,[(0,'“Use the bridge!”'),(147,'“What bridge?”'),(307,'Oh. That bridge.'),(473,'“Told you.”')]),'RU09':(mine,[(0,'Последний факел…'),(102,'Погас.'),(190,'Добавлю света.'),(328,'Я ПРОШЁЛ МИМО?!'),(475,'Целая жила!')]),'EN10':(castle,[(0,'“A dirt hut?”'),(132,'“Give me 30 days.”'),(382,'“You kept the hut?”'),(477,'“It’s home.”')]),'RU10':(fall,[(0,'Только не вниз…'),(153,'СОРВАЛСЯ!'),(283,'Ой. Нажал Q!'),(362,'Слот заперт.'),(457,'ЖИВОЙ!')])}
    draw,lines=scenes[name];draw();ru=name.startswith('RU')
    if f<574:
        box(43,498,274,33,ink)
        for i in range(9):
            x=46+i*30;box(x,501,27,27,'#544d61');block(x+5,509,13,['#57ab6f','#b5774b','#736877'][i%3])
        a.d.rectangle((134,499,165,529),outline=cream,width=3)
        if name=='RU10':
            bucket(150,514,2);box(159,517,10,10,gold);a.d.arc((160,511,168,524),180,360,gold,2)
        for i in range(10):a.heart(47+i*13,484,1.55)
    else:a.im.paste(ink,(0,0,360,640),Image.new('L',a.im.size,int(135*u(574,594))))
    a.im=a.im.resize((1080,1920),Image.Resampling.NEAREST);a.d=ImageDraw.Draw(a.im)
    if f<574:
        words('Phaze Client' if f<120 else a.films[name],57,15,mint,ink)
        words([s for t,s in lines if t<=f][-1],124+sin(f*.065)*2,33,gold if f>407 else cream)
        if name=='EN10':words('Day '+str(1+round(30*u(132,379))),182,19,ink,mint)
        if name=='RU10' and 282<=f<365:words('Q',190,22,ink,gold)
    else:
        logo=a.mark.resize((151,151));a.im.paste(logo,(464,202),logo);words('Phaze Client',159,39,mint);words(a.films[name],210,19,cream,ink);words('Скачать на Modrinth' if ru else 'Get it on Modrinth',497,20,ink,gold)
    return a.im

def music(name):
    i=list(a.films).index(name);sr=48000;r=np.random.default_rng(i);mix=np.zeros((12*sr,2))
    def play(frame,hz,dur,amp,end=0,noise=0,pan=0):
        pos=frame*800;t=np.arange(min(round(dur*sr),len(mix)-pos))/sr
        phase=2*pi*(t*hz+end*t*t/(2*dur));z=np.sin(phase+.54*np.sin(phase*2)*np.exp(-12*t))+noise*r.normal(size=len(t))
        z*=np.exp(-4*t/dur)*amp*np.minimum(1,300*t)*np.minimum(1,(dur-t)*180)
        mix[pos:pos+len(t)]+=z[:,None]*[1-pan,1+pan]
    step=[24,20,30,18][i];key=[57,62,54,60][i];cue=[300,314,381,432][i]
    for j,at in enumerate(range(0,690,step)):
        if cue-32<at<cue:continue
        base=key+[0,-3,5,7][(j//4)%4];seq=[0,7,12,4,16,7,14,12] if at>=cue else [0,3,7,10,12,7,3,7]
        hz=440*2**((base-69)/12);play(at,hz*2**(seq[(j+i)%8]/12),.54,.16,pan=.31*sin(j))
        if j%2==0:play(at,hz/2,.84,.23);play(at,116,.18,.18,-93)
        else:play(at,240,.13,.05,noise=1.5)
        play(at+step//2,6100,.06,.025,noise=2,pan=.4)
    for at in [cue,574]:
        for j,hz in enumerate([392,494,587,784]):play(at+5*j,hz,.8,.17)
    if i==0:
        for j in range(12):play(285+16*j,157,.13,.12,-60,.38)
    if i==1:
        play(98,317,.23,.14,-241,.74)
        for j in range(9):play(414+9*j,870+j*76,.21,.12)
    if i==2:
        for j in range(22):play(127+11*j,180+j*4,.14,.14,-43,.35)
    if i==3:
        play(153,860,3.7,.092,-750,.45);play(284,243,.12,.24,-90);play(433,122,.74,.17,-51,.82)
    mix[-18000:]*=np.linspace(1,0,18000)[:,None];path=review/(name+'.wav')
    with wave.open(str(path),'wb') as w:
        w.setparams((2,2,sr,0,'NONE','NONE'));w.writeframes((np.tanh(mix*1.65)*30000).astype('<i2').tobytes())
    return path

if __name__=='__main__':
    if 'proof' in sys.argv:
        sheet=Image.new('RGB',(900,1280))
        for i,name in enumerate(a.films):
            for j,n in enumerate([76,210,346,510,660]):sheet.paste(frame(name,n).resize((180,320)),(j*180,i*320))
        sheet.save(review/'valley.jpg',quality=94)
    else:
        for name in sys.argv[1:] or a.films:
            with subprocess.Popen(['ffmpeg','-v','error','-y','-f','rawvideo','-pix_fmt','rgb24','-s','1080x1920','-r','60','-i','-','-i',music(name),'-c:v','libx264','-preset','veryfast','-crf','16','-threads','4','-pix_fmt','yuv420p','-c:a','aac','-b:a','256k','-movflags','+faststart',out/(name+'.mp4')],stdin=subprocess.PIPE) as proc:
                for n in range(720):proc.stdin.write(frame(name,n).tobytes())
            if proc.returncode:raise RuntimeError(name)
            print(name,flush=True)

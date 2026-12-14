# uv run --no-project --with pillow --with numpy python story.py [preview|EN01|RU01]
from PIL import Image,ImageDraw,ImageFont,ImageColor
import numpy as np, random, sys, subprocess as sp, wave, os
from math import sin,cos,pi,exp
from functools import lru_cache
from pathlib import Path
os.chdir(Path(__file__).parent)
out=Path('../../out/stories');out.mkdir(parents=True,exist_ok=True)
ink='#211632'; cream='#fff6d6'; gold='#ffdc59'; mint='#69ffe8'; pink='#ff5386'; blue='#2882ff'
def ramp(a,b,t): return min(1,max(0,(t-a)/(b-a)))
def ease(a,b,t):
    u=ramp(a,b,t);return u*u*(3-2*u)
def box(x,y,w,h,c): d.rectangle((round(x),round(y),round(x)+max(1,round(w))-1,round(y)+max(1,round(h))-1),c)
def poly(p,c): d.polygon(p,c)
def star(x,y,s,c=cream):
    box(x-s,y,2*s+1,2,c);box(x,y-s,2,2*s+1,c)
def heart(x,y,s):
    for i,row in enumerate(['0110110','1222221','1222221','0122210','0012100','0001000']):
        for j,k in enumerate(row):
            if int(k): box(x+(j-3)*s,y+i*s,s,s,[None,ink,pink][int(k)])
    box(x-2*s,y+s,s,s,cream)
@lru_cache(None)
def font(n): return ImageFont.truetype('C:/Windows/Fonts/ariblk.ttf',n)
def title(txt,y,n,c=cream,x=180,tag=None,angle=0,limit=324):
    while font(n).getlength(txt)>limit:n-=1
    f=font(n);w=round(f.getlength(txt))+30;h=int(n*1.65)+14
    layer=Image.new('RGBA',(w,h));a=ImageDraw.Draw(layer);l,b,r,e=f.getbbox(txt)
    if tag:
        for off,col in [(4,ink),(0,tag)]:a.rounded_rectangle((1,6+off,w-2,h-7+off),10,col,ink,3)
    for off,col in ([(0,c)] if tag else [(5,ink),(0,c)]):
        a.text(((w-l-r)//2,(h-b-e)//2+off),txt,col,f,stroke_width=0 if tag else max(2,n//14),stroke_fill=ink)
    if angle:layer=layer.rotate(angle,Image.Resampling.BICUBIC,expand=True)
    im.paste(layer,(round(x-layer.width/2),round(y-layer.height/2)),layer)
def background(ru):
    global d
    r=random.Random(88);bg=Image.new('RGB',(360,640));d=ImageDraw.Draw(bg)
    colors=['#210e49','#802177','#ff7298','#5b276e','#1e1039'] if ru else ['#121741','#963e77','#ffab76','#224c81','#0e1c49']
    keys=[0,177,328,427,640]; a=np.array([ImageColor.getrgb(c) for c in colors]);arr=np.asarray(bg).copy()
    for i in range(3):arr[:,:,i]=np.interp(np.arange(640),keys,a[:,i])[:,None]
    bg=Image.fromarray(arr);d=ImageDraw.Draw(bg)
    if ru:
        for i in range(21):
            x=18*i; y=r.randrange(208,310);box(x,y,19,192,'#49205b')
            for j in range(y+6,400,11):box(x+6,j,6,6,r.choice(['#8b427a','#642966',gold]))
        for i in range(9):
            y=390+i*3+i*i*3
            for j in range(-8,8):
                def pt(i,j):return (180+j*(40+i*10),390+i*3+i*i*3)
                p=[pt(i,j),pt(i,j+1),pt(i+1,j+1),pt(i+1,j)]
                d.polygon(p,['#542275','#86318b','#442167','#632282'][(i+j)%4], '#bd50ad',2)
        for k in [0,158]:
            p=[(x,k+int(64*sin(x*pi/360))) for x in range(361)];d.line(p,ink,4)
            for x in range(12,360,24):
                y=p[x][1];box(x-5,y,11,15,ink);box(x-3,y+4,7,9,[gold,mint,pink][x//24%3]);box(x-2,y+5,3,5,cream)
    else:
        for size,col in [(81,'#ff947a'),(72,'#ffb373'),(61,'#ffe69e')]:d.ellipse((222-size,282-size,222+size,282+size),col)
        for i in range(23):box(r.randrange(360),r.randrange(250,335),r.randrange(9,62),3,'#ffcb90')
        for k,c in enumerate(['#ae5775','#673e6c','#303064']):
            for x in range(-35,430,52):
                y=r.randrange(190,260)+k*38+int(54*sin(pi*x/360));poly([(x-98,359),(x,y),(x+100,359)],c);poly([(x,y),(x+100,359),(x+19,359)],['#864875','#49356a','#202557'][k]);poly([(x,y),(x-25,y+int((359-y)*.255)),(x-5,y+15),(x+3,y+25),(x+11,y+16),(x+25,y+int((359-y)*.255))],['#ffc1a1','#d7919f','#8c80ad'][k])
        for x in range(0,360,6):
            y=357-r.randrange(9,46);poly([(x-10,359),(x,y),(x+10,359)],'#1a2453')
        for i in range(420):
            y=r.randrange(360,640);x=r.randrange(360);box(x,y,r.randrange(4,42),r.choice([1,2,3]),r.choice(['#ed9796','#fdb787']) if abs(x-204)<r.random()*63 and y<548 else r.choice(['#375488','#203868','#48649b']))
    noise=np.random.default_rng(10).normal(0,2.8,(640,360,1));return Image.fromarray(np.clip(np.array(bg)+noise,0,255).astype('uint8'))
bg=[background(i) for i in range(2)]
def ice(x,y,w,h=30):
    box(x,y,w,h,ink);box(x+2,y+3,w-4,h-6,'#3874b3');box(x+2,y+2,w-4,h*.59,'#64ceea');box(x,y,w,7,'#eaffff');box(x+6,y+7,w*.44,3,'#acfaff')
    for i in range(10,int(w)-5,19):box(x+i,y+7,5,(i%11)+5,'#a6f6ff')
def boot(x,y,s,good):
    c=mint if good else '#ff774d';b='#148cb5' if good else '#99314a'
    def q(a,f,w,h,col):box(x+a*s,y+f*s,w*s,h*s,col)
    q(-4,-9,8,9,ink);q(-4,-5,11,5,ink);q(-3,-8,6,6,b);q(-3,-4,9,3,b);q(-3,-8,6,2,c);q(-1,-4,7,2,c);q(-2,-8,2,1,cream);q(3,-4,2,1,cream)
    if not good:q(0,-8,1,3,ink);q(-1,-6,1,3,ink);q(0,-4,1,2,ink)
def actor(x,y,s,kind,phase=0,arms=0,bow=None,smile=False,scarf=True):
    # Feet anchor. Costume layers share skeleton with the HUD miniature.
    fox=kind=='fox';bun=kind=='bun';bird=kind=='bird';hero=kind=='hero'
    c,b,h=('#ff852e','#b63f32','#ffc659') if fox else ('#fff3e3','#be8abd','#ffffff') if bun else ('#354276','#192345','#6777ac') if bird else ('#ed3654','#982454','#ff865c')
    def q(a,f,w,l,col):box(x+a*s,y+f*s,w*s,l*s,col)
    def tile(a,f,w,l,col):q(a-1,f-1,w+2,l+2,ink);q(a,f,w,l,col)
    for sign in [-1,1]:
        u=sign*(4+phase*2);v=min(0,phase*sign*3)
        tile(u-3,-10+v,6,9,'#353264' if hero else b)
        if hero:boot(x+u*s,y+v*s,s*.74,t>=3.76)
        else:tile(u-3,-3+v,6,2,gold if bird else h)
    tile(-7,-17,14,11,b);q(-6,-16,11,9,c);q(-4,-15,8,8,cream if not hero else '#2f3151')
    for sign in [-1,1]:
        a=sign*(9+arms*3);f=-13-arms*7+sign*phase*2
        tile(6 if sign>0 else a,-15,abs(a)-5,4,b)
        tile(a-2,f,4,7,b);q(a-2,f,3,5,c);q(a-2,f+(0 if arms>.5 else 5),4,2,gold if hero else h)
    if hero and scarf:
        tile(-10,-17,18,3,mint);q(-18,-16+sin(12*t),10,3,'#15cdd0');q(-20,-17+sin(12*t),4,3,mint)
    if fox or bun:
        for a in [-9,4]:
            l=13 if bun else 6;tile(a,-29-l,5,l+1,c);q(a+1,-28-l,3,l-1,pink if bun else ink)
    tile(-10,-31,20,14,b);q(-10,-31,18,12,c);q(-9,-31,17,1,h);q(-10,-30,2,4,h)
    if hero:
        tile(-3,-36,6,4,cream);tile(-11,-28,22,3,h);q(-8,-24,16,7,'#ffbc84');q(-8,-24,3,2,'#62304b');q(-8,-22,2,1,'#62304b')
    else:
        q(-9,-22,18,5,cream);q(-6,-24,12,4,cream)
        if bird:q(-8,-28,7,7,cream);q(1,-28,7,7,cream)
    for a in [-6,3]:
        f=-26 if bird else -24 if not hero else -23
        if smile or (t+.13*kind.count('o'))%2.6<.09:q(a,f+1,3,1,ink);q(a+1,f,1,1,ink)
        else:q(a,f,3,4,ink);q(a,f,1,1,'white')
        q(a-1,f+4,4,1,'#ff8b88')
    if bird:tile(-2,-23,4,2,'#ffa739')
    elif not hero:q(-2,-22,4,2,ink);q(-1,-20,2,1,ink)
    if smile:q(-2,-20,4,1,ink);q(-1,-19,2,1,ink)
    elif hero:q(0,-20,2,2,ink)
    if bow:
        for a in [-6,1]:tile(a,-17,5,5,bow);q(a,-17,4,1,cream)
        tile(-1,-16,2,3,bow)
    if bird and scarf:tile(-10,-17,20,3,mint);q(5,-14,4,6,'#21c7d7')
def rescue():
    if t<5:
        x=267+9*t; y=433+4*sin(t*5);w=105-10*t
        ice(-5,428,142);ice(x-w/2,y,w);actor(x,y,2.95,'bird',0,.6+.4*sin(t*13),scarf=False)
        actor(45+45*ease(0,1.68,t),428-abs(sin(t*10))*6*(t<1.6)-26*sin(pi*ramp(3.5,4,t)),4.85,'hero',sin(t*10)*(t<1.6),.7 if t<1.7 else .1)
        if t<1.78:
            title('Hang on!',131,46,angle=4);title('!',275+6*sin(11*t),34,gold,x=x)
        else:
            title('Armor Notifier',104,29,mint,angle=2);title('Boots almost broke!',167,23,cream,tag='#841d42')
            for j in range(2):
                xx=133+j*94;sel=j==(t>=3.52);box(xx-42,486,84,84,mint if sel else ink);box(xx-38,490,76,76,'#302443');boot(xx-6,552,5.3,j);box(xx-28,558,56 if j else 5,4,mint if j else pink)
            if t>=3.76:
                title('Frost Walker',225,22,ink,tag=mint)
                for i in range(7): star(90+55*cos(i*3+t),415-(t-3.76)*55+i*4,4,mint)
    elif t<7.48:
        u=ease(5,7.45,t);x=45+208*u;y=433-6*abs(sin(t*12))-54*sin(pi*ramp(6.66,7.38,t));p=313-40*ease(7,7.47,t)
        ice(-5,433,88)
        for j in range(5):
            a=5.05+j*.39;v=ease(a,a+.23,t)
            if v:ice(81+j*38,433+30*(1-v),39);star(100+j*38,424-32*v,round(6*sin(pi*v)),mint)
        if t<7.35:ice(291,435+65*ease(6.84,7.35,t),45)
        actor(x,y,4.35,'hero',sin(t*12),.7);actor(p,431-60*ease(7,7.47,t)-42*sin(pi*ramp(7,7.47,t)),2.65,'bird',0,1,scarf=False)
        title('!',278,39,gold,314) if t<6.8 else None
    else:
        end=t>=9.65;s=4.95 if end else 6.35;y=548 if end else 518
        ice(50,y,260,53);actor(180,y,s,'hero',0,.85,None,True,t<7.65)
        actor(180+89*(1-ease(7.48,8.17,t)),y-37*s+142*(1-ease(7.48,8.17,t))-55*sin(pi*ramp(7.48,8.17,t))-abs(9*sin(t*6)),s*.61,'bird',0,.6+.4*sin(10*t),None,True,t>=8.32)
        if 7.65<=t<8.32:
            u=ease(7.65,8.32,t);a=180-98*sin(pi*u);b=411-192*u
            box(a-50,b,100,21,ink);box(a-47,b+3,94,15,mint);box(a-48,b+15,17,42,'#21c7d7')
        if 8.15<t<9.65:title('Keep the scarf.',97,34,angle=3)
        for i in [-1,1]:heart(180+i*95,330+18*sin(t*4+i),4)
def party():
    # The bunny expects a blue bow. All three guests have red ones.
    end=t>=9.65;meet=ease(6.5,7.85,t);dance=max(0,t-7.8);jump=abs(sin(dance*7))*28
    for j in [0,1]:
        x=70+j*220+(2*j-1)*meet*135;y=394+5*sin(7*t+j)
        actor(x,y,3.75,'fox',sin(7*t+j),.35+.3*sin(t*7+j),pink)
    x=232-4*meet+sin(dance*7)*11;y=511-jump-4*abs(sin(t*6));s=5.15 if not end else 4.55
    pose=sin(t*7)*(.8 if dance else .25);arms=.5+.5*sin(8*t) if 2.3<t<6.55 or dance else 0
    bow=blue if t>=5.12 else pink
    actor(x,y,s,'fox',pose,arms,bow,t>6.5)
    actor(76+41*meet+sin(dance*7)*11,528-17*meet-jump,4.4 if not end else 4,'bun',-pose,.8 if dance else .4+.35*sin(6*t),gold,t>6.5)
    if t<2.38:
        title('Лис, ты где?',102,38,angle=4)
        if t>=.56:title('Я в синем банте!',179,25,ink,tag=cream,angle=-3)
    elif t<6.52:
        box(17,53,146,212,ink);box(20,56,140,206,mint);box(23,59,134,200,'#361953');title('Paper Doll',80,20,mint,90)
        actor(90,245-(511-y)*.72,3.8,'fox',pose,arms,bow)
        title('Ой…' if t<5.12 else 'Вот!',142,38,cream,260,angle=-5)
        for j in range(2):
            xx=225+70*j;col=[pink,blue][j];box(xx-31,193,62,59,mint if col==bow else ink);box(xx-28,196,56,53,'#331c49')
            for a in [-21,3]:box(xx+a,212,18,21,col);box(xx+a,212,14,4,cream)
            box(xx-5,216,10,13,col)
        if t>=5.12:
            for i in range(9):star(x+48*sin(i*4+t),y-78+34*cos(i*4+t),4,cream)
    elif not end:
        title('Нашла!',132,48,gold,angle=4);heart(172,242+11*sin(7*t),7)
    if dance:
        for i in range(44):
            a=i*39+20*sin(i+t*5);b=(i*113+170*dance)%650
            if a%360<50 or a%360>310 or b>535:box(a%360,b,4,8,[gold,mint,pink][i%3])
def frame(ru,f):
    global im,d,t
    t=f/60;im=bg[ru].copy();d=ImageDraw.Draw(im)
    for j in range(78):
        x=(j*73+10*sin(t+j))%360;y=(j*127+15*t*(1+j%3))%640
        if j%6==1:star(x,y,round(2+1.5*sin(j+t*5)))
        else:box(x,y,2,2,cream)
    (party if ru else rescue)()
    if t>=9.65:
        dy=round(32*(1-ease(9.65,9.93,t)))
        title('Paper Doll' if ru else 'Armor Notifier',65+dy,21,mint)
        title('Phaze Client',123+dy,43,cream,angle=3)
        title('Скачать на Modrinth' if ru else 'Get it on Modrinth',194+dy,22,ink,tag=gold if ru else mint,angle=-2,limit=293)
    return im
def sheet(ru):
    page=Image.new('RGB',(1200,852))
    for i,time in enumerate([.65,2.75,4.4,5.65,6.8,7.32,7.77,8.8,10.7,11.8]):page.paste(frame(ru,int(time*60)).resize((240,426)),(240*(i%5),426*(i//5)))
    page.save(('RU01' if ru else 'EN01')+'.png')
if 'preview' in sys.argv:
    for ru in [0,1]:sheet(ru)
    sys.exit()

def score(ru,name):
    rate=48000;mix=np.zeros((rate*12,2));rng=np.random.default_rng(706)
    def note(at,hz,dur,vol,bend=0,pan=0,noise=0):
        i=round(rate*at);dest=mix[i:i+round(dur*rate)];u=np.arange(len(dest))/rate
        ph=2*pi*(u*hz+.5*bend*u*u/dur);v=np.sin(ph)+.22*np.sin(ph*2.001)+.12*np.sin(ph*3)
        if noise:v=(1-noise)*v+noise*rng.normal(size=len(u))
        v*=vol*np.minimum(1,u*440)*np.exp(-4*u/dur)*np.minimum(1,(dur-u)*110)
        dest+=v[:,None]*np.array([1-pan,1+pan])
    def hz(k):return 440*2**((k-69)/12)
    beat=.45 if ru else .4
    for i in range(27 if ru else 30):
        a=i*beat;root=([53,55,52,57,53,55,48,48] if ru else [50,46,43,45,46,48,53,53])[i//4]
        minor=root in ([52,57] if ru else [50,43]);third=3 if minor else 4
        note(a,hz(root-12),.45,.21);note(a,152,.17,.22,-129)
        if i%2:note(a,300,.14,.1,-100,0,.84)
        note(a+beat/2,6900,.075,.05,0,.24,.93)
        for j,k in enumerate([0,third,7,14]):
            note(a+(.2 if ru else j*.09),hz(root+k+12),.27 if ru else .63,.073,0,(j-2)*.15)
        if 1.7<a<2.4 or 4.8<a<5.6:continue
        k=([7,12,7,third,14,12,7,third] if ru else [12,7,third,7,14,12,7,12])[i%8]
        note(a,hz(root+k+12),.34 if ru else .63,.136);note(a+.15,hz(root+k+12),.48,.035,0,-.4)
    if ru:
        for a,h,b in [(.06,540,480),(.56,750,290),(2.38,930,-780),(2.56,540,-430),(5.12,660,340),(5.22,990,430),(6.52,760,740)]:note(a,h,.28,.29,b)
        for j in range(9):note(7.8+.45*j,345,.25,.19,520,(-1)**j*.4)
    else:
        for a in [.24,.39,7.26,8.34,8.48]:note(a,990,.18,.18,675,.32)
        for a in [1.78,1.99]:note(a,880,.3,.27);note(a+.05,1320,.29,.13)
        note(3.52,312,.13,.24,520);note(3.76,631,.6,.28,890)
        for j in range(5):
            a=5.05+j*.39;note(a,440,.21,.23,-340,j*.14-.3,.57);note(a+.06,hz([76,79,81,84,88][j]),.52,.2,0,j*.14-.3)
        note(6.81,270,.54,.18,-250,.27,.75);note(7.65,460,.5,.17,570,-.2,.38)
    for j in range(4):note(9.65+j*.087,hz(72+[0,4,7,12][j]),.74,.2)
    mix[-9600:]*=np.linspace(1,0,9600)[:,None]
    with wave.open(name+'.wav','wb') as w:
        w.setparams((2,2,rate,0,'NONE',''));w.writeframes((np.tanh(mix*1.55)*30000).astype('<i2').tobytes())
for ru,name in enumerate(['EN01','RU01']):
    if len(sys.argv)>1 and name not in sys.argv:continue
    score(ru,name);file=str(out/(name+'.mp4'))
    cmd=['ffmpeg','-y','-v','error','-filter_threads','2','-f','rawvideo','-pix_fmt','rgb24','-s','360x640','-r','60','-i','-','-i',name+'.wav','-vf','scale=1080:1920:flags=neighbor','-c:v','libx264','-preset','veryfast','-threads','2','-crf','15','-pix_fmt','yuv420p','-c:a','aac','-b:a','224k','-movflags','+faststart',file]
    with sp.Popen(cmd,stdin=sp.PIPE) as proc:
        for f in range(720):proc.stdin.write(frame(ru,f).tobytes())
        proc.stdin.close();assert proc.wait()==0
    sp.run(['ffprobe','-v','error','-show_entries','stream=codec_name,width,height,avg_frame_rate,duration,nb_frames,channels','-of','compact',file],check=True)
    select='+'.join('eq(n\\,%s)'%i for i in [47,162,256,338,414,443,470,515,585,670])
    sp.run(['ffmpeg','-y','-v','error','-threads','2','-filter_threads','2','-i',file,'-vf',f'select={select},scale=216:384,tile=5x2','-frames:v','1',name+'.png'],check=True)

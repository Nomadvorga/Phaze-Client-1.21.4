# uv run --with pillow --with numpy python shots.py [proof|EN03|RU03]
from pathlib import Path
import random,sys,wave,subprocess
import numpy as np
from PIL import Image,ImageDraw,ImageFont,ImageColor,ImageEnhance
from math import sin,cos,pi,radians
from functools import lru_cache
base=Path(__file__).resolve().parent
dest=base.parents[1]/'out'/'blocks'
cache=lru_cache(None)
dark='#16132e';white='#fffbdf';yellow='#ffdf58';aqua='#59ffe1';red='#ff4966'
def ramp(a,b):return min(1,max(0,(t-a)/(b-a)))
def ease(a,b):
    f=ramp(a,b);return f*f*(3-2*f)
def arc(a,b):
    f=ramp(a,b);return 4*f*(1-f)
def r(x,y,w,h,c):
    x,y=round(x),round(y);d.rectangle((x,y,x+round(w)-1,y+round(h)-1),c)
@cache
def font(n):return ImageFont.truetype('C:/Windows/Fonts/ariblk.ttf',n)
def label(s,y,n,c=white,x=180,k=2,w=323):
    while font(n).getlength(s)>w:n-=1
    for dy in [k+1,0]:d.text((x,y+dy),s,font=font(n),anchor='mm',fill=dark if dy else c,stroke_width=k,stroke_fill=dark)
def plaque(s,y,n,c):
    a=font(n).getlength(s)/2+14;r(177-a,y-n-2,a*2+6,n*2+9,dark);r(180-a,y-n,a*2,n*2,c);label(s,y-1,n,dark,k=0)
def put(pic,x,y):im.paste(pic,(round(x),round(y)),pic)
@cache
def cuboid(tex,depth):
    front=Image.frombytes('RGB',tex[:2],tex[2])
    w,h=front.size;w*=6;h*=6
    front=front.resize((w,h),0);u=depth*3;v=depth*2
    res=Image.new('RGBA',(w+u,h+v));res.paste(front,(0,v))
    side=ImageEnhance.Brightness(front.resize((u,h),0)).enhance(.62).convert('RGBA').transform((u,h+v),Image.Transform.AFFINE,(1,0,0,v/u,1,-v))
    top=ImageEnhance.Brightness(front.crop((0,0,w,min(h,12))).resize((w,v),0)).enhance(1.18).convert('RGBA').transform((w+u,v),Image.Transform.AFFINE,(1,u/v,-u,0,1,0))
    res.paste(side,(w,0),side);res.paste(top,(0,0),top);return res
@cache
def part(player,name):
    hair,cap,lit,jacket,trim,skin,lip=[('#312037','#148f94','#58ffdc','#17b5ae','#fff498','#f4a371','#cf684a'),('#562041','#c0215d','#ff8b95','#f43965','#fff3a4','#bb663e','#8e3d34'),('#332145','#eb5522','#ffdd67','#ff941e','#55ffe1','#fbc28e','#df7859')][player]
    pal=dict(h=hair,c=cap,l=lit,j=jacket,t=trim,s=skin,p=lip,w=white,b=dark,n='#363454',m='#50466c')
    pixels={'head':['cclllccc','clcccclc','hhtttthh','hhsssshj','hswbswbs','pssssssp','sssppsss','pssssssp'],
    'body':['cttttttc','jcttttcj','jjcttcjj','ljjccjjl','jjjwwjjj','cjjwbjjc','jjjwwjjj','jjjwjjjj','ljjjjjjl','ccjjjjcc','nnnttnnn','bnbbbbnb'],
    'arm':['llll','jjjl','jjjj','cttc','jjjc','jjjj','jcjc','cccc','tttt','ppps','ssss','psss'],
    'leg':['nnnm','mnmn','nnmn','nnnn','bbnn','nnnn','mnnm','nnnn','bbbb','cjjj','clll','wwww']}[name]
    tex=Image.new('RGB',(len(pixels[0]),len(pixels)));tex.putdata([ImageColor.getrgb(pal[p]) for row in pixels for p in row]);return cuboid((*tex.size,tex.tobytes()),8 if name=='head' else 4)
@cache
def sprite(p,pose,arm,wing):
    canvas=Image.new('RGBA',(296,312));dr=ImageDraw.Draw(canvas)
    def draw(name,x,y,angle=0):
        pic=part(p,name);a=radians(angle);dx=-sin(a)*30 if angle else 0;dy=cos(a)*30 if angle else 0
        if angle:pic=pic.rotate(-angle,expand=1,resample=0)
        canvas.paste(pic,(round(148+x+dx-pic.width/2),round(156+y+dy-pic.height/2)),pic)
    def limb(name,x,y,angle):draw(name,x,y if angle else y+30,angle)
    limb('leg',12,5,pose);limb('arm',26,-62,-pose)
    draw('body',0,-34);limb('leg',-12,5,-pose)
    if wing:
        for j in range(8):
            a=105-10*j;b=82-4*j
            dr.rectangle((a,b,a+12,b+86-j*7),'#362261');dr.rectangle((a,b+4,a+10,b+78-j*7),'#8568e7');dr.rectangle((a,b+7,a+11,b+14),aqua);dr.rectangle((a,b+60-j*6,a+11,b+66-j*6),'#b2a5ff')
    limb('arm',-29,-62,arm);draw('head',0,-102)
    return canvas
def player(x,y,p,scale=1,stride=0,arm=None,tilt=0,flip=False,wing=False):
    pic=sprite(p,round(stride),round(stride if arm is None else arm),wing)
    if flip:pic=pic.transpose(Image.Transpose.FLIP_LEFT_RIGHT)
    if tilt:pic=pic.rotate(-tilt,resample=0)
    pic=pic.resize((round(296*scale),round(312*scale)),0);put(pic,x-pic.width/2,y-75*scale-pic.height/2)
@cache
def block(material,seed,size):
    rng=random.Random(seed);pic=Image.new('RGB',(16,16));colors={'grass':['#855136','#a86942','#754532','#8d5639'],'rock':['#913849','#ae4951','#c9574f','#a74447'],'sand':['#f19647','#ffb459','#ec8449','#e67637'],'wood':['#eeab50','#bd7537','#e79b42','#d5883a'],'gel':['#57ce62','#3bc557','#96f778','#57db4f'],'stone':['#414366','#575377','#686187','#554a74']}[material]
    for y in range(16):
        for x in range(16):
            c=rng.choice(colors)
            if material=='grass' and y<rng.randint(3,6):c=rng.choice(['#4fbe48','#9fdf42','#69c537']) if y else '#c1fa5e'
            if material=='wood' and y%4==3:c='#794425'
            if material=='gel' and (x in [0,15] or y in [0,15]):c='#d4ff96'
            pic.putpixel((x,y),ImageColor.getrgb(c))
    return cuboid((16,16,pic.tobytes()),16).resize((int(size*1.5),int(size*4/3)),0)
def tile(x,y,m,size=64,i=0):put(block(m,i%5,size),x,y-size/3)
def ledge(x,y,count,m='grass',n=64):
    for j in reversed(range(5)):
        if -n<y+j*n<680:
            for i in range(count):
                u=x+n*i
                if -n*1.5<u<360:tile(u,y+n*j,m if j==0 else ('stone' if m=='grass' else 'rock'),n,i+j)
@cache
def sky(ru):
    ys,xs=np.mgrid[:640,:360];stops=['#33184a','#b13865','#ff8d48','#ffd873','#783049'] if ru else ['#132854','#347ed2','#71e5ff','#fff4b0','#619fcd']
    a=np.stack([np.interp(ys,[0,160,269,378,639],ch) for ch in zip(*map(ImageColor.getrgb,stops))],2);a+=np.random.default_rng(23).normal(size=(640,360,1))*1.7
    return Image.fromarray(a.clip(0,255).astype('uint8'))
def backdrop(cam,drop=0):
    rng=random.Random(44);sun=252-cam*.04
    for i,c in enumerate((['#ff9c57','#ffc762','#fff6ab'] if ru else ['#96e7fb','#cbf9ff',white])):r(sun+i*9,164+9*i-drop*.08,102-18*i,102-18*i,c)
    for j in range(14):
        x=(rng.randrange(550)-cam*.15-t*7)%550-160;y=rng.randrange(155,334)-drop*.16
        for i in range(3):r(x+i*21,y-i*7,118-i*43,6+i*5,'#ffcb94' if ru else '#d7ffff')
    for layer,c in enumerate(['#e86550','#b54050','#70284c'] if ru else ['#69accb','#337aa2','#175a76']):
        for j in range(10):
            x=(j*87-cam*(.22+layer*.14))%870-180;y=310+45*layer+rng.randrange(-84,69)-drop*.22
            for i in range(4):r(x-i*13,y+i*24,54+i*26,500,c)
            if ru:
                r(x,y,54,9,'#ffac68');r(x+35,y+9,19,154,['#c94b4d','#97364d','#5f2546'][layer]);r(x,y+23,35,5,'#f58a55')
            else:
                r(x,y,54,8,'#a5ed70');r(x+19,y-36,8,36,'#645052');r(x+7,y-51,36,29,'#249986');r(x+13,y-61,23,14,'#6bdc7f')
def particles(x,y,start,count=32):
    a=t-start
    if 0<=a<2:
        g=random.Random(40)
        for i in range(count):
            xx=x+g.uniform(-203,203)*a;yy=y-g.uniform(60,380)*a+214*a*a
            r(xx,yy,5,8,[red,yellow,white,aqua][i%4])
def flag(x,y):
    r(x,y-218,7,218,dark);r(x,y-218,3,218,white)
    for j in range(7):
        for i in range(4):r(x+6+j*10,y-216+10*i+sin(j+t*8)*3,10,11,white if (i+j)%2 else dark)
def parkour():
    # Player travels in world coordinates. Camera pans back independently.
    a=ease(0,1.99);pan=ease(1.66,2.83);home=ease(5.52,6.42);run=ramp(6.42,8.35)
    cam=185*a-113*pan+104*home+218*run;backdrop(cam)
    ledge(-174-cam,446,5);ledge(274-cam,446,8);flag(513-cam,436)
    for j in range(2):
        start=4.35+j*.47
        if t>=start:
            tile(210-j*64-cam,446-16*arc(start,start+.18),'wood');particles(245-j*64-cam,438,start,9)
    px=140+193*a+272*run;bx=48+76*ease(0,1.32)+134*ease(4.94,6.42)+269*run
    jmp=arc(.56,1.79);bj=arc(.74,1.55)
    pace=(1-ease(1.56,1.99))+arc(6.42,8.35);back=3.96<t<6.2
    if 2.65<t<4.45:label('!',238+7*sin(11*t),40,yellow,bx-cam)
    player(bx-cam,436-bj*39-65*arc(5.19,5.99)-79*arc(7.71,8.62)-30*arc(9,9.58),1,.78,42*sin(13*t)*((1-ease(1,1.5))+arc(4.93,8.66)),arm=143 if 1.57<t<4.75 or t>8.53 else None)
    player(px-cam,436-jmp*77-66*arc(7.6,8.45)-31*arc(9,9.58),0,.86,48*(jmp or sin(t*13)*pace),arm=(-85+18*sin(13*t) if back else 145 if t>8.5 else None),flip=back)
    if 4.01<t<4.85:tile(px-cam-86,378+10*sin(t*13),'wood',28)
    particles(170,357,8.5,76);particles(106,369,9.36,42)
    if t<1.66:label('LAST JUMP!',111,45,yellow)
    elif t<4.04:label('Free Look',96,44,aqua);label('Look back mid-run',145,23)
    elif t<6.4:label('Got you!',111,48,yellow)
    elif t<8.3:label('Together?',111,43)
    elif t<9.65:label('Double win!',111,44,yellow)
def ring(x,y,front):
    for j in range(-6,7):
        u=x+round(3.7*(1-(j/6)**2)**.5)*11*(1 if front else -1)
        r(u-10,y+j*17-10,21,22,'#ac452b');r(u-7,y+j*17-9,15,17,yellow);r(u-6,y+j*17-9,6,10,white)
def canyon():
    dive=ease(.94,4.46);glide=ramp(3.54,7.58);cam=88*ease(0,1.19)+482*glide;drop=580*dive
    backdrop(cam,drop);ledge(-233-cam,412-drop,6,'sand')
    for j in range(5):
        for i in range(8):
            x=297+170*j-cam;y=745-drop+i*52+92*(j%3)
            if -80<x<360 and y<660:tile(x,y,'rock' if i else 'sand',52,j+i)
    x=81+146*ease(.02,1.87)+476*glide+65*ease(7.58,8.7)-cam
    y=401-61*arc(.61,1.77)-80*arc(1.7,4.46)-23*glide-24*sin(glide*pi)+68*ease(6.52,7.58)-138*arc(7.58,8.74)-51*arc(8.74,9.44)-19*arc(9.44,9.97)
    ledge(642-cam,456,5,'sand');tile(642-cam,456,'gel');tile(706-cam,456,'gel')
    gx=522-cam;gy=925-drop
    if 1<t<7.43:
        for j in range(19):
            u=(j*79-t*372*glide)%440-48;v=(j*173-t*393*(1-glide))%650
            r(u,v,2+glide*35,2+(1-glide)*29,white)
    ring(gx,gy,False)
    angle=151*ease(.92,2.43)-78*ease(3.33,4.43)-72*ease(6.87,7.57)-360*ease(7.58,8.73)
    player(x,y,2,.84,sin(t*13)*39*(1-ease(1,1.63)),arm=-133 if 1.37<t<7.58 else 144 if t>7.6 else None,tilt=angle,wing=3.42<t<7.58)
    ring(gx,gy,True);particles(139,342,6.07,43);particles(175,408,7.58,45)
    if t<1.85:label('В КОЛЬЦО',92,46);label('С ОБРЫВА?',144,38,yellow)
    elif t<4.52:label('Elytra Utility',92,43,aqua);label('R  —  выбрать элитры' if t<3.06 else 'ПКМ  —  надеть',143,24)
    elif t<6.05:label('Чуть выше…',109,40)
    elif t<7.6:label('В точку!',109,44,yellow)
    elif t<9.65:label('Кто тут слизь',88,36);label('поставил?!',135,42,yellow)
def hud():
    if t>=9.65:
        label('Phaze Client',86,46);plaque('Скачать на Modrinth' if ru else 'Get it on Modrinth',153,19,yellow if ru else aqua);return
    label('P    P H A Z E   C L I E N T',34,11,k=1)
    for j in range(10):
        x=37+j*14
        for i,w in enumerate([2,3,2,1]):r(x+5-w*2,496+i*3,w*4,3,red)
        r(x+2,496,3,3,white);r(320-14*j,497,9,8,'#eb9540');r(320-14*j,497,6,3,yellow)
    r(33,512,294,6,dark);r(35,513,229,3,'#94f551');label('17',502,14,'#a1ff45',k=1)
    active=(6 if t>=2.48 else 1) if ru else (3 if t>4 else 0)
    for j in range(9):
        x=36+j*32;y=523;r(x-2,y-2,34,34,dark);r(x,y,30,30,'#473e53')
        if j==active:d.rectangle((x-2,y-2,x+31,y+31),outline=yellow,width=3)
        if j in (0,3,5):tile(x+4,y+10,['grass','wood','stone'][(0,3,5).index(j)],15)
        elif j==6 and not(ru and t>=3.42):
            for k in [-1,1]:d.polygon([(x+15,y+9),(x+15+k*10,y+5),(x+15+k*8,y+24),(x+15+k*2,y+20)],aqua)
        elif j in (1,8):r(x+8,y+9,14,14,red if j==1 else yellow);r(x+15,y+5,5,5,'#83dc59');r(x+9,y+10,4,4,white)
def frame(lang,time):
    global t,ru,im,d
    t=time;ru=lang=='RU03';im=sky(ru).copy();d=ImageDraw.Draw(im);(canyon if ru else parkour)();hud();return im
def proof():
    sheet=Image.new('RGB',(1800,640))
    for j,lang in enumerate(['EN03','RU03']):
        for i,time in enumerate([.15,1.13,2.31,3.48,4.54,5.95,6.74,7.96,8.89,10.43]):sheet.paste(frame(lang,time).resize((180,320)),(i*180,j*320))
    sheet.save(base/'proof.png')
def soundtrack(lang):
    sr=48000;track=np.zeros(sr*12);g=np.random.default_rng(39)
    def hit(at,dur,f,vol,end=None,noise=0):
        i=round(at*sr);v=track[i:i+round(dur*sr)];u=np.arange(v.size)/sr
        ph=2*pi*u*(f+((end or f)-f)*.5*u/dur)
        sig=np.sin(ph)+.24*np.sin(3*ph)+.09*np.sin(5*ph)
        if noise:sig=np.convolve(g.normal(size=len(v)),np.ones(noise)/noise**.5,'same')
        v+=vol*sig*np.minimum(1,u/.004)*np.exp(-4*u/dur)*np.minimum(1,(dur-u)*60)
    def pluck(a,n,volume=.105,length=.32):hit(a,length,440*2**((n-69)/12),volume)
    canyon=lang=='RU03'
    roots=[38,34,41,36,38,41,43,45] if canyon else [43,47,40,36,43,38,36,43]
    for bar,root in enumerate(roots):
        third=3 if root in ([38,43,45] if canyon else [47,40]) else 4
        motif=[0,7,12,third,7,12,19,12,7,third,12,7] if canyon else [12,0,third,7,0,12,third+12,7,0,12,7,third]
        for i,offset in enumerate(motif):
            a=bar*1.5+i/8
            if a>11.65:continue
            if i%3==0:hit(a,.24,138,.18,34);pluck(a,root+(7 if i==9 else 0),.16,.54)
            if i in (3,9):hit(a,.14,0,.096,noise=4)
            if i%2:hit(a,.069,0,.042,noise=1)
            if offset or canyon:
                pitch=root+24+offset;pluck(a,pitch,.08);pluck(a+.245,pitch,.026)
    if canyon:
        for a in [.1,.33,.58]:hit(a,.1,140,.16,58)
        hit(.71,.56,300,.135,740)
        for a in [1,1.7,2.36,3.42,4.3,5.06,5.63,6.55]:hit(a,1.44,0,.094,noise=30)
        hit(2.48,.17,1280,.17,470);hit(3.42,.4,132,.17,710)
        for i in range(6):pluck(5.97+i*.066,72+i*3,.145,.73)
        for a,h in [(7.58,745),(8.74,531),(9.44,394),(9.97,260)]:
            hit(a,.54,97,.22,h);hit(a+.17,.34,h,.099,127);hit(a,.15,0,.13,noise=18)
    else:
        for a in [.09,.28,.49,1.55,1.79,1.95,5.06,6,6.21,6.48,6.7,6.92,7.14,7.36,7.57,8.45,8.62]:
            hit(a,.12,190,.15,79);hit(a,.08,0,.075,noise=10)
        for a in [.56,.74,5.19,7.6,7.71,9]:hit(a,.24,290,.098,690)
        hit(1.66,.94,0,.105,noise=20);hit(2.71,.32,730,.135,1370)
        for a in [4.35,4.82]:hit(a,.21,287,.23,85);hit(a,.14,0,.17,noise=5)
        for i,n in enumerate([67,71,74,79,83]):pluck(8.46+i*.084,n,.18,.74)
    for i,n in enumerate([72,76,79,84] if canyon else [67,74,79,83]):pluck(9.65+.087*i,n,.137,.95)
    track[-18000:]*=np.linspace(1,0,18000)
    file=base/(lang+'.wav')
    with wave.open(str(file),'wb') as audio:
        audio.setparams((1,2,sr,0,'NONE',''));audio.writeframes((np.tanh(track*1.7)*30300).astype('<i2').tobytes())
    return file
def render(lang):
    dest.mkdir(exist_ok=True,parents=True);audio=soundtrack(lang)
    args='ffmpeg -loglevel error -y -f rawvideo -pixel_format rgb24 -video_size 360x640 -framerate 60 -i - -i'.split()+[str(audio)]+'-filter_threads 1 -vf scale=1080:1920:flags=neighbor,format=yuv420p -c:v libx264 -threads 2 -preset veryfast -crf 16 -c:a aac -b:a 160k -movflags +faststart'.split()+[str(dest/(lang+'.mp4'))]
    with subprocess.Popen(args,stdin=subprocess.PIPE) as process:
        for i in range(720):process.stdin.write(frame(lang,i/60).tobytes())
        process.stdin.close()
        if process.wait():raise RuntimeError(lang)
    audio.unlink()
if __name__=='__main__':
    if 'proof' in sys.argv:proof()
    else:
        for lang in sys.argv[1:] or ['EN03','RU03']:render(lang)

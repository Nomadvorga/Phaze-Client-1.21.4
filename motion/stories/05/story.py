# uv run --with pillow --with numpy python story.py [proof]
from PIL import Image,ImageDraw,ImageFont,ImageColor
from pathlib import Path
from functools import lru_cache
from math import sin,cos,pi
import numpy as np, random,sys,subprocess,wave
root=Path(__file__).resolve().parent
out=root.parents[1]/'out'/'stories'; out.mkdir(parents=True,exist_ok=True)
ink='#231534'; cream='#fff3d5'; mint='#62ffdc'; gold='#ffdc57'; white='#fffaff'
def clamp(v):return min(1,max(0,v))
def u(a,b):return clamp((t-a)/(b-a))
def e(a,b):
    v=u(a,b);return v*v*(3-2*v)
def r(x,y,w,h,c):d.rectangle((round(x),round(y),round(x+w)-1,round(y+h)-1),c)
def box(x,y,w,h,c,b=3):r(x-b,y-b,w+2*b,h+2*b,ink);r(x,y,w,h,c)
@lru_cache(None)
def font(z):return ImageFont.truetype('C:/Windows/Fonts/seguibl.ttf',z)
def txt(x,y,s,z,c=cream,b=0):
    while font(z).getlength(s)>323:z-=1
    if b:d.text((x,y+b),s,font=font(z),anchor='mm',fill=ink,stroke_width=b,stroke_fill=ink)
    d.text((x,y),s,font=font(z),anchor='mm',fill=c,stroke_width=b,stroke_fill=ink)
def pill(x,y,s,z,c=cream,bg=ink):
    w=int(font(z).getlength(s)/2)+15;h=z//2+8
    for dy,col in [(4,ink),(0,bg)]:d.rounded_rectangle((x-w,y-h+dy,x+w,y+h+dy),h,col,ink,3)
    txt(x,y-2,s,z,c)
def star(x,y,z,c):
    r(x-z,y-1,2*z+1,3,c);r(x-1,y-z,3,2*z+1,c)
@lru_cache(None)
def landscape(winter):
    global d
    im=Image.new('RGB',(360,640));d=ImageDraw.Draw(im);rng=random.Random(42)
    pal=['#161343','#493699','#987de1','#ffaeb5','#5350a2','#171242'] if winter else ['#361445','#a83662','#ff775c','#ffce75','#aa3c57','#381439']
    for y in range(640):
        j=y//128;v=y%128/128;r(0,y,360,1,tuple(round(a+(b-a)*v) for a,b in zip(*map(ImageColor.getrgb,pal[j:j+2]))))
    x=244 if winter else 113
    for rad,c in [(82,'#ffc5b33a'),(69,'#ffebbd44'),(57,'#fff9df' if winter else '#ffe58e')]:
        d=ImageDraw.Draw(im,'RGBA');d.ellipse((x-rad,285-rad,x+rad,285+rad),c)
    for i in range(140):r(rng.randrange(360),rng.randrange(241),1+rng.randrange(2),1,'#fff4dfaa')
    for i in range(13):
        a=rng.randrange(-45,340);b=rng.randrange(193,345);r(a,b,66,4,'#ffeabb55');r(a+13,b-5,26,5,'#ffeabb55')
    for j,c in enumerate(['#796bba','#494490','#272663'] if winter else ['#de6259','#993759','#562148']):
        for a in range(-50,420,58):
            b=rng.randrange(267,335)+j*53
            d.polygon([(a-82,b+145),(a,b),(a+78,b+145)],c);d.polygon([(a,b),(a+78,b+145),(a+7,b+100)],'#25164348')
            if winter:d.polygon([(a-17,b+30),(a,b),(a+16,b+30),(a,b+21),(a-5,b+28)],'#eeeaff99')
            if j==2:
                for k in range(4):
                    p=a+14*k;q=b+rng.randrange(-36,57)
                    for m in range(4):d.polygon([(p,q+m*12),(p-9-m*3,q+30+m*12),(p+9+m*3,q+30+m*12)],c)
    return im
def tile(x,y,snow=False):
    a,b,c,h=('#5263b5','#8095ed','#c6e4ff','#fffaff') if snow else ('#69274a','#ac4343','#ee7243','#ffce73')
    box(x+2,y+2,68,68,a,2);r(x+3,y+4,66,54,b);r(x+3,y+4,66,43,c)
    for i in range(3):
        r(x+3,y+14*i+15,66,3,b);r(x+6+i*14,y+6+i*14,20,3,h);r(x+52-i*16,y+10+i*14,8,3,b)
    r(x,y,72,7,h);r(x+4,y+7,15,5,h);r(x+54,y+7,10,4,h)
def heart(x,y,z=4):
    for j,line in enumerate(['0110110','1111111','1111111','0111110','0011100','0001000']):
        for i,a in enumerate(line):
            if a=='1':r(x+(i-3)*z,y+j*z,z,z,white if (i,j)==(1,1) else '#ff295e')
def hero(x,y,cat=False,mood='',walk=0,hold=False):
    x=round(x);y=round(y);a,b,h=('#bf305a','#ff5765','#ffaf82') if cat else ('#057182','#11ceb3','#96ffe2')
    for i in [-1,1]:
        k=i*walk;box(x+i*11-8+k,y-19-abs(k),16,18,'#443364');r(x+i*11-8+k,y-5-abs(k),16,4,h)
    y+=round(sin(t*5)*1.6)-abs(walk)
    box(x-23,y-54,46,36,a);r(x-18,y-50,39,27,b);r(x-5,y-46,4,22,h)
    for i in [-1,1]:
        q=x+i*26-7;v=y-43-(18 if (hold and i==1 or mood=='!') else 0);box(q,v,14,20,b);r(q,v+12,14,8,cream)
    for i in [-1,1]:
        q=x+i*21-6;v=y-(108 if cat else 120)+int(3*i*sin(t*6));box(q,v,13,32,b);r(q+3,v+5,7,22,h)
    box(x-33,y-96,66,48,a);r(x-31,y-96,62,41,b);r(x-27,y-96,49,5,h);r(x-30,y-91,6,8,h)
    s=-3 if cat else 3;box(x-24+s,y-81,48,29,'#ffbd90',2);r(x-23+s,y-77,47,23,cream)
    for i in [-1,1]:
        q=x+s+12*i;v=y-72
        if mood=='happy' or t%2.6<.09:r(q-4,v+3,9,3,ink);r(q-2,v,5,3,ink)
        else:r(q-3,v,7,11,ink);r(q-2,v+1,3,3,white)
        r(q-4,v+12,8,4,'#ff8885')
    r(x+s-3,y-62,7,7 if mood=='!' else 3,ink)
    if mood=='happy':r(x+s-5,y-65,3,4,ink);r(x+s+3,y-65,3,4,ink)
    box(x-24,y-47,48,9,gold,2);r(x-17,y-38,10,12,'#ff963f')
    if hold:
        box(x+30,y-66,28,27,'#cf5b39');r(x+30,y-66,28,5,'#ffd678');r(x+30,y-54,28,3,'#813947');r(x+30,y-46,28,3,'#813947')
def duck(x,y,f=1,mama=False,happy=False):
    z=4 if mama else 3;x=round(x);y=round(y);c=cream if mama else gold
    def p(a,b,w,h,col):r(x+z*(a if f==1 else -a-w),y+z*b,w*z,h*z,col)
    for a in [-5,1]:p(a,-2,4,2,'#ff832a')
    for a,b,w,h in [(-8,-9,13,7),(-10,-10,4,4),(-3,-16,10,11),(0,-18,3,3)]:p(a-1,b-1,w+2,h+2,ink)
    for a,b,w,h in [(-8,-9,13,7),(-10,-10,4,4),(-3,-16,10,11),(0,-18,3,3)]:p(a,b,w,h,c)
    p(6,-11,5,3,'#ff8027');p(3,-14,2,1 if happy else 3,ink);p(0,-11,3,2,'#ff9881');p(-7,-7+round(sin(t*10)),6,4,'#ffd59a' if mama else '#ffac2f');p(-2,-15,4,1,white)
def burst(x,y,start,c):
    v=u(start,start+.72)
    if 0<v<1:
        for i in range(24):
            a=i*2.4;l=(46+i*3)*v;r(x+l*cos(a),y-l*abs(sin(a))+80*v*v-45*v,6,6,c if i%3 else white)
def frame(winter,T):
    global t,d
    t=T;im=landscape(winter).copy();d=ImageDraw.Draw(im);end=t>=9.4
    for i in range(44):
        x=(i*173+12*t)%360;y=(i*73+(33*t if winter else -15*t))%640
        if i%6==0:star(x,y,3+round(2*sin(t*4+i)),cream)
        else:r(x,y,2,2,white if winter else gold)
    if winter:
        # Snow hides the depth of the pocket until the prankster sinks.
        for j in range(2):
            for i in range(5):tile(i*72,392+j*72,True)
        for i in range(36):
            h=10+(i*97)%61;r(10*i,536,10,h,'#514f99');r(10*i,536,6,h*.62,'#7574cb')
        shade=ImageDraw.Draw(im,'RGBA')
        for i in range(210):shade.line((0,430+i,360,430+i),(26,17,73,min(205,i*2)))
        a=e(5.46,6.24);b=e(6.42,6.98);q=e(7.48,8.18)
        x=285-105*a;y=392-49*sin(pi*a)+80*b-12*sin(pi*q)-30*q
        hero(x,y,True,'!' if 6.18<t<8.3 else 'happy',round(6*sin(pi*a)))
        if b>0:
            tile(144,392,True)
            for i in range(7):r(142+i*10,389-i%3*3,13,10,white)
        burst(180,392,6.52,white)
        v=e(0,1.35);hero(46+48*v,392-abs(6*sin(v*pi*4)),False,'happy' if t>7 else '',round(6*sin(v*pi*4)))
        if t<2.15:pill(236,199,'Иди, я проверил!',23,ink,cream)
        elif t<4.45:
            xx=110+70*e(2.55,3.23);alert=xx>=144
            pill(180,95,'Waila HUD',22,mint)
            box(32,145,296,75,'#31264f');r(35,148,290,3,mint);box(47,164,40,37,'#b5d3ff');r(47,164,40,10,white);r(52,180,13,5,white)
            txt(206,170,'Рыхлый снег' if alert else 'Блок снега',26,gold if alert else white);txt(205,200,'X: %d   Y: 68   Z: 24'%(12+alert),15,'#ccc9ff')
            r(xx-12,405,25,7,ink);r(xx-3,396,7,25,ink);star(xx,408,9,gold)
        elif t<5.85:pill(124,201,'После тебя.',26,ink,mint)
        elif 7.35<t<9.4:pill(205,199,'…помоги.',25,ink,cream)
        if t>7.1:
            for i in range(3):r(200+12*i,286+10*i+sin(t*7+i)*4,6,11,'#89faff')
    else:
        # The right stone disintegrates as the chick jumps.
        for i in range(3):tile(i*72,392)
        for j in range(1,5):
            for i in range(2):tile(i*72,392+j*72)
        v=e(1,5.28);fall=u(5.25,6.26);yy=346+46*v+320*fall**2
        tile(288,yy);d.line([(327,yy),(317,yy+15),(330,yy+22),(311,yy+26+38*v)],ink,4)
        for i in range(8):r(291+i*9,yy+72+((i*37+t*95)%210),6,7,'#ff9363')
        if t>=5.72:tile(216,392);burst(247,395,5.72,gold)
        hero(80,392,False,'happy' if t>7 else '!' if t<2 else '',hold=t<5.72)
        duck(161,392,1,True,t>7)
        hop=u(5.15,6.15);skip=u(6.35,7.26);px=321-55*hop-26*skip
        duck(px,346+46*v-76*4*hop*(1-hop)-25*4*skip*(1-skip),-1,False,t>7)
        if t<2.48:
            txt(180,112,'ONE BLOCK',49,cream,4);txt(180,165,'LEFT!',61,gold,4);txt(305,241,'!',42,gold,3)
        elif t<5.72:
            pill(180,126,'Block Overlay',27,mint)
            xx=116+94*e(2.8,4.5);left=72 if xx<144 else 144
            dd=ImageDraw.Draw(im,'RGBA');dd.rectangle((left,392,left+71,463),'#32ffcf66',mint,4)
            star(xx,420,10,ink);star(xx,420,7,white)
        elif 7.18<t<9.4:pill(161,177,'There you go.',25,ink,cream)
        if t>7.14:
            for i in range(3):heart(185+38*sin(i*2.1),280-35*((t-7.14+i*.52)%1.6),3+i%2)
    push=e(6.25,7.42)-e(8.92,9.4)
    if push:
        cx=147 if winter else 130
        im=im.crop((round(cx*.31*push),round(310*.31*push),round(360-(360-cx)*.31*push),round(640-330*.31*push))).resize((360,640),Image.Resampling.NEAREST)
        d=ImageDraw.Draw(im)
    if not end:txt(180,44,'P   PHAZE CLIENT',15,cream,1)
    else:
        txt(180,100,'Phaze',59,cream,4);txt(180,158,'Client',61,gold if winter else mint,4)
        pill(180,529,'Скачать на Modrinth' if winter else 'Get it on Modrinth',23,ink,mint if winter else gold)
    return im

def score(winter):
    sr=48000;mix=np.zeros(sr*12);rng=np.random.default_rng(5)
    def tone(at,f,length,amp,end=None,noise=0):
        idx=int(sr*at);v=np.arange(min(len(mix)-idx,int(sr*length)))/sr
        phase=2*pi*(f*v+((end or f)-f)*v*v/(2*length))
        wavelet=(np.sin(phase)+.24*np.sin(phase*2.01)+.12*np.sin(phase*3))*(1-noise)+rng.normal(size=len(v))*noise
        mix[idx:idx+len(v)]+=wavelet*amp*np.minimum(v*240,1)*np.exp(-4*v/length)*np.minimum((length-v)*100,1)
    def note(at,n,duration,vol):tone(at,440*2**((n-69)/12),duration,vol)
    bass=[50,47,43,45,46,45,50,43,45,50,43,50] if winter else [48,45,41,43,40,43,48,45,41,43,41,48]
    for i,n in enumerate(bass):
        if i==5 or winter and i==6:continue
        note(i,n-12,1,.14);note(i+.5,n-5,.4,.07)
        for j,a in enumerate([12,19,15 if n in [45,47,40] else 16,24] if winter else [12,19,24,19]):
            note(i+j*.25,n+a,.42,.072)
        tone(i,145,.2,.13,43);tone(i+.5,300,.13,.034,120,.91)
    for i,n in enumerate([74,78,81,76,73,69,72,76,70,69,0,0,0,0,62,66,69,66,64,69,74,79,78,74] if winter else [72,76,79,81,77,76,74,71,72,76,0,0,79,84,81,79,77,76,74,79,81,79,76,72]):
        if n:note(.5*i,.0+n,.68,.078)
    if winter:
        for i in range(4):tone(i*.34,170,.14,.13,90,.45)
        tone(2.15,760,.2,.13,1180);tone(2.9,540,.4,.2,210);tone(4.45,400,.21,.14,810);tone(5.46,230,.36,.21,660);tone(6.27,221,.72,.23,48);tone(6.52,144,.65,.23,51,.68);tone(7.51,340,.24,.17,890)
    else:
        for at in [.25,.52,1.86,5.15,7.2,7.46]:tone(at,980,.19,.13,1610)
        for at in [1,1.8,2.48,3.5,4.65,5.25]:tone(at,190,.24,.14,60,.55)
        tone(2.48,570,.24,.13,850);tone(3.5,790,.32,.14,1140);tone(5.25,390,.68,.18,58,.26);tone(5.72,210,.3,.34,52,.27);tone(6.15,340,.18,.18,122)
    for i,n in enumerate([72,76,79,84]):note(9.4+i*.11,n+2*winter,.83,.11)
    mix[-9600:]*=np.linspace(1,0,9600)
    with wave.open(str(root/'track.wav'),'wb') as w:
        w.setparams((1,2,sr,0,'NONE',''));w.writeframes((np.tanh(mix*2)*29700).astype('<i2').tobytes())

if __name__=='__main__':
    if 'proof' in sys.argv:
        sheet=Image.new('RGB',(1440,1024))
        for w in range(2):
            for j,time in enumerate([.7,3.6,5.75,8.4,10]):sheet.paste(frame(w,time).resize((288,512)),(j*288,w*512))
        sheet.save(root/'proof.jpg',quality=93)
    else:
        for w,name in enumerate(['EN05','RU05']):
            score(w)
            cmd='ffmpeg -loglevel error -y -filter_threads 2 -f rawvideo -pixel_format rgb24 -video_size 360x640 -framerate 60 -i - -i'.split()+[str(root/'track.wav')]+ '-vf scale=1080:1920:flags=neighbor -pix_fmt yuv420p -c:v libx264 -threads 2 -preset veryfast -crf 16 -c:a aac -b:a 160k -movflags +faststart'.split()+[str(out/(name+'.mp4'))]
            p=subprocess.Popen(cmd,stdin=subprocess.PIPE)
            for i in range(720):p.stdin.write(frame(w,i/60).tobytes())
            p.stdin.close();assert p.wait()==0
        (root/'track.wav').unlink()

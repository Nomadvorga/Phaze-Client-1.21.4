from math import sin,cos,pi
from PIL import Image,ImageDraw
import numpy as np

y,x=np.mgrid[:400,:400]
r=np.hypot(x-200,y-200)
base=np.zeros((400,400,4),np.uint8)
for i,c in enumerate([[255,255,255,253],[255,224,181,143],[251,94,22,9]]):
    base[:,:,i]=np.interp(y,[48,162,295,364],c)
base[:,:,3]=(r<158)*255
base[(r>142)&(r<158)]=[255,157,0,255]
base[(r>151)&(r<158)]=[149,63,3,255]
base[((x-200)**2/102**2+(y-123)**2/54**2<1)&(y<109)]=[255,250,211,255]
ink='#793000'
def face(n,t):
    im=Image.fromarray(base.copy());p=ImageDraw.Draw(im)
    def curve(a,b,c,w=9,col=ink):
        p.line([tuple((1-u)**2*np.array(a)+2*u*(1-u)*np.array(b)+u*u*np.array(c)) for u in np.linspace(0,1,24)],fill=col,width=w)
    turn=sin(t*.077)
    dx=int(turn*(40 if n!=1 else 10))
    for sign in [-1,1]:
        cx=200+dx+sign*74;cy=184+int(8*cos(t*.1))
        curve((cx-34,cy-75),(cx,cy-91+int(15*turn)*sign),(cx+34,cy-75),10)
        if n==0:
            pts=[]
            for j in range(10):
                a=j*pi/5-pi/2+sign*.19*turn;rad=(72 if j%2==0 else 36)*(1+.09*sin(t*.24))
                pts.append((cx+rad*cos(a),cy+rad*sin(a)))
            p.polygon(pts,fill='#ffed36',outline='#d27100',width=10)
            curve((cx-24,cy-9),(cx+5,cy-5),(cx+8,cy-37),7,'#fffeda')
        elif n==1:
            blink=max(0,sin(t*.109-1))**6
            top=cy-57+int(58*blink)
            p.ellipse((cx-67,cy-57,cx+67,cy+64),'white',ink,9)
            if blink>.03:
                p.rectangle((cx-68,cy-58,cx+68,top),'#ffd35b')
                curve((cx-64,top),(cx,top-7),(cx+64,top),8)
            xx=cx+int(23*sin(t*.114));yy=max(top+17,cy+14)
            p.ellipse((xx-14,yy-16,xx+14,yy+16),ink)
        else:
            p.ellipse((cx-19,cy,cx+13,cy+33),ink)
            curve((cx-43,cy-9),(cx,cy+2),(cx+42,cy-2),12)
    mid=200+dx
    if n==0:
        h=int(22+103*min(1,max(0,(t-25)/24))*(.76+.24*sin(t*.105)))
        p.ellipse((mid-41,241,mid+41,241+h),'#7f0f10',ink,7)
        if h>60:p.ellipse((mid-25,241+h-32,mid+25,241+h-6),'#ff7485')
    elif n==1:
        curve((mid-45,282),(mid,274+20*turn),(mid+45,282),10,'#9c2602')
        if turn>.24:
            for i in range(3):curve((mid-85+i*14,338),(mid-110+i*12,318),(mid-139+i*12,276),12,'#f88d00')
    else:curve((mid-51,260),(mid+12,331),(mid+64,246),11,'#9c2602')
    return np.array(im.rotate(-12*turn,resample=Image.Resampling.BICUBIC))

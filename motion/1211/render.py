# /// script
# dependencies = ["opencv-python-headless", "pillow", "numpy"]
# ///
from draft import tracks,m,ref,Path,os
from faces import face
import subprocess as sp, numpy as np, cv2 as cv
from PIL import Image,ImageFont,ImageDraw
from math import sin,pi
from functools import lru_cache
here=Path(__file__).resolve().parent
out=here.parent/'out'
out.mkdir(exist_ok=True)
W,H=1080,1920
cv.setNumThreads(5)
font=ImageFont.truetype(str(Path(os.environ['LOCALAPPDATA'])/'Microsoft/Windows/Fonts/minecraft_0.ttf'),121)
words=[(int(a),b) for a,b in (line.split() for line in (here/'words.txt').read_text('utf8').splitlines())]
def stamp(f):
    ms=round(f*1000/60)
    return f'00:00:{ms//1000:02},{ms%1000:03}'
subs=[f'{stamp(a)} --> {stamp(b)}\n{w}\n' for (a,w),(b,_) in zip(words,words[1:]) if w!='-']
(out/'1211.srt').write_text('\n'.join(f'{i+1}\n{s}' for i,s in enumerate(subs)),encoding='utf-8-sig')
def fr(us):return round(us*.00006)
def start(s):return fr(s['target_timerange']['start'])
def length(s):return fr(s['target_timerange']['duration'])
def path(s):return m[s['material_id']]['path']
def unit(t):return min(1,max(0,t))
def paste(dst,im,x,y,alpha=1):
    h,w=im.shape[:2];x=round(x-w/2);y=round(y-h/2)
    part=dst[y:y+h,x:x+w];a=im[:,:,3:4].astype(np.float32)*(alpha/255)
    part[:]=im[:,:,:3]*a+part*(1-a)
@lru_cache(None)
def caption(w):
    im=Image.new('RGBA',(int(font.getlength(w))+44,215));p=ImageDraw.Draw(im)
    for y in (22,13,5,0):p.text((22,y),w,font=font,fill='white' if y==0 else 'black',stroke_width=11,stroke_fill='black')
    return cv.cvtColor(np.array(im),cv.COLOR_RGBA2BGRA)
@lru_cache(None)
def picture(file,width):
    im=Image.open(file).convert('RGBA')
    if im.height>im.width:im=im.crop((0,round(im.height*.238),im.width,round(im.height*.888)))
    return cv.cvtColor(np.array(im.resize((width,round(im.height*width/im.width)),Image.Resampling.LANCZOS)),cv.COLOR_RGBA2BGRA)
def overlays(frame,f):
    for i,(a,b) in enumerate([(140,320),(529,687),(866,986)]):
        if a<=f<b:paste(frame,cv.cvtColor(face(i,f-a),cv.COLOR_RGBA2BGRA),540,1461 if i==0 else 1473,min(1,(f-a)/17,(b-f)/17))
    for i in [14,15,16,17,18,20,21]:
        for s in tracks[i]:
            t=f-start(s);dur=length(s)
            if not 0<=t<dur:continue
            if i in (15,17):
                k=.30*min(1,t/11,max(0,(35-t)/11));color=(0,0,255) if i==15 else (0,255,0)
                cv.addWeighted(frame,1-k,np.full_like(frame,color),k,0,dst=frame);continue
            opacity=min(1,t/7,(30-t)/13) if i==14 else min(1,t/11,(35-t)/11) if i in (16,18) else min(1,(dur-t)/8)
            if opacity<=0:continue
            w=round(W*s['clip']['scale']['x']);pic=picture(path(s),w)
            if i!=14:
                h=pic.shape[0];rot=cv.getRotationMatrix2D((w/2,h/2),11*sin(2*pi*t/dur),.93+.07*sin(t*.24))
                pic=cv.warpAffine(pic,rot,(w,h))
            paste(frame,pic,540,960*(1-s['clip']['transform']['y']),opacity)
    for (a,w),(b,_) in zip(words,words[1:]):
        if a<=f<b and w!='-':
            im=caption(w);t=f-a;k=min(1,(t+1)/7,(b-f)/4);z=.90+.10*min(1,t/6)+.04*sin(pi*unit(t/12))
            paste(frame,cv.resize(im,None,fx=z,fy=z),540,1705,k)
            break

def main():
    dest=out/'1211-Recreated.mp4'
    cmd=['ffmpeg','-loglevel','error','-y','-f','rawvideo','-pix_fmt','bgr24','-s','1080x1920','-r','60','-i','-','-i',str(ref),'-map','0:v','-map','1:a:0','-c:a','copy','-c:v','libx264','-preset','veryfast','-crf','15','-pix_fmt','yuv420p','-movflags','+faststart',str(dest)]
    proc=sp.Popen(cmd,stdin=sp.PIPE)
    wm=tracks[19][0];water=cv.VideoCapture(path(wm));water.set(1,fr(wm['source_timerange']['start']))
    for i,s in enumerate(tracks[0]):
        cap=cv.VideoCapture(path(s));cap.set(1,fr(s['source_timerange']['start']));prev=-1
        for t in range(length(s)):
            f=start(s)+t;idx=int(t*s['speed'])
            if idx!=prev:
                ok,src=cap.read();assert ok,(i,t);prev=idx
            edge=t if t<16 and i else length(s)-t if i<8 else 99
            transition=i-1 if t<16 else i
            p=unit(1-edge/15)**2
            bounce=transition in (2,3,6)
            zoom=1+p*(.13 if bounce else .46 if transition in (0,4,7) else .23)
            scale=W/src.shape[1]*s['clip']['scale']['x']*zoom
            tx=540*(1+s['clip']['transform']['x'])-src.shape[1]*scale/2
            ty=960-src.shape[0]*scale/2+(p*385*(1 if t<16 else -1) if bounce else 0)
            frame=cv.warpAffine(src,np.float32([[scale,0,tx],[0,scale,ty]]),(W,H),borderMode=cv.BORDER_REFLECT_101)
            if p>.06:frame=cv.blur(frame,(1 if bounce else int(24*p)+1,int(46*p)+1))
            u=f-start(wm)
            if 0<=u<length(wm):
                ok,layer=water.read();assert ok
                mask=cv.bitwise_not(cv.inRange(layer,(0,210,48),(45,255,160)));xx,yy,ww,hh=cv.boundingRect(mask)
                if ww:
                    box=np.s_[yy:yy+hh,xx:xx+ww];a=layer[box].astype(np.float32)
                    key=np.clip(1-(a[:,:,1:2]-a[:,:,0:1])/253,0,1)
                    alpha=key*.39*min(1,u/30,(length(wm)-u)/30)
                    grey=np.minimum(255,a[:,:,0:1]/np.maximum(key,.01));frame[box]=frame[box]*(1-alpha)+grey*alpha
            overlays(frame,f);proc.stdin.write(frame.tobytes())
        cap.release();print(i,start(s),length(s),flush=True)
    proc.stdin.close();assert proc.wait()==0
if __name__=='__main__':main()

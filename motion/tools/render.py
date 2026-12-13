"""GPU cinematography for the ad. Generates a plate and projected anchors per frame."""
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
from time import perf_counter
from math import atan, degrees
import json
import cv2
import moderngl as gl
import numpy as np
from PIL import Image
from geometry import Boxes, camera, cube_vertices
from world import duel, run, flight, palette, landscape

SHADERS = Path(__file__).parent / 'shaders'


def setup(program, **values):
    for key, value in values.items():
        if key not in program:
            continue
        if isinstance(value, np.ndarray) and value.ndim == 2:
            program[key].write(value.T.astype('f4').tobytes())
        else:
            program[key].value = tuple(value) if isinstance(value,(list,np.ndarray)) else value


class Renderer:
    def __init__(self, aspect, public, timing):
        self.ctx = ctx = gl.create_standalone_context(require=430)
        self.vertical = aspect == 'vertical'
        self.timing = timing
        self.path = public / aspect
        self.path.mkdir(exist_ok=True)
        self.size = (1080,1920) if self.vertical else (1920,1080)
        self.aspect = self.size[0]/self.size[1]
        self.projections = self.path / 'anchors.json'
        self.anchors = json.loads(self.projections.read_text()) if self.projections.exists() else {}
        self.mark = np.array(Image.open(public / 'mark.png').convert('RGBA').getchannel('A'))
        logo = ctx.texture(self.mark.shape[::-1],1,self.mark.tobytes())
        logo.build_mipmaps()
        self.logo = logo
        self.logo.use(2)
        mask=cv2.resize(self.mark,(1024,1024),interpolation=cv2.INTER_CUBIC)>127
        def distance(pixels):
            return cv2.distanceTransform(pixels.astype('uint8'),cv2.DIST_L2,cv2.DIST_MASK_PRECISE)
        sdf=cv2.GaussianBlur((distance(~mask)-distance(mask))/1024.,(0,0),2.7)
        self.sdf=ctx.texture(sdf.shape,1,sdf.tobytes(),dtype='f4')
        self.sdf.repeat_x=self.sdf.repeat_y=False
        self.sdf.use(3)
        self.shaders = {}
        self.screens = {}
        for name in ('boxes','environment','post','logo'):
            fragment = SHADERS / (name+'.frag')
            vertex = SHADERS / ('boxes.vert' if name=='boxes' else 'screen.vert')
            shader=ctx.program(vertex_shader=vertex.read_text(),fragment_shader=fragment.read_text())
            self.shaders[name]=shader
            if name!='boxes':
                self.screens[name] = ctx.vertex_array(shader,[])
        self.unit = ctx.buffer(cube_vertices().tobytes())
        self.instances = ctx.buffer(reserve=22*4*50000,dynamic=True)
        self.vao = ctx.vertex_array(self.shaders['boxes'], [
            (self.unit,'3f 3f','local','normal'),
            (self.instances,'3f 3f 3f 3f 3f 3f 4f /i','axisX','axisY','axisZ','centre','halfSize','color','params')])
        self.canvas = ctx.framebuffer([ctx.renderbuffer(self.size,4,samples=4,dtype='f2')],ctx.depth_renderbuffer(self.size,samples=4))
        self.plate = self.target(self.size)
        self.reflect = self.target(tuple(i//3 for i in self.size),depth=True)
        self.final = self.target(self.size,ldr=True)
        print(f"{aspect} on {ctx.info['GL_RENDERER']}",flush=True)

    def target(self, size, depth=False, ldr=False):
        color = self.ctx.texture(size,4,dtype='f1' if ldr else 'f2')
        color.repeat_x=color.repeat_y=False
        return self.ctx.framebuffer([color],self.ctx.depth_renderbuffer(size) if depth else None)

    def screen(self,name,**uniforms):
        setup(self.shaders[name],**uniforms)
        self.screens[name].render(vertices=3)

    def draw(self, frame):
        t, ctx = self.timing,self.ctx
        v = self.vertical
        tint,haze,zenith,sun=palette(frame,t)
        u = dict(frame=frame, tint=tint,haze=haze,zenith=zenith,sun=sun,shadowA=[0,100,0],shadowB=[0,100,0],
                 keyLight=[.57,1.,.65],outdoor=0.,blow=0.,dash=0.,travel=0.,speed=0.,hit=0.,shock=0.,dark=0.,runway=0.,
                 epicenter=(.5,.5),reflection=1,mark=2,scene=0)
        if frame>=t['logo']:
            self.draw_logo(frame-t['logo'],u)
        else:
            b = Boxes()
            shot = duel if frame<t['keys'] else run if frame<t['sky'] else flight
            eye,centre,height,roll = shot(b,frame,t,v,u)
            distance=np.linalg.norm(np.subtract(eye,centre))
            fov=degrees(2*atan(height/(2*distance)))
            vp=camera(eye,centre,fov,self.aspect,roll)
            u.update(vp=vp,invVp=np.linalg.inv(vp),eye=eye)

            def project(x,y,z):
                p=vp@[x,y,z,1]
                return [round(float(.5+s*p[i]/p[3]),6) for i,s in enumerate([.5,-.5])]

            origin = project(.216,1.55,.18)
            if 48<=frame<t['keys']:
                u['epicenter']=(origin[0],1-origin[1])
            landmark = project(0,3.4,-91) if shot==flight else [0.,0.]
            self.anchors[str(frame)] = [*origin,*landmark,round(float(np.linalg.norm(np.subtract(eye,[0,1,-91]))))]
            data=b.data()
            dynamic=len(data)
            self.instances.write(data)
            if shot==flight:
                self.instances.write(landscape(),offset=data.nbytes)
            count = dynamic+(len(landscape()) if shot==flight else 0)
            ctx.enable_only(gl.DEPTH_TEST)
            ctx.depth_func='<='
            self.reflect.use()
            self.reflect.clear()
            program=self.shaders['boxes']
            setup(program,**u)
            setup(program,vp=vp@np.diag([1,-1,1,1]))
            self.vao.render(instances=dynamic)
            reflected=self.reflect.color_attachments[0]
            reflected.build_mipmaps(max_level=4)
            reflected.use(1)
            self.canvas.use()
            self.canvas.clear()
            self.screen('environment',**u)
            setup(program,vp=vp)
            self.vao.render(instances=count)
            ctx.copy_framebuffer(self.plate,self.canvas)
        ctx.enable_only(0)
        src=self.plate.color_attachments[0]
        src.build_mipmaps(max_level=7)
        src.use(0)
        self.final.use()
        self.screen('post',**u)
        return self.final.read(components=4)

    def draw_logo(self, frame, uniforms):
        self.ctx.enable_only(0)
        self.plate.use()
        self.screen('logo',time=frame,aspect=self.aspect,sdf=3)

    def export(self, frame, buffer):
        a=np.frombuffer(buffer,np.uint8).reshape(*self.size[::-1],4)[::-1]
        filename=self.path / f'{frame:04d}.jpg'
        # The keyed foreground layer allows type to slide behind the characters.
        if not cv2.imwrite(str(filename),a[:,:,:3][:,:,::-1],[cv2.IMWRITE_JPEG_QUALITY,97,cv2.IMWRITE_JPEG_SAMPLING_FACTOR,cv2.IMWRITE_JPEG_SAMPLING_FACTOR_444]):
            raise OSError(filename)
        if self.timing['hit']<=frame<self.timing['keys'] or self.timing['sprint']<=frame<self.timing['sky']:
            cutout=cv2.cvtColor(a,cv2.COLOR_RGBA2BGRA)
            cutout[cutout[:,:,3]==0]=0
            cv2.imwrite(str(filename.with_suffix('.png')),cutout,[cv2.IMWRITE_PNG_COMPRESSION,1])

    def render(self, frames):
        started=perf_counter()
        with ThreadPoolExecutor(max_workers=3) as pool:
            pending=[]
            for i,f in enumerate(frames):
                pending.append(pool.submit(self.export,f,self.draw(f)))
                if len(pending)>6:
                    pending.pop(0).result()
                if (i+1)%240==0:
                    print(f'  {i+1} frames at {(i+1)/(perf_counter()-started):.1f} fps',flush=True)
            for future in pending:
                future.result()
        self.projections.write_text(json.dumps(self.anchors,separators=(',',':')))
        print(f'Rendered {len(frames)} plates in {perf_counter()-started:.1f}s',flush=True)

    def close(self):
        self.ctx.release()

"""Track, suspended islands, and a continuous flight into a waypoint."""
from math import sin, cos, pi, exp
from random import Random
from functools import lru_cache
import numpy as np
from actors import player
from geometry import Boxes, out, smooth, mix, ramp, pose, rgb


def palette(frame, timings):
    tones = [
        # Light, horizon, zenith, sunlight
        ((.025,1.,.62), (.20,.58,.9), (.028,.116,.342), (.44,.23,-1.)),
        ((.024,.9,1.), (.38,.66,.92), (.011,.071,.31), (.44,.24,-1.)),
        ((1.,.20,.07), (1.28,.283,.093), (.23,.013,.041), (.37,.159,-1.)),
        ((.53,.27,1.), (.5,.18,.78), (.029,.003,.133), (.33,.26,-1.)),
        ((.015,1.,.56), (.094,.57,.381), (.002,.017,.062), (.30,.29,-1.)),
    ]
    color = np.array(tones[0])
    for i, onset in enumerate([timings['sky'], *timings['tints']]):
        color = mix(color, np.array(tones[i+1]), smooth(onset-2, onset+20, frame))
    return color


def stadium(boxes, travel, dash, tint, glow):
    rng = Random(805)
    # The arena is periodic so the running camera can track a stationary rig.
    for sign in [-1, 1]:
        for k in range(49):
            x = (k*1.4-travel+31)%68.6-31
            h = rng.choice([.38,.89,1.14,1.73,2.35,3.07])
            z = sign*(7+rng.uniform(-1.,2.))
            boxes.add(x,h/2-.1,z,1.34,h,1.16,'102637')
            boxes.add(x,h-.066,z,1.348,.014,1.176,tint,.91)
            if k%5 == 0:
                boxes.add(x,3.,z+sign, .29,6.,.6,'172535')
                boxes.add(x,2.3,z+sign*.68,.063,4.6,.08,tint,1.23)
        for k in range(32):
            x = (k*1.7-travel+21)%54.4-21
            boxes.add(x,.06,4.13*sign,1.653,.098,.27,'365657')
            boxes.add(x,.126,4.13*sign,1.26,.026,.14,tint,1.75)
            if dash and k%2==0 and sign<0:
                p = pose(x,0,sign*3.85,rz=-.51)
                boxes.add(0,3.,0,.21,6.,.28,'172535',0,p)
                boxes.add(-.119,3.,0,.044,6.,.302,tint,2.4,p)
        for k in range(5):
            boxes.add(0,1.+k*.92,sign*10.,77.,.015,.05,tint,.62)
    for i in range(290):
        z = rng.uniform(-7.9, 1.5)
        x = ((rng.uniform(0.,24.)-travel*.79)%24.)-12.
        y = rng.uniform(.14,6.3)+.11*sin(i+glow)
        side = rng.uniform(.005,.023)
        boxes.add(x,y,z,side+dash*rng.uniform(.1,1.5),side,side,tint if i%3 else 'f0fff9',rng.uniform(.12,3.2))


def sparks(boxes, t, count, anchor, palette, seed=80, strength=1.):
    if t < 0 or t > 1:
        return
    rng = Random(seed)
    for i in range(count):
        theta = rng.random()*2*pi
        s = rng.uniform(.008,.061)*(1-t**2.)
        distance = (.07+(1-(1-t)**3)*rng.uniform(.1,2.2))*strength
        x = (.24+cos(theta))*distance
        y = sin(theta)*distance*.77-.93*t*t*strength
        if y<-anchor[1]:
            y = -anchor[1]+abs(anchor[1]+y)*.58
        z = rng.uniform(-.79,1.15)*distance
        p = pose(anchor[0]+x,anchor[1]+y,anchor[2]+z,rx=12*t+rng.random(),ry=8*t,rz=theta)
        boxes.add(0,0,0,s*(1+max(0.,.4-t)*18*(i%3==0)),s,s,rng.choice(palette),rng.uniform(.8,4.9),p)


def duel(boxes, f, timing, vertical, uniforms):
    hit, combo = timing['hit'], timing['combo']
    hits = [hit, *combo]
    blow = max((h for h in hits if h<=f), default=-200)
    next_blow = next((h for h in hits if h>f), 1000)
    dt = f-blow
    first = blow==hit
    recovery = 86 if first else 29
    # Hold the pose over the first four frames of contact, then ease out in slow motion.
    t = ramp(4 if first else 1,recovery,dt)
    knock = out(0,.49,t)*(1-smooth(.66,1.,t)) if first else sin(t*pi)**.8
    if blow == combo[-1]:
        knock = out(1,28,dt)*1.6
    windup = smooth(next_blow-20,next_blow-6,f)*(1-smooth(next_blow-6,next_blow,f))
    fist = max(smooth(next_blow-7,next_blow,f),1.-smooth(.14,.8,t))
    red = 1-smooth(.57 if first else .33,.96,t)
    move = smooth(43,97,f)
    gait = (.86*sin((f-48)*pi/13.))*(1-smooth(78,93,f))
    hero = [-.561-(1.-move)*2.38-.22*windup-.15*knock, .086*abs(gait)+.055*fist, .0]
    rival = [.51+.83*(1.-move)+knock*.78, .14*knock+.31*sin(t*pi), .106]
    who = blow if dt<18 else next_blow
    hand = 1 if who in [192,264] else -1
    player(boxes, hero, 1.37, f, gait=gait, windup=windup, punch=fist, lean=.11+.09*abs(gait), hand=hand)
    player(boxes, rival, -1.28+.15*knock, f, rival=True, gait=-gait*.27+.11, recoil=min(knock,1.), red=red)
    flash = exp(-dt/10.)
    tint = mix(rgb('05caa1'),rgb('ee1223'),.77*red)
    stadium(boxes,move*1.6,0,tint,f*.05)
    sparks(boxes, t**.79, 122 if first else 74, (.216,1.55,.18), ['ff243a','ff5a27','fff6c0','ff0205','ff2222'], blow+250)
    # Shot / reverse shot / tracking wide, with a short dolly into the first hit.
    if f<32:
        u=out(0,46,f)
        centre=np.add(hero,[.09,1.847-.246*u,.02])
        eye=centre+np.array([1.18-.39*u,-.09-.17*u,.81+u*.72])
        height=mix(.84,1.6,u)*(1.59 if vertical else 1.)
        roll=-.135+.119*u
    elif f<48:
        u=(f-32)/16
        centre=np.add(rival,[-.075,1.747,0])
        eye=centre+np.array([-.78-.42*u,.17,1.6-.59*u])
        height=(1.48-.51*u)*(1.7 if vertical else 1.)
        roll=.084
        tint = rgb('b977ff')
    elif f<176:
        u=smooth(47,100,f)
        q=out(99,175,f)
        yaw=mix(-.43,.19,u)+.42*q
        centre=[mix(-.74,.03,u)+.12*q+.24*knock,1.15+.15*q,.06]
        eye=np.add(centre,[sin(yaw)*4.48,mix(.93,-.64,u)+.92*q,cos(yaw)*4.48])
        height=(mix(4.18,3.05,u)+.78*q) if not vertical else mix(11.,5.48,u)+1.64*q+knock*1.32
        roll=mix(.1,-.095,u)+.24*q
    else:
        i=sum(f>=h-9 for h in combo)
        yaw=[-.32,-.49,.44,-.13][i]+.16*sin(f*.054)
        centre=[.24*knock,1.27,.1]
        eye=np.add(centre,[sin(yaw)*3.7,[.51,.63,-.56,-.35][i],cos(yaw)*3.7])
        height=(5.98+knock*1.87 if vertical else 3.29+knock*.56)
        roll=[.07,-.13,.11,-.11][i]
    shake = .069*flash
    centre = np.add(centre,[sin(dt*2.5)*shake,cos(dt*1.81)*shake,0.])
    height*=1.-.13*flash
    uniforms.update(tint=tint, shadowA=hero, shadowB=rival, blow=red, flatHit=1.-smooth(5,15,dt),hit=flash, shock=min(1.,dt/22.),
                    speed=max(flash*.93,smooth(81,95,f)*(f<hit),smooth(167,176,f)*(f<176),smooth(279,289,f)),travel=move*1.6)
    return eye, centre, height, roll


def run(boxes, f, timing, vertical, uniforms):
    keys, sprint, cape = [timing[k] for k in ('keys','sprint','cape')]
    t = f-keys
    start = smooth(298,320,f)
    accel = smooth(368,392,f)
    travel = .093*(f-302)*start + .119*max(0,f-380)
    phase = pi*(f-312)/12.
    jump = sin(ramp(446,491,f)*pi)**.88
    gait = sin(phase)*start*(.78+.21*accel)*(1-.55*jump)+jump*.51
    step = .144*abs(gait)**1.38
    position = [0.,step+jump*1.01+.018,0]
    lean = .06+start*.155+accel*.114-.14*jump
    player(boxes,position,pi/2,f, gait=gait, lean=lean, show_cape=f>=cape, wind=.71+.13*cos(phase))
    tint=rgb('0c997b')
    stadium(boxes,travel, .27+.73*accel,tint,.026*f)
    for i in range(6):
        if f>=308 and jump<.1:
            dt=(f-312)%12+12*i
            sparks(boxes, dt/22., 13, (-dt*.135,.077,.032), ['5fffdc','00efb6','ffffff'], i+50, .21)
    if f<sprint:
        q=out(288,335,f)
        centre = [(-.94 if not vertical else -.056)*q,1.1+(vertical*.43),0]
        angle = mix(1.2,.54,q)-.14*smooth(344,387,f)
        height = mix(1.6,3.05,q) if not vertical else mix(3.26,5.62,q)
        roll = -.05+.105*q
        rise = .01+.67*q
    elif f<cape:
        q=out(sprint,473,f)
        centre=[-.08+.24*q, 1.15+.89*jump,.0]
        angle = .28-.91*q+.33*jump
        height = mix(2.76,3.67,q) if not vertical else mix(4.28,5.52,q)
        roll=.135-.225*q-.048*jump
        rise=-.69+.26*q+.54*jump
    else:
        q=out(cape,549,f)
        angle = -.32-.79*q-.52*smooth(528,625,f)
        centre=[-.47,1.16+.15*jump,.0]
        if not vertical:
            centre[2]=.67*q*(1.-smooth(579,624,f))
        height = mix(2.54,1.86,q) if not vertical else mix(4.37,3.04,q)
        height += smooth(554,624,f)*(1.78 if vertical else 1.12)
        roll = -.15+.26*q-.11*smooth(552,621,f)
        rise=.36+.66*q+.73*smooth(542,624,f)
    eye=np.add(centre,[sin(angle)*3.71,rise,cos(angle)*3.71])
    uniforms.update(tint=tint,shadowA=position,travel=travel,dash=start, speed=max(.7*(1-out(keys,keys+15,f)),.7*exp(-abs(f-sprint)/11.),.34*accel,.97*smooth(610,624,f)))
    return eye,centre,height,roll


@lru_cache(1)
def landscape():
    b = Boxes()
    rand = Random(83)
    rock = ['1c3045','233954','2f4859','354661','33445b','172b42']
    grass = ['4da77b','88c788','72c28d','47a97b','60bc7f']

    def tree(x,y,z,s):
        b.add(x,y+1.35*s,z,.36*s,2.7*s,.36*s,'463a4e')
        for j, size in enumerate([2.25,1.74,1.25,.74]):
            color = rand.choice(['24656a','286363','317a72','355e5e'])
            b.add(x,y+(1.45+j*.72)*s,z,size*s,(.87 if j<3 else 1.18)*s,size*s,color)
            b.add(x,y+(1.87+j*.72)*s,z,size*s,.15*s,size*s,'6eae87')

    def island(cx,cy,cz,r, landmark=False):
        for i in range(-r,r+1):
            for j in range(-r,r+1):
                d=(i*i+j*j)**.5/r
                if d>1.+rand.uniform(-.12,.08):
                    continue
                y=cy if landmark else cy+round((1.-d)*r*1.3+rand.uniform(-.65,.65))*.72
                base=rand.randint(2,4)+(1.-d)*r*1.7
                x,z=cx+i,cz+j
                b.add(x,y-base/2-.18,z,1.003,base,1.003,rand.choice(rock))
                b.add(x,y-.13,z,1.014,.26,1.014,rand.choice(grass))
                if rand.random()<.094 and (not landmark or abs(i)>1):
                    tree(x,y,z,rand.uniform(.51,1.42))
                elif rand.random()<.15:
                    b.add(x,y+.11,z,.23,.22,.26,rand.choice(grass))
                if j==0 and abs(i)==r and rand.random()<.54:
                    b.add(x+.53*np.sign(i),y-8,z,.57,16,.88,'51ceee',.28,kind=1)

    for side in [-1,1]:
        for k in range(44):
            x = side*rand.uniform(13,58)
            z = rand.uniform(-122,5)
            y = rand.uniform(-10,12)
            r=rand.uniform(2.,7.)
            for i in range(4):
                b.add(x,y-18+i*2.4,z,r*(2-i*.35),32,r*(2-i*.35),rand.choice(rock))
            if rand.random()<.64:
                b.add(x,y+5.44,z,r*.97,.56,r*.97,'b9dffa')
        for i in range(17):
            x = rand.uniform(7.4,20.)*side
            z = -i*6+rand.uniform(-3,1)
            island(x,rand.uniform(-8.,1.3),z,rand.randint(2,5))
        for i in range(130):
            x=rand.uniform(3.3,26.)*side
            y=rand.uniform(-5.,16.)
            z=rand.uniform(-114.,-.5)
            size=rand.uniform(.06,.43)
            b.add(x,y,z,size,size,size,rand.choice(rock+grass))
    island(.0,-.22,-91,4,True)
    for i in range(19):
        z = -6.2*i
        b.add(0,-.67,z,3.42,1.24,6.16,'264552')
        for s in [-1,1]:
            b.add(1.635*s,-.15,z,.061,.42,6.16,'27ffbd',1.36)
            b.add(1.64*s,.17,z,.108,.31,.12,'a6ffcf',.63)
    return b.data()


def flight(boxes, f, timing, vertical, uniforms):
    u = (f-timing['sky'])/(timing['waypoint']-timing['sky'])
    arrival = ramp(timing['waypoint'],timing['logo'],f)
    travel = (f-timing['sky'])*.183+11.9*arrival**5
    height = 3.01+out(624,721,f)*3.2+u*.57
    if vertical:
        height *= 1.51
    lift = smooth(639,740,f)*.41+.22*sin(u*4.)
    eye = [1.19*sin(u*3.7)-.62*smooth(840,947,f),2.54+lift-.99*arrival,3.21-travel]
    target = [0.,1.58+1.36*smooth(634,715,f),-travel-.83]
    q = smooth(844,904,f)
    eye[0] *= (1.-q)
    eye[1] += q*(.21-.71*arrival**2)
    target[1] += q*(-.55-.81*arrival**2)
    target[2] -= 1.38*q
    target[0] += q*1.06*(1.-arrival)
    height += q*(2.16+1.86*arrival**2)
    roll = sin(u*4.)*.061*(1.-arrival)
    gait=sin((f-312)*pi/12.)
    lane = sin(u*4.)*.39-q*.71
    if vertical:
        lane += q*.50
    position = [lane,.14*abs(gait)**1.4+.014,-travel]
    player(boxes,position,pi,f, gait=gait, lean=.27, show_cape=True, wind=.72+.18*cos(f*.12))
    # A highlighted block, rising light column and orbiting particles mark the goal.
    if f >= timing['waypoint']:
        pulse=out(864,883,f)
        for side in [-1,1]:
            boxes.add(side*.61,.43,-91, .06,1.1,1.26,'19ffac',2.)
            boxes.add(0,.43,-91+side*.61, 1.26,1.1,.06,'19ffac',2.)
        boxes.add(0,.5,-91,1.13,1.12,1.13,'b3ffeb',3.)
        for j in range(5):
            phase=pi*2*j/5
            boxes.add(sin(phase)*.22,24*pulse,-91+cos(phase)*.22,.057,48*pulse,.057,'5bffda',2.7)
        boxes.add(0,24*pulse,-91,.21,48*pulse,.21,'12ff89',7.)
        for i in range(55):
            rad = .3+(i%7)*.23
            boxes.add(sin(i*9+u*6)*rad,((i+u*19)%6)*1.7,-91+cos(i*9+u*6)*rad,.064,.12,.064,'33ffcc',2.)
    uniforms.update(outdoor=1.,runway=1.,shadowA=position,travel=0.,dash=.53,speed=max(.74*(1.-out(624,654,f)),.09+.81*arrival**6))
    return eye,target,height,roll

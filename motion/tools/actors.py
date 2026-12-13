"""Two original block racers, built from their pivots outwards."""
from math import sin
import numpy as np
from geometry import pose, mix


def cape(boxes, torso, f, wind):
    joint = torso @ pose(0, .72, -.194)
    # A travelling wave along a constant-length chain keeps the printed P intact.
    for i in range(24):
        t = (i+.5)/24
        tilt = .23 + wind*(.72+.24*t) + (.11+.26*t)*sin(f*.119 - t*5.4)
        flutter = t*.21*sin(f*.15-6*t)
        p = joint @ pose(rx=tilt, rz=flutter, ry=flutter*.84)
        boxes.add(0, -.029, 0, .631+t*.15, .063, .021, '102537' if i%3 else '142d3d', 0, p, 10+t)
        joint[:3, 3] -= p[:3, 1]*.058


def player(boxes, position, yaw, f, *, rival=False, gait=0., punch=0., windup=0., recoil=0., red=0., wind=0., lean=0., show_cape=False, hand=-1):
    # +Z is the front. All limb angles are relative to the root at the waist.
    ink, shell, panel, edge, led, lens = (
        ('24203b', 'ded9fe', '8a81ba', 'fcf4ff', 'ff8b25', '4e2756') if rival else
        ('080f21', '1b3448', '164b5c', 'addbde', '14ffae', '0c7269'))
    boxes.foreground, boxes.red = 1, red
    base = pose(*position, ry=yaw) @ pose(y=.765, rx=-recoil*.63, rz=.15*recoil)
    torso = base @ pose(rx=lean+.11*punch-.1*windup, ry=hand*(windup*.6-punch*.32))

    def part(p, xyz, size, color, power=0):
        boxes.add(*xyz, *size, color, power, p)

    if show_cape:
        cape(boxes, torso, f, wind)
    # Track jacket, cropped shoulder yoke and layered high collar.
    part(torso, (0, .38, 0), (.5,.75,.295), shell)
    part(torso, (0,.11,0), (.515,.16,.31), ink)
    part(torso, (0,.093,.159), (.18,.075,.04), panel)
    part(torso, (0,.098,.182), (.09,.022,.01), led, 1.7)
    part(torso, (0,.346,.15), (.41,.227,.038), ink)
    part(torso, (0,.598,.145), (.514,.232,.055), panel)
    part(torso, (0,.719,0), (.53,.11,.36), ink)
    part(torso, (0,.687,-.17), (.536,.042,.039), led, 2.)
    for s in [-1,1]:
        part(torso, (.185*s,.206,.163), (.081,.047,.018), led, .6)
        part(torso, (.191*s,.55,.181), (.114,.038,.023), edge)
        part(torso, (.223*s,.375,.159), (.035,.164,.029), panel)
        part(torso, (.24*s,.632,-.149), (.051,.1,.058), edge)
    # P monogram made from luminous inlaid blocks.
    for x, y, w, h in [(-.042,.562,.034,.151),(.014,.622,.086,.031),(.014,.557,.086,.028),(.059,.591,.031,.065)]:
        part(torso,(x,y,.185),(w,h,.024),led,1.35)
    head = base @ pose(ry=hand*(.23*windup-.15*punch))
    head[:3, 3] = (torso @ np.array([0, .788, .014, 1]))[:3]
    head = head @ pose(rx=.082+.27*windup+.12*wind-.22*recoil, rz=.057*gait)
    part(head, (0,.249,0), (.541,.534,.526), shell)
    part(head, (0,.46,-.013), (.571,.143,.556), panel)
    part(head, (0,.464,.052), (.583,.142,.383), shell)
    part(head, (0,.448,.26), (.606,.078,.124), shell)
    part(head, (0,.216,.165), (.55,.313,.235), ink)
    part(head, (0,.296,.268), (.575,.159,.076), lens, .17)
    part(head, (0,.304,.311), (.54,.102,.014), ink)
    part(head, (0,.063,.179), (.435,.109,.203), panel)
    part(head, (0,.139,.265), (.268,.126,.058), shell)
    part(head, (0,.109,.298), (.161,.026,.018), ink)
    for s in [-1,1]:
        part(head, (.116*s,.293,.321), (.133,.052,.017), led, 4.3)
        part(head, (.198*s,.316,.324), (.048,.052,.017), led, 3.4)
        part(head, (.14*s,.542,-.036), (.044,.016,.516), led, .81)
        part(head, (.132*s,.299,-.269), (.041,.338,.024), ink)
        part(head, (.274*s,.304,.201), (.029,.122,.157), ink)
        part(head, (.282*s,.309,.221), (.026,.039,.171), led, 2.5)
        part(head, (.273*s,.235,-.048), (.078,.252,.252), ink)
        part(head, (.311*s,.236,-.048), (.042,.187,.191), panel)
        part(head, (.335*s,.242,-.05), (.022,.095,.097), led, 1.74)
        part(head, (.263*s,.103,.181), (.046,.064,.173), shell)
        part(head, (.268*s,.452,-.217), (.076,.087,.124), edge)
        if rival:
            part(head, (.239*s,.559,-.145), (.094,.128,.106), panel)
            part(head, (.239*s,.631,-.153), (.075,.036,.086), led, .63)
    for s in [-1,1]:
        leg_angle = gait*s*.97 + s*recoil*.62 + (s*hand*.57+.16)*punch - s*windup*.5 + .34*recoil
        leg = base @ pose(.133*s,.003,0,rx=leg_angle,rz=s*(.05+.16*recoil+.12*windup))
        part(leg, (0,-.356,0), (.246,.714,.261), ink)
        part(leg, (0,-.167,.001), (.257,.221,.272), shell)
        part(leg, (0,-.393,.124), (.208,.161,.049), panel)
        part(leg, (s*.13,-.194,.009), (.021,.096,.183), panel)
        part(leg, (s*.137,-.156,.006), (.021,.027,.174), led, .83)
        part(leg, (0,-.628,.021), (.261,.19,.313), shell)
        part(leg, (0,-.724,.031), (.274,.077,.347), edge)
        part(leg, (0,-.6,.034), (.271,.032,.311), led, 1.7)
        part(leg, (0,-.666,.163), (.272,.07,.061), panel)
        part(leg, (0,-.724,-.144), (.25,.041,.024), led, 1.74)
        arm_angle = -s*(.77*gait+.104)-.13
        arm_angle = mix(arm_angle, 1.22 if s==hand else -1.06, windup)
        arm_angle = mix(arm_angle, -1.99 if s==hand else .96, punch)
        arm_angle = mix(arm_angle, .65 if s==1 else -1.53, recoil)
        arm = torso @ pose(.389*s,.629,.018,rx=arm_angle,rz=s*(.09+.28*recoil+.18*windup+.2*abs(gait)-.15*punch))
        part(arm, (0,-.25,0), (.246,.74,.257), shell)
        part(arm, (0,.033,0), (.281,.229,.294), panel)
        part(arm, (0,.107,0), (.288,.068,.296), shell)
        part(arm, (0,-.071,0), (.287,.047,.297), led, 1.4)
        part(arm, (.138*s,.042,.009), (.021,.058,.132), edge)
        part(arm, (0,-.284,0), (.262,.107,.277), ink)
        part(arm, (0,-.441,0), (.281,.184,.29), panel)
        part(arm, (.142*s,-.438,0), (.023,.099,.129), ink)
        part(arm, (0,-.497,0), (.298,.048,.299), led, 2.2)
        part(arm, (0,-.602,.005), (.271,.168,.283), ink)
        part(arm, (0,-.668,.014), (.278,.07,.279), shell)
        for j in range(3):
            part(arm, (.139*s,-.636,j*.068-.063), (.017,.082,.029), edge)
    boxes.foreground, boxes.red = 0, 0

#version 430
uniform mat4 invVp, vp;
uniform vec3 eye, tint, haze, zenith, sun, shadowA, shadowB;
uniform float travel, outdoor, blow, dash, runway;
uniform sampler2D reflection;
in vec2 uv;
out vec4 result;
float hash(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx)*vec3(.1031,.1030,.0973));
    p3 += dot(p3,p3.yzx+33.33);
    return fract((p3.x+p3.y)*p3.z);
}
float square(vec2 p) {return max(abs(p.x),abs(p.y));}
float line(float p,float w) {return 1.-smoothstep(w,w+fwidth(p),abs(p));}
float occlusion(vec3 p,vec3 actor) {
    return exp(-dot(p.xz-actor.xz,p.xz-actor.xz)/(0.20+actor.y*.55))*exp(-actor.y*1.15);
}
void main() {
    vec4 farPos=invVp*vec4(uv*2.-1.,1.,1.);
    vec3 rd=normalize(farPos.xyz/farPos.w-eye);
    float hor=max(0.,rd.y);
    vec3 col;
    vec3 light=normalize(sun);
    if (outdoor>.5) {
        float ds=length(rd-light);
        col=mix(haze,zenith,1.-exp(-hor*3.3));
        vec2 duv=(rd-light).xy;
        float d=square(duv);
        col+=mix(vec3(1.,.92,.62),haze,.5)*(.016/(.012+ds*ds)+4.*(1.-smoothstep(.057,.059,d))*step(.92,dot(rd,light)));
        // Stepped cloud banks, stars and a thin horizontal scattering band.
        vec2 cloud = (eye.xz+rd.xz*14./max(.008,rd.y)+vec2(travel*.38,0.));
        vec2 tile = floor(cloud/vec2(6.,2.2));
        float cl = hash(tile)*.6+hash(floor(tile/vec2(3.,2.)))*.4;
        col = mix(col, haze*.85+vec3(.2,.15,.09), smoothstep(.65,.78,cl)*smoothstep(.008,.14,rd.y)*.58);
        vec2 star = rd.xy*156.;
        col+=step(.994,hash(floor(star)))*(1.-smoothstep(.02,.23,length(fract(star)-.5)))*smoothstep(.01,.38,hor);
        col+=haze*.22*exp(-hor*16.);
    } else {
        float radius=distance(uv,vec2(.47,.55));
        col=vec3(.002,.004,.011)+tint*(.08*pow(1.-radius,3.)+.11*exp(-abs(rd.y)*6.));
        col+=blow*vec3(.3,.001,.001)*max(0.,1.-length(uv-vec2(.65,.52))*2.);
        col+=pow(max(.0,dot(rd,light)),6.)*tint*.18;
        vec2 pixel=uv*vec2(320.,210.);
        col+=step(.997,hash(floor(pixel)))*(1.-smoothstep(.0,.25,length(fract(pixel)-.5)))*.23;
    }
    float depth=-eye.y/rd.y;
    vec3 p=eye+rd*depth;
    float fragDepth=1.;
    if (depth>0. && depth<240. && (outdoor<.5 || (runway>.5 && abs(p.z)<1.6))) {
        vec4 screen=vp*vec4(p,1.);
        fragDepth=screen.z/screen.w*.5+.5;
        vec2 st=p.xz+vec2(travel,0.);
        float r=hash(floor(st));
        vec2 dd=abs(fract(st)-.5);
        vec2 dist=.5-dd;
        vec2 aa = max(fwidth(st),vec2(.00001));
        vec2 joints = 1.-smoothstep(vec2(.003),.005+aa,dist);
        float seam = max(joints.x,joints.y)*(1.-smoothstep(.025,.24,max(aa.x,aa.y)));
        float lane = abs(st.y);
        vec3 ground=vec3(.009,.015,.03)+r*.009;
        if (outdoor>.5) ground=mix(vec3(.036,.075,.084),haze*.24,.4)*(.76+r*.43);
        ground+=tint*(.032+.012*dash)*seam;
        ground+=tint*pow(max(0.,1.-lane/2.),6.)*.038;
        vec3 stripe=tint*(line(lane-1.39,.024)*1.85+line(lane-1.31,.008)*.53+line(lane-1.07,.021)*step(.68,fract(st.x*.75))*.77);
        stripe+=tint*(line(lane-3.38,.039)+line(lane-3.5,.009))*.5;
        stripe+=tint*line(abs(fract((st.x+.66*lane)/3.)-.5),.021)*step(lane,.39)*.43*dash;
        float fresnel=pow(1.-abs(rd.y),2.);
        vec3 reflected=textureLod(reflection,uv,2.3+smoothstep(0.,9.,depth)).rgb;
        ground+=reflected*mix(.11,.34,fresnel);
        ground+=tint*exp(-abs(lane-1.4)*5.)*.06;
        ground+=blow*vec3(.32,.004,.002)*exp(-length(p.xz-shadowB.xz)*1.95);
        float ao=max(occlusion(p,shadowA),occlusion(p,shadowB));
        ground=ground*(1.-.89*ao)+stripe;
        float fog=1.-exp(-max(depth-3.,0.)*mix(.11,.025,outdoor));
        col=mix(ground,col,fog);
    }
    gl_FragDepth=fragDepth;
    result=vec4(col,0.);
}

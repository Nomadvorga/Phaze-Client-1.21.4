#version 430
uniform sampler2D scene;
uniform float speed, hit, frame, shock, dark;
uniform vec2 epicenter;
in vec2 uv;
out vec4 result;
float rand(vec2 p) {
    vec3 q=fract(p.xyx*.1031);
    q+=dot(q,q.yzx+33.33);
    return fract((q.x+q.y)*q.z);
}
void main() {
    vec2 delta=uv-epicenter;
    float d=length(delta);
    float noise=rand(uv*vec2(textureSize(scene,0))+fract(frame*.07)*131.);
    vec2 uv0=uv;
    float wave=abs(d-shock*.83);
    if (shock>0. && shock<1.) uv0+=normalize(delta)*.022*exp(-wave*49.)*(1.-shock);
    vec2 spread=delta*(.0013+.009*hit+.005*speed)*(d+.2);
    vec4 src=texture(scene,uv0);
    vec3 c=vec3(texture(scene,uv0+spread).r,src.g,texture(scene,uv0-spread).b);
    if(speed>.005) {
        vec3 motion=vec3(0.);
        for(int i=0; i<11; i++) motion+=textureLod(scene,uv0-delta*(float(i)+noise)*.017*speed,0.).rgb;
        c=mix(c,motion/11.,smoothstep(.025,.67,d)*(.93-.34*src.a));
    }
    vec3 glow=vec3(0.);
    for(int i=0;i<5;i++) {
        float level=float(i)+2.7;
        vec2 offset=exp2(level)*.45/vec2(textureSize(scene,0));
        vec3 b=textureLod(scene,uv+offset,level).rgb+textureLod(scene,uv-offset,level).rgb;
        b+=textureLod(scene,uv+vec2(offset.x,-offset.y),level).rgb+textureLod(scene,uv+vec2(-offset.x,offset.y),level).rgb;
        glow+=max(vec3(0.),.25*b-.09);
    }
    c+=glow*.104;
    c*=1.-.54*dot(uv-.5,uv-.5);
    // Filmic roll-off, a hard red channel on the hit and fine temporal dither.
    c*=1.13;
    c=(c*(2.51*c+.03))/(c*(2.43*c+.59)+.14);
    c=pow(clamp(c,0.,1.),vec3(.48));
    c=mix(vec3(dot(c,vec3(.25,.67,.08))),c,1.08);
    c+=.021*(noise-.5)+.0025*sin(uv.y*1535.);
    result=vec4((1.-dark)*c,src.a);
}

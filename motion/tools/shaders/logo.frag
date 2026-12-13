#version 430
uniform sampler2D sdf;
uniform float time, aspect;
in vec2 uv;
out vec4 result;
mat2 rot(float a){return mat2(cos(a),sin(a),-sin(a),cos(a));}
float hash(vec2 p){return fract(sin(dot(p,vec2(17.312,83.93)))*14738.27);}
float field(vec3 p){
    vec2 q=p.xy*vec2(1.,-1.)+.5;
    float d=textureLod(sdf,clamp(q,0.,1.),0.).r+length(q-clamp(q,0.,1.));
    vec2 pr=vec2(d+.035,abs(p.z)-.048);
    return min(max(pr.x,pr.y),0.)+length(max(pr,0.))-.035;
}
vec3 studio(vec3 r){
    float a=sin(4.*r.y+time*.037+2.*r.z-1.2*r.x);
    vec3 c=vec3(.004,.075,.055)*(.8+.6*r.y);
    c+=vec3(.3,1.,.71)*pow(max(0.,a),7.);
    c+=vec3(1.,1.,1.)*(smoothstep(.86,.88,a)-smoothstep(.95,.97,a))*2.;
    c+=vec3(.065,1.,.43)*pow(abs(sin(r.x*4.+r.z*1.6)),14.);
    c+=vec3(.75,1.,1.)*smoothstep(.91,.94,abs(r.y))*.8;
    return c;
}
void main(){
    float vertical=step(aspect,1.);
    float u=smoothstep(13.,50.,time);
    float scale=mix(.965,mix(.36,.229,vertical),u)+.57*exp(-time*.14);
    vec2 p=(uv-vec2(.5,.5+mix(.208,.162,vertical)*u))*vec2(aspect,1.);
    float turn=2.33*exp(-time*.088)+.21*sin(time*.039)-.176;
    float tilt=-.32*exp(-time*.031)+.076*sin(time*.054);
    float roll=.25*exp(-time*.02)+.064;
    vec3 col=vec3(.0007,.002,.004)+vec3(.001,.061,.034)*exp(-length(p)*6.);
    float halo=length(vec2(p.x,p.y*.62));
    col+=vec3(.001,.028,.013)*exp(-halo*4.)*(.6+sin(atan(p.x,1.-p.y)*35.+time*.014)*.19);
    for(int i=0;i<3;i++){
        vec2 c=(p+vec2(.003,.001)*time*float(i+1))*float(21+9*i);
        vec2 cell=floor(c);
        float r=hash(cell);
        float dust=length(fract(c)-vec2(.21,.67));
        col+=vec3(.018,.5,.24)*smoothstep(.83,1.,r)*exp(-dust*float(24+i*16))*(.6+.38*sin(18.*r+time*.078));
    }
    if(length(p)<scale*.68){
        vec3 ro=vec3(0.,0.,2.35), rd=normalize(vec3(p/scale,-2.35));
        rd.xy=rot(roll)*rd.xy;
        rd.xz=rot(turn)*rd.xz; ro.xz=rot(turn)*ro.xz;
        rd.yz=rot(tilt)*rd.yz; ro.yz=rot(tilt)*ro.yz;
        float z=1.61; vec3 a; float d=1.;
        for(int i=0;i<60;i++){
            a=ro+rd*z;
            d=field(a);
            if(d<.00022 || z>3.07) break;
            z+=max(.00014,d*.8);
        }
        if(d<.00022){
            vec2 e=vec2(.004,0.);
            vec3 n=normalize(vec3(field(a+e.xyy)-field(a-e.xyy),field(a+e.yxy)-field(a-e.yxy),field(a+e.yyx)-field(a-e.yyx)));
            vec3 reflection=reflect(rd,n);
            float fres=pow(1.-max(.0,dot(n,-rd)),2.);
            float edge=abs(textureLod(sdf,vec2(a.x,-a.y)+.5,0.).r);
            float flare=exp(-abs(a.x-a.y*.32-(time-24.)*.022)*26.);
            float foil=.5+.5*cos(16.*a.x-7.*a.y+time*.043);
            col=vec3(.009,.27,.138)*(.3+.53*foil+.5*a.y);
            col+=studio(reflection)*(.11+fres*.92+smoothstep(.061,.019,edge)*.57);
            col+=vec3(.01,.93,.37)*(.23*exp(-edge*13.)+.44*flare);
            col+=vec3(.72,1.,.82)*(exp(-abs(edge-.052)*360.)*.85+fres*.87+flare*.68);
            col+=vec3(.11,.85,.68)*pow(hash(floor(a.xy*327.)),16.)*.064;
        }
    }
    result=vec4(col,0.);
}

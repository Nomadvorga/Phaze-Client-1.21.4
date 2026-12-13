#version 430
uniform vec3 eye, tint, haze, keyLight, sun;
uniform float travel, outdoor, blow, flatHit;
uniform sampler2D mark;
in vec3 norm, pos, localPos, bounds, paint;
flat in vec4 props;
out vec4 result;
void main() {
    vec3 p = pos, n = normalize(norm), v = normalize(eye-p);
    vec3 gap = max(bounds-abs(localPos),0.);
    float edge = min(max(gap.x,gap.y),min(max(gap.y,gap.z),max(gap.x,gap.z)));
    float aa = max(length(fwidth(edge)),.0001);
    float line = 1.-smoothstep(.002,.006+aa,edge);
    float rim = pow(1.-max(0.,dot(v,n)),3.);
    float kd = max(0., dot(n, normalize(keyLight)));
    float ks = pow(max(dot(normalize(normalize(keyLight)+v),n),0.),12.);
    float back = max(dot(n, normalize(sun)),0.);
    float lit = props.x;
    bool actor = props.y>.1;
    vec3 albedo = pow(paint,vec3(2.));
    if (props.w >= 10.) {
        // Each cloth strip carries a continuous section of the Phaze mark.
        vec2 st = vec2(.5-localPos.x/(2.*bounds.x), props.w-10.-localPos.y/(2.*bounds.y*24.));
        vec2 mapUV = (st-vec2(.5,.44))*vec2(1.2,2.25)+.5;
        float glyph = texture(mark,clamp(mapUV,0.,1.)).r * step(max(abs(mapUV.x-.5),abs(mapUV.y-.5)),.5);
        float chevron = 1.-smoothstep(.018,.021,abs(st.y-.77+.18*abs(st.x-.5)));
        float pin = max(step(.45,abs(st.x-.5)),max(step(.92,st.y),chevron));
        albedo = mix(albedo,vec3(.008,.85,.45),pin);
        albedo = mix(albedo,vec3(.62,1.,.89),glyph);
        lit += .65*pin+.5*glyph;
        line *= .03;
    }
    vec3 ambient = vec3(.23,.29,.42)+.15*n.y;
    vec3 key = vec3(.87,.94,1.)*(kd*.93+.16*max(0.,n.y));
    vec3 col = albedo * (ambient+key+tint*(.36*back+.13));
    if (actor) {
        col += albedo*lit + vec3(.75,.84,.94)*ks*.085;
        col += (.044+.27*rim+.08*back)*line * mix(vec3(.8,.97,1.),tint,.5);
        col += (rim*.27+back*rim*.38)*tint;
        col += max(0.,1.-p.y*3.)*albedo*.24*tint;
        col += vec3(.85,.024,.01)*blow*max(.0,n.x)*.25;
        if (props.z>0.) {
            float value = .088+.30*kd+n.y*.053+rim*.23+lit*.35+albedo.r*.21+line*.76;
            vec3 red = mix(vec3(value,.0009+lit*.009,.0015+line*.009),vec3(1.,.001,.002),flatHit);
            col = mix(col,red, props.z);
        }
    } else {
        if (outdoor>.5) {
            col = albedo*(vec3(.18,.22,.38) + .24*n.y + haze*.31 + back*(.55+haze*1.15));
            col += .06*line*albedo;
        } else {
            col *= .62;
            col += tint*(.012+.038*back)*line;
        }
        col += albedo*lit;
        float fog = 1.-exp(-max(length(eye-p)-2.,0.)*mix(.044,.020,outdoor));
        vec3 fogColor = mix(.04*tint,haze*.53,outdoor);
        col = mix(col,fogColor,fog*mix(.92,.96,outdoor));
        if (props.w==1.) col *= 1.1+sin(dot(p,vec3(2.,32.,4.))-travel*5.)*.24;
    }
    result=vec4(col,props.y);
}

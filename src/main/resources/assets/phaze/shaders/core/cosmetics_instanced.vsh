#version 150
#moj_import <minecraft:light.glsl>
#moj_import <minecraft:fog.glsl>
in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;
in vec3 Normal;
uniform sampler2D Sampler2;
uniform samplerBuffer BoneData;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform int FogShape;
uniform vec3 Light0_Direction;
uniform vec3 Light1_Direction;
out float vertexDistance;
out vec4 vertexColor;
out vec4 lightMapColor;
out vec4 overlayColor;
out vec2 texCoord0;
void main() {
    int b = 6 * (gl_InstanceID * UV1.y + UV1.x);
    vec4 n2 = texelFetch(BoneData, b+5);
    if (UV2.x > 0 && float(UV2.x) < n2.w * 4096.0) { gl_Position=vec4(2,2,2,1); return; }
    vec4 local=vec4(Position,1);
    vec3 p=vec3(dot(texelFetch(BoneData,b),local),dot(texelFetch(BoneData,b+1),local),dot(texelFetch(BoneData,b+2),local));
    vec4 n0=texelFetch(BoneData,b+3), n1=texelFetch(BoneData,b+4);
    vec3 normal=normalize(vec3(dot(n0.xyz,Normal),dot(n1.xyz,Normal),dot(n2.xyz,Normal)));
    gl_Position=ProjMat*ModelViewMat*vec4(p,1);
    vertexDistance=fog_distance(p,FogShape);
    vec4 tint=Color*vec4(vec3(abs(n0.w)),n0.w<0 ? n1.w : 1);
    vertexColor=minecraft_mix_light(Light0_Direction,Light1_Direction,normal,tint);
    int light=int(n1.w);
    lightMapColor=n0.w<0 ? vec4(1) : texelFetch(Sampler2,ivec2((light>>4)&15,(light>>20)&15),0);
    overlayColor=vec4(1);
    texCoord0=UV0;
}

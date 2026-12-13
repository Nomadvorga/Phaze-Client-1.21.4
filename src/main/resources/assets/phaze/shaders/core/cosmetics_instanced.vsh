#version 150

#moj_import <minecraft:light.glsl>
#moj_import <minecraft:fog.glsl>

in vec3 Position;
in vec2 UV0;
in vec3 Normal;
in int BoneIndex;
in vec4 InstanceColor;
in ivec2 InstanceLight;
in ivec2 InstanceOverlay;
in int PaletteOffset;

uniform sampler2D Sampler1;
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
    int base = PaletteOffset + (BoneIndex >> 3) * 6;
    vec4 normal2 = texelFetch(BoneData, base + 5);
    // Exact power-of-two buckets and strict < match GeometryBatch.hidden, including zoom boundaries.
    int detail = BoneIndex & 7;
    if (detail > 0 && exp2(float(detail - 7)) < normal2.w) {
        gl_Position = vec4(2.0, 2.0, 2.0, 1.0);
        vertexDistance = 0.0;
        vertexColor = lightMapColor = overlayColor = vec4(0.0);
        texCoord0 = UV0;
        return;
    }
    vec4 model0 = texelFetch(BoneData, base);
    vec4 model1 = texelFetch(BoneData, base + 1);
    vec4 model2 = texelFetch(BoneData, base + 2);
    vec3 normal0 = texelFetch(BoneData, base + 3).xyz;
    vec3 normal1 = texelFetch(BoneData, base + 4).xyz;
    vec4 local = vec4(Position, 1.0);
    vec3 position = vec3(dot(model0, local), dot(model1, local), dot(model2, local));
    vec3 normal = vec3(dot(normal0, Normal), dot(normal1, Normal), dot(normal2.xyz, Normal));
    float lengthSq = dot(normal, normal);
    if (abs(lengthSq - 1.0) > 0.001 && lengthSq > 0.0000000001) normal *= inversesqrt(lengthSq);
    // Preserve vanilla's signed-byte normals and therefore the same directional lighting.
    normal = trunc(clamp(normal, -1.0, 1.0) * 127.0) / 127.0;
    gl_Position = ProjMat * ModelViewMat * vec4(position, 1.0);
    vertexDistance = fog_distance(position, FogShape);
    vertexColor = minecraft_mix_light(Light0_Direction, Light1_Direction, normal, InstanceColor);
    lightMapColor = texelFetch(Sampler2, InstanceLight / 16, 0);
    overlayColor = texelFetch(Sampler1, InstanceOverlay, 0);
    texCoord0 = UV0;
}

#version 150

uniform mat4 ModelViewMat;
uniform vec4 ColorModulator;
uniform mat4 ProjMat;

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;

out vec2 uv;
flat out vec2 size;
flat out vec4 tint;
flat out int effect;
flat out float p;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    uv = UV0;
    size = vec2(UV1) * 0.5;
    tint = Color * ColorModulator;
    effect = UV2.x;
    p = float(UV2.y) / 32000.0;
}

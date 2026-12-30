#version 150
#moj_import <phaze:common.glsl>
in vec3 Position;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec2 Size;
out vec2 PanelCoord;
void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    PanelCoord = rvertexcoord(gl_VertexID) * (Size + vec2(1.0)) - vec2(0.5);
}

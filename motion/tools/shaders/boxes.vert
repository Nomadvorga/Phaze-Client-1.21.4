#version 430
uniform mat4 vp;
in vec3 local, normal;
in vec3 axisX, axisY, axisZ, centre, halfSize, color;
in vec4 params;
out vec3 norm, pos, localPos, bounds, paint;
flat out vec4 props;
void main() {
    mat3 m = mat3(axisX,axisY,axisZ);
    norm = m * normal;
    bounds = halfSize;
    localPos = local*halfSize;
    pos = m*localPos+centre;
    paint = color;
    props = params;
    gl_Position = vp*vec4(pos,1.);
}

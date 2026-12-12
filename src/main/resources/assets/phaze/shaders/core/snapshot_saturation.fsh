#version 150
uniform sampler2D Sampler0;
uniform float Saturation;
uniform float CornerRadius;
in vec2 texCoord;
in vec4 vertexColor;
out vec4 fragColor;
void main() {
    vec4 pixel = texture(Sampler0, texCoord);
    float luminance = dot(pixel.rgb, vec3(0.2126, 0.7152, 0.0722));
    // Muted silver preserves detail and avoids crushing the icon into black.
    vec3 silver = vec3(luminance * 0.65 + 0.16);
    fragColor = vec4(mix(silver, pixel.rgb, Saturation), pixel.a) * vertexColor;
    if (CornerRadius > 0.0) {
        vec2 q = abs(texCoord - 0.5) - vec2(0.5 - CornerRadius);
        float distance = length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - CornerRadius;
        fragColor.a *= 1.0 - smoothstep(-fwidth(distance), fwidth(distance), distance);
    }
}

#version 150
uniform vec4 PanelFill;
uniform vec4 PanelBorder;
uniform vec4 Radius;
uniform vec2 Size;
uniform float BorderThickness;
in vec2 PanelCoord;
out vec4 fragColor;

float panelDistance(vec2 point, vec2 halfSize, vec4 radius) {
    radius.xy = point.x > 0.0 ? radius.xy : radius.wz;
    radius.x = point.y > 0.0 ? radius.x : radius.y;
    vec2 q = abs(point) - halfSize + radius.x;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - radius.x;
}

void main() {
    float distance = panelDistance(Size * 0.5 - PanelCoord, Size * 0.5, Radius);
    float coverage = 1.0 - smoothstep(-0.5, 0.5, distance);
    if (coverage == 0.0) discard;
    if (PanelBorder.a > 0.0 && BorderThickness > 0.0) {
        float inner = 1.0 - smoothstep(-0.5, 0.5, distance + BorderThickness);
        float stroke = (coverage - inner) * PanelBorder.a;
        if (stroke > 0.0) {
            float weight = (coverage - stroke) * PanelFill.a;
            float alpha = weight + stroke;
            fragColor = vec4((PanelFill.rgb * weight + PanelBorder.rgb * stroke) / max(alpha, 0.00001), alpha);
            return;
        }
    }
    fragColor = vec4(PanelFill.rgb, PanelFill.a * coverage);
}

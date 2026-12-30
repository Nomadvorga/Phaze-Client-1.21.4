#version 150
uniform sampler2D Sampler0;
uniform vec4 ColorModulator;
in vec2 texCoord0;
in vec4 vertexColor;
out vec4 fragColor;
void main(){vec4 c=texture(Sampler0,texCoord0);if(c.a==0.0)discard;float g=dot(c.rgb,vec3(.2126,.7152,.0722));c.rgb=mix(vec3(g),c.rgb,vertexColor.r);fragColor=c*vertexColor.a*ColorModulator;}

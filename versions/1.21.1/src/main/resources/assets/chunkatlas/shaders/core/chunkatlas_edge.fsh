#version 150

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform sampler2D Sampler2;

uniform vec4 ColorModulator;

in vec2 texCoord0;
in vec4 vertexColor;
flat in vec4 n0;
flat in vec4 n1;
flat in vec4 n2;
flat in vec4 n3;
flat in vec4 n4;

out vec4 fragColor;

#moj_import <edge.glsl>

void main() {
    vec4 c = edge(texCoord0, vertexColor);
    if (c.a <= 0.0) {
        discard;
    }
    fragColor = c * ColorModulator;
}

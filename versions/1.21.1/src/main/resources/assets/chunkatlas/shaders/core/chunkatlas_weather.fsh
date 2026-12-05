#version 150

#define WEATHER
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
flat in vec4 n5;
flat in vec4 n6;
flat in vec4 n7;
flat in vec4 n8;
flat in vec4 n9;
flat in vec4 n10;
flat in vec4 n11;
flat in vec4 n12;
flat in vec4 n13;

out vec4 fragColor;

#moj_import <live.glsl>
#moj_import <weather.glsl>

void main() {
    vec4 c = weatherDrawn(texCoord0, vertexColor);
    if (c == vec4(0.0)) {
        discard;
    }
    fragColor = c * ColorModulator;
}

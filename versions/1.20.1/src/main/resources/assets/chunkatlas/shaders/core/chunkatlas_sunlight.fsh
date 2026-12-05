#version 150

#define SUNLIGHT
uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform sampler2D Sampler2;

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

out vec4 fragColor;

#moj_import <live.glsl>

void main() {
    rowsFrom = float(int(vertexColor.r * 255.0 + 0.5) - 128) * 16.0;
    ivec2 a = ivec2(gl_FragCoord.xy);
    if (repeats()) {
        enter(a);
    }
    fragColor = sunlight(a);
}

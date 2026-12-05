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

int mask(int x, int z, int c);
int pattern(int x, int z, int c);
float picture(int x, int z, int c);

#moj_import <water.glsl>
#moj_import <live.glsl>
#moj_import <trace.glsl>

void main() {
    if (vertexColor.g > 0.5 && !repeats()) {
        int region = int(vertexColor.r * 255.0 + 0.5);
        fragColor = whole(ivec2(gl_FragCoord.xy), ivec2(region & 15, region >> 4));
        return;
    }
    vec4 c = drawn(texCoord0, vertexColor);
    if (c.a <= 0.0) {
        discard;
    }
    fragColor = c * ColorModulator;
}

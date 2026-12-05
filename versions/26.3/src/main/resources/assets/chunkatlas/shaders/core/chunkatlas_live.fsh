#version 330
#extension GL_ARB_separate_shader_objects : require

#ifndef WHOLE
#include <minecraft:dynamictransforms.glsl>
#endif

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform sampler2D Sampler2;

layout(location = 0) in vec2 texCoord0;
layout(location = 1) in vec4 vertexColor;
layout(location = 2) flat in vec4 n0;
layout(location = 3) flat in vec4 n1;
layout(location = 4) flat in vec4 n2;
layout(location = 5) flat in vec4 n3;
layout(location = 6) flat in vec4 n4;
layout(location = 7) flat in vec4 n5;
layout(location = 8) flat in vec4 n6;
layout(location = 9) flat in vec4 n7;
layout(location = 10) flat in vec4 n8;
layout(location = 11) flat in vec4 n9;
layout(location = 12) flat in vec4 n10;
layout(location = 13) flat in vec4 n11;
layout(location = 14) flat in vec4 n12;
layout(location = 15) flat in vec4 n13;

layout(location = 0) out vec4 fragColor;

int mask(int x, int z, int c);
int pattern(int x, int z, int c);
float picture(int x, int z, int c);

#include <chunkatlas:water.glsl>
#include <chunkatlas:live.glsl>
#include <chunkatlas:trace.glsl>

void main() {
#ifdef WHOLE
    if (repeats()) {
        fragColor = drawn(texCoord0, vertexColor);
        return;
    }
    int region = int(vertexColor.r * 255.0 + 0.5);
    fragColor = whole(ivec2(gl_FragCoord.xy), ivec2(region & 15, region >> 4));
#else
    vec4 c = drawn(texCoord0, vertexColor);
    if (c.a <= 0.0) {
        discard;
    }
    fragColor = c * ColorModulator;
#endif
}

#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform sampler2D Sampler2;

layout(location = 0) in vec2 texCoord0;
layout(location = 1) in vec4 vertexColor;

layout(location = 0) out vec4 fragColor;

int mask(int x, int z, int c) {
    return int(texelFetch(Sampler1, ivec2(x, z), 0)[c] * 255.0 + 0.5);
}

int pattern(int x, int z, int c) {
    return int(texelFetch(Sampler2, ivec2(x & 511, z == 512 ? 512 : z & 511), 0)[c] * 255.0 + 0.5);
}

float picture(int x, int z, int c) {
    return texelFetch(Sampler0, ivec2(x, z), 0)[c];
}

#include <chunkatlas:water.glsl>

void main() {
    int size = textureSize(Sampler1, 0).x;
    ivec2 at = clamp(ivec2(floor(texCoord0 * float(size))), ivec2(0), ivec2(size - 1));
    ivec4 how = ivec4(vertexColor * 255.0 + 0.5);
    if (!move(at.x, at.y, size, how.b, how.r, float(how.g) / 100.0)) {
        discard;
    }
    fragColor = vec4(tone(0), tone(1), tone(2), 1.0) * ColorModulator;
}

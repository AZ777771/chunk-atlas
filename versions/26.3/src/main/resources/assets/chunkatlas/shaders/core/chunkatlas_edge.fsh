#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>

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

layout(location = 0) out vec4 fragColor;

#include <chunkatlas:edge.glsl>

void main() {
    vec4 c = edge(texCoord0, vertexColor);
    if (c.a <= 0.0) {
        discard;
    }
    fragColor = c * ColorModulator;
}

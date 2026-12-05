#version 330
#extension GL_ARB_separate_shader_objects : require

#define SUNLIGHT
#define TRACE
uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform sampler2D Sampler2;
uniform sampler2D Sampler3;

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

layout(location = 0) out vec4 fragColor;

#include <chunkatlas:live.glsl>
#include <chunkatlas:trace.glsl>

void main() {
    rowsFrom = float(int(vertexColor.r * 255.0 + 0.5) - 128) * 16.0;
    int mean = int(vertexColor.b * 255.0 + 0.5) << 8 | int(vertexColor.a * 255.0 + 0.5);
    even = vec3(mean >> 11, mean >> 5 & 63, mean & 31) / vec3(31.0, 63.0, 31.0);
    fragColor = traced(ivec2(gl_FragCoord.xy), int(texCoord0.x + 0.5), int(texCoord0.y + 0.5));
}

#version 330
#extension GL_ARB_separate_shader_objects : require

#ifndef WHOLE
#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>
#endif

uniform sampler2D Sampler2;

layout(location = 0) in vec3 Position;
layout(location = 1) in vec2 UV0;
layout(location = 2) in vec4 Color;

layout(location = 0) out vec2 texCoord0;
layout(location = 1) out vec4 vertexColor;
layout(location = 2) flat out vec4 n0;
layout(location = 3) flat out vec4 n1;
layout(location = 4) flat out vec4 n2;
layout(location = 5) flat out vec4 n3;
layout(location = 6) flat out vec4 n4;
layout(location = 7) flat out vec4 n5;
layout(location = 8) flat out vec4 n6;
layout(location = 9) flat out vec4 n7;
layout(location = 10) flat out vec4 n8;
layout(location = 11) flat out vec4 n9;
layout(location = 12) flat out vec4 n10;
layout(location = 13) flat out vec4 n11;
layout(location = 14) flat out vec4 n12;
layout(location = 15) flat out vec4 n13;

#include <chunkatlas:live_numbers.glsl>

void main() {
#ifdef WHOLE
    gl_Position = vec4(Position.xy, 0.0, 1.0);
#else
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
#endif

    texCoord0 = UV0;
    vertexColor = Color;
    n0 = numbers(0);
    n1 = numbers(1);
    n2 = numbers(2);
    n3 = numbers(3);
    n4 = numbers(4);
    n5 = numbers(5);
    n6 = numbers(6);
    n7 = numbers(7);
    n8 = numbers(8);
    n9 = numbers(9);
    n10 = numbers(10);
    n11 = numbers(11);
    n12 = numbers(12);
    n13 = numbers(13);
}

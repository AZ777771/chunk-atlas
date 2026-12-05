#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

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

#include <chunkatlas:live_numbers.glsl>

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);

    texCoord0 = UV0;
    vertexColor = Color;
    n0 = numbers(0);
    n1 = numbers(1);
    n2 = numbers(2);
    n3 = numbers(3);
    n4 = numbers(4);
}

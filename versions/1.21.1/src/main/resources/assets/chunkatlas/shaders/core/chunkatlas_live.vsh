#version 150

in vec3 Position;
in vec2 UV0;
in vec4 Color;

uniform sampler2D Sampler2;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;

out vec2 texCoord0;
out vec4 vertexColor;
flat out vec4 n0;
flat out vec4 n1;
flat out vec4 n2;
flat out vec4 n3;
flat out vec4 n4;
flat out vec4 n5;
flat out vec4 n6;
flat out vec4 n7;
flat out vec4 n8;
flat out vec4 n9;
flat out vec4 n10;
flat out vec4 n11;
flat out vec4 n12;
flat out vec4 n13;

#moj_import <live_numbers.glsl>

void main() {
    gl_Position = Color.g > 0.5 ? vec4(Position.xy, 0.0, 1.0) : ProjMat * ModelViewMat * vec4(Position, 1.0);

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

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

#moj_import <live_numbers.glsl>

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

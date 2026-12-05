#version 150

#define SUNLIGHT
#define TRACE
uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform sampler2D Sampler2;
uniform sampler2D Sampler3;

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
#moj_import <trace.glsl>

void main() {
    rowsFrom = float(int(vertexColor.r * 255.0 + 0.5) - 128) * 16.0;
    int mean = int(vertexColor.b * 255.0 + 0.5) << 8 | int(vertexColor.a * 255.0 + 0.5);
    even = vec3(mean >> 11, mean >> 5 & 63, mean & 31) / vec3(31.0, 63.0, 31.0);
    fragColor = traced(ivec2(gl_FragCoord.xy), int(texCoord0.x + 0.5), int(texCoord0.y + 0.5));
}

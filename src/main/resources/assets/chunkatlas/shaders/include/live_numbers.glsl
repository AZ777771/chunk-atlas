float number(int i) {
    vec4 t = floor(texelFetch(Sampler2, ivec2(i, 0), 0) * 255.0 + 0.5);
    return t.a * 256.0 + t.b - 32768.0 + (t.g * 256.0 + t.r) / 65536.0;
}

vec4 numbers(int i) {
    return vec4(number(i * 4), number(i * 4 + 1), number(i * 4 + 2), number(i * 4 + 3));
}

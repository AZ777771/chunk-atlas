const float TURN = 0.024543693;

int fromX;
int fromZ;
int lampsAt;
float bright;
float net;
float spray;

int chance(int x, int z, int more) {
    int n = x * 374761393 + z * 668265263 + more * 1274126177;
    n = (n ^ (n >> 13)) * 1274126177;
    return (n ^ (n >> 16)) & 255;
}

float wave(int turn) {
    return sin(float(turn & 255) * TURN);
}

float soft(int hx, int hz, int c) {
    return float(pattern(hx, hz, c)) / 255.0;
}

float waves(int hx, int hz, int step) {
    float h = 0.5 * wave(pattern(hx, hz, 0) - 3 * step) + 0.4 * wave(pattern(hx, hz, 1) - 4 * step)
        + 0.2 * wave(pattern(hx * 2 + 101, hz * 2 + 37, 1) - 6 * step) + 0.12 * wave(pattern(hx * 2 + 211, hz * 2 + 89, 0) - 7 * step);
    return clamp(h * clamp((soft(hx / 3 + 57, hz / 3 + 190, 3) - 0.2) * 2.4, 0.15, 1.3), -1.0, 1.0);
}

float web(float x, float z, float t) {
    float a = sin(x * 440.0 + sin(z * 342.0 + t) * 1.3 + t);
    float b = sin(z * 489.0 + sin(x * 391.0 - t) * 1.3 - t);
    float c = sin((x + z) * 303.0 + sin((x - z) * 244.0 + 2.0 * t) * 1.1);
    return max(0.0, (1.0 - abs(a + b + c) / 3.0 - 0.78) / 0.22);
}

float surf(int hx, int hz, int step, float d) {
    if (d > 9.5) {
        return 0.0;
    }
    float uneven = soft(hx, hz, 2);
    d -= 0.5 + (uneven - 0.35) * 1.1;
    float along = soft(hx, hz, 3);
    if (d < 0.8 + 0.4 * wave(int(along * 512.0) + 4 * step)) {
        return 0.65;
    }
    float spots = soft(hx + 133, hz + 71, 2);
    float white = 0.0;
    for (int k = 0; k < 2; k++) {
        float f = fract(float(step * 3 + k * 128) / 256.0 + along * 1.6);
        float line = 7.5 * (1.0 - f) + 0.9;
        if (abs(d - line) < 0.3 + 0.35 * f && spots > 0.62 - 0.38 * f) {
            white = max(white, 0.2 + 0.55 * f);
        }
    }
    return white;
}

bool water(int x, int z, int size) {
    return x >= 0 && z >= 0 && x < size && z < size && (mask(x, z, 0) & 15) == 1;
}

bool move(int x, int z, int size, int place, int step, float strength) {
    int kind = mask(x, z, 0);
    if ((kind & 15) != 1 && (kind & 15) != 2 || strength <= 0.0) {
        return false;
    }
    lampsAt = kind >> 4;
    fromX = x;
    fromZ = z;
    bright = 0.0;
    net = 0.0;
    spray = 0.0;
    int wide = 1024 / size;
    int hx = place % 6 * 1024 + x * wide;
    int hz = place / 6 * 1024 + z * wide;
    if ((kind & 15) == 2) {
        int strand = (hz - step * wide + chance(hx, 7, 0)) & 15;
        spray = (strand < 2 ? 0.65 : strand < 5 ? 0.3 : strand < 7 ? 0.1 : 0.0) * min(1.0, strength);
        bright = strand > 11 ? -0.12 * strength : 0.0;
        return true;
    }
    int more = mask(x, z, 3);
    bool sun = (more & 1) == 1;
    float open = float((more >> 1) & 15);
    float shore = float(mask(x, z, 1)) / 8.0;
    float depth = float(mask(x, z, 2)) / 4.0;
    float h = waves(hx, hz, step) * clamp(0.35 + open / 14.0, 0.35, 1.0);
    float band = floor(h * 5.0 + 0.5) / 5.0;
    bright = strength * (band > 0.0 ? band * 0.28 : band * 0.16);
    int sway = int(floor(h * 1.6 * strength + 0.5));
    if (sway != 0 && water(x + sway, z - sway, size)) {
        fromX = x + sway;
        fromZ = z - sway;
    }
    if (depth < 4.0) {
        net = min(0.6, strength * web(float(hx | 1) * TURN / 24.0, float(hz | 1) * TURN / 24.0, float(step * 2) * TURN) * (1.0 - depth / 4.0) * (sun ? 0.4 : 0.1));
    }
    if (sun && band > 0.5 && chance(hx, hz, (step + chance(hx, hz, 1) & 255) >> 2) > 247) {
        spray = 0.85 * min(1.0, strength);
    }
    spray = max(spray, surf(hx | 1, hz | 1, step, shore) * clamp((open - 1.0) / 9.0, 0.0, 1.0) * min(1.0, strength * 0.8));
    return true;
}

float light(int c) {
    float lamp = float(lampsAt) / 15.0;
    return min(1.0, float(pattern(0, 512, c)) / 255.0 + lamp * sqrt(lamp) * 1.2 * float(pattern(1, 512, c)) / 255.0);
}

float tone(int c) {
    float v = picture(fromX, fromZ, c);
    float white = light(c);
    v = v * (1.0 + bright) + max(0.0, bright) * 0.12 * white;
    v = mix(v, (c == 0 ? 1.0 : c == 1 ? 0.985 : 0.82) * white, net);
    return clamp(mix(v, (c == 0 ? 0.98 : c == 1 ? 0.99 : 0.96) * white, spray), 0.0, 1.0);
}

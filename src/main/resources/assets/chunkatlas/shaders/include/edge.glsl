const float SEA = 63.0;
const int BEYOND = 0;
const int FRAY = 1;
const int LINE = 2;
const int SHADOW = 4;
const int BAND = 6;
const int BANDS = 6;
const int LIGHT = 12;

float cellBlocks() { return n0.x; }
float grid() { return n0.y; }
float lean() { return n0.z; }
bool above() { return (int(n0.w + 0.5) & 1) != 0; }
bool bedsOnly() { return (int(n0.w + 0.5) & 2) != 0; }
bool gaps() { return (int(n0.w + 0.5) & 4) != 0; }
float reach() { return n1.x; }
float line() { return n1.y; }
float lines() { return max(n1.y, n3.w); }
float frayed() { return n1.z; }
float until(int band) { return band < 4 ? n2[band] : n3[band - 4]; }
vec2 thrown(int shadow) { return shadow == 0 ? n4.xy : n4.zw; }

vec4 drawn = vec4(0.0);

void lay(vec4 c) {
    drawn = drawn * (1.0 - c.a) + vec4(c.rgb, 1.0) * c.a;
}

ivec4 told(int which, int part) {
    return ivec4(texelFetch(Sampler2, ivec2(20 + which * 4 + part, 0), 0) * 255.0 + 0.5);
}

vec4 paint(int which, vec2 p) {
    vec4 c = texelFetch(Sampler2, ivec2(20 + which * 4, 0), 0);
    ivec4 a = told(which, 1);
    if (a.g != 0) {
        ivec4 b = told(which, 2);
        ivec4 m = told(which, 3);
        c *= texelFetch(Sampler2, ivec2(b.r | b.g << 8, b.b | b.a << 8) + (ivec2(floor(p / grid())) + m.rg) % (a.ba + 1), 0);
    }
    return c;
}

vec3 cell(ivec2 c) {
    c = clamp(c, ivec2(0), ivec2(n3.z + 0.5, n1.w + 0.5) - 1);
    vec3 t = floor(texelFetch(Sampler2, ivec2(c.x, c.y + 1), 0).rgb * 255.0 + 0.5);
    return vec3(t.xy - 128.0, t.z / 255.0);
}

float state;

float inside(vec2 p, float most, float beyond) {
    float size = cellBlocks();
    p = floor(p);
    ivec2 c = ivec2(floor(p / size));
    vec3 here = cell(c);
    bool known = here.z > 0.25;
    float side = known ? 1.0 : -1.0;
    state = here.z;
    if ((max(abs(here.x), abs(here.y)) - 1.0) * size >= (known ? most : beyond)) {
        return side * 1000.0;
    }
    float best = 1.0e9;
    for (int k = 0; k < 9; k++) {
        ivec2 n = c + ivec2(k % 3 - 1, k / 3 - 1);
        vec3 t = k == 4 ? here : cell(n);
        bool same = (t.z > 0.25) == known;
        if (same && t.x > 126.0) {
            continue;
        }
        vec2 low = (vec2(n) + (same ? t.xy : vec2(0.0))) * size;
        vec2 d = max(low - p, 0.0) - max(p - low - size + 1.0, 0.0);
        best = min(best, dot(d, d));
    }
    return sqrt(best) * side;
}

bool gap(vec2 p) {
    float size = cellBlocks();
    ivec2 c = ivec2(floor(p / size));
    int most = int(ceil(257.0 * lean() / size));
    for (int k = 1; k <= most; k++) {
        if (cell(c + ivec2(0, k)).z < 0.25) {
            return true;
        }
    }
    return false;
}

float left(vec2 p, float e) {
    return frayed() > 0.0 && e > 0.0 && e < 999.0 ? e - (1.0 - paint(FRAY, p).g) * frayed() : e;
}

float bright(vec3 c) {
    return dot(c, vec3(0.3, 0.59, 0.11));
}

int side() { return textureSize(Sampler0, 0).x; }
float wide() { return 512.0 / float(side()); }

ivec4 at(ivec2 a) {
    int n = side();
    a = clamp(a, ivec2(0), ivec2(n - 1));
    return ivec4(texelFetch(Sampler0, ivec2(a.x, a.y + n), 0) * 255.0 + 0.5);
}

bool isWet(ivec4 d) { return d.b != 0; }

float tall(ivec4 d) {
    return isWet(d) ? float((d.r | d.g << 8) & 511) - 128.0 : float(d.r | d.g << 8) / 16.0 - 128.0;
}

vec3 landAt(ivec2 a, ivec4 d, bool sunny) {
    vec3 c = texelFetch(Sampler0, a, 0).rgb;
    if (d == ivec4(0)) {
        return c;
    }
    if (isWet(d)) {
        c = bedsOnly() ? mix(c, vec3(0.24, 0.45, 0.86), 1.0 - 0.6 * exp(-float(d.b) / 4.0 * 0.4)) : c;
    } else if ((d.a & 32) != 0) {
        c *= 0.8;
    }
    if (sunny) {
        c *= mix(0.6, 1.0, texelFetch(Sampler1, min(a, textureSize(Sampler1, 0) - 1), 0).r);
    }
    return c;
}

vec4 edge(vec2 uv, vec4 how) {
    ivec3 has = ivec3(how.rgb * 255.0 + 0.5);
    vec2 region = vec2(has.xy) * 512.0;
    vec2 from = uv * 512.0;
    ivec2 a = ivec2(0);
    ivec4 d = ivec4(0);
    bool land = false;
    if (has.z > 0) {
        a = clamp(ivec2(floor(uv * float(side()))), ivec2(0), ivec2(side() - 1));
        land = texelFetch(Sampler0, a, 0).a > 0.5;
        if (land && (has.z & 2) != 0) {
            d = at(a);
        }
    }
    vec2 p = from;
    if (d != ivec4(0) && !above()) {
        p = (vec2(a) + vec2(0.5, 0.25)) * wide();
        p.y += (tall(d) - SEA) * lean();
    }
    float g = grid();
    p = (floor(p / g) + 0.5) * g + region;
    float e = inside(p, reach(), lines() + 1.0);
    if (!land && state > 0.25 && state < 0.75) {
        e = -1000.0;
    }
    float l = e > 0.0 && has.z > 0 && !land && gaps() && gap(p) ? -1.0 : left(p, e);
    if (l <= 0.0) {
        lay(paint(BEYOND, p));
        if (e <= 0.0 && !land && -e < lines() + 0.5) {
            lay(paint(-e < line() + 0.5 ? LINE : LINE + 1, p));
        }
    } else if (e <= reach()) {
        for (int i = 1; i >= 0; i--) {
            vec2 way = thrown(i);
            if (way != vec2(0.0)) {
                vec2 q = p - way;
                float o = inside(q, frayed() + 1.0, 0.0);
                if (!(state > 0.25 && state < 0.75) && left(q, o) <= 0.0) {
                    lay(paint(SHADOW + i, p));
                }
            }
        }
        int band = 0;
        while (band < BANDS && l > until(band)) {
            band++;
        }
        if (band < BANDS) {
            vec4 c = paint(BAND + band, p);
            int does = told(BAND + band, 1).r;
            if (does != 0 && land) {
                vec3 below = landAt(a, d, (has.z & 4) != 0) * texelFetch(Sampler2, ivec2(20 + LIGHT * 4, 0), 0).rgb;
                c.rgb = does == 1 ? below * c.rgb : does == 2 ? min(c.rgb * (0.4 + floor(min(bright(below) * 1.3, 0.99) * 6.0) / 5.0 * 0.75), 1.0) : mix(below, c.rgb, 0.6);
            }
            if (does == 0 || land) {
                lay(c);
            }
        }
    }
    return drawn.a <= 0.001 ? vec4(0.0) : vec4(clamp(drawn.rgb / drawn.a, 0.0, 1.0), drawn.a);
}

const float WORLD = 8192.0;
const float SEA = 63.0;
const float THICK = 4.0;
const float CELL = 12.0;

vec3 toSun() { return vec3(n0.xyz); }
float lean() { return n0.w; }
vec3 sunLight() { return n1.xyz; }
float clock() { return n1.w; }
vec3 shadeLight() { return n2.xyz; }
float waterMoves() { return n2.w; }
vec3 rimLight() { return n3.xyz; }
float windBlows() { return n3.w; }
vec3 deepWater() { return n4.xyz; }
float cloudsWent() { return n4.w; }
vec3 middleWater() { return n5.xyz; }
float sunShines() { return n5.w; }
vec3 shallowWater() { return n6.xyz; }
float saturation() { return n6.w; }
vec3 mistColour() { return n7.xyz; }
float contrast() { return n7.w; }
vec3 lampLight() { return n8.xyz; }
float brightness() { return n8.w; }
vec3 skyColour() { return n9.xyz; }
float lamps() { return n9.w; }
float mist() { return n10.x; }
float foam() { return n10.y; }
float glints() { return n10.z; }
float rounds() { return n10.w; }
float bed() { return n11.x; }
float cloudShadows() { return n11.y; }
float pale() { return n11.z; }
float sky() { return n11.w; }
float clouds() { return n12.x; }

bool own() { return n12.y > 0.5; }
vec3 shadeLeaves() { return n2.xyz; }
vec3 moonLight() { return n3.xyz; }
float wallLight() { return n4.x; }
float leafWallLight() { return n4.y; }
float sunOnWalls() { return n4.z; }
float waterShade() { return n5.x; }
float glowShade() { return n5.y; }
bool wallsInSun() { return n5.z > 0.5; }
float depths() { return fract(n5.z) * 2.5; }
float night() { return n6.x; }
float brightest() { return n6.y; }
float curve() { return n6.z; }
bool hazed() { return n6.w > 0.5; }
float hazeTop() { return n7.x; }
float hazeRise() { return n7.y; }
float hazeOnLamps() { return n7.z; }
bool aired() { return n7.w > 0.5; }
vec3 skyGlow() { return n9.xyz; }
float skyGlows() { return n8.w; }
int waterStep() { return int(n9.w + 0.5); }
vec3 bedShows() { return n10.xyz; }
float lowShades() { return n11.x; }
float sunnyEdges() { return n11.z; }
float darker() { return fract(n10.w); }
float overcast() { return floor(n10.w) / 1000.0; }
bool paintedLeaves() { return n12.z > 0.5; }
float moonOnWater() { return n11.w; }

bool game() { return n12.z > 0.5 && n12.y < 0.5; }
vec3 skyLight() { return n1.xyz; }
vec3 warmSun() { return n2.xyz; }
float shadeLeft() { return n3.x; }
float lightNet() { return n3.y; }
float clearer() { return n3.z; }
vec3 cloudColour() { return n4.xyz; }
float skyOnWater() { return n5.x; }

float paths() { return (n12.y - floor(n12.y)) * 2.5; }
float mirrors() { return mod(fract(n12.z), 0.25) * 5.0; }

float hash(vec2 p) {
    p = fract(p * vec2(0.1031, 0.1030));
    p += dot(p, p.yx + 33.33);
    return fract((p.x + p.y) * p.x * 40.0);
}

float noise(vec2 p, vec2 wide) {
    vec2 i = floor(p);
    vec2 f = p - i;
    f = f * f * (3.0 - 2.0 * f);
    vec2 a = mod(i, wide);
    vec2 b = mod(i + 1.0, wide);
    return mix(mix(hash(a), hash(vec2(b.x, a.y)), f.x), mix(hash(vec2(a.x, b.y)), hash(b), f.x), f.y);
}

float noise(vec2 p, vec2 f, vec2 by, float across) {
    f = floor(f * 1024.0 + 0.5) / 1024.0;
    return noise(p * f + by, f * across);
}

float noise(vec2 p, vec2 f, vec2 by) {
    return noise(p, f, by, WORLD);
}

bool repeats() { return n12.w < -0.5; }
ivec2 corner = ivec2(0);

int side() { return repeats() ? 512 >> int(-n12.w - 0.5) : textureSize(Sampler0, 0).x; }

ivec2 stored(ivec2 a) { return repeats() ? (corner + a) & (textureSize(Sampler0, 0).x - 1) : a; }

vec4 fetch(ivec2 a) { return texelFetch(Sampler0, stored(a), 0); }

ivec2 enter(inout ivec2 a) {
    ivec2 on = a / side();
    corner = on * side();
    a -= corner;
    return on;
}

float wide() { return 512.0 / float(side()); }

ivec4 at(ivec2 a) {
    int n = side();
    a = stored(clamp(a, ivec2(0), ivec2(n - 1)));
    return ivec4(texelFetch(Sampler0, ivec2(a.x, a.y + textureSize(Sampler0, 0).x), 0) * 255.0 + 0.5);
}

bool isWet(ivec4 d) { return d.b != 0; }
bool isWall(ivec4 d) { return d.b == 0 && (d.a & 32) != 0; }
bool isSunny(ivec4 d) { return d.b == 0 && (d.a & 128) != 0; }
bool isLeaf(ivec4 d) { return d.b == 0 && (d.a & 16) != 0; }

float tall(ivec4 d) {
    return isWet(d) ? float((d.r | d.g << 8) & 511) - 128.0 : float(d.r | d.g << 8) / 16.0 - 128.0;
}

vec2 place(ivec2 a, float y) {
    float w = wide();
    return vec2((float(a.x) + 0.5) * w, (float(a.y) + 0.25) * w + (y - SEA) * lean());
}

#ifndef SUNLIGHT

float shows(float w) { return max(w, floor(n13.x) * 0.5); }
float shows() { return shows(wide()); }

float sized = 1.0;

float grid(float w) {
    float g = max(floor(n13.y) / 8.0, w);
    return max((shows(w) > g ? g * 2.0 : g) * sized, w);
}

float grid() { return grid(wide()); }

#endif

#ifdef SUNLIGHT

float rowsFrom;
float cell;

vec2 columnOf(vec2 p) { return repeats() ? p / cell : vec2(p.x + 64.0, p.y - rowsFrom) / cell; }

ivec4 columnAt(ivec2 c) {
    ivec2 n = textureSize(Sampler1, 0);
    if (repeats()) {
        c = (corner * (n.x / textureSize(Sampler0, 0).x) + c) & (n - 1);
    } else if (c.x < 0 || c.y < 0 || c.x >= n.x || c.y >= n.y) {
        return ivec4(0);
    }
    return ivec4(texelFetch(Sampler1, c, 0) * 255.0 + 0.5);
}

float high(vec2 p, float unknown) {
    if (repeats()) {
        ivec4 t = columnAt(ivec2(floor(columnOf(p))));
        return t.r + t.g == 0 ? unknown : float(t.r | t.g << 8) / 16.0 - 128.0;
    }
    ivec2 c = ivec2(floor(vec2(p.x + 64.0, p.y - rowsFrom) / cell));
    ivec2 n = textureSize(Sampler1, 0);
    if (c.x < 0 || c.y < 0 || c.x >= n.x * 2 || c.y >= n.y) {
        return unknown;
    }
    ivec4 t = ivec4(texelFetch(Sampler1, ivec2(c.x >> 1, c.y), 0) * 255.0 + 0.5);
    int v = (c.x & 1) == 0 ? t.r | t.g << 8 : t.b | t.a << 8;
    v &= paths() > 0.0 ? 0x7FFF : 0xFFFF;
    return v == 0 ? unknown : float(v) / 16.0 - 128.0;
}

float ownShaded(vec3 p, bool wall) {
    vec3 s = toSun();
    float flatly = length(s.xz);
    if (sunShines() < 0.5 || flatly < 0.001) {
        return 0.0;
    }
    vec2 d = s.xz / flatly;
    float up = s.y / flatly;
    if (wall) {
        p.z = floor(p.z / cell + 0.5) * cell + 0.001;
    }
    vec2 from = columnOf(p.xz);
    ivec2 c = ivec2(floor(from));
    ivec2 way = ivec2(d.x < 0.0 ? -1 : 1, d.y < 0.0 ? -1 : 1);
    vec2 each = 1.0 / max(abs(d), 0.0001);
    vec2 next = (vec2(c + max(way, ivec2(0))) - from) * vec2(way) * each;
    float at = 0.0;
    for (int i = 0; i < 96 && at * cell < 64.0; i++) {
        float out1 = min(next.x, next.y);
        float y = p.y + up * at * cell + 0.02 + (cell - 1.0) * 0.5;
        ivec4 t = columnAt(c);
        float top = float(t.r | t.g << 8) / 16.0 - 128.0;
        if (i > 0 && top - float(t.a) - lowShades() > y || t.b > 0 && top > y && top - float(t.b) < p.y + up * out1 * cell) {
            return 1.0;
        }
        if (next.x < next.y) {
            next.x += each.x;
            c.x += way.x;
        } else {
            next.y += each.y;
            c.y += way.y;
        }
        at = out1;
    }
    return 0.0;
}

float ownHigh(vec2 p, float unknown) {
    ivec4 t = columnAt(ivec2(floor(columnOf(p))));
    return t.r + t.g == 0 ? unknown : float(t.r | t.g << 8) / 16.0 - 128.0;
}

float allLit(vec2 p, float y) {
    vec2 q = floor(p);
    for (int i = 0; i < 4; i++) {
        if (ownShaded(vec3(q.x + 0.25 + 0.5 * float(i & 1), y, q.y + 0.25 + 0.5 * float(i >> 1)), false) > 0.5) {
            return 0.0;
        }
    }
    return 1.0;
}

float shaded(vec3 p, bool wall) {
    if (sunShines() < 0.5) {
        return 1.0;
    }
    vec3 s = toSun();
    float flatly = length(s.xz);
    if (flatly < 0.001) {
        return 0.0;
    }
    vec2 d = s.xz / flatly;
    float up = s.y / flatly;
    float t = wall ? 0.55 : 0.3;
    for (int i = 0; i < 72 && t < 64.0; i++) {
        float y = p.y + up * t;
        if (y > 322.0) {
            break;
        }
        if (high(p.xz + d * t, -1000.0) > y + 0.02) {
            return 1.0;
        }
        t += max(cell * 0.5, t < 10.0 ? 0.5 : 1.0);
    }
    return 0.0;
}

vec4 sunlight(ivec2 a) {
    ivec4 d = at(a);
    if (d == ivec4(0)) {
        return vec4(1.0, 0.0, 0.5, 1.0);
    }
    float w = wide();
    cell = max(1.0, w);
    float y = tall(d);
    vec2 p = place(a, y);
    bool wall = isWall(d);
    if (own()) {
        if (w > 1.5) {
            cell = repeats() ? w * float(textureSize(Sampler0, 0).x) / float(textureSize(Sampler1, 0).x) : 640.0 / float(textureSize(Sampler1, 0).x);
            float dark = 0.0;
            for (int i = 0; i < 4; i++) {
                vec2 q = p + (vec2(i & 1, i >> 1) - 0.5) * 0.5 * w;
                dark += ownShaded(vec3(q.x, isWet(d) ? y : ownHigh(q, y), q.y), false) * 0.25;
            }
            return vec4(1.0 - dark, 1.0 - dark, 0.5, 1.0);
        }
        float bright = isSunny(d) ? allLit(p, y) : 0.0;
        p.y += w < 0.75 ? 0.25 * w : 0.0;
        return vec4(1.0 - ownShaded(vec3(p.x, y, p.y), wall), bright, 0.5, 1.0);
    }
    float lit = 1.0 - shaded(vec3(p.x, y, p.y), wall);
    if (isWet(d)) {
        return vec4(lit, 0.0, 0.5, 1.0);
    }
    bool leaf = isLeaf(d);
    vec2 to = vec2(toSun().x < 0.0 ? -1.0 : 1.0, toSun().z < 0.0 ? -1.0 : 1.0);
    float edge = 0.0;
    float left = 1.0;
    if (!wall) {
        float beside = max(0.27, w * 0.52);
        float faint = min(1.0, 0.5 / w);
        if (y - high(p + vec2(to.x * beside, 0.0), y) > 0.6) {
            edge = 1.0;
        }
        if (y - high(p + vec2(0.0, to.y * beside), y) > 0.6) {
            edge = max(edge, 0.8);
        }
        if (high(p, y) - y > 0.2) {
            edge = 0.0;
        }
        edge *= faint;
        if (high(p - vec2(to.x * max(0.3, w * 0.52), 0.0), y) < y - 0.6) {
            left -= 0.16 * faint;
        }
        float foot = max(0.4, w * 0.52);
        float n = max(high(p + vec2(0.0, -max(0.5, w * 0.52)), y), max(high(p + vec2(foot, 0.0), y), high(p - vec2(foot, 0.0), y))) - y;
        if (n > 0.6) {
            left *= 1.0 - (leaf ? 0.1 : 0.28) * faint;
        }
    }
    vec2 s = length(toSun().xz) < 0.001 ? vec2(0.0) : normalize(toSun().xz);
    float near = max(1.1, cell * 1.02);
    vec2 n1 = vec2(high(p + vec2(near, 0.0), y) - high(p - vec2(near, 0.0), y), high(p + vec2(0.0, near), y) - high(p - vec2(0.0, near), y)) * 1.1 / near;
    float far = max(7.0, cell * 1.02);
    vec2 n2 = vec2(high(p + vec2(far, 0.0), y) - high(p - vec2(far, 0.0), y), high(p + vec2(0.0, far), y) - high(p - vec2(0.0, far), y)) * 7.0 / far;
    float f1 = -dot(clamp(n1, -3.0, 3.0), s) / 3.0;
    float f2 = -dot(clamp(n2, -9.0, 9.0), s) / 9.0;
    float f = clamp(f1 * (leaf ? 0.8 : 0.55) + (leaf ? 0.0 : f2 * 0.5), -1.0, 1.0);
    f = floor(f * 5.0 + 0.5) / 5.0;
    return vec4(lit, edge, f * 0.5 + 0.5, left);
}

#elif !defined(WEATHER)

vec4 pathLight(ivec2 a, ivec4 d, inout vec4 sun);
vec3 mirrored(vec3 c, ivec2 a, ivec4 d, vec2 base, vec3 all, bool shown);

float waves() { return fract(n13.x); }
float shoreLines() { return fract(n13.y); }
float shimmer() { return fract(n13.z) * 4.0; }
float nextSize() { return floor(n13.z) / 1000.0; }
float cloudsAt() { return n13.w; }

void sizeAt(vec2 p) {
    float next = nextSize();
    if (next != 0.0) {
        float big = grid() * (next > 0.0 ? 2.0 : 1.0);
        sized = hash(floor(p / big)) < abs(next) ? (next > 0.0 ? 2.0 : 0.5) : 1.0;
    }
}

vec2 middle(vec2 p) {
    return (floor(p / grid()) + 0.5) * grid();
}

float beat() { return floor(clock() * 8.0) / 8.0; }

ivec2 first(ivec2 a, vec2 p) {
    return a - ivec2(mod(p, grid()) / wide());
}

float inSteps(float v) {
    return v < 0.1 ? 0.0 : v < 0.32 ? 0.22 : v < 0.55 ? 0.45 : 0.7;
}

float cloud(vec2 p) {
    int level = clamp(int(ceil(log2(shows() / CELL))) + 1, 0, 7);
    ivec2 c = (ivec2(floor(vec2(p.x + floor(cloudsWent() / grid()) * grid(), p.y) / CELL)) & ivec2(255)) >> level;
    return texelFetch(Sampler2, ivec2(level == 0 ? c.x : 256 + c.x, 513 + c.y + (level == 0 ? 0 : 256 - (512 >> level))), 0).r;
}

float flicker(vec2 p) {
    float a = noise(middle(p), vec2(0.16), vec2(0.0)) * 25.0;
    float t = beat();
    float f = 0.11 * sin(t * 5.3 + a) + 0.07 * sin(t * 9.1 + a * 1.7) + 0.06 * sin(t * 2.3 + a * 0.6);
    return 1.0 + shimmer() * (f > 0.06 ? 0.14 : f < -0.06 ? -0.14 : 0.0);
}

float shoreOf(ivec4 d) {
    if (own()) {
        int near = d.g >> 1 & 63;
        return (d.a & 16) != 0 ? -1.0 : near < 40 ? float(near) / 4.0 : 10.0 + float((near - 40) * 16 + (d.g >> 7 | (d.a >> 5) << 1)) / 16.0;
    }
    return (d.g & 128) != 0 || (d.a & 16) != 0 ? -1.0 : float(d.g >> 3 & 15 | (d.a >> 5) << 4) / 5.0;
}

void layer(inout vec2 p, inout vec3 sum, float t, vec2 many, float quick, vec2 way, float much, vec2 drawn) {
    float x = 6.2831853 * fract(dot(many, p) + quick * t);
    float h = 0.5 + 0.5 * sin(x);
    float d = h * cos(x);
    sum += vec3(way * d, much * h * h);
    p -= drawn * d;
}

vec3 waveAt(vec2 p) {
    vec3 sum = vec3(0.0);
    float t = beat() / WORLD;
    p *= (grid() > 1.5 ? 0.5 : 1.0) / WORLD;
    layer(p, sum, t, vec2(76.0, 228.0), 717.0, vec2(0.0800, 0.2401), 0.2531, vec2(78.947e-6, 236.842e-6));
    layer(p, sum, t, vec2(-270.0, 146.0), 803.0, vec2(-0.1781, 0.0963), 0.2025, vec2(-137.556e-6, 74.382e-6));
    layer(p, sum, t, vec2(-242.0, -304.0), 899.0, vec2(-0.1009, -0.1267), 0.1620, vec2(-61.550e-6, -77.319e-6));
    layer(p, sum, t, vec2(328.0, -368.0), 1007.0, vec2(0.0862, -0.0967), 0.1296, vec2(41.464e-6, -46.521e-6));
    layer(p, sum, t, vec2(534.0, 328.0), 1128.0, vec2(0.0883, 0.0543), 0.1037, vec2(33.415e-6, 20.525e-6));
    layer(p, sum, t, vec2(-294.0, 740.0), 1263.0, vec2(-0.0306, 0.0771), 0.0829, vec2(-9.117e-6, 22.947e-6));
    layer(p, sum, t, vec2(-990.0, -204.0), 1415.0, vec2(-0.0650, -0.0134), 0.0663, vec2(-15.240e-6, -3.140e-6));
    return sum;
}

vec3 waved(vec3 c, vec3 white, vec2 p, float far, float lit, float curved) {
    if (waves() <= 0.0 || far < 0.0 || shows() > 2.5) {
        return c;
    }
    vec3 w = waveAt(p);
    vec2 q = p * 6.2831853 / WORLD;
    float much = (0.92 + 0.3 * sin(dot(q, vec2(43.0, 71.0)) + 1.6 * sin(dot(q, vec2(-97.0, 38.0))))) * min(1.0, 0.4 + far * 0.1);
    float v = ((w.z - 0.33) * 0.9 - dot(w.xy, vec2(-0.96, 0.28))) * much;
    float s = floor(clamp(v * 6.0, -2.0, 2.0) + 0.5);
    vec3 tone = s < -1.5 ? vec3(0.74, 0.79, 0.87) : s < -0.5 ? vec3(0.87, 0.9, 0.94) : s < 0.5 ? vec3(1.0) : s < 1.5 ? vec3(1.16, 1.12, 1.07) : vec3(1.34, 1.25, 1.14);
    c *= pow(mix(vec3(1.0), tone, waves()), vec3(curved));
    return v > 0.41 ? mix(c, white * vec3(0.98, 0.99, 0.97), pow((v > 0.48 ? 0.8 : 0.35) * waves() * mix(0.3, 1.0, lit), curved)) : c;
}

vec3 deepened(vec3 c, vec3 white, vec2 p, float deep) {
    float down = floor(deep + (hash(mod(floor(p / grid()), WORLD / grid()) + 6.0) - 0.5) * 0.9);
    vec3 left = exp(-max(down, 0.0) * vec3(0.34, 0.085, 0.045)) * vec3(0.5, 0.58, 0.62);
    vec3 o = mix(c * vec3(0.62, 1.12, 1.06), min(c * vec3(0.95, 1.5, 1.05) + white * vec3(0.02, 0.08, 0.09), white), left);
    return mix(c, o, depths());
}

float shoreOn(vec2 p, float far, float open) {
    if (shoreLines() < 0.1 || far < 0.0 || far > 9.5) {
        return 0.0;
    }
    int tick = own() ? waterStep() : int(mod(floor(clock() * 8.0), 256.0));
    return inSteps(surf(int(p.x * 2.0), int(p.y * 2.0), tick, far) * clamp((open - 1.0) / 9.0, 0.0, 1.0) * shoreLines());
}

vec4 sunAt(ivec2 a) {
    return texelFetch(Sampler1, stored(a), 0);
}

ivec2 other(ivec2 a, ivec2 b, ivec4 d, float y) {
    if (b == a || b.x < 0 || b.y < 0 || b.x >= side() || b.y >= side()) {
        return a;
    }
    ivec4 e = at(b);
    return isWet(e) == isWet(d) && e != ivec4(0) && abs(tall(e) - y) < 1.6 ? b : a;
}

float step16(float l) {
    return l / (4.0 - 3.0 * l);
}

float gameLight(float sky, float lamp, float tint) {
    float near = 2.0 * lamp - 1.0;
    return clamp(0.0392 + sky + mix(tint, 1.0, 0.9 * near * near) * step16(lamp) * 1.4, 0.0, 1.0);
}

float brightened(float most) {
    float i = 1.0 - most;
    return mix(1.0, (1.0 - i * i * i * i) / max(most, 0.001), 0.5);
}

float sunToSouth(float up, float south) {
    return clamp(south / max(up, 0.2) * 2.0 + 0.1, 0.0, 1.0);
}

vec3 gameLight(float share, float lamp) {
    vec3 s = skyLight() * share;
    vec3 l = vec3(gameLight(s.r, lamp, 1.0), gameLight(s.g, lamp, 0.847), gameLight(s.b, lamp, 0.549));
    return l * brightened(max(l.r, max(l.g, l.b)));
}

ivec2 square(ivec2 a, int second) {
    int n = side();
    int many = min(128, n);
    ivec2 q = stored(a) / (n / many);
    if (repeats()) {
        n = textureSize(Sampler0, 0).x;
        return ivec2(q.x, n * 2 + q.y + second * (n / side() * many));
    }
    int i = (q.y * many + q.x) * 2 + second;
    return ivec2(i % n, n * 2 + i / n);
}

float deepAt(ivec2 a, vec2 p, ivec4 d) {
    ivec4 e = at(first(a, p));
    return float((isWet(e) ? e : d).b) / 4.0;
}

float caustics(vec2 p, float tick, float deep) {
    p = middle(p);
    float e = abs(noise(p, vec2(0.15625), vec2(tick * 0.125, -tick * 0.0625)) - 0.5) + abs(noise(p, vec2(0.1875), vec2(-tick * 0.125, 7.0)) - 0.5);
    return (e < 0.1 ? 1.0 : e < 0.17 ? 0.45 : 0.0) * (deep < 0.35 ? 0.85 : deep < 0.7 ? 0.5 : 0.2);
}

vec3 foamOf(vec3 c, ivec4 d, vec2 p, vec3 all, float tick) {
    float near = float(d.g >> 1 & 3);
    if (near > 0.0 && foam() > 0.0) {
        float run = waterMoves() > 0.0 ? sin(tick * 0.9 + noise(middle(p), vec2(0.25), vec2(0.0)) * 7.0) : 0.0;
        float band = near < 1.5 ? 1.0 : step(abs(near - 2.2 - run * 0.9), 0.5) * step(0.35, noise(middle(p), vec2(0.8), vec2(tick * 0.15)));
        c = mix(c, all * vec3(0.9, 0.95, 1.0), band * foam());
    }
    return c;
}

vec3 runningOf(vec3 c, ivec4 d, vec2 p, vec3 all, float tick) {
    int runs = (d.g & 128) != 0 ? d.g >> 3 & 15 : 0;
    if (runs > 0 && wide() < 0.75) {
        p = middle(p);
        int e = runs - 1;
        bool slant = (e & 1) == 1;
        vec2 v = vec2(e == 2 || e == 6 ? 0.0 : e > 2 && e < 6 ? -1.0 : 1.0, e == 0 || e == 4 ? 0.0 : e > 4 ? -1.0 : 1.0);
        float line = floor(dot(p, vec2(-v.y, v.x)) * (slant ? 0.75 : 1.0));
        float strand = fract(dot(p, v) * (slant ? 0.09375 : 0.125) - tick * 0.5 + hash(vec2(mod(line, slant ? WORLD * 0.75 : WORLD), 11.0)));
        c = mix(c, all * vec3(0.9, 0.95, 1.0), (strand < 0.15 ? 0.32 : strand < 0.4 ? 0.14 : 0.0) * max(0.5, min(1.0, waterMoves())));
    }
    return c;
}

vec3 fallingOf(vec3 c, vec2 p, vec3 all, float tick) {
    p = middle(p);
    float strand = fract(p.y * 0.234375 - tick * 1.2 + hash(vec2(mod(floor(p.x * 2.0), WORLD * 2.0), 7.0)));
    return mix(c, all * vec3(0.9, 0.95, 1.0), wide() > 0.75 ? 0.35 : strand < 0.25 ? 0.6 : strand < 0.5 ? 0.3 : 0.1);
}

vec3 gameWater(vec3 c, ivec2 a, ivec4 d, vec2 p, float lit, float share, float lamp, vec3 all) {
    float w = wide();
    float deep = float(d.b) / 4.0;
    float tick = waterMoves() > 0.0 ? beat() : 0.0;
    vec3 own = texelFetch(Sampler0, square(a, 0), 0).rgb;
    if ((d.a & 16) != 0) {
        return fallingOf(own * all, p, all, tick);
    }
    if (lightNet() > 0.0 && waterMoves() > 0.0 && deep < 6.0 && w < 0.75) {
        c *= 1.0 + lit * lightNet() * caustics(p, tick, deepAt(a, p, d) / 6.0) * 0.35;
    }
    vec3 bedLight = gameLight(share * step16(max(0.0, 15.0 - deep) / 15.0), lamp);
    vec3 seen = mix(c * bedLight, own * all, 0.706);
    if (clearer() > 0.0) {
        vec3 far = mix(vec3(0.9, 1.14, 1.06), vec3(0.9, 0.92, 0.97), smoothstep(0.0, 7.0, deep));
        seen = mix(seen, mix(c * exp(-deep * vec3(0.42, 0.12, 0.07)), own * far, 1.0 - 0.62 * exp(-deep * 0.24)) * all, clearer());
    }
    c = runningOf(seen, d, p, all, tick);
    return w > 0.75 ? c : foamOf(c, d, p, all, tick);
}

vec3 waterOf(vec3 c, ivec2 a, ivec4 d, vec2 p, float lit) {
    float w = wide();
    float deep = float(d.b) / 4.0;
    float moves = waterMoves();
    float tick = moves > 0.0 ? beat() : 0.0;
    vec3 all = shadeLight() + sunLight() * lit;
    if ((d.a & 16) != 0) {
        return fallingOf(shallowWater() * (shadeLight() * 0.9 + sunLight() * (0.3 + 0.7 * lit) * 0.62), p, all, tick);
    }
    vec3 under = c * all * mix(vec3(1.0), shallowWater(), 0.6);
    if (moves > 0.0 && deep < 5.0 && w < 0.75) {
        under *= 1.0 + lit * caustics(p, tick, deepAt(a, p, d) / 5.0) * 0.55 * min(1.0, moves);
    }
    float q = floor(clamp(deep + (noise(p, vec2(0.5), vec2(0.0)) - 0.5) * 1.2, 0.0, 9.0) * 2.0) / 2.0;
    vec3 own = mix(mix(shallowWater(), middleWater(), smoothstep(0.2, 1.8, q)), deepWater(), smoothstep(1.2, 4.8, q));
    own *= shadeLight() * 0.9 + sunLight() * (0.3 + 0.7 * lit) * 0.62;
    c = mix(own, under, bed() * exp(-deep * 0.5));
    if (sky() > 0.0) {
        vec2 m = middle(p);
        float st = noise(m, vec2(0.035, 0.22), vec2(tick * 0.06, 0.0)) * 0.7 + noise(m, vec2(0.12, 0.9), vec2(tick * 0.15, 3.0)) * 0.3;
        st = floor(smoothstep(0.32, 0.72, st) * 2.0 + 0.5) / 2.0;
        c = mix(c, skyColour(), sky() * (0.25 + 0.75 * st) * smoothstep(0.0, 1.5, deep));
    }
    c = runningOf(c, d, p, all, tick);
    return w > 0.75 ? c : foamOf(c, d, p, all, tick);
}

vec2 cloudsFrom(int region) { return vec2(region % 6, region / 6) * 512.0; }

vec2 cloudOver(ivec2 a, float y, vec2 from) {
    float high = floor(cloudsAt());
    if (y >= high + THICK) {
        return vec2(0.0);
    }
    float top = cloud(middle(place(a, high + THICK) + from));
    float side = lean() > 0.0 && top < 0.5 ? cloud(middle(place(a, max(high, y)) + from)) : 0.0;
    return side > top ? vec2(side, 0.0) : vec2(top, 1.0);
}

float underClouds(vec2 p, float y) {
    if (y >= cloudsAt()) {
        return 1.0;
    }
    vec2 q = middle(p) + toSun().xz / max(toSun().y, 0.42) * (cloudsAt() - y);
    return 1.0 - min(1.0, cloudShadows()) * cloud(q);
}

int mask(int x, int z, int c) {
    ivec4 d = at(ivec2(x, z));
    if (!isWet(d)) {
        return 0;
    }
    if (c == 0) {
        return ((d.a & 16) != 0 ? 2 : 1) | (d.a & 15) << 4;
    }
    return c == 1 ? (d.g >> 1 & 63) * 2 : c == 2 ? min(d.b & 127, 72)
        : (sunShines() < 0.5 || sunAt(ivec2(x, z)).r > 0.5 ? 1 : 0) | (d.g >> 7 | d.a >> 5 << 1) << 1;
}

int pattern(int x, int z, int c) {
    if (z == 512) {
        return int((x == 0 ? mix(1.0, moonLight()[c], night()) : night() * lampLight()[c]) * 255.0 + 0.5);
    }
    return int(texelFetch(Sampler2, ivec2(x & 511, 1 + (z & 511)), 0)[c] * 255.0 + 0.5);
}

vec3 finished;

float picture(int x, int z, int c) {
    return finished[c];
}

vec3 ownLight(vec3 c, ivec2 a, ivec4 d, vec2 p, float y, float lit, vec3 even) {
    bool wet = isWet(d);
    bool wall = isWall(d);
    bool leaf = isLeaf(d) && paintedLeaves();
    bool glow = !wet && (d.a & 64) != 0;
    vec4 fog = vec4(0.0);
    vec3 hue = vec3(1.0);
    if (aired()) {
        fog = texelFetch(Sampler0, square(a, 0), 0);
        hue = texelFetch(Sampler0, square(a, 1), 0).rgb * 2.0;
    }
    if (sunShines() > 0.5) {
        vec3 left = mix(shadeLeaves() * hue * (1.0 - skyGlows()), vec3(1.0), lit);
        left += shadeLeaves() * hue * (even - 1.0);
        if (wet) {
            c *= (d.b & 128) != 0 ? vec3(1.0) : mix(vec3(1.0), left, bedShows().x * exp(-float(d.b & 127) / 4.0 * bedShows().y) + bedShows().z)
                * (1.0 - waterShade() * (1.0 - shadeLeaves()) * (1.0 - lit));
        } else {
            left = glow ? mix(vec3(1.0), left, glowShade()) : left;
            c = c * (leaf ? left : wall ? sunLight() * sunOnWalls() * left : sunLight() * left) + (glow ? glowShade() : 1.0) * skyGlow() * (1.0 - lit);
        }
    }
    if (night() > 0.0) {
        float lamp = pow(float(d.a & 15) / 15.0 * (wet ? 14.0 / 15.0 : 1.0), 1.35) * 1.25;
        lamp *= lamp > 0.0 && shimmer() > 0.0 ? flicker(p) : 1.0;
        float moon = wet ? moonOnWater() : 1.0;
        vec3 seen = mix(c, vec3((c.r + c.g + c.b) / 3.0), vec3(0.25, 0.2, 0.0));
        c = mix(c, seen * (moonLight() * moon + lamp * lampLight() * vec3(1.05, 0.92, 0.78)) + vec3(0.0, 0.0, 14.0 / 255.0) * moon, night());
    }
    float most = max(c.r, max(c.g, c.b));
    if (most > brightest() && !wet) {
        float room = 1.0 - brightest();
        c *= room > 0.0 ? (brightest() + room * (1.0 - exp((brightest() - most) / room))) / most : 1.0;
    }
    c *= wall ? (leaf ? leafWallLight() : wallLight()) : 1.0;
    c = min(c, 1.0);
    if (curve() > 0.0) {
        vec3 low = 0.36 * pow(c / 0.36, vec3(1.0 + curve()));
        vec3 high = 1.0 - 0.64 * pow((1.0 - c) / 0.64, vec3(1.0 + curve()));
        c = mix(low, high, step(0.36, c));
    }
    if (hazed()) {
        c = mix(c, fog.rgb, fog.a * clamp((hazeTop() - floor(y)) * hazeRise(), 0.0, 1.0) * (glow ? hazeOnLamps() : 1.0));
    }
    return c;
}

vec3 ownWater(vec3 c, ivec2 a, ivec4 d, vec2 p, float y, float lit, int region) {
    if (waterMoves() > 0.0 && (d.a & 16) != 0 && move(a.x, a.y, side(), region, waterStep(), waterMoves())) {
        finished = c;
        return vec3(tone(0), tone(1), tone(2));
    }
    lampsAt = d.a & 15;
    vec3 white = vec3(light(0), light(1), light(2));
    ivec4 e = at(first(a, p));
    e = isWet(e) ? e : d;
    vec2 m = middle(place(a, y) + cloudsFrom(region));
    float depth = float(e.b & 127) / 4.0;
    c = depths() > 0.0 ? deepened(c, white, m, depth) : c;
    if (waterMoves() > 0.0 && depth < 4.0) {
        float n = caustics(p, beat(), depth / 4.0) * (sunShines() < 0.5 || lit > 0.5 ? 0.35 : 0.1);
        c = mix(c, vec3(1.0, 0.985, 0.82) * white, min(0.6, waterMoves() * n));
    }
    float far = shoreOf(e);
    c = waved(c, white * mix(1.0, moonOnWater(), night()) * mix(shadeLeaves(), vec3(1.0), lit), middle(p), far, lit, 1.0);
    float open = far < 10.0 ? float(e.g >> 7 | (e.a >> 5) << 1) : 15.0;
    return mix(c, vec3(0.98, 0.99, 0.96) * white, shoreOn(m, far, open));
}

vec3 beside = vec3(1.0);

vec4 ownLit(ivec2 a, ivec2 region, int waterPlace) {
    vec4 bare = fetch(a);
    if (bare.a < 0.5) {
        return vec4(0.0);
    }
    ivec4 d = at(a);
    if (d == ivec4(0)) {
        return vec4(bare.rgb, 1.0);
    }
    float w = wide();
    float y = tall(d);
    bool wet = isWet(d);
    vec2 base = vec2(region) * 512.0;
    vec2 p = place(a, y) + base;
    float lit = 1.0;
    float bright = 1.0;
    vec4 even = vec4(1.0);
    if (sunShines() > 0.5) {
        vec4 sun = sunAt(a);
        even = pathLight(a, d, sun);
        lit = isWall(d) && !wallsInSun() ? 0.0 : even.a;
        bright = sun.g;
        if (lit > 0.0 && cloudShadows() > 0.0) {
            float left = underClouds(place(a, y) + cloudsFrom(waterPlace), y);
            lit *= left;
            bright *= left;
        }
    }
    vec3 c = bare.rgb * beside;
    if (isSunny(d) && bright < 1.0 && sunnyEdges() > 0.0) {
        vec3 sunny = min(vec3(1.0, 0.957, 0.812) / sunLight(), 1.0);
        float much = sunnyEdges() * (w > 0.75 ? 0.5 : 1.0);
        c = mix(max(sunny + (c - sunny) / (1.0 - much), 0.0), c, bright);
    }
    float t = clock();
    if (windBlows() > 0.0 && w < 0.75 && !wet && !isWall(d)) {
        float gust = noise(p, vec2(0.035, 0.05), vec2(-t * 0.55, t * 0.08));
        bool leaf = isLeaf(d);
        if (leaf) {
            float sway = (noise(p, vec2(0.22), vec2(-t * 1.5, t * 0.3)) + gust - 1.0) * windBlows();
            c = fetch(other(a, a + ivec2(sway > 0.16 ? -1 : sway < -0.22 ? 1 : 0, 0), d, y)).rgb;
        }
        float g = floor(smoothstep(0.45, 0.85, gust + 0.12 * noise(p, vec2(0.6), vec2(0.0))) * 3.0) / 3.0;
        c *= 1.0 + g * (leaf ? 0.105 : 0.05) * min(1.0, windBlows());
    }
    c = ownLight(c, a, d, p, y, lit, sqrt(even.rgb));
    if (wet) {
        sizeAt(p);
        c = mirrored(c, a, d, base, mix(vec3(1.0), moonLight(), night()) * shadeLeaves(), true);
        c = ownWater(c, a, d, p, y, lit, waterPlace);
    }
    sized = 1.0;
    vec2 over = clouds() > 0.0 ? cloudOver(a, y, cloudsFrom(waterPlace)) : vec2(0.0);
    if (over.x > 0.0) {
        vec3 light = mix(vec3(1.0), moonLight(), night()) * mix(mix(shadeLeaves(), vec3(1.0), 0.5), vec3(1.0), over.y);
        c = mix(c, light * min(sunLight(), 1.0) * 0.97, min(1.0, clouds()) * over.x);
    }
    if (overcast() > 0.0) {
        c = mix(c, vec3(dot(c, vec3(0.3, 0.59, 0.11))), overcast()) * (1.0 - darker());
    }
    return vec4(clamp(c, 0.0, 1.0), 1.0);
}

vec4 lit(ivec2 a, ivec2 region, int waterPlace) {
    if (own()) {
        return ownLit(a, region, waterPlace);
    }
    vec4 own = fetch(a);
    if (own.a < 0.5) {
        return vec4(0.0);
    }
    ivec4 d = at(a);
    if (d == ivec4(0)) {
        return vec4(own.rgb, 1.0);
    }
    float w = wide();
    float y = tall(d);
    bool wet = isWet(d);
    bool wall = isWall(d);
    bool leaf = isLeaf(d);
    vec2 base = vec2(region) * 512.0;
    vec2 p = place(a, y) + base;
    float t = clock();
    ivec2 from = a;
    float gust = 0.0;
    bool wind = windBlows() > 0.0 && w < 0.75 && !wet;
    if (wind) {
        gust = noise(p, vec2(0.035, 0.05), vec2(-t * 0.55, t * 0.08));
        if (leaf) {
            float sway = (noise(p, vec2(0.22), vec2(-t * 1.5, t * 0.3)) + gust - 1.0) * windBlows();
            from = other(a, a + ivec2(sway > 0.16 ? -1 : sway < -0.22 ? 1 : 0, 0), d, y);
        }
    }
    vec3 c = fetch(from).rgb * beside;
    if (!game()) {
        c = c * c;
        c = mix(c, vec3(dot(c, vec3(0.3, 0.59, 0.11))), pale());
    }
    if (wind && !wall) {
        float g = floor(smoothstep(0.45, 0.85, gust + 0.12 * noise(p, vec2(0.6), vec2(0.0))) * 3.0) / 3.0;
        c *= 1.0 + g * (leaf ? 0.22 : 0.10) * (game() ? 0.5 : 1.0) * min(1.0, windBlows());
    }
    vec4 sun = sunAt(a);
    vec4 even = pathLight(a, d, sun);
    float lit = even.a;
    if (lit > 0.0 && cloudShadows() > 0.0) {
        lit *= underClouds(place(a, y) + cloudsFrom(waterPlace), y);
    }
    float near = float(d.a & 15) / 15.0;
    float glow = !wet && (d.a & 64) != 0 ? 1.0 : 0.0;
    float flick = shimmer() > 0.0 && max(near, glow) > 0.0 ? flicker(p) : 1.0;
    vec3 lamp = lampLight() * lamps() * pow(near, 1.7) * flick;
    if (wet) {
        sizeAt(p);
    }
    vec3 white;
    if (game()) {
        lit *= wall ? sunToSouth(toSun().y, toSun().z) : 1.0;
        float share = mix(shadeLeft(), 1.0, lit);
        share += shadeLeft() * dot(sqrt(even.rgb) - 1.0, vec3(0.3, 0.59, 0.11));
        share *= wet ? skyOnWater() : 1.0;
        near = min(1.0, max(near, glow) * mix(1.0, flick, 0.6));
        vec3 l = gameLight(share, near) * mix(vec3(1.0), warmSun(), lit);
        c = wet ? gameWater(c, a, d, p, lit, share, near, l) : c * l * (wall ? 0.8 : 1.0);
        white = l;
    } else if (wet) {
        c = waterOf(c, a, d, p, lit) + lamp * 0.25;
        white = shadeLight() + sunLight() * lit;
    } else {
        float face = wall ? max(0.12, toSun().z * 1.6 + 0.18) : 1.0;
        vec3 l = shadeLight() * (wall ? 0.74 : 1.0) * even.rgb + sunLight() * lit * face;
        float edge = sun.g * lit;
        l = (l + rimLight() * edge * 0.7) * sun.a;
        float f = sun.b * 2.0 - 1.0;
        if (f > 0.05) {
            l += rimLight() * f * 0.55 * lit * rounds();
        } else if (f < -0.05) {
            l *= 1.0 + f * 0.45 * rounds();
        }
        l += lamp;
        if (glow > 0.0) {
            l = max(l, vec3(1.1) * flick);
        }
        c = c * l + rimLight() * edge * 0.11;
    }
    c = wet ? mirrored(c, a, d, base, game() ? skyLight() * shadeLeft() : shadeLight(), game()) : c;
    if (wet && waves() + shoreLines() > 0.0) {
        ivec2 one = first(a, p);
        ivec4 e = at(one);
        float far = shoreOf(isWet(e) ? e : d);
        c = waved(c, white, middle(p), far, lit, game() ? 1.0 : 2.0);
        float open = textureSize(Sampler0, 0).y > textureSize(Sampler0, 0).x * 2 ? texelFetch(Sampler0, square(max(one, ivec2(0)), 1), 0).r * 255.0 : 15.0;
        c = mix(c, white * vec3(0.98, 0.99, 0.96), shoreOn(middle(place(a, y) + cloudsFrom(waterPlace)), floor(far * 4.0) / 4.0, open));
    }
    sized = 1.0;
    if (mist() > 0.0) {
        float m = (1.0 - smoothstep(SEA - 1.0, SEA + 8.0, y)) * smoothstep(0.22, 0.75, noise(p, vec2(0.03, 0.07), vec2(-t * 0.10, t * 0.03)) * 0.7
            + noise(p, vec2(0.08, 0.2), vec2(-t * 0.14, 0.0)) * 0.3);
        m = floor(clamp(m, 0.0, 1.0) * 7.0 + 0.5) / 7.0;
        c = mix(c, mistColour(), m * mist());
    }
    c = max(c, 0.0);
    if (clouds() > 0.0) {
        vec2 over = cloudOver(a, y, cloudsFrom(waterPlace));
        if (over.x > 0.0) {
            vec3 cloud = game() ? cloudColour() * mix(0.8, 1.0, over.y)
                : mix(shadeLight() * 0.95 + sunLight() * 0.2, shadeLight() * 1.1 + sunLight() * 0.62, over.y) * 0.95 + mistColour() * mist() * 0.2;
            c = mix(c, cloud, min(1.0, clouds()) * over.x);
        }
    }

    if (game()) {
        c *= brightness();
        return vec4(clamp(mix(vec3(dot(c, vec3(0.3, 0.59, 0.11))), c, saturation()), 0.0, 1.0), 1.0);
    }

    float most = max(c.r, max(c.g, c.b));
    if (most > 0.6) {
        c *= (0.6 + (1.0 - exp(-(most - 0.6) * 1.1)) * 0.42) / most;
    }
    c = sqrt(c);
    c = mix(vec3(dot(c, vec3(0.3, 0.59, 0.11))), c, saturation());
    c = mix(c, c * c * (3.0 - 2.0 * c), contrast()) * brightness();
    return vec4(clamp(c, 0.0, 1.0), 1.0);
}

vec4 whole(ivec2 a, ivec2 region) { return lit(a, region, 0); }

const float LITTLE = 0.08;

vec3 lightOn(ivec2 a, vec3 dark) {
    float l = sunAt(a).r;
    if (!isWall(at(a))) {
        return mix(dark, vec3(1.0), l);
    }
    if (own()) {
        return mix(dark, vec3(1.0), wallsInSun() ? l : 0.0) * sunOnWalls() * wallLight();
    }
    return mix(dark, vec3(1.0), game() ? l * sunToSouth(toSun().y, toSun().z) : l) * 0.8;
}

vec3 besides(vec2 p, vec2 each, inout ivec2 a) {
    ivec2 last = ivec2(side() - 1);
    ivec2 from = clamp(ivec2(floor(p - each * 0.5)), ivec2(0), last);
    ivec2 to = clamp(ivec2(floor(p + each * 0.5)), ivec2(0), last);
    vec2 part = clamp((p + each * 0.5 - vec2(to)) / each, 0.0, 1.0);
    part = mix(part * vec2(notEqual(to, from)), vec2(0.5), greaterThan(to, from + 1));
    vec2 least = min(part, 1.0 - part);
    if (max(least.x, least.y) < LITTLE) {
        return vec3(1.0);
    }
    a = ivec2(part.x > 0.5 ? to.x : from.x, part.y > 0.5 ? to.y : from.y);
    vec4 c = fetch(a);
    if (c.a < 0.5) {
        return vec3(1.0);
    }
    vec3 dark = own() ? shadeLeaves() : game() ? gameLight(shadeLeft(), 0.0) / max(gameLight(1.0, 0.0) * warmSun(), 0.01)
        : sqrt(shadeLight() / max(shadeLight() + sunLight(), 0.01));
    vec3 here = c.rgb * lightOn(a, dark);
    vec3 all = here;
    for (int i = 0; i < 2; i++) {
        ivec2 b = i == 0 ? ivec2(from.x + to.x - a.x, a.y) : ivec2(a.x, from.y + to.y - a.y);
        if (least[i] >= LITTLE) {
            c = fetch(b);
            all += c.a < 0.5 ? vec3(0.0) : (c.rgb * lightOn(b, dark) - here) * least[i];
        }
    }
    return (max(all, 0.0) + 0.02) / (here + 0.02);
}

vec4 drawn(vec2 uv, vec4 how) {
    int red = int(how.r * 255.0 + 0.5);
    int water = int(how.b * 255.0 + 0.5);
    ivec2 region = ivec2(red & 15, red >> 4);
    vec2 p = uv * float(side());
    vec2 each = fwidth(p);
    ivec2 a = ivec2(floor(p));
    if (repeats()) {
        ivec2 on = enter(a);
        region = (region + on) & 15;
        water = (water / 6 + on.y) % 6 * 6 + (water % 6 + on.x) % 6;
    } else {
        a = clamp(a, ivec2(0), ivec2(side() - 1));
        float big = 1.0 / each.x;
        float mixed = clamp((1.95 - max(big, big / wide())) / 0.7, 0.0, 1.0);
        if (mixed > 0.0) {
            beside = besides(p, each * mixed, a);
        }
    }
    vec4 c = lit(a, region, water);
    return vec4(c.rgb, c.a * how.a);
}

#endif

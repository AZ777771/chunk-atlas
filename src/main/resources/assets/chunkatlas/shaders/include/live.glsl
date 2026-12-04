const float WORLD = 8192.0;
const float SEA = 63.0;
const float CLOUDS = 128.0;

vec3 toSun() { return vec3(n0.xyz); }
float lean() { return n0.w; }
vec3 sunLight() { return n1.xyz; }
float clock() { return n1.w; }
vec3 shadeLight() { return n2.xyz; }
float waterMoves() { return n2.w; }
vec3 rimLight() { return n3.xyz; }
float windBlows() { return n3.w; }
vec3 deepWater() { return n4.xyz; }
float cloudsPass() { return n4.w; }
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
bool paintedLeaves() { return n12.z > 0.5; }

bool game() { return n12.z > 0.5 && n12.y < 0.5; }
vec3 skyLight() { return n1.xyz; }
vec3 warmSun() { return n2.xyz; }
float shadeLeft() { return n3.x; }
float lightNet() { return n3.y; }
float clearer() { return n3.z; }
vec3 cloudColour() { return n4.xyz; }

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

float cloud(vec2 p) {
    p.x -= floor(clock() * 10.0) / 4.0;
    ivec2 c = ivec2(floor(p / 4.0)) & ivec2(1023);
    return texelFetch(Sampler2, ivec2(c.x, c.y + 1), 0).r;
}

int side() { return textureSize(Sampler0, 0).x; }

float blocks() { return n12.w > 0.5 ? floor(n12.w / 256.0) * 32.0 : 512.0; }
vec2 within() { return vec2(mod(floor(n12.w / 16.0), 16.0), mod(n12.w, 16.0)) * 32.0; }

float wide() { return blocks() / float(side()); }

ivec4 at(ivec2 a) {
    int n = side();
    a = clamp(a, ivec2(0), ivec2(n - 1));
    return ivec4(texelFetch(Sampler0, ivec2(a.x, a.y + n), 0) * 255.0 + 0.5);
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

#ifdef SUNLIGHT

float rowsFrom;
float cell;

float high(vec2 p, float unknown) {
    ivec2 c = ivec2(floor(vec2(p.x + 64.0, p.y - rowsFrom) / cell));
    ivec2 n = textureSize(Sampler1, 0);
    if (c.x < 0 || c.y < 0 || c.x >= n.x * 2 || c.y >= n.y) {
        return unknown;
    }
    ivec4 t = ivec4(texelFetch(Sampler1, ivec2(c.x >> 1, c.y), 0) * 255.0 + 0.5);
    int v = (c.x & 1) == 0 ? t.r | t.g << 8 : t.b | t.a << 8;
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
    vec2 from = vec2(p.x + 64.0, p.z - rowsFrom) / cell;
    ivec2 c = ivec2(floor(from));
    ivec2 way = ivec2(d.x < 0.0 ? -1 : 1, d.y < 0.0 ? -1 : 1);
    vec2 each = 1.0 / max(abs(d), 0.0001);
    vec2 next = (vec2(c + max(way, ivec2(0))) - from) * vec2(way) * each;
    ivec2 n = textureSize(Sampler1, 0);
    float at = 0.0;
    for (int i = 0; i < 96 && at * cell < 64.0; i++) {
        if (c.x < 0 || c.y < 0 || c.x >= n.x || c.y >= n.y) {
            break;
        }
        float out1 = min(next.x, next.y);
        float y = p.y + up * at * cell + 0.02 + (cell - 1.0) * 0.5;
        ivec4 t = ivec4(texelFetch(Sampler1, c, 0) * 255.0 + 0.5);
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
    ivec2 c = ivec2(floor(vec2(p.x + 64.0, p.y - rowsFrom) / cell));
    ivec2 n = textureSize(Sampler1, 0);
    if (c.x < 0 || c.y < 0 || c.x >= n.x || c.y >= n.y) {
        return unknown;
    }
    ivec4 t = ivec4(texelFetch(Sampler1, c, 0) * 255.0 + 0.5);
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
            cell = (blocks() + 128.0) / float(textureSize(Sampler1, 0).x);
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

#else

bool repeats() { return textureSize(Sampler1, 0).x == 1; }

vec4 sunAt(ivec2 a) {
    return repeats() ? vec4(texelFetch(Sampler0, a, 0).a > 0.87 ? 1.0 : 0.0, 0.0, 0.5, 1.0) : texelFetch(Sampler1, a, 0);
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
    int many = min(int(blocks()) / 4, n);
    ivec2 q = a / (n / many);
    int i = (q.y * many + q.x) * 2 + second;
    return ivec2(i % n, n * 2 + i / n);
}

vec3 foamOf(vec3 c, ivec4 d, vec2 p, vec3 all, float tick) {
    float near = float(d.g >> 1 & 3);
    if (near > 0.0 && foam() > 0.0) {
        float run = waterMoves() > 0.0 ? sin(tick * 0.9 + noise(p, vec2(0.25), vec2(0.0)) * 7.0) : 0.0;
        float band = near < 1.5 ? 1.0 : step(abs(near - 2.2 - run * 0.9), 0.5) * step(0.35, noise(p, vec2(0.8), vec2(tick * 0.15)));
        c = mix(c, all * vec3(0.9, 0.95, 1.0), band * foam());
    }
    return c;
}

vec3 runningOf(vec3 c, ivec4 d, vec2 p, vec3 all, float tick) {
    int runs = d.g >> 3 & 15;
    if (runs > 0 && wide() < 0.75) {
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
    float strand = fract(p.y * 0.234375 - tick * 1.2 + hash(vec2(mod(floor(p.x * 2.0), WORLD * 2.0), 7.0)));
    return mix(c, all * vec3(0.9, 0.95, 1.0), wide() > 0.75 ? 0.35 : strand < 0.25 ? 0.6 : strand < 0.5 ? 0.3 : 0.1);
}

vec3 gameWater(vec3 c, ivec2 a, ivec4 d, vec2 p, float lit, float share, float lamp, vec3 all, float wave) {
    float w = wide();
    float deep = float(d.b) / 4.0;
    float tick = waterMoves() > 0.0 ? clock() : 0.0;
    vec3 own = texelFetch(Sampler0, square(a, 0), 0).rgb;
    if ((d.a & 16) != 0) {
        return fallingOf(own * all, p, all, tick);
    }
    if (lightNet() > 0.0 && waterMoves() > 0.0 && deep < 6.0 && w < 0.75) {
        float n = abs(noise(p, vec2(0.8), vec2(tick * 0.28)) - 0.5) + abs(noise(p, vec2(0.8), vec2(5.0 - tick * 0.24)) - 0.5);
        c *= 1.0 + lit * lightNet() * step(n, 0.12) * 0.35 * (1.0 - deep / 6.0);
    }
    vec3 bedLight = gameLight(share * step16(max(0.0, 15.0 - deep) / 15.0), lamp);
    vec3 seen = mix(c * bedLight, own * all, 0.706);
    if (clearer() > 0.0) {
        vec3 far = mix(vec3(0.9, 1.14, 1.06), vec3(0.9, 0.92, 0.97), smoothstep(0.0, 7.0, deep));
        seen = mix(seen, mix(c * exp(-deep * vec3(0.42, 0.12, 0.07)), own * far, 1.0 - 0.62 * exp(-deep * 0.24)) * all, clearer());
    }
    c = seen * (1.0 + (wave > 0.42 ? 0.10 : wave > 0.22 ? 0.045 : wave < -0.35 ? -0.07 : wave < -0.15 ? -0.03 : 0.0) * min(1.0, waterMoves()));
    c = runningOf(c, d, p, all, tick);
    if (w > 0.75) {
        return c;
    }
    c = foamOf(c, d, p, all, tick);
    if (lightNet() > 0.0 && wave > 0.22) {
        vec2 u = mod(floor(p * vec2(1.0, 4.0)), vec2(WORLD, WORLD * 4.0));
        c += all * step(0.985, hash(u + floor(tick * 1.1 + hash(u) * 6.0))) * lit * lightNet() * 0.3;
    }
    return c;
}

vec3 waterOf(vec3 c, ivec4 d, vec2 p, float lit, float wave) {
    float w = wide();
    float deep = float(d.b) / 4.0;
    float moves = waterMoves();
    float tick = clock() * (moves > 0.0 ? 1.0 : 0.0);
    vec3 all = shadeLight() + sunLight() * lit;
    if ((d.a & 16) != 0) {
        return fallingOf(shallowWater() * (shadeLight() * 0.9 + sunLight() * (0.3 + 0.7 * lit) * 0.62), p, all, tick);
    }
    vec3 under = c * all * mix(vec3(1.0), shallowWater(), 0.6);
    if (moves > 0.0 && deep < 5.0 && w < 0.75) {
        float n = abs(noise(p, vec2(0.75), vec2(tick * 0.35)) - 0.5) + abs(noise(p, vec2(0.75), vec2(5.0 - tick * 0.3)) - 0.5);
        under *= 1.0 + lit * step(n, 0.13) * 0.55 * min(1.0, moves) * (1.0 - deep / 5.0);
    }
    float q = floor(clamp(deep + (noise(p, vec2(0.5), vec2(0.0)) - 0.5) * 1.2, 0.0, 9.0) * 2.0) / 2.0;
    vec3 own = mix(mix(shallowWater(), middleWater(), smoothstep(0.2, 1.8, q)), deepWater(), smoothstep(1.2, 4.8, q));
    own *= shadeLight() * 0.9 + sunLight() * (0.3 + 0.7 * lit) * 0.62;
    c = mix(own, under, bed() * exp(-deep * 0.5));
    c *= 1.0 + (wave > 0.3 ? 0.10 : wave < -0.3 ? -0.07 : 0.0) * moves;
    if (sky() > 0.0) {
        float st = noise(p, vec2(0.035, 0.22), vec2(tick * 0.06, 0.0)) * 0.7 + noise(p, vec2(0.12, 0.9), vec2(tick * 0.15, 3.0)) * 0.3;
        st = floor(smoothstep(0.32, 0.72, st) * 6.0 + 0.5) / 6.0;
        c = mix(c, skyColour(), sky() * (0.25 + 0.75 * st) * smoothstep(0.0, 1.5, deep));
    }
    c = runningOf(c, d, p, all, tick);
    if (w > 0.75) {
        return c;
    }
    c = foamOf(c, d, p, all, tick);
    if (glints() > 0.0) {
        vec2 spot = vec2(32.0);
        vec2 big = mod(floor(p / spot), WORLD / spot);
        vec2 off = (fract(p / spot) - 0.25 - 0.5 * vec2(hash(big), hash(big + 7.0))) * spot / vec2(9.0, 7.0);
        float much = step(0.35, hash(big + 3.0)) * exp(-dot(off, off) * 1.6);
        vec2 u = p * vec2(0.5, w > 0.3 ? 1.0 : 2.0) + vec2(tick * 0.15, 0.0);
        float row = mod(floor(u.y), WORLD * 2.0);
        u.x += hash(vec2(row, 1.0)) * 5.0;
        vec2 one = vec2(mod(floor(u.x), WORLD * 0.5), row);
        float r = hash(one);
        float on = step(1.0 - much * 0.8, hash(one + floor(tick * 1.2 + r * 7.0)));
        vec2 in8 = floor(fract(u) * vec2(8.0, 2.0));
        float streak = on * step(1.0, in8.y) * step(abs(in8.x - 3.5), 0.6 + r * 3.0 * much);
        c = mix(c, (sunLight() * 0.9 + rimLight() * 0.55 + 0.10) * 1.5, clamp(streak * lit * glints(), 0.0, 1.0));
    }
    return c;
}

int cloudOver(ivec2 a, float y, vec2 base) {
    bool some = lean() * 6.0 > 4.0
        || cloud(floor((place(a, CLOUDS + 6.0) + base) * 4.0) / 4.0) > 0.5 || cloud(floor((place(a, CLOUDS) + base) * 4.0) / 4.0) > 0.5;
    for (int i = 0; i <= 6 && some; i++) {
        float cy = CLOUDS + 6.0 - float(i);
        if (cy < y) {
            break;
        }

        vec2 q = floor((place(a, cy) + base) * 4.0) / 4.0;
        if (cloud(q) > 0.5) {
            return i > 0 ? 3 : cloud(q + vec2(toSun().x < 0.0 ? -0.3 : 0.3, 0.0)) < 0.5 ? 2 : 1;
        }
    }
    return 0;
}

float underClouds(vec2 p, float y) {
    vec2 q = p + toSun().xz / max(toSun().y, 0.42) * (CLOUDS - y);
    return 1.0 - min(1.0, cloudShadows() * cloudsPass()) * cloud(floor(q * 4.0) / 4.0);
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
    return int(texelFetch(Sampler2, ivec2(x & 511, (textureSize(Sampler2, 0).y > 1024 ? 1025 : 1) + (z & 511)), 0)[c] * 255.0 + 0.5);
}

vec3 finished;

float picture(int x, int z, int c) {
    return finished[c];
}

vec3 ownLight(vec3 c, ivec2 a, ivec4 d, float y, float lit) {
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
        vec3 seen = mix(c, vec3((c.r + c.g + c.b) / 3.0), vec3(0.25, 0.2, 0.0));
        c = mix(c, seen * (moonLight() + lamp * lampLight() * vec3(1.05, 0.92, 0.78)) + vec3(0.0, 0.0, 14.0 / 255.0), night());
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

vec4 ownLit(ivec2 a, ivec2 region, int waterPlace) {
    vec4 bare = texelFetch(Sampler0, a, 0);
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
    vec2 base = vec2(region) * 512.0 + within();
    vec2 p = place(a, y) + base;
    float lit = 1.0;
    float bright = 1.0;
    if (sunShines() > 0.5) {
        vec4 sun = sunAt(a);
        lit = isWall(d) && !wallsInSun() ? 0.0 : sun.r;
        bright = sun.g;
        if (lit > 0.0 && cloudShadows() > 0.0) {
            float left = underClouds(p, y);
            lit *= left;
            bright *= left;
        }
    }
    vec3 c = bare.rgb;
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
            c = texelFetch(Sampler0, other(a, a + ivec2(sway > 0.16 ? -1 : sway < -0.22 ? 1 : 0, 0), d, y), 0).rgb;
        }
        float g = floor(smoothstep(0.45, 0.85, gust + 0.12 * noise(p, vec2(0.6), vec2(0.0))) * 3.0) / 3.0;
        c *= 1.0 + g * (leaf ? 0.105 : 0.05) * min(1.0, windBlows());
    }
    if (wet && waterMoves() > 0.0 && move(a.x, a.y, side(), waterPlace, waterStep(), waterMoves())) {
        finished = ownLight(texelFetch(Sampler0, ivec2(fromX, fromZ), 0).rgb, a, d, y, lit);
        c = vec3(tone(0), tone(1), tone(2));
    } else {
        c = ownLight(c, a, d, y, lit);
    }
    int over = clouds() > 0.0 && w < 4.5 ? cloudOver(a, y, base) : 0;
    if (over > 0) {
        vec3 light = mix(vec3(1.0), moonLight(), night()) * (over == 3 ? mix(shadeLeaves(), vec3(1.0), 0.5) : vec3(1.0));
        c = mix(c, light * min(sunLight(), 1.0) * (over == 2 ? 1.0 : 0.97), min(1.0, clouds()));
    }
    return vec4(clamp(c, 0.0, 1.0), 1.0);
}

vec4 lit(ivec2 a, ivec2 region, int waterPlace) {
    if (own()) {
        return ownLit(a, region, waterPlace);
    }
    vec4 own = texelFetch(Sampler0, a, 0);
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
    vec2 base = vec2(region) * 512.0 + within();
    vec2 p = place(a, y) + base;
    float t = clock();
    ivec2 from = a;
    float wave = 0.0;
    float gust = 0.0;
    bool wind = windBlows() > 0.0 && w < 0.75 && !wet;
    if (wind) {
        gust = noise(p, vec2(0.035, 0.05), vec2(-t * 0.55, t * 0.08));
        if (leaf) {
            float sway = (noise(p, vec2(0.22), vec2(-t * 1.5, t * 0.3)) + gust - 1.0) * windBlows();
            from = other(a, a + ivec2(sway > 0.16 ? -1 : sway < -0.22 ? 1 : 0, 0), d, y);
        }
    }
    if (wet && waterMoves() > 0.0 && w < 1.5) {
        wave = noise(p, vec2(0.5, 0.9), vec2(t * 0.5, -t * 0.35)) + noise(p, vec2(1.1, 1.7), vec2(-t * 0.6, -t * 0.2)) - 1.0;
        if (w < 0.75) {
            from = other(a, a + ivec2(wave > 0.22 ? 1 : wave < -0.22 ? -1 : 0, wave > 0.35 ? 1 : 0), d, y);
        }
    }
    vec3 c = texelFetch(Sampler0, from, 0).rgb;
    if (!game()) {
        c = c * c;
        c = mix(c, vec3(dot(c, vec3(0.3, 0.59, 0.11))), pale());
    }
    if (wind && !wall) {
        float g = floor(smoothstep(0.45, 0.85, gust + 0.12 * noise(p, vec2(0.6), vec2(0.0))) * 3.0) / 3.0;
        c *= 1.0 + g * (leaf ? 0.22 : 0.10) * (game() ? 0.5 : 1.0) * min(1.0, windBlows());
    }
    vec4 sun = sunAt(a);
    float lit = sun.r;
    if (cloudsPass() > 0.0 && lit > 0.0 && cloudShadows() > 0.0) {
        lit *= underClouds(p, y);
    }
    float near = float(d.a & 15) / 15.0;
    vec3 lamp = lampLight() * lamps() * pow(near, 1.7);
    if (game()) {
        lit *= wall ? sunToSouth(toSun().y, toSun().z) : 1.0;
        float share = mix(shadeLeft(), 1.0, lit);
        near = !wet && (d.a & 64) != 0 ? 1.0 : near;
        vec3 l = gameLight(share, near) * mix(vec3(1.0), warmSun(), lit);
        c = wet ? gameWater(c, a, d, p, lit, share, near, l, wave) : c * l * (wall ? 0.8 : 1.0);
    } else if (wet) {
        c = waterOf(c, d, p, lit, wave) + lamp * 0.25;
    } else {
        float face = wall ? max(0.12, toSun().z * 1.6 + 0.18) : 1.0;
        vec3 l = shadeLight() * (wall ? 0.74 : 1.0) + sunLight() * lit * face;
        float edge = sun.g * lit;
        l = (l + rimLight() * edge * 0.7) * sun.a;
        float f = sun.b * 2.0 - 1.0;
        if (f > 0.05) {
            l += rimLight() * f * 0.55 * lit * rounds();
        } else if (f < -0.05) {
            l *= 1.0 + f * 0.45 * rounds();
        }
        l += lamp;
        if ((d.a & 64) != 0) {
            l = max(l, vec3(1.1));
        }
        c = c * l + rimLight() * edge * 0.11;
    }
    if (mist() > 0.0) {
        float m = (1.0 - smoothstep(SEA - 1.0, SEA + 8.0, y)) * smoothstep(0.22, 0.75, noise(p, vec2(0.03, 0.07), vec2(-t * 0.10, t * 0.03)) * 0.7
            + noise(p, vec2(0.08, 0.2), vec2(-t * 0.14, 0.0)) * 0.3);
        m = floor(clamp(m, 0.0, 1.0) * 7.0 + 0.5) / 7.0;
        c = mix(c, mistColour(), m * mist());
    }
    c = max(c, 0.0);
    if (clouds() > 0.0 && cloudsPass() > 0.0 && w < 4.5) {
        int over = cloudOver(a, y, base);
        if (over > 0) {
            vec3 top = shadeLight() * 1.1 + sunLight() * 0.62;
            vec3 side = shadeLight() * 0.95 + sunLight() * 0.16;
            if (over == 2) {
                top += rimLight();
            }

            vec3 cloud = game() ? cloudColour() * (over < 3 ? 1.0 : 0.8) : (over < 3 ? top : side) * 0.95 + mistColour() * mist() * 0.2;
            c = mix(c, cloud, min(1.0, clouds()));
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

vec4 whole(ivec2 a, ivec2 region) {
    vec4 c = lit(a, region, 0);
    return c.a > 0.5 && n12.w > 0.5 && isWet(at(a)) && (!own() || sunShines() > 0.5) && texelFetch(Sampler1, a, 0).r <= 0.5 ? vec4(c.rgb, 0.75) : c;
}

vec4 drawn(vec2 uv, vec4 how) {
    int red = int(how.r * 255.0 + 0.5);
    int water = int(how.b * 255.0 + 0.5);
    ivec2 region = ivec2(red & 15, red >> 4);
    ivec2 a = ivec2(floor(uv * float(side())));
    if (repeats()) {
        ivec2 on = a >> 9;
        a = a & 511;
        region = (region + on) & 15;
        water = (water / 6 + on.y) % 6 * 6 + (water % 6 + on.x) % 6;
    } else {
        a = clamp(a, ivec2(0), ivec2(side() - 1));
    }
    vec4 c = lit(a, region, water);
    return vec4(c.rgb, c.a * how.a);
}

#endif

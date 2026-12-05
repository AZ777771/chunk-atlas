vec3 flashLight() { return n1.xyz; }
float rains() { return n2.x; }
float snows() { return n2.y; }
float rainDark() { return n2.z; }
float lightning() { return n2.w; }
float fog() { return n3.x; }
float fogTop() { return n3.y; }
float fogDeep() { return n3.z; }
float light() { return n3.w; }
float lavaGlows() { return n4.x; }
float floats() { return n4.y; }
float flashLeft() { return n4.z; }
vec2 boltAt() { return n5.xy; }
float bolt() { return n5.z; }
float gusts() { return n6.x; }
float gustsFar() { return n6.y; }
float wetGround() { return n6.z; }
float puddles() { return n6.w; }
float fireflies() { return n7.y; }
float boltDown() { return n7.z; }
float boltBright() { return n7.w; }
float boltShape() { return n8.x; }
float boltBranches() { return n8.y; }
float boltLength() { return n8.z; }
float boltGround() { return n8.w; }
float boltReach() { return n9.x; }
float boltSparks() { return n9.y; }

vec4 over = vec4(0.0);

void lay(vec3 c, float much) {
    over = vec4(mix(over.rgb, c, much), mix(over.a, 1.0, much));
}

ivec2 onGrid(ivec2 a, ivec2 region, out ivec2 middle) {
    int k = max(1, int(grid() / wide() + 0.5));
    middle = a / k * k + k / 2;
    return (region * side() + a) / k;
}

vec2 moved(vec2 perSecond) { return floor(clock() * perSecond); }

int times(float perSecond) { return int(floor(clock() * perSecond)); }

float hash(int x, int y, float of) { return hash(vec2(float(x & 4095), float(y & 4095)) + of * 61.0); }

int cellOf(int v, int n) { return v >= 0 ? v / n : -((n - 1 - v) / n); }

float gust(vec2 p) {
    p -= moved(vec2(11.0, 3.0));
    float v = noise(p, vec2(0.012, 0.006), vec2(0.0)) + (noise(p + vec2(p.y * 0.33, 0.0), vec2(0.25, 0.03), vec2(0.0)) - 0.5) * 0.24;
    return floor(smoothstep(0.36, 0.66, v) * 2.0 + 0.5) * 0.5;
}

bool drops(ivec2 g, float much, ivec2 cell, int len, float speed, float of) {
    int x = g.x + cellOf(g.y, 3);
    int cx = cellOf(x, cell.x);
    if (x - cx * cell.x != int(hash(cx, 0, of) * float(cell.x))) {
        return false;
    }
    int y = g.y - times(speed) + int(hash(cx, 2, of) * 4000.0);
    int cy = cellOf(y, cell.y);
    return y - cy * cell.y < len && hash(cx, cy, of + 1.0) < much;
}

float splash(ivec2 g, float much, bool wet) {
    ivec2 size = ivec2(11, 9);
    ivec2 c = ivec2(cellOf(g.x, size.x), cellOf(g.y, size.y));
    float turn = clock() * 2.0 + hash(c.x, c.y, 3.0) * 8.0;
    int which = int(floor(turn)) & 1023;
    if (hash(c.x + which * 7, c.y, 4.0) >= much * (wet ? 0.8 : 0.5)) {
        return 0.0;
    }
    ivec2 to = c * size + ivec2(3 + int(hash(c.x, c.y + which * 3, 5.0) * 5.0), 2 + int(hash(c.x + which, c.y, 6.0) * 5.0));
    ivec2 d = abs(g - to);
    int now = int(fract(turn) * 6.0);
    if (!wet) {
        return now == 0 && d == ivec2(0) ? 0.6 : now == 1 && d == ivec2(1, 0) ? 0.3 : 0.0;
    }
    return now == 0 && d == ivec2(0) || now == 1 && d.x + d.y == 1 ? 0.6 : now < 4 && now > 1 && (d == ivec2(2, 0) || d == ivec2(1, 1)) ? 0.3 : 0.0;
}

float flake(ivec2 g, float much) {
    vec2 in16 = floor(vec2(g - ivec2(times(3.0), times(2.0))) / 4.0);
    much *= 0.3 + 1.5 * smoothstep(0.25, 0.75, noise(in16, vec2(0.13, 0.17), vec2(0.0)));
    for (int i = 0; i < 3; i++) {
        ivec2 cell = i == 0 ? ivec2(13, 23) : i == 1 ? ivec2(7, 16) : ivec2(5, 12);
        int big = i == 0 ? 2 : 1;
        float of = 7.0 + float(i) * 5.0;
        int x = g.x - times(i == 0 ? 2.0 : 1.0);
        int cx = cellOf(x, cell.x);
        float lane = hash(cx, 0, of);
        int y = g.y - times((i == 0 ? 7.0 : i == 1 ? 5.5 : 3.5) * (0.7 + 0.6 * lane)) + int(hash(cx, 1, of) * 4000.0);
        int cy = cellOf(y, cell.y);
        float h = hash(cx, cy, of + 1.0);
        if (h < much * (i == 0 ? 0.3 : 0.5)) {
            float sway = sin(clock() * (0.5 + h * 1.5) + h * 400.0) * (hash(cx, cy, of + 2.0) * 1.4);
            ivec2 to = ivec2(1.5 + hash(cx, cy, of + 3.0) * float(cell.x - 2 - big) + sway, hash(cx, cy, of + 4.0) * float(cell.y - big));
            ivec2 d = ivec2(x - cx * cell.x, y - cy * cell.y) - to;
            if (d.x >= 0 && d.y >= 0 && d.x < big && d.y < big) {
                return i == 0 ? 1.0 : i == 1 ? 0.85 : 0.45;
            }
        }
    }
    return 0.0;
}

float mote(ivec2 g, float much) {
    ivec2 at = g - ivec2(times(1.0), times(1.5));
    ivec2 c = ivec2(cellOf(at.x, 10), cellOf(at.y, 10));
    float h = hash(c.x, c.y, 11.0);
    if (h >= much) {
        return 0.0;
    }
    vec2 sway = vec2(sin(clock() * 0.5 + h * 300.0), cos(clock() * 0.4 + h * 170.0)) * 1.6;
    ivec2 to = c * 10 + 2 + ivec2(vec2(hash(c.x, c.y, 12.0), hash(c.x, c.y, 13.0)) * 6.0) + ivec2(floor(sway + 0.5));
    return at == to ? clamp(floor(sin(clock() * 0.9 + h * 900.0) * 1.5 + 1.5), 0.0, 2.0) * 0.45 : 0.0;
}

float firefly(ivec2 g, float much) {
    ivec2 c = ivec2(cellOf(g.x, 8), cellOf(g.y, 8));
    float h = hash(c.x, c.y, 18.0);
    if (h >= much * 1.25) {
        return 0.0;
    }
    float t = clock() * 0.45 + hash(c.x, c.y, 19.0) * 60.0;
    vec2 to = vec2(hash(c.x, c.y, 20.0), hash(c.x, c.y, 21.0)) * 2.0 + 2.5 + vec2(sin(t) + sin(t * 2.3 + 1.0), cos(t * 0.8) + sin(t * 1.7)) * 0.7;
    float glow = sin(t * 3.1);
    ivec2 d = abs(g - c * 8 - ivec2(floor(to + 0.5)));
    return d.x + d.y > 1 || glow <= -0.2 ? 0.0 : d == ivec2(0) ? glow > 0.35 ? 1.0 : 0.6 : glow > 0.35 ? 0.3 : 0.15;
}

int boltSide(int up) {
    int piece = up / 6;
    float in6 = float(up - piece * 6) / 6.0;
    int seed = int(bolt()) * 16;
    vec2 ends = vec2(0.0);
    for (int i = 0; i < 2; i++) {
        int k = piece + i;
        ends[i] = k == 0 ? 0.0 : (hash(seed, k, 14.0) - 0.5) * 11.0 + (boltShape() > 0.5 ? (hash(seed, k, 22.0 + boltShape()) - 0.5) * 6.0 : 0.0);
    }
    return int(floor(mix(ends.x, ends.y, in6) + float(up) * 0.12 + 0.5));
}

float boltOver(ivec2 d) {
    int up = -d.y;
    int length = int(boltLength());
    if (up < 0 || up > length || float(up) < float(length) * (1.0 - boltDown())) {
        return 0.0;
    }
    int off = abs(d.x - boltSide(up));
    if (off < 2) {
        return off == 0 ? 1.0 : 0.5;
    }
    int seed = int(bolt()) * 16;
    int many = min(int(boltBranches()), 2 + int(hash(seed, 0, 25.0) * 3.0));
    for (int i = 0; i < many; i++) {
        int from = int(float(length) * (0.3 + 0.6 * (float(i) + hash(seed, i, 26.0)) / float(many)));
        int down = from - up;
        if (down >= 0 && float(down) < float(length) * (0.15 + 0.2 * hash(seed, i, 27.0))) {
            float way = (i & 1) == 0 ? 1.0 : -1.0;
            int piece = down / 5;
            float jag = mix(piece == 0 ? 0.0 : hash(seed + i, piece, 28.0) - 0.5, hash(seed + i, piece + 1, 28.0) - 0.5, float(down - piece * 5) / 5.0) * 5.0;
            if (d.x == boltSide(from) + int(floor(way * (1.0 + float(down) * (0.8 + 0.6 * hash(seed, i, 29.0))) + jag + 0.5))) {
                return 0.6;
            }
        }
    }
    return 0.0;
}

bool spark(ivec2 d) {
    if (abs(d.x) > 14 || abs(d.y) > 14) {
        return false;
    }
    float t = boltSparks();
    for (int i = 0; i < 6; i++) {
        vec2 to = vec2(hash(int(bolt()), i, 30.0) - 0.5, -0.6 - 0.8 * hash(int(bolt()), i, 31.0));
        if (t < 3.5 + 3.0 * hash(int(bolt()), i, 32.0) && d == ivec2(floor(vec2(to.x * 3.6 * t, to.y * 2.4 * t + 0.35 * t * t) + 0.5))) {
            return true;
        }
    }
    return false;
}

vec3 rainySky() { return vec3(0.64, 0.70, 0.79) * light(); }

float hardAt(vec2 p) { return gusts() > 0.0 ? mix(0.6, gust(p), min(1.0, gusts())) : 0.6; }

void dull(int kind, float hard, bool wet) {
    if (kind == 1) {
        lay(vec3(0.01, 0.015, 0.03), min(0.8, rainDark()));
        lay(rainySky() * 0.62, wet ? min(0.5, rains() * 0.18) : 0.0);
        lay(rainySky(), min(0.6, gustsFar() * hard * 0.21));
    } else if (kind == 2 && snows() > 0.0) {
        lay(vec3(0.6, 0.66, 0.78) * light(), min(0.5, rainDark()));
    }
}

void falling(ivec2 g, int kind, float hard, bool wet) {
    if (kind == 1 && rains() > 0.0) {
        float r = rains() * (0.35 + 0.9 * hard);
        lay(rainySky(), splash(g, min(1.0, r), wet) * 0.9);
        lay(rainySky() * 1.05, drops(g, min(1.0, r * 0.7), ivec2(5, 11), 2, 13.0, 1.0) ? 0.3 : 0.0);
        lay(vec3(0.86, 0.92, 1.0) * light(), drops(g, min(1.0, r * 0.55), ivec2(8, 19), 4, 20.0, 21.0) ? 0.7 : 0.0);
    } else if (kind == 2 && snows() > 0.0) {
        lay(vec3(1.0) * light(), flake(g, min(1.4, snows())));
    }
}

bool flatAt(ivec2 a, ivec4 d) {
    int far = 2 * max(1, int(grid() / wide() + 0.5));
    for (int i = 0; i < 4; i++) {
        ivec2 b = a + (i < 2 ? ivec2(i * 2 - 1, 0) : ivec2(0, i * 2 - 5)) * far;
        if (b.x >= 0 && b.y >= 0 && b.x < side() && b.y < side()) {
            ivec4 o = at(b);
            if (o.rg != d.rg || o.b != 0 || (o.a & 48) != 0) {
                return false;
            }
        }
    }
    return true;
}

bool soaks(vec3 c, ivec4 d) {
    return !isLeaf(d) && (d.a & 64) == 0 && (c.r <= 0.6 || c.r <= c.b * 1.18) && min(c.r, min(c.g, c.b)) <= 0.8;
}

bool isHard(vec3 c) { return c.g < c.r * 1.03 || c.g < c.b * 1.15; }

void wetted(ivec2 m, ivec4 there, ivec2 g, vec2 p, ivec4 d, vec3 bare) {
    if (!soaks(bare, d)) {
        return;
    }
    vec3 mid = fetch(m).rgb;
    bool top = !isWall(d) && !isWall(there) && there.b == 0 && soaks(mid, there);
    if (isHard(bare)) {
        lay(vec3(0.04, 0.05, 0.08), 0.3 * wetGround());
        lay(rainySky(), top && isHard(mid) && hash(g.x, g.y, 17.0) > 0.8 ? 0.25 * wetGround() : 0.0);
    }
    if (puddles() > 0.0 && top) {
        float n = noise(p, vec2(0.17, 0.23), vec2(0.0)) * 0.75 + noise(p, vec2(0.45, 0.6), vec2(0.0)) * 0.25;
        if (n > 1.0 - 0.3 * min(1.5, puddles()) && flatAt(m, there)) {
            lay(rainySky() * 0.9, 0.65);
            lay(vec3(0.9, 0.95, 1.0) * light(), splash(g, min(1.0, rains() * 2.0), true));
        }
    }
}

int kindOf(ivec4 square, float y) {
    int line = square.b | (square.a & 3) << 8;
    return line == 0 ? 0 : line == 1 || line < 1023 && floor(y) + 128.0 >= float(line) ? 2 : 1;
}

vec4 squareAt(ivec2 q, int many, int which) {
    if (repeats()) {
        q = (corner / side() * many + q) & (textureSize(Sampler1, 0).y - 1);
    }
    return texelFetch(Sampler1, ivec2(q.x * 3 + which, q.y), 0);
}

vec4 weather(ivec2 a, ivec2 region) {
    vec4 bare = fetch(a);
    ivec4 d = at(a);
    if (bare.a < 0.5 || d == ivec4(0)) {
        return vec4(0.0);
    }
    float w = wide();
    ivec2 m;
    ivec2 g = onGrid(a, region, m);
    ivec4 there = at(m);
    if (there == ivec4(0)) {
        there = d;
        m = a;
    }
    float y = tall(there);
    bool wet = isWet(there);
    vec2 p = place(m, y) + vec2(region) * 512.0;
    int many = repeats() ? 128 : textureSize(Sampler1, 0).y;
    ivec2 q = m * many / side();
    ivec4 here = ivec4(squareAt(q, many, 1) * 255.0 + 0.5);
    ivec2 near = clamp(q + ivec2(floor((vec2(hash(g.x, g.y, 15.0), hash(g.x, g.y, 16.0)) - 0.5) * 4.0)), ivec2(0), ivec2(many - 1));
    if (lavaGlows() > 0.0 && !isWet(d) && (d.a & 64) != 0) {
        ivec2 own = a * many / side();
        ivec4 lava = own == q ? here : ivec4(squareAt(own, many, 1) * 255.0 + 0.5);
        ivec2 block = ivec2((vec2(a) + 0.5) * w) & 3;
        int bit = block.y * 4 + block.x;
        if (w > 1.5 ? (lava.r | lava.g) != 0 : ((bit < 8 ? lava.r : lava.g) >> (bit & 7) & 1) != 0) {
            float t = floor(clock() * 4.0) / 4.0;
            float n = noise(p, vec2(0.11, 0.14), vec2(-t * 0.05, t * 0.07)) * 0.65 + noise(p, vec2(0.5), vec2(t * 0.08, -t * 0.05)) * 0.35;
            if (n < 0.42) {
                lay(vec3(0.5, 0.08, 0.0), min(0.8, 0.3 * lavaGlows()));
            } else if (n > 0.58) {
                over.rgb += (bare.rgb * 0.55 + vec3(0.12, 0.08, 0.0)) * 0.7 * lavaGlows();
            }
        }
    }
    if (fog() > 0.0 && y < fogTop()) {
        vec2 f = p - moved(vec2(3.0, -1.0));
        float much = min(1.0, (fogTop() - y) / fogDeep() * 1.6) * smoothstep(0.2, 0.72, noise(f, vec2(0.02, 0.045), vec2(0.0)) * 0.65
            + noise(f, vec2(0.07, 0.15), vec2(0.0)) * 0.35);
        much = floor(much * 3.0 + 0.5) / 3.0;
        if (much > 0.0) {
            vec4 colour = squareAt(near, many, 0);
            colour = colour.a > 0.0 ? colour : squareAt(q, many, 0);
            lay(colour.rgb * light(), much * fog() * colour.a);
        }
    }
    int kind = kindOf(here, y);
    if (kind == 1 && !isWet(d) && wetGround() > 0.0) {
        wetted(m, there, g, p, d, bare.rgb);
    }
    float hard = gustsFar() > 0.0 || rains() > 0.0 ? hardAt(p) : 0.0;
    dull(kindOf(ivec4(squareAt(near, many, 1) * 255.0 + 0.5), y), hard, isWet(d));
    falling(g, kind, hard, wet);
    if (floats() > 0.0) {
        vec4 floating = squareAt(q, many, 2);
        if (floating.a > 0.0) {
            lay(floating.rgb, mote(g, min(1.0, floating.a * floats())));
        }
    }
    if (fireflies() > 0.0 && here.a > 3 && (there.a & 15) < 14) {
        lay(vec3(0.88, 0.96, 0.42), firefly(g, float(here.a >> 2) / 63.0 * fireflies()));
    }
    if (lightning() > 0.0) {
        over.rgb += (bare.rgb * 0.6 + vec3(0.04, 0.05, 0.09)) * lightning() * (1.0 - over.a * 0.5);
    }
    if (bolt() > 0.0) {
        float one = grid();
        ivec2 from = g - ivec2(boltAt() / one);
        float across = WORLD / one;
        from -= ivec2(floor(vec2(from) / across + 0.5) * across);
        float near = 1.0 - length(vec2(from)) * one / max(1.0, boltReach());
        if (near > 0.0 && boltGround() > 0.0) {
            over.rgb += (bare.rgb * 0.85 + vec3(0.07, 0.07, 0.12)) * ceil(near * 4.0) * 0.25 * boltGround() * (1.0 - over.a * 0.5);
        }
        float b = boltBright() > 0.0 ? boltOver(from) : 0.0;
        lay(b > 0.9 ? vec3(1.0) : vec3(0.70, 0.72, 1.0), min(1.0, b * (b > 0.9 ? 1.0 : 1.4)) * boltBright());
        lay(vec3(1.0, 0.88, 0.62), boltSparks() > 0.0 && spark(from) ? 0.9 : 0.0);
    }
    return over;
}

vec4 flashed(ivec2 a, ivec2 region) {
    vec4 bare = fetch(a);
    ivec4 d = at(a);
    if (bare.a < 0.5) {
        return vec4(0.0);
    }
    vec3 c = flashLight();
    float most = max(c.r, max(c.g, c.b));
    if (d == ivec4(0)) {
        return vec4(c * min(0.8, 0.13 / max(most, 0.001)), 0.0);
    }
    ivec2 m;
    onGrid(a, region, m);
    float lit = textureSize(Sampler1, 0).x == textureSize(Sampler0, 0).x ? texelFetch(Sampler1, stored(isWall(at(m)) == isWall(d) ? m : a), 0).r : 1.0;
    if (isWall(d)) {
        lit *= clamp(toSun().z * 1.6 + 0.2, 0.0, 1.0);
    }
    return vec4(c * (bare.rgb * 0.95 + 0.04) * mix(flashLeft(), 1.0, lit), most * 0.5);
}

vec4 weatherDrawn(vec2 uv, vec4 how) {
    int red = int(how.r * 255.0 + 0.5);
    int what = int(how.b * 255.0 + 0.5);
    ivec2 region = ivec2(red & 15, red >> 4);
    ivec2 a = ivec2(floor(uv * float(side())));
    if (repeats()) {
        region = (region + enter(a)) & 15;
    }
    a = clamp(a, ivec2(0), ivec2(side() - 1));
    vec4 c = what == 1 ? flashed(a, region) : weather(a, region);
    return c * how.a;
}

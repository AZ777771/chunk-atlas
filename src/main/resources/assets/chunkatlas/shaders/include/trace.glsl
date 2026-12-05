float lightGrid() { return max(wide(), fract(n12.z) > 0.225 ? 0.5 : 1.0); }

vec3 middle(ivec2 a, ivec4 d, float y) {
    vec2 p = place(a, y);
    float e = lightGrid();
    if (e <= wide()) {
        return vec3(p.x, y, p.y);
    }
    vec3 m = (floor(vec3(p.x, y, p.y) / e + 0.001) + 0.5) * e;
    return isWall(d) ? vec3(m.xy, floor(p.y + 0.5)) : vec3(m.x, y, m.z);
}

ivec2 first(ivec2 a, ivec4 d, float y) {
    int r = int(lightGrid() / wide() + 0.5) - 1;
    if (r < 1) {
        return a;
    }
    vec3 m = middle(a, d, y);
    for (int z = -r; z <= r; z++) {
        for (int x = -r; x <= r; x++) {
            ivec2 b = a + ivec2(x, z);
            if (b.x >= 0 && b.y >= 0 && b.x < side() && b.y < side()) {
                ivec4 e = at(b);
                if (e != ivec4(0) && isWet(e) == isWet(d) && isWall(e) == isWall(d) && isLeaf(e) == isLeaf(d) && (isWall(d) || tall(e) == y) && middle(b, e, tall(e)) == m) {
                    return b;
                }
            }
        }
    }
    return a;
}

#ifdef TRACE

const int SEED = 0;
const int CARRY = 3;
const float FAR = 63.0;
const float CROWN = 3.0;

vec2 origin;
float tallest;
vec3 even;
vec3 fromSun;
vec3 fromSky;

vec3 linear(vec3 c) { return c * c; }

vec3 lampsGive(float near) {
    if (own()) {
        return linear(night() * lampLight() * pow(near, 1.35));
    }
    if (game()) {
        float l = near / (4.0 - 3.0 * near) * 1.4;
        return linear(l * vec3(1.0, 0.847, 0.549));
    }
    return lampLight() * lamps() * pow(near, 1.7);
}

void lights() {
    if (own()) {
        vec3 night1 = mix(vec3(1.0), moonLight(), night());
        fromSky = linear(shadeLeaves() * night1);
        fromSun = max(linear(night1) - fromSky, 0.0);
    } else if (game()) {
        fromSky = linear(skyLight() * shadeLeft()) + 0.001;
        fromSun = max(linear(skyLight() * warmSun()) - fromSky, 0.0);
    } else {
        fromSky = shadeLight() + 0.001;
        fromSun = sunLight();
    }
    fromSun *= sunShines() > 0.5 ? 1.0 : 0.0;
}

vec3 column(ivec2 c) {
    ivec2 n = textureSize(Sampler1, 0);
    vec3 none = vec3(-1000.0);
    if (c.x < 0 || c.y < 0 || c.y >= n.y || c.x >= (own() ? n.x : n.x * 2)) {
        return none;
    }
    ivec4 t = ivec4(texelFetch(Sampler1, own() ? c : ivec2(c.x >> 1, c.y), 0) * 255.0 + 0.5);
    if (own()) {
        float top = float(t.r | t.g << 8) / 16.0 - 128.0;
        return t.r + t.g == 0 ? none : t.b == 0 ? vec3(top - float(t.a), none.yz) : vec3(top - float(t.a), top, top - float(t.b));
    }
    int v = (c.x & 1) == 0 ? t.r | t.g << 8 : t.b | t.a << 8;
    float top = float(v & 0x7FFF) / 16.0 - 128.0;
    return v == 0 ? none : v > 0x7FFF ? vec3(none.x, top, top - CROWN) : vec3(top, none.yz);
}

vec2 inColumns(vec2 p) { return vec2(p.x + 64.0, p.y - rowsFrom) / cell; }

float summit(vec2 p) {
    vec3 c = column(ivec2(floor(inColumns(p))));
    return max(c.x, c.y);
}

bool ray(vec3 p, vec3 d, out vec3 hit, out vec3 face) {
    vec2 from = inColumns(p.xz);
    ivec2 c = ivec2(floor(from));
    ivec2 way = ivec2(d.x < 0.0 ? -1 : 1, d.z < 0.0 ? -1 : 1);
    vec2 each = cell / max(abs(d.xz), vec2(0.00001));
    vec2 next = (vec2(c + max(way, ivec2(0))) - from) * vec2(way) * each;
    vec2 room = (FAR - (p.xz - origin) * vec2(way)) / max(abs(d.xz), vec2(0.00001));
    float end = min(room.x, room.y);
    float t = 0.0;
    bool inside = true;
    face = vec3(0.0, 1.0, 0.0);
    for (int i = 0; i < 140 && t < end; i++) {
        vec3 k = column(c);
        float t1 = min(next.x, next.y);
        float y0 = p.y + d.y * t;
        float y1 = p.y + d.y * t1;
        bool deep = y0 < k.x || y0 < k.y && y0 > k.z;
        if (deep) {
            if (!inside) {
                hit = p + d * t;
                return true;
            }
            if (i == 0 && y1 >= max(k.x, k.y)) {
                hit = p;
                face = vec3(0.0, -1.0, 0.0);
                return true;
            }
        } else {
            inside = false;
            float at = d.y < 0.0 ? (y0 >= k.y && y1 < k.y ? k.y : y0 >= k.x && y1 < k.x ? k.x : -2000.0) : y0 <= k.z && y1 > k.z ? k.z : -2000.0;
            if (at > -999.0) {
                hit = p + d * ((at - p.y) / d.y);
                face = vec3(0.0, d.y < 0.0 ? 1.0 : -1.0, 0.0);
                return true;
            }
        }
        if (y1 > tallest && d.y >= 0.0) {
            return false;
        }
        t = t1;
        if (next.x < next.y) {
            next.x += each.x;
            c.x += way.x;
            face = vec3(float(-way.x), 0.0, 0.0);
        } else {
            next.y += each.y;
            c.y += way.y;
            face = vec3(0.0, 0.0, float(-way.y));
        }
    }
    return false;
}

bool free(vec3 p, vec3 d) {
    vec3 hit;
    vec3 face;
    return !ray(p, d, hit, face);
}

ivec2 pixel(vec3 p) { return ivec2(floor(vec2(p.x, p.z - (p.y - SEA) * lean()) / wide())); }

bool within1(ivec2 b) { return b.x >= 0 && b.y >= 0 && b.x < side() && b.y < side(); }

vec4 stuff(vec3 p, vec3 face) {
    vec3 q = p - face * 0.02;
    float near = 0.8 * max(1.0, wide());
    for (int i = face.y < -0.5 || face.z < -0.5 || abs(face.x) > 0.5 ? 1 : 0; i < 2; i++) {
        float y = i == 0 ? p.y : summit(q.xz);
        ivec2 b = pixel(vec3(q.x, y - 0.01, q.z));
        if (within1(b)) {
            ivec4 e = at(b);
            if (e != ivec4(0) && abs(tall(e) - y) < near) {
                if (isWet(e)) {
                    return vec4(0.02, 0.05, 0.065, 0.0);
                }
                return vec4(linear(texelFetch(Sampler0, b, 0).rgb) * (i == 0 ? 1.0 : 0.85), (e.a & 64) != 0 ? 1.0 : float(e.a & 15) / 15.0);
            }
        }
    }
    return vec4(even, 0.0);
}

vec2 random(vec2 a, float k, float n) {
    return fract(vec2(hash(a + k * 17.31), hash(a.yx + k * 31.7 + 5.0)) + n * vec2(0.754877666, 0.569840291));
}

vec3 onto(vec3 d, vec2 u, float wide1, float up) {
    vec3 s = normalize(cross(d, abs(d.y) > 0.9 ? vec3(1.0, 0.0, 0.0) : vec3(0.0, 1.0, 0.0)));
    float r = sqrt(u.x) * wide1;
    return normalize(d * up + (s * cos(6.2832 * u.y) + cross(d, s) * sin(6.2832 * u.y)) * r);
}

vec3 away(vec3 face, vec2 u) { return onto(face, u, 1.0, sqrt(max(0.001, 1.0 - u.x))); }

vec3 lightAt(vec3 p, vec3 face, float near, vec2 u, bool more) {
    vec3 l = lampsGive(near);
    float turned = dot(face, toSun());
    p += face * 0.04;
    if (turned > 0.0 && fromSun.g > 0.0 && free(p, toSun())) {
        l += fromSun * (face.y > 0.5 ? 1.0 : turned);
    }
    if (!more) {
        return l + fromSky * (face.y > 0.5 ? 0.8 : face.y < -0.5 ? 0.15 : 0.5);
    }
    vec3 d = away(face, u);
    vec3 hit;
    vec3 other;
    if (!ray(p, d, hit, other)) {
        return l + (d.y > 0.0 ? fromSky : even * (fromSky + fromSun * 0.7));
    }
    vec4 s = stuff(hit, other);
    float o = dot(other, toSun());
    vec3 e = fromSky * 0.5 + lampsGive(s.a);
    if (o > 0.0 && fromSun.g > 0.0 && free(hit + other * 0.04, toSun())) {
        e += fromSun * (other.y > 0.5 ? 1.0 : o);
    }
    return l + s.rgb * e;
}

vec4 tried(ivec2 a, ivec4 d, float y, float n, bool more) {
    vec3 m1 = middle(a, d, y);
    vec2 p = m1.xz;
    y = m1.y;
    vec2 s = floor((isWall(d) ? m1.xy : m1.xz) / lightGrid()) + 7.0;
    vec3 hit;
    vec3 other;
    origin = p;
    if (isWet(d)) {
        if (mirrors() <= 0.0 || !more || (d.a & 16) != 0) {
            return vec4(0.0);
        }
        vec2 u = random(s, 0.0, n) - 0.5;
        vec3 up = normalize(vec3(u.x * 0.06, 1.0, u.y * 0.06));
        vec3 r = reflect(-normalize(vec3(0.0, 1.0, lean())), up);
        if (!ray(vec3(p.x, max(y, summit(p)) + 0.05, p.y), r, hit, other)) {
            return vec4(0.0);
        }
        vec4 m = stuff(hit, other);
        return vec4(m.rgb * lightAt(hit, other, m.a, random(s, 2.0, n), false) / fromSky, 1.0);
    }
    bool wall = isWall(d);
    bool leaf = isLeaf(d);
    vec3 face = wall ? vec3(0.0, 0.0, 1.0) : vec3(0.0, 1.0, 0.0);
    vec3 at1 = vec3(p.x, y, p.y);
    if (wall) {
        at1.z = floor(p.y / cell + 0.5) * cell + 0.04;
    } else {
        float h = summit(p);
        at1.y = (h > y && (h - y < 1.01 || wide() > 1.5) ? h : y) + 0.04;
    }
    float sun = 0.0;
    if (fromSun.g > 0.0) {
        vec3 to = onto(toSun(), random(s, 0.0, n), 0.022, 1.0);
        sun = free(at1 + (leaf ? to * 0.6 : vec3(0.0)), to) ? 1.0 : 0.0;
    }
    vec3 to = away(face, random(s, 1.0, n));
    vec3 l;
    if (!ray(at1, to, hit, other)) {
        l = to.y > -0.02 ? vec3(1.0) : even * (fromSky + fromSun * 0.7) / fromSky;
    } else {
        vec4 m = stuff(hit, other);
        l = m.rgb * lightAt(hit, other, m.a, random(s, 2.0, n), more) / fromSky;
    }
    return vec4(min(l / (wall ? 0.62 : 1.0), 8.0), sun);
}

vec4 before(ivec2 a, ivec4 d, float y, int tries) {
    int n = side();
    vec4 own1 = texelFetch(Sampler3, ivec2(a.x, a.y + n), 0);
    if (tries > 7) {
        return own1;
    }
    int step1 = (tries < 3 ? 3 : tries < 6 ? 2 : 1) * int(lightGrid() / wide() + 0.5);
    vec3 sum = own1.rgb;
    float all = 1.0;
    for (int i = 0; i < 8; i++) {
        int k = i < 4 ? i : i + 1;
        ivec2 b = a + ivec2(k % 3 - 1, k / 3 - 1) * step1;
        if (within1(b)) {
            ivec4 e = at(b);
            if (e != ivec4(0) && isWet(e) == isWet(d) && isWall(e) == isWall(d) && isLeaf(e) == isLeaf(d) && abs(tall(e) - y) < (isWall(d) ? 2.0 : 0.6)) {
                sum += texelFetch(Sampler3, ivec2(b.x, b.y + n), 0).rgb;
                all += 1.0;
            }
        }
    }
    return vec4(isWet(d) ? own1.rgb : sum / all, own1.a);
}

vec4 traced(ivec2 a, int how, int more) {
    int n = side();
    ivec4 d = at(a);
    int bounces = how >> 19;
    if (bounces == CARRY) {
        int had = textureSize(Sampler3, 0).x;
        a = first(a, d, tall(d));
        return texelFetch(Sampler3, ivec2(a.x * had / n, a.y * had / n + had), 0);
    }
    if (d == ivec4(0)) {
        return vec4(1.0);
    }
    if (bounces == SEED) {
        vec4 s = texelFetch(Sampler3, first(a, d, tall(d)), 0);
        return isWet(d) ? vec4(0.0) : vec4(vec3(own() ? 1.0 : s.a), s.r);
    }
    cell = own() ? 640.0 / float(textureSize(Sampler1, 0).x) : max(1.0, wide());
    tallest = float(more) - 128.0;
    lights();
    fromSky = max(fromSky, 0.0005);
    int tries = how >> 12 & 127;
    float y = tall(d);
    vec4 now = tried(a, d, y, float(how & 4095), bounces > 1);
    a = first(a, d, y);
    return mix(before(a, at(a), tall(at(a)), tries), now, 1.0 / float(tries + 1));
}

#else

bool kept() { return paths() > 0.0 && textureSize(Sampler1, 0).y > textureSize(Sampler1, 0).x; }

vec4 pathLight(ivec2 a, ivec4 d, inout vec4 sun) {
    if (!kept() || isWet(d)) {
        return vec4(1.0, 1.0, 1.0, sun.r);
    }
    vec4 k = texelFetch(Sampler1, ivec2(a.x, a.y + side()), 0);
    sun.a = mix(sun.a, 1.0, paths());
    return vec4(mix(vec3(1.0), k.rgb, paths()), k.a);
}

vec3 mirrored(vec3 c, ivec2 a, ivec4 d, vec2 base, vec3 all, bool shown) {
    if (mirrors() <= 0.0 || !kept()) {
        return c;
    }
    ivec2 b = first(a, d, tall(d));
    if (waterMoves() > 0.0 && !own() && wide() < 1.5) {
        vec2 p = middle(a, d, tall(d)).xz + base;
        float t = floor(clock() * 8.0) / 8.0;
        float wave = noise(p, vec2(0.5, 0.9), vec2(t * 0.5, -t * 0.35)) + noise(p, vec2(1.1, 1.7), vec2(-t * 0.6, -t * 0.2)) - 1.0;
        b = other(b, b + ivec2(wave > 0.3 ? 1 : wave < -0.3 ? -1 : 0, 0) * int(lightGrid() / wide() + 0.5), d, tall(d));
    }
    vec4 k = texelFetch(Sampler1, ivec2(b.x, b.y + side()), 0);
    vec3 m = k.rgb / max(k.a, 0.01);
    return mix(c, (shown ? sqrt(m) : m) * all, mirrors() * 0.6 * k.a);
}

#endif

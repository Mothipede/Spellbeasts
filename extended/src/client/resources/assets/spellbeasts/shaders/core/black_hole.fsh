#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:globals.glsl>

// A flat picture of a black hole, painted anew every frame in squares as large as the pixels of a texture.
// LOOK says which one. All lengths are counted in radii of the hole.

layout(location = 0) in vec2 place;

layout(location = 0) out vec4 fragColor;

const float PIXELS = 26.0; // from the middle of the hole to its edge
const float TURN = 6.2831853;

float random(vec2 cell) {
    vec3 p = fract(vec3(cell.xyx) * 0.1031);
    p += dot(p, p.yzx + 33.33);
    return fract((p.x + p.y) * p.z);
}

// Streaks that circle the middle, the inner ones faster. Every ring makes whole turns in the 20 minutes after which GameTime
// starts again, so nobody sees a jump. From 0 to 1.
float streaks(float around, float r, float rings, float speed) {
    float ring = floor(r * rings);
    float turns = max(1.0, round(speed / pow(max(r, 0.5), 1.5)));
    float spots = max(3.0, round(r * 5.0));
    float x = fract(around + GameTime * turns + random(vec2(ring, 7.0))) * spots;
    float from = random(vec2(floor(x), ring));
    float to = random(vec2(mod(floor(x) + 1.0, spots), ring));
    return mix(from, to, smoothstep(0.0, 1.0, fract(x)));
}

float around(vec2 p) {
    return atan(p.y, p.x) / TURN;
}

vec2 turned(vec2 p, float degrees) {
    float a = radians(degrees), s = sin(a), c = cos(a);
    return vec2(c * p.x - s * p.y, s * p.x + c * p.y);
}

vec4 over(vec4 front, vec4 back) {
    float a = front.a + back.a * (1.0 - front.a);
    return a == 0.0 ? vec4(0.0) : vec4((front.rgb * front.a + back.rgb * back.a * (1.0 - front.a)) / a, a);
}

// Six colours from dark to bright and nothing in between. The darkest ones let the stars through.
vec4 paint(float light, vec3 dark, vec3 middle, vec3 bright) {
    float shade = floor(clamp(light, 0.0, 1.0) * 6.99);
    if (shade < 1.0) {
        return vec4(0.0);
    }
    shade = (shade - 1.0) / 5.0;
    vec3 color = shade < 0.5 ? mix(dark, middle, shade * 2.0) : mix(middle, bright, shade * 2.0 - 1.0);
    return vec4(color, min(1.0, 0.55 + shade * 1.5));
}

const vec4 HOLE = vec4(0.0, 0.0, 0.0, 1.0);

// A flat disk of fire, seen nearly from the side. The hole bends the light of its far half up and down around itself.
vec4 ringOfFire(vec2 p) {
    p = turned(p, 14.0);
    float r = length(p);
    vec3 dark = vec3(0.36, 0.07, 0.02), middle = vec3(0.95, 0.42, 0.08), bright = vec3(1.0, 0.95, 0.78);
    vec4 color = vec4(0.0);
    // Bent light, widest above the hole.
    float wide = 0.42 + 0.5 * smoothstep(-0.6, 1.0, p.y / max(r, 0.01));
    float out1 = (r - 1.08) / wide;
    if (out1 > 0.0) {
        color = paint(1.05 * exp(-out1 * 1.7) * (0.62 + 0.55 * streaks(around(p), r, 9.0, 150.0)), dark, middle, bright);
    }
    if (r < 1.0) {
        color = HOLE;
    } else if (r < 1.09) {
        color = vec4(bright, 1.0);
    }
    // The near half lies in front of the hole.
    vec2 flatter = vec2(p.x, p.y / 0.17);
    float far = length(flatter);
    if (far > 1.5 && far < 4.7 && (p.y < 0.0 || r > 1.5)) {
        float light = pow(1.0 - (far - 1.5) / 3.2, 0.9) * (0.55 + 0.75 * streaks(around(flatter), far, 7.0, 150.0));
        // What comes towards us shines brighter.
        light *= 1.0 - 0.28 * p.x / max(far, 0.01);
        color = over(paint(light, dark, middle, bright), color);
    }
    return color;
}

// The light of a sun goes out behind it. Red threads are drawn into it from all sides.
vec4 blackSun(vec2 p) {
    float r = length(p), a = around(p);
    if (r < 1.0) {
        return HOLE;
    }
    if (r < 1.1) {
        return vec4(1.0, 0.93, 0.88, 1.0);
    }
    vec3 dark = vec3(0.24, 0.0, 0.02), middle = vec3(0.8, 0.05, 0.06), bright = vec3(1.0, 0.75, 0.62);
    float light = 0.0;
    // Three layers of threads, each bent and turning in its own way, so that they cross.
    for (int i = 0; i < 3; i++) {
        float layer = float(i), many = 64.0 + 23.0 * layer;
        float bent = fract(a + (0.05 + 0.07 * layer) * log(r) + GameTime * (4.0 + 5.0 * layer)) * many;
        float seed = random(vec2(floor(bent), 3.0 + layer));
        float reach = 1.3 + 3.4 * seed * seed * seed;
        float thin = 1.0 - (r - 1.0) / (reach - 1.0);
        if (thin > 0.0 && abs(fract(bent) - 0.5) < 0.2 + 0.3 * thin) {
            // Light that runs inwards along the thread.
            float drop = pow(fract(r * 0.45 + GameTime * 170.0 + seed * 7.0), 4.0);
            light = max(light, pow(thin, 0.7) * 0.68 + 0.38 * drop);
        }
    }
    float crown = exp(-(r - 1.1) * 2.3) * (0.85 + 0.25 * streaks(a, r, 9.0, 60.0));
    return paint(max(light, crown), dark, middle, bright);
}

// Dust and stars run down into it in long arms, as in a drain.
vec4 whirlpool(vec2 p) {
    p = turned(p, -18.0);
    p.y /= 0.62;
    float r = length(p), a = around(p);
    if (length(vec2(p.x, p.y * 0.8)) < 1.0) {
        return HOLE;
    }
    float arm = 0.5 + 0.5 * cos(TURN * (2.0 * a + 1.15 * log(r) + GameTime * 20.0));
    arm = max(arm, 0.62 * (0.5 + 0.5 * cos(TURN * (3.0 * a + 1.7 * log(r) + GameTime * 30.0 + 0.3))));
    float light = pow(arm, 1.5) * (0.45 + 0.75 * streaks(a + 0.5 * log(r), r, 6.0, 40.0)) * smoothstep(5.6, 1.2, r) * 1.15;
    light += 0.9 * exp(-(r - 1.0) * 3.5);
    vec3 cool = mix(vec3(0.46, 0.25, 0.78), vec3(0.16, 0.55, 0.6), smoothstep(1.8, 4.0, r));
    vec4 color = paint(light, cool * 0.32, cool, vec3(0.96, 0.92, 1.0));
    // Single stars that ride on the arms.
    float ring = floor(r * 9.0), turns = round(40.0 / pow(r, 1.5)), count = round(r * 60.0);
    float spot = floor(fract(a + GameTime * turns) * count);
    if (random(vec2(spot, ring + 50.0)) > 0.985 - 0.02 * arm && r < 5.5) {
        color = vec4(0.95, 0.95, 1.0, 1.0);
    }
    return color;
}

// Nothing but a hole. One only sees it because the stars around it are drawn out into circles.
vec4 starCircles(vec2 p) {
    float r = length(p), a = around(p);
    if (r < 1.0) {
        return HOLE;
    }
    float ring = floor(r * PIXELS / 3.0);
    if (fract(r * PIXELS / 3.0) > 0.6 || r > 5.1) {
        return vec4(0.0);
    }
    float close = 1.0 - (r - 1.0) / 4.1;
    float turns = round(110.0 / pow(r, 1.5));
    vec4 color = vec4(0.0);
    for (int i = 0; i < 3; i++) {
        vec2 seed = vec2(ring, float(i) * 11.0 + 1.0);
        if (random(seed) > 0.25 + 0.75 * close) {
            continue;
        }
        float length1 = (0.03 + 0.22 * random(seed + 20.0)) * (0.25 + close);
        float behind = fract(a + GameTime * turns + random(seed + 40.0));
        if (behind < length1) {
            float light = (1.0 - behind / length1) * (0.45 + 0.6 * random(seed + 60.0));
            float kind = random(seed + 80.0);
            vec3 tone = kind < 0.6 ? vec3(0.86, 0.87, 0.95) : kind < 0.8 ? vec3(0.4, 0.8, 0.76) : vec3(0.68, 0.5, 0.88);
            vec4 trail = paint(light + 0.15, tone * 0.3, tone * 0.75, mix(tone, vec3(1.0), 0.6));
            color = color.a > trail.a ? color : trail;
        }
    }
    return color;
}

// It eats a sun. The sun hangs in the west, where the light of the colosseum comes from.
vec4 eatenSun(vec2 p) {
    vec3 dark = vec3(0.42, 0.06, 0.03), middle = vec3(0.98, 0.45, 0.1), bright = vec3(1.0, 0.94, 0.7);
    float r = length(p), a = around(p);
    vec4 color = vec4(0.0);
    vec2 sun = vec2(-3.1, 1.6);
    vec2 q = (p - sun) * 1.1;
    vec2 inwards = normalize(-sun);
    // Its fire leaves it on the side of the hole, runs around the hole one and a half times and falls in.
    float way = fract(a - around(sun));
    for (int i = 0; i < 2; i++) {
        float gone = (way + float(i)) / 1.6;
        float left = max(0.0, 1.0 - gone);
        float middleLine = 1.1 + 2.5 * pow(left, 2.0);
        float thick = 0.1 + 0.42 * left * smoothstep(-0.18, 0.25, gone);
        float off = abs(r - middleLine) / thick;
        if (off < 1.0) {
            color = over(paint((1.05 - off * off * 0.8) * (0.5 + 0.65 * streaks(a, r, 10.0, 130.0)), dark, middle, bright), color);
        }
    }
    float glow = exp(-(r - 1.06) * 4.0) * (0.75 + 0.35 * streaks(a, r, 9.0, 150.0));
    color = over(color, paint(glow, dark, middle, bright));
    // The sun, a little drawn out towards the hole.
    float along = dot(q, inwards), side = dot(q, vec2(-inwards.y, inwards.x));
    float d = length(vec2(along > 0.0 ? along * 0.85 : along, side * (1.0 + 0.3 * max(along, 0.0))));
    if (d < 1.5) {
        vec2 cell = floor(q * PIXELS / 2.0);
        float beat = GameTime * 1500.0 + random(cell) * 9.0;
        float boil = mix(random(cell + mod(floor(beat), 1500.0) * 0.37), random(cell + mod(floor(beat) + 1.0, 1500.0) * 0.37), fract(beat));
        float light = d < 0.95 ? 0.98 - 0.25 * d * d + 0.16 * (boil - 0.5) : 0.62 - (d - 0.95) * 1.1 + 0.18 * (boil - 0.5);
        color = over(paint(light, dark, middle, bright), color);
    }
    return r < 1.0 ? HOLE : r < 1.09 ? vec4(bright, 1.0) : color;
}

void main() {
    vec2 p = (floor(place * PIXELS) + 0.5) / PIXELS;
#if LOOK == 1
    fragColor = ringOfFire(p);
#elif LOOK == 2
    fragColor = blackSun(p);
#elif LOOK == 3
    fragColor = whirlpool(p);
#elif LOOK == 4
    fragColor = starCircles(p);
#else
    fragColor = eatenSun(p);
#endif
    if (fragColor.a == 0.0) {
        discard;
    }
}

#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:globals.glsl>

// A black hole that one only sees because the stars around it are drawn out into circles. It is a flat picture, painted anew
// every frame in squares as large as the pixels of a texture. All lengths are counted in radii of the hole.

layout(location = 0) in vec2 place;

layout(location = 0) out vec4 fragColor;

const float PIXELS = 42.0; // from the middle of the hole to its edge
const float REACH = 4.6; // where the last circle is
const float TURN = 6.2831853;

float random(vec2 cell) {
    vec3 p = fract(vec3(cell.xyx) * 0.1031);
    p += dot(p, p.yzx + 33.33);
    return fract((p.x + p.y) * p.z);
}

// Four shades and nothing in between. The darkest lets the stars through.
vec4 paint(float light, vec3 tone) {
    float shade = floor(clamp(light, 0.0, 1.0) * 4.99) / 4.0;
    vec3 color = shade < 0.5 ? mix(tone * 0.3, tone * 0.8, shade * 2.0) : mix(tone * 0.8, mix(tone, vec3(1.0), 0.6), shade * 2.0 - 1.0);
    return vec4(color, min(1.0, 0.55 + shade * 1.5));
}

void main() {
    vec2 p = (floor(place * PIXELS) + 0.5) / PIXELS;
    float r = length(p);
    if (r < 1.0) {
        fragColor = vec4(0.0, 0.0, 0.0, 1.0);
        return;
    }
    // Every circle is two pixels wide, and one stays free beside it.
    float circle = floor(r * PIXELS / 3.0);
    if (r > REACH || fract(r * PIXELS / 3.0) > 0.66) {
        discard;
    }
    float close = 1.0 - (r - 1.0) / (REACH - 1.0);
    // The inner ones are faster. Each makes whole turns in the 20 minutes after which GameTime starts again, so nobody sees a jump.
    // It has to be one speed for the whole circle, or its pixels would drift apart.
    float turns = round(170.0 / pow((circle + 0.5) * 3.0 / PIXELS, 1.5));
    float around = atan(p.y, p.x) / TURN - GameTime * turns;
    fragColor = vec4(0.0);
    // Up to three stars share a circle. Each draws a tail behind it that fades.
    for (int i = 0; i < 3; i++) {
        vec2 star = vec2(circle, float(i) * 11.0 + 1.0);
        if (random(star) > 0.25 + 0.75 * close) {
            continue;
        }
        float tail = (0.03 + 0.22 * random(star + 20.0)) * (0.25 + close);
        float behind = fract(random(star + 40.0) - around);
        if (behind < tail) {
            float kind = random(star + 80.0);
            vec3 tone = kind < 0.6 ? vec3(0.86, 0.87, 0.95) : kind < 0.8 ? vec3(0.4, 0.8, 0.76) : vec3(0.68, 0.5, 0.88);
            vec4 color = paint((1.0 - behind / tail) * (0.5 + 0.6 * random(star + 60.0)) + 0.1, tone);
            fragColor = color.a > fragColor.a ? color : fragColor;
        }
    }
    if (fragColor.a == 0.0) {
        discard;
    }
}

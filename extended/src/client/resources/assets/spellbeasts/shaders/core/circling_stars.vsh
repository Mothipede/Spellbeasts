#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:globals.glsl>
#include <minecraft:projection.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec2 UV0; // x: how many whole turns around the hole the star makes in the 20 minutes of GameTime
layout(location = 2) in vec4 Color;

layout(location = 0) out vec4 starColor;

void main() {
    float turn = fract(GameTime * UV0.x) * 6.2831853;
    float s = sin(turn), c = cos(turn);
    vec3 at = vec3(c * Position.x - s * Position.y, s * Position.x + c * Position.y, Position.z);
    gl_Position = ProjMat * ModelViewMat * vec4(at, 1.0);
    gl_Position.z = 0.0; // as far away as anything can be
    starColor = Color;
}

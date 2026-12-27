#version 330
#extension GL_ARB_separate_shader_objects : require

// Seen through an old tube: a little green in everything, lines one can just make out, and a picture that is never quite still.
#include <agalarhack:scene.glsl>

uniform sampler2D InSampler;
uniform sampler2D GlowSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
    vec2 GlowSize;
};

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

void main() {
    vec3 colour = texture(InSampler, texCoord).rgb;
    colour += texture(GlowSampler, texCoord).rgb * vec3(0.86, 1.0, 0.62) * 0.46;
    float bright = grey(colour);
    colour = mix(vec3(bright), colour, 0.80);
    colour *= mix(vec3(0.97, 1.04, 0.86), vec3(1.10, 1.05, 0.83), smoothstep(0.08, 0.70, bright));
    colour = mix(colour, colour * colour * (3.0 - 2.0 * min(colour, 1.0)), 0.34 * smoothstep(0.04, 0.34, bright));
    colour += vec3(0.014, 0.019, 0.011) * (1.0 - smoothstep(0.0, 0.12, bright));
    // As many lines as a set had, whatever the size of the window.
    float line = 0.5 + 0.5 * cos(texCoord.y * 540.0 * 6.2831853);
    colour *= 1.0 - 0.045 * line;
    colour += (chance(gl_FragCoord.xy * 0.5 + fract(Place.z * 7.0) * 91.0) - 0.5) * 0.028;
    vec2 off = texCoord - 0.5;
    colour *= 1.0 - 0.36 * smoothstep(0.18, 0.72, dot(off, off) * 1.5);
    fragColor = vec4(clamp(colour, 0.0, 1.0), 1.0);
}

#version 330
#extension GL_ARB_separate_shader_objects : require

// Light that runs over its edges, blue in the shadows and red where it is bright, and colours that come apart towards the rim.
#include <agalarhack:scene.glsl>

uniform sampler2D InSampler;
uniform sampler2D GlowSampler;

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

void main() {
    vec2 off = texCoord - 0.5;
    vec2 apart = off * dot(off, off) * 0.016;
    vec3 colour = vec3(texture(InSampler, texCoord + apart).r, texture(InSampler, texCoord).g, texture(InSampler, texCoord - apart).b);
    colour += texture(GlowSampler, texCoord).rgb * vec3(1.0, 0.92, 1.05) * mix(0.95, 0.60, Sun.w);
    float bright = grey(colour);
    colour = mix(vec3(bright), colour, 1.14);
    colour *= mix(vec3(0.88, 0.97, 1.16), vec3(1.07, 0.98, 0.98), smoothstep(0.06, 0.60, bright));
    colour = colour * (1.0 + colour * 0.05) / (0.94 + colour * 0.14);
    colour = mix(colour, colour * colour * (3.0 - 2.0 * min(colour, 1.0)), 0.36 * smoothstep(0.04, 0.34, bright));
    colour += vec3(0.008, 0.011, 0.020) * (1.0 - smoothstep(0.0, 0.12, bright));
    colour *= 1.0 - 0.34 * smoothstep(0.20, 0.72, dot(off, off) * 1.5);
    fragColor = vec4(clamp(colour + (dither(gl_FragCoord.xy) - 0.5) / 255.0, 0.0, 1.0), 1.0);
}

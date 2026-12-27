#version 330
#extension GL_ARB_separate_shader_objects : require

// The glow on top, and then the colours of an old painting: warm light, olive shadows, darker towards the edge.
#include <agalarhack:scene.glsl>

uniform sampler2D InSampler;
uniform sampler2D GlowSampler;

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

void main() {
    vec3 colour = texture(InSampler, texCoord).rgb;
    colour += texture(GlowSampler, texCoord).rgb * vec3(1.0, 0.88, 0.62) * 0.42;
    colour *= 1.07;
    float bright = grey(colour);
    colour = mix(vec3(bright), colour, 0.86);
    colour *= mix(vec3(0.95, 1.0, 0.95), vec3(1.07, 1.0, 0.87), smoothstep(0.10, 0.75, bright));
    // Bends over instead of being cut off at white, and digs a little into the dark.
    colour = colour * (1.0 + colour * 0.06) / (0.93 + colour * 0.13);
    // Only where there is light: whoever is out at night still has to see where the ground ends.
    colour = mix(colour, colour * colour * (3.0 - 2.0 * min(colour, 1.0)), 0.30 * smoothstep(0.04, 0.34, bright));
    colour += vec3(0.010, 0.011, 0.014) * (1.0 - smoothstep(0.0, 0.12, bright));
    vec2 off = texCoord - 0.5;
    colour *= 1.0 - 0.38 * smoothstep(0.20, 0.72, dot(off, off) * 1.5);
    fragColor = vec4(clamp(colour + (dither(gl_FragCoord.xy) - 0.5) / 255.0, 0.0, 1.0), 1.0);
}

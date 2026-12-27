#version 330
#extension GL_ARB_separate_shader_objects : require

// What is bright enough to shine beyond its own edges.
uniform sampler2D InSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform Pick {
    float From;
};

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

void main() {
    vec2 away = 1.0 / OutSize;
    vec3 all = vec3(0.0);
    for (int y = 0; y < 2; y++) for (int x = 0; x < 2; x++) all += min(texture(InSampler, texCoord + (vec2(x, y) - 0.5) * away * 0.5).rgb, 1.0);
    all *= 0.25;
    float most = max(all.r, max(all.g, all.b));
    fragColor = vec4(all * smoothstep(From, 1.0, most), 1.0);
}

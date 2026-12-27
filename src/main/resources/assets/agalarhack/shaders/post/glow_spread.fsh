#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform Spread {
    vec2 Way;
};

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

void main() {
    vec2 away = Way / InSize;
    vec3 all = texture(InSampler, texCoord).rgb * 0.1964;
    // Between two points the sampler takes the mean of both, so this is seventeen of them.
    all += (texture(InSampler, texCoord + away * 1.4118).rgb + texture(InSampler, texCoord - away * 1.4118).rgb) * 0.2969;
    all += (texture(InSampler, texCoord + away * 3.2941).rgb + texture(InSampler, texCoord - away * 3.2941).rgb) * 0.0945;
    all += (texture(InSampler, texCoord + away * 5.1765).rgb + texture(InSampler, texCoord - away * 5.1765).rgb) * 0.0104;
    fragColor = vec4(all, 1.0);
}

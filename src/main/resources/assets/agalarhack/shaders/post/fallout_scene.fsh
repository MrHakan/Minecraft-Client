#version 330
#extension GL_ARB_separate_shader_objects : require

// After the end of the world: dust in the air, a sun behind it, and what is left of a city all around.
#include <agalarhack:scene.glsl>

uniform sampler2D InSampler;
uniform sampler2D DepthSampler;
uniform sampler2D ShadeSampler;
uniform sampler2D TownSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
    vec2 DepthSize;
    vec2 ShadeSize;
    vec2 TownSize;
};

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

// How high the picture of the town reaches, as the slope of the view.
const float HIGH = 0.34, LOW = -0.05;

vec2 shade() {
    vec2 all = vec2(0.0);
    for (int y = 0; y < 4; y++) for (int x = 0; x < 4; x++) all += texture(ShadeSampler, texCoord + (vec2(x, y) - 1.5) / ShadeSize).rg;
    return all / 16.0;
}

vec3 dust(vec3 way) {
    float towards = max(0.0, dot(way, Sun.xyz)), dusk = smoothstep(0.42, 0.02, abs(Sun.y));
    vec3 light = mix(vec3(0.66, 0.64, 0.40), vec3(0.86, 0.80, 0.46), pow(towards, 4.0) * 0.7);
    light = mix(light, vec3(0.72, 0.50, 0.24), dusk * (0.35 + 0.5 * pow(towards, 2.0)));
    // At night the ground itself gives off a little.
    vec3 dark = vec3(0.185, 0.225, 0.100);
    return mix(mix(dark, light, Sun.w), Air.rgb, 0.18 + 0.35 * Air.w);
}

vec3 above(vec3 way, vec3 colour) {
    float low = 1.0 - smoothstep(-0.02, 0.70, way.y);
    vec3 high = mix(mix(vec3(0.040, 0.054, 0.032), vec3(0.40, 0.41, 0.28), Sun.w), colour * vec3(0.95, 1.0, 0.82), 0.45);
    vec3 sky = mix(high, dust(way), low * 0.92);
    if (way.y > 0.02) {
        // Banks of dust that drift, further apart overhead than at the horizon.
        float bank = clouds(way.xz / (way.y + 0.12) * 0.9 + Place.z * 0.006);
        sky *= mix(1.0, 0.72 + 0.56 * smoothstep(0.30, 0.75, bank), smoothstep(0.02, 0.20, way.y) * mix(0.6, 1.0, Sun.w));
    }
    return sky;
}

vec3 town(vec3 way, vec3 colour) {
    vec2 at = around(way);
    // The foot of it lies in the dust already, and below that there is nothing but dust.
    float sunk = smoothstep(-0.20, 0.07, at.y);
    at.y = min(1.0 - (at.y - LOW) / (HIGH - LOW), 0.997);
    if (at.y <= 0.0 || sunk <= 0.0) return colour;
    // In red: how near a building stands. In green: a lamp that somebody still keeps going, and it blinks.
    vec4 there = texture(TownSampler, at);
    colour = mix(colour, mix(dust(way) * 0.72, dust(way) * 0.24, there.r), there.a * sunk * 0.92);
    return colour + vec3(1.0, 0.36, 0.12) * there.g * (0.35 + 0.65 * step(0.45, fract(Place.z * 0.55 + at.x * 7.0))) * mix(1.4, 0.5, Sun.w);
}

void main() {
    vec3 colour = texture(InSampler, texCoord).rgb;
    float depth = texture(DepthSampler, texCoord).r;
    vec2 soft = shade();
    vec3 there = to_world(texCoord, depth), way = normalize(there);
    float outside = Place.x * (1.0 - Place.w);
    if (depth <= 0.0) {
        if (outside > 0.0) {
            colour = town(way, above(way, colour));
        }
    } else {
        float far = length(there);
        colour *= mix(1.0, soft.r, 0.85) * mix(1.16, 2.1, (1.0 - Sun.w) * outside);
        colour = mix(vec3(grey(colour)), colour, 0.78);
        if (outside > 0.0) {
            float thick = 1.0 - exp(-pow(max(0.0, far - 6.0) / 105.0, 1.1));
            // Dust blows over the ground in sheets.
            float sheet = smooth_noise(there.xz * 0.05 + vec2(Place.z * 0.30, Place.z * 0.11));
            thick *= 0.78 + 0.34 * sheet;
            colour = mix(colour, dust(way), clamp(thick * 0.84, 0.0, 0.88) * Place.y * outside);
            float gone = smoothstep(Reach.x, Reach.y, max(length(there.xz), abs(there.y)));
            colour = mix(colour, town(way, above(way, Air.rgb)), gone * outside);
        }
    }
    if (Place.x < 0.5 && depth > 0.0) {
        float thick = 1.0 - exp(-max(0.0, length(there) - 6.0) / 80.0);
        colour = mix(colour * 1.25, Air.rgb * vec3(1.1, 1.1, 0.8) + vec3(0.030, 0.034, 0.008), thick * 0.45 * (1.0 - Place.w));
    }
    colour = 1.0 - (1.0 - min(colour, 1.0)) * (1.0 - vec3(0.95, 0.88, 0.50) * soft.g * (0.22 * Sun.w + 0.06) * outside);
    fragColor = vec4(colour, 1.0);
}

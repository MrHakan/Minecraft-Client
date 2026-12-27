#version 330
#extension GL_ARB_separate_shader_objects : require

// A city that never goes dark all around, smog over it, and a wet ground that shows both again.
#include <minecraft:globals.glsl>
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

const float HIGH = 0.58, LOW = -0.05;
const int ALONG = 16;

vec2 shade() {
    vec2 all = vec2(0.0);
    for (int y = 0; y < 4; y++) for (int x = 0; x < 4; x++) all += texture(ShadeSampler, texCoord + (vec2(x, y) - 1.5) / ShadeSize).rg;
    return all / 16.0;
}

vec3 smog(vec3 way) {
    float towards = max(0.0, dot(way, Sun.xyz)), dusk = smoothstep(0.45, 0.02, abs(Sun.y));
    vec3 light = mix(vec3(0.63, 0.55, 0.60), vec3(0.95, 0.72, 0.50), pow(towards, 3.0) * 0.7);
    light = mix(light, vec3(0.80, 0.35, 0.37), dusk * (0.42 + 0.38 * towards));
    // One side of the sky over the city is red and the other blue.
    float side = 0.5 + 0.5 * dot(normalize(way.xz + 1e-5), vec2(0.8, 0.6));
    vec3 dark = mix(vec3(0.045, 0.090, 0.180), vec3(0.240, 0.045, 0.130), side);
    return mix(mix(dark, light, Sun.w), Air.rgb, 0.12 + 0.25 * Air.w);
}

vec3 above(vec3 way, vec3 colour) {
    float low = 1.0 - smoothstep(-0.02, 0.66, way.y);
    vec3 high = mix(mix(vec3(0.012, 0.014, 0.045), vec3(0.24, 0.29, 0.44), Sun.w), colour, 0.40);
    vec3 sky = mix(high, smog(way), low * low * 0.95);
    if (way.y > 0.02) {
        float bank = clouds(way.xz / (way.y + 0.15) * 0.7 + Place.z * 0.004);
        // The clouds are lit from below.
        sky += smog(way) * 0.30 * smoothstep(0.45, 0.85, bank) * smoothstep(0.02, 0.25, way.y) * mix(1.0, 0.35, Sun.w);
    }
    return sky;
}

vec3 town(vec3 way, vec3 colour) {
    vec2 at = around(way);
    // The foot of it lies in the smog already, and below that there is nothing but smog.
    float sunk = smoothstep(-0.22, 0.07, at.y);
    at.y = min(1.0 - (at.y - LOW) / (HIGH - LOW), 0.997);
    if (at.y <= 0.0 || sunk <= 0.0) return colour;
    vec4 there = texture(TownSampler, at);
    // Transparency says what it is: a wall below one half, a light above it, and nothing at all at nought.
    float wall = min(there.a * 2.0, 1.0), light = max(there.a * 2.0 - 1.0, 0.0);
    vec3 dark = mix(smog(way) * 0.62, smog(way) * 0.20, there.r * (1.0 - light));
    colour = mix(colour, dark, wall * sunk * 0.95);
    return colour + there.rgb * light * sunk * mix(1.15, 0.38, Sun.w) * (1.0 - 0.4 * Air.w);
}

void main() {
    vec3 colour = texture(InSampler, texCoord).rgb;
    float depth = texture(DepthSampler, texCoord).r;
    vec2 soft = shade();
    vec3 there = to_world(texCoord, depth), way = normalize(there);
    float outside = Place.x * (1.0 - Place.w);
    if (depth <= 0.0) {
        if (outside > 0.0) colour = town(way, above(way, colour));
    } else {
        float far = length(there);
        colour *= mix(1.0, soft.r, 0.95) * mix(1.55, 1.0, Sun.w * outside);
        vec3 face = normalize(cross(dFdx(there), dFdy(there)));
        if (dot(face, there) > 0.0) face = -face;
        if (face.y > 0.92 && far > 1.2 && far < 56.0 && Place.w < 0.5) {
            // Puddles where it is low, a film of water everywhere else.
            vec3 at_home = there + vec3(CameraBlockPos) + CameraOffset;
            float puddle = smoothstep(0.50, 0.72, clouds(at_home.xz * 0.21)), film = 0.30 + 0.70 * puddle;
            vec3 back = reflect(way, normalize(face + vec3(smooth_noise(at_home.xz * 5.0 + Place.z) - 0.5, 0.0, smooth_noise(at_home.zx * 5.0 - Place.z) - 0.5) * 0.05 * (1.0 - puddle)));
            vec3 seen = outside > 0.0 ? town(back, above(back, Air.rgb)) : colour * 0.4;
            float reach = 0.35 + far * 0.02, turn = dither(gl_FragCoord.xy);
            vec3 on = there + face * 0.03 * far * 0.2;
            for (int i = 0; i < ALONG; i++) {
                vec3 now = on + back * reach * (1.0 + turn * 0.4);
                vec3 at = to_screen(now);
                if (at.z < 0.0 || at.x < 0.0 || at.x > 1.0 || at.y < 0.0 || at.y > 1.0) break;
                float hit = texture(DepthSampler, at.xy).r;
                if (hit > at.z) {
                    float behind = length(now) - length(to_world(at.xy, hit));
                    if (behind < reach * 0.6 + 0.4) { seen = mix(texture(InSampler, at.xy).rgb, seen, smoothstep(0.8, 1.0, max(abs(at.x - 0.5), abs(at.y - 0.5)) * 2.0)); break; }
                }
                reach *= 1.38;
            }
            float graze = pow(1.0 - max(0.0, dot(-way, face)), 3.0);
            colour = mix(colour * mix(1.0, 0.70, puddle), seen, clamp((0.10 + 0.85 * graze) * film, 0.0, 0.85) * smoothstep(56.0, 30.0, far) * Place.y);
        }
        if (outside > 0.0) {
            float thick = 1.0 - exp(-pow(max(0.0, far - 14.0) / 170.0, 1.15));
            colour = mix(colour, smog(way), clamp(thick * 0.80, 0.0, 0.85) * Place.y * outside);
            float gone = smoothstep(Reach.x, Reach.y, max(length(there.xz), abs(there.y)));
            colour = mix(colour, town(way, above(way, Air.rgb)), gone * outside);
        } else if (Place.x < 0.5) {
            float thick = 1.0 - exp(-max(0.0, far - 6.0) / 90.0);
            colour = mix(colour * 1.30, Air.rgb * vec3(1.1, 0.95, 1.25) + vec3(0.040, 0.008, 0.045), thick * 0.45 * (1.0 - Place.w));
        }
    }
    colour = 1.0 - (1.0 - min(colour, 1.0)) * (1.0 - vec3(1.0, 0.62, 0.52) * soft.g * (0.22 * Sun.w + 0.05) * outside);
    fragColor = vec4(colour, 1.0);
}

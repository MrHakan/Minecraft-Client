#version 330
#extension GL_ARB_separate_shader_objects : require

// The Lands of this theme: golden mist, a tree of light on the horizon, soft shadows in the corners.
#include <agalarhack:scene.glsl>

uniform sampler2D InSampler;
uniform sampler2D DepthSampler;
uniform sampler2D ShadeSampler;
uniform sampler2D TreeSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
    vec2 DepthSize;
    vec2 ShadeSize;
    vec2 TreeSize;
};

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

const vec3 GOLD = vec3(1.0, 0.78, 0.40);
// Which way the tree stands, and how much of the sky it takes up.
const vec2 TREE = normalize(vec2(0.45, -1.0));
const float WIDE = 0.78;

vec2 shade() {
    // The grain of the few samples is as wide as four points, and so is this.
    vec2 all = vec2(0.0);
    for (int y = 0; y < 4; y++) for (int x = 0; x < 4; x++) all += texture(ShadeSampler, texCoord + (vec2(x, y) - 1.5) / ShadeSize).rg;
    return all / 16.0;
}

vec3 mist(vec3 way) {
    float day = Sun.w, near = max(0.0, dot(normalize(way.xz + 1e-5), TREE)), towards = max(0.0, dot(way, Sun.xyz));
    vec3 light = mix(vec3(0.61, 0.60, 0.49), vec3(0.84, 0.71, 0.46), pow(near, 3.0) * 0.75);
    // Late and early the light is red where it comes from.
    float dusk = smoothstep(0.42, 0.02, abs(Sun.y));
    light = mix(light, mix(vec3(0.92, 0.77, 0.50), vec3(0.93, 0.52, 0.25), dusk), pow(towards, mix(6.0, 2.5, dusk)) * mix(0.5, 0.85, dusk));
    vec3 dark = mix(vec3(0.045, 0.060, 0.075), vec3(0.23, 0.17, 0.08), pow(near, 4.0) * 0.9);
    vec3 own = mix(dark, light, day);
    // Some of the game's own fog stays, for deserts, storms and whatever else it is telling.
    return mix(own, Air.rgb * mix(vec3(1.0), vec3(1.05, 1.0, 0.86), day), 0.30 + 0.35 * Air.w);
}

vec3 above(vec3 way, vec3 colour) {
    float low = 1.0 - smoothstep(-0.02, 0.62, way.y);
    vec3 high = mix(colour * vec3(0.92, 0.97, 1.0), vec3(grey(colour)) * vec3(0.88, 0.97, 0.98), 0.45 * Sun.w) * mix(1.0, 0.90, Sun.w);
    return mix(high, mist(way), low * low * 0.86);
}

void main() {
    vec3 colour = texture(InSampler, texCoord).rgb;
    float depth = texture(DepthSampler, texCoord).r;
    vec2 soft = shade();
    vec3 there = to_world(texCoord, depth), way = normalize(there);
    float outside = Place.x * (1.0 - Place.w);
    if (depth <= 0.0) {
        if (outside > 0.0) {
            colour = above(way, colour);
            // The tree: a picture on a wall far away that always stands in the same direction.
            float ahead = dot(way.xz, TREE);
            if (ahead > 0.05) {
                vec2 on = vec2(dot(way.xz, vec2(-TREE.y, TREE.x)), way.y) / ahead;
                vec2 at = vec2(on.x / (WIDE * 1.1) + 0.5, 0.955 - (on.y + 0.11) / (WIDE * 1.1));
                float sway = 0.92 + 0.08 * sin(Place.z * 0.35 + on.x * 9.0);
                float clear = (1.0 - 0.75 * Air.w) * outside;
                if (at.x > 0.0 && at.x < 1.0 && at.y > 0.0 && at.y < 1.0) {
                    vec3 tree = texture(TreeSampler, at).rgb * sway * clear * mix(1.0, 0.58, Sun.w);
                    // It comes up out of the mist.
                    tree *= smoothstep(-0.10, 0.10, on.y);
                    colour = 1.0 - (1.0 - min(colour, 1.0)) * (1.0 - tree);
                }
                float halo = exp(-length((on - vec2(0.0, 0.34)) * vec2(1.0, 1.15)) * 3.0);
                colour += GOLD * halo * 0.16 * clear * mix(1.0, 0.55, Sun.w);
            }
        }
    } else {
        float far = length(there);
        colour *= mix(1.0, soft.r, 0.85);
        if (outside > 0.0) {
            float height = there.y;
            float thick = 1.0 - exp(-pow(max(0.0, far - 10.0) / 150.0, 1.15));
            thick *= 0.72 + 0.28 * exp(-max(0.0, height + 6.0) / 26.0);
            colour = mix(colour, mist(way), clamp(thick * 0.74, 0.0, 0.8) * Place.y * outside);
            // Where the loaded world ends, the game has it go under in its own fog. Here that has to be this sky.
            float gone = smoothstep(Reach.x, Reach.y, max(length(there.xz), abs(there.y)));
            colour = mix(colour, above(way, Air.rgb), gone * outside);
        }
    }
    if (Place.x < 0.5 && depth > 0.0) {
        // No sky: the Nether and the End, with embers in the air instead of mist.
        float thick = 1.0 - exp(-max(0.0, length(there) - 6.0) / 90.0);
        colour = mix(colour * 1.30, Air.rgb * vec3(1.25, 1.05, 0.95) + vec3(0.055, 0.020, 0.008), thick * 0.42 * (1.0 - Place.w));
    }
    colour = 1.0 - (1.0 - min(colour, 1.0)) * (1.0 - GOLD * soft.g * (0.26 * Sun.w + 0.10) * outside);
    fragColor = vec4(colour, 1.0);
}

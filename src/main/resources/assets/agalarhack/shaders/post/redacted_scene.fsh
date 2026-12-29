#version 330
#extension GL_ARB_separate_shader_objects : require

// A page of a comic. Ink where one thing ends and another begins, dots for shadow, few colours, and a sky with a planet in it.
#include <agalarhack:scene.glsl>

uniform sampler2D InSampler;
uniform sampler2D DepthSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
    vec2 DepthSize;
};

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

const vec3 INK = vec3(0.050, 0.043, 0.066), PAPER = vec3(0.905, 0.895, 0.835), RED = vec3(0.80, 0.24, 0.28), PURPLE = vec3(0.44, 0.38, 0.54);
// Where the planet stands, and how large it is.
const vec3 PLANET = normalize(vec3(-0.62, 0.36, -0.86));
const float WIDE = 0.30;

// Dots on a grid that lies askew, as they come out of a press. How large they are says how dark it is.
float dots(float dark, float size) {
    vec2 at = mat2(0.866, -0.5, 0.5, 0.866) * gl_FragCoord.xy / size;
    float middle = length(fract(at) - 0.5);
    return 1.0 - smoothstep(-0.10, 0.10, middle - sqrt(clamp(dark, 0.0, 1.0)) * 0.72);
}

float size() { return max(3.0, OutSize.y / 190.0); }

vec3 sky(vec3 way) {
    float day = Sun.w, up = clamp(way.y, 0.0, 1.0);
    vec3 low = mix(vec3(0.20, 0.17, 0.25), mix(vec3(0.80, 0.79, 0.74), vec3(0.86, 0.60, 0.56), smoothstep(0.40, 0.02, abs(Sun.y))), day), high = mix(vec3(0.060, 0.052, 0.080), vec3(0.55, 0.55, 0.54), day);
    // Three steps and dots in between.
    float step_at = up * 2.6, whole = floor(step_at), rest = step_at - whole;
    vec3 colour = mix(low, high, min(whole + dots(rest * rest, size()), 3.0) / 3.0);
    float ahead = dot(way, PLANET);
    if (ahead > 0.0) {
        vec3 right = normalize(cross(PLANET, vec3(0.0, 1.0, 0.0))), top = cross(right, PLANET);
        vec2 on = vec2(dot(way, right), dot(way, top)) / ahead / WIDE;
        on = mat2(0.94, -0.34, 0.34, 0.94) * on;
        float far = length(on), pixel = fwidth(far) + 1e-4;
        if (far < 1.12) {
            float height = sqrt(max(0.0, 1.0 - far * far)), wave = smooth_noise(vec2(on.x * 3.0 / (0.35 + height), on.y * 11.0)) - 0.5;
            float band = on.y * 5.2 + wave * 0.55, stripe = fract(band);
            vec3 ball = stripe < 0.42 ? mix(PAPER, RED, 0.55) : stripe < 0.70 ? PAPER : mix(PAPER, PURPLE, 0.50);
            vec2 eye = (on - vec2(0.30, -0.30)) * vec2(1.0, 1.9);
            if (length(eye) < 0.20) ball = RED;
            float lines = min(min(abs(stripe - 0.42), abs(stripe - 0.70)), min(stripe, 1.0 - stripe));
            ball = mix(ball, INK, 0.75 * (1.0 - smoothstep(0.0, 0.05, lines)) + 0.8 * (1.0 - smoothstep(0.012, 0.030, abs(length(eye) - 0.20))));
            // Night on the side away from the light.
            float dark = smoothstep(-0.15, 0.75, dot(on, vec2(0.72, -0.62)));
            ball = mix(ball, INK, dots(dark * 0.95, size()) * 0.88);
            ball = mix(ball, mix(low, high, 0.4), day * 0.22);
            colour = mix(colour, ball, 1.0 - smoothstep(1.0 - pixel, 1.0, far));
            colour = mix(colour, INK, 1.0 - smoothstep(0.014, 0.014 + pixel, abs(far - 1.0)));
        }
    }
    return colour;
}

float far_at(vec2 at) { float depth = texture(DepthSampler, at).r; return depth <= 0.0 ? 900.0 : length(to_world(at, depth)); }

void main() {
    vec3 game = texture(InSampler, texCoord).rgb, colour = game;
    float depth = texture(DepthSampler, texCoord).r;
    vec3 there = to_world(texCoord, depth), way = normalize(there);
    float outside = Place.x * (1.0 - Place.w);
    vec3 behind = outside > 0.5 ? sky(way) : mix(PURPLE * 0.35, Air.rgb, 0.5);
    if (depth <= 0.0) {
        // Stars, the sun and the moon are brighter than the sky, and stay.
        if (outside > 0.5) colour = mix(behind, PAPER, smoothstep(0.14, 0.40, grey(colour) - grey(Air.rgb)) * (0.35 + 0.65 * (1.0 - Sun.w) + 0.4 * Sun.w));
    } else {
        float far = length(there), wide = clamp(OutSize.y / 540.0, 1.0, 3.0) * mix(1.25, 0.70, smoothstep(6.0, 60.0, far));
        vec2 step_to = wide / OutSize;
        float left = far_at(texCoord - vec2(step_to.x, 0.0)), right = far_at(texCoord + vec2(step_to.x, 0.0)), down = far_at(texCoord - vec2(0.0, step_to.y)), up = far_at(texCoord + vec2(0.0, step_to.y));
        // On a flat face distance goes on evenly, so what jumps is an edge. The line goes on what is behind: drawn on the thing itself, nothing
        // would be left of a blade of grass but ink.
        float behind_it = max(2.0 * far - left - right, 2.0 * far - down - up), before_it = max(left + right - 2.0 * far, down + up - 2.0 * far);
        float line = max(smoothstep(0.030, 0.080, behind_it / far), 0.40 * smoothstep(0.10, 0.30, before_it / far)) * smoothstep(150.0, 60.0, far);
        // There is no sun in the Nether, and a page of nothing but black says little.
        if (Place.x < 0.5) colour *= 1.45;
        float bright = grey(colour);
        // Light comes in steps too, and between them in dots.
        float lit = clamp(bright * 1.35, 0.0, 1.0), steps = floor(lit * 4.0) / 4.0, over = (lit - steps) * 4.0;
        vec3 plain = colour / max(bright, 0.02);
        float to_be = mix(steps + 0.10, steps + 0.32, 0.45 + 0.55 * over);
        colour = plain * to_be / 1.18;
        float dark = smoothstep(0.34, 0.04, bright);
        colour = mix(colour, INK, dots(dark * 0.55, size()) * 0.62 * step(0.05, dark));
        colour = min(colour, vec3(0.930, 0.915, 0.860)) + vec3(0.020, 0.018, 0.026);
        colour = mix(colour, INK, line * 0.94);
        if (outside > 0.5) {
            // Hills further off are a shape in one colour, and there are three such rows.
            float row = floor(clamp((far - 46.0) / 46.0, 0.0, 3.0));
            vec3 flat_one = mix(mix(PURPLE * 0.55, PURPLE * 1.15, Sun.w), sky(vec3(way.x, 0.0, way.z)), row / 3.4);
            colour = mix(colour, flat_one, row > 0.0 ? (0.38 + 0.19 * row) * Place.y : 0.0);
            float gone = smoothstep(Reach.x, Reach.y, max(length(there.xz), abs(there.y)));
            colour = mix(colour, behind, gone);
        }
    }
    // What is black for somebody blind stays black: with ink and paper on it the hills would still be seen against the sky.
    colour = mix(colour, min(colour, game * 6.0), Place.w);
    // The page: a little yellow, a little uneven.
    colour *= 0.965 + 0.05 * smooth_noise(gl_FragCoord.xy * 0.35) - 0.03 * smooth_noise(gl_FragCoord.xy * 0.02);
    fragColor = vec4(clamp(colour, 0.0, 1.0), 1.0);
}

#version 330
#extension GL_ARB_separate_shader_objects : require

// How little light gets into corners: red. How much of the sky a ray towards the sun passes: green.
#include <agalarhack:scene.glsl>

uniform sampler2D DepthSampler;

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

const int AROUND = 10;
const int ALONG = 22;

void main() {
    float depth = texture(DepthSampler, texCoord).r;
    float turn = dither(gl_FragCoord.xy);
    float open = 1.0;
    if (depth > 0.0) {
        vec3 here = to_world(texCoord, depth);
        float far = length(here);
        if (far > 0.9 && far < 72.0) {
            vec3 face = normalize(cross(dFdx(here), dFdy(here)));
            if (dot(face, here) > 0.0) face = -face;
            float reach = 0.75 / far;
            float hidden = 0.0;
            for (int i = 0; i < AROUND; i++) {
                float angle = (float(i) + turn) * 2.399963;
                float out_there = sqrt((float(i) + 0.5) / float(AROUND)) * reach;
                vec2 at = texCoord + vec2(cos(angle) / SunAt.w, sin(angle)) * out_there;
                float other = texture(DepthSampler, at).r;
                if (other <= 0.0) continue;
                vec3 way = to_world(at, other) - here;
                float apart = length(way);
                hidden += max(0.0, dot(way / max(apart, 1e-4), face) - 0.12) * smoothstep(1.6, 0.2, apart);
            }
            open = 1.0 - 1.35 * hidden / float(AROUND) * smoothstep(72.0, 40.0, far);
        }
    }
    float rays = 0.0;
    if (SunAt.z > 0.001) {
        vec2 step_there = (SunAt.xy - texCoord) * 0.85 / float(ALONG);
        vec2 at = texCoord + step_there * turn;
        float weight = 1.0, all = 0.0;
        for (int i = 0; i < ALONG; i++) {
            if (at.x > 0.0 && at.x < 1.0 && at.y > 0.0 && at.y < 1.0) rays += weight * step(texture(DepthSampler, at).r, 0.0);
            all += weight;
            weight *= 0.95;
            at += step_there;
        }
        vec2 off = (texCoord - SunAt.xy) * vec2(SunAt.w, 1.0);
        rays = rays / all * exp(-dot(off, off) * 1.6) * SunAt.z;
    }
    fragColor = vec4(clamp(open, 0.0, 1.0), rays, 0.0, 1.0);
}

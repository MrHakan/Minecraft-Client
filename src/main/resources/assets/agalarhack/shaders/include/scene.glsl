#ifndef AGALARHACK_SCENE_GLSL
#define AGALARHACK_SCENE_GLSL

// What the client tells its screen effects about the world, once a frame. See SceneLight.
layout(std140) uniform Scene {
    mat4 ToWorld;   // from the screen to where that is, seen from the camera
    mat4 ToScreen;  // and back
    vec4 Sun;       // which way the light comes from, and how much of it there is: 1 by day, 0 by night
    vec4 SunAt;     // where on the screen the sun is, how strongly it shines through there, and the width of the screen by its height
    vec4 Air;       // the colour of the fog, and how much it rains
    vec4 Reach;     // where the edge of the loaded world begins to go under in fog, and where it is gone
    vec4 Place;     // 1 where there is a sky, how much of it reaches the camera, seconds, 1 with the eyes under water or blinded
};

vec3 to_world(vec2 at, float depth) {
    #ifdef RENDERPEARL_DEPTH_IS_ZERO_TO_ONE
    float z = depth;
    #else
    float z = depth * 2.0 - 1.0;
    #endif
    vec4 point = ToWorld * vec4(at * 2.0 - 1.0, z, 1.0);
    return point.xyz / point.w;
}

float grey(vec3 colour) { return dot(colour, vec3(0.2126, 0.7152, 0.0722)); }

vec3 to_screen(vec3 there) {
    vec4 point = ToScreen * vec4(there, 1.0);
    vec3 at = point.xyz / point.w;
    #ifdef RENDERPEARL_DEPTH_IS_ZERO_TO_ONE
    return vec3(at.xy * 0.5 + 0.5, point.w > 0.0 ? at.z : -1.0);
    #else
    return vec3(at.xy * 0.5 + 0.5, point.w > 0.0 ? at.z * 0.5 + 0.5 : -1.0);
    #endif
}

float chance(vec2 at) { vec3 p = fract(vec3(at.xyx) * 0.1031); p += dot(p, p.yzx + 33.33); return fract((p.x + p.y) * p.z); }

float smooth_noise(vec2 at) {
    vec2 cell = floor(at), in_it = fract(at);
    in_it = in_it * in_it * (3.0 - 2.0 * in_it);
    return mix(mix(chance(cell), chance(cell + vec2(1.0, 0.0)), in_it.x), mix(chance(cell + vec2(0.0, 1.0)), chance(cell + vec2(1.0, 1.0)), in_it.x), in_it.y);
}

float clouds(vec2 at) { return smooth_noise(at) * 0.52 + smooth_noise(at * 2.1 + 7.3) * 0.28 + smooth_noise(at * 4.3 + 3.1) * 0.20; }

// Where on a picture that goes all the way round the horizon a direction is: across from north by the east, and up.
vec2 around(vec3 way) { return vec2(atan(way.x, -way.z) / 6.2831853 + 0.5, way.y / max(length(way.xz), 1e-4)); }

// Different at every point and evenly spread, so that few samples look like many.
float dither(vec2 pixel) { return fract(52.9829189 * fract(dot(pixel, vec2(0.06711056, 0.00583715)))); }

#endif

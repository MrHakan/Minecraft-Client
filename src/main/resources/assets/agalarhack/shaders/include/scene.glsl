#ifndef AGALARHACK_SCENE_GLSL
#define AGALARHACK_SCENE_GLSL

// What the client tells its screen effects about the world, once a frame. See SceneLight.
layout(std140) uniform Scene {
    mat4 ToWorld;   // from the screen to where that is, seen from the camera
    vec4 Sun;       // which way the light comes from, and how much of it there is: 1 by day, 0 by night
    vec4 SunAt;     // where on the screen the sun is, how strongly it shines through there, and the width of the screen by its height
    vec4 Air;       // the colour of the fog, and how much it rains
    vec4 Reach;     // where the edge of the loaded world begins to go under in fog, and where it is gone
    vec4 Place;     // 1 where there is a sky, how much of it reaches the camera, seconds, 1 with the eyes under water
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

// Different at every point and evenly spread, so that few samples look like many.
float dither(vec2 pixel) { return fract(52.9829189 * fract(dot(pixel, vec2(0.06711056, 0.00583715)))); }

#endif

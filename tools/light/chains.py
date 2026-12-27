"""Writes down which passes make up the light of every theme: the post effect the game runs at the end of a frame.

    python3 chains.py ../../src/main/resources
"""
import json, sys

ONE = [1.0, 0, 0, 0, 0, 1.0, 0, 0, 0, 0, 1.0, 0, 0, 0, 0, 1.0]
# In the order of shaders/include/scene.glsl. SceneLight puts the numbers of the frame in; these are only there to make room.
SCENE = [dict(name=n, type='matrix4x4', value=ONE) for n in ('ToWorld', 'ToScreen')] + [dict(name=n, type='vec4', value=[1000.0, 2000.0, 0.0, 0.0] if n == 'Reach' else [0.0] * 4) for n in ('Sun', 'SunAt', 'Air', 'Reach', 'Place')]
MAIN, GLOW = 'minecraft:main', dict(width=480, height=270)


def target(sampler, name, **more): return dict(sampler_name=sampler, target=name, **more)
def picture(sampler, name, width, height): return dict(sampler_name=sampler, location=f'agalarhack:{name}', width=width, height=height, bilinear=True)
def run(shader, inputs, output, **uniforms): return dict(vertex_shader='minecraft:core/screentriangle', fragment_shader=f'agalarhack:post/{shader}', inputs=inputs, output=output, uniforms=uniforms)


DEPTH = target('Depth', MAIN, use_depth_buffer=True)
SHADE = run('shade', [DEPTH], 'shade', Scene=SCENE)


def glow(start, rounds, wider):
    """What shines beyond its edges, small and blurred, a little wider every time."""
    passes = [run('glow_pick', [target('In', 'scene', bilinear=True)], 'glow_one', Pick=[dict(name='From', type='float', value=start)])]
    for i in range(rounds):
        far = 1.0 + i * wider
        passes += [run('glow_spread', [target('In', a, bilinear=True)], b, Spread=[dict(name='Way', type='vec2', value=way)]) for a, b, way in (('glow_one', 'glow_two', [far, 0.0]), ('glow_two', 'glow_one', [0.0, far]))]
    return passes


def shining(theme, sky, start, rounds, wider):
    """Shade, the scene with something in its sky, glow, and the colours at the end."""
    scene = run(f'{theme}_scene', [target('In', MAIN), DEPTH, target('Shade', 'shade', bilinear=True), sky], 'scene', Scene=SCENE)
    end = run(f'{theme}_finish', [target('In', 'scene', bilinear=True), target('Glow', 'glow_one', bilinear=True)], MAIN, Scene=SCENE)
    return dict(targets=dict(shade={}, scene={}, glow_one=GLOW, glow_two=GLOW), passes=[SHADE, scene, *glow(start, rounds, wider), end])


CHAINS = {
    'elden': shining('elden', picture('Tree', 'elden_tree', 768, 768), 0.82, 3, 1.1),
    'fallout': shining('fallout', picture('Town', 'fallout_town', 4096, 256), 0.80, 3, 1.1),
    'cyberpunk': shining('cyberpunk', picture('Town', 'cyberpunk_town', 4096, 384), 0.60, 4, 1.3),
    # Ink does not shine.
    'redacted': dict(targets=dict(scene={}), passes=[run('redacted_scene', [target('In', MAIN), DEPTH], 'scene', Scene=SCENE), run('copy', [target('In', 'scene')], MAIN)]),
}

if __name__ == '__main__':
    for theme, chain in CHAINS.items():
        path = f'{sys.argv[1]}/skins/{theme}/assets/minecraft/post_effect/end_of_frame.json'; import os; os.makedirs(os.path.dirname(path), exist_ok=True)
        with open(path, 'w') as file: json.dump(chain, file, indent=1)
        print(theme, len(chain['passes']), 'passes')

# The light of the themes

What the shaders in `assets/agalarhack/shaders/post` need besides themselves. Nothing here comes from the games the themes are named after or from Minecraft.

```
pip install pillow numpy
python3 chains.py ../../src/main/resources
python3 towns.py  ../../src/main/resources
```

- `chains.py` writes `post_effect/end_of_frame.json` of every theme: which passes there are, in which order, and what each of them reads. Shade, glow and copying are shared.
- `towns.py` draws what stands on the horizon in FALLOUT and CYBERPUNK 2077, all the way round, and the sun and the moon of every theme but ELDEN RING, whose are
  in `../elden/sky.py`. The two strips are data for a shader: how near a wall is, and where there is light.

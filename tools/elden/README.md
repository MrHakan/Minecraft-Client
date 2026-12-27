# The pictures of the ELDEN RING theme

Drawn by these scripts, like those of [REDACTED](../redacted/README.md), whose helpers they use. Nothing in them
comes from the game ELDEN RING or from Minecraft.

```
pip install pillow numpy
python3 sprites.py   ../../src/main/resources cinzel.ttf
python3 backdrops.py ../../src/main/resources
```

- `sprites.py`: light, hairlines, frames, bars, the emblem and the ring behind the name of the game.
- `tree.py`: the tree of light on the horizon of the world. `sky.py`: the sun and the moon.
- `sounds.py`: every sound and the music, worked out from sines and noise with the instruments in `../sound/synth.py`. Needs `ffmpeg` for Ogg Vorbis; with names after the folder it makes
  only those, such as `python3 sounds.py ../../src/main/resources death music`.
- `backdrops.py`: the land under the tree, once by day and once hardly there, and the mist of the menus. It takes about a minute
  and a half.

The font in the game is EB Garamond SemiBold by the EB Garamond Project Authors, and the name on the first screen is set in
Cinzel SemiBold by the Cinzel Project Authors. Both are under the SIL Open Font License, which lies beside them.

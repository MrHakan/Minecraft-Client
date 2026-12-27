# The pictures of the CYBERPUNK 2077 theme

Drawn by these scripts, like those of [REDACTED](../redacted/README.md), whose helpers they use. Nothing in them
comes from the game CYBERPUNK 2077 or from Minecraft: no logo, no brand, no sign that is to be found in either.

```
pip install pillow numpy
python3 sprites.py   ../../src/main/resources ../../src/main/resources/assets/agalarhack/font/cyberpunk.ttf
python3 backdrops.py ../../src/main/resources
```

- `sprites.py`: boxes with a corner cut off, frames, bars, the pieces of the HUD, and the name of the game in letters
  of its own, which are lists of points in the script. The client's own pieces are white and get their colour in the game.
- `sounds.py`: every sound and the music, put together from the instruments in `../sound/synth.py`. Needs `ffmpeg` for Ogg Vorbis; with names after the
  folder it makes only those, such as `python3 sounds.py ../../src/main/resources death music`.
- The skyline all round the horizon, the sun and the moon come from `../light/towns.py`.
- `backdrops.py`: a street of blocks at night in the rain, and the dark ground of the menus with its fine red lines. It
  takes about a minute and a half; `backdrops.py <resources> menus` draws only the ground, which takes seconds.

Both draw the same thing every time. Everything is kept in full colour, and the dark gradients have a fine pattern in them
in place of steps.

The font is Rajdhani SemiBold by the Indian Type Foundry, under the SIL Open Font License
(`assets/agalarhack/font/cyberpunk-ofl.txt`): the Latin and Latin Extended parts put together into one file.

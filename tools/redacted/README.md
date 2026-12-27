# The pictures of the REDACTED theme

Everything the theme shows is drawn by these scripts. Nothing in them comes from the game REDACTED or from
Minecraft; the pictures of containers, which carry Minecraft's layout, are recoloured from the player's own
game while it runs (`skin/SkinPack.java`) and are not in this repository.

```
pip install pillow numpy
python3 sprites.py   ../../src/main/resources ../../src/main/resources/assets/agalarhack/font/redacted.ttf
python3 backdrops.py ../../src/main/resources
```

- `sprites.py` cuts the tape, paper, cards, signs and bars. The client's own pieces are white and get their
  colour in the game; those for Minecraft replace a picture of the same name, at four times its size.
- `sounds.py`: every sound and the music, put together from the instruments in `../sound/synth.py`. Needs `ffmpeg` for Ogg Vorbis; with names after the
  folder it makes only those, such as `python3 sounds.py ../../src/main/resources death music`.
- The sun and the moon come from `../light/towns.py`. The planet is drawn by the shader itself (`redacted_scene.fsh`).
- `backdrops.py` draws what is behind the menus, small worlds of blocks with inked edges, out of `scenes.py`. It takes
  about three minutes.

Both draw the same thing every time.

The font is Chakra Petch SemiBold by the Chakra Petch Project Authors, under the SIL Open Font License
(`assets/agalarhack/font/redacted-ofl.txt`): the Latin and Latin Extended parts put together into one file.

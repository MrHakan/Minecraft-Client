# The pictures of the FALLOUT theme

Drawn by these scripts, like those of [REDACTED](../redacted/README.md), whose helpers they use. The theme takes a
mood from that game, a green tube and a world after the end of it, and nothing else: no texture, logo, character,
device, place or text of the game is in here, traced or drawn again, and nothing of Minecraft's either. What it shows
is a terminal in a shelter that was made up for this mod.

```
pip install pillow numpy
python3 sprites.py   ../../src/main/resources vt323.ttf
python3 backdrops.py ../../src/main/resources
```

- `sprites.py`: brackets, measuring scales, cells, lamps, the dial and the steel plate. Pieces with a scale repeat
  between their borders instead of stretching, so that the marks keep their distance (`Shelf.tiled`).
- `sounds.py`: every sound and the music, put together from the instruments in `../sound/synth.py`. Needs `ffmpeg` for Ogg Vorbis; with names after the
  folder it makes only those, such as `python3 sounds.py ../../src/main/resources death music`.
- The ruins on the horizon, the sun and the moon come from `../light/towns.py`.
- `backdrops.py`: a street of blocks with an open hatch beside it, the same town from further in, and the passage under
  the hatch. It takes about three minutes.

Four things hold the style together:

- One colour, with amber for what needs looking at. Grey and white text turns green in `FalloutSkin.ink`, containers in
  `Recolour.PHOSPHOR`: their edges become lit lines and what is between them dark glass.
- A control lies between two square brackets, as a choice on a terminal does.
- What is pointed at is shown in inverse video, dark on light, in the client as well as in the game.
- A value is a row of cells. Twenty of them, so that one is half a heart.

The font in the game is Iosevka SemiBold by Belleve Invis, cut down to the Latin letters, and the name on the first screen is
set in VT323 by the VT323 Project Authors. Both are under the SIL Open Font License, which lies beside them.

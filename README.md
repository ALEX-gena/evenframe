# Evenframe

Client-side Fabric mod for Minecraft 26.2. Caps the frame rate at a steady 120 by default and records where the time goes in slow frames.

It also fixes a slowdown with Sodium Extra: with animations turned off there, vanilla keeps redrawing every animated texture on every tick, because the flag that says "needs redraw" is only cleared by the update that was turned off.

Meant to run next to Sodium and the other usual performance mods. It does not touch packets, movement or combat.

## Build

Needs JDK 25.

    ./gradlew build

The jar ends up in `build/libs`. Put it in the `mods` folder together with Fabric API.

## Usage

Set Max Framerate to Unlimited and turn VSync off.

    /evenframe bench [seconds]    record 60 s by default
    /evenframe compare <a> <b>    alternate between two caps, 3 x 20 s each
    /evenframe auto               warm up, compare caps and EntityCulling on/off, then close the game
    /evenframe cap <fps>          change the cap until restart, 0 turns it off

`auto` takes about 12 minutes and sends no input, so the player just stands there. Check that the server is fine with that.

A benchmark prints average fps, 1% and 0.1% lows and the share of frames that kept up with the cap, then the time spent per phase for frames with and without a client tick, and on Linux the busiest threads. Every frame is also written to `evenframe/<time>.csv` in the game folder.

`textures` to `tick_end` make up the client tick. `tick_start` and `tick_end` also contain what other mods hook in there. In the world pass, `submit` and `prepare` collect entities and other models, `draw` issues the draw calls, `chunks` uploads chunk meshes and `hand` is the first person view. `present` is mostly waiting for the GPU, `limit` is the frame cap, and `other` is input events and whatever else is left.

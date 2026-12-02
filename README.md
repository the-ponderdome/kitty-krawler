# Kitty Krawler

A cave-crawling roguelike platformer starring two cats, Puma and Claude. Play feel like Spelunky; runs, items and objectives like Risk of Rain 2. Java compiled to JavaScript with TeaVM; it builds to `dist/index.html`.

## Build and play

    mise install
    mise exec -- mvn package

This runs the tests and writes `dist/game.js`. Serve `dist/` (for example `python3 -m http.server -d dist`) and open `index.html`.

## The game

Pick a cat and dive through six cave stages: 1-1 and 1-2 in the mines, 2-1 and 2-2 in the jungle, 3-1 and 3-2 in the ice caves (slippery floors). Each stage is built fresh from the run's seed, Spelunky style: a 4 x 4 grid of hand-made rooms with random touches, always with a way down to the exit. Deeper stages hold more creatures, spikes and traps.

- Claude (tortoiseshell and white): fast, jumps high, 4 hearts, light claws.
- Puma (bobcat): slower, lower jump, 6 hearts, claws hit twice as hard.

Jump on creatures to squash them, claw pots and crates open, grab gold and gems, and blow holes in the cave with yarn bombs. Falls of ten tiles or more hurt and stun; landing on spikes is deadly. When the hearts run out, the run is over: one key starts a new one.

## Controls

| Action | Keyboard | Gamepad |
| --- | --- | --- |
| Move, climb | Arrows or WASD | D-pad or left stick |
| Jump (hold for higher) | Z, K or Space | A |
| Claw | X or J | X |
| Yarn bomb (hold Down to drop it at your feet, Up to throw it high) | C or L | B |
| Rope (thrown up, hangs down to climb) | V or I | Y |
| Enter the exit door | Up | Up |
| Look up / down | Hold Up / Down while standing | Same |
| Pause | Esc, Enter or P | Start |
| New run (any time, and on the death screen) | R | A on the death screen |
| Change cat (pause and death screens) | T | Back / Select |
| Sound on / off | M | |

Ledges: push into a wall while falling past its top edge to grab it, then press Up to climb on, Jump to jump off, or Down to let go. Down + Jump on a ladder top drops through it.

## For testing

- `?seed=ABC123` starts the first run on that seed (the seed shows in the corner of the screen).
- `?stage=3` starts the first run at that stage (1 to 6).
- `?bot=puma` or `?bot=claude` lets a simple autopilot play; it is the same `Bot` the JUnit tests use to check that stages can be cleared through the real physics.

## Code

Package `krawler`, split by concern:

- Rules with no browser code, tested with JUnit: `Game` (screens), `Run` (what lasts a whole run: cat, seed, stage, gold, supplies, hearts, and the stats items will change), `World` (one stage and how things in it meet), `Player`, `Creatures`, `Things`, `Physics` and `Body`, `Level` and `Tile`, `LevelGen`, `RoomTemplates` and `Reach` (generation and the on-foot path check), `Input`, `Bot`.
- Browser side: `Main` (keyboard, gamepad, loop), `Renderer`, `Terrain`, `Painter`, `Art`, `Coat`, `PixelFont`, `Audio` (Web Audio sound effects made in code).

# Kitty Krawler

A cave-crawling roguelike platformer starring two cats, Puma and Claude. Play feel like Spelunky; runs, items and objectives like Risk of Rain 2. Java compiled to JavaScript with TeaVM; it builds to `dist/index.html`.

## Build and play

    mise install
    mise exec -- mvn package

This runs the tests and writes `dist/game.js`. Serve `dist/` (for example `python3 -m http.server -d dist`) and open `index.html`.

Public link to share: https://the-ponderdome.github.io/kitty-krawler-play/ (only the built game, from the public repository `the-ponderdome/kitty-krawler-play`). After every rebuild, run `./publish-play.sh` to update it.

## The game

Pick a cat and dive through seven stages. The caves loop through the biomes twice, getting harder each time: stage 1 the mines, 2 the jungle, 3 the ice caves (slippery floors), then 4 to 6 the same biomes again, deeper and busier. Stage 7 is the dog house, where the big dog waits. Beat it and the run is won.

Each cave stage is built fresh from the run's seed, Spelunky style: a 4 x 4 grid of hand-made rooms with random touches. Jump on creatures, claw them, claw pots and crates open, grab gold and gems, and blow holes in the cave with yarn bombs. Falls of ten tiles or more hurt and stun; landing on spikes is deadly.

- Claude (tortoiseshell and white): fast, jumps high, 100 health, light claws.
- Puma (bobcat): slower, lower jump, 150 health, claws hit half again as hard.

### The clock and the difficulty

The clock in the top right runs all game, and the difficulty climbs with it, Risk of Rain 2 style: Very easy, Easy, Medium, Hard, Very hard, Insane, Impossible, I see you, I'm coming for you, HAHAHAHA. Every minute adds to it and every stage cleared multiplies it. As it climbs, creatures have more health and bite harder, new ones arrive more often, chests cost more, and gold and experience are worth more. Speed matters.

Creatures keep coming: new ones fade in out of the dark every few seconds (never right next to the cat), and they hunt. Every kill gives gold and experience. Each level gives the cat more health and harder claws, and health slowly comes back on its own.

### Chests and items

Each stage has chests set out in it; walk up to one and press Up to pay and open it. The price shows over it when the cat is close, and it rises with the difficulty.

- Chest: mostly common items, sometimes uncommon, rarely rare.
- Big chest: uncommon, sometimes rare.
- Golden chest: always rare.
- Lucky cat: pay and maybe get an item; it pays out twice at most and gets dearer each try.

Items stack: every copy adds its effect again. The top left of the screen shows what the cat carries, with counts. Hover over one with the mouse, or pause, to see what it does.

| Item | Tier | Effect, per copy |
| --- | --- | --- |
| Sharp claws | common | +15% claw damage |
| Catnip | common | Claw 15% faster |
| Lucky whisker | common | 10% chance to crit for double damage |
| Quick paws | common | Run 12% faster |
| Springy toes | common | Jump 8% higher |
| Tuna can | common | Kills heal 8 health |
| Warm milk | common | +1.5 health back every second |
| Cardboard box | common | Stand still to heal 4% a second |
| Hairball | common | 10% chance on hit to make it bleed |
| Fluffy fur | common | 15% chance to shrug off a hit |
| Bubble wrap | common | A shield of 8% max health that refills |
| Shiny button | common | Kills drop 3 more gold |
| Chonk | common | +25 max health |
| Feather wand | uncommon | Jump one more time in the air |
| Long whiskers | uncommon | Claws reach 5 pixels farther |
| Zoomies | uncommon | Kills give a burst of speed |
| Static fur | uncommon | Kills shock creatures nearby |
| Bell collar | uncommon | 25% chance a hit chains to more foes |
| Pounce pads | uncommon | Jumping on things hits twice as hard |
| Mouse trophy | uncommon | Each kill: +1 max health, up to 40 |
| Stash pouch | uncommon | +2 yarn bombs and ropes every stage |
| Nine lives | rare | Cheat death once, then it is gone |
| Thunder purr | rare | Zaps nearby creatures every second |
| Big roar | rare | Claw hits burst for 60% damage around |
| Cat's cradle | rare | Your yarn bombs can't hurt you, blast wider |
| Four-leaf catnip | rare | Lucky: chance effects roll again |

### The cat flap

There is no exit door. Somewhere in the lower half of each cave a cat flap is hidden. Press Up at it to wake it: the biome's boss comes out (the Rat King in the mines, the Giant Toad in the jungle, the Frost Bat on the ice), creatures pour in, and the flap starts to charge. The charge takes 75 seconds and only fills while the cat stays inside the ring around the flap. When it is full and the boss is beaten, the other creatures slink away, the boss leaves an item, and the flap opens: press Up at it to go on to the next stage. Arrows at the edge of the screen point to the boss and to the flap when they are out of view.

At the end of a run, won or lost, a summary shows the time, stage, level, kills, gold and every item collected.

## Controls

These are the defaults. Every one can be changed on the CONTROLS screen: pick CONTROLS on the title screen, or press Jump on the pause screen.

| Action | Keyboard | Gamepad |
| --- | --- | --- |
| Move, climb | Arrows or WASD | D-pad or left stick |
| Jump (hold for higher) | Z, K or Space | A |
| Claw | X or J | X |
| Yarn bomb (hold Down to drop it at your feet, Up to throw it high) | C or L | B |
| Rope (thrown up, hangs down to climb) | V or I | Y |
| Open a chest, wake or go through the cat flap | Up | Up |
| Look up / down | Hold Up / Down while standing | Same |
| Pause (and look through your items with the arrows) | Esc, Enter or P | Start |
| Controls screen (from the pause screen) | Jump | Jump |
| New run (any time, and on the end screen) | R | A on the end screen |
| Change cat (pause and end screens) | T | Back / Select |
| Sound on / off | M | |

On the CONTROLS screen each action has up to three keys and one gamepad button. Move with the arrows (or the d-pad or stick), press Enter or Space (A) on a cell, then press the new key (or button); Delete or Backspace (Y) clears a cell, and Esc (B) goes back. The screen reads these keys directly, so it works however the controls are set, and Esc always leaves it. A key or button that already belongs to another action swaps with it. A change that would leave an action with no key (or take away its only gamepad button) is refused, with a note saying why. "Reset to defaults" brings back the table above. The left stick always moves too. The game saves the controls in the browser and loads them on the next visit; the title screen, the pause screen and the other hints show the keys as they are set.

Ledges: push into a wall while falling past its top edge to grab it, then press Up to climb on, Jump to jump off, or Down to let go. Down + Jump on a ladder top drops through it.

## Settings

Pick SETTINGS on the title screen, or press Claw on the pause screen. Brightness has five steps, from the original dark caves to fully lit. Cat light sets the size of the light around the cat. Quality is Normal or Fast: Fast uses a quarter-size light map, half the particles and no ring wash, for slow computers. Show FPS puts a frame counter in the corner. The game saves these in the browser. After four slow seconds of play it switches itself to Fast once, with a note, unless the player has picked a quality.

## For testing

- `?seed=ABC123` starts the first run on that seed (the seed shows in the corner of the screen).
- `?stage=3` starts the first run at that stage (1 to 7; 7 is the big dog).
- `?items=12` starts the first run with that many random items.
- `?bot=puma` or `?bot=claude` lets a simple autopilot play; it is the same `Bot` the JUnit tests use to check that stages can be cleared through the real physics. It opens chests it can pay for, wakes the flap, fights there, and goes through.
- `SimRuns` (in the test sources) plays whole runs with the bot at normal health and prints how far each got (and where the bot lost its way, when it does), as a rough check on balance: `java -cp target/classes:target/test-classes krawler.SimRuns 40` after a build. The bot never dodges, so it does worse than a person.

## Code

Package `krawler`, split by concern:

- Rules with no browser code, tested with JUnit: `Game` (screens), `Run` (what lasts a whole run: cat, seed, stage, gold, health, level, items and the stats they add up to), `Difficulty` (the coefficient and everything scaled from it), `Item` and `Stats` (each item is one enum entry: tier, name, effect, icon and small hooks), `World` (one stage and how things in it meet), `Objective` (the cat flap), `Director` (creatures arriving over time), `Player`, `Creatures`, `Boss`, `Things` (including chests and item drops), `Physics` and `Body`, `Level` and `Tile`, `LevelGen`, `RoomTemplates` and `Reach` (generation and the on-foot path check), `Input` (the actions), `Bindings` (which keys and gamepad buttons press each action, the swap rule, saving to a line of text) and `ControlsMenu` (the controls screen), `Settings` and `SettingsMenu` (the settings and their screen), `FrameClock` (fixed steps per frame, at most four), `Bot`.
- Browser side: `Main` (keyboard, gamepad, mouse, loop), `Renderer` (the cave), `Hud` (everything over it: the bar, items, objective, pause and end screens), `Terrain`, `Painter`, `Art`, `Coat`, `PixelFont`, `Audio` (Web Audio sound effects made in code).

To add an item, add one entry to `Item`: tier, name, one-line effect, a 12 x 12 icon as text, and whichever hooks it needs (`stats`, `onHit`, `onKill`, `update`, `stage`, `picked`, `saves`).

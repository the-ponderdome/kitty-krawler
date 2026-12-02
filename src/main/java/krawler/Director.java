package krawler;

/**
 * Keeps creatures coming, the way Risk of Rain 2's director does: waves at an interval that
 * shortens as the difficulty climbs, up to a crowd limit. While the cat flap charges, waves come
 * two and a half times as often, around the flap. Spawned creatures hunt the cat.
 */
final class Director {
    /** Spawns stay at least this many tiles from the cat. */
    static final int NOT_TOO_CLOSE = 5;

    private double timer = 6;

    void update(World world, double dt) {
        if (world.flap == null || world.flap.open() || world.player.dead()) {
            return;
        }
        boolean event = world.flap.charging();
        timer -= dt * (event ? 2.5 : 1);
        if (timer > 0) {
            return;
        }
        double c = world.run.coefficient();
        timer = Difficulty.spawnInterval(c) * (0.7 + 0.6 * world.random.nextDouble());
        int room = Difficulty.crowd(c) + (event ? 6 : 0) - world.enemyCount();
        int group = Math.min(room, 1 + world.random.nextInt(1 + Math.min(3, (int) c)));
        int ax = event ? world.level.exitX : Level.cell(world.player.centerX());
        int ay = event ? world.level.exitY : Level.cell(world.player.centerY());
        for (int i = 0; i < group; i++) {
            Theme theme = world.level.theme;
            boolean flyer = world.random.nextDouble() < 0.3;
            Spawn.Kind kind = flyer ? (world.random.nextInt(3) == 0 ? Spawn.Kind.SPIDER : Spawn.Kind.BAT)
                    : theme.walkers[world.random.nextInt(theme.walkers.length)];
            Enemy e = Creatures.make(kind);
            if (!world.place(e, ax, ay, event ? 9 : 14, kind == Spawn.Kind.BAT, NOT_TOO_CLOSE)) {
                continue;
            }
            if (e instanceof Creatures.Bat) {
                ((Creatures.Bat) e).awake = true;
            } else if (e instanceof Creatures.Spider) {
                ((Creatures.Spider) e).dropped = true;
            }
            e.hunting = true;
            world.addEnemy(e, true);
        }
    }
}

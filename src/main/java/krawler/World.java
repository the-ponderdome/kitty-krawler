package krawler;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * One stage being played: the cave, the cat, everything else in it, and the rules for how they
 * meet. It knows nothing about the browser; the renderer and the audio read what it leaves
 * behind (particles, flashes, sounds, screen shake).
 */
final class World {
    static final double BOMB_RADIUS = 40;

    /** A number or word floating up from where something happened. */
    static final class Text {
        double x, y, life = 1.1;
        final String text;
        final int color;

        Text(double x, double y, String text, int color) {
            this.x = x;
            this.y = y;
            this.text = text;
            this.color = color;
        }
    }

    final Run run;
    final Level level;
    final Player player;
    final Random random;
    final List<Entity> entities = new ArrayList<>();
    final List<Particle> particles = new ArrayList<>();
    final List<Text> texts = new ArrayList<>();
    /** Bright moments: x, y, radius, seconds left, seconds in all. */
    final List<double[]> flashes = new ArrayList<>();
    final List<Sfx> sounds = new ArrayList<>();
    private final List<int[]> traps = new ArrayList<>();
    double shake;
    double time;
    boolean exited;
    /** Seconds since the cat died. */
    double deadTime;

    World(Run run) {
        this(run, LevelGen.generate(run.stageSeed(), run.stage));
    }

    World(Run run, Level level) {
        this.run = run;
        this.level = level;
        random = new Random(level.seed ^ 0x5DEECE66DL);
        player = new Player(run);
        player.placeOnTile(level.entryX, level.entryY);
        player.peakBottom = player.bottom();
        player.onGround = Physics.standing(level, player);
        run.stageGold = run.gold;
        run.stageTime = run.time;
        for (Spawn s : level.spawns) {
            spawnFrom(s);
        }
        for (int y = 0; y < level.h; y++) {
            for (int x = 0; x < level.w; x++) {
                if (Tile.trap(level.get(x, y))) {
                    traps.add(new int[] {x, y});
                }
            }
        }
    }

    private void spawnFrom(Spawn s) {
        Entity e;
        switch (s.kind) {
            case MOUSE, SNAKE, FROG -> {
                e = Creatures.make(s.kind);
                e.facing = random.nextBoolean() ? 1 : -1;
                e.placeOnTile(s.tx, s.ty);
            }
            case BAT, SPIDER -> {
                e = Creatures.make(s.kind);
                e.x = s.tx * Tile.SIZE + (Tile.SIZE - e.w) / 2;
                e.y = s.ty * Tile.SIZE;
            }
            case ROCK -> {
                e = new Things.FallingRock();
                e.x = s.tx * Tile.SIZE + (Tile.SIZE - e.w) / 2;
                e.y = s.ty * Tile.SIZE;
            }
            case POT -> {
                e = new Things.Breakable(Entity.Kind.POT);
                e.placeOnTile(s.tx, s.ty);
            }
            case CRATE -> {
                e = new Things.Breakable(Entity.Kind.CRATE);
                e.placeOnTile(s.tx, s.ty);
            }
            case GOLD, BIG_GOLD -> {
                e = Things.Pickup.gold(s.kind == Spawn.Kind.BIG_GOLD);
                e.placeOnTile(s.tx, s.ty);
            }
            case GEM -> {
                e = Things.Pickup.gem(gemColor());
                e.placeOnTile(s.tx, s.ty);
            }
            default -> throw new IllegalArgumentException(s.kind.name());
        }
        entities.add(e);
    }

    private int gemColor() {
        double roll = random.nextDouble();
        return roll < 0.55 ? 0 : roll < 0.87 ? 1 : 2;
    }

    // ---------------------------------------------------------------- the step

    void step(Input in, double dt) {
        time += dt;
        if (!player.dead() && !exited) {
            run.time += dt;
        }
        shake *= Math.exp(-9 * dt);
        player.update(this, in, dt);
        for (int i = 0; i < entities.size(); i++) {
            Entity e = entities.get(i);
            if (!e.dead) {
                e.flash -= dt;
                e.update(this, dt);
            }
        }
        meetings();
        fireTraps();
        entities.removeIf(e -> e.dead);
        particles.removeIf(p -> !p.update(level, dt));
        for (Text t : texts) {
            t.life -= dt;
            t.y -= 18 * dt;
        }
        texts.removeIf(t -> t.life <= 0);
        for (double[] f : flashes) {
            f[3] -= dt;
        }
        flashes.removeIf(f -> f[3] <= 0);
        if (player.dead()) {
            deadTime += dt;
        }
    }

    /** Claws against things, stomps, touches and pickups. */
    private void meetings() {
        Player cat = player;
        if (cat.clawing()) {
            double[] box = cat.clawBox();
            for (int i = 0; i < entities.size(); i++) {
                Entity e = entities.get(i);
                if (!e.dead && e.hittable() && !cat.clawed.contains(e) && e.overlaps(box[0], box[1], box[2], box[3])) {
                    cat.clawed.add(e);
                    e.hurt(this, run.claw, cat.centerX());
                    sparks(e.centerX(), e.centerY());
                    shake(1.2);
                }
            }
        }
        if (cat.dead()) {
            return;
        }
        for (int i = 0; i < entities.size(); i++) {
            Entity e = entities.get(i);
            if (e.dead || !e.overlaps(cat)) {
                continue;
            }
            if (e instanceof Things.Pickup) {
                Things.Pickup loot = (Things.Pickup) e;
                if (loot.delay <= 0) {
                    collect(loot);
                }
            } else if (e.touchDamage() > 0) {
                boolean fromAbove = cat.vy > 0 && cat.prevBottom <= e.y + 4;
                if (e.stompable() && fromAbove) {
                    e.hurt(this, 1, cat.centerX());
                    cat.vy = -cat.run.jumpSpeed() * 0.7;
                    cat.jumping = false;
                    cat.peakBottom = cat.bottom();
                    sfx(Sfx.STOMP);
                    dust(e.centerX(), e.y, 4);
                } else if (cat.invuln <= 0) {
                    cat.hurt(this, e.touchDamage(), e.killerName(), e.centerX(), false);
                }
            }
        }
    }

    /** Arrow traps fire when anything alive passes in front of them. */
    private void fireTraps() {
        for (int[] trap : traps) {
            int tx = trap[0], ty = trap[1];
            byte t = level.get(tx, ty);
            if (!Tile.trap(t)) {
                continue;
            }
            int d = t == Tile.TRAP_LEFT ? -1 : 1;
            for (int i = 1; i <= 8; i++) {
                int cx = tx + d * i;
                if (level.solid(cx, ty)) {
                    break;
                }
                if (somethingIn(cx * Tile.SIZE, ty * Tile.SIZE)) {
                    Things.Arrow arrow = new Things.Arrow(d);
                    arrow.x = d > 0 ? (tx + 1) * Tile.SIZE : tx * Tile.SIZE - arrow.w;
                    arrow.y = ty * Tile.SIZE + 7;
                    entities.add(arrow);
                    level.set(tx, ty, Tile.TRAP_SPENT);
                    sfx(Sfx.ARROW);
                    break;
                }
            }
        }
    }

    private boolean somethingIn(double px, double py) {
        if (!player.dead() && player.overlaps(px, py, Tile.SIZE, Tile.SIZE)) {
            return true;
        }
        for (Entity e : entities) {
            if (e instanceof Enemy && !e.dead && e.overlaps(px, py, Tile.SIZE, Tile.SIZE)) {
                return true;
            }
        }
        return false;
    }

    // ---------------------------------------------------------------- things happening

    void arrowHits(Things.Arrow arrow) {
        if (!player.dead() && arrow.overlaps(player)) {
            arrow.dead = true;
            player.hurt(this, 2, arrow.killerName(), arrow.centerX() - arrow.facing * 20, false);
            return;
        }
        for (int i = 0; i < entities.size(); i++) {
            Entity e = entities.get(i);
            if (e != arrow && !e.dead && e.hittable() && e.kind != Entity.Kind.BOMB && arrow.overlaps(e)) {
                arrow.dead = true;
                e.hurt(this, 2, arrow.centerX() - arrow.facing * 20);
                return;
            }
        }
    }

    void hitByFalling(Things.FallingRock rock) {
        if (!player.dead() && rock.overlaps(player)) {
            player.hurt(this, 2, rock.killerName(), rock.centerX(), true);
            rock.dead = true;
            debris(rock.centerX(), rock.centerY(), 0x8a8078, 10);
            sfx(Sfx.BREAK);
            return;
        }
        for (int i = 0; i < entities.size(); i++) {
            Entity e = entities.get(i);
            if (e instanceof Enemy && !e.dead && rock.overlaps(e)) {
                e.hurt(this, 99, rock.centerX());
            }
        }
    }

    void explode(double cx, double cy) {
        int col = Level.cell(cx), row = Level.cell(cy);
        int reach = (int) Math.ceil(BOMB_RADIUS / Tile.SIZE);
        for (int ty = row - reach; ty <= row + reach; ty++) {
            for (int tx = col - reach; tx <= col + reach; tx++) {
                double dx = (tx + 0.5) * Tile.SIZE - cx, dy = (ty + 0.5) * Tile.SIZE - cy;
                if (dx * dx + dy * dy <= BOMB_RADIUS * BOMB_RADIUS) {
                    breakTile(tx, ty);
                    level.setRope(tx, ty, false);
                }
            }
        }
        for (int i = 0; i < entities.size(); i++) {
            Entity e = entities.get(i);
            double dx = e.centerX() - cx, dy = e.centerY() - cy;
            double distance = Math.sqrt(dx * dx + dy * dy);
            if (!e.dead && distance < BOMB_RADIUS + 8) {
                e.vx += dx / Math.max(1, distance) * 220;
                e.vy -= 180;
                e.blast(this, cx, cy);
            }
        }
        double dx = player.centerX() - cx, dy = player.centerY() - cy;
        if (dx * dx + dy * dy < (BOMB_RADIUS + 4) * (BOMB_RADIUS + 4)) {
            player.invuln = 0;
            player.hurt(this, 3, "A YARN BOMB", cx, true);
            player.vx = (dx < 0 ? -1 : 1) * 200;
            player.vy = -260;
        }
        flashes.add(new double[] {cx, cy, 110, 0.35, 0.35});
        shake(7);
        sfx(Sfx.BOOM);
        for (int i = 0; i < 26; i++) {
            double a = random.nextDouble() * Math.PI * 2, s = 30 + random.nextDouble() * 140;
            int color = random.nextInt(3) == 0 ? 0xfff2a0 : random.nextBoolean() ? 0xff9a3c : 0xe0502a;
            particles.add(new Particle(cx, cy, Math.cos(a) * s, Math.sin(a) * s - 30, 0.25 + random.nextDouble() * 0.35,
                    color, 2, 0));
        }
        for (int i = 0; i < 14; i++) {
            double a = random.nextDouble() * Math.PI * 2, s = 10 + random.nextDouble() * 40;
            particles.add(new Particle(cx, cy, Math.cos(a) * s, Math.sin(a) * s - 25, 0.6 + random.nextDouble() * 0.6,
                    random.nextBoolean() ? 0x5a5458 : 0x3c383c, 3, -20));
        }
    }

    /** Breaks a tile, dropping whatever gold or gem was in it. */
    void breakTile(int tx, int ty) {
        byte t = level.get(tx, ty);
        if (!Tile.breakable(t)) {
            return;
        }
        level.set(tx, ty, Tile.AIR);
        double cx = (tx + 0.5) * Tile.SIZE, cy = (ty + 0.5) * Tile.SIZE;
        if (Tile.solid(t)) {
            debris(cx, cy, t == Tile.STONE || Tile.trap(t) || t == Tile.TRAP_SPENT ? level.theme.stone : level.theme.dirt[0], 4);
        }
        if (t == Tile.GOLD || t == Tile.GEM) {
            Things.Pickup loot = t == Tile.GOLD ? Things.Pickup.gold(random.nextInt(4) == 0) : Things.Pickup.gem(gemColor());
            drop(loot, cx, cy);
        }
    }

    void hangRope(int col, int top, int length) {
        for (int row = top; row < top + length; row++) {
            if (level.solid(col, row)) {
                break;
            }
            level.setRope(col, row, true);
        }
        sfx(Sfx.ROPE);
    }

    void throwBomb(Player cat, boolean up, boolean place) {
        Things.YarnBomb bomb = new Things.YarnBomb();
        bomb.x = cat.centerX() - bomb.w / 2;
        if (place) {
            bomb.y = cat.bottom() - bomb.h;
        } else {
            bomb.y = cat.y + 1;
            bomb.vx = cat.facing * 230 + cat.vx * 0.3;
            bomb.vy = up ? -390 : -170;
        }
        entities.add(bomb);
        sfx(Sfx.THROW);
    }

    void throwRope(Player cat) {
        int col = Level.cell(cat.centerX());
        entities.add(new Things.RopeShot((col + 0.5) * Tile.SIZE, cat.y));
        sfx(Sfx.THROW);
    }

    void breakOpen(Things.Breakable box) {
        double cx = box.centerX(), cy = box.centerY();
        sfx(Sfx.BREAK);
        if (box.kind == Entity.Kind.POT) {
            debris(cx, cy, 0xb0643a, 8);
            double roll = random.nextDouble();
            if (roll < 0.4) {
                drop(Things.Pickup.gold(false), cx, cy);
            } else if (roll < 0.55) {
                drop(Things.Pickup.gold(true), cx, cy);
            } else if (roll < 0.65) {
                drop(Things.Pickup.gem(gemColor()), cx, cy);
            } else if (roll < 0.82) {
                Spawn.Kind[] walkers = level.theme.walkers;
                Enemy surprise = Creatures.make(roll < 0.75 ? walkers[random.nextInt(walkers.length)] : Spawn.Kind.SPIDER);
                surprise.x = cx - surprise.w / 2;
                surprise.y = box.bottom() - surprise.h;
                if (surprise instanceof Creatures.Spider) {
                    ((Creatures.Spider) surprise).dropped = true;
                }
                entities.add(surprise);
            }
        } else {
            debris(cx, cy, 0x9a6b3c, 8);
            boolean bombs = random.nextBoolean();
            Things.Pickup supply = new Things.Pickup(bombs ? Entity.Kind.BOMB_BAG : Entity.Kind.ROPE_PILE, 3, 0);
            drop(supply, cx, cy);
        }
    }

    /** Pops loot out of something, with a little hop. */
    void drop(Things.Pickup loot, double cx, double cy) {
        loot.x = cx - loot.w / 2;
        loot.y = cy - loot.h / 2;
        loot.vx = (random.nextDouble() - 0.5) * 80;
        loot.vy = -140;
        loot.delay = 0.3;
        entities.add(loot);
    }

    void collect(Things.Pickup loot) {
        loot.dead = true;
        double cx = loot.centerX(), cy = loot.y;
        switch (loot.kind) {
            case BOMB_BAG -> {
                run.bombs += loot.value;
                texts.add(new Text(cx, cy, "+" + loot.value + " YARN", 0xff8fb0));
                sfx(Sfx.GEM);
            }
            case ROPE_PILE -> {
                run.ropes += loot.value;
                texts.add(new Text(cx, cy, "+" + loot.value + " ROPE", 0xe0c890));
                sfx(Sfx.GEM);
            }
            default -> {
                run.gold += loot.value;
                texts.add(new Text(cx, cy, "+" + loot.value, 0xffd75e));
                sfx(loot.kind == Entity.Kind.GEM ? Sfx.GEM : Sfx.GOLD);
            }
        }
        for (int i = 0; i < 6; i++) {
            particles.add(new Particle(cx, cy + 3, (random.nextDouble() - 0.5) * 60, -20 - random.nextDouble() * 50,
                    0.4, 0xfff2a0, 1, 60));
        }
    }

    void enemyKilled(Enemy e) {
        run.kills++;
        sfx(Sfx.STOMP);
        for (int i = 0; i < 8; i++) {
            double a = random.nextDouble() * Math.PI * 2;
            particles.add(new Particle(e.centerX(), e.centerY(), Math.cos(a) * 50, Math.sin(a) * 50 - 20,
                    0.35 + random.nextDouble() * 0.2, 0xe8e0d8, 2, 0));
        }
    }

    void reachExit() {
        exited = true;
        sfx(Sfx.DOOR);
    }

    // ---------------------------------------------------------------- effects

    void sfx(Sfx sound) {
        if (!sounds.contains(sound)) {
            sounds.add(sound);
        }
    }

    void shake(double amount) {
        shake = Math.max(shake, amount);
    }

    void dust(double x, double y, int count) {
        for (int i = 0; i < count; i++) {
            particles.add(new Particle(x + (random.nextDouble() - 0.5) * 8, y - 1, (random.nextDouble() - 0.5) * 50,
                    -random.nextDouble() * 25, 0.3 + random.nextDouble() * 0.2, 0xb8a890, 1, 30));
        }
    }

    void debris(double x, double y, int color, int count) {
        for (int i = 0; i < count; i++) {
            particles.add(new Particle(x + (random.nextDouble() - 0.5) * 10, y + (random.nextDouble() - 0.5) * 10,
                    (random.nextDouble() - 0.5) * 140, -40 - random.nextDouble() * 120,
                    0.5 + random.nextDouble() * 0.5, color, random.nextInt(3) == 0 ? 2 : 1, 600));
        }
    }

    void sparks(double x, double y) {
        for (int i = 0; i < 5; i++) {
            double a = random.nextDouble() * Math.PI * 2;
            particles.add(new Particle(x, y, Math.cos(a) * 90, Math.sin(a) * 90, 0.15, 0xffffff, 1, 0));
        }
    }

    void hurtBurst(double x, double y) {
        for (int i = 0; i < 8; i++) {
            double a = random.nextDouble() * Math.PI * 2;
            particles.add(new Particle(x, y, Math.cos(a) * 70, Math.sin(a) * 70 - 30, 0.4,
                    i % 2 == 0 ? 0xff5a6a : 0xffffff, 1, 200));
        }
    }
}

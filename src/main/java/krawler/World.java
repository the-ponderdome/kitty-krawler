package krawler;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * One stage being played: the cave, the cat, everything else in it, and the rules for how they
 * meet. It knows nothing about the browser; the renderer and the audio read what it leaves
 * behind (particles, flashes, zaps, sounds, screen shake, messages).
 */
final class World {
    static final double BOMB_RADIUS = 40;
    static final int WHITE = 0xf3ede4, CRIT = 0xffd24a, ZAP = 0x8ad8ff, HEAL = 0x7ae07a;

    /** A number or word floating up from where something happened. */
    static final class Text {
        double x, y, life;
        final String text;
        final int color;

        Text(double x, double y, String text, int color) {
            this(x, y, text, color, 1.1);
        }

        Text(double x, double y, String text, int color, double life) {
            this.x = x;
            this.y = y;
            this.text = text;
            this.color = color;
            this.life = life;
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
    /** Lightning between two points: x1, y1, x2, y2, seconds left. */
    final List<double[]> zaps = new ArrayList<>();
    final List<Sfx> sounds = new ArrayList<>();
    private final List<int[]> traps = new ArrayList<>();
    private final Director director = new Director();
    private final double[] itemClocks = new double[Item.values().length];
    /** The stage objective; null on the final stage. */
    final Objective flap;
    /** The boss, once it has come out. */
    Boss boss;
    double shake;
    double time;
    boolean exited;
    /** The big dog is beaten: the run is won. */
    boolean won;
    double wonTime;
    /** Seconds since the cat died. */
    double deadTime;
    /** The last item picked up, shown with its effect for a few seconds. */
    Item banner;
    double bannerTime;
    /** A big announcement across the screen. */
    String message;
    int messageColor;
    double messageTime;

    World(Run run) {
        this(run, run.stage == Run.FINAL ? LevelGen.arena(run.stageSeed()) : LevelGen.generate(run.stageSeed(), run.stage));
        for (Item item : run.collected) {
            item.stage(run, run.count(item));
        }
    }

    World(Run run, Level level) {
        this.run = run;
        this.level = level;
        random = new Random(level.seed ^ 0x5DEECE66DL);
        player = new Player(run);
        player.placeOnTile(level.entryX, level.entryY);
        player.peakBottom = player.bottom();
        player.onGround = Physics.standing(level, player);
        run.stageGold = run.goldEarned;
        run.stageTime = run.time;
        run.shield = run.maxShield();
        flap = level.arena ? null : new Objective();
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
            case CHEST_SMALL, CHEST_LARGE, CHEST_RARE, SHRINE -> {
                Things.Chest.Type type = switch (s.kind) {
                    case CHEST_LARGE -> Things.Chest.Type.LARGE;
                    case CHEST_RARE -> Things.Chest.Type.RARE;
                    case SHRINE -> Things.Chest.Type.SHRINE;
                    default -> Things.Chest.Type.SMALL;
                };
                e = new Things.Chest(type, Difficulty.price(type.base, run.coefficient()));
                e.placeOnTile(s.tx, s.ty);
            }
            default -> throw new IllegalArgumentException(s.kind.name());
        }
        if (e instanceof Enemy) {
            addEnemy((Enemy) e, false);
        } else {
            entities.add(e);
        }
    }

    private int gemColor() {
        double roll = random.nextDouble();
        return roll < 0.55 ? 0 : roll < 0.87 ? 1 : 2;
    }

    /** Puts a creature in the stage, as strong as the difficulty says; warping ones fade in. */
    void addEnemy(Enemy e, boolean warpIn) {
        double c = run.coefficient();
        e.scale(Difficulty.enemyHealth(c), Difficulty.enemyDamage(c));
        if (warpIn) {
            e.warp = e instanceof Boss ? 1.4 : 0.8;
            sfx(Sfx.SPAWN);
            for (int i = 0; i < 10; i++) {
                double a = random.nextDouble() * Math.PI * 2;
                particles.add(new Particle(e.centerX(), e.centerY(), Math.cos(a) * 30, Math.sin(a) * 30 - 10,
                        0.5 + random.nextDouble() * 0.4, random.nextBoolean() ? 0x6a5a8a : 0x3a3050, 2, -30));
            }
        }
        entities.add(e);
    }

    // ---------------------------------------------------------------- the step

    void step(Input in, double dt) {
        time += dt;
        if (!player.dead() && !exited && !won) {
            run.time += dt;
        }
        shake *= Math.exp(-9 * dt);
        player.update(this, in, dt);
        if (!player.dead()) {
            vitals(dt);
        }
        director.update(this, dt);
        objective(dt);
        finale(dt);
        for (int i = 0; i < entities.size(); i++) {
            Entity e = entities.get(i);
            if (e.dead) {
                continue;
            }
            e.flash -= dt;
            if (e instanceof Boss) {
                ((Boss) e).track(this, dt);
            }
            if (e instanceof Enemy) {
                Enemy enemy = (Enemy) e;
                if (enemy.warp > 0) {
                    enemy.warp -= dt;
                    continue;
                }
                enemy.bleedStep(this, dt);
                if (e.dead) {
                    continue;
                }
            }
            e.update(this, dt);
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
        for (double[] z : zaps) {
            z[4] -= dt;
        }
        zaps.removeIf(z -> z[4] <= 0);
        bannerTime -= dt;
        messageTime -= dt;
        if (player.dead()) {
            deadTime += dt;
        }
        if (won) {
            wonTime += dt;
        }
    }

    /** Health creeping back, the shield refilling after a quiet spell, and items that tick. */
    private void vitals(double dt) {
        run.health = Math.min(run.maxHealth(), run.health + run.regen() * dt);
        if (player.sinceHurt > 4) {
            run.shield = Math.min(run.maxShield(), run.shield + run.maxShield() * 0.5 * dt);
        }
        List<Item> items = run.collected;
        for (int i = 0; i < items.size(); i++) {
            Item item = items.get(i);
            item.update(this, dt, run.count(item));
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
                    strike(e, run.damage(), cat.centerX(), true, WHITE);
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
            } else if (e instanceof Things.ItemDrop) {
                Things.ItemDrop drop = (Things.ItemDrop) e;
                if (drop.delay <= 0) {
                    collect(drop);
                }
            } else if (e.touchDamage() > 0) {
                boolean fromAbove = cat.vy > 0 && cat.prevBottom <= e.y + 4;
                if (e.stompable() && fromAbove) {
                    strike(e, run.damage() * run.stats.stomp, cat.centerX(), true, WHITE);
                    cat.vy = -cat.run.jumpSpeed() * 0.7;
                    cat.jumping = false;
                    cat.peakBottom = cat.bottom();
                    cat.airJumps = run.stats.airJumps;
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

    // ---------------------------------------------------------------- the cat flap and the bosses

    double flapX() {
        return (level.exitX + 0.5) * Tile.SIZE;
    }

    double flapY() {
        return level.exitY * Tile.SIZE;
    }

    boolean atFlap() {
        return flap != null && player.overlaps(level.exitX * Tile.SIZE, (level.exitY - 1) * Tile.SIZE, Tile.SIZE, 2 * Tile.SIZE);
    }

    boolean catNearFlap() {
        return flap != null && !player.dead()
                && Objective.close(player.centerX() - flapX(), player.centerY() - flapY());
    }

    boolean bossAlive() {
        return boss != null && !boss.dead;
    }

    private void objective(double dt) {
        if (flap != null && flap.update(dt, catNearFlap(), bossAlive())) {
            // Charged, and the boss is dead: the rest of the cave's creatures slink away.
            for (Entity e : entities) {
                if (e instanceof Enemy && !e.dead) {
                    e.dead = true;
                    puff(e.centerX(), e.centerY());
                }
            }
            announce("THE CAT FLAP IS OPEN!", 0x8fdc5a);
            flashes.add(new double[] {flapX(), flapY(), 140, 0.8, 0.8});
            sfx(Sfx.CHARGED);
        }
    }

    /** Wakes the cat flap: the charge starts and the biome's boss comes out. */
    void wake() {
        if (!flap.activate()) {
            return;
        }
        sfx(Sfx.WAKE);
        shake(3);
        flashes.add(new double[] {flapX(), flapY(), 120, 0.6, 0.6});
        spawnBoss(Boss.forTheme(level.theme), level.exitX, level.exitY);
    }

    private void spawnBoss(Boss b, int nearX, int nearY) {
        if (!place(b, nearX, nearY, 7, b.flies(), 3)) {
            // Nowhere roomy nearby: drop it in over the flap.
            b.x = nearX * Tile.SIZE + (Tile.SIZE - b.w) / 2;
            b.y = (nearY + 1) * Tile.SIZE - b.h;
        }
        boss = b;
        addEnemy(b, true);
        announce(b.title + " AWAKENS!", 0xff7a5a);
        sfx(Sfx.ROAR);
    }

    /** The final stage: the big dog comes out once the cat steps into its hall. */
    private void finale(double dt) {
        if (!level.arena) {
            return;
        }
        if (boss == null && (time > 4 || Math.abs(player.centerX() - (level.entryX + 0.5) * Tile.SIZE) > 5 * Tile.SIZE)) {
            Boss dog = Boss.forTheme(Theme.DOGHOUSE);
            dog.x = level.w * Tile.SIZE * 0.7;
            dog.y = (level.h - 2) * Tile.SIZE - dog.h;
            dog.facing = -1;
            boss = dog;
            addEnemy(dog, true);
            announce(dog.title + " WANTS TO PLAY!", 0xff7a5a);
            sfx(Sfx.ROAR);
            shake(5);
        }
    }

    private void bossKilled(Boss b) {
        shake(6);
        flashes.add(new double[] {b.centerX(), b.centerY(), 120, 0.7, 0.7});
        for (int i = 0; i < 30; i++) {
            double a = random.nextDouble() * Math.PI * 2, s = 40 + random.nextDouble() * 120;
            particles.add(new Particle(b.centerX(), b.centerY(), Math.cos(a) * s, Math.sin(a) * s - 40,
                    0.6 + random.nextDouble() * 0.6, random.nextBoolean() ? 0xffd24a : 0xffffff, 2, 200));
        }
        if (level.arena) {
            won = true;
            announce("YOU BEAT " + b.title + "!", 0xffd24a);
            sfx(Sfx.CHARGED);
            return;
        }
        announce(b.title + " IS BEATEN!", 0xffd24a);
        // A boss leaves an uncommon item behind, sometimes a rare one.
        Item.Tier tier = chance(0.15) ? Item.Tier.RARE : Item.Tier.UNCOMMON;
        dropItem(Item.random(tier, random), b.centerX(), b.centerY());
    }

    // ---------------------------------------------------------------- pressing up

    /** The cat pressed Up on the ground: open a chest or work the cat flap. True if it did. */
    boolean interact() {
        for (int i = 0; i < entities.size(); i++) {
            Entity e = entities.get(i);
            if (e instanceof Things.Chest && !((Things.Chest) e).open
                    && player.overlaps(e.x - 3, e.y - 3, e.w + 6, e.h + 6)) {
                open((Things.Chest) e);
                return true;
            }
        }
        if (atFlap()) {
            if (flap.state == Objective.State.IDLE) {
                wake();
            } else if (flap.open()) {
                exited = true;
                sfx(Sfx.DOOR);
            }
            return true;
        }
        return false;
    }

    void open(Things.Chest chest) {
        double cx = chest.centerX(), top = chest.y;
        if (run.gold < chest.price) {
            texts.add(new Text(cx, top, "NEED $" + chest.price, 0xff6a6a));
            sfx(Sfx.NOPE);
            return;
        }
        run.gold -= chest.price;
        chest.used = 0;
        if (chest.type == Things.Chest.Type.SHRINE) {
            if (random.nextDouble() < Things.Chest.SHRINE_CHANCE) {
                chest.wins++;
                dropItem(Item.random(chest.tier(random.nextDouble()), random), cx, top);
                texts.add(new Text(cx, top - 6, "LUCKY!", 0xffd24a));
                sfx(Sfx.CHEST);
            } else {
                texts.add(new Text(cx, top - 6, "NOTHING...", 0xc8c0b4));
                sfx(Sfx.NOPE);
            }
            chest.price = (int) Math.round(chest.price * 1.5);
            chest.open = chest.wins >= Things.Chest.SHRINE_WINS;
            return;
        }
        chest.open = true;
        dropItem(Item.random(chest.tier(random.nextDouble()), random), cx, top);
        sfx(Sfx.CHEST);
        for (int i = 0; i < 10; i++) {
            particles.add(new Particle(cx, top + 2, (random.nextDouble() - 0.5) * 70, -40 - random.nextDouble() * 60,
                    0.5, 0xfff2a0, 1, 200));
        }
    }

    void dropItem(Item item, double cx, double cy) {
        Things.ItemDrop drop = new Things.ItemDrop(item);
        drop.x = cx - drop.w / 2;
        drop.y = cy - drop.h;
        drop.vx = (random.nextDouble() - 0.5) * 60;
        drop.vy = -230;
        entities.add(drop);
    }

    void collect(Things.ItemDrop drop) {
        drop.dead = true;
        run.add(drop.item);
        banner = drop.item;
        bannerTime = 4;
        sfx(Sfx.ITEM);
        for (int i = 0; i < 12; i++) {
            double a = random.nextDouble() * Math.PI * 2;
            particles.add(new Particle(drop.centerX(), drop.centerY(), Math.cos(a) * 60, Math.sin(a) * 60 - 20,
                    0.5, drop.item.tier.color, 1, 0));
        }
    }

    // ---------------------------------------------------------------- hits, kills and items

    /**
     * Something the cat did lands on a target. Hits that may "proc" (claws and stomps) can crit
     * and set off the items that react to hits; the damage they do themselves does not, so
     * items never set each other off forever.
     */
    void strike(Entity target, double damage, double fromX, boolean proc, int color) {
        if (target.dead) {
            return;
        }
        Enemy enemy = target instanceof Enemy ? (Enemy) target : null;
        boolean crit = enemy != null && proc && chance(run.stats.crit);
        if (crit) {
            damage *= 2;
            color = CRIT;
        }
        if (enemy != null) {
            String number = String.valueOf((int) Math.max(1, Math.round(damage)));
            texts.add(new Text(target.centerX() + (random.nextDouble() - 0.5) * 6, target.y - 2,
                    crit ? number + "!" : number, color, 0.6));
        }
        target.hurt(this, damage, fromX);
        if (enemy != null && proc) {
            List<Item> items = run.collected;
            for (int i = 0; i < items.size(); i++) {
                Item item = items.get(i);
                item.onHit(this, enemy, damage, run.count(item));
            }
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
        double c = run.coefficient();
        earn(Difficulty.reward(3 * e.worth, c), e.centerX(), e.y, false);
        int levels = run.gainXp(Difficulty.reward(3 * e.worth, c));
        if (levels > 0) {
            texts.add(new Text(player.centerX(), player.y - 4, "LEVEL UP!", 0x8ad8ff, 1.6));
            flashes.add(new double[] {player.centerX(), player.centerY(), 60, 0.5, 0.5});
            sfx(Sfx.LEVEL);
        }
        List<Item> items = run.collected;
        for (int i = 0; i < items.size(); i++) {
            Item item = items.get(i);
            item.onKill(this, e, run.count(item));
        }
        if (e instanceof Boss) {
            bossKilled((Boss) e);
        }
    }

    /** True with chance p; each point of luck gives another roll. */
    boolean chance(double p) {
        for (int i = 0; i <= run.stats.luck; i++) {
            if (random.nextDouble() < p) {
                return true;
            }
        }
        return false;
    }

    void heal(double amount) {
        if (!player.dead()) {
            run.health = Math.min(run.maxHealth(), run.health + amount);
        }
    }

    void earn(int gold, double x, double y, boolean show) {
        run.gold += gold;
        run.goldEarned += gold;
        if (show) {
            texts.add(new Text(x, y, "+" + gold, 0xffd75e));
        }
    }

    /** Fires every period seconds for an item that acts on its own. */
    boolean itemClock(Item item, double dt, double period) {
        itemClocks[item.ordinal()] += dt;
        if (itemClocks[item.ordinal()] >= period) {
            itemClocks[item.ordinal()] -= period;
            return true;
        }
        return false;
    }

    /** Lightning from a point to the nearest few creatures in range. */
    void zapAround(double x, double y, double radius, int count, double damage, Entity skip) {
        List<Entity> struck = new ArrayList<>();
        for (int n = 0; n < count; n++) {
            Enemy nearest = null;
            double best = radius * radius;
            for (Entity e : entities) {
                if (e instanceof Enemy && !e.dead && e != skip && ((Enemy) e).warp <= 0 && !struck.contains(e)) {
                    double dx = e.centerX() - x, dy = e.centerY() - y, d = dx * dx + dy * dy;
                    if (d < best) {
                        best = d;
                        nearest = (Enemy) e;
                    }
                }
            }
            if (nearest == null) {
                return;
            }
            zaps.add(new double[] {x, y, nearest.centerX(), nearest.centerY(), 0.15});
            sfx(Sfx.ZAP);
            struck.add(nearest);
            strike(nearest, damage, x, false, ZAP);
        }
    }

    /** A ring that hurts every creature in it but one. */
    void burst(double x, double y, double radius, double damage, Entity skip) {
        flashes.add(new double[] {x, y, radius * 1.4, 0.2, 0.2});
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4;
            particles.add(new Particle(x, y, Math.cos(a) * radius * 3, Math.sin(a) * radius * 3, 0.2, 0xff9a3c, 2, 0));
        }
        for (int i = 0; i < entities.size(); i++) {
            Entity e = entities.get(i);
            double dx = e.centerX() - x, dy = e.centerY() - y;
            if (e != skip && e instanceof Enemy && !e.dead && dx * dx + dy * dy < radius * radius) {
                strike(e, damage, x, false, 0xff9a3c);
            }
        }
    }

    /** A heavy landing: hurts the cat if it is standing on the same floor close by. */
    void quake(Entity source, double range, double damage) {
        shake(3);
        dust(source.x, source.bottom(), 4);
        dust(source.x + source.w, source.bottom(), 4);
        sfx(Sfx.LAND);
        if (player.onGround && Math.abs(player.bottom() - source.bottom()) < 10
                && Math.abs(player.centerX() - source.centerX()) < range) {
            player.hurt(this, damage, source.killerName(), source.centerX(), false);
        }
    }

    int enemyCount() {
        int n = 0;
        for (Entity e : entities) {
            if (e instanceof Enemy && !e.dead) {
                n++;
            }
        }
        return n;
    }

    /**
     * Finds room for a creature within range tiles of a cell, at least away tiles from the cat:
     * on a floor, or in open air for fliers. Places it there and returns true, or false.
     */
    boolean place(Enemy e, int ax, int ay, int range, boolean air, int away) {
        return place(e, ax, ay, range, air, away, false);
    }

    /** As above; with toCat, only where it can get at the cat: a straight flight for fliers, a walk for the rest. */
    boolean place(Enemy e, int ax, int ay, int range, boolean air, int away, boolean toCat) {
        int catX = Level.cell(player.centerX()), catY = Level.cell(player.centerY());
        for (int attempt = 0; attempt < 80; attempt++) {
            int tx = ax + random.nextInt(2 * range + 1) - range;
            int ty = ay + random.nextInt(range + 1) - range / 2;
            if (Math.abs(tx - catX) < away && Math.abs(ty - catY) < away || !level.inside(tx, ty)) {
                continue;
            }
            if (level.get(tx, ty) != Tile.AIR || level.rope(tx, ty)) {
                continue;
            }
            if (air) {
                if (!level.open(tx, ty + 1) || !level.open(tx, ty - 1)) {
                    continue;
                }
                e.x = tx * Tile.SIZE + (Tile.SIZE - e.w) / 2;
                e.y = ty * Tile.SIZE + (Tile.SIZE - e.h) / 2;
            } else {
                if (!level.solid(tx, ty + 1)) {
                    continue;
                }
                e.placeOnTile(tx, ty);
            }
            if (fits(e) && (!toCat || (air ? clearWay(e, player.centerX(), player.centerY())
                    : Reach.canReach(level, tx, ty, catX, Level.cell(player.bottom() - 1))))) {
                return true;
            }
        }
        return false;
    }

    /** Whether nothing solid stands on the straight line between two points. */
    boolean inSight(double x0, double y0, double x1, double y1) {
        double length = Math.sqrt((x1 - x0) * (x1 - x0) + (y1 - y0) * (y1 - y0));
        for (double d = 0; d < length; d += 4) {
            double t = d / length;
            if (level.solidAt(x0 + (x1 - x0) * t, y0 + (y1 - y0) * t)) {
                return false;
            }
        }
        return true;
    }

    /** Whether a body could fly straight from where it is until its middle reaches a point. */
    boolean clearWay(Body b, double toX, double toY) {
        double x0 = b.centerX(), y0 = b.centerY();
        double length = Math.sqrt((toX - x0) * (toX - x0) + (toY - y0) * (toY - y0));
        // A little slack: the flight ends against the cat, which may stand right on the floor.
        double hw = b.w / 2 - 4, hh = b.h / 2 - 4;
        for (double d = 0; d <= length; d += 4) {
            double t = length == 0 ? 0 : d / length;
            double cx = x0 + (toX - x0) * t, cy = y0 + (toY - y0) * t;
            for (int i = -1; i <= 1; i++) {
                for (int j = -1; j <= 1; j++) {
                    if ((i != 0 || j != 0) && level.solidAt(cx + i * hw, cy + j * hh)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /** Whether a body's box is clear of rock and spikes. */
    boolean fits(Body b) {
        for (int ty = Level.cell(b.y + 0.01); ty <= Level.cell(b.y + b.h - 0.01); ty++) {
            for (int tx = Level.cell(b.x + 0.01); tx <= Level.cell(b.x + b.w - 0.01); tx++) {
                if (!level.open(tx, ty)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Damage from traps, scaled like the creatures' so they stay a threat. */
    double trapDamage(double base) {
        return base * Difficulty.enemyDamage(run.coefficient());
    }

    void announce(String text, int color) {
        message = text;
        messageColor = color;
        messageTime = 3;
    }

    // ---------------------------------------------------------------- things happening

    void arrowHits(Things.Arrow arrow) {
        if (!player.dead() && arrow.overlaps(player)) {
            arrow.dead = true;
            player.hurt(this, trapDamage(35), arrow.killerName(), arrow.centerX() - arrow.facing * 20, false);
            return;
        }
        for (int i = 0; i < entities.size(); i++) {
            Entity e = entities.get(i);
            if (e != arrow && !e.dead && e.hittable() && e.kind != Entity.Kind.BOMB && arrow.overlaps(e)) {
                arrow.dead = true;
                e.hurt(this, 40, arrow.centerX() - arrow.facing * 20);
                return;
            }
        }
    }

    void hitByFalling(Things.FallingRock rock) {
        if (!player.dead() && rock.overlaps(player)) {
            player.hurt(this, trapDamage(35), rock.killerName(), rock.centerX(), true);
            rock.dead = true;
            debris(rock.centerX(), rock.centerY(), 0x8a8078, 10);
            sfx(Sfx.BREAK);
            return;
        }
        for (int i = 0; i < entities.size(); i++) {
            Entity e = entities.get(i);
            if (e instanceof Enemy && !e.dead && rock.overlaps(e)) {
                e.blast(this, rock.centerX(), rock.centerY());
                rock.dead = true;
            }
        }
    }

    double bombRadius() {
        return BOMB_RADIUS * run.stats.bombRadius;
    }

    void explode(double cx, double cy) {
        double radius = bombRadius();
        int col = Level.cell(cx), row = Level.cell(cy);
        int reach = (int) Math.ceil(radius / Tile.SIZE);
        for (int ty = row - reach; ty <= row + reach; ty++) {
            for (int tx = col - reach; tx <= col + reach; tx++) {
                double dx = (tx + 0.5) * Tile.SIZE - cx, dy = (ty + 0.5) * Tile.SIZE - cy;
                if (dx * dx + dy * dy <= radius * radius) {
                    breakTile(tx, ty);
                    level.setRope(tx, ty, false);
                }
            }
        }
        for (int i = 0; i < entities.size(); i++) {
            Entity e = entities.get(i);
            double dx = e.centerX() - cx, dy = e.centerY() - cy;
            double distance = Math.sqrt(dx * dx + dy * dy);
            if (!e.dead && distance < radius + 8) {
                if (!(e instanceof Boss)) {
                    e.vx += dx / Math.max(1, distance) * 220;
                    e.vy -= 180;
                }
                e.blast(this, cx, cy);
            }
        }
        double dx = player.centerX() - cx, dy = player.centerY() - cy;
        if (!run.stats.bombSafe && dx * dx + dy * dy < (radius + 4) * (radius + 4)) {
            player.invuln = 0;
            player.hurt(this, run.maxHealth() * 0.4, "A YARN BOMB", cx, true);
            player.vx = (dx < 0 ? -1 : 1) * 200;
            player.vy = -260;
        }
        flashes.add(new double[] {cx, cy, radius * 2.75, 0.35, 0.35});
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
                addEnemy(surprise, false);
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
                earn(Difficulty.reward(loot.value, run.coefficient()), cx, cy, true);
                sfx(loot.kind == Entity.Kind.GEM ? Sfx.GEM : Sfx.GOLD);
            }
        }
        for (int i = 0; i < 6; i++) {
            particles.add(new Particle(cx, cy + 3, (random.nextDouble() - 0.5) * 60, -20 - random.nextDouble() * 50,
                    0.4, 0xfff2a0, 1, 60));
        }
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

    void puff(double x, double y) {
        for (int i = 0; i < 8; i++) {
            double a = random.nextDouble() * Math.PI * 2;
            particles.add(new Particle(x, y, Math.cos(a) * 30, Math.sin(a) * 30 - 10, 0.5, 0x6a5a8a, 2, -30));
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

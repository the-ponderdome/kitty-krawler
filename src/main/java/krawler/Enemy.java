package krawler;

/**
 * Creatures that hurt the cat on touch, can be clawed and squashed, and count as kills. Their
 * health and bite grow with the difficulty they were born into.
 */
abstract class Enemy extends Entity {
    private final String name;
    private double damage;
    double maxHp;
    /** How much gold and experience it is worth, before difficulty. */
    double worth = 1;
    /** Seconds left of appearing out of thin air: frozen and harmless until then. */
    double warp;
    /** Spawned to hunt: it turns toward the cat when it is close and level with it. */
    boolean hunting;
    /** Bleeding: damage still to come, and the seconds it is spread over. */
    private double bleedLeft, bleedTime, bleedTick;

    Enemy(Kind kind, String name, double w, double h, double hp, double damage) {
        super(kind, w, h);
        this.name = name;
        this.hp = this.maxHp = hp;
        this.damage = damage;
    }

    /** Sets its strength for the difficulty. */
    void scale(double health, double bite) {
        hp *= health;
        maxHp *= health;
        damage *= bite;
    }

    @Override
    boolean hittable() {
        return true;
    }

    @Override
    double touchDamage() {
        return warp > 0 ? 0 : damage;
    }

    @Override
    boolean stompable() {
        return true;
    }

    @Override
    String killerName() {
        return name;
    }

    @Override
    void died(World world) {
        world.enemyKilled(this);
    }

    boolean bleeding() {
        return bleedLeft > 0;
    }

    /** Adds this much damage, dealt over the next three seconds. */
    void bleed(double amount) {
        bleedLeft += amount;
        bleedTime = 3;
    }

    /** Bleeding hurts four times a second. */
    void bleedStep(World world, double dt) {
        if (bleedLeft <= 0) {
            return;
        }
        bleedTick -= dt;
        if (bleedTick > 0) {
            return;
        }
        bleedTick = 0.25;
        double hit = bleedLeft * 0.25 / Math.max(0.25, bleedTime);
        bleedLeft -= hit;
        bleedTime -= 0.25;
        if (bleedTime <= 0) {
            bleedLeft = 0;
        }
        double kick = knock;
        knock = 0;
        world.strike(this, hit, centerX(), false, 0xff5a6a);
        knock = kick;
        world.particles.add(new Particle(centerX(), centerY(), 0, 20, 0.4, 0xc0283a, 1, 300));
    }

    /** Walks along the ground, turning around at walls and ledges, and toward the cat if hunting. */
    void patrol(World world, double dt, double speed) {
        if (hunting && onGround) {
            Player cat = world.player;
            if (Math.abs(cat.bottom() - bottom()) < 20 && Math.abs(cat.centerX() - centerX()) < 170 && !cat.dead()) {
                facing = towardCat(world);
            }
        }
        if (onGround && flash <= 0) {
            vx = facing * speed;
        }
        Physics.fall(this, dt);
        Physics.move(world.level, this, dt);
        if (hitWall != 0) {
            facing = -hitWall;
        } else if (onGround && ledgeAhead(world.level)) {
            facing = -facing;
            vx = 0;
        }
    }

    boolean ledgeAhead(Level level) {
        double ahead = facing > 0 ? x + w + 1 : x - 1;
        return !level.solidAt(ahead, y + h + 1) && level.get(Level.cell(ahead), Level.cell(y + h + 1)) != Tile.LADDER
                || level.get(Level.cell(ahead), Level.cell(y + h - 1)) == Tile.SPIKES;
    }

    /** -1 or 1 towards the cat. */
    int towardCat(World world) {
        return world.player.centerX() < centerX() ? -1 : 1;
    }

    double distanceToCat(World world) {
        double dx = world.player.centerX() - centerX(), dy = world.player.centerY() - centerY();
        return Math.sqrt(dx * dx + dy * dy);
    }
}

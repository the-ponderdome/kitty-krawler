package krawler;

/** Creatures that hurt the cat on touch, can be clawed and squashed, and count as kills. */
abstract class Enemy extends Entity {
    private final String name;
    private final int damage;

    Enemy(Kind kind, String name, double w, double h, int hp, int damage) {
        super(kind, w, h);
        this.name = name;
        this.hp = hp;
        this.damage = damage;
    }

    @Override
    boolean hittable() {
        return true;
    }

    @Override
    int touchDamage() {
        return damage;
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

    /** Walks along the ground, turning around at walls and ledges. */
    void patrol(World world, double dt, double speed) {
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

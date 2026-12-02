package krawler;

/** A speck of dust, debris, fire or sparkle. Pure data; the renderer draws them as pixels. */
final class Particle {
    double x, y, vx, vy;
    double life, maxLife;
    int color;
    int size;
    double gravity;
    /** Every other speck made; fast quality draws only these. Never changes, so nothing flickers. */
    final boolean everyOther = (made++ & 1) == 0;
    private static int made;

    Particle(double x, double y, double vx, double vy, double life, int color, int size, double gravity) {
        this.x = x;
        this.y = y;
        this.vx = vx;
        this.vy = vy;
        this.life = this.maxLife = life;
        this.color = color;
        this.size = size;
        this.gravity = gravity;
    }

    /** Moves it along; returns false once it has faded out. */
    boolean update(Level level, double dt) {
        life -= dt;
        vy += gravity * dt;
        double nx = x + vx * dt, ny = y + vy * dt;
        if (gravity > 0 && level.solidAt(nx, ny)) {
            // Bits of debris bounce and settle instead of sinking into the ground.
            if (level.solidAt(nx, y)) {
                vx *= -0.4;
            } else {
                x = nx;
            }
            if (level.solidAt(x, ny)) {
                vy *= -0.3;
                vx *= 0.7;
            } else {
                y = ny;
            }
        } else {
            x = nx;
            y = ny;
        }
        return life > 0;
    }
}

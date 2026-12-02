package krawler;

/**
 * The game loop's timing, with no browser code: turns uneven frames into fixed steps of game
 * time, and keeps the frame rate for the counter and for noticing a computer that cannot keep up.
 */
final class FrameClock {
    /** Game time per step. */
    static final double STEP = 1.0 / 60;
    /**
     * Most steps one frame may run, which keeps up down to 15 frames a second. Below that the
     * game runs slower instead of jumping ahead, so one slow frame cannot pile more work on the
     * next and spiral.
     */
    static final int MAX_STEPS = 4;
    /** Gaps longer than this (a hidden tab, a stall) are not counted toward the frame rate. */
    static final double GAP = 0.5;
    /** Frame rate under which a second counts as slow, and slow seconds in a row to fall behind. */
    static final double SLOW_FPS = 45;
    static final int SLOW_SECONDS = 4;

    private double accumulator;
    private double window;
    private int drawn;
    private int slowSeconds;
    /** Frames drawn per second over the last full second, or -1 before the first. */
    double fps = -1;

    /** How many steps to run for a frame that came this many seconds after the last. */
    int steps(double elapsed) {
        accumulator += Math.max(0, elapsed);
        int steps = 0;
        while (accumulator >= STEP && steps < MAX_STEPS) {
            accumulator -= STEP;
            steps++;
        }
        if (accumulator >= STEP) {
            // Too far behind to catch up: let the rest go.
            accumulator %= STEP;
        }
        return steps;
    }

    /**
     * Counts a frame toward the frame rate. Seconds only count toward falling behind while
     * {@code watching}, that is while a run is being played.
     */
    void frame(double elapsed, boolean draw, boolean watching) {
        if (elapsed > GAP) {
            window = 0;
            drawn = 0;
            return;
        }
        window += elapsed;
        if (draw) {
            drawn++;
        }
        if (window >= 1) {
            fps = drawn / window;
            slowSeconds = watching && fps < SLOW_FPS ? slowSeconds + 1 : 0;
            window = 0;
            drawn = 0;
        }
    }

    /** Whether the frame rate has stayed low for several seconds of play. */
    boolean fallingBehind() {
        return slowSeconds >= SLOW_SECONDS;
    }
}

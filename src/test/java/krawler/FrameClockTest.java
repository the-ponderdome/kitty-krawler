package krawler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FrameClockTest {
    private static final double STEP = FrameClock.STEP;

    @Test
    void sixtyFramesASecondRunOneStepEach() {
        FrameClock clock = new FrameClock();
        int steps = 0;
        for (int i = 0; i < 600; i++) {
            steps += clock.steps(STEP);
        }
        assertEquals(600, steps, 1);
    }

    @Test
    void slowFramesCatchUpWithMoreSteps() {
        FrameClock clock = new FrameClock();
        int steps = 0;
        for (int i = 0; i < 200; i++) {
            steps += clock.steps(1.0 / 20);
        }
        assertEquals(600, steps, 1, "20 frames a second still keeps the game at full speed");
    }

    @Test
    void oneFrameNeverRunsMoreThanTheCap() {
        FrameClock clock = new FrameClock();
        assertEquals(FrameClock.MAX_STEPS, clock.steps(2.0), "a two second stall");
        assertEquals(1, clock.steps(STEP), "and the time beyond the cap is let go, not owed");
    }

    @Test
    void framesSlowerThanTheCapRunTheGameSlowerInsteadOfPilingUp() {
        FrameClock clock = new FrameClock();
        for (int i = 0; i < 10; i++) {
            assertEquals(FrameClock.MAX_STEPS, clock.steps(0.1));
        }
    }

    @Test
    void negativeTimeRunsNothing() {
        assertEquals(0, new FrameClock().steps(-1));
    }

    @Test
    void theFrameRateCountsFramesDrawnEachSecond() {
        FrameClock clock = new FrameClock();
        assertEquals(-1, clock.fps);
        for (int i = 0; i < 128; i++) {
            clock.frame(1.0 / 128, i % 2 == 0, true);
        }
        assertEquals(64, clock.fps, 1e-9, "a fast screen drawing every other frame");
        assertFalse(clock.fallingBehind());
    }

    @Test
    void severalSlowSecondsOfPlayMeanFallingBehind() {
        FrameClock clock = new FrameClock();
        for (int second = 0; second < FrameClock.SLOW_SECONDS; second++) {
            assertFalse(clock.fallingBehind());
            for (int i = 0; i < 32; i++) {
                clock.frame(1.0 / 32, true, true);
            }
        }
        assertTrue(clock.fallingBehind());
    }

    @Test
    void slowSecondsOutsidePlayOrAfterAPauseDoNotCount() {
        FrameClock clock = new FrameClock();
        for (int i = 0; i < 32 * 10; i++) {
            clock.frame(1.0 / 32, true, false);
        }
        assertFalse(clock.fallingBehind(), "menus and loading do not count");
        for (int second = 0; second < FrameClock.SLOW_SECONDS - 1; second++) {
            for (int i = 0; i < 32; i++) {
                clock.frame(1.0 / 32, true, true);
            }
        }
        for (int i = 0; i < 64; i++) {
            clock.frame(1.0 / 64, true, true);
        }
        for (int i = 0; i < 32; i++) {
            clock.frame(1.0 / 32, true, true);
        }
        assertFalse(clock.fallingBehind(), "a good second in between starts the count again");
    }

    @Test
    void aLongGapIsNotCounted() {
        FrameClock clock = new FrameClock();
        for (int i = 0; i < 64; i++) {
            clock.frame(1.0 / 64, true, true);
        }
        clock.frame(30, true, true);
        assertEquals(64, clock.fps, 1e-9, "a hidden tab does not show as a slow frame rate");
    }
}

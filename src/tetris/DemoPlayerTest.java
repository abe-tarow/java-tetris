package tetris;

import java.util.Random;

/**
 * Standalone unit tests for DemoPlayer AI and high-score isolation during demo mode.
 */
public class DemoPlayerTest {
    public static void main(String[] args) {
        testDemoPlayerPlaysAndClearsLines();
        testDemoModeDoesNotOverwriteHighScore();
        System.out.println("All DemoPlayer tests passed!");
    }

    private static void testDemoPlayerPlaysAndClearsLines() {
        TetrisEngine engine = new TetrisEngine(new Random(2026L));
        DemoPlayer demo = new DemoPlayer();

        // Simulate 40 seconds of demo gameplay in 20ms frames
        for (int frame = 0; frame < 2000; frame++) {
            demo.update(engine, 20L);
            engine.tick(20L);
        }

        assertTrue(engine.getScore() > 0, "Demo AI should earn score while placing pieces");
        assertTrue(engine.getLinesCleared() >= 1, "Demo AI should clear at least 1 line during demo");
        assertTrue(engine.getState() == TetrisEngine.GameState.RUNNING, "Demo should remain running");
    }

    private static void testDemoModeDoesNotOverwriteHighScore() {
        TetrisEngine engine = new TetrisEngine(new Random(99L));
        engine.setHighScore(500);
        engine.setHighScoreTrackingEnabled(false);

        DemoPlayer demo = new DemoPlayer();
        for (int frame = 0; frame < 1500; frame++) {
            demo.update(engine, 20L);
            engine.tick(20L);
        }

        assertTrue(engine.getScore() > 0, "Demo AI should accumulate demo score");
        assertEquals(500, engine.getHighScore(), "Demo play must not overwrite persisted high score");

        // Switching back to player mode restores high-score tracking
        engine.setHighScoreTrackingEnabled(true);
        engine.reset();
        assertEquals(0, engine.getScore(), "Real game should start at score 0");
        assertEquals(500, engine.getHighScore(), "Persisted high score should remain intact");
    }

    private static void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError("Assertion failed: " + message);
        }
    }

    private static void assertEquals(Object expected, Object actual, String message) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError(message + " - expected: " + expected + ", actual: " + actual);
        }
    }
}

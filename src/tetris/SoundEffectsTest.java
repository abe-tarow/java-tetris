package tetris;

import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Standalone unit tests for SoundEffects PCM synthesis and TetrisEngine EventListener hooks.
 */
public class SoundEffectsTest {
    public static void main(String[] args) {
        testAllSoundBuffersSynthesized();
        testMuteToggle();
        testEngineEventListenerCallbacks();
        System.out.println("All SoundEffects tests passed!");
    }

    private static void testAllSoundBuffersSynthesized() {
        SoundEffects sfx = new SoundEffects();
        for (SoundEffects.SoundType type : SoundEffects.SoundType.values()) {
            byte[] pcm = sfx.getBufferForTest(type);
            assertTrue(pcm != null && pcm.length > 0, "PCM buffer must exist for " + type);
            assertEquals(0, pcm.length % 2, "16-bit PCM length must be even for " + type);
        }
    }

    private static void testMuteToggle() {
        SoundEffects sfx = new SoundEffects();
        assertTrue(!sfx.isMuted(), "Sound should default to unmuted");
        assertTrue(sfx.toggleMute(), "First toggle should mute");
        assertTrue(sfx.isMuted(), "Should report muted");
        assertTrue(!sfx.toggleMute(), "Second toggle should unmute");
        assertTrue(!sfx.isMuted(), "Should report unmuted");
    }

    private static void testEngineEventListenerCallbacks() {
        TetrisEngine engine = new TetrisEngine(new Random(11L));
        AtomicInteger moves = new AtomicInteger();
        AtomicInteger rotates = new AtomicInteger();
        AtomicInteger hardDrops = new AtomicInteger();
        AtomicInteger holds = new AtomicInteger();
        AtomicInteger lineClears = new AtomicInteger();

        engine.setEventListener(new TetrisEngine.EventListener() {
            @Override
            public void onMove() {
                moves.incrementAndGet();
            }

            @Override
            public void onRotate() {
                rotates.incrementAndGet();
            }

            @Override
            public void onHardDrop() {
                hardDrops.incrementAndGet();
            }

            @Override
            public void onHold() {
                holds.incrementAndGet();
            }

            @Override
            public void onLineClear(int linesCleared, int combo) {
                lineClears.addAndGet(linesCleared);
            }
        });

        engine.setCurrentPieceForTest(new Piece(TetrominoType.T, 4, 4, 0));
        engine.moveLeft();
        engine.moveRight();
        engine.rotateClockwise();
        engine.hold();

        // Set up a 1-line clear with hard drop
        int bottomRow = TetrisEngine.TOTAL_HEIGHT - 1;
        for (int col = 0; col < TetrisEngine.BOARD_WIDTH; col++) {
            if (col < 3 || col > 6) {
                engine.setCellForTest(bottomRow, col, TetrominoType.J);
            }
        }
        engine.setCurrentPieceForTest(new Piece(TetrominoType.I, 3, 2, 0));
        engine.hardDrop();

        assertEquals(2, moves.get(), "Should fire 2 move events");
        assertEquals(1, rotates.get(), "Should fire 1 rotate event");
        assertEquals(1, holds.get(), "Should fire 1 hold event");
        assertEquals(1, hardDrops.get(), "Should fire 1 hard drop event");
        assertEquals(1, lineClears.get(), "Should fire 1 line clear event");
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

package tetris;

import java.util.EnumSet;
import java.util.Random;
import java.util.Set;

/**
 * Standalone unit tests for TetrisEngine (no external test framework required).
 */
public class TetrisEngineTest {
    public static void main(String[] args) {
        testInitialStateAndSevenBag();
        testMovementAndBounds();
        testHardDropAndScoring();
        testLineClearAndLevelProgress();
        testHoldPieceRule();
        testPauseToggle();
        testSoftDropKeepsLockDelayWhenGrounded();
        testStageClearAt15LinesAndAllClearAtStage100();
        System.out.println("All TetrisEngine tests passed!");
    }

    private static void testInitialStateAndSevenBag() {
        TetrisEngine engine = new TetrisEngine(new Random(42L));
        assertTrue(engine.getState() == TetrisEngine.GameState.RUNNING, "Game should start running");
        assertTrue(engine.getCurrentPiece() != null, "Current piece should be spawned");
        assertEquals(TetrisEngine.NEXT_PREVIEW_COUNT, engine.getNextPieces().size(), "Next preview count");

        // Drop 7 pieces and confirm all 7 types appear in the first bag
        Set<TetrominoType> seen = EnumSet.noneOf(TetrominoType.class);
        for (int i = 0; i < 7; i++) {
            seen.add(engine.getCurrentPiece().getType());
            engine.hardDrop();
        }
        assertEquals(7, seen.size(), "7-bag should yield all 7 unique tetrominoes");
    }

    private static void testMovementAndBounds() {
        TetrisEngine engine = new TetrisEngine(new Random(7L));
        engine.setCurrentPieceForTest(new Piece(TetrominoType.T, 4, 4, 0));

        assertTrue(engine.moveLeft(), "Should move left");
        assertEquals(3, engine.getCurrentPiece().getX(), "X after moveLeft");

        assertTrue(engine.moveRight(), "Should move right");
        assertEquals(4, engine.getCurrentPiece().getX(), "X after moveRight");

        // Push to left wall and verify it cannot exit bounds
        for (int i = 0; i < 10; i++) {
            engine.moveLeft();
        }
        assertEquals(0, engine.getCurrentPiece().getX(), "Should clamp at left wall");
        assertTrue(!engine.moveLeft(), "Move past left wall should fail");

        // Wall kick near left wall
        assertTrue(engine.rotateClockwise(), "CW rotation near wall should succeed");
    }

    private static void testHardDropAndScoring() {
        TetrisEngine engine = new TetrisEngine(new Random(1L));
        engine.setCurrentPieceForTest(new Piece(TetrominoType.O, 4, 2, 0));
        int dropped = engine.hardDrop();
        assertTrue(dropped > 0, "Hard drop distance should be positive");
        assertEquals(dropped * 2, engine.getScore(), "Hard drop awards 2 points per cell");
    }

    private static void testLineClearAndLevelProgress() {
        TetrisEngine engine = new TetrisEngine(new Random(2L));
        int bottomRow = TetrisEngine.TOTAL_HEIGHT - 1;
        // Fill bottom row except columns 3..6 so a horizontal I-piece completes it
        for (int col = 0; col < TetrisEngine.BOARD_WIDTH; col++) {
            if (col < 3 || col > 6) {
                engine.setCellForTest(bottomRow, col, TetrominoType.J);
            }
        }
        engine.setCurrentPieceForTest(new Piece(TetrominoType.I, 3, 2, 0));
        engine.hardDrop();

        assertEquals(1, engine.getLinesCleared(), "Should clear 1 completed line");
        assertTrue(engine.getScore() >= 100, "Single line clear should award at least 100 points");
        for (int col = 0; col < TetrisEngine.BOARD_WIDTH; col++) {
            assertTrue(engine.getCell(bottomRow, col) == null, "Cleared bottom row should be empty");
        }
    }

    private static void testHoldPieceRule() {
        TetrisEngine engine = new TetrisEngine(new Random(3L));
        TetrominoType firstType = engine.getCurrentPiece().getType();

        assertTrue(engine.hold(), "First hold should succeed");
        assertEquals(firstType, engine.getHoldPiece(), "Hold slot should store first piece");
        assertTrue(!engine.hold(), "Second hold in same turn must be rejected");

        engine.hardDrop();
        assertTrue(engine.hold(), "Hold should be allowed again after locking a piece");
    }

    private static void testPauseToggle() {
        TetrisEngine engine = new TetrisEngine(new Random(4L));
        engine.togglePause();
        assertEquals(TetrisEngine.GameState.PAUSED, engine.getState(), "Should enter PAUSED");
        assertTrue(!engine.moveLeft(), "Input should be ignored while paused");
        engine.togglePause();
        assertEquals(TetrisEngine.GameState.RUNNING, engine.getState(), "Should resume RUNNING");
    }

    private static void testSoftDropKeepsLockDelayWhenGrounded() {
        TetrisEngine engine = new TetrisEngine(new Random(5L));
        int groundedY = TetrisEngine.TOTAL_HEIGHT - 2; // O-piece occupies rows y and y+1
        engine.setCurrentPieceForTest(new Piece(TetrominoType.O, 4, groundedY - 1, 0));

        // First softDrop moves piece onto the floor (+1 score, not yet locked)
        assertTrue(engine.softDrop(), "First soft drop should move down");
        assertEquals(groundedY, engine.getCurrentPiece().getY(), "Piece should now rest on floor");
        assertEquals(1, engine.getScore(), "Moving down 1 cell awards 1 point");
        assertTrue(engine.getCell(TetrisEngine.TOTAL_HEIGHT - 1, 5) == null, "Piece should not be locked yet");

        // Second softDrop while grounded should not bypass lock delay
        assertTrue(!engine.softDrop(), "Soft drop while grounded should return false and keep lock delay");
        assertTrue(engine.getCell(TetrisEngine.TOTAL_HEIGHT - 1, 5) == null, "Piece should still wait for lock delay");

        // Before 500ms lock delay expires, piece remains unlocked
        engine.tick(300L);
        assertTrue(engine.getCell(TetrisEngine.TOTAL_HEIGHT - 1, 5) == null, "Piece should remain unlocked before 500ms");

        // Once lock delay completes, piece locks onto the board
        engine.tick(250L);
        assertEquals(TetrominoType.O, engine.getCell(TetrisEngine.TOTAL_HEIGHT - 1, 5), "O-piece should lock after lock delay");
        assertTrue(engine.getCurrentPiece().getY() < groundedY, "Next piece should be spawned near top");
    }

    private static void testStageClearAt15LinesAndAllClearAtStage100() {
        TetrisEngine engine = new TetrisEngine(new Random(6L));
        assertEquals(1, engine.getStage(), "Initial stage should be 1");
        assertEquals(15, engine.getStageLinesRemaining(), "Stage goal should be 15 lines");
        assertEquals(0, TetrisEngine.getObstacleRowCountForStage(1), "Stage 1 should start empty");
        assertTrue(TetrisEngine.getObstacleRowCountForStage(100) <= 8, "Obstacle rows should be capped at 8");

        // Set 14 cleared lines on Stage 1, then clear 15th line
        engine.setStageLinesForTest(14);
        int bottomRow = TetrisEngine.TOTAL_HEIGHT - 1;
        for (int col = 0; col < TetrisEngine.BOARD_WIDTH; col++) {
            if (col < 3 || col > 6) {
                engine.setCellForTest(bottomRow, col, TetrominoType.L);
            }
        }
        engine.setCurrentPieceForTest(new Piece(TetrominoType.I, 3, 2, 0));
        engine.hardDrop();

        assertEquals(TetrisEngine.GameState.STAGE_CLEAR, engine.getState(), "15th line should trigger STAGE_CLEAR");
        assertEquals(500, engine.getLastStageClearBonus(), "Stage 1 bonus should be 500");

        // After stage clear delay, advance to Stage 2
        engine.tick(1600L);
        assertEquals(TetrisEngine.GameState.RUNNING, engine.getState(), "Should resume RUNNING on Stage 2");
        assertEquals(2, engine.getStage(), "Stage should advance to 2");
        assertEquals(0, engine.getStageLinesCleared(), "Stage lines should reset to 0");

        // Verify Stage 100 clear triggers ALL_CLEAR
        engine.reset(TetrisEngine.MAX_STAGE);
        assertEquals(100, engine.getStage(), "Reset(100) should start at Stage 100");
        // Clear top rows cleanly so test piece drops to bottomRow reliably
        for (int row = 0; row < TetrisEngine.TOTAL_HEIGHT; row++) {
            for (int col = 0; col < TetrisEngine.BOARD_WIDTH; col++) {
                engine.setCellForTest(row, col, null);
            }
        }
        engine.setStageLinesForTest(14);
        for (int col = 0; col < TetrisEngine.BOARD_WIDTH; col++) {
            if (col < 3 || col > 6) {
                engine.setCellForTest(bottomRow, col, TetrominoType.T);
            }
        }
        engine.setCurrentPieceForTest(new Piece(TetrominoType.I, 3, 2, 0));
        engine.hardDrop();

        assertEquals(TetrisEngine.GameState.ALL_CLEAR, engine.getState(), "Clearing 15 lines on Stage 100 should trigger ALL_CLEAR");
        assertEquals(100_000, engine.getLastStageClearBonus(), "Stage 100 grand clear bonus should be 100,000");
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

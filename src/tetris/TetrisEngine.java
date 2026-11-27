package tetris;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Random;

/**
 * Core Tetris game engine decoupled from UI rendering.
 * Features: 10x20 visible board (+2 hidden spawn rows), 7-bag randomizer,
 * SRS wall kicks, ghost piece, hold piece, lock delay, scoring, combos, and levels.
 */
public class TetrisEngine {
    public static final int BOARD_WIDTH = 10;
    public static final int VISIBLE_HEIGHT = 20;
    public static final int HIDDEN_ROWS = 2;
    public static final int TOTAL_HEIGHT = VISIBLE_HEIGHT + HIDDEN_ROWS;
    public static final int NEXT_PREVIEW_COUNT = 3;
    public static final int MAX_STAGE = 100;
    public static final int LINES_PER_STAGE = 15;

    private static final long LOCK_DELAY_MS = 500L;
    private static final long STAGE_CLEAR_DELAY_MS = 1600L;
    private static final int MAX_LOCK_RESETS = 12;

    // SRS wall kick offsets {dx, dy} with +y downward
    private static final int[][][] JLSTZ_KICKS = {
        // 0 -> 1
        { { 0, 0 }, { -1, 0 }, { -1, -1 }, { 0, 2 }, { -1, 2 } },
        // 1 -> 0
        { { 0, 0 }, { 1, 0 }, { 1, 1 }, { 0, -2 }, { 1, -2 } },
        // 1 -> 2
        { { 0, 0 }, { 1, 0 }, { 1, 1 }, { 0, -2 }, { 1, -2 } },
        // 2 -> 1
        { { 0, 0 }, { -1, 0 }, { -1, -1 }, { 0, 2 }, { -1, 2 } },
        // 2 -> 3
        { { 0, 0 }, { 1, 0 }, { 1, -1 }, { 0, 2 }, { 1, 2 } },
        // 3 -> 2
        { { 0, 0 }, { -1, 0 }, { -1, 1 }, { 0, -2 }, { -1, -2 } },
        // 3 -> 0
        { { 0, 0 }, { -1, 0 }, { -1, 1 }, { 0, -2 }, { -1, -2 } },
        // 0 -> 3
        { { 0, 0 }, { 1, 0 }, { 1, -1 }, { 0, 2 }, { 1, 2 } }
    };

    private static final int[][][] I_KICKS = {
        // 0 -> 1
        { { 0, 0 }, { -2, 0 }, { 1, 0 }, { -2, 1 }, { 1, -2 } },
        // 1 -> 0
        { { 0, 0 }, { 2, 0 }, { -1, 0 }, { 2, -1 }, { -1, 2 } },
        // 1 -> 2
        { { 0, 0 }, { -1, 0 }, { 2, 0 }, { -1, -2 }, { 2, 1 } },
        // 2 -> 1
        { { 0, 0 }, { 1, 0 }, { -2, 0 }, { 1, 2 }, { -2, -1 } },
        // 2 -> 3
        { { 0, 0 }, { 2, 0 }, { -1, 0 }, { 2, -1 }, { -1, 2 } },
        // 3 -> 2
        { { 0, 0 }, { -2, 0 }, { 1, 0 }, { -2, 1 }, { 1, -2 } },
        // 3 -> 0
        { { 0, 0 }, { 1, 0 }, { -2, 0 }, { 1, 2 }, { -2, -1 } },
        // 0 -> 3
        { { 0, 0 }, { -1, 0 }, { 2, 0 }, { -1, -2 }, { 2, 1 } }
    };

    public enum GameState {
        RUNNING,
        PAUSED,
        STAGE_CLEAR,
        ALL_CLEAR,
        GAME_OVER
    }

    public interface EventListener {
        default void onMove() {}
        default void onRotate() {}
        default void onSoftDrop() {}
        default void onHardDrop() {}
        default void onHold() {}
        default void onPieceLock() {}
        default void onLineClear(int linesCleared, int combo) {}
        default void onStageClear(int clearedStage) {}
        default void onAllClear() {}
        default void onGameOver() {}
    }

    private final Random random;
    private final TetrominoType[][] board;
    private final Deque<TetrominoType> nextQueue;
    private EventListener eventListener;

    private Piece currentPiece;
    private TetrominoType holdPiece;
    private boolean holdUsedThisTurn;

    private GameState state;
    private int score;
    private int highScore;
    private boolean highScoreTrackingEnabled;
    private int linesCleared;
    private int stage;
    private int stageLinesCleared;
    private int lastStageClearBonus;
    private long stageClearTimerMs;
    private int combo;
    private String lastActionText;
    private long actionTextTimerMs;

    private long gravityAccumulatorMs;
    private long lockAccumulatorMs;
    private int lockResetCount;

    public TetrisEngine() {
        this(new Random());
    }

    public TetrisEngine(Random random) {
        this.random = random;
        this.board = new TetrominoType[TOTAL_HEIGHT][BOARD_WIDTH];
        this.nextQueue = new ArrayDeque<>();
        this.highScore = 0;
        this.highScoreTrackingEnabled = true;
        reset(1);
    }

    public void reset() {
        reset(1);
    }

    public void reset(int startStage) {
        int clampedStage = Math.max(1, Math.min(MAX_STAGE, startStage));
        nextQueue.clear();
        refillBag();
        refillBag();

        holdPiece = null;
        holdUsedThisTurn = false;
        score = 0;
        linesCleared = 0;
        stage = clampedStage;
        stageLinesCleared = 0;
        lastStageClearBonus = 0;
        stageClearTimerMs = 0L;
        combo = -1;
        lastActionText = "";
        actionTextTimerMs = 0L;
        gravityAccumulatorMs = 0L;
        lockAccumulatorMs = 0L;
        lockResetCount = 0;
        state = GameState.RUNNING;

        setupBoardForStage(stage);
        spawnNextPiece();
    }

    private void clearBoard() {
        for (int row = 0; row < TOTAL_HEIGHT; row++) {
            for (int col = 0; col < BOARD_WIDTH; col++) {
                board[row][col] = null;
            }
        }
    }

    /**
     * Prepares the board for the given stage. Stages 1-4 start clean;
     * Stage 5+ introduces deterministic obstacle rows (up to 8 rows) with fair gaps.
     */
    private void setupBoardForStage(int targetStage) {
        clearBoard();
        int obstacleRows = getObstacleRowCountForStage(targetStage);
        if (obstacleRows <= 0) {
            return;
        }

        Random stageRng = new Random(targetStage * 31337L + 17L);
        TetrominoType[] palette = TetrominoType.values();
        int prevGap = -1;

        for (int i = 0; i < obstacleRows; i++) {
            int row = TOTAL_HEIGHT - 1 - i;
            int gap1 = stageRng.nextInt(BOARD_WIDTH);
            if (gap1 == prevGap) {
                gap1 = (gap1 + 2) % BOARD_WIDTH;
            }
            prevGap = gap1;

            // Earlier obstacle stages get 2-3 gaps per row for approachable clearing
            int gap2 = (targetStage < 50) ? (gap1 + 1 + stageRng.nextInt(BOARD_WIDTH - 1)) % BOARD_WIDTH : -1;
            int gap3 = (targetStage < 20) ? (gap2 + 1 + stageRng.nextInt(BOARD_WIDTH - 2)) % BOARD_WIDTH : -1;

            for (int col = 0; col < BOARD_WIDTH; col++) {
                if (col == gap1 || col == gap2 || col == gap3) {
                    board[row][col] = null;
                } else {
                    board[row][col] = palette[(targetStage + row + col) % palette.length];
                }
            }
        }
    }

    public static int getObstacleRowCountForStage(int targetStage) {
        if (targetStage <= 4) {
            return 0;
        }
        return Math.min(8, (targetStage - 1) / 4);
    }

    public void advanceFromStageClear() {
        if (state != GameState.STAGE_CLEAR) {
            return;
        }
        stage++;
        stageLinesCleared = 0;
        stageClearTimerMs = 0L;
        combo = -1;
        holdUsedThisTurn = false;
        gravityAccumulatorMs = 0L;
        lockAccumulatorMs = 0L;
        lockResetCount = 0;
        state = GameState.RUNNING;
        setupBoardForStage(stage);
        spawnNextPiece();
    }

    private void refillBag() {
        List<TetrominoType> bag = new ArrayList<>();
        Collections.addAll(bag, TetrominoType.values());
        Collections.shuffle(bag, random);
        nextQueue.addAll(bag);
    }

    private void ensureNextQueue() {
        while (nextQueue.size() < NEXT_PREVIEW_COUNT + 7) {
            refillBag();
        }
    }

    private void spawnNextPiece() {
        ensureNextQueue();
        TetrominoType nextType = nextQueue.poll();
        spawnPiece(nextType);
    }

    private void spawnPiece(TetrominoType type) {
        int spawnX = 3;
        int spawnY = (type == TetrominoType.I) ? 0 : 1;
        Piece candidate = new Piece(type, spawnX, spawnY, 0);

        gravityAccumulatorMs = 0L;
        lockAccumulatorMs = 0L;
        lockResetCount = 0;

        if (!isValidPosition(candidate)) {
            // Try one row higher inside hidden spawn zone before declaring game over
            candidate.setPosition(spawnX, Math.max(0, spawnY - 1));
            if (!isValidPosition(candidate)) {
                currentPiece = candidate;
                state = GameState.GAME_OVER;
                if (eventListener != null) {
                    eventListener.onGameOver();
                }
                return;
            }
        }
        currentPiece = candidate;
    }

    public void togglePause() {
        if (state == GameState.RUNNING) {
            state = GameState.PAUSED;
        } else if (state == GameState.PAUSED) {
            state = GameState.RUNNING;
        }
    }

    /**
     * Advances game timers (gravity, lock delay, stage transition, floating message) by elapsedMs.
     */
    public void tick(long elapsedMs) {
        if (state == GameState.STAGE_CLEAR) {
            stageClearTimerMs -= elapsedMs;
            if (stageClearTimerMs <= 0L) {
                advanceFromStageClear();
            }
            return;
        }
        if (state != GameState.RUNNING || currentPiece == null) {
            return;
        }

        if (actionTextTimerMs > 0) {
            actionTextTimerMs = Math.max(0L, actionTextTimerMs - elapsedMs);
            if (actionTextTimerMs == 0) {
                lastActionText = "";
            }
        }

        boolean grounded = !canMove(0, 1);
        if (grounded) {
            lockAccumulatorMs += elapsedMs;
            if (lockAccumulatorMs >= LOCK_DELAY_MS) {
                lockCurrentPiece();
            }
            return;
        }

        lockAccumulatorMs = 0L;
        gravityAccumulatorMs += elapsedMs;
        long dropInterval = getDropIntervalMs();
        while (gravityAccumulatorMs >= dropInterval) {
            gravityAccumulatorMs -= dropInterval;
            if (canMove(0, 1)) {
                currentPiece.setPosition(currentPiece.getX(), currentPiece.getY() + 1);
            } else {
                break;
            }
        }
    }

    public long getDropIntervalMs() {
        // Smooth 100-stage gravity curve: 800ms on Stage 1 down to ~65ms on Stage 100
        double ms = 55.0 + 745.0 * Math.pow(0.962, stage - 1);
        return Math.max(55L, Math.min(800L, Math.round(ms)));
    }

    public boolean moveLeft() {
        boolean moved = tryMove(-1, 0);
        if (moved && eventListener != null) {
            eventListener.onMove();
        }
        return moved;
    }

    public boolean moveRight() {
        boolean moved = tryMove(1, 0);
        if (moved && eventListener != null) {
            eventListener.onMove();
        }
        return moved;
    }

    public boolean softDrop() {
        if (state != GameState.RUNNING || currentPiece == null) {
            return false;
        }
        if (tryMove(0, 1)) {
            addScore(1);
            gravityAccumulatorMs = 0L;
            if (eventListener != null) {
                eventListener.onSoftDrop();
            }
            return true;
        }
        return false;
    }

    public int hardDrop() {
        if (state != GameState.RUNNING || currentPiece == null) {
            return 0;
        }
        int distance = 0;
        while (canMove(0, 1)) {
            currentPiece.setPosition(currentPiece.getX(), currentPiece.getY() + 1);
            distance++;
        }
        if (distance > 0) {
            addScore(distance * 2);
        }
        if (eventListener != null) {
            eventListener.onHardDrop();
        }
        lockCurrentPiece(true);
        return distance;
    }

    public boolean rotateClockwise() {
        boolean rotated = tryRotate(1);
        if (rotated && eventListener != null) {
            eventListener.onRotate();
        }
        return rotated;
    }

    public boolean rotateCounterClockwise() {
        boolean rotated = tryRotate(-1);
        if (rotated && eventListener != null) {
            eventListener.onRotate();
        }
        return rotated;
    }

    public boolean hold() {
        if (state != GameState.RUNNING || currentPiece == null || holdUsedThisTurn) {
            return false;
        }
        TetrominoType currentType = currentPiece.getType();
        holdUsedThisTurn = true;
        if (holdPiece == null) {
            holdPiece = currentType;
            spawnNextPiece();
        } else {
            TetrominoType swapped = holdPiece;
            holdPiece = currentType;
            spawnPiece(swapped);
        }
        if (eventListener != null) {
            eventListener.onHold();
        }
        return true;
    }

    private boolean tryMove(int dx, int dy) {
        if (state != GameState.RUNNING || currentPiece == null) {
            return false;
        }
        if (canMove(dx, dy)) {
            currentPiece.setPosition(currentPiece.getX() + dx, currentPiece.getY() + dy);
            if (dx != 0) {
                resetLockTimerIfEligible();
            }
            return true;
        }
        return false;
    }

    private boolean tryRotate(int direction) {
        if (state != GameState.RUNNING || currentPiece == null) {
            return false;
        }
        TetrominoType type = currentPiece.getType();
        if (type == TetrominoType.O) {
            return true;
        }

        int fromRot = currentPiece.getRotation();
        int toRot = Math.floorMod(fromRot + direction, 4);
        int[][] kicks = getKickTable(type, fromRot, toRot);

        for (int[] kick : kicks) {
            Piece candidate = new Piece(
                type,
                currentPiece.getX() + kick[0],
                currentPiece.getY() + kick[1],
                toRot
            );
            if (isValidPosition(candidate)) {
                currentPiece.setPosition(candidate.getX(), candidate.getY());
                currentPiece.setRotation(toRot);
                resetLockTimerIfEligible();
                return true;
            }
        }
        return false;
    }

    private void resetLockTimerIfEligible() {
        if (!canMove(0, 1) && lockResetCount < MAX_LOCK_RESETS) {
            lockAccumulatorMs = 0L;
            lockResetCount++;
        }
    }

    private int[][] getKickTable(TetrominoType type, int fromRot, int toRot) {
        int index;
        if (fromRot == 0 && toRot == 1) {
            index = 0;
        } else if (fromRot == 1 && toRot == 0) {
            index = 1;
        } else if (fromRot == 1 && toRot == 2) {
            index = 2;
        } else if (fromRot == 2 && toRot == 1) {
            index = 3;
        } else if (fromRot == 2 && toRot == 3) {
            index = 4;
        } else if (fromRot == 3 && toRot == 2) {
            index = 5;
        } else if (fromRot == 3 && toRot == 0) {
            index = 6;
        } else {
            index = 7;
        }
        return (type == TetrominoType.I) ? I_KICKS[index] : JLSTZ_KICKS[index];
    }

    private boolean canMove(int dx, int dy) {
        Piece candidate = new Piece(
            currentPiece.getType(),
            currentPiece.getX() + dx,
            currentPiece.getY() + dy,
            currentPiece.getRotation()
        );
        return isValidPosition(candidate);
    }

    private boolean isValidPosition(Piece piece) {
        for (int[] cell : piece.getCells()) {
            int col = cell[0];
            int row = cell[1];
            if (col < 0 || col >= BOARD_WIDTH || row < 0 || row >= TOTAL_HEIGHT) {
                return false;
            }
            if (board[row][col] != null) {
                return false;
            }
        }
        return true;
    }

    private void lockCurrentPiece() {
        lockCurrentPiece(false);
    }

    private void lockCurrentPiece(boolean fromHardDrop) {
        boolean allInHiddenZone = true;
        for (int[] cell : currentPiece.getCells()) {
            int col = cell[0];
            int row = cell[1];
            if (row >= 0 && row < TOTAL_HEIGHT && col >= 0 && col < BOARD_WIDTH) {
                board[row][col] = currentPiece.getType();
                if (row >= HIDDEN_ROWS) {
                    allInHiddenZone = false;
                }
            }
        }

        if (allInHiddenZone) {
            state = GameState.GAME_OVER;
            if (eventListener != null) {
                eventListener.onGameOver();
            }
            return;
        }

        int cleared = clearCompletedLines();
        if (cleared > 0) {
            combo++;
            int linePoints = calculateLineScore(cleared);
            int comboBonus = (combo > 0) ? (50 * combo * stage) : 0;
            addScore(linePoints + comboBonus);
            linesCleared += cleared;
            stageLinesCleared += cleared;
            setActionText(buildClearMessage(cleared, combo));

            if (stageLinesCleared >= LINES_PER_STAGE) {
                stageLinesCleared = LINES_PER_STAGE;
                holdUsedThisTurn = false;
                if (stage >= MAX_STAGE) {
                    lastStageClearBonus = stage * 1000;
                    addScore(lastStageClearBonus);
                    currentPiece = null;
                    state = GameState.ALL_CLEAR;
                    if (eventListener != null) {
                        eventListener.onAllClear();
                    }
                } else {
                    lastStageClearBonus = stage * 500;
                    addScore(lastStageClearBonus);
                    currentPiece = null;
                    stageClearTimerMs = STAGE_CLEAR_DELAY_MS;
                    state = GameState.STAGE_CLEAR;
                    if (eventListener != null) {
                        eventListener.onStageClear(stage);
                    }
                }
                return;
            }
            if (eventListener != null) {
                eventListener.onLineClear(cleared, combo);
            }
        } else {
            combo = -1;
            if (!fromHardDrop && eventListener != null) {
                eventListener.onPieceLock();
            }
        }

        holdUsedThisTurn = false;
        spawnNextPiece();
    }

    private int clearCompletedLines() {
        int cleared = 0;
        int targetRow = TOTAL_HEIGHT - 1;

        for (int row = TOTAL_HEIGHT - 1; row >= 0; row--) {
            if (isRowFull(row)) {
                cleared++;
            } else {
                if (targetRow != row) {
                    System.arraycopy(board[row], 0, board[targetRow], 0, BOARD_WIDTH);
                }
                targetRow--;
            }
        }

        for (int row = targetRow; row >= 0; row--) {
            for (int col = 0; col < BOARD_WIDTH; col++) {
                board[row][col] = null;
            }
        }

        return cleared;
    }

    private boolean isRowFull(int row) {
        for (int col = 0; col < BOARD_WIDTH; col++) {
            if (board[row][col] == null) {
                return false;
            }
        }
        return true;
    }

    private int calculateLineScore(int cleared) {
        switch (cleared) {
            case 1:
                return 100 * stage;
            case 2:
                return 300 * stage;
            case 3:
                return 500 * stage;
            case 4:
                return 800 * stage;
            default:
                return 0;
        }
    }

    private String buildClearMessage(int cleared, int currentCombo) {
        String base;
        switch (cleared) {
            case 1:
                base = "싱글";
                break;
            case 2:
                base = "더블";
                break;
            case 3:
                base = "트리플";
                break;
            case 4:
                base = "테트리스!";
                break;
            default:
                base = "";
                break;
        }
        if (currentCombo > 0) {
            return base + "  " + currentCombo + " 콤보!";
        }
        return base;
    }

    private void setActionText(String text) {
        this.lastActionText = text;
        this.actionTextTimerMs = 1400L;
    }

    private void addScore(int points) {
        score += points;
        if (highScoreTrackingEnabled && score > highScore) {
            highScore = score;
        }
    }

    /**
     * Computes a copy of the current piece dropped to its lowest valid landing position.
     */
    public Piece getGhostPiece() {
        if (currentPiece == null) {
            return null;
        }
        Piece ghost = currentPiece.copy();
        while (true) {
            Piece next = new Piece(ghost.getType(), ghost.getX(), ghost.getY() + 1, ghost.getRotation());
            if (isValidPosition(next)) {
                ghost = next;
            } else {
                break;
            }
        }
        return ghost;
    }

    public TetrominoType getCell(int row, int col) {
        return board[row][col];
    }

    /**
     * Package-private helper for unit tests to set up deterministic board states.
     */
    void setCellForTest(int row, int col, TetrominoType type) {
        board[row][col] = type;
    }

    void setCurrentPieceForTest(Piece piece) {
        this.currentPiece = piece;
    }

    public Piece getCurrentPiece() {
        return currentPiece;
    }

    public TetrominoType getHoldPiece() {
        return holdPiece;
    }

    public boolean isHoldUsedThisTurn() {
        return holdUsedThisTurn;
    }

    public List<TetrominoType> getNextPieces() {
        List<TetrominoType> preview = new ArrayList<>(NEXT_PREVIEW_COUNT);
        int count = 0;
        for (TetrominoType type : nextQueue) {
            if (count >= NEXT_PREVIEW_COUNT) {
                break;
            }
            preview.add(type);
            count++;
        }
        return preview;
    }

    public GameState getState() {
        return state;
    }

    public int getScore() {
        return score;
    }

    public int getHighScore() {
        return highScore;
    }

    public void setHighScore(int highScore) {
        if (highScore > this.highScore) {
            this.highScore = highScore;
        }
    }

    public void setHighScoreTrackingEnabled(boolean enabled) {
        this.highScoreTrackingEnabled = enabled;
    }

    public void setEventListener(EventListener eventListener) {
        this.eventListener = eventListener;
    }

    public int getLinesCleared() {
        return linesCleared;
    }

    public int getStage() {
        return stage;
    }

    public int getStageLinesCleared() {
        return stageLinesCleared;
    }

    public int getStageLinesRemaining() {
        return Math.max(0, LINES_PER_STAGE - stageLinesCleared);
    }

    public int getLastStageClearBonus() {
        return lastStageClearBonus;
    }

    public int getLevel() {
        return stage;
    }

    void setStageLinesForTest(int stageLines) {
        this.stageLinesCleared = Math.max(0, stageLines);
    }

    public int getCombo() {
        return Math.max(0, combo);
    }

    public String getLastActionText() {
        return lastActionText;
    }
}

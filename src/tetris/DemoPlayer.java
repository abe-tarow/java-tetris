package tetris;

/**
 * Heuristic AI controller that plays Tetris automatically during the startup demo (attract mode).
 * Evaluates all reachable landing placements (rotation + x) using aggregate height,
 * completed lines, holes, and surface bumpiness, then animates step-by-step inputs.
 */
public class DemoPlayer {
    private static final long MOVE_STEP_MS = 75L;
    private static final long DROP_STEP_MS = 32L;
    private static final int MAX_STEPS_PER_PIECE = 48;

    private Piece plannedForPiece;
    private int targetRotation;
    private int targetX;
    private long stepAccumulatorMs;
    private int stepsTakenOnPiece;

    public void reset() {
        plannedForPiece = null;
        stepAccumulatorMs = 0L;
        stepsTakenOnPiece = 0;
    }

    /**
     * Advances the demo AI by elapsedMs and sends at most one visible input per step
     * so the player can watch the blocks rotate, slide, and drop naturally.
     */
    public void update(TetrisEngine engine, long elapsedMs) {
        if (engine.getState() == TetrisEngine.GameState.GAME_OVER
                || engine.getState() == TetrisEngine.GameState.ALL_CLEAR) {
            engine.reset(1);
            reset();
            return;
        }
        if (engine.getState() != TetrisEngine.GameState.RUNNING) {
            return;
        }

        Piece current = engine.getCurrentPiece();
        if (current == null) {
            return;
        }

        if (current != plannedForPiece) {
            planBestPlacement(engine, current);
            plannedForPiece = current;
            stepAccumulatorMs = 0L;
            stepsTakenOnPiece = 0;
        }

        boolean aligned = (current.getRotation() == targetRotation && current.getX() == targetX);
        long interval = aligned ? DROP_STEP_MS : MOVE_STEP_MS;
        stepAccumulatorMs += elapsedMs;
        if (stepAccumulatorMs < interval) {
            return;
        }
        stepAccumulatorMs = 0L;
        stepsTakenOnPiece++;

        if (stepsTakenOnPiece > MAX_STEPS_PER_PIECE) {
            engine.hardDrop();
            return;
        }

        if (current.getRotation() != targetRotation) {
            int cwSteps = Math.floorMod(targetRotation - current.getRotation(), 4);
            boolean rotated = (cwSteps == 3) ? engine.rotateCounterClockwise() : engine.rotateClockwise();
            if (!rotated) {
                engine.hardDrop();
            }
            return;
        }

        if (current.getX() < targetX) {
            if (!engine.moveRight()) {
                engine.hardDrop();
            }
            return;
        }

        if (current.getX() > targetX) {
            if (!engine.moveLeft()) {
                engine.hardDrop();
            }
            return;
        }

        // Aligned with target column and rotation: smoothly soft-drop, then lock once grounded
        if (!engine.softDrop()) {
            engine.hardDrop();
        }
    }

    private void planBestPlacement(TetrisEngine engine, Piece current) {
        TetrominoType type = current.getType();
        int rotationCount = (type == TetrominoType.O) ? 1 : 4;

        boolean[][] baseGrid = snapshotBoard(engine);
        double bestScore = Double.NEGATIVE_INFINITY;
        int bestRot = current.getRotation();
        int bestX = current.getX();

        for (int rot = 0; rot < rotationCount; rot++) {
            int[][] shape = type.getShape(rot);
            int minColOffset = Integer.MAX_VALUE;
            int maxColOffset = Integer.MIN_VALUE;
            for (int[] cell : shape) {
                minColOffset = Math.min(minColOffset, cell[0]);
                maxColOffset = Math.max(maxColOffset, cell[0]);
            }

            int minX = -minColOffset;
            int maxX = TetrisEngine.BOARD_WIDTH - 1 - maxColOffset;

            for (int x = minX; x <= maxX; x++) {
                int landingY = findLandingY(baseGrid, shape, x, current.getY());
                if (landingY < 0) {
                    continue;
                }
                double score = evaluatePlacement(baseGrid, shape, x, landingY);
                if (score > bestScore) {
                    bestScore = score;
                    bestRot = rot;
                    bestX = x;
                }
            }
        }

        this.targetRotation = bestRot;
        this.targetX = bestX;
    }

    private boolean[][] snapshotBoard(TetrisEngine engine) {
        boolean[][] grid = new boolean[TetrisEngine.TOTAL_HEIGHT][TetrisEngine.BOARD_WIDTH];
        for (int row = 0; row < TetrisEngine.TOTAL_HEIGHT; row++) {
            for (int col = 0; col < TetrisEngine.BOARD_WIDTH; col++) {
                grid[row][col] = engine.getCell(row, col) != null;
            }
        }
        return grid;
    }

    private int findLandingY(boolean[][] grid, int[][] shape, int x, int startY) {
        int y = Math.max(0, startY);
        if (!isValid(grid, shape, x, y)) {
            return -1;
        }
        while (isValid(grid, shape, x, y + 1)) {
            y++;
        }
        return y;
    }

    private boolean isValid(boolean[][] grid, int[][] shape, int x, int y) {
        for (int[] cell : shape) {
            int col = x + cell[0];
            int row = y + cell[1];
            if (col < 0 || col >= TetrisEngine.BOARD_WIDTH || row < 0 || row >= TetrisEngine.TOTAL_HEIGHT) {
                return false;
            }
            if (grid[row][col]) {
                return false;
            }
        }
        return true;
    }

    private double evaluatePlacement(boolean[][] baseGrid, int[][] shape, int x, int y) {
        boolean[][] sim = new boolean[TetrisEngine.TOTAL_HEIGHT][TetrisEngine.BOARD_WIDTH];
        for (int row = 0; row < TetrisEngine.TOTAL_HEIGHT; row++) {
            System.arraycopy(baseGrid[row], 0, sim[row], 0, TetrisEngine.BOARD_WIDTH);
        }

        for (int[] cell : shape) {
            int col = x + cell[0];
            int row = y + cell[1];
            if (row >= 0 && row < TetrisEngine.TOTAL_HEIGHT && col >= 0 && col < TetrisEngine.BOARD_WIDTH) {
                sim[row][col] = true;
            }
        }

        // Clear full rows in simulation
        int linesCleared = 0;
        int writeRow = TetrisEngine.TOTAL_HEIGHT - 1;
        for (int row = TetrisEngine.TOTAL_HEIGHT - 1; row >= 0; row--) {
            boolean full = true;
            for (int col = 0; col < TetrisEngine.BOARD_WIDTH; col++) {
                if (!sim[row][col]) {
                    full = false;
                    break;
                }
            }
            if (full) {
                linesCleared++;
            } else {
                if (writeRow != row) {
                    System.arraycopy(sim[row], 0, sim[writeRow], 0, TetrisEngine.BOARD_WIDTH);
                }
                writeRow--;
            }
        }
        for (int row = writeRow; row >= 0; row--) {
            for (int col = 0; col < TetrisEngine.BOARD_WIDTH; col++) {
                sim[row][col] = false;
            }
        }

        // Compute board quality metrics
        int[] heights = new int[TetrisEngine.BOARD_WIDTH];
        int aggregateHeight = 0;
        int maxHeight = 0;
        int holes = 0;

        for (int col = 0; col < TetrisEngine.BOARD_WIDTH; col++) {
            boolean blockSeen = false;
            for (int row = 0; row < TetrisEngine.TOTAL_HEIGHT; row++) {
                if (sim[row][col]) {
                    if (!blockSeen) {
                        int height = TetrisEngine.TOTAL_HEIGHT - row;
                        heights[col] = height;
                        aggregateHeight += height;
                        if (height > maxHeight) {
                            maxHeight = height;
                        }
                        blockSeen = true;
                    }
                } else if (blockSeen) {
                    holes++;
                }
            }
        }

        int bumpiness = 0;
        for (int col = 0; col < TetrisEngine.BOARD_WIDTH - 1; col++) {
            bumpiness += Math.abs(heights[col] - heights[col + 1]);
        }

        // Weighted heuristic favoring low stacks, line clears, zero holes, and flat surfaces
        double lineBonus = (linesCleared == 4) ? 4.5 : (linesCleared * 0.85);
        return (-0.51 * aggregateHeight)
            + lineBonus
            + (-0.72 * holes)
            + (-0.22 * bumpiness)
            + (-0.15 * maxHeight);
    }
}

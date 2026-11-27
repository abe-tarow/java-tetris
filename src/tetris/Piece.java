package tetris;

/**
 * Immutable-friendly representation of an active falling tetromino on the board.
 */
public class Piece {
    private final TetrominoType type;
    private int x;
    private int y;
    private int rotation;

    public Piece(TetrominoType type, int x, int y, int rotation) {
        this.type = type;
        this.x = x;
        this.y = y;
        this.rotation = Math.floorMod(rotation, 4);
    }

    public TetrominoType getType() {
        return type;
    }

    public int getX() {
        return x;
    }

    public int getY() {
        return y;
    }

    public int getRotation() {
        return rotation;
    }

    public void setPosition(int x, int y) {
        this.x = x;
        this.y = y;
    }

    public void setRotation(int rotation) {
        this.rotation = Math.floorMod(rotation, 4);
    }

    public Piece copy() {
        return new Piece(type, x, y, rotation);
    }

    /**
     * Returns the 4 absolute board coordinates {col, row} of this piece.
     */
    public int[][] getCells() {
        int[][] shape = type.getShape(rotation);
        int[][] cells = new int[4][2];
        for (int i = 0; i < 4; i++) {
            cells[i][0] = x + shape[i][0];
            cells[i][1] = y + shape[i][1];
        }
        return cells;
    }
}

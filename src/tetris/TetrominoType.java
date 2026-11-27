package tetris;

import java.awt.Color;

/**
 * Standard 7 tetrominoes with SRS rotation states and display colors.
 * Coordinates are (colOffset, rowOffset) where +row goes downward.
 */
public enum TetrominoType {
    I(new Color(0x06B6D4), new int[][][] {
        { { 0, 1 }, { 1, 1 }, { 2, 1 }, { 3, 1 } },
        { { 2, 0 }, { 2, 1 }, { 2, 2 }, { 2, 3 } },
        { { 0, 2 }, { 1, 2 }, { 2, 2 }, { 3, 2 } },
        { { 1, 0 }, { 1, 1 }, { 1, 2 }, { 1, 3 } }
    }),
    O(new Color(0xFACC15), new int[][][] {
        { { 1, 0 }, { 2, 0 }, { 1, 1 }, { 2, 1 } },
        { { 1, 0 }, { 2, 0 }, { 1, 1 }, { 2, 1 } },
        { { 1, 0 }, { 2, 0 }, { 1, 1 }, { 2, 1 } },
        { { 1, 0 }, { 2, 0 }, { 1, 1 }, { 2, 1 } }
    }),
    T(new Color(0xA855F7), new int[][][] {
        { { 1, 0 }, { 0, 1 }, { 1, 1 }, { 2, 1 } },
        { { 1, 0 }, { 1, 1 }, { 2, 1 }, { 1, 2 } },
        { { 0, 1 }, { 1, 1 }, { 2, 1 }, { 1, 2 } },
        { { 1, 0 }, { 0, 1 }, { 1, 1 }, { 1, 2 } }
    }),
    S(new Color(0x22C55E), new int[][][] {
        { { 1, 0 }, { 2, 0 }, { 0, 1 }, { 1, 1 } },
        { { 1, 0 }, { 1, 1 }, { 2, 1 }, { 2, 2 } },
        { { 1, 1 }, { 2, 1 }, { 0, 2 }, { 1, 2 } },
        { { 0, 0 }, { 0, 1 }, { 1, 1 }, { 1, 2 } }
    }),
    Z(new Color(0xEF4444), new int[][][] {
        { { 0, 0 }, { 1, 0 }, { 1, 1 }, { 2, 1 } },
        { { 2, 0 }, { 1, 1 }, { 2, 1 }, { 1, 2 } },
        { { 0, 1 }, { 1, 1 }, { 1, 2 }, { 2, 2 } },
        { { 1, 0 }, { 0, 1 }, { 1, 1 }, { 0, 2 } }
    }),
    J(new Color(0x3B82F6), new int[][][] {
        { { 0, 0 }, { 0, 1 }, { 1, 1 }, { 2, 1 } },
        { { 1, 0 }, { 2, 0 }, { 1, 1 }, { 1, 2 } },
        { { 0, 1 }, { 1, 1 }, { 2, 1 }, { 2, 2 } },
        { { 1, 0 }, { 1, 1 }, { 0, 2 }, { 1, 2 } }
    }),
    L(new Color(0xF97316), new int[][][] {
        { { 2, 0 }, { 0, 1 }, { 1, 1 }, { 2, 1 } },
        { { 1, 0 }, { 1, 1 }, { 1, 2 }, { 2, 2 } },
        { { 0, 1 }, { 1, 1 }, { 2, 1 }, { 0, 2 } },
        { { 0, 0 }, { 1, 0 }, { 1, 1 }, { 1, 2 } }
    });

    private final Color color;
    private final int[][][] rotations;

    TetrominoType(Color color, int[][][] rotations) {
        this.color = color;
        this.rotations = rotations;
    }

    public Color getColor() {
        return color;
    }

    public int[][] getShape(int rotation) {
        int normalized = Math.floorMod(rotation, 4);
        return rotations[normalized];
    }
}

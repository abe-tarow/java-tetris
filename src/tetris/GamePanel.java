package tetris;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Collections;
import java.util.List;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/**
 * Swing rendering and input panel for Tetris.
 */
public class GamePanel extends JPanel {
    private static final int CELL_SIZE = 32;
    private static final int SIDE_PANEL_WIDTH = 175;
    private static final int PADDING = 20;
    private static final int BOARD_PIXEL_WIDTH = TetrisEngine.BOARD_WIDTH * CELL_SIZE;
    private static final int BOARD_PIXEL_HEIGHT = TetrisEngine.VISIBLE_HEIGHT * CELL_SIZE;
    private static final int PANEL_WIDTH = SIDE_PANEL_WIDTH * 2 + BOARD_PIXEL_WIDTH + PADDING * 4;
    private static final int PANEL_HEIGHT = BOARD_PIXEL_HEIGHT + PADDING * 2;

    private static final Color BG_TOP = new Color(0x0B1120);
    private static final Color BG_BOTTOM = new Color(0x111827);
    private static final Color CARD_BG = new Color(0x1E293B);
    private static final Color CARD_BORDER = new Color(0x334155);
    private static final Color BOARD_BG = new Color(0x090E1A);
    private static final Color GRID_LINE = new Color(0x1E293B);
    private static final Color TEXT_PRIMARY = new Color(0xF8FAFC);
    private static final Color TEXT_MUTED = new Color(0x94A3B8);
    private static final Color ACCENT_COLOR = new Color(0x38BDF8);

    private static final Font TITLE_FONT = new Font("Malgun Gothic", Font.BOLD, 13);
    private static final Font VALUE_FONT = new Font("Monospaced", Font.BOLD, 22);
    private static final Font CONTROLS_FONT = new Font("Malgun Gothic", Font.PLAIN, 12);
    private static final Font BANNER_FONT = new Font("Malgun Gothic", Font.BOLD, 25);
    private static final Font SUB_BANNER_FONT = new Font("Malgun Gothic", Font.PLAIN, 13);
    private static final Font ACTION_FONT = new Font("Malgun Gothic", Font.BOLD, 17);
    private static final Font RANK_FONT = new Font("Malgun Gothic", Font.BOLD, 12);

    private final TetrisEngine engine;
    private final ScoreRepository scoreRepository;
    private final DemoPlayer demoPlayer;
    private final SoundEffects soundEffects;
    private final Timer gameTimer;
    private long lastTickNanos;
    private long demoAnimElapsedMs;
    private boolean demoMode;
    private int selectedStartStage;
    private TetrisEngine.GameState previousState;
    private List<ScoreEntry> topScores;
    private String lastPlayerName;
    private boolean scoreRegisteredThisGame;
    private boolean scorePromptedThisGame;

    public GamePanel() {
        this.engine = new TetrisEngine();
        this.scoreRepository = initScoreRepository();
        this.demoPlayer = new DemoPlayer();
        this.soundEffects = new SoundEffects();
        this.demoMode = true;
        this.selectedStartStage = 1;
        this.demoAnimElapsedMs = 0L;
        this.topScores = Collections.emptyList();
        this.lastPlayerName = "플레이어";
        this.scoreRegisteredThisGame = false;
        this.scorePromptedThisGame = false;
        this.previousState = engine.getState();

        this.engine.setHighScoreTrackingEnabled(false);
        this.engine.setEventListener(createSoundEventListener());
        refreshLeaderboardCache();

        setPreferredSize(new Dimension(PANEL_WIDTH, PANEL_HEIGHT));
        setBackground(BG_TOP);
        setFocusable(true);

        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                handleKeyPressed(e.getKeyCode());
            }
        });

        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (demoMode) {
                    startNewGameFromDemo();
                } else {
                    requestFocusInWindow();
                }
            }
        });

        this.lastTickNanos = System.nanoTime();
        this.gameTimer = new Timer(16, e -> onFrameTick());
        this.gameTimer.start();
    }

    private ScoreRepository initScoreRepository() {
        try {
            return new ScoreRepository();
        } catch (RuntimeException e) {
            System.err.println("Embedded DB unavailable: " + e.getMessage());
            return null;
        }
    }

    private void refreshLeaderboardCache() {
        if (scoreRepository == null) {
            return;
        }
        try {
            topScores = scoreRepository.getTopScores(5);
            engine.setHighScore(scoreRepository.getHighScore());
        } catch (RuntimeException e) {
            System.err.println("Failed to refresh leaderboard: " + e.getMessage());
        }
    }

    private void onFrameTick() {
        long now = System.nanoTime();
        long elapsedMs = (now - lastTickNanos) / 1_000_000L;
        lastTickNanos = now;

        // Clamp large pauses (e.g., dragging the window) so pieces do not teleport
        if (elapsedMs > 100L) {
            elapsedMs = 100L;
        }
        if (demoMode) {
            demoAnimElapsedMs += elapsedMs;
            demoPlayer.update(engine, elapsedMs);
            engine.tick(elapsedMs);
        } else {
            engine.tick(elapsedMs);
            checkGameOverTransition();
        }
        repaint();
    }

    private TetrisEngine.EventListener createSoundEventListener() {
        return new TetrisEngine.EventListener() {
            @Override
            public void onMove() {
                if (!demoMode) {
                    soundEffects.play(SoundEffects.SoundType.MOVE);
                }
            }

            @Override
            public void onRotate() {
                if (!demoMode) {
                    soundEffects.play(SoundEffects.SoundType.ROTATE);
                }
            }

            @Override
            public void onSoftDrop() {
                if (!demoMode) {
                    soundEffects.play(SoundEffects.SoundType.SOFT_DROP);
                }
            }

            @Override
            public void onHardDrop() {
                if (!demoMode) {
                    soundEffects.play(SoundEffects.SoundType.HARD_DROP);
                }
            }

            @Override
            public void onHold() {
                if (!demoMode) {
                    soundEffects.play(SoundEffects.SoundType.HOLD);
                }
            }

            @Override
            public void onPieceLock() {
                if (!demoMode) {
                    soundEffects.play(SoundEffects.SoundType.LOCK);
                }
            }

            @Override
            public void onLineClear(int linesCleared, int combo) {
                if (!demoMode) {
                    soundEffects.play(linesCleared >= 4
                        ? SoundEffects.SoundType.TETRIS
                        : SoundEffects.SoundType.LINE_CLEAR);
                }
            }

            @Override
            public void onStageClear(int clearedStage) {
                if (!demoMode) {
                    soundEffects.play(SoundEffects.SoundType.STAGE_CLEAR);
                }
            }

            @Override
            public void onAllClear() {
                if (!demoMode) {
                    soundEffects.play(SoundEffects.SoundType.ALL_CLEAR);
                }
            }

            @Override
            public void onGameOver() {
                if (!demoMode) {
                    soundEffects.play(SoundEffects.SoundType.GAME_OVER);
                }
            }
        };
    }

    private void startNewGameFromDemo() {
        demoMode = false;
        demoPlayer.reset();
        engine.setHighScoreTrackingEnabled(true);
        refreshLeaderboardCache();
        restartGame();
        soundEffects.play(SoundEffects.SoundType.START);
        requestFocusInWindow();
    }

    private boolean isRunEnded(TetrisEngine.GameState state) {
        return state == TetrisEngine.GameState.GAME_OVER || state == TetrisEngine.GameState.ALL_CLEAR;
    }

    private void checkGameOverTransition() {
        TetrisEngine.GameState current = engine.getState();
        if (isRunEnded(current) && !isRunEnded(previousState)) {
            previousState = current;
            refreshLeaderboardCache();
            if (scoreRepository != null && engine.getScore() > 0 && !scorePromptedThisGame) {
                scorePromptedThisGame = true;
                SwingUtilities.invokeLater(this::promptScoreRegistration);
            }
        } else {
            previousState = current;
        }
    }

    private void promptScoreRegistration() {
        if (scoreRepository == null || scoreRegisteredThisGame || engine.getScore() <= 0) {
            return;
        }
        ScoreEntry saved = ScoreDialog.showRegisterDialog(
            this,
            scoreRepository,
            engine.getScore(),
            engine.getLevel(),
            engine.getLinesCleared(),
            lastPlayerName
        );
        if (saved != null) {
            lastPlayerName = saved.playerName();
            scoreRegisteredThisGame = true;
            refreshLeaderboardCache();
            repaint();
            ScoreDialog.showLeaderboardDialog(this, scoreRepository, saved.id());
        }
        lastTickNanos = System.nanoTime();
        requestFocusInWindow();
        repaint();
    }

    private void openLeaderboard() {
        if (scoreRepository == null) {
            return;
        }
        boolean autoPaused = (engine.getState() == TetrisEngine.GameState.RUNNING);
        if (autoPaused) {
            engine.togglePause();
            repaint();
        }
        refreshLeaderboardCache();
        ScoreDialog.showLeaderboardDialog(this, scoreRepository, null);
        if (autoPaused && engine.getState() == TetrisEngine.GameState.PAUSED) {
            engine.togglePause();
        }
        lastTickNanos = System.nanoTime();
        requestFocusInWindow();
        repaint();
    }

    private void restartGame() {
        engine.reset(selectedStartStage);
        scoreRegisteredThisGame = false;
        scorePromptedThisGame = false;
        previousState = engine.getState();
        lastTickNanos = System.nanoTime();
        repaint();
    }

    private void adjustStartStage(int delta) {
        int next = selectedStartStage + delta;
        if (next < 1) {
            next = (delta == -1) ? TetrisEngine.MAX_STAGE : 1;
        } else if (next > TetrisEngine.MAX_STAGE) {
            next = (delta == 1) ? 1 : TetrisEngine.MAX_STAGE;
        }
        selectedStartStage = next;
        soundEffects.play(SoundEffects.SoundType.MOVE);
        repaint();
    }

    private void handleKeyPressed(int keyCode) {
        if (keyCode == KeyEvent.VK_M) {
            soundEffects.toggleMute();
            repaint();
            return;
        }

        if (demoMode) {
            if (keyCode == KeyEvent.VK_L) {
                openLeaderboard();
            } else if (keyCode == KeyEvent.VK_LEFT || keyCode == KeyEvent.VK_A) {
                adjustStartStage(-1);
            } else if (keyCode == KeyEvent.VK_RIGHT || keyCode == KeyEvent.VK_D) {
                adjustStartStage(1);
            } else if (keyCode == KeyEvent.VK_UP || keyCode == KeyEvent.VK_W) {
                adjustStartStage(10);
            } else if (keyCode == KeyEvent.VK_DOWN || keyCode == KeyEvent.VK_S) {
                adjustStartStage(-10);
            } else if (keyCode == KeyEvent.VK_ENTER
                    || keyCode == KeyEvent.VK_SPACE
                    || keyCode == KeyEvent.VK_R) {
                startNewGameFromDemo();
            }
            return;
        }

        TetrisEngine.GameState state = engine.getState();

        if (keyCode == KeyEvent.VK_R) {
            restartGame();
            return;
        }

        if (keyCode == KeyEvent.VK_L) {
            openLeaderboard();
            return;
        }

        if (state == TetrisEngine.GameState.STAGE_CLEAR) {
            if (keyCode == KeyEvent.VK_ENTER || keyCode == KeyEvent.VK_SPACE) {
                engine.advanceFromStageClear();
                repaint();
            }
            return;
        }

        if (isRunEnded(state)) {
            if ((keyCode == KeyEvent.VK_N || keyCode == KeyEvent.VK_S)
                    && !scoreRegisteredThisGame && engine.getScore() > 0) {
                promptScoreRegistration();
            } else if (keyCode == KeyEvent.VK_ENTER || keyCode == KeyEvent.VK_SPACE) {
                restartGame();
            }
            return;
        }

        if (keyCode == KeyEvent.VK_P || keyCode == KeyEvent.VK_ESCAPE) {
            engine.togglePause();
            repaint();
            return;
        }

        if (state != TetrisEngine.GameState.RUNNING) {
            return;
        }

        switch (keyCode) {
            case KeyEvent.VK_LEFT:
            case KeyEvent.VK_A:
                engine.moveLeft();
                break;
            case KeyEvent.VK_RIGHT:
            case KeyEvent.VK_D:
                engine.moveRight();
                break;
            case KeyEvent.VK_DOWN:
            case KeyEvent.VK_S:
                engine.softDrop();
                break;
            case KeyEvent.VK_UP:
            case KeyEvent.VK_X:
            case KeyEvent.VK_W:
                engine.rotateClockwise();
                break;
            case KeyEvent.VK_Z:
                engine.rotateCounterClockwise();
                break;
            case KeyEvent.VK_SPACE:
                engine.hardDrop();
                break;
            case KeyEvent.VK_C:
            case KeyEvent.VK_SHIFT:
                engine.hold();
                break;
            default:
                return;
        }
        checkGameOverTransition();
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        // Dynamic background gradient per stage theme
        StageTheme theme = StageTheme.forStage(engine.getStage());
        g2.setPaint(new GradientPaint(0, 0, theme.getBgTop(), 0, getHeight(), theme.getBgBottom()));
        g2.fillRect(0, 0, getWidth(), getHeight());

        int leftX = PADDING;
        int boardX = leftX + SIDE_PANEL_WIDTH + PADDING;
        int rightX = boardX + BOARD_PIXEL_WIDTH + PADDING;
        int topY = PADDING;

        drawLeftSidebar(g2, leftX, topY);
        drawBoard(g2, boardX, topY);
        drawRightSidebar(g2, rightX, topY);

        if (demoMode) {
            drawDemoOverlay(g2, boardX, topY);
        } else if (engine.getState() == TetrisEngine.GameState.PAUSED) {
            drawOverlay(g2, boardX, topY, "일시정지", "P 또는 ESC 키로 계속하기");
        } else if (engine.getState() == TetrisEngine.GameState.STAGE_CLEAR) {
            drawStageClearOverlay(g2, boardX, topY);
        } else if (engine.getState() == TetrisEngine.GameState.ALL_CLEAR) {
            drawEndOverlay(g2, boardX, topY, "100 스테이지 클리어!", new Color(0xFACC15));
        } else if (engine.getState() == TetrisEngine.GameState.GAME_OVER) {
            drawEndOverlay(g2, boardX, topY, "게임 오버", TEXT_PRIMARY);
        }

        g2.dispose();
    }

    private void drawLeftSidebar(Graphics2D g2, int x, int y) {
        // Hold box
        int holdHeight = 128;
        drawCard(g2, x, y, SIDE_PANEL_WIDTH, holdHeight, "보관");
        TetrominoType hold = engine.getHoldPiece();
        if (hold != null) {
            Color color = engine.isHoldUsedThisTurn() ? new Color(0x64748B) : hold.getColor();
            drawMiniPiece(g2, hold, color, x, y + 36, SIDE_PANEL_WIDTH, holdHeight - 42);
        }

        // Controls card
        int controlsY = y + holdHeight + 16;
        int controlsHeight = BOARD_PIXEL_HEIGHT - holdHeight - 16;
        drawCard(g2, x, controlsY, SIDE_PANEL_WIDTH, controlsHeight, "조작법");

        String[][] bindings = {
            { "\u2190 / \u2192", "좌우 이동" },
            { "\u2191 / X", "시계 회전" },
            { "Z", "반시계 회전" },
            { "\u2193", "소프트 드롭" },
            { "Space", "하드 드롭" },
            { "C / Shift", "블록 보관" },
            { "L", "랭킹 보기" },
            { "M", soundEffects.isMuted() ? "소리 끔" : "소리 켬" },
            { "P / Esc", "일시정지" },
            { "R", "재시작" }
        };

        g2.setFont(CONTROLS_FONT);
        int lineY = controlsY + 46;
        for (String[] row : bindings) {
            g2.setColor(ACCENT_COLOR);
            g2.drawString(row[0], x + 14, lineY);
            g2.setColor("M".equals(row[0]) && soundEffects.isMuted() ? new Color(0xF87171) : TEXT_MUTED);
            FontMetrics fm = g2.getFontMetrics();
            int valWidth = fm.stringWidth(row[1]);
            g2.drawString(row[1], x + SIDE_PANEL_WIDTH - 14 - valWidth, lineY);
            lineY += 23;
        }

        // Divider and scoring reference
        int dividerY = controlsY + 278;
        g2.setColor(CARD_BORDER);
        g2.setStroke(new BasicStroke(1f));
        g2.drawLine(x + 14, dividerY, x + SIDE_PANEL_WIDTH - 14, dividerY);

        g2.setFont(TITLE_FONT);
        g2.setColor(TEXT_MUTED);
        g2.drawString("점수표", x + 14, dividerY + 28);

        String[][] scoring = {
            { "싱글", "100 \u00d7 단계" },
            { "더블", "300 \u00d7 단계" },
            { "트리플", "500 \u00d7 단계" },
            { "테트리스", "800 \u00d7 단계" },
            { "클리어", "+500 \u00d7 단계" }
        };
        g2.setFont(CONTROLS_FONT);
        int scoreY = dividerY + 56;
        for (String[] row : scoring) {
            g2.setColor(TEXT_PRIMARY);
            g2.drawString(row[0], x + 14, scoreY);
            g2.setColor(TEXT_MUTED);
            FontMetrics fm = g2.getFontMetrics();
            int valWidth = fm.stringWidth(row[1]);
            g2.drawString(row[1], x + SIDE_PANEL_WIDTH - 14 - valWidth, scoreY);
            scoreY += 26;
        }
    }

    private void drawRightSidebar(Graphics2D g2, int x, int y) {
        // Next queue card
        int nextHeight = 252;
        drawCard(g2, x, y, SIDE_PANEL_WIDTH, nextHeight, "다음 블록");
        List<TetrominoType> nextPieces = engine.getNextPieces();
        int slotHeight = 70;
        for (int i = 0; i < nextPieces.size(); i++) {
            TetrominoType type = nextPieces.get(i);
            drawMiniPiece(g2, type, type.getColor(), x, y + 36 + i * slotHeight, SIDE_PANEL_WIDTH, slotHeight);
        }

        // Stat cards (pixel-aligned with bottom of board)
        int statY = y + nextHeight + 16;
        int cardH = 84;
        int gap = 12;

        StageTheme theme = StageTheme.forStage(engine.getStage());
        drawStatCard(g2, x, statY, SIDE_PANEL_WIDTH, cardH, "점수", String.format("%,d", engine.getScore()));
        drawStatCard(g2, x, statY + (cardH + gap), SIDE_PANEL_WIDTH, cardH, "최고 점수", String.format("%,d", engine.getHighScore()));
        drawStageCard(g2, x, statY + (cardH + gap) * 2, SIDE_PANEL_WIDTH, cardH, theme);
        drawStageGoalCard(g2, x, statY + (cardH + gap) * 3, SIDE_PANEL_WIDTH, cardH, theme);
    }

    private void drawStageCard(Graphics2D g2, int x, int y, int w, int h, StageTheme theme) {
        drawCard(g2, x, y, w, h, "스테이지");
        g2.setFont(CONTROLS_FONT);
        g2.setColor(theme.getAccent());
        FontMetrics tfm = g2.getFontMetrics();
        String themeName = theme.getName();
        g2.drawString(themeName, x + w - 12 - tfm.stringWidth(themeName), y + 23);

        String val = engine.getStage() + " / " + TetrisEngine.MAX_STAGE;
        g2.setFont(VALUE_FONT);
        g2.setColor(TEXT_PRIMARY);
        g2.drawString(val, x + 14, y + h - 18);
    }

    private void drawStageGoalCard(Graphics2D g2, int x, int y, int w, int h, StageTheme theme) {
        drawCard(g2, x, y, w, h, "목표 줄");
        g2.setFont(CONTROLS_FONT);
        g2.setColor(TEXT_MUTED);
        String totalStr = "누적 " + engine.getLinesCleared() + "줄";
        FontMetrics tfm = g2.getFontMetrics();
        g2.drawString(totalStr, x + w - 12 - tfm.stringWidth(totalStr), y + 23);

        int cleared = engine.getStageLinesCleared();
        String val = cleared + " / " + TetrisEngine.LINES_PER_STAGE;
        g2.setFont(VALUE_FONT.deriveFont(19f));
        g2.setColor(TEXT_PRIMARY);
        g2.drawString(val, x + 14, y + h - 26);

        // Mini progress bar
        int barX = x + 14;
        int barY = y + h - 15;
        int barW = w - 28;
        int barH = 7;
        g2.setColor(BOARD_BG);
        g2.fillRoundRect(barX, barY, barW, barH, 6, 6);
        int fillW = (int) Math.round(barW * (Math.min(TetrisEngine.LINES_PER_STAGE, cleared) / (double) TetrisEngine.LINES_PER_STAGE));
        if (fillW > 0) {
            g2.setColor(theme.getAccent());
            g2.fillRoundRect(barX, barY, Math.max(6, fillW), barH, 6, 6);
        }
    }

    private void drawBoard(Graphics2D g2, int boardX, int boardY) {
        // Board background
        g2.setColor(BOARD_BG);
        g2.fillRoundRect(boardX - 2, boardY - 2, BOARD_PIXEL_WIDTH + 4, BOARD_PIXEL_HEIGHT + 4, 10, 10);

        // Grid lines
        g2.setColor(GRID_LINE);
        g2.setStroke(new BasicStroke(1f));
        for (int col = 1; col < TetrisEngine.BOARD_WIDTH; col++) {
            int gx = boardX + col * CELL_SIZE;
            g2.drawLine(gx, boardY, gx, boardY + BOARD_PIXEL_HEIGHT);
        }
        for (int row = 1; row < TetrisEngine.VISIBLE_HEIGHT; row++) {
            int gy = boardY + row * CELL_SIZE;
            g2.drawLine(boardX, gy, boardX + BOARD_PIXEL_WIDTH, gy);
        }

        // Locked cells
        for (int row = TetrisEngine.HIDDEN_ROWS; row < TetrisEngine.TOTAL_HEIGHT; row++) {
            for (int col = 0; col < TetrisEngine.BOARD_WIDTH; col++) {
                TetrominoType type = engine.getCell(row, col);
                if (type != null) {
                    int px = boardX + col * CELL_SIZE;
                    int py = boardY + (row - TetrisEngine.HIDDEN_ROWS) * CELL_SIZE;
                    drawBlock(g2, px, py, CELL_SIZE, type.getColor(), false);
                }
            }
        }

        // Ghost piece
        Piece ghost = engine.getGhostPiece();
        if (ghost != null && !isRunEnded(engine.getState())) {
            for (int[] cell : ghost.getCells()) {
                int col = cell[0];
                int visibleRow = cell[1] - TetrisEngine.HIDDEN_ROWS;
                if (visibleRow >= 0 && visibleRow < TetrisEngine.VISIBLE_HEIGHT) {
                    int px = boardX + col * CELL_SIZE;
                    int py = boardY + visibleRow * CELL_SIZE;
                    drawBlock(g2, px, py, CELL_SIZE, ghost.getType().getColor(), true);
                }
            }
        }

        // Active piece
        Piece current = engine.getCurrentPiece();
        if (current != null) {
            for (int[] cell : current.getCells()) {
                int col = cell[0];
                int visibleRow = cell[1] - TetrisEngine.HIDDEN_ROWS;
                if (visibleRow >= 0 && visibleRow < TetrisEngine.VISIBLE_HEIGHT) {
                    int px = boardX + col * CELL_SIZE;
                    int py = boardY + visibleRow * CELL_SIZE;
                    drawBlock(g2, px, py, CELL_SIZE, current.getType().getColor(), false);
                }
            }
        }

        // Floating action feedback (SINGLE / DOUBLE / TRIPLE / TETRIS / COMBO)
        String actionText = engine.getLastActionText();
        if (actionText != null && !actionText.isEmpty() && engine.getState() == TetrisEngine.GameState.RUNNING) {
            g2.setFont(ACTION_FONT);
            FontMetrics fm = g2.getFontMetrics();
            int textW = fm.stringWidth(actionText);
            int tx = boardX + (BOARD_PIXEL_WIDTH - textW) / 2;
            int ty = demoMode ? (boardY + 76) : (boardY + 42);

            g2.setColor(new Color(15, 23, 42, 190));
            g2.fillRoundRect(tx - 12, ty - fm.getAscent() - 4, textW + 24, fm.getHeight() + 8, 12, 12);
            g2.setColor(new Color(0xFDE047));
            g2.drawString(actionText, tx, ty);
        }

        // Board outer border
        g2.setColor(CARD_BORDER);
        g2.setStroke(new BasicStroke(2f));
        g2.drawRoundRect(boardX - 2, boardY - 2, BOARD_PIXEL_WIDTH + 4, BOARD_PIXEL_HEIGHT + 4, 10, 10);
    }

    private void drawBlock(Graphics2D g2, int x, int y, int size, Color color, boolean ghost) {
        int inset = 2;
        int drawX = x + inset;
        int drawY = y + inset;
        int drawSize = size - inset * 2;

        if (ghost) {
            Color fill = new Color(color.getRed(), color.getGreen(), color.getBlue(), 45);
            Color stroke = new Color(color.getRed(), color.getGreen(), color.getBlue(), 150);
            g2.setColor(fill);
            g2.fillRoundRect(drawX, drawY, drawSize, drawSize, 6, 6);
            g2.setColor(stroke);
            g2.setStroke(new BasicStroke(1.5f));
            g2.drawRoundRect(drawX, drawY, drawSize, drawSize, 6, 6);
            return;
        }

        // Base fill
        g2.setColor(color);
        g2.fillRoundRect(drawX, drawY, drawSize, drawSize, 6, 6);

        // Top-left specular highlight
        g2.setColor(new Color(255, 255, 255, 75));
        g2.fillRoundRect(drawX + 2, drawY + 2, drawSize - 4, Math.max(4, drawSize / 3), 4, 4);

        // Bottom-right subtle shadow border
        g2.setColor(color.darker().darker());
        g2.setStroke(new BasicStroke(1.2f));
        g2.drawRoundRect(drawX, drawY, drawSize, drawSize, 6, 6);
    }

    private void drawCard(Graphics2D g2, int x, int y, int w, int h, String title) {
        g2.setColor(CARD_BG);
        g2.fillRoundRect(x, y, w, h, 12, 12);
        g2.setColor(CARD_BORDER);
        g2.setStroke(new BasicStroke(1.5f));
        g2.drawRoundRect(x, y, w, h, 12, 12);

        g2.setFont(TITLE_FONT);
        g2.setColor(TEXT_MUTED);
        g2.drawString(title, x + 14, y + 24);
    }

    private void drawStatCard(Graphics2D g2, int x, int y, int w, int h, String title, String value) {
        drawCard(g2, x, y, w, h, title);
        g2.setFont(VALUE_FONT);
        g2.setColor(TEXT_PRIMARY);
        FontMetrics fm = g2.getFontMetrics();
        int textX = x + 14;
        int textY = y + h - 18;
        if (fm.stringWidth(value) > w - 28) {
            g2.setFont(VALUE_FONT.deriveFont(18f));
        }
        g2.drawString(value, textX, textY);
    }

    private void drawMiniPiece(Graphics2D g2, TetrominoType type, Color color, int boxX, int boxY, int boxW, int boxH) {
        int[][] shape = type.getShape(0);
        int minCol = Integer.MAX_VALUE;
        int maxCol = Integer.MIN_VALUE;
        int minRow = Integer.MAX_VALUE;
        int maxRow = Integer.MIN_VALUE;

        for (int[] cell : shape) {
            minCol = Math.min(minCol, cell[0]);
            maxCol = Math.max(maxCol, cell[0]);
            minRow = Math.min(minRow, cell[1]);
            maxRow = Math.max(maxRow, cell[1]);
        }

        int miniSize = 22;
        int pieceW = (maxCol - minCol + 1) * miniSize;
        int pieceH = (maxRow - minRow + 1) * miniSize;
        int startX = boxX + (boxW - pieceW) / 2;
        int startY = boxY + (boxH - pieceH) / 2;

        for (int[] cell : shape) {
            int px = startX + (cell[0] - minCol) * miniSize;
            int py = startY + (cell[1] - minRow) * miniSize;
            drawBlock(g2, px, py, miniSize, color, false);
        }
    }

    private void drawDemoOverlay(Graphics2D g2, int boardX, int boardY) {
        double pulse = 0.5 + 0.5 * Math.sin(demoAnimElapsedMs / 320.0);
        int dotAlpha = (int) (130 + 125 * pulse);
        int ctaAlpha = (int) (165 + 90 * pulse);

        // Top DEMO PLAY pill badge (keeps live board clearly visible)
        String badgeText = "데모 플레이";
        g2.setFont(TITLE_FONT);
        FontMetrics badgeFm = g2.getFontMetrics();
        int badgeW = badgeFm.stringWidth(badgeText) + 38;
        int badgeH = 28;
        int badgeX = boardX + (BOARD_PIXEL_WIDTH - badgeW) / 2;
        int badgeY = boardY + 14;

        g2.setColor(new Color(15, 23, 42, 210));
        g2.fillRoundRect(badgeX, badgeY, badgeW, badgeH, 14, 14);
        g2.setColor(new Color(56, 189, 248, 170));
        g2.setStroke(new BasicStroke(1.2f));
        g2.drawRoundRect(badgeX, badgeY, badgeW, badgeH, 14, 14);

        g2.setColor(new Color(248, 113, 113, dotAlpha));
        g2.fillOval(badgeX + 12, badgeY + 9, 10, 10);

        g2.setColor(TEXT_PRIMARY);
        g2.drawString(badgeText, badgeX + 28, badgeY + 19);

        // Bottom-center compact start prompt card with stage selector (1-100)
        int cardW = BOARD_PIXEL_WIDTH - 24;
        int cardH = 194;
        int cardX = boardX + 12;
        int cardY = boardY + BOARD_PIXEL_HEIGHT - cardH - 28;

        g2.setColor(new Color(9, 14, 26, 215));
        g2.fillRoundRect(cardX, cardY, cardW, cardH, 14, 14);
        g2.setColor(new Color(56, 189, 248, 175));
        g2.setStroke(new BasicStroke(1.5f));
        g2.drawRoundRect(cardX, cardY, cardW, cardH, 14, 14);

        String title = "자바 테트리스";
        g2.setFont(BANNER_FONT);
        g2.setColor(TEXT_PRIMARY);
        FontMetrics tfm = g2.getFontMetrics();
        g2.drawString(title, cardX + (cardW - tfm.stringWidth(title)) / 2, cardY + 38);

        String sub = "총 100 스테이지  \u00b7  스테이지당 15줄";
        g2.setFont(CONTROLS_FONT);
        g2.setColor(TEXT_MUTED);
        FontMetrics sfm = g2.getFontMetrics();
        g2.drawString(sub, cardX + (cardW - sfm.stringWidth(sub)) / 2, cardY + 58);

        // Stage selector pill
        StageTheme selTheme = StageTheme.forStage(selectedStartStage);
        int selBoxX = cardX + 20;
        int selBoxY = cardY + 72;
        int selBoxW = cardW - 40;
        int selBoxH = 44;
        g2.setColor(CARD_BG);
        g2.fillRoundRect(selBoxX, selBoxY, selBoxW, selBoxH, 10, 10);
        g2.setColor(selTheme.getAccent());
        g2.setStroke(new BasicStroke(1.2f));
        g2.drawRoundRect(selBoxX, selBoxY, selBoxW, selBoxH, 10, 10);

        String stageLine = "\u25c0  스테이지 " + selectedStartStage + " / " + TetrisEngine.MAX_STAGE + "  \u25b6";
        g2.setFont(TITLE_FONT);
        g2.setColor(TEXT_PRIMARY);
        FontMetrics slfm = g2.getFontMetrics();
        g2.drawString(stageLine, selBoxX + (selBoxW - slfm.stringWidth(stageLine)) / 2, selBoxY + 21);

        String stageHint = selTheme.getName() + "  (\u2190/\u2192 \u00b11, \u2191/\u2193 \u00b110)";
        g2.setFont(new Font("Malgun Gothic", Font.PLAIN, 11));
        g2.setColor(TEXT_MUTED);
        FontMetrics shfm = g2.getFontMetrics();
        g2.drawString(stageHint, selBoxX + (selBoxW - shfm.stringWidth(stageHint)) / 2, selBoxY + 38);

        String cta = "ENTER 또는 SPACE로 시작";
        g2.setFont(TITLE_FONT);
        g2.setColor(new Color(250, 204, 21, ctaAlpha));
        FontMetrics cfm = g2.getFontMetrics();
        g2.drawString(cta, cardX + (cardW - cfm.stringWidth(cta)) / 2, cardY + 148);

        String hint = "보드 클릭으로 시작  \u00b7  L: 랭킹";
        g2.setFont(CONTROLS_FONT);
        g2.setColor(ACCENT_COLOR);
        FontMetrics hfm = g2.getFontMetrics();
        g2.drawString(hint, cardX + (cardW - hfm.stringWidth(hint)) / 2, cardY + 174);
    }

    private void drawStageClearOverlay(Graphics2D g2, int boardX, int boardY) {
        g2.setColor(new Color(9, 14, 26, 205));
        g2.fillRoundRect(boardX, boardY, BOARD_PIXEL_WIDTH, BOARD_PIXEL_HEIGHT, 8, 8);

        int clearedStage = engine.getStage();
        int nextStage = Math.min(TetrisEngine.MAX_STAGE, clearedStage + 1);
        StageTheme nextTheme = StageTheme.forStage(nextStage);

        String title = "스테이지 " + clearedStage + " 클리어!";
        g2.setFont(BANNER_FONT);
        g2.setColor(new Color(0x4ADE80));
        FontMetrics tfm = g2.getFontMetrics();
        int ty = boardY + BOARD_PIXEL_HEIGHT / 2 - 42;
        g2.drawString(title, boardX + (BOARD_PIXEL_WIDTH - tfm.stringWidth(title)) / 2, ty);

        String bonus = String.format("클리어 보너스  +%,d", engine.getLastStageClearBonus());
        g2.setFont(ACTION_FONT);
        g2.setColor(new Color(0xFACC15));
        FontMetrics bfm = g2.getFontMetrics();
        g2.drawString(bonus, boardX + (BOARD_PIXEL_WIDTH - bfm.stringWidth(bonus)) / 2, ty + 38);

        String next = "다음: 스테이지 " + nextStage + " \u00b7 " + nextTheme.getName();
        g2.setFont(TITLE_FONT);
        g2.setColor(nextTheme.getAccent());
        FontMetrics nfm = g2.getFontMetrics();
        g2.drawString(next, boardX + (BOARD_PIXEL_WIDTH - nfm.stringWidth(next)) / 2, ty + 76);

        String skip = "SPACE 또는 ENTER로 바로 진행";
        g2.setFont(SUB_BANNER_FONT);
        g2.setColor(TEXT_MUTED);
        FontMetrics sfm = g2.getFontMetrics();
        g2.drawString(skip, boardX + (BOARD_PIXEL_WIDTH - sfm.stringWidth(skip)) / 2, ty + 110);
    }

    private void drawOverlay(Graphics2D g2, int boardX, int boardY, String title, String subtitle) {
        g2.setColor(new Color(9, 14, 26, 200));
        g2.fillRoundRect(boardX, boardY, BOARD_PIXEL_WIDTH, BOARD_PIXEL_HEIGHT, 8, 8);

        g2.setFont(BANNER_FONT);
        g2.setColor(TEXT_PRIMARY);
        FontMetrics titleFm = g2.getFontMetrics();
        int titleX = boardX + (BOARD_PIXEL_WIDTH - titleFm.stringWidth(title)) / 2;
        int titleY = boardY + BOARD_PIXEL_HEIGHT / 2 - 10;
        g2.drawString(title, titleX, titleY);

        g2.setFont(SUB_BANNER_FONT);
        g2.setColor(ACCENT_COLOR);
        FontMetrics subFm = g2.getFontMetrics();
        int subX = boardX + (BOARD_PIXEL_WIDTH - subFm.stringWidth(subtitle)) / 2;
        int subY = titleY + 34;
        g2.drawString(subtitle, subX, subY);
    }

    private void drawEndOverlay(Graphics2D g2, int boardX, int boardY, String title, Color titleColor) {
        g2.setColor(new Color(9, 14, 26, 220));
        g2.fillRoundRect(boardX, boardY, BOARD_PIXEL_WIDTH, BOARD_PIXEL_HEIGHT, 8, 8);

        // Title
        g2.setFont(BANNER_FONT);
        g2.setColor(titleColor);
        FontMetrics titleFm = g2.getFontMetrics();
        int titleX = boardX + (BOARD_PIXEL_WIDTH - titleFm.stringWidth(title)) / 2;
        int titleY = boardY + 108;
        g2.drawString(title, titleX, titleY);

        // Final score + stage line
        String finalScoreText = String.format("스테이지 %d  \u00b7  점수 %,d", engine.getStage(), engine.getScore());
        g2.setFont(ACTION_FONT.deriveFont(16f));
        g2.setColor(new Color(0xFACC15));
        FontMetrics scoreFm = g2.getFontMetrics();
        int scoreX = boardX + (BOARD_PIXEL_WIDTH - scoreFm.stringWidth(finalScoreText)) / 2;
        g2.drawString(finalScoreText, scoreX, titleY + 34);

        // Registration status hint
        String statusHint;
        Color hintColor;
        if (scoreRegisteredThisGame) {
            statusHint = "점수가 DB에 등록되었습니다!";
            hintColor = new Color(0x4ADE80);
        } else if (scoreRepository != null && engine.getScore() > 0) {
            statusHint = "N 키를 눌러 점수를 등록하세요";
            hintColor = ACCENT_COLOR;
        } else {
            statusHint = "플레이해서 새 기록을 세워보세요";
            hintColor = TEXT_MUTED;
        }
        g2.setFont(SUB_BANNER_FONT);
        g2.setColor(hintColor);
        FontMetrics hintFm = g2.getFontMetrics();
        int hintX = boardX + (BOARD_PIXEL_WIDTH - hintFm.stringWidth(statusHint)) / 2;
        g2.drawString(statusHint, hintX, titleY + 62);

        // Top 5 mini leaderboard card
        int boxX = boardX + 22;
        int boxY = titleY + 88;
        int boxW = BOARD_PIXEL_WIDTH - 44;
        int boxH = 210;
        drawCard(g2, boxX, boxY, boxW, boxH, "상위 5명 기록");

        if (topScores == null || topScores.isEmpty()) {
            g2.setFont(SUB_BANNER_FONT);
            g2.setColor(TEXT_MUTED);
            String emptyText = "등록된 기록이 없습니다";
            FontMetrics efm = g2.getFontMetrics();
            int ex = boxX + (boxW - efm.stringWidth(emptyText)) / 2;
            g2.drawString(emptyText, ex, boxY + boxH / 2 + 12);
        } else {
            g2.setFont(RANK_FONT);
            int rowY = boxY + 56;
            for (int i = 0; i < Math.min(5, topScores.size()); i++) {
                ScoreEntry entry = topScores.get(i);
                String rankStr = (i + 1) + "위";
                String name = entry.playerName();
                if (name.length() > 10) {
                    name = name.substring(0, 9) + "\u2026";
                }
                String valStr = String.format("%,d", entry.score());

                g2.setColor(i == 0 ? new Color(0xFACC15) : TEXT_MUTED);
                g2.drawString(rankStr, boxX + 14, rowY);

                g2.setColor(TEXT_PRIMARY);
                g2.drawString(name, boxX + 46, rowY);

                g2.setColor(ACCENT_COLOR);
                FontMetrics rfm = g2.getFontMetrics();
                int valW = rfm.stringWidth(valStr);
                g2.drawString(valStr, boxX + boxW - 14 - valW, rowY);
                rowY += 31;
            }
        }

        // Bottom controls hint
        String footer1 = "L 키: 전체 랭킹 보기";
        String footer2 = "R 또는 ENTER 키: 다시 시작";
        g2.setFont(SUB_BANNER_FONT);
        g2.setColor(TEXT_MUTED);
        FontMetrics f1 = g2.getFontMetrics();
        g2.drawString(footer1, boardX + (BOARD_PIXEL_WIDTH - f1.stringWidth(footer1)) / 2, boxY + boxH + 36);

        g2.setColor(ACCENT_COLOR);
        g2.drawString(footer2, boardX + (BOARD_PIXEL_WIDTH - f1.stringWidth(footer2)) / 2, boxY + boxH + 60);
    }
}

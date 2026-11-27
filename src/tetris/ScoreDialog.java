package tetris;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Frame;
import java.awt.GridLayout;
import java.awt.event.KeyEvent;
import java.time.format.DateTimeFormatter;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;

/**
 * Dark-themed Swing dialogs for score registration and embedded DB leaderboard viewing.
 */
public final class ScoreDialog {
    private static final Color BG_DARK = new Color(0x0B1120);
    private static final Color CARD_BG = new Color(0x1E293B);
    private static final Color CARD_BORDER = new Color(0x334155);
    private static final Color ROW_ALT_BG = new Color(0x162033);
    private static final Color ROW_HIGHLIGHT_BG = new Color(0x1D4ED8);
    private static final Color TEXT_PRIMARY = new Color(0xF8FAFC);
    private static final Color TEXT_MUTED = new Color(0x94A3B8);
    private static final Color ACCENT_BLUE = new Color(0x38BDF8);
    private static final Color GOLD = new Color(0xFACC15);
    private static final Color SILVER = new Color(0xE2E8F0);
    private static final Color BRONZE = new Color(0xFB923C);

    private static final Font HEADER_FONT = new Font("Malgun Gothic", Font.BOLD, 20);
    private static final Font SUBHEADER_FONT = new Font("Malgun Gothic", Font.PLAIN, 13);
    private static final Font LABEL_FONT = new Font("Malgun Gothic", Font.BOLD, 12);
    private static final Font STAT_FONT = new Font("Monospaced", Font.BOLD, 18);
    private static final Font INPUT_FONT = new Font("Malgun Gothic", Font.BOLD, 15);
    private static final Font TABLE_FONT = new Font("Malgun Gothic", Font.PLAIN, 13);
    private static final Font TABLE_HEADER_FONT = new Font("Malgun Gothic", Font.BOLD, 12);

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private ScoreDialog() {
    }

    /**
     * Opens a modal dialog allowing the player to register their score to the embedded DB.
     *
     * @return the saved ScoreEntry, or null if skipped/cancelled.
     */
    public static ScoreEntry showRegisterDialog(
        Component parent,
        ScoreRepository repository,
        int score,
        int level,
        int lines,
        String defaultName
    ) {
        Frame owner = (Frame) SwingUtilities.getWindowAncestor(parent);
        JDialog dialog = new JDialog(owner, "점수 등록", true);
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        dialog.setResizable(false);

        JPanel root = new JPanel();
        root.setLayout(new BoxLayout(root, BoxLayout.Y_AXIS));
        root.setBackground(BG_DARK);
        root.setBorder(new EmptyBorder(22, 24, 20, 24));

        int expectedRank = repository.getRankForScore(score);

        JLabel title = new JLabel("점수 등록");
        title.setFont(HEADER_FONT);
        title.setForeground(TEXT_PRIMARY);
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        root.add(title);

        JLabel subtitle = new JLabel("예상 순위: " + expectedRank + "위  \u00b7  내장 DB에 기록이 저장됩니다.");
        subtitle.setFont(SUBHEADER_FONT);
        subtitle.setForeground(ACCENT_BLUE);
        subtitle.setAlignmentX(Component.LEFT_ALIGNMENT);
        root.add(Box.createVerticalStrut(4));
        root.add(subtitle);
        root.add(Box.createVerticalStrut(16));

        // Summary stats card
        JPanel statsPanel = new JPanel(new GridLayout(1, 3, 12, 0));
        statsPanel.setBackground(BG_DARK);
        statsPanel.setAlignmentX(Component.LEFT_ALIGNMENT);
        statsPanel.setMaximumSize(new Dimension(380, 68));
        statsPanel.add(createStatBox("점수", String.format("%,d", score), GOLD));
        statsPanel.add(createStatBox("스테이지", level + " / " + TetrisEngine.MAX_STAGE, TEXT_PRIMARY));
        statsPanel.add(createStatBox("제거 줄", String.valueOf(lines), TEXT_PRIMARY));
        root.add(statsPanel);
        root.add(Box.createVerticalStrut(18));

        // Player name input
        JLabel nameLabel = new JLabel("플레이어 이름 (최대 " + ScoreRepository.MAX_NAME_LENGTH + "자)");
        nameLabel.setFont(LABEL_FONT);
        nameLabel.setForeground(TEXT_MUTED);
        nameLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        root.add(nameLabel);
        root.add(Box.createVerticalStrut(6));

        String initialName = (defaultName == null || defaultName.isBlank()) ? "플레이어" : defaultName;
        JTextField nameField = new JTextField(initialName, 18);
        nameField.setFont(INPUT_FONT);
        nameField.setBackground(CARD_BG);
        nameField.setForeground(TEXT_PRIMARY);
        nameField.setCaretColor(ACCENT_BLUE);
        nameField.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(CARD_BORDER, 1),
            new EmptyBorder(8, 10, 8, 10)
        ));
        nameField.setAlignmentX(Component.LEFT_ALIGNMENT);
        nameField.setMaximumSize(new Dimension(380, 40));
        nameField.selectAll();
        root.add(nameField);
        root.add(Box.createVerticalStrut(20));

        // Action buttons
        ScoreEntry[] resultHolder = new ScoreEntry[1];

        JButton registerBtn = createStyledButton("등록", new Color(0x0284C7), TEXT_PRIMARY);
        JButton skipBtn = createStyledButton("건너뛰기", CARD_BG, TEXT_MUTED);

        registerBtn.addActionListener(e -> {
            try {
                resultHolder[0] = repository.saveScore(nameField.getText(), score, level, lines);
                dialog.dispose();
            } catch (RuntimeException ex) {
                JOptionPane.showMessageDialog(
                    dialog,
                    "점수 저장 중 오류가 발생했습니다:\n" + ex.getMessage(),
                    "DB 오류",
                    JOptionPane.ERROR_MESSAGE
                );
            }
        });

        skipBtn.addActionListener(e -> dialog.dispose());

        JPanel buttonRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        buttonRow.setBackground(BG_DARK);
        buttonRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        buttonRow.setMaximumSize(new Dimension(380, 40));
        buttonRow.add(skipBtn);
        buttonRow.add(registerBtn);
        root.add(buttonRow);

        dialog.setContentPane(root);
        dialog.getRootPane().setDefaultButton(registerBtn);
        registerEscapeClose(dialog);
        dialog.pack();
        dialog.setLocationRelativeTo(parent);
        SwingUtilities.invokeLater(nameField::requestFocusInWindow);
        dialog.setVisible(true);

        return resultHolder[0];
    }

    /**
     * Opens a modal dialog showing the top 10 scores stored in the embedded H2 database.
     */
    public static void showLeaderboardDialog(
        Component parent,
        ScoreRepository repository,
        Long highlightScoreId
    ) {
        Frame owner = (Frame) SwingUtilities.getWindowAncestor(parent);
        JDialog dialog = new JDialog(owner, "명예의 전당 (상위 10명)", true);
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        dialog.setResizable(false);

        List<ScoreEntry> scores = repository.getTopScores(10);
        int totalCount = repository.getTotalCount();

        JPanel root = new JPanel(new BorderLayout(0, 14));
        root.setBackground(BG_DARK);
        root.setBorder(new EmptyBorder(20, 22, 18, 22));

        // Header
        JPanel headerPanel = new JPanel();
        headerPanel.setLayout(new BoxLayout(headerPanel, BoxLayout.Y_AXIS));
        headerPanel.setBackground(BG_DARK);

        JLabel title = new JLabel("명예의 전당 · 상위 10명");
        title.setFont(HEADER_FONT);
        title.setForeground(TEXT_PRIMARY);
        headerPanel.add(title);

        JLabel subtitle = new JLabel("저장된 전체 기록: " + totalCount + "건  (내장 DB)");
        subtitle.setFont(SUBHEADER_FONT);
        subtitle.setForeground(TEXT_MUTED);
        headerPanel.add(Box.createVerticalStrut(4));
        headerPanel.add(subtitle);
        root.add(headerPanel, BorderLayout.NORTH);

        // Table or empty placeholder
        if (scores.isEmpty()) {
            JPanel emptyPanel = new JPanel(new BorderLayout());
            emptyPanel.setBackground(CARD_BG);
            emptyPanel.setBorder(BorderFactory.createLineBorder(CARD_BORDER, 1));
            emptyPanel.setPreferredSize(new Dimension(560, 220));

            JLabel emptyLabel = new JLabel("등록된 점수가 아직 없습니다. 게임을 플레이하고 첫 기록을 남겨보세요!", SwingConstants.CENTER);
            emptyLabel.setFont(SUBHEADER_FONT);
            emptyLabel.setForeground(TEXT_MUTED);
            emptyPanel.add(emptyLabel, BorderLayout.CENTER);
            root.add(emptyPanel, BorderLayout.CENTER);
        } else {
            String[] columns = { "순위", "플레이어", "점수", "스테이지", "줄", "등록일시" };
            DefaultTableModel model = new DefaultTableModel(columns, 0) {
                @Override
                public boolean isCellEditable(int row, int column) {
                    return false;
                }
            };

            for (int i = 0; i < scores.size(); i++) {
                ScoreEntry entry = scores.get(i);
                model.addRow(new Object[] {
                    (i + 1) + "위",
                    entry.playerName(),
                    String.format("%,d", entry.score()),
                    String.valueOf(entry.level()),
                    String.valueOf(entry.lines()),
                    entry.createdAt().format(DATE_FORMATTER)
                });
            }

            JTable table = new JTable(model);
            table.setBackground(CARD_BG);
            table.setForeground(TEXT_PRIMARY);
            table.setFont(TABLE_FONT);
            table.setRowHeight(30);
            table.setShowGrid(false);
            table.setIntercellSpacing(new Dimension(0, 0));
            table.setFocusable(false);
            table.setRowSelectionAllowed(false);

            JTableHeader header = table.getTableHeader();
            header.setBackground(BG_DARK);
            header.setForeground(TEXT_MUTED);
            header.setFont(TABLE_HEADER_FONT);
            header.setReorderingAllowed(false);
            header.setResizingAllowed(false);
            header.setPreferredSize(new Dimension(560, 32));

            int[] widths = { 50, 140, 108, 66, 48, 148 };
            for (int i = 0; i < widths.length; i++) {
                table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
            }

            DefaultTableCellRenderer cellRenderer = new DefaultTableCellRenderer() {
                @Override
                public Component getTableCellRendererComponent(
                    JTable tbl,
                    Object value,
                    boolean isSelected,
                    boolean hasFocus,
                    int row,
                    int column
                ) {
                    JLabel label = (JLabel) super.getTableCellRendererComponent(
                        tbl, value, false, false, row, column
                    );
                    ScoreEntry entry = scores.get(row);
                    boolean isHighlighted = highlightScoreId != null && entry.id() == highlightScoreId;

                    if (isHighlighted) {
                        label.setBackground(ROW_HIGHLIGHT_BG);
                    } else {
                        label.setBackground((row % 2 == 0) ? CARD_BG : ROW_ALT_BG);
                    }

                    if (column == 0) {
                        label.setHorizontalAlignment(SwingConstants.CENTER);
                        if (row == 0) {
                            label.setForeground(GOLD);
                        } else if (row == 1) {
                            label.setForeground(SILVER);
                        } else if (row == 2) {
                            label.setForeground(BRONZE);
                        } else {
                            label.setForeground(TEXT_MUTED);
                        }
                    } else if (column == 1) {
                        label.setHorizontalAlignment(SwingConstants.LEFT);
                        label.setForeground(isHighlighted ? TEXT_PRIMARY : ACCENT_BLUE);
                    } else if (column == 2) {
                        label.setHorizontalAlignment(SwingConstants.RIGHT);
                        label.setForeground(GOLD);
                    } else if (column == 3 || column == 4) {
                        label.setHorizontalAlignment(SwingConstants.RIGHT);
                        label.setForeground(TEXT_PRIMARY);
                    } else {
                        label.setHorizontalAlignment(SwingConstants.CENTER);
                        label.setForeground(TEXT_MUTED);
                    }

                    label.setBorder(new EmptyBorder(0, 8, 0, 8));
                    return label;
                }
            };

            for (int col = 0; col < columns.length; col++) {
                table.getColumnModel().getColumn(col).setCellRenderer(cellRenderer);
            }

            JScrollPane scrollPane = new JScrollPane(table);
            scrollPane.setBorder(BorderFactory.createLineBorder(CARD_BORDER, 1));
            scrollPane.getViewport().setBackground(CARD_BG);
            int tableHeight = Math.min(340, 36 + scores.size() * 30);
            scrollPane.setPreferredSize(new Dimension(560, Math.max(160, tableHeight)));
            root.add(scrollPane, BorderLayout.CENTER);
        }

        // Footer button
        JButton closeBtn = createStyledButton("닫기", new Color(0x0284C7), TEXT_PRIMARY);
        closeBtn.addActionListener(e -> dialog.dispose());

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        footer.setBackground(BG_DARK);
        footer.add(closeBtn);
        root.add(footer, BorderLayout.SOUTH);

        dialog.setContentPane(root);
        dialog.getRootPane().setDefaultButton(closeBtn);
        registerEscapeClose(dialog);
        dialog.pack();
        dialog.setLocationRelativeTo(parent);
        dialog.setVisible(true);
    }

    private static JPanel createStatBox(String label, String value, Color valueColor) {
        JPanel box = new JPanel(new BorderLayout(0, 4));
        box.setBackground(CARD_BG);
        box.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(CARD_BORDER, 1),
            new EmptyBorder(8, 10, 8, 10)
        ));

        JLabel titleLabel = new JLabel(label, SwingConstants.CENTER);
        titleLabel.setFont(LABEL_FONT);
        titleLabel.setForeground(TEXT_MUTED);

        JLabel valueLabel = new JLabel(value, SwingConstants.CENTER);
        valueLabel.setFont(STAT_FONT);
        valueLabel.setForeground(valueColor);

        box.add(titleLabel, BorderLayout.NORTH);
        box.add(valueLabel, BorderLayout.CENTER);
        return box;
    }

    private static JButton createStyledButton(String text, Color bg, Color fg) {
        JButton button = new JButton(text);
        button.setFont(new Font("Malgun Gothic", Font.BOLD, 13));
        button.setBackground(bg);
        button.setForeground(fg);
        button.setFocusPainted(false);
        button.setOpaque(true);
        button.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(CARD_BORDER, 1),
            new EmptyBorder(8, 18, 8, 18)
        ));
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return button;
    }

    private static void registerEscapeClose(JDialog dialog) {
        dialog.getRootPane().registerKeyboardAction(
            e -> dialog.dispose(),
            KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
            JComponent.WHEN_IN_FOCUSED_WINDOW
        );
    }
}

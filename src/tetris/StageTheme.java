package tetris;

import java.awt.Color;

/**
 * Visual themes and difficulty curve definitions across Stages 1 to 100.
 */
public final class StageTheme {
    private static final StageTheme[] THEMES = {
        new StageTheme("미드나잇", new Color(0x0B1120), new Color(0x111827), new Color(0x38BDF8)),
        new StageTheme("심해", new Color(0x081C2E), new Color(0x0C2D48), new Color(0x22D3EE)),
        new StageTheme("에메랄드", new Color(0x071E18), new Color(0x0D2E25), new Color(0x34D399)),
        new StageTheme("자수정", new Color(0x1A102B), new Color(0x271742), new Color(0xC084FC)),
        new StageTheme("크림슨", new Color(0x260E14), new Color(0x3A131E), new Color(0xFB7185)),
        new StageTheme("황혼", new Color(0x24190A), new Color(0x36240D), new Color(0xFBBF24)),
        new StageTheme("사이버", new Color(0x0E1230), new Color(0x181F4A), new Color(0x818CF8)),
        new StageTheme("빙하", new Color(0x0C1E26), new Color(0x14303B), new Color(0x67E8F9)),
        new StageTheme("화산", new Color(0x21110E), new Color(0x331914), new Color(0xFB923C)),
        new StageTheme("우주", new Color(0x140A24), new Color(0x26123E), new Color(0xF472B6))
    };

    private final String name;
    private final Color bgTop;
    private final Color bgBottom;
    private final Color accent;

    private StageTheme(String name, Color bgTop, Color bgBottom, Color accent) {
        this.name = name;
        this.bgTop = bgTop;
        this.bgBottom = bgBottom;
        this.accent = accent;
    }

    public static StageTheme forStage(int stage) {
        int clamped = Math.max(1, Math.min(TetrisEngine.MAX_STAGE, stage));
        int index = ((clamped - 1) / 10) % THEMES.length;
        return THEMES[index];
    }

    public String getName() {
        return name;
    }

    public Color getBgTop() {
        return bgTop;
    }

    public Color getBgBottom() {
        return bgBottom;
    }

    public Color getAccent() {
        return accent;
    }
}

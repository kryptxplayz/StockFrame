package dev.kryptx.stockframe.client;

import dev.kryptx.stockframe.notes.NoteContent;
import net.minecraft.client.gui.Font;

/**
 * How a note screen's rows are laid out. Used by BOTH the renderer (drawing) and the click handler (which line did the
 * player click), so the two can never disagree. The text is made as large as possible while every row fits the screen's
 * height and the widest row fits its width; rows start at the top.
 */
public record NoteLayout(float scale, boolean hasTitle, int rows, int rowsFit) {

    /** Font units per row: the 9-unit font line plus 1 unit of spacing (same as storage screens). */
    public static final int ROW_HEIGHT = 10;
    public static final int PADDING = 2;
    public static final float MIN_SCALE = (14F / 16F) / (8 * ROW_HEIGHT);
    public static final float MAX_SCALE = 0.045F;

    /** The checkbox in front of a to-do line: ☐ open, ☑ ticked. */
    public static String prefix(NoteContent.Line line) {
        if (!line.todo()) {
            return "";
        }
        return line.checked() ? "☑ " : "☐ ";
    }

    public static NoteLayout compute(NoteContent notes, float areaWidth, float areaHeight, Font font) {
        boolean hasTitle = !notes.title().isEmpty();
        int rows = (hasTitle ? 1 : 0) + notes.lines().size();
        if (rows == 0) {
            return new NoteLayout(MIN_SCALE, false, 0, 0);
        }
        int widest = hasTitle ? font.width(notes.title()) : 0;
        for (NoteContent.Line line : notes.lines()) {
            widest = Math.max(widest, font.width(prefix(line) + line.text()));
        }
        widest += 2 * PADDING;
        float scale = Math.min(Math.min(areaHeight / (rows * ROW_HEIGHT), areaWidth / Math.max(1, widest)), MAX_SCALE);
        scale = Math.max(scale, MIN_SCALE);
        int rowsFit = Math.max(1, (int) Math.floor(areaHeight / (ROW_HEIGHT * scale) + 1e-3F));
        return new NoteLayout(scale, hasTitle, rows, rowsFit);
    }

    /**
     * The content line at {@code yFromTop} blocks below the top of the text area: a line index, or -1 for the title,
     * empty space below the last row, or a row cut off by the screen's height.
     */
    public int lineAt(float yFromTop) {
        if (yFromTop < 0) {
            return -1;
        }
        int row = (int) Math.floor(yFromTop / (ROW_HEIGHT * scale));
        if (row >= Math.min(rows, rowsFit)) {
            return -1;
        }
        int line = row - (hasTitle ? 1 : 0);
        return line >= 0 ? line : -1;
    }
}

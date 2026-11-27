package dev.kryptx.stockframe.client;

import dev.kryptx.stockframe.notes.NoteContent;
import net.minecraft.client.gui.Font;

/**
 * How a note screen's rows are laid out. Used by BOTH the renderer (drawing) and the click handler (which line did the
 * player click), so the two can never disagree. The text is made as large as possible while every row fits the screen's
 * height and the widest row fits its width, up to the note's {@link NoteSize} (Fit: no limit). Rows start at the top;
 * a centred note (sign style) is centred vertically too, {@code top} blocks down.
 */
public record NoteLayout(float scale, boolean hasTitle, int rows, int rowsFit, float top) {

    /** Font units per row: the 9-unit font line plus 1 unit of spacing (same as storage screens). */
    public static final int ROW_HEIGHT = 10;
    public static final int PADDING = 2;
    public static final float MIN_SCALE = (14F / 16F) / (8 * ROW_HEIGHT);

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
            return new NoteLayout(MIN_SCALE, false, 0, 0, 0F);
        }
        int widest = hasTitle ? font.width(notes.title()) : 0;
        for (NoteContent.Line line : notes.lines()) {
            widest = Math.max(widest, font.width(prefix(line) + line.text()));
        }
        widest += 2 * PADDING;
        float scale = Math.min(Math.min(areaHeight / (rows * ROW_HEIGHT), areaWidth / Math.max(1, widest)),
                notes.size().maxRowHeight() / ROW_HEIGHT); // Fit: infinite, so no limit
        scale = Math.max(scale, MIN_SCALE);
        int rowsFit = Math.max(1, (int) Math.floor(areaHeight / (ROW_HEIGHT * scale) + 1e-3F));
        float used = Math.min(rows, rowsFit) * ROW_HEIGHT * scale;
        float top = notes.centered() ? Math.max(0F, (areaHeight - used) / 2F) : 0F;
        return new NoteLayout(scale, hasTitle, rows, rowsFit, top);
    }

    /**
     * The content line at {@code yFromTop} blocks below the top of the text area: a line index, or -1 for the title,
     * empty space below the last row, or a row cut off by the screen's height.
     */
    public int lineAt(float yFromTop) {
        float y = yFromTop - top;
        if (y < 0) {
            return -1;
        }
        int row = (int) Math.floor(y / (ROW_HEIGHT * scale));
        if (row >= Math.min(rows, rowsFit)) {
            return -1;
        }
        int line = row - (hasTitle ? 1 : 0);
        return line >= 0 ? line : -1;
    }
}

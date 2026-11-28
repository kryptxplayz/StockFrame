package dev.kryptx.stockframe.client;

import dev.kryptx.stockframe.notes.NoteContent;
import dev.kryptx.stockframe.notes.NoteStyle;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/**
 * How a note screen's rows are laid out. Used by BOTH the renderer (drawing) and the click handler (which line did the
 * player click), so the two can never disagree. The text is made as large as possible while every row fits the screen's
 * height and the widest row fits its width (measured in the note's style: bold and other fonts are wider), up to the
 * note's {@link NoteSize} (Fit: no limit). Rows start at the top;
 * a centred note (sign style) is centred vertically too, {@code top} blocks down.
 */
public record NoteLayout(float scale, boolean hasTitle, int rows, int rowsFit, float top, int rowHeight) {

    /** Font units per row: the 9-unit font line plus 1 unit of spacing (same as storage screens). */
    public static final int ROW_HEIGHT = 10;
    /**
     * Extra font units between the rows of an UNDERLINED note: an underline sits on the row's bottom edge, right against
     * the next row's to-do box (Kryptx saw the lines touch in scene g4).
     */
    public static final int UNDERLINE_GAP = 2;
    public static final int PADDING = 2;
    public static final float MIN_SCALE = (14F / 16F) / (8 * ROW_HEIGHT);

    /** The checkbox in front of a to-do line: ☐ open, ☑ ticked. */
    public static String prefix(NoteContent.Line line) {
        if (!line.todo()) {
            return "";
        }
        return line.checked() ? "☑ " : "☐ ";
    }

    /** A piece of note text in a style (bold, underline, font, strike-through...). */
    public static MutableComponent styled(String text, Style style) {
        return Component.literal(text).withStyle(style);
    }

    /**
     * The to-do box in front of a line, in the line's own style AND font. One font per line: a default-font box in front
     * of Unifont text, underlined, drew the underline as big white bars past the screen's edge (scene g4, Kryptx saw it).
     */
    public static MutableComponent prefixOf(NoteContent.Line line, Style style) {
        return styled(prefix(line), style);
    }

    /**
     * The width of {@code text} as it is DRAWN: measured on its visual-order form, the form the renderer submits.
     * Never measure styled note text with {@code font.width(Component)}: Emojiful (in FTB Evolution 2) mixes into that
     * overload and measures every style as plain default text, so on Kryptx's client a bold sign overflowed its board
     * and a Uniform one shrank and sat left of centre (Potter's server, 2026-11-27). Scene j1 with -Pemojiful logged
     * "measured 72" for drawn widths of 85, 57 and 50. Without Emojiful both forms agree, so this changes nothing there.
     */
    public static int drawnWidth(Font font, Component text) {
        return font.width(text.getVisualOrderText());
    }

    /**
     * The width of {@code text}'s letters, for centring: the drawn width less the 1-unit gap every glyph's advance
     * leaves after it, which is empty after the last letter. Centring on the drawn width put every centred line half
     * a unit left of centre (Kryptx's sign, 2026-11-27; measured with scene j2 in every style).
     */
    public static int letterWidth(Font font, Component text) {
        return Math.max(0, drawnWidth(font, text) - 1);
    }

    /**
     * How far to move a centred note's text down, in font units, so its capital letters (not the 9-unit font line)
     * are centred in the rows. Text is drawn 1 unit below a row's top: Default capitals fill the 7 units below that,
     * so they sat half a unit high; Unifont capitals fill 5 units starting 2 below it, so they sat half a unit low
     * (scene j2). Both nudges stay inside the row, descenders, underline and shadow included.
     */
    public static float capitalsNudge(NoteStyle.Typeface typeface) {
        return switch (typeface) {
            case DEFAULT -> 0.5F;
            case UNIFORM -> -0.5F;
        };
    }

    /** The longest start of {@code text} (whole code points) drawn at most {@code maxWidth} wide in {@code style}. */
    public static String headByDrawnWidth(Font font, String text, Style style, int maxWidth) {
        int low = 0;
        int high = text.codePointCount(0, text.length());
        while (low < high) { // widths only grow with length: binary search
            int mid = (low + high + 1) >>> 1;
            if (drawnWidth(font, styled(text.substring(0, text.offsetByCodePoints(0, mid)), style)) <= maxWidth) {
                low = mid;
            } else {
                high = mid - 1;
            }
        }
        return text.substring(0, text.offsetByCodePoints(0, low));
    }

    /** A content line's width as drawn: box plus text, in {@code style}. */
    public static int width(Font font, NoteContent.Line line, Style style) {
        return drawnWidth(font, prefixOf(line, style)) + drawnWidth(font, styled(line.text(), style));
    }

    public static NoteLayout compute(NoteContent notes, float areaWidth, float areaHeight, Font font) {
        boolean hasTitle = !notes.title().isEmpty();
        int rows = (hasTitle ? 1 : 0) + notes.lines().size();
        if (rows == 0) {
            return new NoteLayout(MIN_SCALE, false, 0, 0, 0F, ROW_HEIGHT);
        }
        Style style = NoteFonts.style(notes.style());
        int widest = hasTitle ? drawnWidth(font, styled(notes.title(), style.withUnderlined(true))) : 0;
        for (NoteContent.Line line : notes.lines()) {
            widest = Math.max(widest, width(font, line, style));
        }
        // A drop shadow sits 1 unit right of and below the letters (and under an underline): keep room for it, or Fit,
        // which fills the screen exactly, pushes the bottom row's shadow into the bezel.
        int shadow = notes.style().shadow() ? 1 : 0;
        widest += 2 * PADDING + shadow;
        int rowHeight = ROW_HEIGHT + (notes.style().underline() ? UNDERLINE_GAP : 0);
        float scale = Math.min(Math.min(areaHeight / (rows * rowHeight + shadow), areaWidth / Math.max(1, widest)),
                notes.size().maxRowHeight() / rowHeight); // Fit: infinite, so no limit
        scale = Math.max(scale, MIN_SCALE);
        int rowsFit = Math.max(1, (int) Math.floor(areaHeight / (rowHeight * scale) + 1e-3F));
        float used = Math.min(rows, rowsFit) * rowHeight * scale;
        float top = notes.centered() ? Math.max(0F, (areaHeight - used) / 2F) : 0F;
        return new NoteLayout(scale, hasTitle, rows, rowsFit, top, rowHeight);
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
        int row = (int) Math.floor(y / (rowHeight * scale));
        if (row >= Math.min(rows, rowsFit)) {
            return -1;
        }
        int line = row - (hasTitle ? 1 : 0);
        return line >= 0 ? line : -1;
    }
}

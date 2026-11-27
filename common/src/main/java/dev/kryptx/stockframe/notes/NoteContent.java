package dev.kryptx.stockframe.notes;

import java.util.List;

/**
 * What a Note Screen shows: an optional title, a list of lines (plain text or to-do items), whether text is centred
 * (sign style), whether the note is a checklist (every line a to-do, so the editor needs no "[ ]" markers) and how big
 * the text may get ({@link NoteSize}, Phase G3) and how it is drawn ({@link NoteStyle}, Phase G4).
 * Colours are Minecraft's 16 chat colours by index (0-15, as in "&0".."&f"), or {@link #DEFAULT_COLOR} for text with no
 * colour code, which is drawn in the screen's text colour (Phase G2). Pure Java, so parsing and limits are unit-tested
 * directly.
 */
public record NoteContent(String title, int titleColor, boolean centered, boolean checklist, List<Line> lines, NoteSize size,
        NoteStyle style) {

    public static final int MAX_LINES = 32;
    public static final int MAX_TITLE_LENGTH = 48;
    public static final int MAX_LINE_LENGTH = 64;
    /**
     * No colour code: drawn in the screen's chosen text colour (white on the default screen). Until v0.0.17 the default
     * was 15 (white) and saves leave a default colour out, so older notes load as DEFAULT and look the same; "&f" is
     * now stored as 15 and stays white whatever the screen's text colour.
     */
    public static final int DEFAULT_COLOR = -1;

    public static final NoteContent EMPTY = new NoteContent("", DEFAULT_COLOR, false, false, List.of());

    public NoteContent {
        title = title == null ? "" : title;
        lines = lines == null ? List.of() : List.copyOf(lines);
        size = size == null ? NoteSize.FIT : size;
        style = style == null ? NoteStyle.PLAIN : style;
    }

    /** A note with the default size (Fit) and style (plain). */
    public NoteContent(String title, int titleColor, boolean centered, boolean checklist, List<Line> lines) {
        this(title, titleColor, centered, checklist, lines, NoteSize.FIT, NoteStyle.PLAIN);
    }

    /** One line: plain text, or a to-do item (ticked or not). */
    public record Line(boolean todo, boolean checked, int color, String text) {

        public Line {
            text = text == null ? "" : text;
        }

        public Line toggled() {
            return new Line(todo, !checked, color, text);
        }
    }

    /** The same note with the checklist switch set (the editor re-formats its text with this). */
    public NoteContent withChecklist(boolean on) {
        return new NoteContent(title, titleColor, centered, on, lines, size, style);
    }

    /** The same note with another text size (the editor's Size button). */
    public NoteContent withSize(NoteSize newSize) {
        return new NoteContent(title, titleColor, centered, checklist, lines, newSize, style);
    }

    /** The same note with another text style (the editor's B / I / U, Shadow and Font buttons). */
    public NoteContent withStyle(NoteStyle newStyle) {
        return new NoteContent(title, titleColor, centered, checklist, lines, size, newStyle);
    }

    /** The same note without ticked to-dos ("Clear done" in the editor). */
    public NoteContent withoutDone() {
        return new NoteContent(title, titleColor, centered, checklist,
                lines.stream().filter(line -> !(line.todo() && line.checked())).toList(), size, style);
    }

    public boolean isEmpty() {
        return title.isEmpty() && lines.isEmpty();
    }

    /** A copy with to-do line {@code index} ticked or unticked; unchanged if it is not a to-do line. */
    public NoteContent toggle(int index) {
        if (index < 0 || index >= lines.size() || !lines.get(index).todo()) {
            return this;
        }
        List<Line> copy = new java.util.ArrayList<>(lines);
        copy.set(index, lines.get(index).toggled());
        return new NoteContent(title, titleColor, centered, checklist, copy, size, style);
    }

    /** Enforces every limit, so nothing a client sends can exceed them. */
    public NoteContent sanitized() {
        List<Line> clean = lines.stream()
                .limit(MAX_LINES)
                .map(line -> new Line(line.todo(), line.todo() && line.checked(), NoteColors.clamp(line.color()), clip(line.text(), MAX_LINE_LENGTH)))
                .toList();
        return new NoteContent(clip(title, MAX_TITLE_LENGTH), NoteColors.clamp(titleColor), centered, checklist, clean, size, style);
    }

    private static String clip(String text, int max) {
        String clean = text.replace("§", "").replace("\n", " ").replace("\r", "").strip();
        return clean.length() > max ? clean.substring(0, max) : clean;
    }
}

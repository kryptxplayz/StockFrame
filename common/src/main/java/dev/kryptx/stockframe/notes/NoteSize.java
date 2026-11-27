package dev.kryptx.stockframe.notes;

import java.util.Locale;

/**
 * How big a note screen's text may get (Phase G3, Kryptx's pick: "Fit + size steps"). {@link #FIT} (the default) makes
 * the text as large as the screen allows with NO upper limit, so a doorway sign's letters fill the board. The others
 * are a largest row height; text still shrinks when the note would not fit at that size, so nothing is cut that Fit
 * would show. Saved by name; packets carry the ordinal, so new sizes are APPENDED, never inserted. Pure Java.
 */
public enum NoteSize {
    FIT(Float.POSITIVE_INFINITY),
    SMALL(1F / 8F),
    MEDIUM(1F / 4F),
    LARGE(1F / 2F),
    HUGE(1F);

    private final float maxRowHeight;

    NoteSize(float maxRowHeight) {
        this.maxRowHeight = maxRowHeight;
    }

    /** The largest height of one text row, in blocks: Small 8 rows per block, Medium 4, Large 2, Huge 1, Fit unlimited. */
    public float maxRowHeight() {
        return maxRowHeight;
    }

    /** The editor's size button cycles Fit, Small, Medium, Large, Huge, Fit... */
    public NoteSize next() {
        return values()[(ordinal() + 1) % values().length];
    }

    public String serializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String translationKey() {
        return "screen.stockframe.notes.size." + serializedName();
    }

    /** The size for a saved name (any case); unknown names read as FIT. */
    public static NoteSize parse(String name) {
        for (NoteSize size : values()) {
            if (size.serializedName().equalsIgnoreCase(name)) {
                return size;
            }
        }
        return FIT;
    }
}

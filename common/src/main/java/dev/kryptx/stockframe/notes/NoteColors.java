package dev.kryptx.stockframe.notes;

/** Minecraft's 16 chat colours ("&0".."&f"), as ARGB, by index ({@link NoteContent#DEFAULT_COLOR} = none). Pure Java. */
public final class NoteColors {

    private static final int[] ARGB = {
        0xFF000000, 0xFF0000AA, 0xFF00AA00, 0xFF00AAAA, 0xFFAA0000, 0xFFAA00AA, 0xFFFFAA00, 0xFFAAAAAA,
        0xFF555555, 0xFF5555FF, 0xFF55FF55, 0xFF55FFFF, 0xFFFF5555, 0xFFFF55FF, 0xFFFFFF55, 0xFFFFFFFF,
    };
    private static final String CODES = "0123456789abcdef";

    private NoteColors() {}

    /** The colour for {@code index}; DEFAULT (no code) gives white. */
    public static int argb(int index) {
        return argb(index, ARGB[15]);
    }

    /** The colour for {@code index}, or {@code defaultArgb} (the screen's text colour) for DEFAULT. */
    public static int argb(int index, int defaultArgb) {
        int clamped = clamp(index);
        return clamped == NoteContent.DEFAULT_COLOR ? defaultArgb : ARGB[clamped];
    }

    public static int clamp(int index) {
        return index < 0 || index > 15 ? NoteContent.DEFAULT_COLOR : index;
    }

    /** The index for a code character ('0'-'9', 'a'-'f', any case), or -1 if it is not a colour code. */
    public static int fromCode(char code) {
        return CODES.indexOf(Character.toLowerCase(code));
    }

    /** The code character for {@code index} ('f' for DEFAULT, which is never written as a code). */
    public static char code(int index) {
        int clamped = clamp(index);
        return CODES.charAt(clamped == NoteContent.DEFAULT_COLOR ? 15 : clamped);
    }
}

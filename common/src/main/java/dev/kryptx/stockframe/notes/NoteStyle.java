package dev.kryptx.stockframe.notes;

import java.util.Locale;

/**
 * How a note screen's text is drawn (Phase G4, Kryptx's picks): bold, underline, a drop shadow and a
 * {@link Typeface}. One style for the whole note; the title stays underlined and ticked to-dos struck through on top of
 * it. (A glow outline, italic and the enchanting runes were tried and dropped on Kryptx's call: the screen is lit
 * already, italic did not come out clean, the runes are unreadable.) Pure Java; each version
 * folder maps it to Minecraft's text style ({@code client/NoteFonts}). The typeface is saved by name and sent by
 * ordinal, so values are APPENDED only.
 */
public record NoteStyle(boolean bold, boolean underline, boolean shadow, Typeface typeface) {

    public static final NoteStyle PLAIN = new NoteStyle(false, false, false, Typeface.DEFAULT);

    public NoteStyle {
        typeface = typeface == null ? Typeface.DEFAULT : typeface;
    }

    public NoteStyle withBold(boolean on) {
        return new NoteStyle(on, underline, shadow, typeface);
    }

    public NoteStyle withUnderline(boolean on) {
        return new NoteStyle(bold, on, shadow, typeface);
    }

    public NoteStyle withShadow(boolean on) {
        return new NoteStyle(bold, underline, on, typeface);
    }

    public NoteStyle withTypeface(Typeface newTypeface) {
        return new NoteStyle(bold, underline, shadow, newTypeface);
    }

    /** Minecraft's own fonts: the normal one and Unifont ("uniform"). */
    public enum Typeface {
        DEFAULT,
        UNIFORM;

        public Typeface next() {
            return values()[(ordinal() + 1) % values().length];
        }

        public String serializedName() {
            return name().toLowerCase(Locale.ROOT);
        }

        public String translationKey() {
            return "screen.stockframe.notes.font." + serializedName();
        }

        public static Typeface parse(String name) {
            for (Typeface value : values()) {
                if (value.serializedName().equalsIgnoreCase(name)) {
                    return value;
                }
            }
            return DEFAULT;
        }
    }
}

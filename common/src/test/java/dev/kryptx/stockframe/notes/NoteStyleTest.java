package dev.kryptx.stockframe.notes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class NoteStyleTest {

    @Test
    void plainIsTheDefault() {
        assertEquals(NoteStyle.PLAIN, NoteContent.EMPTY.style());
        assertEquals(NoteStyle.PLAIN, NoteText.parse("# Sign", true, false).style());
        assertEquals(NoteStyle.PLAIN, new NoteStyle(false, false, false, null));
    }

    @Test
    void togglesChangeOnlyTheirOwnFlag() {
        NoteStyle bold = NoteStyle.PLAIN.withBold(true);
        assertTrue(bold.bold());
        assertFalse(bold.underline());
        NoteStyle all = bold.withUnderline(true).withShadow(true).withTypeface(NoteStyle.Typeface.UNIFORM);
        assertEquals(new NoteStyle(true, true, true, NoteStyle.Typeface.UNIFORM), all);
        assertEquals(new NoteStyle(true, false, true, NoteStyle.Typeface.UNIFORM), all.withUnderline(false));
        assertEquals(new NoteStyle(true, true, false, NoteStyle.Typeface.UNIFORM), all.withShadow(false));
    }

    @Test
    void fontButtonCyclesAndNamesRoundTrip() {
        assertEquals(NoteStyle.Typeface.UNIFORM, NoteStyle.Typeface.DEFAULT.next());
        assertEquals(NoteStyle.Typeface.DEFAULT, NoteStyle.Typeface.UNIFORM.next());
        for (NoteStyle.Typeface typeface : NoteStyle.Typeface.values()) {
            assertEquals(typeface, NoteStyle.Typeface.parse(typeface.serializedName()));
        }
        assertEquals(NoteStyle.Typeface.DEFAULT, NoteStyle.Typeface.parse("comic_sans"));
    }

    @Test
    void typefacesAreAppendedSoOrdinalsNeverMove() {
        assertEquals(List.of(NoteStyle.Typeface.DEFAULT, NoteStyle.Typeface.UNIFORM),
                List.of(NoteStyle.Typeface.values()));
    }

    @Test
    void everyEditKeepsTheStyle() {
        NoteStyle style = NoteStyle.PLAIN.withBold(true).withShadow(true);
        NoteContent note = NoteText.parse("# T\n[ ] a\n[x] b", false, false).withStyle(style).withSize(NoteSize.LARGE);
        assertEquals(style, note.style());
        assertEquals(style, note.withChecklist(true).style());
        assertEquals(style, note.withoutDone().style());
        assertEquals(style, note.toggle(0).style());
        assertEquals(style, note.sanitized().style());
        assertEquals(NoteSize.LARGE, note.withStyle(NoteStyle.PLAIN).size());
    }
}

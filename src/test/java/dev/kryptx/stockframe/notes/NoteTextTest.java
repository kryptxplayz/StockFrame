package dev.kryptx.stockframe.notes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class NoteTextTest {

    private static NoteContent.Line line(boolean todo, boolean checked, int color, String text) {
        return new NoteContent.Line(todo, checked, color, text);
    }

    @Test
    void parsesTitleTodosColoursAndText() {
        NoteContent content = NoteText.parse("""
                # &6Oritech Room
                &a[ ] Restock fluxite
                [x] Fix the reactor
                Just a note
                [ ] &cUrgent
                """, false);
        assertEquals("Oritech Room", content.title());
        assertEquals(6, content.titleColor());
        assertEquals(List.of(
                line(true, false, 10, "Restock fluxite"),
                line(true, true, 15, "Fix the reactor"),
                line(false, false, 15, "Just a note"),
                line(true, false, 12, "Urgent")), content.lines());
    }

    @Test
    void onlyTheFirstHashLineIsTheTitle() {
        NoteContent content = NoteText.parse("# One\n# Two", false);
        assertEquals("One", content.title());
        assertEquals(List.of(line(false, false, 15, "# Two")), content.lines());
    }

    @Test
    void blankLinesInsideAreKeptTrailingOnesDropped() {
        NoteContent content = NoteText.parse("a\n\nb\n\n\n", false);
        assertEquals(List.of(line(false, false, 15, "a"), line(false, false, 15, ""), line(false, false, 15, "b")), content.lines());
    }

    @Test
    void roundTripsThroughTheEditorFormat() {
        NoteContent original = NoteText.parse("# &bBase\n&e[ ] Iron\n[x] &cCopper\nplain\n\n[ ] last", true);
        NoteContent again = NoteText.parse(NoteText.format(original), true);
        assertEquals(original, again);
        assertTrue(again.centered());
    }

    @Test
    void limitsAreEnforcedByCuttingNeverByRejecting() {
        String longLine = "x".repeat(200);
        StringBuilder text = new StringBuilder("# " + longLine + "\n");
        for (int i = 0; i < 50; i++) {
            text.append("[ ] ").append(longLine).append('\n');
        }
        NoteContent content = NoteText.parse(text.toString(), false);
        assertEquals(NoteContent.MAX_TITLE_LENGTH, content.title().length());
        assertEquals(NoteContent.MAX_LINES, content.lines().size());
        assertEquals(NoteContent.MAX_LINE_LENGTH, content.lines().get(0).text().length());
    }

    @Test
    void sanitizedStripsFormattingCodesAndBadColours() {
        NoteContent dirty = new NoteContent("§kTitle", 99, false, List.of(line(false, true, -4, "a§lb")));
        NoteContent clean = dirty.sanitized();
        assertEquals("kTitle", clean.title());
        assertEquals(NoteContent.DEFAULT_COLOR, clean.titleColor());
        assertEquals(line(false, false, NoteContent.DEFAULT_COLOR, "alb"), clean.lines().get(0)); // plain text cannot be "checked"
    }

    @Test
    void toggleOnlyFlipsTodoLines() {
        NoteContent content = NoteText.parse("[ ] a\nplain", false);
        assertTrue(content.toggle(0).lines().get(0).checked());
        assertFalse(content.toggle(0).toggle(0).lines().get(0).checked());
        assertEquals(content, content.toggle(1)); // plain text: unchanged
        assertEquals(content, content.toggle(7)); // out of range: unchanged
    }
}

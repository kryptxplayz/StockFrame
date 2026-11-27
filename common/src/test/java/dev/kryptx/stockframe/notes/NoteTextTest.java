package dev.kryptx.stockframe.notes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class NoteTextTest {

    /** No colour code: drawn in the screen's text colour. */
    private static final int D = NoteContent.DEFAULT_COLOR;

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
                """, false, false);
        assertEquals("Oritech Room", content.title());
        assertEquals(6, content.titleColor());
        assertEquals(List.of(
                line(true, false, 10, "Restock fluxite"),
                line(true, true, D, "Fix the reactor"),
                line(false, false, D, "Just a note"),
                line(true, false, 12, "Urgent")), content.lines());
    }

    @Test
    void anExplicitWhiteCodeIsNotTheDefault() {
        // Phase G2: uncoded text takes the screen's text colour, "&f" stays white, and both survive a re-format.
        NoteContent content = NoteText.parse("# Title\n&fWhite\nPlain\n&eYellow", false, false);
        assertEquals(D, content.titleColor());
        assertEquals(List.of(line(false, false, 15, "White"), line(false, false, D, "Plain"), line(false, false, 14, "Yellow")),
                content.lines());
        assertEquals("# Title\n&fWhite\nPlain\n&eYellow\n", NoteText.format(content));
        assertEquals(0xFF123456, NoteColors.argb(D, 0xFF123456));
        assertEquals(0xFFFFFFFF, NoteColors.argb(15, 0xFF123456));
        assertEquals(0xFFFFFFFF, NoteColors.argb(D)); // no screen colour given: white, as before
        assertEquals(D, NoteColors.clamp(99));
    }

    @Test
    void checklistModeMakesEveryLineATodoWithoutMarkers() {
        // The friendly way: tick "Checklist" and type one item per line.
        NoteContent content = NoteText.parse("# Shopping\nGlass\n&eIron\n[x] Coal\n\nSand", false, true);
        assertTrue(content.checklist());
        assertEquals(List.of(
                line(true, false, D, "Glass"),
                line(true, false, 14, "Iron"),
                line(true, true, D, "Coal"),
                line(false, false, D, ""),       // blank lines stay spacing, not empty items
                line(true, false, D, "Sand")), content.lines());
    }

    @Test
    void checklistModeFormatsWithoutOpenMarkers() {
        NoteContent content = NoteText.parse("Glass\n[x] Coal", false, true);
        assertEquals("Glass\n[x] Coal\n", NoteText.format(content));
    }

    @Test
    void switchingChecklistOnAndOffKeepsEveryItem() {
        // The editor re-formats its text when the switch flips: items must neither appear nor disappear.
        NoteContent plain = NoteText.parse("[ ] Glass\n[x] Coal", false, false);
        String on = NoteText.format(plain.withChecklist(true));
        assertEquals("Glass\n[x] Coal\n", on);
        NoteContent back = NoteText.parse(on, false, true).withChecklist(false);
        assertEquals("[ ] Glass\n[x] Coal\n", NoteText.format(back));
    }

    @Test
    void emptyTodoLinesAreDropped() {
        // A fresh "+ Add to-do" line that was never filled in must not become an empty checkbox.
        NoteContent content = NoteText.parse("[ ] Glass\n[ ] \n[ ]", false, false);
        assertEquals(List.of(line(true, false, D, "Glass")), content.lines());
    }

    @Test
    void withoutDoneClearsTickedItemsOnly() {
        NoteContent content = NoteText.parse("[ ] a\n[x] b\nplain\n[x] c", false, false).withoutDone();
        assertEquals(List.of(line(true, false, D, "a"), line(false, false, D, "plain")), content.lines());
    }

    @Test
    void onlyTheFirstHashLineIsTheTitle() {
        NoteContent content = NoteText.parse("# One\n# Two", false, false);
        assertEquals("One", content.title());
        assertEquals(List.of(line(false, false, D, "# Two")), content.lines());
    }

    @Test
    void blankLinesInsideAreKeptTrailingOnesDropped() {
        NoteContent content = NoteText.parse("a\n\nb\n\n\n", false, false);
        assertEquals(List.of(line(false, false, D, "a"), line(false, false, D, ""), line(false, false, D, "b")), content.lines());
    }

    @Test
    void roundTripsThroughTheEditorFormatInBothModes() {
        for (boolean checklist : new boolean[] {false, true}) {
            NoteContent original = NoteText.parse("# &bBase\n&e[ ] Iron\n[x] &cCopper\nplain\n\n[ ] last", true, checklist);
            NoteContent again = NoteText.parse(NoteText.format(original), true, checklist);
            assertEquals(original, again, "checklist=" + checklist);
            assertTrue(again.centered());
        }
    }

    @Test
    void limitsAreEnforcedByCuttingNeverByRejecting() {
        String longLine = "x".repeat(200);
        StringBuilder text = new StringBuilder("# " + longLine + "\n");
        for (int i = 0; i < 50; i++) {
            text.append("[ ] ").append(longLine).append('\n');
        }
        NoteContent content = NoteText.parse(text.toString(), false, false);
        assertEquals(NoteContent.MAX_TITLE_LENGTH, content.title().length());
        assertEquals(NoteContent.MAX_LINES, content.lines().size());
        assertEquals(NoteContent.MAX_LINE_LENGTH, content.lines().get(0).text().length());
    }

    @Test
    void sanitizedStripsFormattingCodesAndBadColours() {
        NoteContent dirty = new NoteContent("§kTitle", 99, false, false, List.of(line(false, true, -4, "a§lb")));
        NoteContent clean = dirty.sanitized();
        assertEquals("kTitle", clean.title());
        assertEquals(NoteContent.DEFAULT_COLOR, clean.titleColor());
        assertEquals(line(false, false, NoteContent.DEFAULT_COLOR, "alb"), clean.lines().get(0)); // plain text cannot be "checked"
    }

    @Test
    void toggleOnlyFlipsTodoLines() {
        NoteContent content = NoteText.parse("[ ] a\nplain", false, false);
        assertTrue(content.toggle(0).lines().get(0).checked());
        assertFalse(content.toggle(0).toggle(0).lines().get(0).checked());
        assertEquals(content, content.toggle(1)); // plain text: unchanged
        assertEquals(content, content.toggle(7)); // out of range: unchanged
    }
}

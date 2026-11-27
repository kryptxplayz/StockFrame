package dev.kryptx.stockframe.notes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class NoteSizeTest {

    @Test
    void fitIsTheDefaultAndHasNoLimit() {
        assertEquals(NoteSize.FIT, NoteContent.EMPTY.size());
        assertEquals(NoteSize.FIT, NoteText.parse("# Sign", true, false).size());
        assertTrue(Float.isInfinite(NoteSize.FIT.maxRowHeight()));
    }

    @Test
    void stepsAreRowsPerBlock() {
        assertEquals(1F / 8F, NoteSize.SMALL.maxRowHeight());
        assertEquals(1F / 4F, NoteSize.MEDIUM.maxRowHeight());
        assertEquals(1F / 2F, NoteSize.LARGE.maxRowHeight());
        assertEquals(1F, NoteSize.HUGE.maxRowHeight());
    }

    @Test
    void theButtonCyclesThroughEverySize() {
        assertEquals(NoteSize.SMALL, NoteSize.FIT.next());
        assertEquals(NoteSize.HUGE, NoteSize.LARGE.next());
        assertEquals(NoteSize.FIT, NoteSize.HUGE.next());
    }

    @Test
    void savedByNameUnknownReadsAsFit() {
        for (NoteSize size : NoteSize.values()) {
            assertEquals(size, NoteSize.parse(size.serializedName()));
        }
        assertEquals(NoteSize.LARGE, NoteSize.parse("LARGE"));
        assertEquals(NoteSize.FIT, NoteSize.parse("gigantic"));
    }

    @Test
    void appendedSoOrdinalsNeverMove() {
        // Packets send the ordinal: inserting a size would change other players' boards.
        assertEquals(List.of(NoteSize.FIT, NoteSize.SMALL, NoteSize.MEDIUM, NoteSize.LARGE, NoteSize.HUGE),
                List.of(NoteSize.values()));
    }

    @Test
    void everyEditKeepsTheSize() {
        NoteContent large = NoteText.parse("# T\n[ ] a\n[x] b", false, false).withSize(NoteSize.LARGE);
        assertEquals(NoteSize.LARGE, large.withChecklist(true).size());
        assertEquals(NoteSize.LARGE, large.withoutDone().size());
        assertEquals(NoteSize.LARGE, large.toggle(0).size());
        assertEquals(NoteSize.LARGE, large.sanitized().size());
    }
}

package dev.kryptx.drawerscreen.block;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.kryptx.drawerscreen.block.RectanglePacker.Rect;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The screen-merging rules. Coordinates: u to the right, v DOWN (row 0 is the top). */
class RectanglePackerTest {

    private static List<int[]> grid(int width, int height) {
        List<int[]> cells = new ArrayList<>();
        for (int v = 0; v < height; v++) {
            for (int u = 0; u < width; u++) {
                cells.add(new int[] {u, v});
            }
        }
        return cells;
    }

    private static List<int[]> without(List<int[]> cells, int u, int v) {
        List<int[]> rest = new ArrayList<>(cells);
        rest.removeIf(c -> c[0] == u && c[1] == v);
        return rest;
    }

    @Test
    void aFullWallIsOneScreen() {
        assertEquals(List.of(new Rect(0, 0, 7, 5)), RectanglePacker.pack(grid(7, 5), 16));
    }

    @Test
    void aSingleMonitorIsOneScreen() {
        assertEquals(List.of(new Rect(3, 4, 1, 1)), RectanglePacker.pack(List.of(new int[] {3, 4}), 16));
    }

    @Test
    void anLShapeIsTwoScreens() {
        // ###
        // #
        // #
        List<int[]> cells = List.of(new int[] {0, 0}, new int[] {1, 0}, new int[] {2, 0}, new int[] {0, 1}, new int[] {0, 2});
        assertEquals(List.of(new Rect(0, 0, 3, 1), new Rect(0, 1, 1, 2)), RectanglePacker.pack(cells, 16));
    }

    @Test
    void aHoleInTheMiddleOfA7x5SplitsItAsSeenInGame() {
        // Matches the m2 screenshot: a 7x2 on top, two 3x3 beside the hole, a 1x2 under it.
        List<Rect> rects = RectanglePacker.pack(without(grid(7, 5), 3, 2), 16);
        assertEquals(List.of(
                new Rect(0, 0, 7, 2),
                new Rect(0, 2, 3, 3),
                new Rect(4, 2, 3, 3),
                new Rect(3, 3, 1, 2)), rects);
    }

    @Test
    void screensAreCappedAtTheMaximumSize() {
        assertEquals(List.of(new Rect(0, 0, 16, 1), new Rect(16, 0, 4, 1)), RectanglePacker.pack(grid(20, 1), 16));
        assertEquals(List.of(new Rect(0, 0, 4, 4), new Rect(0, 4, 4, 1)), RectanglePacker.pack(grid(4, 5), 4));
    }

    @Test
    void everyCellIsCoveredExactlyOnce() {
        // A plus shape plus a stray cell: whatever the split, no cell may be lost or doubled.
        List<int[]> cells = new ArrayList<>(List.of(
                new int[] {1, 0}, new int[] {0, 1}, new int[] {1, 1}, new int[] {2, 1}, new int[] {1, 2}, new int[] {5, 5}));
        int covered = RectanglePacker.pack(cells, 16).stream().mapToInt(r -> r.width() * r.height()).sum();
        assertEquals(cells.size(), covered);
    }
}

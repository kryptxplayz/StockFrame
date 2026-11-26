package dev.kryptx.drawerscreen.block;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Splits a set of grid cells into rectangles, greedily: take the top-left free cell, extend right as far as possible,
 * then extend down while the whole row is free. A full rectangle therefore stays one rectangle; odd shapes become a
 * few. Pure Java (no Minecraft classes) so the screen-merging rules are unit-tested directly.
 *
 * <p>Coordinates: {@code u} grows to the right, {@code v} grows DOWN (row 0 is the top).
 */
public final class RectanglePacker {

    /** A packed rectangle: top-left cell (u, v), width and height in cells. */
    public record Rect(int u, int v, int width, int height) {}

    private RectanglePacker() {}

    public static List<Rect> pack(Collection<int[]> cells, int maxSize) {
        Set<Long> present = new HashSet<>();
        List<int[]> order = new ArrayList<>(cells);
        for (int[] cell : cells) {
            present.add(key(cell[0], cell[1]));
        }
        order.sort(Comparator.<int[]>comparingInt(c -> c[1]).thenComparingInt(c -> c[0]));

        Set<Long> taken = new HashSet<>();
        List<Rect> rects = new ArrayList<>();
        for (int[] cell : order) {
            int u = cell[0];
            int v = cell[1];
            if (taken.contains(key(u, v))) {
                continue;
            }
            int width = 1;
            while (width < maxSize && free(present, taken, u + width, v)) {
                width++;
            }
            int height = 1;
            grow:
            while (height < maxSize) {
                for (int dx = 0; dx < width; dx++) {
                    if (!free(present, taken, u + dx, v + height)) {
                        break grow;
                    }
                }
                height++;
            }
            for (int dy = 0; dy < height; dy++) {
                for (int dx = 0; dx < width; dx++) {
                    taken.add(key(u + dx, v + dy));
                }
            }
            rects.add(new Rect(u, v, width, height));
        }
        return rects;
    }

    private static boolean free(Set<Long> present, Set<Long> taken, int u, int v) {
        long k = key(u, v);
        return present.contains(k) && !taken.contains(k);
    }

    private static long key(int u, int v) {
        return ((long) u << 32) | (v & 0xFFFFFFFFL);
    }
}

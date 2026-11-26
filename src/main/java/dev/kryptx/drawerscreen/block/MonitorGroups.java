package dev.kryptx.drawerscreen.block;

import dev.kryptx.drawerscreen.storage.SelectedItem;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Joins touching monitors into rectangular screens (server side).
 *
 * <p>Monitors connect when they face the same way and touch on the screen plane (left, right, up, down as seen from
 * the front). A connected cluster is split into rectangles greedily: take the top-left free monitor, extend right as far
 * as possible, then extend down while the whole row is free. A full rectangle therefore always becomes one screen, and
 * odd shapes (an L, a plus) become a few rectangles. Each rectangle's top-left monitor is its origin: it holds the
 * data and draws the whole screen. A screen keeps the link and item picks of its origin, or of its first configured
 * member, so merging onto a configured screen keeps the setup and breaking a screen leaves every piece configured.
 */
public final class MonitorGroups {

    /** Largest screen in either direction, in blocks. */
    public static final int MAX_SIZE = 16;
    /** Safety cap on how many monitors one regroup will walk. */
    private static final int MAX_CLUSTER = 1024;

    private MonitorGroups() {}

    /** The direction that is "right" for someone looking at the front of a monitor facing {@code facing}. */
    public static Direction screenRight(Direction facing) {
        return facing.getCounterClockWise();
    }

    /** After a monitor is removed: regroup every cluster it used to touch (removal can split one screen into several). */
    public static void afterRemoval(Level level, BlockPos removed, Direction facing) {
        Set<BlockPos> done = new HashSet<>();
        for (BlockPos neighbour : planeNeighbours(removed, facing)) {
            if (!done.contains(neighbour) && isMonitor(level, neighbour, facing)) {
                done.addAll(regroup(level, neighbour, facing));
            }
        }
    }

    /** Recomputes the screens of the cluster containing {@code start}. Returns the cluster's positions. */
    public static Set<BlockPos> regroup(Level level, BlockPos start, Direction facing) {
        Set<BlockPos> cluster = cluster(level, start, facing);
        Direction right = screenRight(facing);

        // Screen-plane coordinates relative to start: u grows to the right, v grows downwards.
        Map<Long, BlockPos> cells = new HashMap<>();
        List<int[]> order = new ArrayList<>();
        for (BlockPos pos : cluster) {
            int u = (pos.getX() - start.getX()) * right.getStepX() + (pos.getZ() - start.getZ()) * right.getStepZ();
            int v = start.getY() - pos.getY();
            cells.put(key(u, v), pos);
            order.add(new int[] {u, v});
        }
        order.sort(Comparator.<int[]>comparingInt(c -> c[1]).thenComparingInt(c -> c[0]));

        Set<Long> taken = new HashSet<>();
        for (int[] cell : order) {
            int u = cell[0];
            int v = cell[1];
            if (taken.contains(key(u, v))) {
                continue;
            }
            int width = 1;
            while (width < MAX_SIZE && free(cells, taken, u + width, v)) {
                width++;
            }
            int height = 1;
            grow:
            while (height < MAX_SIZE) {
                for (int dx = 0; dx < width; dx++) {
                    if (!free(cells, taken, u + dx, v + height)) {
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
            formScreen(level, cells.get(key(u, v)), facing, width, height);
        }
        return cluster;
    }

    /**
     * Makes the rectangle starting at {@code origin} one screen. The screen keeps the origin's link if it has one,
     * otherwise the first linked member's, so merging a new monitor onto a linked screen keeps the link and breaking a
     * screen apart leaves every piece linked.
     */
    private static void formScreen(Level level, BlockPos origin, Direction facing, int width, int height) {
        Direction right = screenRight(facing);
        BlockPos link = null;
        List<SelectedItem> picks = List.of();
        for (int dy = 0; dy < height; dy++) {
            for (int dx = 0; dx < width; dx++) {
                if (level.getBlockEntity(origin.relative(right, dx).below(dy)) instanceof DisplayMonitorBlockEntity monitor) {
                    // Row-major from the origin, so the origin's own link and picks win when it has them.
                    if (link == null) {
                        link = monitor.getLinkedPos();
                    }
                    if (picks.isEmpty()) {
                        picks = monitor.getSelection();
                    }
                }
            }
        }
        for (int dy = 0; dy < height; dy++) {
            for (int dx = 0; dx < width; dx++) {
                BlockPos pos = origin.relative(right, dx).below(dy);
                BlockState state = level.getBlockState(pos);
                if (!(state.getBlock() instanceof DisplayMonitorBlock)) {
                    continue;
                }
                BlockState connected = state
                        .setValue(DisplayMonitorBlock.UP, dy > 0)
                        .setValue(DisplayMonitorBlock.DOWN, dy < height - 1)
                        .setValue(DisplayMonitorBlock.LEFT, dx > 0)
                        .setValue(DisplayMonitorBlock.RIGHT, dx < width - 1);
                if (connected != state) {
                    // Clients only: no neighbour updates, so this never triggers another regroup.
                    level.setBlock(pos, connected, Block.UPDATE_CLIENTS);
                }
                if (level.getBlockEntity(pos) instanceof DisplayMonitorBlockEntity monitor) {
                    monitor.joinScreen(dx, dy, width, height, link, picks);
                }
            }
        }
    }

    private static Set<BlockPos> cluster(Level level, BlockPos start, Direction facing) {
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        seen.add(start);
        queue.add(start);
        while (!queue.isEmpty() && seen.size() < MAX_CLUSTER) {
            BlockPos pos = queue.poll();
            for (BlockPos next : planeNeighbours(pos, facing)) {
                if (!seen.contains(next) && isMonitor(level, next, facing)) {
                    seen.add(next);
                    queue.add(next);
                }
            }
        }
        return seen;
    }

    private static List<BlockPos> planeNeighbours(BlockPos pos, Direction facing) {
        Direction right = screenRight(facing);
        return List.of(pos.above(), pos.below(), pos.relative(right), pos.relative(right.getOpposite()));
    }

    private static boolean isMonitor(Level level, BlockPos pos, Direction facing) {
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof DisplayMonitorBlock && state.getValue(DisplayMonitorBlock.FACING) == facing;
    }

    private static boolean free(Map<Long, BlockPos> cells, Set<Long> taken, int u, int v) {
        long k = key(u, v);
        return cells.containsKey(k) && !taken.contains(k);
    }

    private static long key(int u, int v) {
        return ((long) u << 32) | (v & 0xFFFFFFFFL);
    }
}

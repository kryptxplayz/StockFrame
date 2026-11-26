package dev.kryptx.drawerscreen.block;

import dev.kryptx.drawerscreen.Config;
import dev.kryptx.drawerscreen.storage.CountStyle;
import dev.kryptx.drawerscreen.storage.SelectedItem;
import java.util.ArrayDeque;
import java.util.ArrayList;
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
 * the front). A connected cluster is split into rectangles by {@link RectanglePacker} (unit-tested): a full rectangle
 * always becomes one screen, odd shapes (an L, a plus) become a few. Each rectangle's top-left monitor is its origin:
 * it holds the data and draws the whole screen. A screen keeps the link, item picks and number style of its origin,
 * or of its first configured member, so merging onto a configured screen keeps the setup and breaking a screen leaves
 * every piece configured.
 */
public final class MonitorGroups {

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
        List<int[]> coords = new ArrayList<>();
        for (BlockPos pos : cluster) {
            int u = (pos.getX() - start.getX()) * right.getStepX() + (pos.getZ() - start.getZ()) * right.getStepZ();
            int v = start.getY() - pos.getY();
            cells.put(key(u, v), pos);
            coords.add(new int[] {u, v});
        }
        for (RectanglePacker.Rect rect : RectanglePacker.pack(coords, Config.maxScreenSize())) {
            formScreen(level, cells.get(key(rect.u(), rect.v())), facing, rect.width(), rect.height());
        }
        return cluster;
    }

    private static void formScreen(Level level, BlockPos origin, Direction facing, int width, int height) {
        Direction right = screenRight(facing);
        BlockPos link = null;
        List<SelectedItem> picks = List.of();
        CountStyle style = CountStyle.EXACT;
        for (int dy = 0; dy < height; dy++) {
            for (int dx = 0; dx < width; dx++) {
                if (level.getBlockEntity(origin.relative(right, dx).below(dy)) instanceof DisplayMonitorBlockEntity monitor) {
                    // Row-major from the origin, so the origin's own settings win when it has them.
                    if (link == null) {
                        link = monitor.getLinkedPos();
                    }
                    if (picks.isEmpty()) {
                        picks = monitor.getSelection();
                    }
                    if (style == CountStyle.EXACT) {
                        style = monitor.getCountStyle();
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
                    monitor.joinScreen(dx, dy, width, height, link, picks, style);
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

    private static long key(int u, int v) {
        return ((long) u << 32) | (v & 0xFFFFFFFFL);
    }
}

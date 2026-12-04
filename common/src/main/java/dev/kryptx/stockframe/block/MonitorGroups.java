package dev.kryptx.stockframe.block;

import dev.kryptx.stockframe.Config;
import dev.kryptx.stockframe.notes.NoteContent;
import dev.kryptx.stockframe.storage.CountStyle;
import dev.kryptx.stockframe.storage.SelectedItem;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Joins touching monitors into rectangular screens (server side), on walls, floors and ceilings alike.
 *
 * <p>Monitors connect when they are the same kind of block with the same {@link ScreenFrame} and touch on the screen
 * plane (left, right, up, down as the reader sees it). A connected cluster is split into rectangles by
 * {@link RectanglePacker} (unit-tested): a full rectangle always becomes one screen, odd shapes become a few. Each
 * rectangle's top-left monitor is its origin: it holds the data and draws the whole screen. A screen keeps the link,
 * item picks, number style, notes and colours of its origin, or of its first configured member, so merging onto a
 * configured screen keeps the setup and breaking a screen leaves every piece configured.
 */
public final class MonitorGroups {

    /** Safety cap on how many monitors one regroup will walk. */
    private static final int MAX_CLUSTER = 1024;

    private MonitorGroups() {}

    /** After a monitor is removed: regroup every cluster it used to touch (removal can split one screen into several). */
    public static void afterRemoval(Level level, BlockPos removed, BlockState removedState) {
        if (!(removedState.getBlock() instanceof AbstractScreenBlock block)) {
            return;
        }
        ScreenFrame frame = block.frame(removedState);
        Set<BlockPos> done = new HashSet<>();
        for (BlockPos neighbour : planeNeighbours(removed, frame)) {
            if (!done.contains(neighbour) && joins(level, neighbour, removedState)) {
                done.addAll(regroup(level, neighbour, level.getBlockState(neighbour)));
            }
        }
    }

    /** Recomputes the screens of the cluster containing {@code start}. Returns the cluster's positions. */
    public static Set<BlockPos> regroup(Level level, BlockPos start, BlockState startState) {
        if (!(startState.getBlock() instanceof AbstractScreenBlock block)) {
            return Set.of();
        }
        ScreenFrame frame = block.frame(startState);
        Set<BlockPos> cluster = cluster(level, start, startState, frame);

        // Screen-plane coordinates relative to start: column grows to the right, row grows downwards.
        Map<Long, BlockPos> cells = new HashMap<>();
        List<int[]> coords = new ArrayList<>();
        for (BlockPos pos : cluster) {
            int column = frame.column(start, pos);
            int row = frame.row(start, pos);
            cells.put(key(column, row), pos);
            coords.add(new int[] {column, row});
        }
        for (RectanglePacker.Rect rect : RectanglePacker.pack(coords, Config.maxScreenSize())) {
            formScreen(level, cells.get(key(rect.u(), rect.v())), frame, rect.width(), rect.height());
        }
        return cluster;
    }

    private static void formScreen(Level level, BlockPos origin, ScreenFrame frame, int width, int height) {
        BlockPos link = null;
        List<SelectedItem> picks = List.of();
        CountStyle style = CountStyle.EXACT;
        NoteContent notes = NoteContent.EMPTY;
        ScreenLook look = ScreenLook.DEFAULT_LOOK;
        for (int dy = 0; dy < height; dy++) {
            for (int dx = 0; dx < width; dx++) {
                if (level.getBlockEntity(frame.step(origin, dx, dy)) instanceof DisplayMonitorBlockEntity monitor) {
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
                    if (notes.isEmpty()) {
                        notes = monitor.getNotes();
                    }
                    if (look.isDefault()) {
                        look = monitor.getLook();
                    }
                }
            }
        }
        for (int dy = 0; dy < height; dy++) {
            for (int dx = 0; dx < width; dx++) {
                BlockPos pos = frame.step(origin, dx, dy);
                BlockState state = level.getBlockState(pos);
                if (!(state.getBlock() instanceof AbstractScreenBlock)) {
                    continue;
                }
                BlockState connected = state
                        .setValue(AbstractScreenBlock.UP, dy > 0)
                        .setValue(AbstractScreenBlock.DOWN, dy < height - 1)
                        .setValue(AbstractScreenBlock.LEFT, dx > 0)
                        .setValue(AbstractScreenBlock.RIGHT, dx < width - 1);
                if (connected != state) {
                    // Clients only: no neighbour updates, so this never triggers another regroup.
                    level.setBlock(pos, connected, Block.UPDATE_CLIENTS);
                }
                if (level.getBlockEntity(pos) instanceof DisplayMonitorBlockEntity monitor) {
                    monitor.joinScreen(dx, dy, width, height, link, picks, style, notes, look);
                }
            }
        }
    }

    private static Set<BlockPos> cluster(Level level, BlockPos start, BlockState startState, ScreenFrame frame) {
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        seen.add(start);
        queue.add(start);
        while (!queue.isEmpty() && seen.size() < MAX_CLUSTER) {
            BlockPos pos = queue.poll();
            for (BlockPos next : planeNeighbours(pos, frame)) {
                if (!seen.contains(next) && joins(level, next, startState)) {
                    seen.add(next);
                    queue.add(next);
                }
            }
        }
        return seen;
    }

    private static List<BlockPos> planeNeighbours(BlockPos pos, ScreenFrame frame) {
        return List.of(pos.relative(frame.top()), pos.relative(frame.top().getOpposite()),
                pos.relative(frame.right()), pos.relative(frame.right().getOpposite()));
    }

    /** True if the block at {@code pos} joins screens with a monitor in {@code like} (same kind, same frame). */
    private static boolean joins(Level level, BlockPos pos, BlockState like) {
        return like.getBlock() instanceof AbstractScreenBlock block && block.joinsWith(like, level.getBlockState(pos));
    }

    private static long key(int u, int v) {
        return ((long) u << 32) | (v & 0xFFFFFFFFL);
    }
}

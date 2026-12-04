package dev.kryptx.stockframe.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;

/**
 * Which way a screen faces and which way its text runs: {@code front} points out of the screen towards the viewer,
 * {@code top} is "up" on the screen, {@code right} is "right" for someone reading it. Wall monitors are front =
 * their facing, top = world up; flat panels can also lie on floors and ceilings.
 *
 * <p>Screen coordinates: column grows to the right, row grows DOWN (row 0 is the top), as everywhere in this mod.
 */
public record ScreenFrame(Direction front, Direction top, Direction right) {

    /** right = top x front, which is the reader's right hand for every orientation (walls, floors and ceilings). */
    public static ScreenFrame of(Direction front, Direction top) {
        Vec3i t = top.getNormal();
        Vec3i f = front.getNormal();
        // Two perpendicular unit axes cross to a unit axis; fromDelta is null only if top and front are not
        // perpendicular, which no block state allows (EAST keeps that impossible case harmless).
        Direction right = Direction.fromDelta(
                t.getY() * f.getZ() - t.getZ() * f.getY(),
                t.getZ() * f.getX() - t.getX() * f.getZ(),
                t.getX() * f.getY() - t.getY() * f.getX());
        return new ScreenFrame(front, top, right != null ? right : Direction.EAST);
    }

    /** The block {@code columns} to the right of and {@code rows} below {@code pos} on this screen's plane. */
    public BlockPos step(BlockPos pos, int columns, int rows) {
        return pos.relative(right, columns).relative(top, -rows);
    }

    /** Column of {@code pos} relative to {@code start} (positive = to the right). */
    public int column(BlockPos start, BlockPos pos) {
        return dot(pos.subtract(start), right);
    }

    /** Row of {@code pos} relative to {@code start} (positive = below). */
    public int row(BlockPos start, BlockPos pos) {
        return -dot(pos.subtract(start), top);
    }

    private static int dot(Vec3i delta, Direction direction) {
        Vec3i unit = direction.getNormal();
        return delta.getX() * unit.getX() + delta.getY() * unit.getY() + delta.getZ() * unit.getZ();
    }
}

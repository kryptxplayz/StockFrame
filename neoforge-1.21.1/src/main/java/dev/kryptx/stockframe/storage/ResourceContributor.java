package dev.kryptx.stockframe.storage;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/**
 * Reads EXTRA resources from an ordinary block, on top of the standard item, fluid and energy capabilities: Mekanism
 * chemicals (a chemical tank, or a machine's chemical tanks next to its energy). Unlike a {@link NetworkAdapter} it does
 * not replace the standard reading, it is merged into it. Each lives in its own compat package and is registered only
 * when its mod is installed.
 */
public interface ResourceContributor {

    /** True if the block at {@code pos} holds this reader's resources (the Monitor Linker then accepts it). */
    boolean handles(Level level, BlockPos pos);

    /** What the block holds of this reader's resources right now, or null if nothing. */
    StorageSnapshot read(Level level, BlockPos pos);
}

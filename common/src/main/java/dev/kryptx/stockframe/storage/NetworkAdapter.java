package dev.kryptx.stockframe.storage;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/**
 * Reads a whole storage NETWORK (AE2, Refined Storage...) from any block that belongs to it. Each adapter lives in its
 * own compat package and is only registered when its mod is installed, so the mod never requires any of them.
 *
 * <p>Adapters are asked BEFORE the standard capabilities: an ME Interface exposes its own few slots through the standard
 * item capability, but the player who links it wants the whole network.
 */
public interface NetworkAdapter {

    /** True if the block at {@code pos} belongs to this adapter's kind of network (the Monitor Linker accepts it). */
    boolean handles(Level level, BlockPos pos);

    /**
     * Everything the network holds right now. Called only when {@link #handles} is true. An empty snapshot is fine for
     * a network that is not formed or powered yet; null means "not mine after all" and falls through to the next reader.
     */
    StorageSnapshot read(Level level, BlockPos pos);
}

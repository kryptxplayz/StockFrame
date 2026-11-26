package dev.kryptx.stockframe.compat.ars;

import com.hollingsworth.arsnouveau.api.source.ISourceCap;
import com.hollingsworth.arsnouveau.api.source.ISourceTile;
import dev.kryptx.stockframe.storage.ResourceContributor;
import dev.kryptx.stockframe.storage.StorageSnapshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.BlockCapability;

/**
 * Ars Nouveau source from any block that holds it: Source Jars and the source machines. Source is one pool with a
 * capacity (a jar holds up to 10,000), so the screen shows it like energy: {@code 4,200 / 10,000 Source}. Merged into
 * the standard reading. Only loaded when Ars Nouveau is installed (see {@link ArsCompat}); reads only Ars's API package.
 */
final class ArsSourceReader implements ResourceContributor {

    /**
     * Ars's source block capability. Its holder ({@code com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry})
     * is not API; NeoForge hands back the SAME capability for the same name and type, so asking by name
     * ("ars_nouveau:source", read from Ars Nouveau 5.13.1's bytecode) needs only API classes.
     */
    private static final BlockCapability<ISourceCap, Direction> SOURCE = BlockCapability.createSided(
            ResourceLocation.fromNamespaceAndPath("ars_nouveau", "source"), ISourceCap.class);

    @Override
    public boolean handles(Level level, BlockPos pos) {
        return find(level, pos) != null || level.getBlockEntity(pos) instanceof ISourceTile;
    }

    @Override
    public StorageSnapshot read(Level level, BlockPos pos) {
        ISourceCap source = find(level, pos);
        if (source != null) {
            return StorageSnapshot.ofSource(source.getSource(), source.getSourceCapacity());
        }
        // A source block that only implements Ars's older tile interface, without the capability.
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity instanceof ISourceTile tile) {
            return StorageSnapshot.ofSource(tile.getSource(), tile.getMaxSource());
        }
        return null;
    }

    /** The unsided view first, then the first side that answers (one pool: never sum sides). */
    private static ISourceCap find(Level level, BlockPos pos) {
        ISourceCap cap = level.getCapability(SOURCE, pos, null);
        if (cap != null) {
            return cap;
        }
        for (Direction side : Direction.values()) {
            cap = level.getCapability(SOURCE, pos, side);
            if (cap != null) {
                return cap;
            }
        }
        return null;
    }
}

package dev.kryptx.stockframe.compat.ars;

import com.hollingsworth.arsnouveau.api.source.ISourceTile;
import dev.kryptx.stockframe.storage.ResourceContributor;
import dev.kryptx.stockframe.storage.StorageSnapshot;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/**
 * Ars Nouveau source from any block that holds it: Source Jars and the source machines. Source is one pool with a
 * capacity (a jar holds up to 10,000), so the screen shows it like energy: {@code 4,200 / 10,000 Source}. Merged into
 * the standard reading. Only loaded when Ars Nouveau is installed (see {@link ArsCompat}); reads only Ars's API package.
 *
 * <p>Ars Nouveau 4.x (the 1.20.1 version) has no source capability yet: every source block implements the API
 * interface {@link ISourceTile}, which the newer versions' reader also falls back to.
 */
final class ArsSourceReader implements ResourceContributor {

    @Override
    public boolean handles(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof ISourceTile;
    }

    @Override
    public StorageSnapshot read(Level level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof ISourceTile tile) {
            return StorageSnapshot.ofSource(tile.getSource(), tile.getMaxSource());
        }
        return null;
    }
}

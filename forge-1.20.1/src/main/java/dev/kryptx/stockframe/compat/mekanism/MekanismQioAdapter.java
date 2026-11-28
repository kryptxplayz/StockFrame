package dev.kryptx.stockframe.compat.mekanism;

import dev.kryptx.stockframe.storage.NetworkAdapter;
import dev.kryptx.stockframe.storage.StorageSnapshot;
import java.util.HashMap;
import java.util.Map;
import mekanism.api.inventory.qio.IQIOComponent;
import mekanism.api.inventory.qio.IQIOFrequency;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/**
 * Mekanism QIO (Kryptx, 2026-11-28: a screen on his ATM10 QIO Dashboard read "Empty"). QIO keeps its items in a
 * FREQUENCY shared by every QIO block tuned to it, not behind the standard item capability. Link ANY QIO block
 * (dashboard, drive array, importer, exporter, redstone adapter) and the screen shows everything stored on its frequency.
 * A QIO block with no frequency set is not a network: the standard reading handles it. Only loaded when Mekanism is
 * installed (see {@link MekanismCompat}).
 */
final class MekanismQioAdapter implements NetworkAdapter {

    @Override
    public boolean handles(Level level, BlockPos pos) {
        return frequency(level, pos) != null;
    }

    @Override
    public StorageSnapshot read(Level level, BlockPos pos) {
        IQIOFrequency frequency = frequency(level, pos);
        if (frequency == null) {
            return null;
        }
        Map<Item, Long> items = new HashMap<>();
        frequency.forAllStored((stack, amount) -> {
            if (!stack.isEmpty() && amount > 0) {
                items.merge(stack.getItem(), amount, Long::sum);
            }
        });
        return new StorageSnapshot(items, Map.of(), false, 0, 0);
    }

    /** The frequency of the QIO block at pos, or null (not a QIO block, or none set). Server side. */
    private static IQIOFrequency frequency(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof IQIOComponent component ? component.getQIOFrequency() : null;
    }
}

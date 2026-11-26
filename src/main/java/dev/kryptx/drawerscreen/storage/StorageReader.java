package dev.kryptx.drawerscreen.storage;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;

/**
 * Reads item counts through NeoForge's standard item capability. A Functional Storage Storage Controller or
 * Controller Access Point exposes every connected drawer this way, and so do chests and most modded storage,
 * so the mod needs no compile-time dependency on any storage mod.
 */
public final class StorageReader {

    private StorageReader() {}

    /** The item storage at {@code pos}, trying the unsided view first, then each face. Null if there is none. */
    public static ResourceHandler<ItemResource> find(Level level, BlockPos pos) {
        ResourceHandler<ItemResource> handler = level.getCapability(Capabilities.Item.BLOCK, pos, null);
        if (handler != null) {
            return handler;
        }
        for (Direction side : Direction.values()) {
            handler = level.getCapability(Capabilities.Item.BLOCK, pos, side);
            if (handler != null) {
                return handler;
            }
        }
        return null;
    }

    /**
     * Totals per item across every slot (one drawer can be several slots; the same item in several drawers is
     * summed), largest first, capped at {@code max} rows. Item components are ignored: rows are per item type.
     */
    public static List<StockEntry> totals(ResourceHandler<ItemResource> handler, int max) {
        Map<Item, Long> totals = new HashMap<>();
        int size = handler.size();
        for (int index = 0; index < size; index++) {
            ItemResource resource = handler.getResource(index);
            if (resource.isEmpty()) {
                continue;
            }
            long amount = handler.getAmountAsLong(index);
            if (amount > 0) {
                totals.merge(resource.getItem(), amount, Long::sum);
            }
        }
        Comparator<StockEntry> largestFirst = Comparator.comparingLong(StockEntry::count).reversed();
        return totals.entrySet().stream()
                .map(entry -> new StockEntry(BuiltInRegistries.ITEM.getKey(entry.getKey()), entry.getValue()))
                .sorted(largestFirst.thenComparing(entry -> entry.item().toString()))
                .limit(max)
                .toList();
    }
}

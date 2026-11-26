package dev.kryptx.stockframe.storage;

import dev.kryptx.stockframe.StockFrame;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;

/**
 * Reads a storage block through NeoForge's STANDARD capabilities: items, fluids and energy. Anything that exposes them
 * works with no extra code: Functional Storage drawers and fluid drawers (via a Storage Controller or Controller Access
 * Point), Sophisticated Storage, chests, tanks, cauldrons, batteries and energy cells. Storage NETWORKS (AE2, Refined
 * Storage) and special resources (Mekanism chemicals, Ars Nouveau source) get dedicated adapters in later phases.
 */
public final class StorageReader {

    /** The id energy rows and picks use (energy has no registry entry of its own). */
    public static final Identifier ENERGY_ID = Identifier.fromNamespaceAndPath(StockFrame.MODID, "energy");

    /** Network adapters (AE2, Refined Storage...), registered at startup only for installed mods. */
    private static final List<NetworkAdapter> ADAPTERS = new CopyOnWriteArrayList<>();

    private StorageReader() {}

    public static void registerAdapter(NetworkAdapter adapter) {
        ADAPTERS.add(adapter);
    }

    /** True if the block is part of a known network or exposes items, fluids or energy: what the Linker accepts. */
    public static boolean hasAnyStorage(Level level, BlockPos pos) {
        for (NetworkAdapter adapter : ADAPTERS) {
            if (adapter.handles(level, pos)) {
                return true;
            }
        }
        return find(Capabilities.Item.BLOCK, level, pos) != null
                || find(Capabilities.Fluid.BLOCK, level, pos) != null
                || find(Capabilities.Energy.BLOCK, level, pos) != null;
    }

    /** Everything the block (or the network it belongs to) holds right now, or null if it has no storage at all. */
    public static StorageSnapshot read(Level level, BlockPos pos) {
        for (NetworkAdapter adapter : ADAPTERS) {
            if (adapter.handles(level, pos)) {
                StorageSnapshot snapshot = adapter.read(level, pos);
                if (snapshot != null) {
                    return snapshot;
                }
            }
        }
        ResourceHandler<ItemResource> items = find(Capabilities.Item.BLOCK, level, pos);
        ResourceHandler<FluidResource> fluids = find(Capabilities.Fluid.BLOCK, level, pos);
        EnergyHandler energy = find(Capabilities.Energy.BLOCK, level, pos);
        if (items == null && fluids == null && energy == null) {
            return null;
        }
        return new StorageSnapshot(
                items == null ? Map.of() : itemTotals(items),
                fluids == null ? Map.of() : fluidTotals(fluids),
                energy != null,
                energy == null ? 0 : energy.getAmountAsLong(),
                energy == null ? 0 : energy.getCapacityAsLong());
    }

    /** The unsided view first, then each face; null if the block has none. */
    private static <T> T find(BlockCapability<T, Direction> capability, Level level, BlockPos pos) {
        T handler = level.getCapability(capability, pos, null);
        if (handler != null) {
            return handler;
        }
        for (Direction side : Direction.values()) {
            handler = level.getCapability(capability, pos, side);
            if (handler != null) {
                return handler;
            }
        }
        return null;
    }

    /** Per item type across every slot (one drawer can be several slots; the same item in several drawers is summed). */
    private static Map<Item, Long> itemTotals(ResourceHandler<ItemResource> handler) {
        Map<Item, Long> totals = new HashMap<>();
        for (int index = 0; index < handler.size(); index++) {
            ItemResource resource = handler.getResource(index);
            long amount = handler.getAmountAsLong(index);
            if (!resource.isEmpty() && amount > 0) {
                totals.merge(resource.getItem(), amount, Long::sum);
            }
        }
        return totals;
    }

    /** Per fluid across every tank, in mB. */
    private static Map<Fluid, Long> fluidTotals(ResourceHandler<FluidResource> handler) {
        Map<Fluid, Long> totals = new HashMap<>();
        for (int index = 0; index < handler.size(); index++) {
            FluidResource resource = handler.getResource(index);
            long amount = handler.getAmountAsLong(index);
            if (!resource.isEmpty() && amount > 0) {
                totals.merge(resource.getFluid(), amount, Long::sum);
            }
        }
        return totals;
    }
}

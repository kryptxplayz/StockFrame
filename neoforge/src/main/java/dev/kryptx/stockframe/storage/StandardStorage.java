package dev.kryptx.stockframe.storage;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.VanillaContainerWrapper;

/** A block's STANDARD storage through NeoForge's capabilities: items, fluids and energy. Read only. */
public final class StandardStorage {

    private StandardStorage() {}

    /** True if the block exposes items (or is a plain container), fluids or energy. */
    public static boolean has(Level level, BlockPos pos) {
        return findItems(level, pos) != null
                || find(Capabilities.Fluid.BLOCK, level, pos) != null
                || find(Capabilities.Energy.BLOCK, level, pos) != null;
    }

    /** The block's items, fluids and energy, or null if it exposes none of them. */
    public static StorageSnapshot read(Level level, BlockPos pos) {
        ResourceHandler<ItemResource> items = findItems(level, pos);
        ResourceHandler<FluidResource> fluids = find(Capabilities.Fluid.BLOCK, level, pos);
        EnergyHandler energy = find(Capabilities.Energy.BLOCK, level, pos);
        return items == null && fluids == null && energy == null ? null : new StorageSnapshot(
                items == null ? Map.of() : itemTotals(items),
                fluids == null ? Map.of() : fluidTotals(fluids),
                energy != null,
                energy == null ? 0 : energy.getAmountAsLong(),
                energy == null ? 0 : energy.getCapacityAsLong());
    }

    /**
     * Items: the item capability (unsided first, then each face), else the slots of a plain vanilla container.
     * Some mods' chests are plain containers with NO item capability registered (Nautec's crates, found 2026-11-27:
     * the Linker opened the crate instead of recording it). Hoppers reach those through vanilla's Container; NeoForge's
     * capability lookup does not. They are read the way NeoForge wraps vanilla chests. Read only, never moved. A loot
     * container that was never opened fills its loot when first read, as it would for a hopper.
     */
    private static ResourceHandler<ItemResource> findItems(Level level, BlockPos pos) {
        ResourceHandler<ItemResource> handler = find(Capabilities.Item.BLOCK, level, pos);
        if (handler == null && level.getBlockEntity(pos) instanceof Container container) {
            handler = VanillaContainerWrapper.of(container);
        }
        return handler;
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

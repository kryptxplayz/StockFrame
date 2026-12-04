package dev.kryptx.stockframe.storage;

import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.item.InventoryStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;

/** A block's STANDARD storage through Fabric's Transfer API: items and fluids. Read only. */
public final class StandardStorage {

    private StandardStorage() {}

    /** True if the block exposes items (or is a plain container) or fluids. */
    public static boolean has(Level level, BlockPos pos) {
        return findItems(level, pos) != null || findFluids(level, pos) != null;
    }

    /**
     * The block's items and fluids, or null if it exposes neither. Energy has no Fabric API standard: it comes from a
     * contributor (Team Reborn Energy, when installed).
     */
    public static StorageSnapshot read(Level level, BlockPos pos) {
        Storage<ItemVariant> items = findItems(level, pos);
        Storage<FluidVariant> fluids = findFluids(level, pos);
        return items == null && fluids == null ? null : new StorageSnapshot(
                items == null ? Map.of() : itemTotals(items),
                fluids == null ? Map.of() : fluidTotals(fluids),
                false, 0, 0);
    }

    /**
     * Items. A plain container (a vanilla chest, or a mod's crate with nothing registered, like Nautec's) is read with
     * EVERY slot ({@link InventoryStorage} with no side, as Forge's unsided view). Anything else: Fabric's item lookup,
     * first side that answers (on 1.20.1 the lookup's side may not be null; a storage block answers the same on every
     * side). Read only, never moved. A loot container that was never opened fills its loot when first read.
     */
    private static Storage<ItemVariant> findItems(Level level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof Container container) {
            return InventoryStorage.of(container, null);
        }
        for (Direction side : Direction.values()) {
            Storage<ItemVariant> storage = ItemStorage.SIDED.find(level, pos, side);
            if (storage != null) {
                return storage;
            }
        }
        return null;
    }

    /** Fluids: Fabric's fluid lookup, first side that answers (summing sides would count the same tanks twice). */
    private static Storage<FluidVariant> findFluids(Level level, BlockPos pos) {
        for (Direction side : Direction.values()) {
            Storage<FluidVariant> storage = FluidStorage.SIDED.find(level, pos, side);
            if (storage != null) {
                return storage;
            }
        }
        return null;
    }

    /** Per item type across every view (one drawer can be several views; the same item in several drawers is summed). */
    private static Map<Item, Long> itemTotals(Storage<ItemVariant> storage) {
        Map<Item, Long> totals = new HashMap<>();
        for (StorageView<ItemVariant> view : storage) {
            if (!view.isResourceBlank() && view.getAmount() > 0) {
                totals.merge(view.getResource().getItem(), view.getAmount(), Long::sum);
            }
        }
        return totals;
    }

    /** Per fluid across every tank, in mB (Fabric counts droplets: 81,000 per bucket, so 81 per mB). */
    private static Map<Fluid, Long> fluidTotals(Storage<FluidVariant> storage) {
        Map<Fluid, Long> totals = new HashMap<>();
        long dropletsPerMb = FluidConstants.BUCKET / 1000;
        for (StorageView<FluidVariant> view : storage) {
            if (!view.isResourceBlank() && view.getAmount() > 0) {
                totals.merge(view.getResource().getFluid(), view.getAmount() / dropletsPerMb, Long::sum);
            }
        }
        return totals;
    }
}

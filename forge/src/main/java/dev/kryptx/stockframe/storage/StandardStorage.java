package dev.kryptx.stockframe.storage;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.wrapper.InvWrapper;

/** A block's STANDARD storage through Forge's capabilities: items, fluids and energy. Read only. */
public final class StandardStorage {

    private StandardStorage() {}

    /** True if the block exposes items (or is a plain container), fluids or energy. */
    public static boolean has(Level level, BlockPos pos) {
        return findItems(level, pos) != null
                || find(ForgeCapabilities.FLUID_HANDLER, level, pos) != null
                || find(ForgeCapabilities.ENERGY, level, pos) != null;
    }

    /** The block's items, fluids and energy, or null if it exposes none of them. */
    public static StorageSnapshot read(Level level, BlockPos pos) {
        IItemHandler items = findItems(level, pos);
        IFluidHandler fluids = find(ForgeCapabilities.FLUID_HANDLER, level, pos);
        IEnergyStorage energy = find(ForgeCapabilities.ENERGY, level, pos);
        return items == null && fluids == null && energy == null ? null : new StorageSnapshot(
                items == null ? Map.of() : itemTotals(items),
                fluids == null ? Map.of() : fluidTotals(fluids),
                energy != null,
                energy == null ? 0 : energy.getEnergyStored(),
                energy == null ? 0 : energy.getMaxEnergyStored());
    }

    /**
     * Items: the item capability (unsided first, then each face), else the slots of a plain vanilla container.
     * Some mods' chests are plain containers with NO item capability registered (Nautec's crates, found 2026-11-27:
     * the Linker opened the crate instead of recording it). Hoppers reach those through vanilla's Container; NeoForge's
     * capability lookup does not. They are read the way NeoForge wraps vanilla chests. Read only, never moved. A loot
     * container that was never opened fills its loot when first read, as it would for a hopper.
     */
    private static IItemHandler findItems(Level level, BlockPos pos) {
        IItemHandler handler = find(ForgeCapabilities.ITEM_HANDLER, level, pos);
        if (handler == null && level.getBlockEntity(pos) instanceof Container container) {
            handler = new InvWrapper(container);
        }
        return handler;
    }

    /** The unsided view first, then each face; null if the block has none (Forge 1.20.1: capabilities live on the BE). */
    private static <T> T find(Capability<T> capability, Level level, BlockPos pos) {
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity == null) {
            return null;
        }
        T handler = blockEntity.getCapability(capability, null).resolve().orElse(null);
        if (handler != null) {
            return handler;
        }
        for (Direction side : Direction.values()) {
            handler = blockEntity.getCapability(capability, side).resolve().orElse(null);
            if (handler != null) {
                return handler;
            }
        }
        return null;
    }

    /** Per item type across every slot (one drawer can be several slots; the same item in several drawers is summed). */
    private static Map<Item, Long> itemTotals(IItemHandler handler) {
        Map<Item, Long> totals = new HashMap<>();
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            ItemStack stack = handler.getStackInSlot(slot); // a drawer slot reports its whole count, above 64 too
            if (!stack.isEmpty()) {
                totals.merge(stack.getItem(), (long) stack.getCount(), Long::sum);
            }
        }
        return totals;
    }

    /** Per fluid across every tank, in mB. */
    private static Map<Fluid, Long> fluidTotals(IFluidHandler handler) {
        Map<Fluid, Long> totals = new HashMap<>();
        for (int tank = 0; tank < handler.getTanks(); tank++) {
            FluidStack stack = handler.getFluidInTank(tank);
            if (!stack.isEmpty()) {
                totals.merge(stack.getFluid(), (long) stack.getAmount(), Long::sum);
            }
        }
        return totals;
    }
}

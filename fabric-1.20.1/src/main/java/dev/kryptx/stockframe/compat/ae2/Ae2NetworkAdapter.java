package dev.kryptx.stockframe.compat.ae2;

import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IInWorldGridNodeHost;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import dev.kryptx.stockframe.storage.NetworkAdapter;
import dev.kryptx.stockframe.storage.StorageSnapshot;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;

/**
 * Applied Energistics 2: link ANY block of an ME network (controller, drive, interface, energy cell, cable) and the
 * screen reads the whole network's storage. Only loaded when AE2 is installed (see {@link Ae2Compat}).
 *
 * <p>Reads AE2's cached inventory, which AE2 keeps up to date itself, so a refresh is a cheap walk over a map. On
 * Fabric AE2 counts fluids in droplets ({@code AEFluidKey.AMOUNT_BUCKET == 81000}): converted to mB, like our fluid rows. Other key
 * types whose unit is "FE" (Applied Flux's energy in ME cells) become the energy row; that path is not covered by the
 * dev tests yet.
 */
final class Ae2NetworkAdapter implements NetworkAdapter {

    @Override
    public boolean handles(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof IInWorldGridNodeHost;
    }

    @Override
    public StorageSnapshot read(Level level, BlockPos pos) {
        IGrid grid = grid(level.getBlockEntity(pos));
        Map<Item, Long> items = new HashMap<>();
        Map<Fluid, Long> fluids = new HashMap<>();
        long fe = 0;
        boolean hasFe = false;
        if (grid != null) {
            KeyCounter inventory = grid.getStorageService().getCachedInventory();
            for (Object2LongMap.Entry<AEKey> entry : inventory) {
                AEKey key = entry.getKey();
                long amount = entry.getLongValue();
                if (amount <= 0) {
                    continue;
                }
                if (key instanceof AEItemKey itemKey) {
                    items.merge(itemKey.getItem(), amount, Long::sum);
                } else if (key instanceof AEFluidKey fluidKey) {
                    // AE2 on Fabric counts droplets (AMOUNT_BUCKET = 81,000); screens show mB.
                    fluids.merge(fluidKey.getFluid(), amount * 1000 / AEFluidKey.AMOUNT_BUCKET, Long::sum);
                } else if ("FE".equalsIgnoreCase(key.getType().getUnitSymbol())) {
                    fe += amount;
                    hasFe = true;
                }
            }
        }
        // Not formed / unpowered yet: an empty snapshot, so the screen says "Empty" rather than "No storage".
        return new StorageSnapshot(items, fluids, hasFe, fe, 0);
    }

    /**
     * The network behind a block. AE2 only hands out a node for a side it is EXPOSED on (asking with a null side returns
     * null for normal AE blocks, verified in IGridConnectedBlockEntity), so every side is tried; null stays first for
     * hosts that do answer it.
     */
    private static IGrid grid(BlockEntity blockEntity) {
        if (!(blockEntity instanceof IInWorldGridNodeHost host)) {
            return null;
        }
        IGridNode node = host.getGridNode(null);
        if (node == null) {
            for (Direction side : Direction.values()) {
                node = host.getGridNode(side);
                if (node != null) {
                    break;
                }
            }
        }
        return node == null ? null : node.getGrid();
    }
}

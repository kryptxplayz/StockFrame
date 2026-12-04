package dev.kryptx.stockframe.compat.rs;

import com.refinedmods.refinedstorage.api.network.Network;
import com.refinedmods.refinedstorage.api.network.energy.EnergyNetworkComponent;
import com.refinedmods.refinedstorage.api.network.node.NetworkNode;
import com.refinedmods.refinedstorage.api.network.storage.StorageNetworkComponent;
import com.refinedmods.refinedstorage.api.resource.ResourceAmount;
import com.refinedmods.refinedstorage.common.api.support.network.InWorldNetworkNodeContainer;
import com.refinedmods.refinedstorage.common.api.support.network.NetworkNodeContainerProvider;
import com.refinedmods.refinedstorage.common.support.resource.FluidResource;
import com.refinedmods.refinedstorage.common.support.resource.ItemResource;
import com.refinedmods.refinedstorage.fabric.api.RefinedStorageFabricApi;
import dev.kryptx.stockframe.storage.NetworkAdapter;
import dev.kryptx.stockframe.storage.StorageSnapshot;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.fabricmc.fabric.api.lookup.v1.block.BlockApiLookup;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;

/**
 * Refined Storage: link ANY block of an RS network (controller, storage block, disk drive, cable, grid...) and the
 * screen reads the whole network: every item and fluid, plus the network's energy (RS stores FE, with a capacity).
 * Only loaded when Refined Storage is installed (see {@link RsCompat}). On Fabric RS counts fluids in droplets (81,000
 * per bucket): converted to mB, like every other fluid row.
 */
final class RsNetworkAdapter implements NetworkAdapter {

    @Override
    public boolean handles(Level level, BlockPos pos) {
        return provider(level, pos) != null;
    }

    @Override
    public StorageSnapshot read(Level level, BlockPos pos) {
        Network network = network(provider(level, pos));
        Map<Item, Long> items = new HashMap<>();
        Map<Fluid, Long> fluids = new HashMap<>();
        boolean hasEnergy = false;
        long energy = 0;
        long capacity = 0;
        if (network != null) {
            StorageNetworkComponent storage = network.getComponent(StorageNetworkComponent.class);
            if (storage != null) {
                for (ResourceAmount entry : storage.getAll()) {
                    long amount = entry.amount();
                    if (amount <= 0) {
                        continue;
                    }
                    if (entry.resource() instanceof ItemResource item) {
                        items.merge(item.item(), amount, Long::sum);
                    } else if (entry.resource() instanceof FluidResource fluid) {
                        fluids.merge(fluid.fluid(), amount / (FluidConstants.BUCKET / 1000), Long::sum);
                    }
                }
            }
            EnergyNetworkComponent energyComponent = network.getComponent(EnergyNetworkComponent.class);
            if (energyComponent != null) {
                hasEnergy = true;
                energy = energyComponent.getStored();
                capacity = energyComponent.getCapacity();
            }
        }
        // Not connected to a network yet: an empty snapshot, so the screen says "Empty" rather than "No storage".
        return new StorageSnapshot(items, fluids, hasEnergy, energy, capacity);
    }

    /** RS exposes its network nodes through its own block API lookup; try the unsided view, then each side. */
    private static NetworkNodeContainerProvider provider(Level level, BlockPos pos) {
        BlockApiLookup<NetworkNodeContainerProvider, Direction> lookup =
                RefinedStorageFabricApi.INSTANCE.getNetworkNodeContainerProviderLookup();
        NetworkNodeContainerProvider provider = lookup.find(level, pos, null);
        if (provider != null) {
            return provider;
        }
        for (Direction side : Direction.values()) {
            provider = lookup.find(level, pos, side);
            if (provider != null) {
                return provider;
            }
        }
        return null;
    }

    private static Network network(NetworkNodeContainerProvider provider) {
        if (provider == null) {
            return null;
        }
        for (InWorldNetworkNodeContainer container : provider.getContainers()) {
            NetworkNode node = container.getNode();
            if (node != null && node.getNetwork() != null) {
                return node.getNetwork();
            }
        }
        return null;
    }
}

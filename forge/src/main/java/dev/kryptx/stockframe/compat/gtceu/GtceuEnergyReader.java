package dev.kryptx.stockframe.compat.gtceu;

import com.gregtechceu.gtceu.api.capability.IEnergyContainer;
import com.gregtechceu.gtceu.api.capability.IEnergyInfoProvider;
import com.gregtechceu.gtceu.api.capability.forge.GTCapability;
import dev.kryptx.stockframe.storage.ResourceContributor;
import dev.kryptx.stockframe.storage.StorageSnapshot;
import java.math.BigInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.capabilities.Capability;

/**
 * GregTech CEu energy, in EU: a machine's or battery buffer's energy container, or the energy info of a big multiblock
 * (the Power Substation reports its bank there, in numbers that can pass a long). Added on top of the standard reading
 * (a GregTech machine's items and fluids come through the normal capabilities). Only loaded when GregTech is installed
 * (see {@link GtceuCompat}).
 */
final class GtceuEnergyReader implements ResourceContributor {

    private static final BigInteger LONG_MAX = BigInteger.valueOf(Long.MAX_VALUE);

    @Override
    public boolean handles(Level level, BlockPos pos) {
        BlockEntity blockEntity = level.getBlockEntity(pos);
        return blockEntity != null && (find(blockEntity, GTCapability.CAPABILITY_ENERGY_INFO_PROVIDER) != null
                || find(blockEntity, GTCapability.CAPABILITY_ENERGY_CONTAINER) != null);
    }

    @Override
    public StorageSnapshot read(Level level, BlockPos pos) {
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity == null) {
            return null;
        }
        // The info provider first: a multiblock that has one reports its whole bank there; reading its hatches too
        // would count the same energy twice.
        IEnergyInfoProvider info = find(blockEntity, GTCapability.CAPABILITY_ENERGY_INFO_PROVIDER);
        if (info != null && info.getEnergyInfo() != null) {
            IEnergyInfoProvider.EnergyInfo energy = info.getEnergyInfo();
            return StorageSnapshot.ofEu(clamp(energy.stored()), clamp(energy.capacity()));
        }
        IEnergyContainer container = find(blockEntity, GTCapability.CAPABILITY_ENERGY_CONTAINER);
        if (container != null) {
            return StorageSnapshot.ofEu(container.getEnergyStored(), container.getEnergyCapacity());
        }
        return null;
    }

    private static long clamp(BigInteger value) {
        return value == null ? 0 : value.min(LONG_MAX).max(BigInteger.ZERO).longValue();
    }

    /** The unsided view first, then each face (GregTech exposes energy on its machines' sides). */
    private static <T> T find(BlockEntity blockEntity, Capability<T> capability) {
        T found = blockEntity.getCapability(capability, null).resolve().orElse(null);
        if (found != null) {
            return found;
        }
        for (Direction side : Direction.values()) {
            found = blockEntity.getCapability(capability, side).resolve().orElse(null);
            if (found != null) {
                return found;
            }
        }
        return null;
    }
}

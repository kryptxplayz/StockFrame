package dev.kryptx.stockframe.compat.energy;

import dev.kryptx.stockframe.storage.ResourceContributor;
import dev.kryptx.stockframe.storage.StorageSnapshot;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import team.reborn.energy.api.EnergyStorage;

/**
 * Energy from any block that exposes Team Reborn Energy: one pool with a capacity, shown like FE on the other loaders
 * (Team Reborn's unit is the same size). Added on top of the item and fluid reading. Only loaded when the API is
 * installed (see {@link TrEnergyCompat}).
 */
final class TrEnergyReader implements ResourceContributor {

    @Override
    public boolean handles(Level level, BlockPos pos) {
        return find(level, pos) != null;
    }

    @Override
    public StorageSnapshot read(Level level, BlockPos pos) {
        EnergyStorage energy = find(level, pos);
        return energy == null ? null : new StorageSnapshot(Map.of(), Map.of(), true, energy.getAmount(), energy.getCapacity());
    }

    /** The first side that answers (one pool: summing sides would count it several times). */
    private static EnergyStorage find(Level level, BlockPos pos) {
        for (Direction side : Direction.values()) {
            EnergyStorage energy = EnergyStorage.SIDED.find(level, pos, side);
            if (energy != null) {
                return energy;
            }
        }
        return null;
    }
}

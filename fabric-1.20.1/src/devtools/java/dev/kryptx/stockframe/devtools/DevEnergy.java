package dev.kryptx.stockframe.devtools;

import team.reborn.energy.api.EnergyStorage;
import team.reborn.energy.api.base.SimpleEnergyStorage;

/**
 * DEV ONLY. The dev storage's energy (1,234,567 / 5,000,000, as on the other loaders) through Team Reborn Energy. Its
 * own class, reached only when that API is loaded, so a dev run without it never links a Team Reborn type.
 */
final class DevEnergy {

    private DevEnergy() {}

    static void register() {
        SimpleEnergyStorage energy = new SimpleEnergyStorage(5_000_000, 0, 0);
        energy.amount = 1_234_567;
        EnergyStorage.SIDED.registerForBlocks((level, pos, state, blockEntity, side) -> energy, DevBlocks.DEV_STORAGE);
    }
}

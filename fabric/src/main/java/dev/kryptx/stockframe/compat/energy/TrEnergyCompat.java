package dev.kryptx.stockframe.compat.energy;

import dev.kryptx.stockframe.StockFrame;
import dev.kryptx.stockframe.storage.StorageReader;

/**
 * Entry point for Team Reborn Energy, Fabric's common energy API (Fabric API has none; Tech Reborn, AE2 and most Fabric
 * tech mods use it, many bundle it). {@link StockFrame} calls {@link #register()} only when it is loaded.
 */
public final class TrEnergyCompat {

    public static final String MOD_ID = "team_reborn_energy";

    private TrEnergyCompat() {}

    public static void register() {
        StorageReader.registerContributor(new TrEnergyReader());
        StockFrame.LOGGER.info("[{}] Team Reborn Energy found: screens can show energy", StockFrame.MODID);
    }
}

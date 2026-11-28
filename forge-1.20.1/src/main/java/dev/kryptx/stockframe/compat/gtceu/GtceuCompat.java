package dev.kryptx.stockframe.compat.gtceu;

import dev.kryptx.stockframe.StockFrame;
import dev.kryptx.stockframe.storage.StorageReader;

/**
 * Entry point for the GregTech CEu integration. {@link StockFrame} calls {@link #register()} only after checking that
 * GregTech is loaded, so no GregTech class is ever touched on a game without it.
 */
public final class GtceuCompat {

    public static final String MOD_ID = StorageReader.GTCEU;

    private GtceuCompat() {}

    public static void register() {
        StorageReader.registerContributor(new GtceuEnergyReader());
        StockFrame.LOGGER.info("[{}] GregTech CEu found: screens can show EU", StockFrame.MODID);
    }
}

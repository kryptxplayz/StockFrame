package dev.kryptx.stockframe.compat.ae2;

import dev.kryptx.stockframe.StockFrame;
import dev.kryptx.stockframe.StockFrameFabric;
import dev.kryptx.stockframe.storage.StorageReader;

/**
 * Entry point for the AE2 integration. {@link StockFrameFabric} calls {@link #register()} only after checking that AE2
 * is loaded, so no AE2 class is ever touched on a game without AE2. One per loader: each names its own loader's
 * Ae2NetworkAdapter.
 */
public final class Ae2Compat {

    public static final String MOD_ID = "ae2";

    private Ae2Compat() {}

    public static void register() {
        StorageReader.registerAdapter(new Ae2NetworkAdapter());
        StockFrame.LOGGER.info("[{}] AE2 found: screens can read whole ME networks", StockFrame.MODID);
    }
}

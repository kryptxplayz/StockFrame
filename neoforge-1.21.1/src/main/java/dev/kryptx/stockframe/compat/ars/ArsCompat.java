package dev.kryptx.stockframe.compat.ars;

import dev.kryptx.stockframe.StockFrame;
import dev.kryptx.stockframe.storage.StorageReader;

/**
 * Entry point for the Ars Nouveau integration (1.21.1 only: Ars has no 26.x release). {@link StockFrame} calls
 * {@link #register()} only after checking that Ars Nouveau is loaded, so no Ars class is ever touched without it.
 */
public final class ArsCompat {

    public static final String MOD_ID = StorageReader.ARS_NOUVEAU;

    private ArsCompat() {}

    public static void register() {
        StorageReader.registerContributor(new ArsSourceReader());
        StockFrame.LOGGER.info("[{}] Ars Nouveau found: screens can show source", StockFrame.MODID);
    }
}

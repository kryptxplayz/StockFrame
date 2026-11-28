package dev.kryptx.stockframe.compat.mekanism;

import dev.kryptx.stockframe.StockFrame;
import dev.kryptx.stockframe.storage.StorageReader;

/**
 * Entry point for the Mekanism integration (1.21.1 only: Mekanism has no 26.x release). {@link StockFrame} calls
 * {@link #register()} only after checking that Mekanism is loaded, so no Mekanism class is ever touched without it.
 */
public final class MekanismCompat {

    public static final String MOD_ID = "mekanism";

    private MekanismCompat() {}

    public static void register() {
        StorageReader.registerContributor(new MekanismChemicalReader());
        StorageReader.registerAdapter(new MekanismQioAdapter()); // QIO: a whole frequency from any QIO block
        StockFrame.LOGGER.info("[{}] Mekanism found: screens can show chemicals and QIO storage", StockFrame.MODID);
    }
}

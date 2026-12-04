package dev.kryptx.stockframe.compat.rs;

import dev.kryptx.stockframe.StockFrame;
import dev.kryptx.stockframe.StockFrameNeoForge;
import dev.kryptx.stockframe.storage.StorageReader;

/**
 * Entry point for the Refined Storage integration. {@link StockFrameNeoForge} calls {@link #register()} only after
 * checking that Refined Storage is loaded, so no RS class is ever touched on a game without it. One per loader: each
 * names its own loader's RsNetworkAdapter.
 */
public final class RsCompat {

    public static final String MOD_ID = "refinedstorage";

    private RsCompat() {}

    public static void register() {
        StorageReader.registerAdapter(new RsNetworkAdapter());
        StockFrame.LOGGER.info("[{}] Refined Storage found: screens can read whole RS networks", StockFrame.MODID);
    }
}

package dev.kryptx.stockframe;

import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

/**
 * The mod id and log, for the code both loaders share. The loaders' own entry points are StockFrameNeoForge and
 * StockFrameFabric; client-only setup lives in client.StockFrameClient on each loader.
 */
public final class StockFrame {

    /** Final mod id. Never change it once a jar is in a player's world: every placed block would be deleted. */
    public static final String MODID = "stockframe";

    public static final Logger LOGGER = LogUtils.getLogger();

    private StockFrame() {}
}

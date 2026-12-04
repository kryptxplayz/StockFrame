package dev.kryptx.stockframe;

import dev.kryptx.stockframe.platform.Services;

/**
 * The server config values. Each loader stores them its own way (NeoForge: a server config spec; Fabric: a properties
 * file); before the world loads, each returns its default.
 */
public final class Config {

    private Config() {}

    /** How far a screen may be from its storage, in blocks. */
    public static int linkRange() {
        return Services.PLATFORM.linkRange();
    }

    /** How often a screen re-reads its storage, in ticks (20 ticks = 1 second). */
    public static int refreshTicks() {
        return Services.PLATFORM.refreshTicks();
    }

    /** The largest screen, in blocks, in either direction. Bigger walls split into several screens. */
    public static int maxScreenSize() {
        return Services.PLATFORM.maxScreenSize();
    }
}

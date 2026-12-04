package dev.kryptx.stockframe;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Server config ({@code <world>/serverconfig/stockframe-server.toml}, synced to players). A server owner can tune
 * these without touching the mod; in single player they are editable from the Mods list. Shared code reads these
 * through {@link Config}.
 */
public final class NeoForgeConfig {

    public static final ModConfigSpec SPEC;

    private static final ModConfigSpec.IntValue LINK_RANGE;
    private static final ModConfigSpec.IntValue REFRESH_TICKS;
    private static final ModConfigSpec.IntValue MAX_SCREEN_SIZE;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        LINK_RANGE = builder
                .comment("Maximum distance in blocks between a screen and the storage it is linked to.")
                .translation("stockframe.configuration.linkRange")
                .defineInRange("linkRange", 64, 4, 256);
        REFRESH_TICKS = builder
                .comment("How often a screen re-reads its storage, in ticks (20 ticks = 1 second). Higher = lighter on the server.")
                .translation("stockframe.configuration.refreshTicks")
                .defineInRange("refreshTicks", 20, 5, 200);
        MAX_SCREEN_SIZE = builder
                .comment("Largest screen in blocks, in either direction. Bigger walls split into several screens.")
                .translation("stockframe.configuration.maxScreenSize")
                .defineInRange("maxScreenSize", 16, 1, 32);
        SPEC = builder.build();
    }

    private NeoForgeConfig() {}

    public static int linkRange() {
        return read(LINK_RANGE, 64);
    }

    public static int refreshTicks() {
        return read(REFRESH_TICKS, 20);
    }

    public static int maxScreenSize() {
        return read(MAX_SCREEN_SIZE, 16);
    }

    /** Server configs load with the world; before that (or on a client without a world) use the default. */
    private static int read(ModConfigSpec.IntValue value, int fallback) {
        try {
            return value.getAsInt();
        } catch (IllegalStateException notLoadedYet) {
            return fallback;
        }
    }
}

package dev.kryptx.stockframe;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * Server config ({@code <world>/serverconfig/stockframe-server.toml}, synced to players). A server owner can tune
 * these without touching the mod; in single player they are editable from the Mods list. Shared code reads these
 * through {@link Config}. (Not "ForgeConfig": Forge has a class of that name.)
 */
public final class ForgeServerConfig {

    public static final ForgeConfigSpec SPEC;

    private static final ForgeConfigSpec.IntValue LINK_RANGE;
    private static final ForgeConfigSpec.IntValue REFRESH_TICKS;
    private static final ForgeConfigSpec.IntValue MAX_SCREEN_SIZE;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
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

    private ForgeServerConfig() {}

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
    private static int read(ForgeConfigSpec.IntValue value, int fallback) {
        try {
            return value.get();
        } catch (IllegalStateException notLoadedYet) {
            return fallback;
        }
    }
}

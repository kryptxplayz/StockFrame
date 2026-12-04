package dev.kryptx.stockframe;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

/**
 * Server config, Fabric: {@code <world>/serverconfig/stockframe-server.toml}, the same file name, place and keys as
 * NeoForge's server config (so the guide's Server Settings page is right on every loader). Read when the server starts;
 * written with the defaults and comments when missing. Simple {@code key = value} lines; out-of-range values are clamped,
 * unreadable ones fall back to the default. Shared code reads these through {@link Config}.
 */
public final class FabricConfig {

    private static final int LINK_RANGE_DEFAULT = 64;
    private static final int REFRESH_TICKS_DEFAULT = 20;
    private static final int MAX_SCREEN_SIZE_DEFAULT = 16;

    private static volatile int linkRange = LINK_RANGE_DEFAULT;
    private static volatile int refreshTicks = REFRESH_TICKS_DEFAULT;
    private static volatile int maxScreenSize = MAX_SCREEN_SIZE_DEFAULT;

    private FabricConfig() {}

    public static int linkRange() {
        return linkRange;
    }

    public static int refreshTicks() {
        return refreshTicks;
    }

    public static int maxScreenSize() {
        return maxScreenSize;
    }

    /** Back to the defaults (the server stopped; a client without a server uses them too). */
    public static void reset() {
        linkRange = LINK_RANGE_DEFAULT;
        refreshTicks = REFRESH_TICKS_DEFAULT;
        maxScreenSize = MAX_SCREEN_SIZE_DEFAULT;
    }

    public static void load(MinecraftServer server) {
        reset();
        Path file = server.getWorldPath(LevelResource.ROOT).resolve("serverconfig").resolve("stockframe-server.toml");
        try {
            if (!Files.exists(file)) {
                Files.createDirectories(file.getParent());
                Files.writeString(file, DEFAULT_FILE, StandardCharsets.UTF_8);
                return;
            }
            for (String raw : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                String line = raw.strip();
                int eq = line.indexOf('=');
                if (line.isEmpty() || line.startsWith("#") || eq < 0) {
                    continue;
                }
                String key = line.substring(0, eq).strip();
                String value = line.substring(eq + 1).strip();
                switch (key) {
                    case "linkRange" -> linkRange = parse(value, LINK_RANGE_DEFAULT, 4, 256);
                    case "refreshTicks" -> refreshTicks = parse(value, REFRESH_TICKS_DEFAULT, 5, 200);
                    case "maxScreenSize" -> maxScreenSize = parse(value, MAX_SCREEN_SIZE_DEFAULT, 1, 32);
                    default -> { }
                }
            }
        } catch (IOException e) {
            StockFrame.LOGGER.warn("[{}] could not read {}: {} (using the defaults)", StockFrame.MODID, file, e.toString());
        }
    }

    private static int parse(String value, int fallback, int min, int max) {
        try {
            return Math.max(min, Math.min(max, Integer.parseInt(value)));
        } catch (NumberFormatException notANumber) {
            return fallback;
        }
    }

    private static final String DEFAULT_FILE = """
            # StockFrame server settings (the same keys as the Forge and NeoForge versions).
            # Maximum distance in blocks between a screen and the storage it is linked to. Range: 4 ~ 256
            linkRange = 64
            # How often a screen re-reads its storage, in ticks (20 ticks = 1 second). Higher = lighter on the server.
            # Range: 5 ~ 200
            refreshTicks = 20
            # Largest screen in blocks, in either direction. Bigger walls split into several screens. Range: 1 ~ 32
            maxScreenSize = 16
            """;
}

package dev.kryptx.stockframe.devtools;

import dev.kryptx.stockframe.block.DisplayMonitorBlockEntity;
import dev.kryptx.stockframe.storage.StorageReader;
import dev.kryptx.stockframe.storage.StorageSnapshot;
import java.util.Locale;
import net.minecraft.client.InactivityFpsLimit;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

/**
 * DEV ONLY. Scene {@code p1}: performance (Kryptx, 2026-11-27: "I don't want this to cause heavy resource load or drop
 * TPS"). Logs numbers, checks nothing ("[devshot] p1 ..." lines):
 * <ol>
 *   <li>The dev storage holds one stack of EVERY registered item (thousands of types, like a huge network).</li>
 *   <li>Server: the cost of one screen refresh on it (read + rows, after a warm-up), and the server's smoothed tick time
 *   with no screens, then with 100 screens (2x2, auto mode, all linked to it).</li>
 *   <li>Network: the size of one screen's update (its block entity update tag).</li>
 *   <li>Client: frames per second looking AT the 100 screens and looking AWAY (frame limit off, vsync off, the
 *   inactivity limit only when minimized; all restored after).</li>
 * </ol>
 */
final class DevPerfScene {

    private DevPerfScene() {}

    private static final int SCREENS_PER_SIDE = 10;

    static void plan(DevShots shots, BlockPos player) {
        int x = player.getX() - 15;
        int y = player.getY() + 40;
        int z = player.getZ();
        BlockPos storage = new BlockPos(x - 3, y, z - 3);
        int[] types = new int[1];

        shots.cmd("time set noon");
        shots.cmd("weather clear");
        shots.onServer(level -> types[0] = DevBlocks.useBigContents());
        shots.cmd("setblock " + DevShots.at(storage) + " stockframe:dev_storage");
        shots.pause(100);
        shots.onServer(level -> tick("no screens", level.getServer().getCurrentSmoothedTickTime()));
        shots.onServer(level -> {
            for (int i = 0; i < 20; i++) { // warm-up (JIT)
                StorageReader.read(level, storage).rows(DisplayMonitorBlockEntity.MAX_ENTRIES);
            }
            int runs = 100;
            long start = System.nanoTime();
            int rows = 0;
            for (int i = 0; i < runs; i++) {
                StorageSnapshot snapshot = StorageReader.read(level, storage);
                rows = snapshot.rows(DisplayMonitorBlockEntity.MAX_ENTRIES).size();
            }
            long micros = (System.nanoTime() - start) / runs / 1000;
            log(String.format(Locale.ROOT, "one screen refresh on %d item types (read + rows, auto mode): %d us (%d rows kept)",
                    types[0], micros, rows));
            StorageSnapshot once = StorageReader.read(level, storage);
            long rowsStart = System.nanoTime();
            for (int i = 0; i < runs; i++) {
                once.rows(DisplayMonitorBlockEntity.MAX_ENTRIES);
            }
            log(String.format(Locale.ROOT, "of which picking the top rows: %d us (once per reading since v0.0.29, shared)",
                    (System.nanoTime() - rowsStart) / runs / 1000));
        });

        String monitor = " stockframe:display_monitor[facing=south]" + DevShots.link(storage);
        for (int i = 0; i < SCREENS_PER_SIDE; i++) {
            for (int j = 0; j < SCREENS_PER_SIDE; j++) {
                int sx = x + 3 * i;
                int sy = y + 3 * j;
                shots.cmd("fill " + sx + " " + sy + " " + z + " " + (sx + 1) + " " + (sy + 1) + " " + z + monitor);
            }
        }
        shots.pause(200);
        shots.onServer(level -> tick("100 screens (auto mode, " + types[0] + " item types)", level.getServer().getCurrentSmoothedTickTime()));
        shots.onServer(level -> {
            BlockPos origin = new BlockPos(x, y + 1, z);
            if (level.getBlockEntity(origin) instanceof DisplayMonitorBlockEntity screen) {
                int[] size = wireSize(screen.getUpdateTag(level.registryAccess()));
                log("one screen's update to players: " + size[0] + " bytes of NBT, " + size[1]
                        + " bytes compressed (" + screen.getEntries().size() + " rows), sent only when a row changes");
            }
        });

        int[] oldLimit = new int[1];
        boolean[] oldVsync = new boolean[1];
        InactivityFpsLimit[] oldInactivity = new InactivityFpsLimit[1];
        shots.action(() -> {
            Minecraft mc = Minecraft.getInstance();
            oldLimit[0] = mc.options.framerateLimit().get();
            oldVsync[0] = mc.options.enableVsync().get();
            oldInactivity[0] = mc.options.inactivityFpsLimit().get();
            mc.options.framerateLimit().set(260); // 260 = unlimited
            mc.options.enableVsync().set(false);
            mc.options.inactivityFpsLimit().set(InactivityFpsLimit.MINIMIZED);
        });
        double eyeX = x + 3 * SCREENS_PER_SIDE / 2.0;
        double eyeY = y + 3 * SCREENS_PER_SIDE / 2.0 - 1.62;
        shots.cmd(String.format(Locale.ROOT, "tp @s %.1f %.1f %d.5 180 0", eyeX, eyeY, z + 16));
        shots.pause(120);
        shots.action(() -> log("FPS looking AT the 100 screens: " + Minecraft.getInstance().getFps()));
        shots.shot("p1-1-screens");
        shots.cmd(String.format(Locale.ROOT, "tp @s %.1f %.1f %d.5 0 0", eyeX, eyeY, z + 16));
        shots.pause(120);
        shots.action(() -> log("FPS looking AWAY (same place): " + Minecraft.getInstance().getFps()));
        shots.action(() -> {
            Minecraft mc = Minecraft.getInstance();
            mc.options.framerateLimit().set(oldLimit[0]);
            mc.options.enableVsync().set(oldVsync[0]);
            mc.options.inactivityFpsLimit().set(oldInactivity[0]);
        });

        shots.cmd("fill " + (x - 4) + " " + (y - 1) + " " + (z - 4) + " " + (x + 3 * SCREENS_PER_SIDE) + " "
                + (y + 3 * SCREENS_PER_SIDE) + " " + (z + 1) + " minecraft:air");
        shots.cmd("tp @s " + player.getX() + ".5 " + player.getY() + " " + player.getZ() + ".5");
        shots.finish(player);
    }

    /**
     * What the update costs on the wire: the tag as the packet writes it (NbtIo.writeAnyTag), and deflated the way the
     * connection compresses any packet over the server's threshold (256 bytes by default).
     */
    private static int[] wireSize(net.minecraft.nbt.CompoundTag tag) {
        try {
            java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
            net.minecraft.nbt.NbtIo.writeAnyTag(tag, new java.io.DataOutputStream(bytes));
            byte[] raw = bytes.toByteArray();
            java.util.zip.Deflater deflater = new java.util.zip.Deflater();
            deflater.setInput(raw);
            deflater.finish();
            byte[] out = new byte[raw.length + 64];
            int packed = deflater.deflate(out);
            deflater.end();
            return new int[] {raw.length, packed};
        } catch (java.io.IOException e) {
            return new int[] {-1, -1};
        }
    }

    private static void tick(String what, float millis) {
        log(String.format(Locale.ROOT, "server tick time, %s: %.2f ms (of the 50 ms a tick may take)", what, millis));
    }

    private static void log(String message) {
        DevShots.LOG.info("[devshot] p1 {}", message);
    }
}

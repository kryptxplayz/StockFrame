package dev.kryptx.stockframe.devtools;

import dev.kryptx.stockframe.block.DisplayMonitorBlockEntity;
import dev.kryptx.stockframe.block.ScreenLook;
import dev.kryptx.stockframe.notes.NoteStyle;
import dev.kryptx.stockframe.notes.NoteText;
import dev.kryptx.stockframe.storage.CountStyle;
import dev.kryptx.stockframe.storage.ResourceKind;
import dev.kryptx.stockframe.storage.SelectedItem;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

/**
 * DEV ONLY. Scene {@code logo}: the renders behind the CurseForge logo and banner (Kryptx's picks, 2026-11-26: the
 * Display Monitor itself, with "MAIN STORAGE" above the list). A Display Monitor has no title line, so the title is
 * what a real base would use: a 2x1 Note Screen sign (black, yellow, bold, centred) placed ON TOP of a 2x1 Display
 * Monitor that lists Iron 92,732, Gold 4,210 and Lava 32,000 mB (grouped numbers, one style per screen) from the dev
 * storage, filled with exactly those amounts. Both are real StockFrame blocks, rendered by the game.
 *
 * <p>Behind them, 5 blocks back, a magenta concrete wall: {@code tools/make_logo.py} keys it out (no StockFrame colour
 * is magenta). Field of view 30 (restored at the end) so the screens look nearly flat-on, not fish-eyed. Run it with a
 * big window: {@code gradlew :neoforge-26.1.2:runDevshot -Pscene=logo -PwindowSize=1920x1080}. 26.1.2 only: it makes
 * art and checks nothing, so it is not in check_all.
 */
final class DevLogoScene {

    private DevLogoScene() {}

    static void plan(DevShots shots, BlockPos player) {
        shots.action(DevBlocks::useLogoContents);
        int x = player.getX() - 8;
        int y = player.getY() + 40;
        int z = player.getZ();
        BlockPos monitor = new BlockPos(x, y, z);     // 2x1, origin = top-left as seen from the front (west end)
        BlockPos sign = new BlockPos(x, y + 1, z);    // 2x1 on top of it (different blocks never merge)
        BlockPos storage = new BlockPos(x, y, z - 8); // behind the wall: in no shot

        shots.cmd("time set noon");
        shots.cmd("weather clear");
        shots.cmd("fill " + (x - 20) + " " + (y - 15) + " " + (z - 5) + " " + (x + 21) + " " + (y + 15) + " " + (z - 5)
                + " minecraft:magenta_concrete");
        shots.cmd("setblock " + DevShots.at(storage) + " stockframe:dev_storage");
        shots.cmd("fill " + x + " " + y + " " + z + " " + (x + 1) + " " + y + " " + z
                + " stockframe:display_monitor[facing=south]" + DevShots.link(storage));
        shots.cmd("fill " + x + " " + (y + 1) + " " + z + " " + (x + 1) + " " + (y + 1) + " " + z
                + " stockframe:note_screen[facing=south]");
        shots.pause(10);
        List<SelectedItem> picks = List.of(
                new SelectedItem(ResourceKind.ITEM, DevShots.id("iron_ingot"), "Iron"),
                new SelectedItem(ResourceKind.ITEM, DevShots.id("gold_ingot"), "Gold"),
                new SelectedItem(ResourceKind.FLUID, DevShots.id("lava"), "Lava"));
        shots.onServer(level -> {
            if (level.getBlockEntity(monitor) instanceof DisplayMonitorBlockEntity screen) {
                screen.configureScreen(picks, CountStyle.GROUPED, ScreenLook.DEFAULT_LOOK);
            }
            if (level.getBlockEntity(sign) instanceof DisplayMonitorBlockEntity screen) {
                screen.configureNotes(NoteText.parse("MAIN STORAGE", true, false)
                        .withStyle(new NoteStyle(true, false, false, NoteStyle.Typeface.DEFAULT)), new ScreenLook(15, 4));
            }
        });

        int[] oldFov = new int[1];
        shots.action(() -> {
            oldFov[0] = Minecraft.getInstance().options.fov().get();
            Minecraft.getInstance().options.fov().set(30);
        });
        // The middle of the 2x2 front: x + 1, y + 1, on the face plane z + 1.
        double tx = x + 1.0;
        double ty = y + 1.0;
        double tz = z + 1.0;
        look(shots, tx + 1.4, ty + 0.95, tz + 3.65, tx, ty, tz); // three-quarter from the right, a little above (fills ~95% of 1080)
        shots.pause(80); // chunk + storage refresh (once a second) + the screens' first sync
        shots.shot("logo-1-right");
        look(shots, tx - 1.4, ty + 0.95, tz + 3.65, tx, ty, tz); // the same from the left
        shots.pause(20);
        shots.shot("logo-2-left");
        look(shots, tx, ty + 0.4, tz + 5.4, tx, ty, tz);         // straight on: the banner
        shots.pause(20);
        shots.shot("logo-3-front");
        shots.cmd("time set midnight");
        shots.pause(40);
        look(shots, tx + 1.4, ty + 0.95, tz + 3.65, tx, ty, tz);
        shots.pause(20);
        shots.shot("logo-4-right-night");
        shots.action(() -> Minecraft.getInstance().options.fov().set(oldFov[0]));

        shots.cmd("time set noon");
        shots.cmd("fill " + (x - 20) + " " + (y - 15) + " " + (z - 8) + " " + (x + 21) + " " + (y + 15) + " " + (z + 1)
                + " minecraft:air");
        shots.cmd("tp @s " + player.getX() + ".5 " + player.getY() + " " + player.getZ() + ".5");
        shots.finish(player);
    }

    /** Puts the player's EYES at (ex, ey, ez), looking at (tx, ty, tz). */
    private static void look(DevShots shots, double ex, double ey, double ez, double tx, double ty, double tz) {
        double dx = tx - ex;
        double dy = ty - ey;
        double dz = tz - ez;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) Math.toDegrees(Math.atan2(-dy, Math.sqrt(dx * dx + dz * dz)));
        double feet = ey - 1.62; // standing eye height
        shots.cmd(String.format(Locale.ROOT, "tp @s %.3f %.3f %.3f %.2f %.2f", ex, feet, ez, yaw, pitch));
    }
}

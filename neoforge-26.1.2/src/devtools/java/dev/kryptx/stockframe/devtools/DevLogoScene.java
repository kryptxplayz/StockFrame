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

        // The banner's words, written by the game in its own font (black, bold for the name) on 8-wide Note Screens
        // whose background is MAGENTA dye: tools/make_banner.py keys the board away, keeps the letter shapes and
        // colours them itself. (A white board with the in-game shadow was tried first: at this size the shadow is a
        // whole font pixel and drew a dash between the r and the a, "Fr-ame".)
        // Boards 6 blocks apart: each front-on shot sees about 8.3 x 4.7 blocks, so it never catches another board.
        String board = " stockframe:note_screen[facing=south]";
        shots.cmd("fill " + (x + 6) + " " + (y + 6) + " " + z + " " + (x + 13) + " " + (y + 7) + " " + z + board);
        shots.cmd("fill " + (x + 6) + " " + (y + 12) + " " + z + " " + (x + 13) + " " + (y + 12) + " " + z + board);
        shots.pause(10);
        NoteStyle bold = new NoteStyle(true, false, false, NoteStyle.Typeface.DEFAULT);
        int magenta = 2;
        shots.onServer(level -> {
            words(level, new BlockPos(x + 6, y + 7, z), "StockFrame", bold, new ScreenLook(magenta, 15));
            words(level, new BlockPos(x + 6, y + 12, z), "Wall screens that show what's in your storage", NoteStyle.PLAIN,
                    new ScreenLook(magenta, 15));
        });
        look(shots, x + 10.0, y + 7.0, z + 9.7, x + 10.0, y + 7.0, z + 1.0);
        shots.pause(30);
        shots.shot("banner-1-wordmark");
        look(shots, x + 10.0, y + 12.5, z + 9.7, x + 10.0, y + 12.5, z + 1.0);
        shots.pause(20);
        shots.shot("banner-2-tagline");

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

    /** One centred line of text on the note screen whose top-left block is {@code origin}. */
    private static void words(net.minecraft.server.level.ServerLevel level, BlockPos origin, String text, NoteStyle style,
                              ScreenLook look) {
        if (level.getBlockEntity(origin) instanceof DisplayMonitorBlockEntity screen) {
            screen.configureNotes(NoteText.parse(text, true, false).withStyle(style), look);
        }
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

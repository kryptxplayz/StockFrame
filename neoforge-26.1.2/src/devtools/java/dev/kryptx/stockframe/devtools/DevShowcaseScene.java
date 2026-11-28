package dev.kryptx.stockframe.devtools;

import dev.kryptx.stockframe.block.DisplayMonitorBlockEntity;
import dev.kryptx.stockframe.block.ScreenLook;
import dev.kryptx.stockframe.notes.NoteStyle;
import dev.kryptx.stockframe.notes.NoteText;
import dev.kryptx.stockframe.storage.CountStyle;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

/**
 * DEV ONLY. Scene {@code v1}: the blocks' LOOK, for comparing model and texture designs (Kryptx, 2026-11-27: "make the
 * models look cleaner / sleeker / modern"). On a smooth stone floor: a 3x2 Display Monitor wall with a 3x1 Note Screen
 * sign on top, a single Display Monitor, a dyed one (white casing, blue bezel) and a 2x1 Flat Monitor on a stone brick
 * wall, all linked to a dev storage hidden under the floor. Shots: front three-quarter, back three-quarter from above
 * (casing tops and backs, where joined blocks show seams), a close-up of the single monitor's corner, and the front at
 * night. 26.1.2 only: it makes art and checks nothing, so it is not in check_all.
 */
final class DevShowcaseScene {

    private DevShowcaseScene() {}

    static void plan(DevShots shots, BlockPos player) {
        shots.action(DevBlocks::useLogoContents);
        int x = player.getX() - 6;
        int y = player.getY() + 40;
        int z = player.getZ() - 6;
        BlockPos storage = new BlockPos(x + 4, y - 3, z);
        String monitor = " stockframe:display_monitor[facing=south]" + DevShots.link(storage);
        int d = ScreenLook.DEFAULT;

        shots.cmd("time set noon");
        shots.cmd("weather clear");
        shots.cmd("fill " + (x - 3) + " " + (y - 1) + " " + (z - 4) + " " + (x + 15) + " " + (y - 1) + " " + (z + 6)
                + " minecraft:smooth_stone");
        shots.cmd("setblock " + DevShots.at(storage) + " stockframe:dev_storage");
        // The wall (origin = top-left as seen from the front: the west end, top row) and the sign on top of it.
        shots.cmd("fill " + x + " " + y + " " + z + " " + (x + 2) + " " + (y + 1) + " " + z + monitor);
        shots.cmd("fill " + x + " " + (y + 2) + " " + z + " " + (x + 2) + " " + (y + 2) + " " + z
                + " stockframe:note_screen[facing=south]");
        BlockPos single = new BlockPos(x + 5, y, z);
        BlockPos dyed = new BlockPos(x + 7, y, z);
        shots.cmd("setblock " + DevShots.at(single) + monitor);
        shots.cmd("setblock " + DevShots.at(dyed) + monitor);
        // The flat panel on a stone brick wall (the panel hangs on the block north of it).
        shots.cmd("fill " + (x + 9) + " " + y + " " + (z - 1) + " " + (x + 12) + " " + (y + 2) + " " + (z - 1)
                + " minecraft:stone_bricks");
        shots.cmd("fill " + (x + 10) + " " + (y + 1) + " " + z + " " + (x + 11) + " " + (y + 1) + " " + z
                + " stockframe:flat_monitor[orientation=south_up]" + DevShots.link(storage));
        shots.pause(10);
        shots.onServer(level -> {
            if (level.getBlockEntity(new BlockPos(x, y + 2, z)) instanceof DisplayMonitorBlockEntity sign) {
                sign.configureNotes(NoteText.parse("MAIN STORAGE", true, false)
                        .withStyle(new NoteStyle(true, false, false, NoteStyle.Typeface.DEFAULT)), new ScreenLook(15, 4));
            }
            if (level.getBlockEntity(dyed) instanceof DisplayMonitorBlockEntity screen) {
                screen.configureScreen(List.of(), CountStyle.SHORT, new ScreenLook(d, d, 0, 11));
            }
        });

        int[] oldFov = new int[1];
        shots.action(() -> {
            oldFov[0] = Minecraft.getInstance().options.fov().get();
            Minecraft.getInstance().options.fov().set(50);
        });
        double cx = x + 6.0;
        look(shots, cx - 2.5, y + 2.6, z + 10.0, cx, y + 1.0, z + 0.5); // front three-quarter, from the left
        shots.pause(80); // chunks + the storage refresh (once a second) + the first sync
        shots.shot("v1-1-front");
        look(shots, cx + 3.0, y + 5.5, z - 8.0, cx, y + 0.5, z);        // back three-quarter, from above
        shots.pause(20);
        shots.shot("v1-2-back");
        look(shots, single.getX() + 2.1, y + 1.5, z + 2.6, single.getX() + 0.6, y + 0.45, z + 0.9); // single monitor's corner
        shots.pause(20);
        shots.shot("v1-3-close");
        look(shots, cx - 2.5, y + 2.6, z + 10.0, cx, y + 1.0, z + 0.5);
        shots.cmd("time set midnight");
        shots.pause(40);
        shots.shot("v1-4-night");
        shots.action(() -> Minecraft.getInstance().options.fov().set(oldFov[0]));

        shots.cmd("time set noon");
        shots.cmd("fill " + (x - 3) + " " + (y - 3) + " " + (z - 4) + " " + (x + 15) + " " + (y + 3) + " " + (z + 6)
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

package dev.kryptx.stockframe.devtools;

import dev.kryptx.stockframe.block.DisplayMonitorBlockEntity;
import dev.kryptx.stockframe.block.ScreenLook;
import dev.kryptx.stockframe.notes.NoteContent;
import dev.kryptx.stockframe.notes.NoteStyle;
import dev.kryptx.stockframe.notes.NoteText;
import net.minecraft.core.BlockPos;

/**
 * DEV ONLY. Scene {@code s1}: screens under a SHADER PACK (Kryptx, 2026-11-27: with Complementary Reimagined + Euphoria
 * Patches in Homestead the bezel's inner edge "tears" and the face turns brown; fine with shaders off). On Fabric 1.21.1 a plain visual check only: COBBLEVERSE's Sodium and Iris need a newer
 * Loom than this build's (1.15.5, the newest on Gradle 9.2.1), so shaders are checked on Fabric 1.20.1 ({@code -Piris}). Builds what
 * his screenshots show: a 4x3 bold cyan "MOUNTAIN SIDE" sign, a 2x3 to-do list with an orange bezel and a 3x2 Display
 * Monitor on the dev storage, then shoots a close-up up at the sign's corner (two frames, so the shader's per-frame
 * jitter shows), the front by day, and both again at night.
 */
final class DevShaderScene {

    private DevShaderScene() {}

    static void plan(DevShots shots, BlockPos player) {
        int x = player.getX() - 6;
        int y = player.getY() + 40;
        int z = player.getZ();
        String note = "stockframe:note_screen[facing=south]";
        String monitor = "stockframe:display_monitor[facing=south]";
        BlockPos sign = new BlockPos(x, y + 2, z);
        BlockPos todo = new BlockPos(x + 6, y + 2, z);
        BlockPos storage = new BlockPos(x + 10, y + 3, z - 2);

        shots.cmd("time set noon");
        shots.cmd("weather clear");
        shots.cmd("fill " + x + " " + y + " " + z + " " + (x + 3) + " " + (y + 2) + " " + z + " " + note);
        shots.cmd("fill " + (x + 6) + " " + y + " " + z + " " + (x + 7) + " " + (y + 2) + " " + z + " " + note);
        shots.cmd("setblock " + DevShots.at(storage) + " stockframe:dev_storage");
        shots.cmd("fill " + (x + 9) + " " + y + " " + z + " " + (x + 11) + " " + (y + 1) + " " + z + " " + monitor + DevShots.link(storage));
        shots.pause(10);
        notes(shots, sign, NoteText.parse("MOUNTAIN SIDE", true, false)
                .withStyle(new NoteStyle(true, false, false, NoteStyle.Typeface.DEFAULT)), new ScreenLook(ScreenLook.DEFAULT, 9));
        notes(shots, todo, NoteText.parse("[x] Collect Lava\n[ ] Collect Create Items\n[ ] Build New Home", false, false),
                new ScreenLook(ScreenLook.DEFAULT, ScreenLook.DEFAULT, ScreenLook.DEFAULT, 1));

        for (String time : new String[] {"day", "night"}) {
            if (time.equals("night")) {
                shots.cmd("time set midnight");
                shots.pause(40);
            }
            // Close up under the sign's top-left corner, looking up at it (his first screenshot).
            shots.cmd("tp @s " + x + ".2 " + (y - 1) + " " + (z + 2) + ".2 200 -35");
            shots.pause(60);
            shots.shot("s1-" + time + "-1-corner-a");
            shots.pause(3);
            shots.shot("s1-" + time + "-2-corner-b");
            // The whole row from the front.
            shots.cmd("tp @s " + (x + 6) + ".5 " + y + " " + (z + 10) + ".5 180 0");
            shots.pause(40);
            shots.shot("s1-" + time + "-3-front");
            // The to-do list at an angle (his to-do screenshot).
            shots.cmd("tp @s " + (x + 4) + ".5 " + y + " " + (z + 4) + ".5 160 -10");
            shots.pause(40);
            shots.shot("s1-" + time + "-4-todo");
        }

        shots.cmd("time set noon");
        shots.cmd("fill " + (x - 1) + " " + (y - 1) + " " + (z - 3) + " " + (x + 12) + " " + (y + 4) + " " + (z + 1) + " minecraft:air");
        shots.cmd("tp @s " + player.getX() + ".5 " + player.getY() + " " + player.getZ() + ".5");
        shots.finish(player);
    }

    private static void notes(DevShots shots, BlockPos origin, NoteContent content, ScreenLook look) {
        shots.onServer(level -> {
            if (level.getBlockEntity(origin) instanceof DisplayMonitorBlockEntity screen) {
                screen.configureNotes(content, look);
            }
        });
    }
}

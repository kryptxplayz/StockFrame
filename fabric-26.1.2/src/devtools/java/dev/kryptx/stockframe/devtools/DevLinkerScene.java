package dev.kryptx.stockframe.devtools;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

/**
 * DEV ONLY. Scene {@code v2}: the Monitor Linker's LOOK, for comparing item designs (Kryptx, 2026-11-27: "remodel the
 * link tool, it also needs an overhaul"). In front of a stone brick wall: held in first person (empty, then holding a
 * storage, the other one in the next hotbar slot so both icons show), held in third person, in two item frames (empty
 * and linked) and dropped on the floor. Both version folders
 * (1.21.1: Inventory.selected); it makes art and checks nothing, so it is not in check_all.
 */
final class DevLinkerScene {

    private DevLinkerScene() {}

    private static final String EMPTY = "stockframe:link_tool";
    private static final String LINKED =
            "stockframe:link_tool[stockframe:linked_storage={dimension:\"minecraft:overworld\",pos:[I;0,64,0]}]";
    private static final String LINKED_NBT =
            "{id:\"stockframe:link_tool\",count:1,components:{\"stockframe:linked_storage\":"
            + "{dimension:\"minecraft:overworld\",pos:[I;0,64,0]}}}";
    private static final String EMPTY_NBT = "{id:\"stockframe:link_tool\",count:1}";

    static void plan(DevShots shots, BlockPos player) {
        int x = player.getX();
        int y = player.getY() + 40;
        int z = player.getZ();
        shots.cmd("time set noon");
        shots.cmd("weather clear");
        shots.cmd("fill " + (x - 6) + " " + (y - 1) + " " + (z - 4) + " " + (x + 6) + " " + (y - 1) + " " + (z + 3)
                + " minecraft:smooth_stone");
        shots.cmd("fill " + (x - 6) + " " + y + " " + (z - 3) + " " + (x + 6) + " " + (y + 4) + " " + (z - 3)
                + " minecraft:stone_bricks");
        shots.cmd("tp @s " + x + ".5 " + y + " " + z + ".5 180 8");
        shots.cmd("item replace entity @s hotbar.0 with " + EMPTY);
        shots.cmd("item replace entity @s hotbar.1 with " + LINKED);
        shots.action(() -> Minecraft.getInstance().player.getInventory().setSelectedSlot(0));
        shots.action(() -> Minecraft.getInstance().options.hideGui = false);
        shots.pause(40);
        shots.action(() -> Minecraft.getInstance().gui.getChat().clearMessages(false));
        shots.shot("v2-1-hand-empty");
        shots.action(() -> Minecraft.getInstance().player.getInventory().setSelectedSlot(1));
        shots.pause(20);
        shots.action(() -> Minecraft.getInstance().gui.getChat().clearMessages(false));
        shots.shot("v2-2-hand-linked");
        shots.action(() -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        shots.pause(20);
        shots.action(() -> Minecraft.getInstance().gui.getChat().clearMessages(false));
        shots.shot("v2-3-third-person");
        shots.action(() -> Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON));
        shots.action(() -> Minecraft.getInstance().options.hideGui = true);
        shots.cmd("item replace entity @s hotbar.0 with minecraft:air");
        shots.cmd("item replace entity @s hotbar.1 with minecraft:air");

        shots.cmd("summon item_frame " + (x - 1) + " " + (y + 1) + " " + (z - 2) + " {Facing:3b,Fixed:1b,Item:" + EMPTY_NBT + "}");
        shots.cmd("summon item_frame " + (x + 1) + " " + (y + 1) + " " + (z - 2) + " {Facing:3b,Fixed:1b,Item:" + LINKED_NBT + "}");
        shots.cmd("tp @s " + x + ".5 " + y + " " + (z + 1) + ".5 180 0");
        shots.pause(30);
        shots.shot("v2-4-frames");
        shots.cmd("summon item " + (x - 0.3) + " " + y + " " + (z - 0.5) + " {PickupDelay:32767,Item:" + EMPTY_NBT + "}");
        shots.cmd("summon item " + (x + 1.3) + " " + y + " " + (z - 0.5) + " {PickupDelay:32767,Item:" + LINKED_NBT + "}");
        shots.cmd("tp @s " + x + ".5 " + y + " " + (z + 1) + ".5 180 50");
        shots.pause(30);
        shots.shot("v2-5-ground");

        shots.cmd("kill @e[type=item_frame,distance=..30]");
        shots.cmd("kill @e[type=item,distance=..30]");
        shots.cmd("fill " + (x - 6) + " " + (y - 1) + " " + (z - 4) + " " + (x + 6) + " " + (y + 4) + " " + (z + 3)
                + " minecraft:air");
        shots.cmd("tp @s " + player.getX() + ".5 " + player.getY() + " " + player.getZ() + ".5");
        shots.finish(player);
    }
}

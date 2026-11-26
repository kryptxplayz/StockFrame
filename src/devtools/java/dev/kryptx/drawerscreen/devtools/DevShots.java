package dev.kryptx.drawerscreen.devtools;

import com.mojang.logging.LogUtils;
import dev.kryptx.drawerscreen.DrawerScreen;
import dev.kryptx.drawerscreen.block.DisplayMonitorBlockEntity;
import dev.kryptx.drawerscreen.network.SaveMonitorConfigPayload;
import dev.kryptx.drawerscreen.storage.SelectedItem;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

/**
 * DEV ONLY (the {@code devtools} source set is never packed into the mod jar).
 *
 * <p>Started by {@code gradlew runDevshot}, which launches straight into the dev test world with
 * {@code -Ddrawerscreen.devshot=<scene>}. It builds a test scene high above the player with commands, takes screenshots
 * into {@code run/screenshots/}, removes the scene again and closes the game. Without the system property it does
 * nothing at all, so it is inert in the normal {@code runClient}.
 */
@Mod(value = DrawerScreen.MODID, dist = Dist.CLIENT)
public final class DevShots {

    private static final Logger LOG = LogUtils.getLogger();

    private sealed interface Step permits Command, Action, Wait, Shot, Quit {}

    private record Command(String text) implements Step {}

    /** Arbitrary code on the client thread (e.g. send a packet, poke the open screen). */
    private record Action(Runnable run) implements Step {}

    private record Wait(int ticks) implements Step {}

    private record Shot(String name) implements Step {}

    private record Quit() implements Step {}

    private final String scene;
    private final Deque<Step> steps = new ArrayDeque<>();
    private int inWorldTicks;
    private int waitTicks;
    private boolean planned;

    public DevShots(IEventBus modEventBus) {
        this.scene = System.getProperty("drawerscreen.devshot");
        if (scene == null) {
            return;
        }
        LOG.info("[devshot] armed, scene '{}'", scene);
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, event -> tick());
    }

    private void tick() {
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer server = mc.getSingleplayerServer();
        if (mc.player == null || mc.level == null || server == null) {
            return;
        }
        if (!planned) {
            if (++inWorldTicks < 60) {
                return; // let the world settle after loading
            }
            plan(mc.player.blockPosition());
            planned = true;
            mc.options.hideGui = true;
        }
        if (waitTicks > 0) {
            waitTicks--;
            return;
        }
        Step step = steps.poll();
        if (step == null) {
            return;
        }
        switch (step) {
            case Command command -> {
                ServerPlayer player = server.getPlayerList().getPlayer(mc.player.getUUID());
                if (player != null) {
                    server.execute(() -> server.getCommands().performPrefixedCommand(player.createCommandSourceStack(), command.text()));
                }
            }
            case Action action -> action.run().run();
            case Wait wait -> waitTicks = wait.ticks();
            case Shot shot -> {
                // The render target holds the last drawn frame; the HUD has been hidden since planning (F1 state is
                // not saved to options.txt, so this does not change the player's settings).
                Screenshot.grab(mc.gameDirectory, shot.name() + ".png", mc.getMainRenderTarget(), 1,
                        message -> LOG.info("[devshot] {} -> {}", shot.name(), message.getString()));
                waitTicks = 10;
            }
            case Quit quit -> {
                LOG.info("[devshot] done, closing the client");
                mc.stop();
            }
        }
    }

    private void plan(BlockPos player) {
        switch (scene) {
            case "m2" -> planM2(player);
            case "m3" -> planM3(player);
            default -> LOG.warn("[devshot] unknown scene '{}', nothing to do", scene);
        }
    }

    /**
     * Milestone 3: picking items. Auto mode, then picks applied through the REAL network path (the same Save packet
     * the menu's Done button sends), the menu opened through the server's real open path, a search, then clearing.
     */
    private void planM3(BlockPos player) {
        int x = player.getX() - 4;
        int y = player.getY() + 40;
        int z = player.getZ();
        String chest = (x - 2) + " " + y + " " + (z - 2);
        String link = "{Linked:[I;" + (x - 2) + "," + y + "," + (z - 2) + "]}";
        BlockPos origin = new BlockPos(x, y + 2, z); // top-left as seen from the front (facing south: left = west)

        cmd("time set noon");
        cmd("weather clear");
        cmd("fill " + (x + 1) + " " + (y - 1) + " " + (z + 4) + " " + (x + 3) + " " + (y - 1) + " " + (z + 6) + " minecraft:glass");
        cmd("setblock " + chest + " minecraft:chest");
        String[][] items = {
            {"iron_ingot", "64"}, {"iron_ingot", "64"}, {"iron_ingot", "64"}, {"gold_ingot", "64"},
            {"copper_ingot", "40"}, {"redstone", "64"}, {"redstone", "64"}, {"diamond", "12"},
            {"coal", "64"}, {"oak_log", "30"}, {"cobblestone", "64"}, {"glass", "7"},
        };
        for (int slot = 0; slot < items.length; slot++) {
            cmd("item replace block " + chest + " container." + slot + " with minecraft:" + items[slot][0] + " " + items[slot][1]);
        }
        cmd("fill " + x + " " + y + " " + z + " " + (x + 3) + " " + (y + 2) + " " + z
                + " drawerscreen:display_monitor[facing=south]" + link);
        cmd("tp @s " + (x + 2) + ".0 " + y + " " + (z + 5) + ".5 180 -6");
        steps.add(new Wait(60));
        steps.add(new Shot("m3-1-auto"));

        // Diamond first, iron relabelled, netherite (none in the chest -> must show 0), then redstone and coal.
        steps.add(new Action(() -> ClientPacketDistributor.sendToServer(new SaveMonitorConfigPayload(origin, List.of(
                new SelectedItem(id("diamond"), ""),
                new SelectedItem(id("iron_ingot"), "Iron (for plates)"),
                new SelectedItem(id("netherite_ingot"), ""),
                new SelectedItem(id("redstone"), ""),
                new SelectedItem(id("coal"), ""))))));
        steps.add(new Wait(40));
        steps.add(new Shot("m3-2-picked"));

        steps.add(new Action(() -> {
            Minecraft mc = Minecraft.getInstance();
            MinecraftServer server = mc.getSingleplayerServer();
            ServerPlayer serverPlayer = server.getPlayerList().getPlayer(mc.player.getUUID());
            server.execute(() -> {
                if (serverPlayer.level().getBlockEntity(origin) instanceof DisplayMonitorBlockEntity monitor) {
                    monitor.openConfig(serverPlayer);
                }
            });
        }));
        steps.add(new Wait(20));
        steps.add(new Shot("m3-3-menu"));
        steps.add(new Action(() -> {
            Screen screen = Minecraft.getInstance().screen;
            if (screen != null) {
                for (var child : screen.children()) {
                    if (child instanceof EditBox box) {
                        box.setValue("ingot"); // the first EditBox is the search box
                        break;
                    }
                }
            }
        }));
        steps.add(new Wait(10));
        steps.add(new Shot("m3-4-menu-search"));
        steps.add(new Action(() -> Minecraft.getInstance().setScreen(null)));

        // Clear all picks: the screen must fall back to "everything, largest first".
        steps.add(new Action(() -> ClientPacketDistributor.sendToServer(new SaveMonitorConfigPayload(origin, List.of()))));
        steps.add(new Wait(40));
        steps.add(new Shot("m3-5-cleared"));

        for (int slot = 0; slot < items.length; slot++) {
            cmd("item replace block " + chest + " container." + slot + " with minecraft:air");
        }
        cmd("fill " + (x - 3) + " " + (y - 1) + " " + (z - 3) + " " + (x + 4) + " " + (y + 3) + " " + (z + 7) + " minecraft:air");
        cmd("tp @s " + player.getX() + ".5 " + player.getY() + " " + player.getZ() + ".5");
        steps.add(new Wait(40));
        steps.add(new Quit());
        LOG.info("[devshot] planned {} steps around {}", steps.size(), player);
    }

    private static Identifier id(String path) {
        return Identifier.withDefaultNamespace(path);
    }

    /** Milestone 2: merging, splitting and rejoining walls of monitors. */
    private void planM2(BlockPos player) {
        // Everything is built 40 blocks above the player, monitors facing south, camera looking north at them.
        int x = player.getX() - 10;
        int y = player.getY() + 40;
        int z = player.getZ();
        String chest = (x - 3) + " " + y + " " + (z - 3);
        String link = "{Linked:[I;" + (x - 3) + "," + y + "," + (z - 3) + "]}";
        String monitor = "drawerscreen:display_monitor[facing=south]";

        cmd("time set noon");
        cmd("weather clear");
        cmd("fill " + (x + 7) + " " + (y + 1) + " " + (z + 11) + " " + (x + 9) + " " + (y + 1) + " " + (z + 13) + " minecraft:glass");
        cmd("fill " + (x + 2) + " " + (y + 1) + " " + (z + 5) + " " + (x + 4) + " " + (y + 1) + " " + (z + 7) + " minecraft:glass");

        // Storage: the same item in several slots must be summed; long names must be shortened, not overflow.
        cmd("setblock " + chest + " minecraft:chest");
        String[][] items = {
            {"iron_ingot", "64"}, {"iron_ingot", "64"}, {"iron_ingot", "64"}, {"gold_ingot", "64"},
            {"copper_ingot", "40"}, {"redstone", "64"}, {"redstone", "64"}, {"diamond", "12"},
            {"coal", "64"}, {"oak_log", "30"}, {"cobblestone", "64"}, {"cobblestone", "64"},
            {"cobblestone", "64"}, {"cobblestone", "64"}, {"glass", "7"}, {"quartz", "64"},
            {"lapis_lazuli", "33"}, {"emerald", "5"}, {"netherite_ingot", "1"}, {"enchanted_golden_apple", "2"},
            {"polished_blackstone_brick_stairs", "16"},
        };
        for (int slot = 0; slot < items.length; slot++) {
            cmd("item replace block " + chest + " container." + slot + " with minecraft:" + items[slot][0] + " " + items[slot][1]);
        }

        // A: 7x5 wall. B: 1x1. C: 2x1. D: an L shape (3x1 on top of a 1x2). E: unlinked 2x2.
        cmd("fill " + x + " " + y + " " + z + " " + (x + 6) + " " + (y + 4) + " " + z + " " + monitor + link);
        cmd("setblock " + (x + 8) + " " + (y + 4) + " " + z + " " + monitor + link);
        cmd("fill " + (x + 8) + " " + (y + 2) + " " + z + " " + (x + 9) + " " + (y + 2) + " " + z + " " + monitor + link);
        cmd("fill " + (x + 11) + " " + (y + 4) + " " + z + " " + (x + 13) + " " + (y + 4) + " " + z + " " + monitor + link);
        cmd("fill " + (x + 11) + " " + (y + 2) + " " + z + " " + (x + 11) + " " + (y + 3) + " " + z + " " + monitor + link);
        cmd("fill " + (x + 15) + " " + y + " " + z + " " + (x + 16) + " " + (y + 1) + " " + z + " " + monitor);

        String overview = "tp @s " + (x + 8) + ".5 " + (y + 2) + " " + (z + 12) + ".5 180 8";
        cmd(overview);
        steps.add(new Wait(100));
        steps.add(new Shot("m2-1-overview"));

        cmd("tp @s " + (x + 3) + ".5 " + (y + 2) + " " + (z + 6) + ".5 180 0");
        steps.add(new Wait(40));
        steps.add(new Shot("m2-2-wall-closeup"));

        // Break the middle of the 7x5 (it must split into rectangles), then put it back (it must rejoin, still linked).
        cmd("setblock " + (x + 3) + " " + (y + 2) + " " + z + " minecraft:air");
        cmd(overview);
        steps.add(new Wait(60));
        steps.add(new Shot("m2-3-split"));
        cmd("setblock " + (x + 3) + " " + (y + 2) + " " + z + " " + monitor);
        steps.add(new Wait(60));
        steps.add(new Shot("m2-4-rejoined"));

        // Clean up: empty the chest first so nothing drops, then clear the whole scene.
        for (int slot = 0; slot < items.length; slot++) {
            cmd("item replace block " + chest + " container." + slot + " with minecraft:air");
        }
        cmd("fill " + (x - 4) + " " + (y - 1) + " " + (z - 4) + " " + (x + 17) + " " + (y + 5) + " " + (z + 14) + " minecraft:air");
        cmd("tp @s " + player.getX() + ".5 " + player.getY() + " " + player.getZ() + ".5");
        steps.add(new Wait(40));
        steps.add(new Quit());
        LOG.info("[devshot] planned {} steps around {}", steps.size(), player);
    }

    private void cmd(String text) {
        steps.add(new Command(text));
        steps.add(new Wait(2));
    }
}

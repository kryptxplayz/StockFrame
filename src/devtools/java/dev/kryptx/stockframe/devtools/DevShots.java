package dev.kryptx.stockframe.devtools;

import com.mojang.logging.LogUtils;
import dev.kryptx.stockframe.StockFrame;
import dev.kryptx.stockframe.block.DisplayMonitorBlockEntity;
import dev.kryptx.stockframe.network.SaveMonitorConfigPayload;
import dev.kryptx.stockframe.storage.CountStyle;
import dev.kryptx.stockframe.storage.ResourceKind;
import dev.kryptx.stockframe.storage.SelectedItem;
import dev.kryptx.stockframe.storage.StorageReader;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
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
 * {@code -Dstockframe.devshot=<scene>}. It builds a test scene high above the player with commands, takes screenshots
 * into {@code run/screenshots/}, removes the scene again and closes the game. Without the system property it does
 * nothing at all, so it is inert in the normal {@code runClient}.
 */
@Mod(value = StockFrame.MODID, dist = Dist.CLIENT)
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
        // The dev test block is always registered in dev runs (devtools never ships), so test worlds stay loadable.
        DevBlocks.register(modEventBus);
        this.scene = System.getProperty("stockframe.devshot");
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
            case "m4" -> planM4(player);
            case "a" -> planPhaseA(player);
            case "b" -> planPhaseB(player);
            default -> LOG.warn("[devshot] unknown scene '{}', nothing to do", scene);
        }
    }

    /**
     * Phase B: AE2. Builds a real powered ME network (controller + creative energy cell + drive with a 4k item cell and
     * a 4k fluid cell), inserts items and fluids through AE2's own storage API, then links screens to THREE different
     * blocks of that network: each must show the whole network. Also logs whether the Linker accepts AE2 blocks.
     */
    private void planPhaseB(BlockPos player) {
        int x = player.getX() - 6;
        int y = player.getY() + 40;
        int z = player.getZ();
        BlockPos controller = new BlockPos(x - 3, y, z - 3);
        BlockPos energyCell = new BlockPos(x - 4, y, z - 3);
        BlockPos drive = new BlockPos(x - 2, y, z - 3);
        String monitor = "stockframe:display_monitor[facing=south]";

        cmd("time set noon");
        cmd("weather clear");
        cmd("fill " + (x + 4) + " " + y + " " + (z + 8) + " " + (x + 6) + " " + y + " " + (z + 10) + " minecraft:glass");
        cmd("setblock " + at(energyCell) + " ae2:creative_energy_cell");
        cmd("setblock " + at(controller) + " ae2:controller");
        cmd("setblock " + at(drive) + " ae2:drive");
        steps.add(new Wait(10));
        onServer(level -> {
            if (level.getBlockEntity(drive) instanceof appeng.blockentity.storage.DriveBlockEntity driveEntity) {
                driveEntity.getInternalInventory().addItems(new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse("ae2:item_storage_cell_4k"))));
                driveEntity.getInternalInventory().addItems(new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse("ae2:fluid_storage_cell_4k"))));
                LOG.info("[devshot] AE2 drive: cells inserted");
            } else {
                LOG.warn("[devshot] AE2 drive block entity NOT found at {}", drive);
            }
        });
        steps.add(new Wait(60)); // let the network boot and see the cells
        onServer(level -> {
            // AE2 only returns a node for a side it is EXPOSED on; asking with a null side always returns null
            // (IGridConnectedBlockEntity.getGridNode checks isExposedOnSide). Same lookup as Ae2NetworkAdapter.
            appeng.api.networking.IGrid grid = null;
            if (level.getBlockEntity(controller) instanceof appeng.api.networking.IInWorldGridNodeHost host) {
                for (net.minecraft.core.Direction side : net.minecraft.core.Direction.values()) {
                    if (host.getGridNode(side) != null) {
                        grid = host.getGridNode(side).getGrid();
                        break;
                    }
                }
            }
            if (grid == null) {
                LOG.warn("[devshot] AE2 grid NOT formed");
                return;
            }
            var storage = grid.getStorageService().getInventory();
            var source = appeng.api.networking.security.IActionSource.empty();
            var mode = appeng.api.config.Actionable.MODULATE;
            long iron = storage.insert(appeng.api.stacks.AEItemKey.of(Items.IRON_INGOT), 1500, mode, source);
            long gold = storage.insert(appeng.api.stacks.AEItemKey.of(Items.GOLD_INGOT), 300, mode, source);
            long redstone = storage.insert(appeng.api.stacks.AEItemKey.of(Items.REDSTONE), 2000, mode, source);
            long diamond = storage.insert(appeng.api.stacks.AEItemKey.of(Items.DIAMOND), 42, mode, source);
            long water = storage.insert(appeng.api.stacks.AEFluidKey.of(Fluids.WATER), 64_000, mode, source);
            long lava = storage.insert(appeng.api.stacks.AEFluidKey.of(Fluids.LAVA), 12_000, mode, source);
            LOG.info("[devshot] AE2 inserted iron={} gold={} redstone={} diamond={} water={} lava={} (grid size {})",
                    iron, gold, redstone, diamond, water, lava, grid.size());
            LOG.info("[devshot] Linker accepts controller={} drive={} energyCell={}",
                    StorageReader.hasAnyStorage(level, controller), StorageReader.hasAnyStorage(level, drive),
                    StorageReader.hasAnyStorage(level, energyCell));
        });

        cmd("fill " + x + " " + y + " " + z + " " + (x + 3) + " " + (y + 2) + " " + z + " " + monitor + link(controller));       // A: controller
        cmd("fill " + (x + 5) + " " + (y + 1) + " " + z + " " + (x + 8) + " " + (y + 2) + " " + z + " " + monitor + link(drive));  // B: drive, picks
        cmd("fill " + (x + 10) + " " + (y + 1) + " " + z + " " + (x + 12) + " " + (y + 2) + " " + z + " " + monitor + link(energyCell)); // C: energy cell
        steps.add(new Wait(10));
        configure(new BlockPos(x + 5, y + 2, z), List.of(
                new SelectedItem(ResourceKind.ITEM, id("iron_ingot"), "Iron (ME)"),
                new SelectedItem(ResourceKind.FLUID, id("water"), ""),
                new SelectedItem(ResourceKind.ITEM, id("diamond"), ""),
                new SelectedItem(ResourceKind.ITEM, id("netherite_ingot"), "")), CountStyle.GROUPED);

        cmd("tp @s " + (x + 5) + ".5 " + (y + 1) + " " + (z + 9) + ".5 180 0");
        steps.add(new Wait(60));
        steps.add(new Shot("b-1-ae2"));

        // Clean up: take the cells out first so breaking the drive drops nothing, then clear the scene.
        onServer(level -> {
            if (level.getBlockEntity(drive) instanceof appeng.blockentity.storage.DriveBlockEntity driveEntity) {
                for (int slot = 0; slot < driveEntity.getInternalInventory().size(); slot++) {
                    driveEntity.getInternalInventory().setItemDirect(slot, ItemStack.EMPTY);
                }
            }
        });
        steps.add(new Wait(5));
        cmd("fill " + (x - 5) + " " + (y - 1) + " " + (z - 4) + " " + (x + 13) + " " + (y + 3) + " " + (z + 11) + " minecraft:air");
        cmd("kill @e[type=item,x=" + x + ",y=" + y + ",z=" + z + ",distance=..30]");
        cmd("tp @s " + player.getX() + ".5 " + player.getY() + " " + player.getZ() + ".5");
        steps.add(new Wait(40));
        steps.add(new Quit());
        LOG.info("[devshot] planned {} steps around {}", steps.size(), player);
    }

    private static String at(BlockPos pos) {
        return pos.getX() + " " + pos.getY() + " " + pos.getZ();
    }

    private static String link(BlockPos pos) {
        return "{Linked:[I;" + pos.getX() + "," + pos.getY() + "," + pos.getZ() + "]}";
    }

    /** Runs code on the server thread against the overworld, in step order. */
    private void onServer(java.util.function.Consumer<net.minecraft.server.level.ServerLevel> work) {
        steps.add(new Action(() -> {
            MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
            server.execute(() -> work.accept(server.overworld()));
        }));
        steps.add(new Wait(2));
    }

    /**
     * Phase A: fluids and energy. The dev storage block exposes items, fluids and energy at once. A: auto mode (energy
     * first, lava summed across two tanks, iron across two slots). B: picks mixing all three kinds, with labels and a
     * fluid that is absent (0 mB). C: a vanilla lava cauldron (NeoForge's cauldron wrapper). Then the menu.
     */
    private void planPhaseA(BlockPos player) {
        int x = player.getX() - 6;
        int y = player.getY() + 40;
        int z = player.getZ();
        String storage = (x - 2) + " " + y + " " + (z - 2);
        String cauldron = (x + 11) + " " + y + " " + (z - 2);
        String storageLink = "{Linked:[I;" + (x - 2) + "," + y + "," + (z - 2) + "]}";
        String cauldronLink = "{Linked:[I;" + (x + 11) + "," + y + "," + (z - 2) + "]}";
        String monitor = "stockframe:display_monitor[facing=south]";

        cmd("time set noon");
        cmd("weather clear");
        cmd("fill " + (x + 4) + " " + y + " " + (z + 8) + " " + (x + 6) + " " + y + " " + (z + 10) + " minecraft:glass");
        cmd("setblock " + storage + " stockframe:dev_storage");
        cmd("setblock " + cauldron + " minecraft:lava_cauldron");
        cmd("fill " + x + " " + y + " " + z + " " + (x + 3) + " " + (y + 2) + " " + z + " " + monitor + storageLink);              // A
        cmd("fill " + (x + 5) + " " + (y + 1) + " " + z + " " + (x + 8) + " " + (y + 2) + " " + z + " " + monitor + storageLink);  // B
        cmd("fill " + (x + 10) + " " + (y + 1) + " " + z + " " + (x + 11) + " " + (y + 1) + " " + z + " " + monitor + cauldronLink); // C
        steps.add(new Wait(10));
        BlockPos pickedOrigin = new BlockPos(x + 5, y + 2, z);
        configure(pickedOrigin, List.of(
                new SelectedItem(ResourceKind.ENERGY, Identifier.fromNamespaceAndPath(StockFrame.MODID, "energy"), "Battery"),
                new SelectedItem(ResourceKind.FLUID, id("lava"), ""),
                new SelectedItem(ResourceKind.FLUID, id("water"), "Coolant"),
                new SelectedItem(ResourceKind.ITEM, id("copper_ingot"), ""),
                new SelectedItem(ResourceKind.FLUID, Identifier.fromNamespaceAndPath("minecraft", "flowing_lava"), "Should be 0")),
                CountStyle.GROUPED);

        cmd("tp @s " + (x + 5) + ".5 " + (y + 1) + " " + (z + 9) + ".5 180 0");
        steps.add(new Wait(60));
        steps.add(new Shot("a-1-screens"));

        steps.add(new Action(() -> {
            Minecraft mc = Minecraft.getInstance();
            MinecraftServer server = mc.getSingleplayerServer();
            ServerPlayer serverPlayer = server.getPlayerList().getPlayer(mc.player.getUUID());
            server.execute(() -> {
                if (serverPlayer.level().getBlockEntity(pickedOrigin) instanceof DisplayMonitorBlockEntity screen) {
                    screen.openConfig(serverPlayer);
                }
            });
        }));
        steps.add(new Wait(20));
        steps.add(new Shot("a-2-menu"));
        steps.add(new Action(() -> {
            Screen screen = Minecraft.getInstance().screen;
            if (screen != null) {
                for (var child : screen.children()) {
                    if (child instanceof EditBox box) {
                        box.setValue("lava");
                        break;
                    }
                }
            }
        }));
        steps.add(new Wait(10));
        steps.add(new Shot("a-3-menu-search"));
        steps.add(new Action(() -> Minecraft.getInstance().setScreen(null)));

        cmd("fill " + (x - 3) + " " + (y - 1) + " " + (z - 3) + " " + (x + 12) + " " + (y + 3) + " " + (z + 11) + " minecraft:air");
        cmd("tp @s " + player.getX() + ".5 " + player.getY() + " " + player.getZ() + ".5");
        steps.add(new Wait(40));
        steps.add(new Quit());
        LOG.info("[devshot] planned {} steps around {}", steps.size(), player);
    }

    /**
     * Milestone 4: polish. Auto mode with tied amounts (must sort by name), GROUPED and SHORT number styles, a tall
     * screen with two picks (must be vertically centred), day and night (the screen face must glow), the menu's
     * Numbers button, and a log check that both recipes loaded.
     */
    private void planM4(BlockPos player) {
        int x = player.getX() - 8;
        int y = player.getY() + 40;
        int z = player.getZ();
        String chest = (x - 2) + " " + y + " " + (z - 2);
        String link = "{Linked:[I;" + (x - 2) + "," + y + "," + (z - 2) + "]}";
        String monitor = "stockframe:display_monitor[facing=south]" + link;

        cmd("time set noon");
        cmd("weather clear");
        cmd("fill " + (x + 6) + " " + y + " " + (z + 10) + " " + (x + 8) + " " + y + " " + (z + 12) + " minecraft:glass");
        cmd("setblock " + chest + " minecraft:chest");
        int slot = 0;
        for (int i = 0; i < 19; i++) {
            cmd("item replace block " + chest + " container." + slot++ + " with minecraft:cobblestone 64"); // 1216
        }
        for (int i = 0; i < 3; i++) {
            cmd("item replace block " + chest + " container." + slot++ + " with minecraft:iron_ingot 64"); // 192
        }
        // Three items tied at 64: auto mode must list them alphabetically (Coal, Gold Ingot, Redstone Dust).
        for (String item : new String[] {"redstone", "gold_ingot", "coal"}) {
            cmd("item replace block " + chest + " container." + slot++ + " with minecraft:" + item + " 64");
        }
        cmd("item replace block " + chest + " container." + slot++ + " with minecraft:diamond 12");
        cmd("item replace block " + chest + " container." + slot++ + " with minecraft:glass 7");
        int usedSlots = slot;

        cmd("fill " + x + " " + y + " " + z + " " + (x + 3) + " " + (y + 2) + " " + z + " " + monitor);             // A auto
        cmd("fill " + (x + 5) + " " + (y + 1) + " " + z + " " + (x + 7) + " " + (y + 2) + " " + z + " " + monitor);  // B grouped
        cmd("fill " + (x + 9) + " " + (y + 1) + " " + z + " " + (x + 11) + " " + (y + 2) + " " + z + " " + monitor); // C short
        cmd("fill " + (x + 13) + " " + y + " " + z + " " + (x + 14) + " " + (y + 3) + " " + z + " " + monitor);      // D tall
        steps.add(new Wait(10));
        configure(new BlockPos(x + 5, y + 2, z), List.of(), CountStyle.GROUPED);
        configure(new BlockPos(x + 9, y + 2, z), List.of(), CountStyle.SHORT);
        configure(new BlockPos(x + 13, y + 3, z),
                List.of(new SelectedItem(id("diamond"), ""), new SelectedItem(id("glass"), "")), CountStyle.EXACT);

        cmd("tp @s " + (x + 7) + ".5 " + (y + 1) + " " + (z + 11) + ".5 180 0");
        steps.add(new Wait(60));
        steps.add(new Shot("m4-1-day"));
        cmd("time set midnight");
        steps.add(new Wait(40));
        steps.add(new Shot("m4-2-night"));

        BlockPos menuOrigin = new BlockPos(x, y + 2, z);
        steps.add(new Action(() -> {
            Minecraft mc = Minecraft.getInstance();
            MinecraftServer server = mc.getSingleplayerServer();
            ServerPlayer serverPlayer = server.getPlayerList().getPlayer(mc.player.getUUID());
            server.execute(() -> {
                if (serverPlayer.level().getBlockEntity(menuOrigin) instanceof DisplayMonitorBlockEntity screen) {
                    screen.openConfig(serverPlayer);
                }
            });
        }));
        steps.add(new Wait(20));
        steps.add(new Shot("m4-3-menu"));
        steps.add(new Action(() -> Minecraft.getInstance().setScreen(null)));

        steps.add(new Action(() -> {
            MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
            for (String recipe : new String[] {"display_monitor", "link_tool"}) {
                boolean loaded = server.getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE,
                        Identifier.fromNamespaceAndPath(StockFrame.MODID, recipe))).isPresent();
                LOG.info("[devshot] recipe {} {}", recipe, loaded ? "LOADED" : "MISSING");
            }
        }));

        cmd("time set noon");
        for (int i = 0; i < usedSlots; i++) {
            cmd("item replace block " + chest + " container." + i + " with minecraft:air");
        }
        cmd("fill " + (x - 3) + " " + (y - 1) + " " + (z - 3) + " " + (x + 15) + " " + (y + 4) + " " + (z + 13) + " minecraft:air");
        cmd("tp @s " + player.getX() + ".5 " + player.getY() + " " + player.getZ() + ".5");
        steps.add(new Wait(40));
        steps.add(new Quit());
        LOG.info("[devshot] planned {} steps around {}", steps.size(), player);
    }

    /** Sets a screen's picks and number style directly on the server (the network path was verified in m3). */
    private void configure(BlockPos origin, List<SelectedItem> picks, CountStyle style) {
        steps.add(new Action(() -> {
            MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
            server.execute(() -> {
                if (server.overworld().getBlockEntity(origin) instanceof DisplayMonitorBlockEntity screen) {
                    screen.configureScreen(picks, style);
                }
            });
        }));
        steps.add(new Wait(2));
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
                + " stockframe:display_monitor[facing=south]" + link);
        cmd("tp @s " + (x + 2) + ".0 " + y + " " + (z + 5) + ".5 180 -6");
        steps.add(new Wait(60));
        steps.add(new Shot("m3-1-auto"));

        // Diamond first, iron relabelled, netherite (none in the chest -> must show 0), then redstone and coal.
        steps.add(new Action(() -> ClientPacketDistributor.sendToServer(new SaveMonitorConfigPayload(origin, List.of(
                new SelectedItem(id("diamond"), ""),
                new SelectedItem(id("iron_ingot"), "Iron (for plates)"),
                new SelectedItem(id("netherite_ingot"), ""),
                new SelectedItem(id("redstone"), ""),
                new SelectedItem(id("coal"), "")), CountStyle.EXACT))));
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
        steps.add(new Action(() -> ClientPacketDistributor.sendToServer(new SaveMonitorConfigPayload(origin, List.of(), CountStyle.EXACT))));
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
        String monitor = "stockframe:display_monitor[facing=south]";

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

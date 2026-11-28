package dev.kryptx.stockframe.devtools;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.IInWorldGridNodeHost;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.storage.DriveBlockEntity;
import dev.kryptx.stockframe.storage.CountStyle;
import dev.kryptx.stockframe.storage.ResourceKind;
import dev.kryptx.stockframe.storage.SelectedItem;
import dev.kryptx.stockframe.storage.StorageReader;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;

/**
 * DEV ONLY. Phase B harness scene (AE2), kept in its OWN class on purpose: every AE2 type the scene needs lives here, so
 * {@link DevShots} never mentions one. The JVM loads the types a class's methods use when it links that class; when
 * DevShots held this code, a dev run without AE2 failed with "NoClassDefFoundError: appeng/api/stacks/AEKey" even
 * though the scene never ran. DevShots only calls {@link #plan} after checking that AE2 is loaded.
 *
 * <p>Builds a real powered ME network (controller + creative energy cell + drive with a 4k item cell and a 4k fluid
 * cell), inserts items and fluids through AE2's own storage API, then links screens to THREE different blocks of that
 * network: each must show the whole network. Also logs whether the Linker accepts AE2 blocks.
 */
final class DevAe2Scene {

    private DevAe2Scene() {}

    static void plan(DevShots shots, BlockPos player) {
        int x = player.getX() - 6;
        int y = player.getY() + 40;
        int z = player.getZ();
        BlockPos controller = new BlockPos(x - 3, y, z - 3);
        BlockPos energyCell = new BlockPos(x - 4, y, z - 3);
        BlockPos drive = new BlockPos(x - 2, y, z - 3);
        String monitor = "stockframe:display_monitor[facing=south]";

        shots.cmd("time set noon");
        shots.cmd("weather clear");
        shots.cmd("fill " + (x + 4) + " " + y + " " + (z + 8) + " " + (x + 6) + " " + y + " " + (z + 10) + " minecraft:glass");
        shots.cmd("setblock " + DevShots.at(energyCell) + " ae2:creative_energy_cell");
        shots.cmd("setblock " + DevShots.at(controller) + " ae2:controller");
        shots.cmd("setblock " + DevShots.at(drive) + " ae2:drive");
        shots.pause(10);
        shots.onServer(level -> {
            if (level.getBlockEntity(drive) instanceof DriveBlockEntity driveEntity) {
                driveEntity.getInternalInventory().addItems(new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation("ae2:item_storage_cell_4k"))));
                driveEntity.getInternalInventory().addItems(new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation("ae2:fluid_storage_cell_4k"))));
                DevShots.LOG.info("[devshot] AE2 drive: cells inserted");
            } else {
                DevShots.LOG.warn("[devshot] AE2 drive block entity NOT found at {}", drive);
            }
        });
        shots.pause(60); // let the network boot and see the cells
        shots.onServer(level -> {
            // AE2 only returns a node for a side it is EXPOSED on; asking with a null side always returns null
            // (IGridConnectedBlockEntity.getGridNode checks isExposedOnSide). Same lookup as Ae2NetworkAdapter.
            IGrid grid = null;
            if (level.getBlockEntity(controller) instanceof IInWorldGridNodeHost host) {
                for (Direction side : Direction.values()) {
                    if (host.getGridNode(side) != null) {
                        grid = host.getGridNode(side).getGrid();
                        break;
                    }
                }
            }
            if (grid == null) {
                DevShots.LOG.warn("[devshot] AE2 grid NOT formed");
                return;
            }
            var storage = grid.getStorageService().getInventory();
            var source = IActionSource.empty();
            var mode = Actionable.MODULATE;
            long iron = storage.insert(AEItemKey.of(Items.IRON_INGOT), 1500, mode, source);
            long gold = storage.insert(AEItemKey.of(Items.GOLD_INGOT), 300, mode, source);
            long redstone = storage.insert(AEItemKey.of(Items.REDSTONE), 2000, mode, source);
            long diamond = storage.insert(AEItemKey.of(Items.DIAMOND), 42, mode, source);
            long perMb = AEFluidKey.AMOUNT_BUCKET / 1000; // 1 on Forge, 81 droplets on Fabric
            long water = storage.insert(AEFluidKey.of(Fluids.WATER), 64_000 * perMb, mode, source) / perMb;
            long lava = storage.insert(AEFluidKey.of(Fluids.LAVA), 12_000 * perMb, mode, source) / perMb;
            DevShots.LOG.info("[devshot] AE2 inserted iron={} gold={} redstone={} diamond={} water={} lava={} (grid size {})",
                    iron, gold, redstone, diamond, water, lava, grid.size());
            DevShots.LOG.info("[devshot] Linker accepts controller={} drive={} energyCell={}",
                    StorageReader.hasAnyStorage(level, controller), StorageReader.hasAnyStorage(level, drive),
                    StorageReader.hasAnyStorage(level, energyCell));
        });

        shots.cmd("fill " + x + " " + y + " " + z + " " + (x + 3) + " " + (y + 2) + " " + z + " " + monitor + DevShots.link(controller));       // A: controller
        shots.cmd("fill " + (x + 5) + " " + (y + 1) + " " + z + " " + (x + 8) + " " + (y + 2) + " " + z + " " + monitor + DevShots.link(drive));  // B: drive, picks
        shots.cmd("fill " + (x + 10) + " " + (y + 1) + " " + z + " " + (x + 12) + " " + (y + 2) + " " + z + " " + monitor + DevShots.link(energyCell)); // C: energy cell
        shots.pause(10);
        shots.configure(new BlockPos(x + 5, y + 2, z), List.of(
                new SelectedItem(ResourceKind.ITEM, DevShots.id("iron_ingot"), "Iron (ME)"),
                new SelectedItem(ResourceKind.FLUID, DevShots.id("water"), ""),
                new SelectedItem(ResourceKind.ITEM, DevShots.id("diamond"), ""),
                new SelectedItem(ResourceKind.ITEM, DevShots.id("netherite_ingot"), "")), CountStyle.GROUPED);

        shots.pause(40);
        shots.onServer(level -> { // what StockFrame reads from each linked block
            boolean pass = true;
            for (BlockPos linked : List.of(controller, drive, energyCell)) {
                dev.kryptx.stockframe.storage.StorageSnapshot s = StorageReader.read(level, linked);
                long iron = s == null ? -1 : s.amountOf(ResourceKind.ITEM, DevShots.id("iron_ingot"));
                long water = s == null ? -1 : s.amountOf(ResourceKind.FLUID, DevShots.id("water"));
                pass &= iron == 1500 && water == 64_000;
                DevShots.LOG.info("[devshot] b read at {}: iron {}, water {} mB", linked, iron, water);
            }
            DevShots.LOG.info("[devshot] b {} every linked block shows the whole network (1500 iron, 64000 mB water)",
                    pass ? "PASS" : "FAIL");
        });
        shots.cmd("tp @s " + (x + 5) + ".5 " + (y + 1) + " " + (z + 9) + ".5 180 0");
        shots.pause(30);
        shots.shot("b-1-ae2");

        // Clean up: take the cells out first so breaking the drive drops nothing, then clear the scene.
        shots.onServer(level -> {
            if (level.getBlockEntity(drive) instanceof DriveBlockEntity driveEntity) {
                for (int slot = 0; slot < driveEntity.getInternalInventory().size(); slot++) {
                    driveEntity.getInternalInventory().setItemDirect(slot, ItemStack.EMPTY);
                }
            }
        });
        shots.pause(5);
        shots.cmd("fill " + (x - 5) + " " + (y - 1) + " " + (z - 4) + " " + (x + 13) + " " + (y + 3) + " " + (z + 11) + " minecraft:air");
        shots.cmd("kill @e[type=item,x=" + x + ",y=" + y + ",z=" + z + ",distance=..30]");
        shots.cmd("tp @s " + player.getX() + ".5 " + player.getY() + " " + player.getZ() + ".5");
        shots.finish(player);
    }
}

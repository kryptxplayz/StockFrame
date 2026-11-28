package dev.kryptx.stockframe.devtools;

import dev.kryptx.stockframe.storage.CountStyle;
import dev.kryptx.stockframe.storage.ResourceKind;
import dev.kryptx.stockframe.storage.SelectedItem;
import dev.kryptx.stockframe.storage.StorageReader;
import dev.kryptx.stockframe.storage.StorageSnapshot;
import java.util.List;
import mekanism.api.MekanismAPI;
import mekanism.api.chemical.gas.GasStack;
import mekanism.api.chemical.infuse.InfusionStack;
import mekanism.common.tile.TileEntityChemicalTank;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

/**
 * DEV ONLY. Scene {@code f3} (Mekanism 10.4 chemicals, Forge 1.20.1), in its OWN class so DevShots never names a
 * Mekanism type. Two Basic Chemical Tanks: one filled with hydrogen (a GAS), one with carbon (an INFUSION TYPE, which
 * has its own registry on 10.4). Screens: A (hydrogen tank, auto), B (picks + labels: hydrogen, oxygen and sulfuric
 * acid, the last two at 0), C (carbon tank, auto). Logs "[devshot] f3 PASS/FAIL" from what StockFrame reads, then
 * opens the menu (chemicals in storage, and in "everything").
 */
final class DevMekanismScene {

    private DevMekanismScene() {}

    static void plan(DevShots shots, BlockPos player) {
        int x = player.getX() - 6;
        int y = player.getY() + 40;
        int z = player.getZ();
        BlockPos gasTank = new BlockPos(x - 2, y, z - 2);
        BlockPos carbonTank = new BlockPos(x + 11, y, z - 2);
        String monitor = "stockframe:display_monitor[facing=south]";

        shots.cmd("time set noon");
        shots.cmd("weather clear");
        shots.cmd("setblock " + DevShots.at(gasTank) + " mekanism:basic_chemical_tank");
        shots.cmd("setblock " + DevShots.at(carbonTank) + " mekanism:basic_chemical_tank");
        shots.pause(10);
        shots.onServer(level -> {
            // Filled through Mekanism's own tank (dev only: these are Mekanism internals), the way the block fills itself.
            if (!(level.getBlockEntity(gasTank) instanceof TileEntityChemicalTank gas)
                    || !(level.getBlockEntity(carbonTank) instanceof TileEntityChemicalTank carbon)) {
                DevShots.LOG.info("[devshot] f3 FAIL Mekanism chemical tanks NOT found at {} / {}", gasTank, carbonTank);
                return;
            }
            gas.getChemicalTank().getGasTank().setStack(new GasStack(MekanismAPI.gasRegistry().getValue(mek("hydrogen")), 32_000));
            carbon.getChemicalTank().getInfusionTank().setStack(
                    new InfusionStack(MekanismAPI.infuseTypeRegistry().getValue(mek("carbon")), 1_000));
            DevShots.LOG.info("[devshot] Linker accepts gas tank={} carbon tank={}; chemical ids found: {}",
                    StorageReader.hasAnyStorage(level, gasTank), StorageReader.hasAnyStorage(level, carbonTank),
                    StorageReader.chemicalIds().size());
        });

        shots.cmd("fill " + (x + 4) + " " + y + " " + (z + 8) + " " + (x + 6) + " " + y + " " + (z + 10) + " minecraft:glass");
        shots.cmd("fill " + x + " " + (y + 1) + " " + z + " " + (x + 3) + " " + (y + 2) + " " + z + " " + monitor + DevShots.link(gasTank)); // A
        shots.cmd("fill " + (x + 5) + " " + (y + 1) + " " + z + " " + (x + 8) + " " + (y + 2) + " " + z + " " + monitor + DevShots.link(gasTank)); // B
        shots.cmd("fill " + (x + 10) + " " + (y + 1) + " " + z + " " + (x + 11) + " " + (y + 1) + " " + z + " " + monitor + DevShots.link(carbonTank)); // C
        shots.pause(10);
        shots.configure(new BlockPos(x + 5, y + 2, z), List.of(
                new SelectedItem(ResourceKind.CHEMICAL, StorageReader.chemicalId("gas", mek("hydrogen")), "H2 tank"),
                new SelectedItem(ResourceKind.CHEMICAL, StorageReader.chemicalId("gas", mek("oxygen")), ""),
                new SelectedItem(ResourceKind.CHEMICAL, StorageReader.chemicalId("gas", mek("sulfuric_acid")), "")), CountStyle.GROUPED);
        shots.pause(40);
        shots.onServer(level -> {
            StorageSnapshot gas = StorageReader.read(level, gasTank);
            StorageSnapshot carbon = StorageReader.read(level, carbonTank);
            long hydrogen = gas == null ? -1 : gas.amountOf(ResourceKind.CHEMICAL, StorageReader.chemicalId("gas", mek("hydrogen")));
            long infusion = carbon == null ? -1 : carbon.amountOf(ResourceKind.CHEMICAL, StorageReader.chemicalId("infuse_type", mek("carbon")));
            boolean valid = StorageReader.isChemical(StorageReader.chemicalId("gas", mek("oxygen")))
                    && StorageReader.isChemical(StorageReader.chemicalId("infuse_type", mek("carbon")))
                    && !StorageReader.isChemical(StorageReader.chemicalId("gas", mek("empty")));
            boolean pass = hydrogen == 32_000 && infusion == 1_000 && valid;
            DevShots.LOG.info("[devshot] f3 {} hydrogen {} mB (expected 32000), carbon {} mB (expected 1000), ids valid {}",
                    pass ? "PASS" : "FAIL", hydrogen, infusion, valid);
        });

        shots.cmd("tp @s " + (x + 5) + ".5 " + (y + 1) + " " + (z + 9) + ".5 180 0");
        shots.pause(40);
        shots.shot("f3-1-chemicals");

        shots.openMenu(new BlockPos(x, y + 2, z)); // screen A: the hydrogen tank
        shots.pause(20);
        shots.shot("f3-2-menu");
        shots.click("screen.stockframe.config.source_storage"); // -> "Showing: everything"
        shots.searchMenu("acid");
        shots.pause(10);
        shots.shot("f3-3-menu-everything");
        shots.closeScreen();

        // QIO (Kryptx, 2026-11-28: his QIO Dashboard read "Empty"): a drive array (with a drive) and a dashboard tuned to one
        // frequency, items inserted through the frequency. Screens on the dashboard and on the drive array must both show
        // the whole frequency. Frequency first, then the drive, so the array hands the drive to that frequency.
        BlockPos driveArray = new BlockPos(x + 14, y, z - 2);
        BlockPos dashboard = new BlockPos(x + 16, y, z - 2);
        shots.cmd("setblock " + DevShots.at(driveArray) + " mekanism:qio_drive_array");
        shots.cmd("setblock " + DevShots.at(dashboard) + " mekanism:qio_dashboard");
        shots.pause(10);
        shots.onServer(level -> {
            java.util.UUID owner = level.players().get(0).getUUID();
            var identity = new mekanism.common.lib.frequency.Frequency.FrequencyIdentity("StockFrame test", true);
            for (BlockPos qio : List.of(driveArray, dashboard)) {
                if (level.getBlockEntity(qio) instanceof mekanism.common.tile.base.TileEntityMekanism tile) {
                    tile.getFrequencyComponent().setFrequencyFromData(mekanism.common.lib.frequency.FrequencyType.QIO, identity, owner);
                }
            }
        });
        shots.pause(10);
        shots.onServer(level -> {
            if (level.getBlockEntity(driveArray) instanceof mekanism.common.tile.qio.TileEntityQIODriveArray array) {
                array.getDriveSlots().get(0).setStack(new net.minecraft.world.item.ItemStack(
                        net.minecraft.core.registries.BuiltInRegistries.ITEM.get(mek("qio_drive_base"))));
            }
        });
        shots.pause(10);
        shots.onServer(level -> {
            mekanism.api.inventory.qio.IQIOFrequency frequency =
                    level.getBlockEntity(driveArray) instanceof mekanism.api.inventory.qio.IQIOComponent qio ? qio.getQIOFrequency() : null;
            if (frequency == null) {
                DevShots.LOG.warn("[devshot] f3 QIO frequency NOT set on the drive array");
                return;
            }
            long iron = frequency.massInsert(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_INGOT), 1500,
                    mekanism.api.Action.EXECUTE);
            long gold = frequency.massInsert(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.GOLD_INGOT), 300,
                    mekanism.api.Action.EXECUTE);
            DevShots.LOG.info("[devshot] f3 QIO massInsert returned iron {} gold {}; Linker accepts dashboard={} array={}", iron, gold,
                    StorageReader.hasAnyStorage(level, dashboard), StorageReader.hasAnyStorage(level, driveArray));
        });
        shots.pause(10);
        shots.cmd("fill " + (x + 13) + " " + (y + 1) + " " + z + " " + (x + 14) + " " + (y + 1) + " " + z + " " + monitor + DevShots.link(dashboard)); // D
        shots.cmd("fill " + (x + 16) + " " + (y + 1) + " " + z + " " + (x + 17) + " " + (y + 1) + " " + z + " " + monitor + DevShots.link(driveArray)); // E
        shots.pause(30);
        shots.onServer(level -> {
            boolean pass = true;
            for (BlockPos qio : List.of(dashboard, driveArray)) {
                dev.kryptx.stockframe.storage.StorageSnapshot s = StorageReader.read(level, qio);
                long iron = s == null ? -1 : s.amountOf(ResourceKind.ITEM, DevShots.id("iron_ingot"));
                long gold = s == null ? -1 : s.amountOf(ResourceKind.ITEM, DevShots.id("gold_ingot"));
                pass &= iron == 1500 && gold == 300;
                DevShots.LOG.info("[devshot] f3 QIO read at {}: iron {}, gold {}", qio, iron, gold);
            }
            DevShots.LOG.info("[devshot] f3 {} every QIO block shows the whole frequency (1500 iron, 300 gold)", pass ? "PASS" : "FAIL");
        });
        shots.cmd("tp @s " + (x + 15) + ".5 " + (y + 1) + " " + (z + 6) + ".5 180 0");
        shots.pause(40);
        shots.shot("f3-4-qio");

        shots.cmd("fill " + (x - 3) + " " + (y - 1) + " " + (z - 3) + " " + (x + 18) + " " + (y + 3) + " " + (z + 11) + " minecraft:air");
        shots.cmd("kill @e[type=item,x=" + x + ",y=" + y + ",z=" + z + ",distance=..30]");
        shots.cmd("tp @s " + player.getX() + ".5 " + player.getY() + " " + player.getZ() + ".5");
        shots.finish(player);
    }

    private static ResourceLocation mek(String path) {
        return new ResourceLocation("mekanism", path);
    }
}

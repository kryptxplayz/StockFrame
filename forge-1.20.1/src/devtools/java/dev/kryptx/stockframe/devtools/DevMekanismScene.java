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

        shots.cmd("fill " + (x - 3) + " " + (y - 1) + " " + (z - 3) + " " + (x + 12) + " " + (y + 3) + " " + (z + 11) + " minecraft:air");
        shots.cmd("kill @e[type=item,x=" + x + ",y=" + y + ",z=" + z + ",distance=..30]");
        shots.cmd("tp @s " + player.getX() + ".5 " + player.getY() + " " + player.getZ() + ".5");
        shots.finish(player);
    }

    private static ResourceLocation mek(String path) {
        return new ResourceLocation("mekanism", path);
    }
}

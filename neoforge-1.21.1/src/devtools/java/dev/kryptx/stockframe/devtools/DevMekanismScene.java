package dev.kryptx.stockframe.devtools;

import dev.kryptx.stockframe.storage.CountStyle;
import dev.kryptx.stockframe.storage.ResourceKind;
import dev.kryptx.stockframe.storage.SelectedItem;
import dev.kryptx.stockframe.storage.StorageReader;
import java.util.List;
import mekanism.api.MekanismAPI;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.chemical.IChemicalHandler;
import mekanism.api.chemical.IChemicalTank;
import mekanism.api.chemical.IMekanismChemicalHandler;
import mekanism.api.energy.IMekanismStrictEnergyHandler;
import mekanism.api.fluid.IMekanismFluidHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * DEV ONLY. Phase F3 scene (Mekanism chemicals), in its OWN class like the AE2 and RS scenes: every Mekanism type the
 * scene needs lives here, so {@link DevShots} never mentions one (it calls {@link #plan} only when Mekanism is loaded).
 *
 * <p>A Basic Chemical Tank filled with hydrogen, and an Electrolytic Separator given energy, water, hydrogen and oxygen
 * through the standard and Mekanism capabilities. Screens: A (separator, auto mode) must show energy, water, hydrogen,
 * oxygen in that order (the standard reading MERGED with the chemical reader); B (tank, picks + labels) must show
 * hydrogen and two chemicals at 0; C (tank, auto). Then the menu: chemicals in storage, and in "everything".
 */
final class DevMekanismScene {

    private static final BlockCapability<IChemicalHandler, Direction> CHEMICAL = BlockCapability.createSided(
            ResourceLocation.fromNamespaceAndPath("mekanism", "chemical_handler"), IChemicalHandler.class);

    private DevMekanismScene() {}

    static void plan(DevShots shots, BlockPos player) {
        int x = player.getX() - 6;
        int y = player.getY() + 40;
        int z = player.getZ();
        BlockPos tank = new BlockPos(x - 2, y, z - 2);
        BlockPos separator = new BlockPos(x + 11, y, z - 2);
        String monitor = "stockframe:display_monitor[facing=south]";

        shots.cmd("time set noon");
        shots.cmd("weather clear");
        shots.cmd("setblock " + DevShots.at(tank) + " mekanism:basic_chemical_tank");
        shots.cmd("setblock " + DevShots.at(separator) + " mekanism:electrolytic_separator");
        shots.pause(10);
        shots.onServer(level -> {
            // Mekanism hands out a READ-ONLY view for the unsided (null) capability: fine for StockFrame, which only
            // reads, but inserting through it does nothing (the first run inserted 0), and no side of a freshly
            // placed separator accepted water or energy either (second run). So everything is set through Mekanism's
            // API on the block entity, the way the machine itself fills its tanks.
            if (!(level.getBlockEntity(tank) instanceof IMekanismChemicalHandler tankChemicals)
                    || !(level.getBlockEntity(separator) instanceof IMekanismChemicalHandler separatorChemicals)
                    || !(level.getBlockEntity(separator) instanceof IMekanismFluidHandler separatorFluids)
                    || !(level.getBlockEntity(separator) instanceof IMekanismStrictEnergyHandler separatorEnergy)) {
                DevShots.LOG.warn("[devshot] Mekanism block entities NOT found at {} / {}", tank, separator);
                return;
            }
            tankChemicals.getChemicalTanks(null).get(0).setStack(stack("hydrogen", 32_000));
            List<IChemicalTank> outputs = separatorChemicals.getChemicalTanks(null);
            outputs.get(0).setStackUnchecked(stack("hydrogen", 4_800)); // the separator's two OUTPUT tanks
            outputs.get(1).setStackUnchecked(stack("oxygen", 2_400));
            separatorFluids.getFluidTanks(null).get(0).setStackUnchecked(new FluidStack(Fluids.WATER, 12_000));
            separatorEnergy.getEnergyContainers(null).get(0).setEnergy(40_000);
            // What StockFrame reads: the unsided views.
            IChemicalHandler chemicals = level.getCapability(CHEMICAL, separator, null);
            IFluidHandler fluids = level.getCapability(Capabilities.FluidHandler.BLOCK, separator, null);
            var energy = level.getCapability(Capabilities.EnergyStorage.BLOCK, separator, null);
            DevShots.LOG.info("[devshot] Mekanism tank holds {} mB; separator read views: chemicals {} / {}, water {}, energy {} FE",
                    tankChemicals.getChemicalTanks(null).get(0).getStack().getAmount(),
                    chemicals == null ? "none" : chemicals.getChemicalInTank(0).getAmount(),
                    chemicals == null ? "none" : chemicals.getChemicalInTank(1).getAmount(),
                    fluids == null ? "none" : fluids.getFluidInTank(0).getAmount(),
                    energy == null ? "none" : energy.getEnergyStored());
            DevShots.LOG.info("[devshot] Linker accepts tank={} separator={}; chemical registry found: {} ids",
                    StorageReader.hasAnyStorage(level, tank), StorageReader.hasAnyStorage(level, separator),
                    StorageReader.chemicalIds().size());
        });

        shots.cmd("fill " + (x + 4) + " " + y + " " + (z + 8) + " " + (x + 6) + " " + y + " " + (z + 10) + " minecraft:glass");
        shots.cmd("fill " + x + " " + y + " " + z + " " + (x + 3) + " " + (y + 2) + " " + z + " " + monitor + DevShots.link(separator)); // A
        shots.cmd("fill " + (x + 5) + " " + (y + 1) + " " + z + " " + (x + 8) + " " + (y + 2) + " " + z + " " + monitor + DevShots.link(tank)); // B
        shots.cmd("fill " + (x + 10) + " " + (y + 1) + " " + z + " " + (x + 11) + " " + (y + 1) + " " + z + " " + monitor + DevShots.link(tank)); // C
        shots.pause(10);
        shots.configure(new BlockPos(x + 5, y + 2, z), List.of(
                new SelectedItem(ResourceKind.CHEMICAL, mek("hydrogen"), "H2 tank"),
                new SelectedItem(ResourceKind.CHEMICAL, mek("oxygen"), ""),
                new SelectedItem(ResourceKind.CHEMICAL, mek("sulfuric_acid"), "")), CountStyle.GROUPED);

        shots.cmd("tp @s " + (x + 5) + ".5 " + (y + 1) + " " + (z + 9) + ".5 180 0");
        shots.pause(60);
        shots.shot("f3-1-chemicals");

        shots.openMenu(new BlockPos(x, y + 2, z)); // screen A: the separator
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
            var identity = new mekanism.common.lib.frequency.Frequency.FrequencyIdentity("StockFrame test",
                    mekanism.api.security.SecurityMode.PUBLIC, owner);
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
        return ResourceLocation.fromNamespaceAndPath("mekanism", path);
    }

    private static ChemicalStack stack(String chemical, long amount) {
        return new ChemicalStack(MekanismAPI.CHEMICAL_REGISTRY.wrapAsHolder(MekanismAPI.CHEMICAL_REGISTRY.get(mek(chemical))), amount);
    }
}

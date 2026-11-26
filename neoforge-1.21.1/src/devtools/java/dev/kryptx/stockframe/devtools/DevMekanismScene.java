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

        shots.cmd("fill " + (x - 3) + " " + (y - 1) + " " + (z - 3) + " " + (x + 12) + " " + (y + 3) + " " + (z + 11) + " minecraft:air");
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

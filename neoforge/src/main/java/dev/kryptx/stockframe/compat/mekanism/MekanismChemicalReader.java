package dev.kryptx.stockframe.compat.mekanism;

import dev.kryptx.stockframe.storage.ResourceContributor;
import dev.kryptx.stockframe.storage.StorageSnapshot;
import java.util.HashMap;
import java.util.Map;
import mekanism.api.MekanismAPI;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.chemical.IChemicalHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.BlockCapability;

/**
 * Mekanism chemicals (gases, infusions, pigments, slurries: one "chemical" type since Mekanism 10.7) from any block that
 * holds them: chemical tanks, machines' input and output tanks. Merged into the standard reading, so a machine shows its
 * energy and fluids AND its chemicals. Only loaded when Mekanism is installed (see {@link MekanismCompat}).
 *
 * <p>Amounts are in mB, as Mekanism shows them. Reads only Mekanism's API package.
 */
final class MekanismChemicalReader implements ResourceContributor {

    /**
     * Mekanism's chemical block capability. Its own holder ({@code mekanism.common.capabilities.Capabilities.CHEMICAL})
     * is internal, not API; NeoForge hands back the SAME capability for the same name and type, so asking by name
     * ("mekanism:chemical_handler", read from Mekanism 10.7.19's bytecode) needs only API classes.
     */
    private static final BlockCapability<IChemicalHandler, Direction> CHEMICAL = BlockCapability.createSided(
            ResourceLocation.fromNamespaceAndPath("mekanism", "chemical_handler"), IChemicalHandler.class);

    @Override
    public boolean handles(Level level, BlockPos pos) {
        return find(level, pos) != null;
    }

    @Override
    public StorageSnapshot read(Level level, BlockPos pos) {
        IChemicalHandler handler = find(level, pos);
        if (handler == null) {
            return null;
        }
        Map<ResourceLocation, Long> totals = new HashMap<>();
        for (int tank = 0; tank < handler.getChemicalTanks(); tank++) {
            ChemicalStack stack = handler.getChemicalInTank(tank);
            if (!stack.isEmpty() && stack.getAmount() > 0) {
                ResourceLocation id = MekanismAPI.CHEMICAL_REGISTRY.getKey(stack.getChemical());
                totals.merge(id, stack.getAmount(), Long::sum);
            }
        }
        return StorageSnapshot.ofChemicals(totals);
    }

    /**
     * The unsided view first: on a Mekanism block it holds EVERY tank, whatever the side configuration. A block that
     * only answers per side: the first side that answers (summing sides would count shared tanks twice).
     */
    private static IChemicalHandler find(Level level, BlockPos pos) {
        IChemicalHandler handler = level.getCapability(CHEMICAL, pos, null);
        if (handler != null) {
            return handler;
        }
        for (Direction side : Direction.values()) {
            handler = level.getCapability(CHEMICAL, pos, side);
            if (handler != null) {
                return handler;
            }
        }
        return null;
    }
}

package dev.kryptx.stockframe.compat.mekanism;

import dev.kryptx.stockframe.storage.ResourceContributor;
import dev.kryptx.stockframe.storage.StorageReader;
import dev.kryptx.stockframe.storage.StorageSnapshot;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.chemical.IChemicalHandler;
import mekanism.api.chemical.gas.IGasHandler;
import mekanism.api.chemical.infuse.IInfusionHandler;
import mekanism.api.chemical.pigment.IPigmentHandler;
import mekanism.api.chemical.slurry.ISlurryHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;

/**
 * Mekanism chemicals from any block that holds them: chemical tanks, machines' input and output tanks. Merged into the
 * standard reading, so a machine shows its energy and fluids AND its chemicals. Only loaded when Mekanism is installed
 * (see {@link MekanismCompat}).
 *
 * <p>Mekanism 10.4 (1.20.1) has four chemical kinds, each with its own capability: gases, infusion types, pigments and
 * slurries. Forge hands out a capability by its interface type, so each is asked for with a token of Mekanism's API
 * interface: no Mekanism internals. Amounts are in mB, as Mekanism shows them; ids carry the kind
 * ({@link StorageReader#chemicalId}).
 */
final class MekanismChemicalReader implements ResourceContributor {

    private record Kind(String type, Capability<? extends IChemicalHandler<?, ?>> capability) {}

    private static final List<Kind> KINDS = List.of(
            new Kind("gas", CapabilityManager.get(new CapabilityToken<IGasHandler>() {})),
            new Kind("infuse_type", CapabilityManager.get(new CapabilityToken<IInfusionHandler>() {})),
            new Kind("pigment", CapabilityManager.get(new CapabilityToken<IPigmentHandler>() {})),
            new Kind("slurry", CapabilityManager.get(new CapabilityToken<ISlurryHandler>() {})));

    @Override
    public boolean handles(Level level, BlockPos pos) {
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity == null) {
            return false;
        }
        for (Kind kind : KINDS) {
            if (find(blockEntity, kind.capability()) != null) {
                return true;
            }
        }
        return false;
    }

    @Override
    public StorageSnapshot read(Level level, BlockPos pos) {
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity == null) {
            return null;
        }
        Map<ResourceLocation, Long> totals = new HashMap<>();
        for (Kind kind : KINDS) {
            IChemicalHandler<?, ?> handler = find(blockEntity, kind.capability());
            if (handler == null) {
                continue;
            }
            for (int tank = 0; tank < handler.getTanks(); tank++) {
                ChemicalStack<?> stack = handler.getChemicalInTank(tank);
                if (!stack.isEmpty() && stack.getAmount() > 0) {
                    totals.merge(StorageReader.chemicalId(kind.type(), stack.getType().getRegistryName()), stack.getAmount(), Long::sum);
                }
            }
        }
        return totals.isEmpty() ? null : StorageSnapshot.ofChemicals(totals);
    }

    /**
     * The unsided view first: on a Mekanism block it holds EVERY tank, whatever the side configuration. A block that
     * only answers per side: the first side that answers (summing sides would count shared tanks twice).
     */
    private static <T> T find(BlockEntity blockEntity, Capability<T> capability) {
        T handler = blockEntity.getCapability(capability, null).resolve().orElse(null);
        if (handler != null) {
            return handler;
        }
        for (Direction side : Direction.values()) {
            handler = blockEntity.getCapability(capability, side).resolve().orElse(null);
            if (handler != null) {
                return handler;
            }
        }
        return null;
    }
}

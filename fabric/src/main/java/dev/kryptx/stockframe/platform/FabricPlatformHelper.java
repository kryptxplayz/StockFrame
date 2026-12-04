package dev.kryptx.stockframe.platform;

import dev.kryptx.stockframe.FabricConfig;
import dev.kryptx.stockframe.item.LinkToolItem;
import dev.kryptx.stockframe.network.ModNetwork;
import dev.kryptx.stockframe.platform.services.PlatformHelper;
import dev.kryptx.stockframe.storage.StandardStorage;
import dev.kryptx.stockframe.storage.StorageSnapshot;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariantAttributes;
import net.fabricmc.loader.api.FabricLoader;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;

/** Fabric's side of {@link PlatformHelper} (found through META-INF/services). */
public final class FabricPlatformHelper implements PlatformHelper {

    @Override
    public boolean isModLoaded(String modId) {
        return FabricLoader.getInstance().isModLoaded(modId);
    }

    @Override
    public void sendToServer(Object message) {
        ModNetwork.sendToServer(message);
    }

    @Override
    public void sendToPlayer(ServerPlayer player, Object message) {
        ModNetwork.sendToPlayer(player, message);
    }

    @Override
    public Component fluidName(Fluid fluid) {
        return FluidVariantAttributes.getName(FluidVariant.of(fluid));
    }

    @Override
    public int linkRange() {
        return FabricConfig.linkRange();
    }

    @Override
    public int refreshTicks() {
        return FabricConfig.refreshTicks();
    }

    @Override
    public int maxScreenSize() {
        return FabricConfig.maxScreenSize();
    }

    @Override
    public boolean hasStandardStorage(Level level, BlockPos pos) {
        return StandardStorage.has(level, pos);
    }

    @Override
    public StorageSnapshot readStandardStorage(Level level, BlockPos pos) {
        return StandardStorage.read(level, pos);
    }

    /** Mekanism has no Fabric release. */
    @Override
    public Set<ResourceLocation> mekanismChemicals(String type) {
        return Set.of();
    }

    /** Fabric's Linker is the plain item: StockFrameFabric calls its useFirst from UseBlockCallback. */
    @Override
    public LinkToolItem newLinkTool(Item.Properties properties) {
        return new LinkToolItem(properties);
    }
}

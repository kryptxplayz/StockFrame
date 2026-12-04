package dev.kryptx.stockframe.platform;

import dev.kryptx.stockframe.NeoForgeConfig;
import dev.kryptx.stockframe.item.LinkToolItem;
import dev.kryptx.stockframe.item.NeoForgeLinkToolItem;
import dev.kryptx.stockframe.platform.services.PlatformHelper;
import dev.kryptx.stockframe.storage.StandardStorage;
import dev.kryptx.stockframe.storage.StorageSnapshot;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

/** NeoForge's side of {@link PlatformHelper} (found through META-INF/services). */
public final class NeoForgePlatformHelper implements PlatformHelper {

    @Override
    public boolean isModLoaded(String modId) {
        return ModList.get().isLoaded(modId);
    }

    @Override
    public void sendToServer(CustomPacketPayload payload) {
        ClientPacketDistributor.sendToServer(payload); // client only: only ever called from screens and client input
    }

    @Override
    public void sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
        PacketDistributor.sendToPlayer(player, payload);
    }

    @Override
    public Component fluidName(Fluid fluid) {
        return FluidResource.of(fluid).getHoverName();
    }

    @Override
    public int linkRange() {
        return NeoForgeConfig.linkRange();
    }

    @Override
    public int refreshTicks() {
        return NeoForgeConfig.refreshTicks();
    }

    @Override
    public int maxScreenSize() {
        return NeoForgeConfig.maxScreenSize();
    }

    @Override
    public boolean hasStandardStorage(Level level, BlockPos pos) {
        return StandardStorage.has(level, pos);
    }

    @Override
    public StorageSnapshot readStandardStorage(Level level, BlockPos pos) {
        return StandardStorage.read(level, pos);
    }

    @Override
    public LinkToolItem newLinkTool(Item.Properties properties) {
        return new NeoForgeLinkToolItem(properties);
    }
}

package dev.kryptx.stockframe.platform;

import dev.kryptx.stockframe.ForgeServerConfig;
import dev.kryptx.stockframe.item.ForgeLinkToolItem;
import dev.kryptx.stockframe.item.LinkToolItem;
import dev.kryptx.stockframe.network.ModNetwork;
import dev.kryptx.stockframe.platform.services.PlatformHelper;
import dev.kryptx.stockframe.storage.StandardStorage;
import dev.kryptx.stockframe.storage.StorageSnapshot;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.IForgeRegistry;
import net.minecraftforge.registries.RegistryManager;

/** Forge's side of {@link PlatformHelper} (found through META-INF/services). */
public final class ForgePlatformHelper implements PlatformHelper {

    @Override
    public boolean isModLoaded(String modId) {
        return ModList.get().isLoaded(modId);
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
        return new FluidStack(fluid, 1000).getDisplayName();
    }

    @Override
    public int linkRange() {
        return ForgeServerConfig.linkRange();
    }

    @Override
    public int refreshTicks() {
        return ForgeServerConfig.refreshTicks();
    }

    @Override
    public int maxScreenSize() {
        return ForgeServerConfig.maxScreenSize();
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
    public Set<ResourceLocation> mekanismChemicals(String type) {
        IForgeRegistry<?> registry = RegistryManager.ACTIVE.getRegistry(new ResourceLocation("mekanism", type));
        return registry == null ? Set.of() : registry.getKeys();
    }

    @Override
    public LinkToolItem newLinkTool(Item.Properties properties) {
        return new ForgeLinkToolItem(properties);
    }
}

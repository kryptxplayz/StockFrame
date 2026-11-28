package dev.kryptx.stockframe;

import com.mojang.logging.LogUtils;
import dev.kryptx.stockframe.network.ModNetwork;
import dev.kryptx.stockframe.storage.StorageReader;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

/**
 * Common entry point (both sides), Forge 1.20.1. Client-only setup lives in {@code client.StockFrameClient}, reached
 * through {@link DistExecutor} so a dedicated server never loads it (Forge 1.20.1 has no client-only {@code @Mod}).
 */
@Mod(StockFrame.MODID)
public class StockFrame {

    /** Final mod id. Never change it once a jar is in a player's world: every placed block would be deleted. */
    public static final String MODID = "stockframe";

    public static final Logger LOGGER = LogUtils.getLogger();

    @SuppressWarnings("removal") // FMLJavaModLoadingContext.get() is how Forge 47 hands out the mod bus
    public StockFrame() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();
        ModRegistry.register(modEventBus);
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, Config.SPEC);
        modEventBus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(ModNetwork::register));
        MinecraftForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> StorageReader.clearShared());
        MinecraftForge.EVENT_BUS.addListener((LevelEvent.Unload event) -> StorageReader.forgetLevel(event.getLevel()));
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> dev.kryptx.stockframe.client.StockFrameClient.init(modEventBus));
        registerOptionalIntegrations();
    }

    /**
     * Network adapters for optional mods. Each compat class is only touched inside its isLoaded check, so the JVM never
     * loads a class that references a missing mod.
     */
    private static void registerOptionalIntegrations() {
        if (net.minecraftforge.fml.ModList.get().isLoaded(dev.kryptx.stockframe.compat.ae2.Ae2Compat.MOD_ID)) {
            dev.kryptx.stockframe.compat.ae2.Ae2Compat.register();
        }
        if (net.minecraftforge.fml.ModList.get().isLoaded(dev.kryptx.stockframe.compat.gtceu.GtceuCompat.MOD_ID)) {
            dev.kryptx.stockframe.compat.gtceu.GtceuCompat.register();
        }
        if (net.minecraftforge.fml.ModList.get().isLoaded(dev.kryptx.stockframe.compat.mekanism.MekanismCompat.MOD_ID)) {
            dev.kryptx.stockframe.compat.mekanism.MekanismCompat.register();
        }
        if (net.minecraftforge.fml.ModList.get().isLoaded(dev.kryptx.stockframe.compat.ars.ArsCompat.MOD_ID)) {
            dev.kryptx.stockframe.compat.ars.ArsCompat.register();
        }
    }
}

package dev.kryptx.stockframe;

import dev.kryptx.stockframe.compat.ae2.Ae2Compat;
import dev.kryptx.stockframe.compat.ars.ArsCompat;
import dev.kryptx.stockframe.compat.mekanism.MekanismCompat;
import dev.kryptx.stockframe.compat.rs.RsCompat;
import dev.kryptx.stockframe.network.ModNetwork;
import dev.kryptx.stockframe.platform.NeoForgeRegistrationHelper;
import dev.kryptx.stockframe.storage.StorageReader;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * NeoForge entry point (both sides). The mod id and log are in {@link StockFrame}; client-only setup lives in
 * {@code client.StockFrameClient}.
 */
@Mod(StockFrame.MODID)
public class StockFrameNeoForge {

    public StockFrameNeoForge(IEventBus modEventBus, ModContainer container) {
        ModRegistry.init(); // fills the deferred registers...
        NeoForgeRegistrationHelper.register(modEventBus); // ...and hands them to NeoForge
        container.registerConfig(ModConfig.Type.SERVER, NeoForgeConfig.SPEC);
        modEventBus.addListener(ModNetwork::register);
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> StorageReader.clearShared());
        NeoForge.EVENT_BUS.addListener((LevelEvent.Unload event) -> StorageReader.forgetLevel(event.getLevel()));
        registerOptionalIntegrations();
    }

    /**
     * Network adapters for optional mods. Each compat class is only touched inside its isLoaded check, so the JVM never
     * loads a class that references a missing mod.
     */
    private static void registerOptionalIntegrations() {
        if (ModList.get().isLoaded(Ae2Compat.MOD_ID)) {
            Ae2Compat.register();
        }
        if (ModList.get().isLoaded(RsCompat.MOD_ID)) {
            RsCompat.register();
        }
        if (ModList.get().isLoaded(MekanismCompat.MOD_ID)) {
            MekanismCompat.register();
        }
        if (ModList.get().isLoaded(ArsCompat.MOD_ID)) {
            ArsCompat.register();
        }
    }
}

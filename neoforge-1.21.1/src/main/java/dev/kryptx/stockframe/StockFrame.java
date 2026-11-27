package dev.kryptx.stockframe;

import com.mojang.logging.LogUtils;
import dev.kryptx.stockframe.compat.ae2.Ae2Compat;
import dev.kryptx.stockframe.compat.ars.ArsCompat;
import dev.kryptx.stockframe.compat.mekanism.MekanismCompat;
import dev.kryptx.stockframe.compat.rs.RsCompat;
import dev.kryptx.stockframe.network.ModNetwork;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import org.slf4j.Logger;

/** Common entry point (both sides). Client-only setup lives in {@code client.StockFrameClient}. */
@Mod(StockFrame.MODID)
public class StockFrame {

    /** Final mod id. Never change it once a jar is in a player's world: every placed block would be deleted. */
    public static final String MODID = "stockframe";

    public static final Logger LOGGER = LogUtils.getLogger();

    public StockFrame(IEventBus modEventBus, ModContainer container) {
        ModRegistry.register(modEventBus);
        container.registerConfig(ModConfig.Type.SERVER, Config.SPEC);
        modEventBus.addListener(StockFrame::addToCreativeTabs);
        modEventBus.addListener(ModNetwork::register);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.event.server.ServerStoppedEvent event) -> dev.kryptx.stockframe.storage.StorageReader.clearShared());
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.event.level.LevelEvent.Unload event) -> dev.kryptx.stockframe.storage.StorageReader.forgetLevel(event.getLevel()));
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

    private static void addToCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            event.accept(ModRegistry.DISPLAY_MONITOR_ITEM);
            event.accept(ModRegistry.FLAT_MONITOR_ITEM);
            event.accept(ModRegistry.NOTE_SCREEN_ITEM);
            event.accept(ModRegistry.FLAT_NOTE_SCREEN_ITEM);
        }
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(ModRegistry.LINK_TOOL);
            event.accept(ModRegistry.GUIDE_BOOK);
        }
    }
}

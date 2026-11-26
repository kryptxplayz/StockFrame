package dev.kryptx.stockframe;

import com.mojang.logging.LogUtils;
import dev.kryptx.stockframe.network.ModNetwork;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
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
        registerOptionalIntegrations();
    }

    /**
     * Network adapters for optional mods. Each compat class is only touched inside its isLoaded check, so the JVM never
     * loads a class that references a missing mod. (1.21.1: AE2 + Refined Storage arrive in phase F2, Mekanism F3, Ars F4.)
     */
    private static void registerOptionalIntegrations() {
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
        }
    }
}

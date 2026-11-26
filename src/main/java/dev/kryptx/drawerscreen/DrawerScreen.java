package dev.kryptx.drawerscreen;

import com.mojang.logging.LogUtils;
import dev.kryptx.drawerscreen.network.ModNetwork;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import org.slf4j.Logger;

/** Common entry point (both sides). Client-only setup lives in {@code client.DrawerScreenClient}. */
@Mod(DrawerScreen.MODID)
public class DrawerScreen {

    /** Codename mod id. Renamed to the real name before any jar reaches a player's world. */
    public static final String MODID = "drawerscreen";

    public static final Logger LOGGER = LogUtils.getLogger();

    public DrawerScreen(IEventBus modEventBus, ModContainer container) {
        ModRegistry.register(modEventBus);
        container.registerConfig(ModConfig.Type.SERVER, Config.SPEC);
        modEventBus.addListener(DrawerScreen::addToCreativeTabs);
        modEventBus.addListener(ModNetwork::register);
    }

    private static void addToCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            event.accept(ModRegistry.DISPLAY_MONITOR_ITEM);
        }
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(ModRegistry.LINK_TOOL);
        }
    }
}

package dev.kryptx.drawerscreen;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

/**
 * Entry point. Milestone 0 only proves the mod loads next to Functional Storage in a dev client;
 * the monitor block, linking and rendering arrive in milestone 1.
 */
@Mod(DrawerScreen.MODID)
public class DrawerScreen {

    /** Codename mod id. Renamed to the real name before any jar reaches a player's world. */
    public static final String MODID = "drawerscreen";

    public static final Logger LOGGER = LogUtils.getLogger();

    public DrawerScreen(IEventBus modEventBus) {
        LOGGER.info("[{}] loaded (milestone 0 scaffold)", MODID);
    }
}

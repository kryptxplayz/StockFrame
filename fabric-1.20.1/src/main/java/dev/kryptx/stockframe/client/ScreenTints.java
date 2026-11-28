package dev.kryptx.stockframe.client;

import dev.kryptx.stockframe.ModRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;
import dev.kryptx.stockframe.block.AbstractScreenBlock;
import dev.kryptx.stockframe.block.DisplayMonitorBlockEntity;
import dev.kryptx.stockframe.block.ScreenLook;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;

/**
 * v0.0.28 (Kryptx: casing and bezel "fully customizable" with dyes): the colours of a screen block's casing (tint index 0,
 * full blocks only) and bezel strips (tint index 1), read from the block's {@link ScreenLook} while its chunk section is
 * meshed. The models (tools/gen_monitor_assets.py) draw both in grey; an undyed screen tints them back to the original
 * slate (and brass for note bezels). 1.21.1 has no data-driven item tints, so items get the same defaults here.
 */
public final class ScreenTints {

    private ScreenTints() {}

    /** Fabric 1.20.1: through Fabric's colour provider registries. */
    public static void register() {
        ColorProviderRegistry.BLOCK.register(ScreenTints::color, ModRegistry.DISPLAY_MONITOR.get(), ModRegistry.FLAT_MONITOR.get(),
                ModRegistry.NOTE_SCREEN.get(), ModRegistry.FLAT_NOTE_SCREEN.get());
        ColorProviderRegistry.ITEM.register((stack, tintIndex) -> item(tintIndex, false),
                ModRegistry.DISPLAY_MONITOR_ITEM.get(), ModRegistry.FLAT_MONITOR_ITEM.get());
        ColorProviderRegistry.ITEM.register((stack, tintIndex) -> item(tintIndex, true),
                ModRegistry.NOTE_SCREEN_ITEM.get(), ModRegistry.FLAT_NOTE_SCREEN_ITEM.get());
    }

    private static int color(BlockState state, BlockAndTintGetter level, BlockPos pos, int tintIndex) {
        ScreenLook look = level != null && pos != null && level.getBlockEntity(pos) instanceof DisplayMonitorBlockEntity monitor
                ? monitor.getLook()
                : ScreenLook.DEFAULT_LOOK;
        boolean note = state.getBlock() instanceof AbstractScreenBlock block && block.isNoteScreen();
        return switch (tintIndex) {
            case 0 -> LookColors.casing(look.casing());
            case 1 -> LookColors.bezel(look.bezel(), note);
            default -> -1;
        };
    }

    private static int item(int tintIndex, boolean note) {
        return switch (tintIndex) {
            case 0 -> LookColors.casing(ScreenLook.DEFAULT);
            case 1 -> LookColors.bezel(ScreenLook.DEFAULT, note);
            default -> -1;
        };
    }
}

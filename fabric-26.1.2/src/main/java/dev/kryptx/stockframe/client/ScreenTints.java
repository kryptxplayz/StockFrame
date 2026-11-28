package dev.kryptx.stockframe.client;

import dev.kryptx.stockframe.ModRegistry;
import dev.kryptx.stockframe.block.AbstractScreenBlock;
import dev.kryptx.stockframe.block.DisplayMonitorBlockEntity;
import dev.kryptx.stockframe.block.ScreenLook;
import java.util.List;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.fabricmc.fabric.api.client.rendering.v1.BlockColorRegistry;

/**
 * v0.0.28 (Kryptx: casing and bezel "fully customizable" with dyes): the colours of a screen block's casing (tint index 0,
 * full blocks only) and bezel strips (tint index 1), read from the block's {@link ScreenLook} while its chunk section is
 * meshed. The models (tools/gen_monitor_assets.py) draw both in grey; an undyed screen tints them back to the original
 * slate (and brass for note bezels). Items get the same defaults from their model definitions' constant tints.
 */
public final class ScreenTints {

    private ScreenTints() {}

    /** Fabric: through Fabric's block colour registry. */
    public static void register() {
        BlockColorRegistry.register(List.of(new Tint(false), new Tint(true)), ModRegistry.DISPLAY_MONITOR.get(),
                ModRegistry.FLAT_MONITOR.get(), ModRegistry.NOTE_SCREEN.get(), ModRegistry.FLAT_NOTE_SCREEN.get());
    }

    /** One tint index: the casing ({@code bezel} false) or the bezel. */
    private record Tint(boolean bezel) implements BlockTintSource {

        @Override
        public int color(BlockState state) {
            return of(state, ScreenLook.DEFAULT_LOOK);
        }

        @Override
        public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
            ScreenLook look = level.getBlockEntity(pos) instanceof DisplayMonitorBlockEntity monitor
                    ? monitor.getLook()
                    : ScreenLook.DEFAULT_LOOK;
            return of(state, look);
        }

        private int of(BlockState state, ScreenLook look) {
            boolean note = state.getBlock() instanceof AbstractScreenBlock block && block.isNoteScreen();
            return bezel ? LookColors.bezel(look.bezel(), note) : LookColors.casing(look.casing());
        }
    }
}

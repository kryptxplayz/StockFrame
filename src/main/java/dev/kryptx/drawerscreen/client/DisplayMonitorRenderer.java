package dev.kryptx.drawerscreen.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.kryptx.drawerscreen.block.DisplayMonitorBlock;
import dev.kryptx.drawerscreen.block.DisplayMonitorBlockEntity;
import dev.kryptx.drawerscreen.storage.StockEntry;
import java.util.Locale;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Draws "item name ... amount" rows on the monitor's front face, full-bright so the screen reads in the dark.
 * Milestone 1: one block = one screen with a fixed number of rows. Merged screens come in milestone 2.
 */
public class DisplayMonitorRenderer implements BlockEntityRenderer<DisplayMonitorBlockEntity, DisplayMonitorRenderState> {

    /** Packed light for "fully lit" (block 15, sky 15), the same value glowing sign text uses. */
    private static final int FULL_BRIGHT = 15728880;
    private static final int ROWS = 8;
    /** Font units per row: the 9-unit font line plus 1 unit of spacing. */
    private static final int ROW_HEIGHT = 10;
    /** Part of the face the text may use; the rest is the bezel in the block texture. */
    private static final float SCREEN_SIZE = 14F / 16F;
    /** Pushes the text just off the face so it never z-fights with the block texture. */
    private static final float FACE_OFFSET = 0.0025F;
    private static final int PADDING = 2;

    private static final int NAME_COLOR = 0xFFD8DEE9;
    private static final int COUNT_COLOR = 0xFF5CE1E6;
    private static final int STATUS_COLOR = 0xFFFFB347;

    private final Font font;

    public DisplayMonitorRenderer(BlockEntityRendererProvider.Context context) {
        this.font = context.font();
    }

    @Override
    public DisplayMonitorRenderState createRenderState() {
        return new DisplayMonitorRenderState();
    }

    @Override
    public void extractRenderState(
            DisplayMonitorBlockEntity monitor,
            DisplayMonitorRenderState state,
            float partialTicks,
            Vec3 cameraPosition,
            ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(monitor, state, partialTicks, cameraPosition, breakProgress);
        state.facing = monitor.getBlockState().getValue(DisplayMonitorBlock.FACING);
        state.status = monitor.getStatus();
        state.rows = monitor.getEntries().stream()
                .limit(ROWS)
                .map(entry -> new DisplayMonitorRenderState.Row(displayName(entry), formatCount(entry.count())))
                .toList();
    }

    @Override
    public void submit(
            DisplayMonitorRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        float scale = SCREEN_SIZE / (ROWS * ROW_HEIGHT);
        int width = Math.round(SCREEN_SIZE / scale);
        int height = ROWS * ROW_HEIGHT;

        poseStack.pushPose();
        // Block centre -> turn so local +Z is the front face -> step onto the face -> top-left of the screen area.
        poseStack.translate(0.5F, 0.5F, 0.5F);
        poseStack.mulPose(Axis.YP.rotationDegrees(-state.facing.toYRot()));
        poseStack.translate(-SCREEN_SIZE / 2F, SCREEN_SIZE / 2F, 0.5F + FACE_OFFSET);
        poseStack.scale(scale, -scale, scale);

        if (state.status != DisplayMonitorBlockEntity.Status.OK) {
            drawCentered(collector, poseStack, Component.translatable(state.status.translationKey()), width, height);
        } else if (state.rows.isEmpty()) {
            drawCentered(collector, poseStack, Component.translatable("screen.drawerscreen.empty"), width, height);
        } else {
            for (int i = 0; i < state.rows.size(); i++) {
                drawRow(collector, poseStack, state.rows.get(i), i * ROW_HEIGHT + 1, width);
            }
        }
        poseStack.popPose();
    }

    private void drawRow(SubmitNodeCollector collector, PoseStack poseStack, DisplayMonitorRenderState.Row row, int y, int width) {
        int countWidth = font.width(row.count());
        int countX = width - PADDING - countWidth;
        String name = fit(row.name(), countX - PADDING - 4);
        text(collector, poseStack, PADDING, y, FormattedCharSequence.forward(name, Style.EMPTY), NAME_COLOR);
        text(collector, poseStack, countX, y, FormattedCharSequence.forward(row.count(), Style.EMPTY), COUNT_COLOR);
    }

    private void drawCentered(SubmitNodeCollector collector, PoseStack poseStack, Component message, int width, int height) {
        FormattedCharSequence line = message.getVisualOrderText();
        float x = (width - font.width(line)) / 2F;
        float y = (height - font.lineHeight) / 2F;
        text(collector, poseStack, x, y, line, STATUS_COLOR);
    }

    private void text(SubmitNodeCollector collector, PoseStack poseStack, float x, float y, FormattedCharSequence line, int color) {
        collector.submitText(poseStack, x, y, line, false, Font.DisplayMode.POLYGON_OFFSET, FULL_BRIGHT, color, 0, 0);
    }

    /** Shortens a name to {@code maxWidth} font units, ending in ".." when cut. */
    private String fit(String name, int maxWidth) {
        if (font.width(name) <= maxWidth) {
            return name;
        }
        String cut = font.plainSubstrByWidth(name, Math.max(0, maxWidth - font.width("..")));
        return cut.stripTrailing() + "..";
    }

    private static String displayName(StockEntry entry) {
        return new ItemStack(BuiltInRegistries.ITEM.getValue(entry.item())).getHoverName().getString();
    }

    /** Exact up to 999,999 (written without separators, like Potter's example); then 1.25M / 3.4B. */
    static String formatCount(long count) {
        if (count < 1_000_000L) {
            return Long.toString(count);
        }
        if (count < 1_000_000_000L) {
            return trim(String.format(Locale.ROOT, "%.2f", count / 1_000_000D)) + "M";
        }
        return trim(String.format(Locale.ROOT, "%.2f", count / 1_000_000_000D)) + "B";
    }

    private static String trim(String number) {
        return number.contains(".") ? number.replaceAll("0+$", "").replaceAll("\\.$", "") : number;
    }
}

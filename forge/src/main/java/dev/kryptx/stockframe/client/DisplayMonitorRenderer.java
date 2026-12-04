package dev.kryptx.stockframe.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.kryptx.stockframe.block.DisplayMonitorBlockEntity;
import dev.kryptx.stockframe.block.ScreenFrame;
import dev.kryptx.stockframe.block.ScreenLook;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Vec3i;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/**
 * Draws a whole screen from its top-left (origin) monitor; the other monitors of the screen draw nothing.
 *
 * <p>What to draw comes from {@link ScreenPlans}: names, amounts, layout and positions are worked out once per change,
 * not every frame (performance, v0.0.29). Each frame only places the screen, draws a chosen background and draws the
 * prepared text. Text is full-bright so the screen reads in the dark.
 */
public class DisplayMonitorRenderer implements BlockEntityRenderer<DisplayMonitorBlockEntity> {

    /** Packed light for "fully lit" (block 15, sky 15), the same value glowing sign text uses. */
    private static final int FULL_BRIGHT = 15728880;
    private static final float BEZEL = ScreenGeometry.BEZEL;
    /** Pushes the text just off the face so it never z-fights with the block texture. */
    private static final float FACE_OFFSET = 0.0025F;
    /**
     * A chosen background is a coloured sheet this far in front of the face (0.16 of a pixel: invisible, but enough
     * depth for it never to flicker against the face texture at a distance); the text moves forward by the same amount.
     */
    private static final float BACKGROUND_OFFSET = 0.01F;
    /** Farthest a screen draws: 64 blocks up to 2x2 (as far as vanilla signs), 80 at size 3, 96 from 4 (shouldRender). */
    private static final int VIEW_DISTANCE = 96;

    private final Font font;
    private final ScreenPlans plans;
    /** Reused every frame: 1.21.1 renders on one thread and the state never outlives a render call. */
    private final DisplayMonitorRenderState state = new DisplayMonitorRenderState();

    public DisplayMonitorRenderer(BlockEntityRendererProvider.Context context) {
        this.font = context.getFont();
        this.plans = new ScreenPlans(font);
    }

    /**
     * Performance (v0.0.29): only a screen's origin draws, so the other blocks of a screen are skipped before render is
     * called; and a screen stops drawing where its text could no longer be read: 32 blocks plus 16 per block
     * of its larger side, at least 64 (as far as vanilla signs, so a big-text sign never vanishes sooner than
     * before) and at most 96. Visibility is still decided for the whole screen (the block entity's getRenderBoundingBox), so a big
     * screen keeps drawing while its origin block is out of view.
     */
    @Override
    public boolean shouldRender(DisplayMonitorBlockEntity monitor, Vec3 cameraPosition) {
        if (!monitor.isOrigin()) {
            return false;
        }
        int size = Math.max(monitor.getScreenWidth(), monitor.getScreenHeight());
        double range = Math.min(VIEW_DISTANCE, Math.max(64, 32 + 16 * size));
        return monitor.screenBounds().getCenter().closerThan(cameraPosition, range);
    }

    @Override
    public void render(
            DisplayMonitorBlockEntity monitor, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
        if (!monitor.isOrigin()) {
            return; // only the top-left monitor draws its screen
        }
        draw(extract(monitor), poseStack, buffers);
    }

    /** Copies what one frame needs from the block entity (26.1: extractRenderState). */
    private DisplayMonitorRenderState extract(DisplayMonitorBlockEntity monitor) {
        state.frame = monitor.frame();
        state.faceOffset = monitor.faceOffset();
        state.origin = monitor.isOrigin();
        state.screenWidth = monitor.getScreenWidth();
        state.screenHeight = monitor.getScreenHeight();
        ScreenLook look = monitor.getLook();
        state.customBackground = look.background() != ScreenLook.DEFAULT;
        state.background = LookColors.background(look.background());
        state.plan = state.origin ? plans.plan(monitor) : null;
        return state;
    }


    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }

    /** Draws the whole screen (26.1: submit). */
    private void draw(DisplayMonitorRenderState state, PoseStack poseStack, MultiBufferSource buffers) {
        if (!state.origin || state.plan == null) {
            return;
        }
        float areaWidth = state.screenWidth - 2 * BEZEL;
        float areaHeight = state.screenHeight - 2 * BEZEL;

        poseStack.pushPose();
        // Origin block centre -> turn so local +X = screen right, +Y = screen top, +Z = front (works for walls, floors
        // and ceilings) -> step onto the screen face -> top-left of the whole screen.
        poseStack.translate(0.5F, 0.5F, 0.5F);
        poseStack.mulPose(orientation(state.frame));
        poseStack.translate(-0.5F + BEZEL, 0.5F - BEZEL, state.faceOffset + FACE_OFFSET);
        if (state.customBackground) {
            drawBackground(buffers, poseStack, state.background, areaWidth, areaHeight);
            poseStack.translate(0F, 0F, BACKGROUND_OFFSET); // the text stays just in front of the coloured sheet
        }
        ScreenPlans.Plan plan = state.plan;
        poseStack.translate(0F, -plan.offsetY(), 0F);
        poseStack.scale(plan.scale(), -plan.scale(), plan.scale());
        Matrix4f pose = poseStack.last().pose();
        for (ScreenPlans.Op op : plan.ops()) {
            font.drawInBatch(op.text(), op.x(), op.y(), op.color(), op.shadow(), pose, buffers,
                    Font.DisplayMode.POLYGON_OFFSET, 0, FULL_BRIGHT);
            if (op.bold()) {
                // 1.21.1 draws bold as two copies of each letter one unit apart, edge to edge, and at doorway-sign sizes
                // the shared edge shows as a 1-pixel crack (scene g4). A third copy a tenth of a unit right fills it.
                // 26.1 draws bold letters 0.1 unit fatter instead, so it has no crack and needs no second pass.
                font.drawInBatch(op.text(), op.x() + 0.1F, op.y(), op.color(), false, pose, buffers,
                        Font.DisplayMode.POLYGON_OFFSET, 0, FULL_BRIGHT);
            }
        }
        poseStack.popPose();
    }

    /**
     * The chosen background: one full-bright quad over the whole face inside the bezel, behind the text. Drawn from
     * the text's top-left corner, so it sits {@link #BACKGROUND_OFFSET} in front of the face.
     */
    private static void drawBackground(MultiBufferSource buffers, PoseStack poseStack, int color, float width, float height) {
        float z = BACKGROUND_OFFSET - FACE_OFFSET;
        VertexConsumer buffer = buffers.getBuffer(RenderType.textBackground());
        Matrix4f matrix = poseStack.last().pose();
        int alpha = color >>> 24, red = color >> 16 & 0xFF, green = color >> 8 & 0xFF, blue = color & 0xFF;
        // Counter-clockwise as seen from the front: top-left, bottom-left, bottom-right, top-right.
        buffer.vertex(matrix, 0F, 0F, z).color(red, green, blue, alpha).uv2(FULL_BRIGHT).endVertex();
        buffer.vertex(matrix, 0F, -height, z).color(red, green, blue, alpha).uv2(FULL_BRIGHT).endVertex();
        buffer.vertex(matrix, width, -height, z).color(red, green, blue, alpha).uv2(FULL_BRIGHT).endVertex();
        buffer.vertex(matrix, width, 0F, z).color(red, green, blue, alpha).uv2(FULL_BRIGHT).endVertex();
    }

    /**
     * Rotation whose local axes are the screen's right (X), top (Y) and front (Z). For a wall monitor facing south this
     * is the identity, matching the milestone 1-4 renderer (which rotated by -facing.toYRot()).
     */
    private static Quaternionf orientation(ScreenFrame frame) {
        Vec3i r = frame.right().getNormal();
        Vec3i t = frame.top().getNormal();
        Vec3i f = frame.front().getNormal();
        // JOML's Matrix3f constructor takes COLUMNS: column 0 = where local X goes, 1 = local Y, 2 = local Z.
        Matrix3f basis = new Matrix3f(
                r.getX(), r.getY(), r.getZ(),
                t.getX(), t.getY(), t.getZ(),
                f.getX(), f.getY(), f.getZ());
        return new Quaternionf().setFromNormalized(basis);
    }
}

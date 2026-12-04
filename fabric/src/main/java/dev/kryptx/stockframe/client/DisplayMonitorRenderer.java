package dev.kryptx.stockframe.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.kryptx.stockframe.block.DisplayMonitorBlockEntity;
import dev.kryptx.stockframe.block.ScreenFrame;
import dev.kryptx.stockframe.block.ScreenLook;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Vec3i;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3fc;

/**
 * Draws a whole screen from its top-left (origin) monitor; the other monitors of the screen draw nothing.
 *
 * <p>What to draw comes from {@link ScreenPlans}: names, amounts, layout and positions are worked out once per change,
 * not every frame (performance, v0.0.29). Each frame only places the screen, draws a chosen background and submits the
 * prepared text. Text is full-bright so the screen reads in the dark.
 */
public class DisplayMonitorRenderer implements BlockEntityRenderer<DisplayMonitorBlockEntity, DisplayMonitorRenderState> {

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

    private final ScreenPlans plans;

    public DisplayMonitorRenderer(BlockEntityRendererProvider.Context context) {
        this.plans = new ScreenPlans(context.font());
    }

    @Override
    public DisplayMonitorRenderState createRenderState() {
        return new DisplayMonitorRenderState();
    }

    /**
     * Performance (v0.0.29): only a screen's origin draws, so the other blocks of a screen are skipped here instead of
     * having their state copied every frame for nothing; and a screen stops drawing where its text could no longer be
     * read: 32 blocks plus 16 per block of its larger side, at least 64 (as far as vanilla signs, so a big-text sign
     * never vanishes sooner than before) and at most 96. Every screen renders off-screen (see
     * {@link #shouldRenderOffScreen}), so a screen wholly BEHIND the camera is skipped here instead.
     */
    @Override
    public boolean shouldRender(DisplayMonitorBlockEntity monitor, Vec3 cameraPosition) {
        if (!monitor.isOrigin()) {
            return false;
        }
        int size = Math.max(monitor.getScreenWidth(), monitor.getScreenHeight());
        double range = Math.min(VIEW_DISTANCE, Math.max(64, 32 + 16 * size));
        AABB bounds = monitor.screenBounds();
        return bounds.getCenter().closerThan(cameraPosition, range) && !behindCamera(bounds, cameraPosition);
    }

    /**
     * True when every corner of the screen's box is behind the camera's plane (nothing of it can be on screen). Cheaper
     * than a frustum test, and vanilla 26.1 gives a block entity renderer no frustum; it drops the half of the screens a
     * player has at their back.
     */
    private static boolean behindCamera(AABB bounds, Vec3 camera) {
        Vector3fc forward = Minecraft.getInstance().gameRenderer.getMainCamera().forwardVector();
        // The corner furthest along the view direction: the max (or min) of each axis, by the sign of that axis.
        double x = (forward.x() >= 0 ? bounds.maxX : bounds.minX) - camera.x;
        double y = (forward.y() >= 0 ? bounds.maxY : bounds.minY) - camera.y;
        double z = (forward.z() >= 0 ? bounds.maxZ : bounds.minZ) - camera.z;
        return x * forward.x() + y * forward.y() + z * forward.z() < 0;
    }

    @Override
    public void extractRenderState(
            DisplayMonitorBlockEntity monitor,
            DisplayMonitorRenderState state,
            float partialTicks,
            Vec3 cameraPosition,
            ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(monitor, state, partialTicks, cameraPosition, breakProgress);
        state.frame = monitor.frame();
        state.faceOffset = monitor.faceOffset();
        state.origin = monitor.isOrigin();
        state.screenWidth = monitor.getScreenWidth();
        state.screenHeight = monitor.getScreenHeight();
        ScreenLook look = monitor.getLook();
        state.customBackground = look.background() != ScreenLook.DEFAULT;
        state.background = LookColors.background(look.background());
        state.plan = state.origin ? plans.plan(monitor) : null;
    }

    /**
     * Vanilla draws a block entity only while its own chunk section is in view: a screen bigger than one block (drawn
     * whole from its top-left block) must render even when that block is not (NeoForge uses a render bounding box
     * instead). Vanilla 26.1 asks this once per renderer, not per screen, so every screen renders off-screen;
     * shouldRender still applies the distance limit and skips screens behind the camera.
     */
    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }

    @Override
    public void submit(
            DisplayMonitorRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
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
            drawBackground(collector, poseStack, state.background, areaWidth, areaHeight);
            poseStack.translate(0F, 0F, BACKGROUND_OFFSET); // the text stays just in front of the coloured sheet
        }
        ScreenPlans.Plan plan = state.plan;
        poseStack.translate(0F, -plan.offsetY(), 0F);
        poseStack.scale(plan.scale(), -plan.scale(), plan.scale());
        for (ScreenPlans.Op op : plan.ops()) {
            // 26.1 draws bold letters a little fatter, so bold needs no second pass here (1.21.1 does).
            collector.submitText(poseStack, op.x(), op.y(), op.text(), op.shadow(), Font.DisplayMode.POLYGON_OFFSET,
                    FULL_BRIGHT, op.color(), 0, 0);
        }
        poseStack.popPose();
    }

    /**
     * The chosen background: one full-bright quad over the whole face inside the bezel, behind the text. Drawn from
     * the text's top-left corner, so it sits {@link #BACKGROUND_OFFSET} in front of the face.
     */
    private static void drawBackground(SubmitNodeCollector collector, PoseStack poseStack, int color, float width, float height) {
        float z = BACKGROUND_OFFSET - FACE_OFFSET;
        collector.submitCustomGeometry(poseStack, RenderTypes.textBackground(), (pose, buffer) -> {
            // Counter-clockwise as seen from the front: top-left, bottom-left, bottom-right, top-right.
            buffer.addVertex(pose, 0F, 0F, z).setColor(color).setLight(FULL_BRIGHT);
            buffer.addVertex(pose, 0F, -height, z).setColor(color).setLight(FULL_BRIGHT);
            buffer.addVertex(pose, width, -height, z).setColor(color).setLight(FULL_BRIGHT);
            buffer.addVertex(pose, width, 0F, z).setColor(color).setLight(FULL_BRIGHT);
        });
    }

    /**
     * Rotation whose local axes are the screen's right (X), top (Y) and front (Z). For a wall monitor facing south this
     * is the identity, matching the milestone 1-4 renderer (which rotated by -facing.toYRot()).
     */
    private static Quaternionf orientation(ScreenFrame frame) {
        Vec3i r = frame.right().getUnitVec3i();
        Vec3i t = frame.top().getUnitVec3i();
        Vec3i f = frame.front().getUnitVec3i();
        // JOML's Matrix3f constructor takes COLUMNS: column 0 = where local X goes, 1 = local Y, 2 = local Z.
        Matrix3f basis = new Matrix3f(
                r.getX(), r.getY(), r.getZ(),
                t.getX(), t.getY(), t.getZ(),
                f.getX(), f.getY(), f.getZ());
        return new Quaternionf().setFromNormalized(basis);
    }
}

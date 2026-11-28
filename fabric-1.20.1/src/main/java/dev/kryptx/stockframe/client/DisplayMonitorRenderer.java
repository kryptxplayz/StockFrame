package dev.kryptx.stockframe.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.kryptx.stockframe.block.DisplayMonitorBlockEntity;
import dev.kryptx.stockframe.block.ScreenFrame;
import dev.kryptx.stockframe.block.ScreenLook;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Style;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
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
    /**
     * The frame's front plane, in blocks in front of the face: tools/gen_monitor_assets.py's LIP (0.5 model units), plus
     * a hair so the glowing strips never flicker against the model's own (unlit) frame front.
     */
    private static final float LIP_FRONT = 0.5F / 16F + 0.0005F;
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
     * before) and at most 96. A screen bigger than one block also renders when its origin block is out of view
     * ({@link #shouldRenderOffScreen}).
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
        // Fabric 1.20.1 block models cannot make one element glow (the other loaders use light_emission or
        // neoforge_data / forge_data): the face is ALWAYS drawn here full-bright, in navy when no colour was chosen, and
        // so are the frame strips (drawFrame). The model's own face and frame stay underneath, lit by the world.
        state.customBackground = true;
        state.bezel = LookColors.bezel(look.bezel(), monitor.isNoteScreen());
        state.background = LookColors.background(look.background());
        state.plan = state.origin ? plans.plan(monitor) : null;
        return state;
    }

    /**
     * Vanilla 1.20.1 draws a block entity only while its own chunk section is in view: a screen bigger than one block
     * (drawn whole from its top-left block) must render even when that block is not (Forge and NeoForge use a render
     * bounding box instead). shouldRender still applies the distance limit.
     */
    @Override
    public boolean shouldRenderOffScreen(DisplayMonitorBlockEntity monitor) {
        return monitor.getScreenWidth() > 1 || monitor.getScreenHeight() > 1;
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
        drawFrame(buffers, poseStack, state.bezel, areaWidth, areaHeight);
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
     * The chosen background (on Fabric always drawn, see extract): one full-bright sheet over the whole face inside the
     * bezel, behind the text. Drawn from the text's top-left corner, so it sits {@link #BACKGROUND_OFFSET} in front of
     * the face.
     */
    private void drawBackground(MultiBufferSource buffers, PoseStack poseStack, int color, float width, float height) {
        float z = BACKGROUND_OFFSET - FACE_OFFSET;
        VertexConsumer buffer = buffers.getBuffer(RenderType.textBackground());
        Matrix4f matrix = poseStack.last().pose();
        int alpha = color >>> 24, red = color >> 16 & 0xFF, green = color >> 8 & 0xFF, blue = color & 0xFF;
        // Counter-clockwise as seen from the front: top-left, bottom-left, bottom-right, top-right. A plain coloured
        // quad on purpose: through the font's white glyph (as the frame is drawn) shader packs made the face blotchy
        // and see-through (Complementary Reimagined, scene s1, 2026-11-27).
        buffer.vertex(matrix, 0F, 0F, z).color(red, green, blue, alpha).uv2(FULL_BRIGHT).endVertex();
        buffer.vertex(matrix, 0F, -height, z).color(red, green, blue, alpha).uv2(FULL_BRIGHT).endVertex();
        buffer.vertex(matrix, width, -height, z).color(red, green, blue, alpha).uv2(FULL_BRIGHT).endVertex();
        buffer.vertex(matrix, width, 0F, z).color(red, green, blue, alpha).uv2(FULL_BRIGHT).endVertex();
    }

    /**
     * The glowing frame (Fabric only, see extract): four full-bright strips on the frame's front plane around the whole
     * screen, BEZEL wide, the bottom one shaded like the model's (198/255). Drawn from the text area's top-left corner.
     */
    private void drawFrame(MultiBufferSource buffers, PoseStack poseStack, int color, float width, float height) {
        float z = LIP_FRONT - FACE_OFFSET;
        Matrix4f matrix = poseStack.last().pose();
        int shaded = 0xFF000000 | ((color >> 16 & 0xFF) * 198 / 255) << 16 | ((color >> 8 & 0xFF) * 198 / 255) << 8
                | ((color & 0xFF) * 198 / 255);
        fill(buffers, matrix, -BEZEL, BEZEL, width + BEZEL, 0F, z, color);           // top
        fill(buffers, matrix, -BEZEL, -height, width + BEZEL, -height - BEZEL, z, shaded); // bottom
        fill(buffers, matrix, -BEZEL, 0F, 0F, -height, z, color);                      // left side (local -X)
        fill(buffers, matrix, width, 0F, width + BEZEL, -height, z, color);            // right side (local +X)
    }

    /**
     * One full-bright frame strip, (left, top) to (right, bottom), drawn the way Minecraft draws a text background: the
     * font's white glyph in the text render type, with polygon offset. Shader packs (Iris) then light and layer it like
     * the text itself (Kryptx, 2026-11-27, Complementary Reimagined + Euphoria Patches: as plain coloured quads the
     * strips came out dull and could flicker against the model's own frame).
     */
    private void fill(MultiBufferSource buffers, Matrix4f matrix, float left, float top, float right, float bottom, float z, int color) {
        BakedGlyph white = font.getFontSet(Style.DEFAULT_FONT).whiteGlyph();
        VertexConsumer buffer = buffers.getBuffer(white.renderType(Font.DisplayMode.POLYGON_OFFSET));
        float a = (color >>> 24) / 255F, r = (color >> 16 & 0xFF) / 255F, g = (color >> 8 & 0xFF) / 255F, b = (color & 0xFF) / 255F;
        // renderEffect goes (x0, y0), (x1, y0), (x1, y1), (x0, y1): starting bottom-left keeps it counter-clockwise from
        // the front, so the text render type's back-face culling keeps it.
        white.renderEffect(new BakedGlyph.Effect(left, bottom, right, top, z, r, g, b, a), matrix, buffer, FULL_BRIGHT);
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

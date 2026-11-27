package dev.kryptx.stockframe.client;

import dev.kryptx.stockframe.block.DisplayMonitorBlockEntity;
import dev.kryptx.stockframe.block.ScreenFrame;
import dev.kryptx.stockframe.network.ToggleTodoPayload;
import dev.kryptx.stockframe.notes.NoteContent;
import dev.kryptx.stockframe.notes.NoteInteractions;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * Client side of an empty-hand click on a note screen: a click on a to-do line ticks it; sneaking, or clicking anything
 * else (title, plain text, empty space), opens the editor.
 */
public final class ClientNoteInteractions implements NoteInteractions.ClientHandler {

    @Override
    public void use(BlockPos pos, BlockHitResult hit, boolean sneaking) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !(mc.level.getBlockEntity(pos) instanceof DisplayMonitorBlockEntity clicked)) {
            return;
        }
        DisplayMonitorBlockEntity origin = clicked.originMonitor();
        NoteContent notes = origin.getNotes();
        if (!sneaking && hit.getDirection() == origin.frame().front()) {
            int line = lineAt(origin, hit.getLocation(), notes);
            if (line >= 0 && line < notes.lines().size() && notes.lines().get(line).todo()) {
                ClientPacketDistributor.sendToServer(new ToggleTodoPayload(pos, line));
                return;
            }
        }
        mc.setScreen(new NoteEditScreen(pos, notes, origin.getLook()));
    }

    /** The content line under a world-space point on the screen's face (-1 if none), using the renderer's layout. */
    public static int lineAt(DisplayMonitorBlockEntity origin, Vec3 point, NoteContent notes) {
        ScreenFrame frame = origin.frame();
        Vec3 delta = point.subtract(Vec3.atCenterOf(origin.getBlockPos()));
        float x = (float) dot(delta, frame.right()) + 0.5F - ScreenGeometry.BEZEL;
        float y = (float) -dot(delta, frame.top()) + 0.5F - ScreenGeometry.BEZEL;
        float areaWidth = origin.getScreenWidth() - 2 * ScreenGeometry.BEZEL;
        float areaHeight = origin.getScreenHeight() - 2 * ScreenGeometry.BEZEL;
        if (x < 0 || x > areaWidth) {
            return -1;
        }
        return NoteLayout.compute(notes, areaWidth, areaHeight, Minecraft.getInstance().font).lineAt(y);
    }

    /**
     * The inverse, for tests: the world-space point at the middle of content line {@code line}. Exactly what a player's
     * click on that line hits.
     */
    public static Vec3 pointOfLine(DisplayMonitorBlockEntity origin, NoteContent notes, int line) {
        ScreenFrame frame = origin.frame();
        float areaWidth = origin.getScreenWidth() - 2 * ScreenGeometry.BEZEL;
        float areaHeight = origin.getScreenHeight() - 2 * ScreenGeometry.BEZEL;
        NoteLayout layout = NoteLayout.compute(notes, areaWidth, areaHeight, Minecraft.getInstance().font);
        int row = line + (layout.hasTitle() ? 1 : 0);
        float y = layout.top() + (row + 0.5F) * NoteLayout.ROW_HEIGHT * layout.scale();
        float x = areaWidth / 2F;
        Vec3 center = Vec3.atCenterOf(origin.getBlockPos());
        return center
                .add(unit(frame.right()).scale(x - 0.5F + ScreenGeometry.BEZEL))
                .add(unit(frame.top()).scale(-(y - 0.5F + ScreenGeometry.BEZEL)))
                .add(unit(frame.front()).scale(origin.faceOffset()));
    }

    private static double dot(Vec3 v, Direction direction) {
        Vec3i u = direction.getUnitVec3i();
        return v.x * u.getX() + v.y * u.getY() + v.z * u.getZ();
    }

    private static Vec3 unit(Direction direction) {
        Vec3i u = direction.getUnitVec3i();
        return new Vec3(u.getX(), u.getY(), u.getZ());
    }
}

package dev.kryptx.stockframe.notes;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Bridge from the (common) Note Screen block to client-only code. Clicking a note screen is decided on the CLIENT:
 * which line was hit depends on the text layout, and only the client can measure text. The client then asks the server
 * to tick that line (or opens the editor). The client entry point installs the real handler; on a dedicated server the
 * default does nothing.
 */
public final class NoteInteractions {

    @FunctionalInterface
    public interface ClientHandler {
        /** An empty-hand right-click on a note screen at {@code pos}; {@code sneaking} = open the editor. */
        void use(BlockPos pos, BlockHitResult hit, boolean sneaking);
    }

    private static volatile ClientHandler client = (pos, hit, sneaking) -> {};

    private NoteInteractions() {}

    public static void setClientHandler(ClientHandler handler) {
        client = handler;
    }

    public static ClientHandler client() {
        return client;
    }
}

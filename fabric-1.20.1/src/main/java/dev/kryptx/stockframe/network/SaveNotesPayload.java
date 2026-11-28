package dev.kryptx.stockframe.network;

import dev.kryptx.stockframe.block.ScreenLook;
import dev.kryptx.stockframe.notes.NoteCodecs;
import dev.kryptx.stockframe.notes.NoteContent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;

/** Client to server: the player pressed Done in the note editor (text + colours). The server sanitizes everything. */
public record SaveNotesPayload(BlockPos pos, NoteContent content, ScreenLook look) {

    public void write(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        NoteCodecs.write(buf, content);
        Codecs.writeLook(buf, look);
    }

    public static SaveNotesPayload read(FriendlyByteBuf buf) {
        return new SaveNotesPayload(buf.readBlockPos(), NoteCodecs.read(buf), Codecs.readLook(buf));
    }
}

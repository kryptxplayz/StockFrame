package dev.kryptx.stockframe.network;

import dev.kryptx.stockframe.StockFrame;
import dev.kryptx.stockframe.notes.NoteCodecs;
import dev.kryptx.stockframe.notes.NoteContent;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Client to server: the player pressed Done in the note editor. The server sanitizes everything. */
public record SaveNotesPayload(BlockPos pos, NoteContent content) implements CustomPacketPayload {

    public static final Type<SaveNotesPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(StockFrame.MODID, "save_notes"));

    public static final StreamCodec<ByteBuf, SaveNotesPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, SaveNotesPayload::pos,
            NoteCodecs.CONTENT_STREAM, SaveNotesPayload::content,
            SaveNotesPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

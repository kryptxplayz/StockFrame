package dev.kryptx.stockframe.network;

import dev.kryptx.stockframe.StockFrame;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Client to server: the player clicked to-do line {@code line} on the note screen at {@code pos}. */
public record ToggleTodoPayload(BlockPos pos, int line) implements CustomPacketPayload {

    public static final Type<ToggleTodoPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(StockFrame.MODID, "toggle_todo"));

    public static final StreamCodec<ByteBuf, ToggleTodoPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, ToggleTodoPayload::pos,
            ByteBufCodecs.VAR_INT, ToggleTodoPayload::line,
            ToggleTodoPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

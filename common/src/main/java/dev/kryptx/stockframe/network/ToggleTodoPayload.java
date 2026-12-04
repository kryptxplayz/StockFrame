package dev.kryptx.stockframe.network;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;

/** Client to server: the player clicked to-do line {@code line} on the note screen at {@code pos}. */
public record ToggleTodoPayload(BlockPos pos, int line) {

    public void write(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        buf.writeVarInt(line);
    }

    public static ToggleTodoPayload read(FriendlyByteBuf buf) {
        return new ToggleTodoPayload(buf.readBlockPos(), buf.readVarInt());
    }
}

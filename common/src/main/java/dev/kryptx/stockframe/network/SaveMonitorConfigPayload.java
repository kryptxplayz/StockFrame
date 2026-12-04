package dev.kryptx.stockframe.network;

import dev.kryptx.stockframe.block.ScreenLook;
import dev.kryptx.stockframe.storage.CountStyle;
import dev.kryptx.stockframe.storage.SelectedItem;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;

/** Client to server: the player pressed Done in the item-picking menu. The server validates everything. */
public record SaveMonitorConfigPayload(BlockPos pos, List<SelectedItem> selection, CountStyle style, ScreenLook look) {

    public void write(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        SelectedItem.writeList(buf, selection);
        Codecs.writeCountStyle(buf, style);
        Codecs.writeLook(buf, look);
    }

    public static SaveMonitorConfigPayload read(FriendlyByteBuf buf) {
        return new SaveMonitorConfigPayload(buf.readBlockPos(), SelectedItem.readList(buf), Codecs.readCountStyle(buf),
                Codecs.readLook(buf));
    }
}

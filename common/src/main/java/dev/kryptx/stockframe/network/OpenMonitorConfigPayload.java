package dev.kryptx.stockframe.network;

import dev.kryptx.stockframe.block.ScreenLook;
import dev.kryptx.stockframe.storage.CountStyle;
import dev.kryptx.stockframe.storage.SelectedItem;
import dev.kryptx.stockframe.storage.StockEntry;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;

/**
 * Server to client: open the item-picking menu for the screen at {@code pos}. Carries what the linked storage holds
 * right now ({@code available}), the screen's current picks, its number style and its colours.
 */
public record OpenMonitorConfigPayload(
        BlockPos pos,
        boolean linked,
        BlockPos linkedPos,
        List<StockEntry> available,
        List<SelectedItem> selection,
        CountStyle style,
        ScreenLook look) {

    /** Most storage rows sent to the menu. A big drawer wall rarely holds more distinct items than this. */
    public static final int MAX_AVAILABLE = 1024;

    public void write(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        buf.writeBoolean(linked);
        buf.writeBlockPos(linkedPos);
        Codecs.writeList(buf, available, (b, entry) -> entry.write(b));
        SelectedItem.writeList(buf, selection);
        Codecs.writeCountStyle(buf, style);
        Codecs.writeLook(buf, look);
    }

    public static OpenMonitorConfigPayload read(FriendlyByteBuf buf) {
        return new OpenMonitorConfigPayload(
                buf.readBlockPos(),
                buf.readBoolean(),
                buf.readBlockPos(),
                Codecs.readList(buf, MAX_AVAILABLE, StockEntry::read),
                SelectedItem.readList(buf),
                Codecs.readCountStyle(buf),
                Codecs.readLook(buf));
    }
}

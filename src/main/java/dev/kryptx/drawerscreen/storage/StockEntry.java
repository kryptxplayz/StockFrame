package dev.kryptx.drawerscreen.storage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

/**
 * One row on a monitor: an item id, how many of it the linked storage holds, and an optional custom label.
 * Only the id travels to the client, so each player sees the item name in their own language.
 */
public record StockEntry(Identifier item, long count, String label) {

    public StockEntry(Identifier item, long count) {
        this(item, count, "");
    }

    public static final Codec<StockEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                    Identifier.CODEC.fieldOf("item").forGetter(StockEntry::item),
                    Codec.LONG.fieldOf("count").forGetter(StockEntry::count),
                    Codec.STRING.optionalFieldOf("label", "").forGetter(StockEntry::label))
            .apply(instance, StockEntry::new));

    public static final Codec<List<StockEntry>> LIST_CODEC = CODEC.listOf();

    public static final StreamCodec<ByteBuf, StockEntry> STREAM_CODEC = StreamCodec.composite(
            Identifier.STREAM_CODEC, StockEntry::item,
            ByteBufCodecs.VAR_LONG, StockEntry::count,
            ByteBufCodecs.stringUtf8(SelectedItem.MAX_LABEL_LENGTH * 4), StockEntry::label,
            StockEntry::new);
}

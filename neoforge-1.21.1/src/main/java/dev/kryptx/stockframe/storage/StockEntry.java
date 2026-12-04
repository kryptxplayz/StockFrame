package dev.kryptx.stockframe.storage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.kryptx.stockframe.network.Codecs;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/**
 * One row on a monitor: what it counts ({@code kind} + registry {@code id}), how much the linked storage holds, the
 * capacity where that is meaningful (energy), and an optional custom label. Only ids travel to the client, so each
 * player sees names in their own language.
 */
public record StockEntry(ResourceKind kind, ResourceLocation id, long amount, long capacity, String label) {

    /** An item row without label (the only kind before fluids and energy). */
    public StockEntry(ResourceLocation item, long amount) {
        this(ResourceKind.ITEM, item, amount, 0, "");
    }

    // Saved keys "item" and "count" are kept from the first versions so older saves still load.
    public static final Codec<StockEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                    Codecs.RESOURCE_KIND.optionalFieldOf("kind", ResourceKind.ITEM).forGetter(StockEntry::kind),
                    ResourceLocation.CODEC.fieldOf("item").forGetter(StockEntry::id),
                    Codec.LONG.fieldOf("count").forGetter(StockEntry::amount),
                    Codec.LONG.optionalFieldOf("capacity", 0L).forGetter(StockEntry::capacity),
                    Codec.STRING.optionalFieldOf("label", "").forGetter(StockEntry::label))
            .apply(instance, StockEntry::new));

    public static final Codec<List<StockEntry>> LIST_CODEC = CODEC.listOf();

    public static final StreamCodec<ByteBuf, StockEntry> STREAM_CODEC = StreamCodec.composite(
            Codecs.RESOURCE_KIND_STREAM, StockEntry::kind,
            ResourceLocation.STREAM_CODEC, StockEntry::id,
            ByteBufCodecs.VAR_LONG, StockEntry::amount,
            ByteBufCodecs.VAR_LONG, StockEntry::capacity,
            ByteBufCodecs.stringUtf8(SelectedItem.MAX_LABEL_LENGTH * 4), StockEntry::label,
            StockEntry::new);
}

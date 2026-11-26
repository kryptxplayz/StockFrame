package dev.kryptx.drawerscreen.storage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.resources.Identifier;

/**
 * One row on a monitor: an item id and how many of it the linked storage holds.
 * Only the id travels to the client, so each player sees the name in their own language.
 */
public record StockEntry(Identifier item, long count) {

    public static final Codec<StockEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                    Identifier.CODEC.fieldOf("item").forGetter(StockEntry::item),
                    Codec.LONG.fieldOf("count").forGetter(StockEntry::count))
            .apply(instance, StockEntry::new));

    public static final Codec<List<StockEntry>> LIST_CODEC = CODEC.listOf();
}

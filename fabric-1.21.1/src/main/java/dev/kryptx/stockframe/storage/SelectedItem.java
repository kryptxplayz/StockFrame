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
 * One thing a player picked to show on a screen: an item, a fluid or energy ({@code kind} + registry {@code item} id),
 * with an optional custom label (empty = the resource's own name).
 */
public record SelectedItem(ResourceKind kind, ResourceLocation item, String label) {

    public static final int MAX_LABEL_LENGTH = 32;
    public static final int MAX_SELECTED = 64;

    /** An item pick (the only kind before fluids and energy). */
    public SelectedItem(ResourceLocation item, String label) {
        this(ResourceKind.ITEM, item, label);
    }

    public static final Codec<SelectedItem> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                    Codecs.RESOURCE_KIND.optionalFieldOf("kind", ResourceKind.ITEM).forGetter(SelectedItem::kind),
                    ResourceLocation.CODEC.fieldOf("item").forGetter(SelectedItem::item),
                    Codec.STRING.optionalFieldOf("label", "").forGetter(SelectedItem::label))
            .apply(instance, SelectedItem::new));

    public static final Codec<List<SelectedItem>> LIST_CODEC = CODEC.listOf();

    public static final StreamCodec<ByteBuf, SelectedItem> STREAM_CODEC = StreamCodec.composite(
            Codecs.RESOURCE_KIND_STREAM, SelectedItem::kind,
            ResourceLocation.STREAM_CODEC, SelectedItem::item,
            ByteBufCodecs.stringUtf8(MAX_LABEL_LENGTH * 4), SelectedItem::label,
            SelectedItem::new);

    public static final StreamCodec<ByteBuf, List<SelectedItem>> LIST_STREAM_CODEC =
            STREAM_CODEC.apply(ByteBufCodecs.list(MAX_SELECTED));
}

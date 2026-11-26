package dev.kryptx.drawerscreen.storage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

/** One item a player picked to show on a screen, with an optional custom label (empty = the item's own name). */
public record SelectedItem(Identifier item, String label) {

    public static final int MAX_LABEL_LENGTH = 32;
    public static final int MAX_SELECTED = 64;

    public static final Codec<SelectedItem> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                    Identifier.CODEC.fieldOf("item").forGetter(SelectedItem::item),
                    Codec.STRING.optionalFieldOf("label", "").forGetter(SelectedItem::label))
            .apply(instance, SelectedItem::new));

    public static final Codec<List<SelectedItem>> LIST_CODEC = CODEC.listOf();

    public static final StreamCodec<ByteBuf, SelectedItem> STREAM_CODEC = StreamCodec.composite(
            Identifier.STREAM_CODEC, SelectedItem::item,
            ByteBufCodecs.stringUtf8(MAX_LABEL_LENGTH * 4), SelectedItem::label,
            SelectedItem::new);

    public static final StreamCodec<ByteBuf, List<SelectedItem>> LIST_STREAM_CODEC =
            STREAM_CODEC.apply(ByteBufCodecs.list(MAX_SELECTED));
}

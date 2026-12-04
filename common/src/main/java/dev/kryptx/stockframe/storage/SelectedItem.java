package dev.kryptx.stockframe.storage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.kryptx.stockframe.network.Codecs;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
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

    /** Network form (1.20.1 has no StreamCodec): kind, id, label. */
    public void write(FriendlyByteBuf buf) {
        Codecs.writeKind(buf, kind);
        buf.writeResourceLocation(item);
        buf.writeUtf(label, MAX_LABEL_LENGTH * 4);
    }

    public static SelectedItem read(FriendlyByteBuf buf) {
        return new SelectedItem(Codecs.readKind(buf), buf.readResourceLocation(), buf.readUtf(MAX_LABEL_LENGTH * 4));
    }

    public static void writeList(FriendlyByteBuf buf, List<SelectedItem> list) {
        Codecs.writeList(buf, list, (b, pick) -> pick.write(b));
    }

    public static List<SelectedItem> readList(FriendlyByteBuf buf) {
        return Codecs.readList(buf, MAX_SELECTED, SelectedItem::read);
    }
}

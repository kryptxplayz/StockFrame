package dev.kryptx.stockframe.client;

import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariantAttributes;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import dev.kryptx.stockframe.storage.ResourceKind;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;

/** How each kind of resource looks to the player: name (in their language), menu icon and amount colour. */
public final class ResourceDisplay {

    private static final int ITEM_AMOUNT_COLOR = 0xFF5CE1E6;
    private static final int FLUID_AMOUNT_COLOR = 0xFF7FB8FF;
    private static final int ENERGY_AMOUNT_COLOR = 0xFFFFD166;
    private static final int CHEMICAL_AMOUNT_COLOR = 0xFF9BE08A;
    private static final int SOURCE_AMOUNT_COLOR = 0xFFD7A8FF;
    /** Menu icon for source: Ars Nouveau's Source Gem (an amethyst shard if that item is missing). */
    private static final ResourceLocation SOURCE_ICON = new ResourceLocation("ars_nouveau", "source_gem");
    /** Menu icon for chemicals: Mekanism's Basic Chemical Tank (a glass bottle if that item is missing). */
    private static final ResourceLocation CHEMICAL_ICON = new ResourceLocation("mekanism", "basic_chemical_tank");

    private ResourceDisplay() {}

    public static String name(ResourceKind kind, ResourceLocation id) {
        return switch (kind) {
            case ITEM -> DisplayNames.readable(new ItemStack(BuiltInRegistries.ITEM.get(id)).getHoverName().getString(), id.getPath());
            case FLUID -> DisplayNames.readable(FluidVariantAttributes.getName(FluidVariant.of(BuiltInRegistries.FLUID.get(id))).getString(), id.getPath());
            case ENERGY -> Component.translatable("screen.stockframe.energy").getString();
            case CHEMICAL -> chemicalName(id);
            case SOURCE -> Component.translatable("screen.stockframe.source").getString();
            case EU -> Component.translatable("screen.stockframe.energy_eu").getString();
        };
    }

    /**
     * A chemical's name from Mekanism's own translation ("chemical.mekanism.hydrogen" = "Hydrogen"), so no Mekanism
     * class is needed; without a translation, the id's path in title case.
     */
    private static String chemicalName(ResourceLocation id) {
        // 1.20.1 (Mekanism 10.4): ids carry the type, "mekanism:gas/hydrogen", and Mekanism's own key is
        // "<type>.<namespace>.<name>" ("gas.mekanism.hydrogen" = "Hydrogen", "slurry.mekanism.dirty_iron" = "Dirty Iron Slurry").
        int slash = id.getPath().indexOf('/');
        String type = slash > 0 ? id.getPath().substring(0, slash) : "chemical";
        String path = id.getPath().substring(slash + 1);
        String key = type + "." + id.getNamespace() + "." + path;
        if (I18n.exists(key)) {
            return I18n.get(key);
        }
        StringBuilder name = new StringBuilder();
        for (String word : path.split("_")) {
            if (!word.isEmpty()) {
                name.append(name.isEmpty() ? "" : " ").append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
            }
        }
        return name.toString();
    }

    /** The icon in the menu: the item itself, a fluid's bucket (a plain bucket if it has none), redstone for energy. */
    public static ItemStack icon(ResourceKind kind, ResourceLocation id) {
        return switch (kind) {
            case ITEM -> new ItemStack(BuiltInRegistries.ITEM.get(id));
            case FLUID -> {
                Fluid fluid = BuiltInRegistries.FLUID.get(id);
                Item bucket = fluid.getBucket();
                yield new ItemStack(bucket == Items.AIR ? Items.BUCKET : bucket);
            }
            case ENERGY -> new ItemStack(Items.REDSTONE);
            case CHEMICAL -> {
                Item tank = BuiltInRegistries.ITEM.get(CHEMICAL_ICON);
                yield new ItemStack(tank == Items.AIR ? Items.GLASS_BOTTLE : tank);
            }
            case SOURCE -> {
                Item gem = BuiltInRegistries.ITEM.get(SOURCE_ICON);
                yield new ItemStack(gem == Items.AIR ? Items.AMETHYST_SHARD : gem);
            }
            case EU -> new ItemStack(Items.REDSTONE);
        };
    }

    /** Amounts are colour-coded by kind so a mixed screen reads at a glance. */
    public static int amountColor(ResourceKind kind) {
        return switch (kind) {
            case ITEM -> ITEM_AMOUNT_COLOR;
            case FLUID -> FLUID_AMOUNT_COLOR;
            case ENERGY -> ENERGY_AMOUNT_COLOR;
            case CHEMICAL -> CHEMICAL_AMOUNT_COLOR;
            case SOURCE -> SOURCE_AMOUNT_COLOR;
            case EU -> ENERGY_AMOUNT_COLOR;
        };
    }
}

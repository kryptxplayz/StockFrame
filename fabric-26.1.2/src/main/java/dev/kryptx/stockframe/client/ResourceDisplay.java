package dev.kryptx.stockframe.client;

import dev.kryptx.stockframe.storage.ResourceKind;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariantAttributes;

/** How each kind of resource looks to the player: name (in their language), menu icon and amount colour. */
public final class ResourceDisplay {

    private static final int ITEM_AMOUNT_COLOR = 0xFF5CE1E6;
    private static final int FLUID_AMOUNT_COLOR = 0xFF7FB8FF;
    private static final int ENERGY_AMOUNT_COLOR = 0xFFFFD166;
    private static final int CHEMICAL_AMOUNT_COLOR = 0xFF9BE08A;
    private static final int SOURCE_AMOUNT_COLOR = 0xFFD7A8FF;
    /** Menu icon for source: Ars Nouveau's Source Gem (an amethyst shard if that item is missing). */
    private static final Identifier SOURCE_ICON = Identifier.fromNamespaceAndPath("ars_nouveau", "source_gem");
    /** Menu icon for chemicals: Mekanism's Basic Chemical Tank (a glass bottle if that item is missing). */
    private static final Identifier CHEMICAL_ICON = Identifier.fromNamespaceAndPath("mekanism", "basic_chemical_tank");

    private ResourceDisplay() {}

    public static String name(ResourceKind kind, Identifier id) {
        return switch (kind) {
            case ITEM -> DisplayNames.readable(new ItemStack(BuiltInRegistries.ITEM.getValue(id)).getHoverName().getString(), id.getPath());
            case FLUID -> DisplayNames.readable(FluidVariantAttributes.getName(FluidVariant.of(BuiltInRegistries.FLUID.getValue(id))).getString(), id.getPath());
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
    private static String chemicalName(Identifier id) {
        String key = "chemical." + id.getNamespace() + "." + id.getPath();
        if (I18n.exists(key)) {
            return I18n.get(key);
        }
        StringBuilder name = new StringBuilder();
        for (String word : id.getPath().split("_")) {
            if (!word.isEmpty()) {
                name.append(name.isEmpty() ? "" : " ").append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
            }
        }
        return name.toString();
    }

    /** The icon in the menu: the item itself, a fluid's bucket (a plain bucket if it has none), redstone for energy. */
    public static ItemStack icon(ResourceKind kind, Identifier id) {
        return switch (kind) {
            case ITEM -> new ItemStack(BuiltInRegistries.ITEM.getValue(id));
            case FLUID -> {
                Fluid fluid = BuiltInRegistries.FLUID.getValue(id);
                Item bucket = fluid.getBucket();
                yield new ItemStack(bucket == Items.AIR ? Items.BUCKET : bucket);
            }
            case ENERGY -> new ItemStack(Items.REDSTONE);
            case CHEMICAL -> {
                Item tank = BuiltInRegistries.ITEM.getValue(CHEMICAL_ICON);
                yield new ItemStack(tank == Items.AIR ? Items.GLASS_BOTTLE : tank);
            }
            case SOURCE -> {
                Item gem = BuiltInRegistries.ITEM.getValue(SOURCE_ICON);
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

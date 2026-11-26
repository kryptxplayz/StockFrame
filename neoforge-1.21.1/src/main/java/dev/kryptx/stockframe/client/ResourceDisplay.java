package dev.kryptx.stockframe.client;

import dev.kryptx.stockframe.storage.ResourceKind;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

/** How each kind of resource looks to the player: name (in their language), menu icon and amount colour. */
public final class ResourceDisplay {

    private static final int ITEM_AMOUNT_COLOR = 0xFF5CE1E6;
    private static final int FLUID_AMOUNT_COLOR = 0xFF7FB8FF;
    private static final int ENERGY_AMOUNT_COLOR = 0xFFFFD166;

    private ResourceDisplay() {}

    public static String name(ResourceKind kind, ResourceLocation id) {
        return switch (kind) {
            case ITEM -> new ItemStack(BuiltInRegistries.ITEM.get(id)).getHoverName().getString();
            case FLUID -> new FluidStack(BuiltInRegistries.FLUID.get(id), 1000).getHoverName().getString();
            case ENERGY -> Component.translatable("screen.stockframe.energy").getString();
        };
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
        };
    }

    /** Amounts are colour-coded by kind so a mixed screen reads at a glance. */
    public static int amountColor(ResourceKind kind) {
        return switch (kind) {
            case ITEM -> ITEM_AMOUNT_COLOR;
            case FLUID -> FLUID_AMOUNT_COLOR;
            case ENERGY -> ENERGY_AMOUNT_COLOR;
        };
    }
}

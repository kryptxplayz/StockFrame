package dev.kryptx.stockframe.item;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;

/**
 * The Monitor Linker on NeoForge: NeoForge's {@code onItemUseFirst} runs BEFORE the clicked block reacts, which is when
 * the Linker must act (see {@link LinkToolItem#useFirst}). Made through PlatformHelper.newLinkTool.
 */
public class NeoForgeLinkToolItem extends LinkToolItem {

    public NeoForgeLinkToolItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        return useFirst(stack, context);
    }
}

package dev.kryptx.stockframe.item;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;

/**
 * The Monitor Linker on Forge: Forge's {@code onItemUseFirst} runs BEFORE the clicked block reacts, which is when
 * the Linker must act (see {@link LinkToolItem#useFirst}). Made through PlatformHelper.newLinkTool.
 */
public class ForgeLinkToolItem extends LinkToolItem {

    public ForgeLinkToolItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        return useFirst(stack, context);
    }
}

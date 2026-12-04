package dev.kryptx.stockframe.item;

import java.util.function.Consumer;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * The StockFrame Guide: right-click to read how every StockFrame block works. On the client it opens GuideME's guide
 * when GuideME is installed, else the built-in reader (both read the same pages). The opener is set by StockFrameClient,
 * so this common class never names a client class. Crafted from a book and a Display Monitor: a StockFrame item, so the
 * recipe can never collide with another mod's guide book.
 */
public class GuideBookItem extends Item {

    private static Consumer<Player> clientOpener = player -> {};

    public GuideBookItem(Properties properties) {
        super(properties);
    }

    public static void setClientOpener(Consumer<Player> opener) {
        clientOpener = opener;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) {
            clientOpener.accept(player);
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, @org.jetbrains.annotations.Nullable net.minecraft.world.level.Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.stockframe.guide_book").withStyle(ChatFormatting.GRAY));
    }
}

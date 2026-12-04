package dev.kryptx.stockframe.item;

import dev.kryptx.stockframe.Config;
import dev.kryptx.stockframe.ModRegistry;
import dev.kryptx.stockframe.block.DisplayMonitorBlockEntity;
import dev.kryptx.stockframe.storage.StorageReader;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/**
 * Right-click a storage block (Storage Controller, Controller Access Point, chest...) to record it, then right-click
 * a Display Monitor to link that monitor to it. Sneak-right-click in the air clears the tool.
 *
 * <p>Acts BEFORE the clicked block reacts ({@link #useFirst}): a storage controller that handles right-clicks itself
 * would otherwise swallow the click. Each loader hooks that moment its own way (see PlatformHelper.newLinkTool).
 */
public class LinkToolItem extends Item {

    public LinkToolItem(Item.Properties properties) {
        super(properties);
    }

    /**
     * Runs BEFORE the clicked block reacts: NeoForge calls it from onItemUseFirst (NeoForgeLinkToolItem), Fabric from
     * UseBlockCallback (StockFrameFabric). PASS lets the click go on to the block as normal.
     */
    public InteractionResult useFirst(ItemStack stack, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (level.getBlockEntity(pos) == null) {
            return InteractionResult.PASS; // no storage and no monitor here; let the click behave normally
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS; // the server decides; stop the client predicting a block interaction
        }
        Player player = context.getPlayer();

        if (level.getBlockEntity(pos) instanceof DisplayMonitorBlockEntity note && note.isNoteScreen()) {
            tell(player, Component.translatable("message.stockframe.note_not_linkable"));
            return InteractionResult.SUCCESS;
        }
        if (level.getBlockEntity(pos) instanceof DisplayMonitorBlockEntity monitor) {
            GlobalPos stored = stack.get(ModRegistry.LINKED_STORAGE.get());
            if (stored == null) {
                tell(player, Component.translatable("message.stockframe.tool_empty"));
            } else if (!stored.dimension().equals(level.dimension())) {
                tell(player, Component.translatable("message.stockframe.other_dimension"));
            } else if (!stored.pos().closerThan(pos, Config.linkRange())) {
                tell(player, Component.translatable("message.stockframe.too_far", Config.linkRange()));
            } else {
                monitor.linkScreen(stored.pos());
                tell(player, Component.translatable("message.stockframe.monitor_linked", format(stored.pos())));
            }
            return InteractionResult.SUCCESS;
        }

        if (StorageReader.hasAnyStorage(level, pos)) {
            stack.set(ModRegistry.LINKED_STORAGE.get(), GlobalPos.of(level.dimension(), pos.immutable()));
            stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
            tell(player, Component.translatable(
                    "message.stockframe.storage_recorded", level.getBlockState(pos).getBlock().getName(), format(pos)));
            return InteractionResult.SUCCESS;
        }

        return InteractionResult.PASS; // a block entity without item storage (furnace UI etc.) keeps working
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown() && stack.has(ModRegistry.LINKED_STORAGE.get())) {
            if (!level.isClientSide()) {
                stack.remove(ModRegistry.LINKED_STORAGE.get());
                stack.remove(DataComponents.ENCHANTMENT_GLINT_OVERRIDE);
                tell(player, Component.translatable("message.stockframe.tool_cleared"));
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
        }
        return InteractionResultHolder.pass(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        GlobalPos stored = stack.get(ModRegistry.LINKED_STORAGE.get());
        if (stored == null) {
            tooltip.add(Component.translatable("tooltip.stockframe.link_tool.empty").withStyle(ChatFormatting.GRAY));
        } else {
            tooltip.add(Component.translatable("tooltip.stockframe.link_tool.stored", format(stored.pos()))
                    .withStyle(ChatFormatting.AQUA));
        }
        tooltip.add(Component.translatable("tooltip.stockframe.link_tool.help").withStyle(ChatFormatting.DARK_GRAY));
    }

    private static void tell(Player player, Component message) {
        if (player != null) {
            player.displayClientMessage(message, true); // action bar
        }
    }

    private static String format(BlockPos pos) {
        return pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
    }
}

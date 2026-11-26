package dev.kryptx.drawerscreen.item;

import dev.kryptx.drawerscreen.Config;
import dev.kryptx.drawerscreen.ModRegistry;
import dev.kryptx.drawerscreen.block.DisplayMonitorBlockEntity;
import dev.kryptx.drawerscreen.storage.StorageReader;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/**
 * Right-click a storage block (Storage Controller, Controller Access Point, chest...) to record it, then right-click
 * a Display Monitor to link that monitor to it. Sneak-right-click in the air clears the tool.
 *
 * <p>Uses {@code onItemUseFirst} so it acts BEFORE the clicked block reacts: a storage controller that handles
 * right-clicks itself would otherwise swallow the click.
 */
public class LinkToolItem extends Item {

    public LinkToolItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (level.getBlockEntity(pos) == null) {
            return InteractionResult.PASS; // no storage and no monitor here; let the click behave normally
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS; // the server decides; stop the client predicting a block interaction
        }
        Player player = context.getPlayer();

        if (level.getBlockEntity(pos) instanceof DisplayMonitorBlockEntity monitor) {
            GlobalPos stored = stack.get(ModRegistry.LINKED_STORAGE.get());
            if (stored == null) {
                tell(player, Component.translatable("message.drawerscreen.tool_empty"));
            } else if (!stored.dimension().equals(level.dimension())) {
                tell(player, Component.translatable("message.drawerscreen.other_dimension"));
            } else if (!stored.pos().closerThan(pos, Config.linkRange())) {
                tell(player, Component.translatable("message.drawerscreen.too_far", Config.linkRange()));
            } else {
                monitor.linkScreen(stored.pos());
                tell(player, Component.translatable("message.drawerscreen.monitor_linked", format(stored.pos())));
            }
            return InteractionResult.SUCCESS;
        }

        if (StorageReader.find(level, pos) != null) {
            stack.set(ModRegistry.LINKED_STORAGE.get(), GlobalPos.of(level.dimension(), pos.immutable()));
            stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
            tell(player, Component.translatable(
                    "message.drawerscreen.storage_recorded", level.getBlockState(pos).getBlock().getName(), format(pos)));
            return InteractionResult.SUCCESS;
        }

        return InteractionResult.PASS; // a block entity without item storage (furnace UI etc.) keeps working
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown() && stack.has(ModRegistry.LINKED_STORAGE.get())) {
            if (!level.isClientSide()) {
                stack.remove(ModRegistry.LINKED_STORAGE.get());
                stack.remove(DataComponents.ENCHANTMENT_GLINT_OVERRIDE);
                tell(player, Component.translatable("message.drawerscreen.tool_cleared"));
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    @Override
    public void appendHoverText(
            ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        GlobalPos stored = stack.get(ModRegistry.LINKED_STORAGE.get());
        if (stored == null) {
            tooltip.accept(Component.translatable("tooltip.drawerscreen.link_tool.empty").withStyle(ChatFormatting.GRAY));
        } else {
            tooltip.accept(Component.translatable("tooltip.drawerscreen.link_tool.stored", format(stored.pos()))
                    .withStyle(ChatFormatting.AQUA));
        }
        tooltip.accept(Component.translatable("tooltip.drawerscreen.link_tool.help").withStyle(ChatFormatting.DARK_GRAY));
    }

    private static void tell(Player player, Component message) {
        if (player != null) {
            player.sendOverlayMessage(message);
        }
    }

    private static String format(BlockPos pos) {
        return pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
    }
}

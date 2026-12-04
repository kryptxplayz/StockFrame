package dev.kryptx.stockframe.item;

import dev.kryptx.stockframe.Config;
import dev.kryptx.stockframe.block.DisplayMonitorBlockEntity;
import dev.kryptx.stockframe.storage.StorageReader;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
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
import org.jetbrains.annotations.Nullable;

/**
 * Right-click a storage block (Storage Controller, Controller Access Point, chest...) to record it, then right-click
 * a Display Monitor to link that monitor to it. Sneak-right-click in the air clears the tool.
 *
 * <p>Acts BEFORE the clicked block reacts ({@link #useFirst}): a storage controller that handles right-clicks itself
 * would otherwise swallow the click. Each loader hooks that moment its own way (see PlatformHelper.newLinkTool).
 *
 * <p>1.20.1 has no data components: the recorded storage is the stack tag {@value #TAG} (dimension + position, the
 * same GlobalPos codec 1.21's {@code linked_storage} component uses), and the glint comes from {@link #isFoil}.
 */
public class LinkToolItem extends Item {

    public static final String TAG = "LinkedStorage";

    public LinkToolItem(Item.Properties properties) {
        super(properties);
    }

    /** The storage this Linker has recorded, or null. */
    @Nullable
    public static GlobalPos linked(ItemStack stack) {
        if (stack.getTag() == null || !stack.getTag().contains(TAG, Tag.TAG_COMPOUND)) {
            return null;
        }
        return GlobalPos.CODEC.parse(NbtOps.INSTANCE, stack.getTag().get(TAG)).result().orElse(null);
    }

    private static void setLinked(ItemStack stack, GlobalPos pos) {
        GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, pos).result().ifPresent(tag -> stack.getOrCreateTag().put(TAG, tag));
    }

    private static void clearLinked(ItemStack stack) {
        stack.removeTagKey(TAG);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return linked(stack) != null;
    }

    /**
     * Runs BEFORE the clicked block reacts: Forge calls it from onItemUseFirst (ForgeLinkToolItem), Fabric from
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
            GlobalPos stored = linked(stack);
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
            setLinked(stack, GlobalPos.of(level.dimension(), pos.immutable()));
            tell(player, Component.translatable(
                    "message.stockframe.storage_recorded", level.getBlockState(pos).getBlock().getName(), format(pos)));
            return InteractionResult.SUCCESS;
        }

        return InteractionResult.PASS; // a block entity without item storage (furnace UI etc.) keeps working
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown() && linked(stack) != null) {
            if (!level.isClientSide()) {
                clearLinked(stack);
                tell(player, Component.translatable("message.stockframe.tool_cleared"));
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
        }
        return InteractionResultHolder.pass(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        GlobalPos stored = linked(stack);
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

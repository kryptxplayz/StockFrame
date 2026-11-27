package dev.kryptx.stockframe.block;

import dev.kryptx.stockframe.ModRegistry;
import dev.kryptx.stockframe.notes.NoteInteractions;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Everything the Display Monitor and the Flat Monitor share: joining into screens ({@link MonitorGroups}), the joined
 * edges (UP/DOWN/LEFT/RIGHT, as seen by the reader, so the model drops the bezel there), the item-picking menu on an
 * empty-hand click, and the block entity. Subclasses only decide their shape and their {@link ScreenFrame}.
 */
public abstract class AbstractScreenBlock extends BaseEntityBlock {

    public static final BooleanProperty UP = BooleanProperty.create("up");
    public static final BooleanProperty DOWN = BooleanProperty.create("down");
    public static final BooleanProperty LEFT = BooleanProperty.create("left");
    public static final BooleanProperty RIGHT = BooleanProperty.create("right");
    /**
     * Placed while sneaking (Kryptx's ask, 2026-11-27, "like crouch-placing a chest"): this screen stays on its own
     * and never joins its neighbours, so two screens side by side can show different storage. Kept in the block state,
     * not only at placement, because screens regroup whenever a neighbour changes: a later normal placement next to it
     * must not pull it in. Blocks saved before this existed load as false (they join, as before). The blockstate files
     * need no change: a variant key only checks the properties it names (VariantSelector / BlockStateModelLoader).
     */
    public static final BooleanProperty STANDALONE = BooleanProperty.create("standalone");

    protected AbstractScreenBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    /** True for Note Screens (player-written content); false for storage screens. */
    public boolean isNoteScreen() {
        return false;
    }

    /** Which way this screen faces and which way its text runs. */
    public abstract ScreenFrame frame(BlockState state);

    /**
     * Where the text sits along the front axis, from the block centre: 0.5 for a full block's face, less for a thin
     * panel whose front face is set back.
     */
    public abstract float faceOffset();

    /**
     * Two monitors join only if they are the same kind of block with the same frame (a flat never joins a full one) and
     * neither was placed standalone (sneaking).
     */
    public boolean joinsWith(BlockState self, BlockState other) {
        return other.getBlock() == this && frame(other).equals(frame(self))
                && !self.getValue(STANDALONE) && !other.getValue(STANDALONE);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(UP, DOWN, LEFT, RIGHT, STANDALONE);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        // oldState.is(this) = only our own edge properties changed: not a new monitor, nothing to regroup.
        if (!level.isClientSide() && !oldState.is(this)) {
            MonitorGroups.regroup(level, pos, state);
        }
    }

    /**
     * 1.21.1 calls this after the new block is already in the world (like 26.1's affectNeighborsAfterRemoval). Skipped
     * when only our own edge properties changed (same block): that is a regroup, not a removal.
     */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        boolean removed = !state.is(newState.getBlock());
        super.onRemove(state, level, pos, newState, movedByPiston);
        if (removed && level instanceof ServerLevel) {
            MonitorGroups.afterRemoval(level, pos, state);
        }
    }

    /** Full blocks have a casing to dye; a flat panel only has a bezel (Kryptx, v0.0.28). */
    public boolean hasCasing() {
        return true;
    }

    /**
     * Right-click with a dye (v0.0.28): the FRONT (the screen side) dyes the bezel, any other side the casing; a flat
     * panel has no casing, so any side dyes its bezel. The whole screen changes, like its other colours, and the dye
     * is used up unless in creative. The same colour again does nothing. Any other item in hand acts normally.
     */
    @Override
    protected ItemInteractionResult useItemOn(
            ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(stack.getItem() instanceof DyeItem dyeItem) || !(level.getBlockEntity(pos) instanceof DisplayMonitorBlockEntity monitor)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        DyeColor dye = dyeItem.getDyeColor();
        boolean bezel = !hasCasing() || hit.getDirection() == frame(state).front();
        ScreenLook look = monitor.getLook();
        ScreenLook dyed = bezel ? look.withBezel(dye.getId()) : look.withCasing(dye.getId());
        if (dyed.equals(look)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide()) {
            monitor.setScreenLook(dyed);
            level.playSound(null, pos, SoundEvents.DYE_USE, SoundSource.BLOCKS, 1F, 1F);
            stack.consume(1, player);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    /**
     * Empty hand on a storage screen: open the item-picking menu. Empty hand on a note screen: tick the clicked to-do,
     * or open the note editor (sneaking, or not on a to-do); that is decided on the client (see NoteInteractions).
     * Holding anything: do nothing here, so the held item acts normally (above all, a monitor in hand still places
     * against this one, which is how walls get built).
     */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!player.getMainHandItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (isNoteScreen()) {
            if (level.isClientSide()) {
                NoteInteractions.client().use(pos, hitResult, player.isShiftKeyDown());
            }
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer serverPlayer && level.getBlockEntity(pos) instanceof DisplayMonitorBlockEntity monitor) {
            monitor.openConfig(serverPlayer);
        }
        return InteractionResult.SUCCESS;
    }

    /** 1.21.1's BaseEntityBlock hides the block model (INVISIBLE, for renderer-only blocks); screens show theirs. */
    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DisplayMonitorBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        // Only the server reads storage; clients receive the results through block entity updates. Note screens read
        // nothing, so they do not tick at all (performance, v0.0.29: a 7x1 sign was 7 ticking blocks doing nothing).
        return level.isClientSide() || isNoteScreen()
                ? null
                : createTickerHelper(type, ModRegistry.DISPLAY_MONITOR_BE.get(), DisplayMonitorBlockEntity::serverTick);
    }
}

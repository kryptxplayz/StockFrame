package dev.kryptx.stockframe.block;

import com.mojang.serialization.MapCodec;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.FrontAndTop;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A 1-pixel panel that sits flat against whatever it was placed on: a wall, a floor or a ceiling. Uses vanilla's
 * front-and-top orientation (the jigsaw block's): front = the face it was placed on, pointing at the viewer; top = which
 * way the text runs. On a floor the top points away from the player (read it looking down); on a ceiling it points
 * back towards the player (read it looking up).
 */
public class FlatMonitorBlock extends AbstractScreenBlock {

    public static final MapCodec<FlatMonitorBlock> CODEC = simpleCodec(FlatMonitorBlock::new);
    public static final EnumProperty<FrontAndTop> ORIENTATION = BlockStateProperties.ORIENTATION;

    /** A flat panel has no casing to dye, only a bezel (Kryptx, v0.0.28). */
    @Override
    public boolean hasCasing() {
        return false;
    }

    /**
     * Panel thickness in pixels; the panel occupies the side of the block it is mounted on. 2 until v0.0.34, halved on
     * Kryptx's ask (tools/gen_monitor_assets.py FLAT_THICKNESS must match: the models are drawn from it).
     */
    public static final int THICKNESS = 1;

    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);

    static {
        double t = THICKNESS;
        SHAPES.put(Direction.NORTH, Block.box(0, 0, 16 - t, 16, 16, 16)); // facing north = mounted on the south side
        SHAPES.put(Direction.SOUTH, Block.box(0, 0, 0, 16, 16, t));
        SHAPES.put(Direction.WEST, Block.box(16 - t, 0, 0, 16, 16, 16));
        SHAPES.put(Direction.EAST, Block.box(0, 0, 0, t, 16, 16));
        SHAPES.put(Direction.UP, Block.box(0, 0, 0, 16, t, 16));          // on a floor
        SHAPES.put(Direction.DOWN, Block.box(0, 16 - t, 0, 16, 16, 16));  // on a ceiling
    }

    public FlatMonitorBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any()
                .setValue(ORIENTATION, FrontAndTop.NORTH_UP)
                .setValue(UP, false)
                .setValue(DOWN, false)
                .setValue(LEFT, false)
                .setValue(RIGHT, false)
                .setValue(STANDALONE, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public ScreenFrame frame(BlockState state) {
        FrontAndTop orientation = state.getValue(ORIENTATION);
        return ScreenFrame.of(orientation.front(), orientation.top());
    }

    @Override
    public float faceOffset() {
        return -0.5F + THICKNESS / 16F;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction front = context.getClickedFace();
        Direction look = context.getHorizontalDirection();
        Direction top = switch (front) {
            case UP -> look;                  // looking down at a floor: the far edge is "up"
            case DOWN -> look.getOpposite();  // looking up at a ceiling: the near edge is "up"
            default -> Direction.UP;          // walls read upright
        };
        return defaultBlockState().setValue(ORIENTATION, FrontAndTop.fromFrontAndTop(front, top))
                .setValue(STANDALONE, context.isSecondaryUseActive()); // sneaking: stays on its own
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(ORIENTATION).front());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(ORIENTATION, rotation.rotation().rotate(state.getValue(ORIENTATION)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(ORIENTATION, mirror.rotation().rotate(state.getValue(ORIENTATION)));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ORIENTATION);
    }
}

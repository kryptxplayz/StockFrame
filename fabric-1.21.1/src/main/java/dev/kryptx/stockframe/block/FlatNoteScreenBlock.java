package dev.kryptx.stockframe.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** The flat Note Screen: a thin panel for walls, floors and ceilings, for player-written content. */
public class FlatNoteScreenBlock extends FlatMonitorBlock {

    public static final MapCodec<FlatNoteScreenBlock> CODEC = simpleCodec(FlatNoteScreenBlock::new);

    public FlatNoteScreenBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public boolean isNoteScreen() {
        return true;
    }
}

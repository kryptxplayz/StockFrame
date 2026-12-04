package dev.kryptx.stockframe.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** The full-block Note Screen: a wall screen for player-written content (signs, to-do lists). */
public class NoteScreenBlock extends DisplayMonitorBlock {

    public static final MapCodec<NoteScreenBlock> CODEC = simpleCodec(NoteScreenBlock::new);

    public NoteScreenBlock(BlockBehaviour.Properties properties) {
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

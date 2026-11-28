package dev.kryptx.stockframe.block;

import net.minecraft.world.level.block.state.BlockBehaviour;

/** The flat Note Screen: a thin panel for walls, floors and ceilings, for player-written content. */
public class FlatNoteScreenBlock extends FlatMonitorBlock {


    public FlatNoteScreenBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }


    @Override
    public boolean isNoteScreen() {
        return true;
    }
}

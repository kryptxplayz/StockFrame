package dev.kryptx.stockframe.block;

import net.minecraft.world.level.block.state.BlockBehaviour;

/** The full-block Note Screen: a wall screen for player-written content (signs, to-do lists). */
public class NoteScreenBlock extends DisplayMonitorBlock {


    public NoteScreenBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }


    @Override
    public boolean isNoteScreen() {
        return true;
    }
}

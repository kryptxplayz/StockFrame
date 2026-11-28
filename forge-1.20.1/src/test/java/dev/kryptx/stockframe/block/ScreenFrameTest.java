package dev.kryptx.stockframe.block;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

/**
 * "Right" must be the READER's right hand for every orientation, or text renders mirrored and screens merge the wrong
 * way. Expected values worked out by hand: stand where you would read the screen and point right.
 */
class ScreenFrameTest {

    private static Direction right(Direction front, Direction top) {
        return ScreenFrame.of(front, top).right();
    }

    @Test
    void wallsReadUpright() {
        assertEquals(Direction.EAST, right(Direction.SOUTH, Direction.UP));  // you face north, right hand east
        assertEquals(Direction.WEST, right(Direction.NORTH, Direction.UP));
        assertEquals(Direction.NORTH, right(Direction.EAST, Direction.UP));
        assertEquals(Direction.SOUTH, right(Direction.WEST, Direction.UP));
    }

    @Test
    void floorsReadLookingDownWithTopAwayFromYou() {
        assertEquals(Direction.EAST, right(Direction.UP, Direction.NORTH)); // you face north looking down
        assertEquals(Direction.WEST, right(Direction.UP, Direction.SOUTH));
        assertEquals(Direction.SOUTH, right(Direction.UP, Direction.EAST));
        assertEquals(Direction.NORTH, right(Direction.UP, Direction.WEST));
    }

    @Test
    void ceilingsReadLookingUpWithTopTowardsYou() {
        assertEquals(Direction.EAST, right(Direction.DOWN, Direction.SOUTH)); // you face north looking up
        assertEquals(Direction.WEST, right(Direction.DOWN, Direction.NORTH));
        assertEquals(Direction.SOUTH, right(Direction.DOWN, Direction.WEST));
        assertEquals(Direction.NORTH, right(Direction.DOWN, Direction.EAST));
    }

    @Test
    void wallFramesMatchTheOldHorizontalRule() {
        // Milestones 1-4 used right = facing.getCounterClockWise() for wall monitors; nothing may change for them.
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            assertEquals(facing.getCounterClockWise(), right(facing, Direction.UP));
        }
    }

    @Test
    void stepAndCoordinatesRoundTrip() {
        BlockPos start = new BlockPos(10, 64, -5);
        for (Direction front : Direction.values()) {
            for (Direction top : Direction.values()) {
                if (top.getAxis() == front.getAxis()) {
                    continue;
                }
                ScreenFrame frame = ScreenFrame.of(front, top);
                BlockPos moved = frame.step(start, 3, 2);
                assertEquals(3, frame.column(start, moved), frame.toString());
                assertEquals(2, frame.row(start, moved), frame.toString());
            }
        }
    }
}

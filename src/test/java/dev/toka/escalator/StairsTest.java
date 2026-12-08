package dev.toka.escalator;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class StairsTest {
    @Test public void upsideDownStairsAreFlatFloorWhicheverWayTheyFace() {
        for (int facing = 0; facing < 4; facing++) assertEquals(Path.FLAT, Stairs.stair(facing | 0x04, 0, -1));
        assertEquals(Path.STAIR, Stairs.stair(3, 0, -1));
        assertEquals(Path.NONE, Stairs.stair(2, 0, -1));
    }
}

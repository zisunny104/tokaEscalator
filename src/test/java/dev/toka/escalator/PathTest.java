package dev.toka.escalator;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class PathTest {
    private final Path up = Path.between(0, 64, 0, 4, 68, 0, true);

    @Test public void onlyStraightDiagonalsAreAccepted() {
        assertNotNull(up);
        assertEquals(5, up.steps());
        assertNull(Path.between(0, 64, 0, 4, 68, 5, true));
        assertNull(Path.between(0, 64, 0, 4, 66, 0, true));
        assertNull(Path.between(0, 64, 0, 0, 64, 0, true));
    }

    @Test public void reversingSwapsTheEnds() {
        assertEquals(Path.between(4, 68, 0, 0, 64, 0, true), up.reversed());
        assertEquals(up, up.reversed().reversed());
    }

    @Test public void platformsAndSidesAreLeftAlone() {
        assertNull(up.motion(-0.2, 64, 0.5, 0.1));
        assertNull(up.motion(5.2, 69, 0.5, 0.1));
        assertNull(up.motion(2.5, 67, 1.6, 0.1));
        assertNull(up.motion(2.5, 70, 0.5, 0.1));
    }

    @Test public void diagonalCornersMakeAWideOne() {
        Path wide = Path.between(0, 64, 0, 4, 68, -1, true);
        assertEquals(2, wide.width());
        assertNotNull(wide.motion(2.5, 67, 0.5, 0.1));
        assertNotNull(wide.motion(2.5, 67, -0.5, 0.1));
        assertNull(wide.motion(2.5, 67, 1.5, 0.1));
        assertNull(wide.motion(2.5, 67, -1.5, 0.1));
        assertEquals(Path.between(4, 68, -1, 0, 64, 0, true), wide.reversed());
    }

    @Test public void ridesFromEndToEnd() {
        ride(up, 64.5);
        ride(up.reversed(), 69);
        ride(Path.between(0, 64, 0, 0, 68, -4, false), 64.5);
    }

    /** Applies the motion from the entry edge until it stops, which must be at the far edge. */
    private static void ride(Path path, double y) {
        double x = path.x() + 0.5 - path.dx() * 0.45, z = path.z() + 0.5 - path.dz() * 0.45;
        double[] motion;
        for (int ticks = 0; ticks < 200 && (motion = path.motion(x, y, z, 0.1)) != null; ticks++) {
            x += motion[0];
            y += motion[1];
            z += motion[2];
        }
        double along = (x - path.x() - 0.5) * path.dx() + (z - path.z() - 0.5) * path.dz();
        assertTrue("stopped at " + along, along >= path.steps() - 0.5 && along < path.steps() - 0.39);
        assertEquals(path.y() + path.rise() * (path.steps() - 0.5) + 1, y, 0.2);
    }
}

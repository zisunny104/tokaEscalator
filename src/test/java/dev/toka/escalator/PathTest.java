package dev.toka.escalator;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;

public class PathTest {
    private final Map<List<Integer>, Character> world = new HashMap<>();
    private final Path.Cells cells = (x, y, z, upX, upZ) -> world.getOrDefault(List.of(x, y, z), Path.NONE);

    /** Builds columns along x from (0, 64, z) and returns the traced result. */
    private Path.Result build(String shape, int z, boolean down) {
        int y = 64;
        for (int i = 0; i < shape.length(); i++) {
            if (i > 0 && shape.charAt(i) == 'S') y++;
            world.put(List.of(i, y, z), shape.charAt(i));
        }
        int[] low = {0, 64, z}, high = {shape.length() - 1, y, z};
        return Path.trace(cells, down ? high : low, down ? low : high);
    }

    @Test public void flatEndsAndMiddleAreFollowed() {
        for (String shape : List.of("SSSS", "FSSSF", "SSFSS", "FFSSFSSFF")) {
            world.clear();
            Path path = build(shape, 0, false).path();
            assertEquals(shape, path.shape());
            assertEquals(1, path.rise());
        }
        assertEquals(-1, build("FSSF", 0, true).path().rise());
        assertEquals(0, build("FFFF", 9, false).path().rise());
    }

    @Test public void aGapIsReported() {
        build("SSSSS", 0, false);
        world.remove(List.of(2, 66, 0));
        assertArrayEquals(new int[]{2, 65, 0}, Path.trace(cells, new int[]{0, 64, 0}, new int[]{4, 68, 0}).wrong());
    }

    @Test public void diagonalCornersMakeAWideOne() {
        build("FSSF", 0, false);
        build("FSSF", 1, false);
        Path wide = Path.trace(cells, new int[]{0, 64, 0}, new int[]{3, 66, 1}).path();
        assertEquals(2, wide.width());
        assertNotNull(wide.motion(1.5, 66, 1.5, 0.1));
        assertNull(wide.motion(1.5, 66, 2.5, 0.1));
        assertNull(wide.motion(1.5, 66, -0.5, 0.1));
    }

    @Test public void aFlatSquareHasNoDirection() {
        build("FF", 0, false);
        build("FF", 1, false);
        assertTrue(Path.trace(cells, new int[]{0, 64, 0}, new int[]{1, 64, 1}).ambiguous());
    }

    @Test public void whatLiesBeyondIsLeftAlone() {
        Path up = build("SSSSS", 0, false).path();
        assertNull(up.motion(-0.2, 64, 0.5, 0.1));
        assertNull(up.motion(5.2, 69, 0.5, 0.1));
        assertNull(up.motion(2.5, 67, 1.6, 0.1));
        assertNull(up.motion(2.5, 70, 0.5, 0.1));
    }

    @Test public void ridesFromEndToEnd() {
        for (String shape : List.of("SSSSS", "FSSSF", "SSFSS", "FFFF", "FFSFFSF")) {
            world.clear();
            Path path = build(shape, 0, false).path();
            ride(path);
            ride(path.reversed());
        }
    }

    /** Applies the motion from the entry edge until it stops, which must be past the far edge at floor height. */
    private static void ride(Path path) {
        int last = path.steps() - 1, from = path.down() ? last : 0, to = path.down() ? 0 : last;
        double x = path.down() ? last + 0.95 : 0.05, z = 0.5;
        double y = path.columnY(from) + (path.shape().charAt(from) == 'F' || path.down() ? 1 : 0.5);
        double[] motion;
        int ticks = 0;
        for (; ticks < 300 && (motion = path.motion(x, y, z, 0.1)) != null; ticks++) {
            x += motion[0];
            y += motion[1];
            z += motion[2];
        }
        String what = path.shape() + (path.down() ? " down" : " up") + " at " + x + ", " + y;
        assertTrue(what, path.down() ? x < 0.01 : x >= last + 0.99);
        assertEquals(what, path.columnY(to) + 1, y, 0.65);
    }
}

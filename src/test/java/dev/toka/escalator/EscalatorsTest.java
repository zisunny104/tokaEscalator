package dev.toka.escalator;

import static org.junit.Assert.assertEquals;

import java.io.File;
import java.nio.file.Files;
import java.util.List;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class EscalatorsTest {
    @Rule public final TemporaryFolder folder = new TemporaryFolder();

    @Test public void readsFilesWrittenBeforeFlatFloorAndKeepsThem() throws Exception {
        File file = folder.newFile("escalators.yml");
        Files.writeString(file.toPath(), """
                old:
                  world: w
                  start: [0, 64, 0]
                  end: [4, 68, 0]
                  speed: 0.0
                wide:
                  world: w
                  start: [10, 68, 5]
                  end: [11, 64, 1]
                  axis: z
                  speed: 3.0
                """);
        Escalators loaded = new Escalators(file);
        Path old = loaded.get("old").path(), wide = loaded.get("wide").path();
        assertEquals("SSSSS", old.shape());
        assertEquals(1, old.rise());
        assertEquals(-1, wide.rise());
        assertEquals(2, wide.width());
        assertEquals(11, wide.x());
        assertEquals(68, wide.columnY(4));
        assertEquals(10, wide.blockX(0, 1));

        assertEquals(List.of("old"), loaded.at("w", 2.5, 67, 0.5));
        assertEquals(List.of(), loaded.at("w", 2.5, 67, 3.5));
        assertEquals(List.of(), loaded.at("other", 2.5, 67, 0.5));

        loaded.put("old", loaded.get("old"));
        Escalators again = new Escalators(file);
        assertEquals(old, again.get("old").path());
        assertEquals(wide, again.get("wide").path());

        var lights = List.of(new Escalators.Light(1, 64, -1, false), new Escalators.Light(5, 69, 0, true));
        again.put("old", again.get("old").withLights(lights));
        Escalators lit = new Escalators(file);
        assertEquals(lights, lit.get("old").lights());
        assertEquals(List.of(), lit.get("wide").lights());
        assertEquals(true, Lights.entrance(lit.get("old"), lights.get(0)));
        assertEquals(false, Lights.entrance(lit.get("old"), lights.get(1)));
        assertEquals(false, Lights.entrance(lit.get("old").withPath(old.reversed()), lights.get(0)));
    }
}

package com.omarchytv.home;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

public class ConfigWriteTest {
    @Rule public TemporaryFolder dir = new TemporaryFolder();

    private static byte[] b(String s) {
        return s.getBytes(StandardCharsets.UTF_8);
    }

    @Test public void writesANewFileAndAChangedOne() throws Exception {
        File f = new File(dir.getRoot(), "omarchytv.json");
        assertTrue(LauncherConfig.writeIfChanged(f, b("{\"a\":1}")));
        assertTrue("same length, other text", LauncherConfig.writeIfChanged(f, b("{\"a\":2}")));
        assertTrue("shorter", LauncherConfig.writeIfChanged(f, b("{}")));
        assertArrayEquals(b("{}"), Files.readAllBytes(f.toPath()));
        assertFalse(new File(dir.getRoot(), "omarchytv.json.tmp").exists());
    }

    @Test public void leavesAnUnchangedFileAlone() throws Exception {
        File f = new File(dir.getRoot(), "omarchytv.json");
        LauncherConfig.writeIfChanged(f, b("{\"a\":1}"));
        assertTrue(f.setLastModified(1_000_000_000_000L));
        assertFalse(LauncherConfig.writeIfChanged(f, b("{\"a\":1}")));
        assertEquals(1_000_000_000_000L, f.lastModified());
    }

    @Test(expected = IOException.class) public void saysSoWhenItCannotWrite() throws Exception {
        LauncherConfig.writeIfChanged(new File(dir.getRoot(), "gone/omarchytv.json"), b("{}"));
    }
}

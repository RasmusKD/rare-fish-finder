package com.rasmus.rarefishfinder.collection;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.rasmus.rarefishfinder.collection.FishCollection.Entry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

class CollectionFileTest {

    @TempDir
    Path directory;

    private static Map<Integer, Entry> oneFish(int packed) {
        Entry entry = new Entry();
        entry.collected = true;
        entry.catches = 3;
        return Map.of(packed, entry);
    }

    @Test
    void whatIsSavedIsReadBack() throws IOException {
        CollectionFile.write(directory, "a", oneFish(42));
        CollectionFile.write(directory, "a", oneFish(43));
        var loaded = CollectionFile.read(directory, "a", "a");
        assertTrue(loaded.saveAllowed());
        assertEquals(java.util.Set.of(43), loaded.entries().keySet());
        assertEquals(3, loaded.entries().get(43).catches);
        try (var files = Files.list(directory)) {
            assertEquals(1, files.count(), "no temporary file is left behind");
        }
    }

    @Test
    void anUnreadableFileIsKept() throws IOException {
        String cut = "{\"42\":{\"collected\":true,\"cat";
        Files.writeString(CollectionFile.path(directory, "a"), cut);
        var loaded = CollectionFile.read(directory, "a", "a");
        CollectionFile.write(directory, "a", loaded.entries());
        try (var files = Files.list(directory)) {
            Path kept = files.filter(f -> f.toString().contains(".corrupt-")).findFirst().orElseThrow();
            assertEquals(cut, Files.readString(kept));
        }
    }

    @Test
    void worldsWithOtherLettersGetTheirOwnFile() {
        assertNotEquals(CollectionFile.uniqueName("\u4e16\u754c\u4e00"), CollectionFile.uniqueName("\u4e16\u754c\u4e8c"));
        assertNotEquals(CollectionFile.uniqueName("My World"), CollectionFile.uniqueName("my_world"));
        assertEquals("my_world", CollectionFile.uniqueName("my_world"));
    }

    @Test
    void theFileOfAnEarlierVersionIsTakenOver() {
        CollectionFile.write(directory, CollectionFile.legacyName("My World"), oneFish(42));
        var loaded = CollectionFile.read(directory, CollectionFile.uniqueName("My World"),
                CollectionFile.legacyName("My World"));
        assertEquals(java.util.Set.of(42), loaded.entries().keySet());
    }
}

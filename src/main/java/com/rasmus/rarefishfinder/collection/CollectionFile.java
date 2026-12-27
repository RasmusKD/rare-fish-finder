package com.rasmus.rarefishfinder.collection;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.rasmus.rarefishfinder.collection.FishCollection.Entry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Reads and writes one collection, without ever replacing a file it could not read. */
final class CollectionFile {

    private static final Logger LOGGER = LoggerFactory.getLogger("rarefishfinder");

    /** What was read, and whether saving over the file is safe. */
    record Loaded(Map<Integer, Entry> entries, boolean saveAllowed) {
    }

    private CollectionFile() {
    }

    /** The name used before two different worlds could be told apart. */
    static String legacyName(String raw) {
        return raw.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]", "_");
    }

    /** The same name, with a hash of the original when characters were lost. */
    static String uniqueName(String raw) {
        String name = legacyName(raw);
        return name.equals(raw) ? name : name + "-"
                + UUID.nameUUIDFromBytes(raw.getBytes(StandardCharsets.UTF_8)).toString().substring(0, 8);
    }

    static Path path(Path directory, String name) {
        return directory.resolve("collection-" + name + ".json");
    }

    static Loaded read(Path directory, String name, String legacyName) {
        Path file = path(directory, name);
        if (!Files.exists(file)) {
            file = path(directory, legacyName);
        }
        Map<Integer, Entry> entries = new HashMap<>();
        if (!Files.exists(file)) {
            return new Loaded(entries, true);
        }
        try {
            JsonObject root = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            for (Map.Entry<String, JsonElement> e : root.entrySet()) {
                JsonObject o = e.getValue().getAsJsonObject();
                Entry entry = new Entry();
                entry.collected = o.has("collected") && o.get("collected").getAsBoolean();
                entry.catches = o.has("catches") ? o.get("catches").getAsInt() : 0;
                entries.put(Integer.parseInt(e.getKey()), entry);
            }
            return new Loaded(entries, true);
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("Could not read fish collection {}", file, e);
            return new Loaded(entries, setAside(file));
        }
    }

    /** Keeps the unreadable file under another name; false when that failed too. */
    private static boolean setAside(Path file) {
        Path copy = file.resolveSibling(file.getFileName() + ".corrupt-" + System.currentTimeMillis());
        try {
            Files.copy(file, copy);
            LOGGER.warn("Kept the unreadable fish collection as {}", copy);
            return true;
        } catch (IOException e) {
            LOGGER.warn("Could not keep a copy of {}, so it is left alone and this session is not saved", file, e);
            return false;
        }
    }

    static void write(Path directory, String name, Map<Integer, Entry> entries) {
        JsonObject root = new JsonObject();
        entries.forEach((packed, entry) -> {
            JsonObject o = new JsonObject();
            o.addProperty("collected", entry.collected);
            o.addProperty("catches", entry.catches);
            root.add(String.valueOf(packed), o);
        });
        Path file = path(directory, name);
        Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
        try {
            Files.createDirectories(directory);
            Files.writeString(temporary, root.toString());
            try {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            LOGGER.warn("Could not save fish collection {}", file, e);
        }
    }
}

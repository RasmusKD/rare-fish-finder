package com.rasmus.rarefishfinder.collection;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.animal.fish.TropicalFish;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;

/**
 * Per-server record of which tropical fish variants have been collected in a
 * bucket. Variants are the unit: two buckets of the same variant are
 * indistinguishable, so the collection is a set, not a count. Catches ARE
 * countable, because they are events.
 */
public final class FishCollection {
    // 12 patterns x 16 base x 16 pattern colors. Black included: it spawns
    // naturally on Java since 1.19.3 (originally excluded by design).
    public static final int TOTAL_VARIANTS = TropicalFish.Pattern.values().length
            * DyeColor.values().length * DyeColor.values().length;

    private static final Map<Integer, Entry> entries = new HashMap<>();
    private static String loadedKey;
    private static Level loadedLevel;
    private static boolean saveAllowed = true;

    // Mirror of the collected variant ids, safe to read every frame from the
    // glow hook without touching key computation or disk.
    private static final Set<Integer> collectedFast = new HashSet<>();

    private FishCollection() {
    }

    public static final class Entry {
        public boolean collected;
        public int catches;
    }

    public static int packedOf(TropicalFish fish) {
        return new TropicalFish.Variant(
                fish.getPattern(), fish.getBaseColor(), fish.getPatternColor()).getPackedId();
    }

    public static void markCollected(int packed) {
        Entry entry = entryFor(packed);
        if (!entry.collected) {
            entry.collected = true;
            collectedFast.add(packed);
            save();
        }
    }

    /**
     * Hand edit from the collection screen: a player who lost a bucket (or
     * marked one by mistake) sets the variant's state directly. The catch
     * count stays, since the catches happened.
     */
    public static void setCollected(int packed, boolean collected) {
        Entry entry = entryFor(packed);
        if (entry.collected != collected) {
            entry.collected = collected;
            if (collected) {
                collectedFast.add(packed);
            } else {
                collectedFast.remove(packed);
            }
            save();
        }
    }

    /** Empties this server's (or world's) collection, catch counts included. */
    public static void reset() {
        ensureLoaded();
        entries.clear();
        collectedFast.clear();
        save();
    }

    /** Records a catch; true when this variant was not collected before. */
    public static boolean addCatch(int packed) {
        Entry entry = entryFor(packed);
        boolean wasNew = !entry.collected;
        entry.collected = true;
        entry.catches++;
        collectedFast.add(packed);
        save();
        return wasNew;
    }

    /** Collected count within one pattern's 16x16 color grid. */
    public static int patternCollected(net.minecraft.world.entity.animal.fish.TropicalFish.Pattern pattern) {
        var colors = net.minecraft.world.item.DyeColor.values();
        int n = 0;
        for (var base : colors) {
            for (var pat : colors) {
                if (isCollected(new net.minecraft.world.entity.animal.fish.TropicalFish.Variant(
                        pattern, base, pat).getPackedId())) {
                    n++;
                }
            }
        }
        return n;
    }

    /** First collected variant of a pattern (the overview's poster fish), or -1. */
    public static int firstCollected(net.minecraft.world.entity.animal.fish.TropicalFish.Pattern pattern) {
        var colors = net.minecraft.world.item.DyeColor.values();
        for (var base : colors) {
            for (var pat : colors) {
                int packed = new net.minecraft.world.entity.animal.fish.TropicalFish.Variant(
                        pattern, base, pat).getPackedId();
                if (isCollected(packed)) {
                    return packed;
                }
            }
        }
        return -1;
    }

    /**
     * Canonical collection number, 1..TOTAL_VARIANTS: patterns in declaration
     * order, then base color, then pattern color. The numbering the toast
     * and the collection screen share.
     */
    public static int numberOf(int packed) {
        var variant = new net.minecraft.world.entity.animal.fish.TropicalFish.Variant(packed);
        int colors = net.minecraft.world.item.DyeColor.values().length;
        return variant.pattern().ordinal() * colors * colors
                + variant.baseColor().getId() * colors
                + variant.patternColor().getId() + 1;
    }

    public static boolean isCollected(int packed) {
        Entry entry = peek(packed);
        return entry != null && entry.collected;
    }

    /**
     * Per-frame-safe collected check for the glow hooks: one reference
     * compare on the current level, then a plain set read. The full key
     * computation only reruns when the level object changes (login, world
     * switch, dimension change).
     */
    public static boolean isCollectedFast(int packed) {
        ensureLoaded();
        return collectedFast.contains(packed);
    }

    public static int catches(int packed) {
        Entry entry = peek(packed);
        return entry == null ? 0 : entry.catches;
    }

    public static int collectedTotal() {
        ensureLoaded();
        return (int) entries.values().stream().filter(e -> e.collected).count();
    }

    public static int collectedCommons() {
        ensureLoaded();
        int count = 0;
        for (TropicalFish.Variant variant : TropicalFish.COMMON_VARIANTS) {
            Entry entry = entries.get(variant.getPackedId());
            if (entry != null && entry.collected) {
                count++;
            }
        }
        return count;
    }

    public static int collectedSolids() {
        ensureLoaded();
        int count = 0;
        for (Map.Entry<Integer, Entry> e : entries.entrySet()) {
            if (!e.getValue().collected) {
                continue;
            }
            TropicalFish.Variant variant = new TropicalFish.Variant(e.getKey());
            if (variant.baseColor() == variant.patternColor()) {
                count++;
            }
        }
        return count;
    }

    public static int totalCatches() {
        ensureLoaded();
        return entries.values().stream().mapToInt(e -> e.catches).sum();
    }

    // ---------------------------------------------------------------- storage

    private static Entry entryFor(int packed) {
        ensureLoaded();
        return entries.computeIfAbsent(packed, k -> new Entry());
    }

    private static Entry peek(int packed) {
        ensureLoaded();
        return entries.get(packed);
    }

    /** Lets go of the world after a disconnect. */
    public static void forgetLevel() {
        loadedLevel = null;
    }

    /**
     * Collections are meaningful per server or world, so each has its own
     * file, and switching swaps the loaded set. The key is only worked out
     * again when the level object changes.
     */
    private static void ensureLoaded() {
        Level level = Minecraft.getInstance().level;
        if (level != null && level == loadedLevel) {
            return;
        }
        loadedLevel = level;
        Key key = currentKey();
        if (key.name().equals(loadedKey)) {
            return;
        }
        entries.clear();
        collectedFast.clear();
        loadedKey = key.name();
        CollectionFile.Loaded loaded = CollectionFile.read(directory(), key.name(), key.legacyName());
        saveAllowed = loaded.saveAllowed();
        entries.putAll(loaded.entries());
        entries.forEach((packed, entry) -> {
            if (entry.collected) {
                collectedFast.add(packed);
            }
        });
    }

    private static void save() {
        if (loadedKey != null && saveAllowed) {
            CollectionFile.write(directory(), loadedKey, entries);
        }
    }

    /** The file's name, and the name earlier versions gave the same place. */
    private record Key(String name, String legacyName) {
        private Key(String name) {
            this(name, name);
        }
    }

    private static Key currentKey() {
        var minecraft = Minecraft.getInstance();
        var server = minecraft.getCurrentServer();
        if (server != null && server.ip != null) {
            String legacy = CollectionFile.legacyName(server.ip);
            if (server.isLan()) {
                // A LAN world gets a new port every time it is opened.
                int port = server.ip.lastIndexOf(':');
                String host = port < 0 ? server.ip : server.ip.substring(0, port);
                return new Key("lan-" + CollectionFile.uniqueName(host.toLowerCase(Locale.ROOT)), legacy);
            }
            return new Key(CollectionFile.uniqueName(server.ip.toLowerCase(Locale.ROOT)), legacy);
        }
        // Singleplayer: key by the world's save folder, so every world gets
        // its own collection instead of all sharing one.
        var integrated = minecraft.getSingleplayerServer();
        if (integrated != null) {
            String folder = integrated.getWorldPath(LevelResource.ROOT)
                    .normalize().getFileName().toString();
            return new Key("sp-" + CollectionFile.uniqueName(folder), "sp-" + CollectionFile.legacyName(folder));
        }
        return new Key("local");
    }

    private static Path directory() {
        return FabricLoader.getInstance().getConfigDir().resolve("rarefishfinder");
    }
}

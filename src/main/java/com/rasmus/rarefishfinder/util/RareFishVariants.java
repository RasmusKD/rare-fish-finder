package com.rasmus.rarefishfinder.util;

import com.rasmus.rarefishfinder.collection.FishCollection;
import net.minecraft.world.entity.animal.fish.TropicalFish;

import java.util.Set;
import java.util.stream.Collectors;

public final class RareFishVariants {

    private static final Set<Integer> COMMON = TropicalFish.COMMON_VARIANTS.stream()
            .map(TropicalFish.Variant::getPackedId).collect(Collectors.toUnmodifiableSet());

    private RareFishVariants() {
    }

    /**
     * A fish is rare when its variant is outside the 22 common variants
     * vanilla spawns most of the time. The one definition shared by the glow,
     * name, render-distance and map hooks, so they cannot disagree.
     */
    public static boolean isRare(TropicalFish fish) {
        return isRare(FishCollection.packedOf(fish));
    }

    public static boolean isRare(int packed) {
        return !COMMON.contains(packed);
    }

    /**
     * Grouping key for sorting buckets: pattern, then base color, then
     * pattern color. Shared by the ClientSort and Mouse Wheelie hooks.
     */
    public static int sortKey(int packed) {
        var variant = new net.minecraft.world.entity.animal.fish.TropicalFish.Variant(packed);
        return (variant.pattern().ordinal() << 8)
                | (variant.baseColor().getId() << 4)
                | variant.patternColor().getId();
    }
}

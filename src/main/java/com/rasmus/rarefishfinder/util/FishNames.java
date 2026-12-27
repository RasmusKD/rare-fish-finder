package com.rasmus.rarefishfinder.util;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.animal.fish.TropicalFish;

/**
 * The spotting label above a rare fish. It exists on the client only: a
 * custom name on the integrated server's fish is saved with the world and
 * keeps that fish from ever despawning.
 */
public final class FishNames {

    private FishNames() {
    }

    public static Component label(TropicalFish fish) {
        String base = fish.getBaseColor().getSerializedName().replace('_', ' ');
        String pattern = fish.getPatternColor().getSerializedName().replace('_', ' ');
        Component colors = fish.getBaseColor() == fish.getPatternColor()
                ? Component.literal("solid " + base).withStyle(ChatFormatting.LIGHT_PURPLE)
                : Component.literal(base + " & " + pattern).withStyle(ChatFormatting.YELLOW);
        return Component.empty()
                .append(Component.literal(fish.getPattern().getSerializedName())
                        .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD))
                .append(Component.literal(" ").withStyle(ChatFormatting.RESET))
                .append(colors);
    }

    /** Removes the label, and never a name a player gave the fish. */
    public static void removeLabel(TropicalFish fish) {
        Component name = fish.getCustomName();
        if (name != null && name.getString().equals(label(fish).getString())) {
            fish.setCustomName(null);
            fish.setCustomNameVisible(false);
        }
    }
}

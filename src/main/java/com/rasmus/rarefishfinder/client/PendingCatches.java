package com.rasmus.rarefishfinder.client;

import com.rasmus.rarefishfinder.collection.FishCollection;
import com.rasmus.rarefishfinder.tooltip.FishTooltipRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.animal.fish.TropicalFish;
import net.minecraft.world.entity.player.Inventory;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

/**
 * Using a water bucket on a fish is only an attempt: the client predicts the
 * pickup and a server that refuses it takes the bucket back. A catch counts
 * once the bucket is still in the inventory after the server has answered.
 */
final class PendingCatches {

    private static final int CONFIRM_TICKS = 20;
    private static final List<Pending> PENDING = new ArrayList<>();

    private record Pending(int packed, int bucketsBefore, int dueTick) {
    }

    private PendingCatches() {
    }

    static void add(LocalPlayer player, TropicalFish fish) {
        int packed = FishCollection.packedOf(fish);
        // A creative inventory keeps one bucket per kind, so there the count
        // may stay the same after a real pickup.
        int before = player.hasInfiniteMaterials() ? 0 : buckets(player, packed);
        var info = player.connection.getPlayerInfo(player.getUUID());
        int latency = info == null ? 0 : Math.min(info.getLatency(), 5000) / 50;
        PENDING.add(new Pending(packed, before, player.tickCount + CONFIRM_TICKS + latency));
    }

    static void tick(Minecraft client, IntConsumer caught) {
        LocalPlayer player = client.player;
        if (player == null) {
            PENDING.clear();
        }
        if (PENDING.isEmpty()) {
            return;
        }
        PENDING.removeIf(pending -> {
            // The tick count starts over with a new player entity.
            if (player.tickCount < pending.dueTick - CONFIRM_TICKS - 100) {
                return true;
            }
            if (player.tickCount < pending.dueTick) {
                return false;
            }
            if (buckets(player, pending.packed) > pending.bucketsBefore) {
                caught.accept(pending.packed);
            }
            return true;
        });
    }

    private static int buckets(LocalPlayer player, int packed) {
        Inventory inventory = player.getInventory();
        int count = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (FishTooltipRenderer.bucketVariant(inventory.getItem(slot)) == packed) {
                count++;
            }
        }
        return count;
    }
}

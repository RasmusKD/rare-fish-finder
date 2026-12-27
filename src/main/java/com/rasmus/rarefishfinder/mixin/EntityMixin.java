package com.rasmus.rarefishfinder.mixin;

import com.rasmus.rarefishfinder.collection.FishCollection;
import com.rasmus.rarefishfinder.config.TropicalFishConfig;
import com.rasmus.rarefishfinder.config.TropicalFishConfig.GlowMode;
import com.rasmus.rarefishfinder.util.FishNames;
import com.rasmus.rarefishfinder.util.RareFishVariants;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.fish.TropicalFish;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public class EntityMixin {

    @Inject(method = "isCurrentlyGlowing", at = @At("HEAD"), cancellable = true)
    private void makeSpecialTropicalFishGlow(CallbackInfoReturnable<Boolean> cir) {
        Entity entity = (Entity) (Object) this;
        // Client only: the server mirrors this method into the synced glowing
        // flag (LivingEntity.updateGlowingStatus), and an answer given there
        // would keep the fish glowing after the mode is switched off.
        if (entity instanceof TropicalFish tropicalFish && entity.level().isClientSide()) {
            TropicalFishConfig config = TropicalFishConfig.get();
            GlowMode mode = config.glowMode;
            if (mode == GlowMode.OFF) {
                return;
            }
            boolean wanted = mode == GlowMode.ALL || RareFishVariants.isRare(tropicalFish);
            if (wanted && config.glowOnlyUncollected
                    && FishCollection.isCollectedFast(FishCollection.packedOf(tropicalFish))) {
                wanted = false;
            }
            cir.setReturnValue(wanted);
        }
    }

    @Inject(method = "getTeamColor", at = @At("HEAD"), cancellable = true)
    private void useConfiguredGlowColor(CallbackInfoReturnable<Integer> cir) {
        Entity entity = (Entity) (Object) this;
        if (entity instanceof TropicalFish tropicalFish) {
            TropicalFishConfig config = TropicalFishConfig.get();
            if (config.glowMode == GlowMode.OFF) {
                return;
            }
            if (config.glowOnlyUncollected
                    && FishCollection.isCollectedFast(FishCollection.packedOf(tropicalFish))) {
                return;
            }

            if (RareFishVariants.isRare(tropicalFish)) {
                cir.setReturnValue(config.glowColor);
            } else if (config.glowMode == GlowMode.ALL) {
                // Commons glow muted gray so the rares keep standing out.
                cir.setReturnValue(0xAAAAAA);
            }
        }
    }

    @Inject(method = "shouldRenderAtSqrDistance", at = @At("HEAD"), cancellable = true)
    private void alwaysRenderRareFish(double distance, CallbackInfoReturnable<Boolean> cir) {
        Entity entity = (Entity) (Object) this;
        if (entity instanceof TropicalFish tropicalFish) {
            TropicalFishConfig config = TropicalFishConfig.get();
            if (config.glowMode == GlowMode.OFF) {
                return;
            }
            if (config.glowOnlyUncollected
                    && FishCollection.isCollectedFast(FishCollection.packedOf(tropicalFish))) {
                return;
            }

            // Extended render distance stays rare-only: rendering every
            // common tropical fish at any distance would be pure overhead.
            if (RareFishVariants.isRare(tropicalFish)) {
                cir.setReturnValue(true);
            }
        }
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void labelRareFish(CallbackInfo ci) {
        if (!((Object) this instanceof TropicalFish fish) || !RareFishVariants.isRare(fish)) {
            return;
        }
        if (fish.level().isClientSide() && TropicalFishConfig.get().namesEnabled) {
            if (!fish.hasCustomName()) {
                fish.setCustomName(FishNames.label(fish));
                fish.setCustomNameVisible(true);
            }
        } else {
            // Names off, or the integrated server's copy of the fish, where
            // earlier versions left labels that were saved with the world.
            FishNames.removeLabel(fish);
        }
    }
}

package com.rasmus.rarefishfinder.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.rasmus.rarefishfinder.client.BucketBadge;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 26.2: the HUD class is Hud. Same badge recording as the legacy mixin,
 * see GuiHotbarLegacyMixin.
 */
@Mixin(targets = "net.minecraft.client.gui.Hud")
public class HudHotbarModernMixin {

    @Inject(method = "extractSlot", at = @At("TAIL"))
    private void recordBucketBadge(CallbackInfo ci, @Local(argsOnly = true, ordinal = 0) int x,
            @Local(argsOnly = true, ordinal = 1) int y, @Local(argsOnly = true) ItemStack stack) {
        BucketBadge.record(stack, x, y);
    }

    @Inject(method = "extractItemHotbar", at = @At("TAIL"))
    private void drawBucketBadges(CallbackInfo ci, @Local(argsOnly = true) GuiGraphicsExtractor extractor) {
        BucketBadge.flush(extractor);
    }
}

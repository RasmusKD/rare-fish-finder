package com.rasmus.rarefishfinder.gui;

import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import org.jspecify.annotations.Nullable;

/** A toast that can play the challenge fanfare; 26.4 changed the sound's type. */
abstract class FanfareToast implements Toast {

    protected abstract boolean hasFanfare();

    @Override
    public final @Nullable Holder<SoundEvent> getSoundEvent() {
        return hasFanfare() ? SoundEvents.UI_TOAST_CHALLENGE_COMPLETE : null;
    }
}

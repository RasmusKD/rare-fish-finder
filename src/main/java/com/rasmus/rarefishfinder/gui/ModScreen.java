package com.rasmus.rarefishfinder.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Hides that 26.4 dropped the mouse and time parameters from the screen drawing methods. */
public abstract class ModScreen extends Screen {

    protected ModScreen(Component title) {
        super(title);
    }

    protected abstract void drawBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY);

    @Override
    public final void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        drawBackground(graphics, mouseX, mouseY);
    }
}

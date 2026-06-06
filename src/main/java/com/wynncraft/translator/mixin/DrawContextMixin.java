package com.wynncraft.translator.mixin;

import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = GuiGraphics.class, priority = 1100)
public class DrawContextMixin {
}

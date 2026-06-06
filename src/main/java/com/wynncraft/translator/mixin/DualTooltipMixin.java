package com.wynncraft.translator.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = AbstractContainerScreen.class, priority = 900)
public abstract class DualTooltipMixin implements com.wynncraft.translator.render.IPinnedSlotHolder {
   @Shadow
   protected Slot hoveredSlot;
   private Slot wt_lastPromptSlot = null;

   @Override
   public void wt_setPinnedPromptSlot(Slot slot) {
      this.wt_lastPromptSlot = slot;
   }

   @Inject(method = "renderTooltip(Lnet/minecraft/client/gui/GuiGraphics;II)V", at = @At("HEAD"))
   private void wt_restoreSlotIfAltHeld(GuiGraphics context, int x, int y, CallbackInfo ci) {
      if (this.hoveredSlot == null && this.wt_lastPromptSlot != null) {
         Window win1 = Minecraft.getInstance().getWindow();
         boolean altHeld = InputConstants.isKeyDown(win1, 342) || InputConstants.isKeyDown(win1, 346);
         if (altHeld) {
            this.hoveredSlot = this.wt_lastPromptSlot;
         }
      }
   }

   @Inject(method = "renderTooltip(Lnet/minecraft/client/gui/GuiGraphics;II)V", at = @At("RETURN"))
   private void wt_clearRestoredSlot(GuiGraphics context, int x, int y, CallbackInfo ci) {
      if (this.hoveredSlot != null && this.hoveredSlot == this.wt_lastPromptSlot) {
         Window win2 = Minecraft.getInstance().getWindow();
         boolean altHeld = InputConstants.isKeyDown(win2, 342) || InputConstants.isKeyDown(win2, 346);
         if (altHeld) {
            this.hoveredSlot = null;
         } else {
            this.wt_lastPromptSlot = null;
         }
      }
   }
}

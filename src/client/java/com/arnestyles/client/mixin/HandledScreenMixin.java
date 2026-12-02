package com.arnestyles.client.mixin;

import com.arnestyles.client.mods.ItemStyle;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.screen.slot.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hervorgehobene Items: farbige Markierung hinter dem Item in jedem Container-Slot. */
@Mixin(HandledScreen.class)
public abstract class HandledScreenMixin {
    @Inject(method = "drawSlot", at = @At("HEAD"))
    private void arnestyles$highlight(DrawContext context, Slot slot, int mouseX, int mouseY, CallbackInfo ci) {
        ItemStyle.drawHighlight(context, slot.getStack(), slot.x, slot.y);
    }
}

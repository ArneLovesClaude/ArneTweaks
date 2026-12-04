package com.arnestyles.client.mixin;

import com.arnestyles.client.config.ConfigManager;
import com.arnestyles.client.mods.ItemStyle;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hervorgehobene Items auch in der Hotbar markieren. */
@Mixin(InGameHud.class)
public abstract class HotbarHighlightMixin {
    @Inject(method = "renderHotbarItem", at = @At("HEAD"))
    private void arnestyles$highlight(DrawContext context, int x, int y, RenderTickCounter tickCounter, PlayerEntity player,
                                      ItemStack stack, int seed, CallbackInfo ci) {
        if (ConfigManager.get().itemHighlightHotbar) {
            ItemStyle.drawHighlight(context, stack, x, y);
        }
    }
}

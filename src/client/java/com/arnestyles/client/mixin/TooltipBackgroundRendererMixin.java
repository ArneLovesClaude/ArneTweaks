package com.arnestyles.client.mixin;

import com.arnestyles.client.config.ArneStylesConfig;
import com.arnestyles.client.config.ConfigManager;
import com.arnestyles.client.mods.ItemStyle;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.tooltip.TooltipBackgroundRenderer;
import net.minecraft.util.Identifier;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Eigene Tooltip-Box: Farben und Deckkraft aus den Einstellungen statt der Vanilla-Textur. */
@Mixin(TooltipBackgroundRenderer.class)
public abstract class TooltipBackgroundRendererMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private static void arnestyles$customBox(DrawContext context, int x, int y, int width, int height, @Nullable Identifier texture,
                                             CallbackInfo ci) {
        ArneStylesConfig config = ConfigManager.get();
        if (config.modEnabled && config.tooltipCustom) {
            ItemStyle.drawBox(context, x, y, width, height);
            ci.cancel();
        }
    }
}

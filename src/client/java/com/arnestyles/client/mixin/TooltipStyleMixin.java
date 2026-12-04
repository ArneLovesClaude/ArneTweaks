package com.arnestyles.client.mixin;

import com.arnestyles.client.config.ArneStylesConfig;
import com.arnestyles.client.config.ConfigManager;
import com.arnestyles.client.gui.ItemEditOverlay;
import com.arnestyles.client.mods.ItemStyle;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.tooltip.OrderedTextTooltipComponent;
import net.minecraft.client.gui.tooltip.TooltipComponent;
import net.minecraft.client.gui.tooltip.TooltipPositioner;
import net.minecraft.util.Identifier;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;

import java.util.List;

/**
 * Tooltips: kleiner zeichnen (um den Mauszeiger herum skaliert, bleibt so im Bild),
 * Rahmenfarbe aus der ersten Zeile merken und unter dem Item-Fenster ausblenden.
 */
@Mixin(DrawContext.class)
public abstract class TooltipStyleMixin {
    @WrapMethod(method = "drawTooltipImmediately")
    private void arnestyles$style(TextRenderer textRenderer, List<TooltipComponent> components, int x, int y,
                                  TooltipPositioner positioner, @Nullable Identifier texture, Operation<Void> original) {
        if (ItemEditOverlay.isOpen()) {
            return;
        }
        ArneStylesConfig config = ConfigManager.get();
        if (!config.modEnabled) {
            original.call(textRenderer, components, x, y, positioner, texture);
            return;
        }
        ItemStyle.frameRgb = -1;
        if (config.tooltipCustom && config.tooltipBorderName && !components.isEmpty()
            && components.get(0) instanceof OrderedTextTooltipComponent first) {
            ItemStyle.frameRgb = ItemStyle.firstColor(((OrderedTextTooltipComponentAccessor) first).arnestyles$getText());
        }
        float scale = config.tooltipScale;
        if (scale >= 0.999f) {
            original.call(textRenderer, components, x, y, positioner, texture);
            return;
        }
        // Um den Mauszeiger skalieren: Die Box rueckt zum Zeiger hin und bleibt damit im Bild
        var matrices = ((DrawContext) (Object) this).getMatrices();
        matrices.pushMatrix();
        matrices.translate(x, y);
        matrices.scale(scale, scale);
        matrices.translate(-x, -y);
        original.call(textRenderer, components, x, y, positioner, texture);
        matrices.popMatrix();
    }
}

package com.arnestyles.client.gui;

import com.arnestyles.client.config.ArneStylesConfig;
import com.arnestyles.client.config.ConfigManager;
import com.arnestyles.client.config.StyleCategory;
import com.arnestyles.client.essentials.Essential;
import com.arnestyles.client.essentials.EssentialSlider;
import com.arnestyles.client.style.PreviewTextures;
import com.arnestyles.client.style.StyleDefinition;
import com.arnestyles.client.style.StyleRegistry;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.jspecify.annotations.Nullable;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Styles-Menue, Essentials-Seite: Liste der Essentials mit Schaltern.
 * Teil von {@link StylesScreen}; aufgeteilt, damit die Datei uebersichtlich bleibt.
 */
abstract class StylesEssentialsPage extends StylesPreviews {
    /** Eine Zeile in der Essentials-Liste: eingebaut oder eigener Ordner aus styles/essentials. */
    record EssentialRow(Text name, Text description, String key, boolean needsReload,
                                String iconCacheKey, @Nullable Path iconRoot, @Nullable String iconAsset, @Nullable Path iconImage) {
    }

    // ---- Essentials ----

    List<EssentialRow> essentialRows() {
        List<EssentialRow> rows = new ArrayList<>();
        for (Essential essential : Essential.values()) {
            boolean pack = essential.kind() == Essential.Kind.PACK;
            Path root = pack ? StyleRegistry.essentialRoot(essential).orElse(null) : null;
            rows.add(new EssentialRow(Text.translatable(essential.nameKey()), Text.translatable(essential.descriptionKey()),
                essential.id(), pack, "essential/" + essential.id(), root, essential.icon(), null));
        }
        for (StyleDefinition custom : StyleRegistry.getStyles(StyleCategory.ESSENTIALS)) {
            if (!custom.isVanilla()) {
                rows.add(new EssentialRow(custom.name(), Text.translatable("arnestyles.gui.custom_essential", custom.id()),
                    StyleRegistry.customEssentialKey(custom), true, "", null, null, custom.previewImage()));
            }
        }
        return rows;
    }

    int essentialRowsVisible() {
        return Math.max(1, (cardsBottom - cardsTop + 2) / ESSENTIAL_ROW_H);
    }

    void drawEssentials(DrawContext context, int mouseX, int mouseY) {
        ArneStylesConfig config = ConfigManager.get();
        boolean active = config.isEnabled(StyleCategory.ESSENTIALS) && config.modEnabled;
        EssentialSlider[] sliders = EssentialSlider.values();
        List<EssentialRow> rows = essentialRows();
        int total = sliders.length + rows.size();
        int w = paneRight - paneX;

        Text hoveredDescription = null;
        int first = cardScroll;
        int last = Math.min(total, first + essentialRowsVisible());
        for (int i = first; i < last; i++) {
            int x = paneX;
            int y = cardsTop + (i - first) * ESSENTIAL_ROW_H;
            int y2 = y + ESSENTIAL_ROW_H - 2;
            boolean hovered = inside(mouseX, mouseY, x, y, x + w, y2);
            round(context, x, y, x + w, y2, hovered ? C_CARD_HOVER : C_CARD);

            if (i < sliders.length) {
                EssentialSlider slider = sliders[i];
                if (drawSliderRow(context, slider, x, y, w, active, mouseX, mouseY, null)) {
                    hoveredDescription = Text.translatable(slider.descriptionKey());
                }
            } else {
                EssentialRow row = rows.get(i - sliders.length);
                boolean on = config.isEssentialOn(row.key());
                if (hovered) {
                    hoveredDescription = row.description();
                }
                drawEssentialIcon(context, row, x + 5, y + 1);
                String name = this.textRenderer.trimToWidth(row.name().getString(), w - 26 - 34);
                text(context, name, x + 26, y + 5, C_TEXT);
                drawSwitch(context, x + w - 28, y + 3, on, on && !active);
                hits.add(new Hit(x, y, x + w, y2, () -> toggleEssential(row.key(), row.needsReload())));
            }
        }

        if (config.modEnabled) {
            Text info;
            int infoColor = C_MUTED;
            if (hoveredDescription != null) {
                info = hoveredDescription;
                infoColor = C_TEXT;
            } else if (dirty) {
                info = Text.translatable("arnestyles.gui.pending");
                infoColor = C_WARN;
            } else {
                info = Text.translatable("arnestyles.gui.essentials_info");
            }
            String infoText = this.textRenderer.trimToWidth(info.getString(), paneRight - paneX);
            text(context, infoText, paneX, top + HEADER_H + 26, infoColor);
        }
        drawScrollMarkers(context);
    }

    private void drawEssentialIcon(DrawContext context, EssentialRow row, int x, int y) {
        PreviewTextures.Entry entry;
        if (row.iconImage() != null) {
            entry = PreviewTextures.forFile(row.iconImage());
        } else if (row.iconAsset() != null) {
            entry = PreviewTextures.forRoot(row.iconCacheKey(), row.iconRoot(), row.iconAsset());
        } else {
            entry = null;
        }
        if (entry == null) {
            round(context, x, y, x + 16, y + 16, C_FIELD);
            return;
        }
        drawTile(context, entry, x, y, 16, 0xFFFFFFFF);
    }

    StylesEssentialsPage(@Nullable Screen parent) {
        super(parent);
    }
}

package com.arnestyles.client.gui;

import com.arnestyles.client.config.ArneStylesConfig;
import com.arnestyles.client.config.ConfigManager;
import com.arnestyles.client.config.PresetManager;
import com.arnestyles.client.config.StyleCategory;
import com.arnestyles.client.essentials.EssentialSlider;
import com.arnestyles.client.style.CloudStyles;
import com.arnestyles.client.style.PackImporter;
import com.arnestyles.client.style.StyleDefinition;
import com.arnestyles.client.style.StyleRegistry;
import com.arnestyles.client.style.TintSlider;
import com.arnestyles.client.style.TintedTextures;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import org.jspecify.annotations.Nullable;
import java.util.List;

/**
 * Styles-Menue, Kategorie-Seite: Style-Karten einer Kategorie mit Auswahl, Farb-Zeilen
 * und den Vorschau-Hilfen pro Kategorie.
 * Teil von {@link StylesScreen}; aufgeteilt, damit die Datei uebersichtlich bleibt.
 */
abstract class StylesCategoryPage extends StylesInspector {
    void toggleMod() {
        ArneStylesConfig config = ConfigManager.get();
        config.modEnabled = !config.modEnabled;
        ConfigManager.save();
        markDirty();
    }

    @Override
    void toggleCurrent() {
        ArneStylesConfig config = ConfigManager.get();
        config.setEnabled(current, !config.isEnabled(current));
        ConfigManager.save();
        markDirty();
    }

    @Override
    void chooseStyle(StyleDefinition style) {
        ArneStylesConfig config = ConfigManager.get();
        if (style.id().equals(StyleRegistry.getSelected(current).id())) {
            return;
        }
        config.setSelectedStyle(current, style.id());
        // Grosse Styles (Himmel) werden erst beim Auswaehlen geladen.
        CloudStyles.requestStyle(style);
        if (!style.isVanilla()) {
            // Wer einen eigenen Style anklickt, will ihn auch sehen.
            config.setEnabled(current, true);
        }
        ConfigManager.save();
        markDirty();
    }

    void moveStyle(int delta) {
        if (current == StyleCategory.ESSENTIALS) {
            return;
        }
        List<StyleDefinition> styles = StyleRegistry.getStyles(current);
        int index = styles.indexOf(StyleRegistry.getSelected(current));
        int next = Math.max(0, Math.min(styles.size() - 1, index + delta));
        chooseStyle(styles.get(next));
        computeLayout();
        int row = next / columns;
        if (row < cardScroll) {
            cardScroll = row;
        } else if (row >= cardScroll + cardRows) {
            cardScroll = row - cardRows + 1;
        }
    }

    @Override
    void toggleEssential(String key, boolean needsReload) {
        ArneStylesConfig config = ConfigManager.get();
        boolean on = !config.isEssentialOn(key);
        config.setEssentialOn(key, on);
        if (on && !config.isEnabled(StyleCategory.ESSENTIALS)) {
            config.setEnabled(StyleCategory.ESSENTIALS, true);
            // Andere Essentials mit eigenen Dateien werden dadurch ebenfalls aktiv.
            markDirty();
        }
        if (needsReload) {
            markDirty();
        }
        ConfigManager.save();
    }

    void adjustFireDepth(float step) {
        ArneStylesConfig config = ConfigManager.get();
        float next = Math.round((config.lowFireOffset + step) * 100f) / 100f;
        config.lowFireOffset = Math.max(0.0f, Math.min(0.5f, next));
        ConfigManager.save();
    }

    int maxCardScroll() {
        if (presetsOpen) {
            return Math.max(0, keybindPage ? com.arnestyles.client.config.KeybindSets.list().size() : PresetManager.list().size() - 1);
        }
        if (modsOpen) {
            return Math.max(0, modLineCount - 1);
        }
        if (shadersOpen) {
            return Math.max(0, shaderRows().size() - 1);
        }
        if (themesOpen) {
            return Math.max(0, themeRowCount() - 1);
        }
        if (importOpen) {
            return Math.max(0, PackImporter.packs().size() - 1);
        }
        if (customizing()) {
            return Math.max(0, customizeTotalRows - customizeVisibleRows);
        }
        if (current == StyleCategory.ESSENTIALS) {
            return Math.max(0, EssentialSlider.values().length + essentialRows().size() - essentialRowsVisible());
        }
        if (current == StyleCategory.PERFORMANCE_SETTINGS) {
            return Math.max(0, PERFORMANCE_LINES - performanceLinesVisible());
        }
        int total = StyleRegistry.getStyles(current).size();
        int rows = (total + columns - 1) / columns;
        return Math.max(0, rows - cardRows);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    void drawDetails(DrawContext context, int mouseX, int mouseY) {
        if (presetsOpen) {
            drawPresets(context, mouseX, mouseY);
            return;
        }
        if (modsOpen) {
            drawMods(context, mouseX, mouseY);
            return;
        }
        if (shadersOpen) {
            drawShaders(context, mouseX, mouseY);
            return;
        }
        if (themesOpen) {
            drawThemes(context, mouseX, mouseY);
            return;
        }
        if (importOpen) {
            drawImport(context, mouseX, mouseY);
            return;
        }
        if (customizing()) {
            drawCustomize(context, mouseX, mouseY);
            return;
        }
        ArneStylesConfig config = ConfigManager.get();
        List<StyleDefinition> styles = StyleRegistry.getStyles(current);
        StyleDefinition selected = StyleRegistry.getSelected(current);
        boolean enabled = config.isEnabled(current);
        int headY = top + HEADER_H + 7;

        drawBigText(context, categoryName(current), paneX, headY, 1.3f, C_TEXT);
        if (current == StyleCategory.PERFORMANCE_SETTINGS) {
            drawPerformanceSettings(context, mouseX, mouseY);
            return;
        }

        // Schalter "Aktiv" rechts neben der Ueberschrift
        Text activeLabel = Text.translatable("arnestyles.gui.active");
        int ax2 = paneRight;
        int ax1 = ax2 - this.textRenderer.getWidth(activeLabel) - 34;
        boolean activeHover = inside(mouseX, mouseY, ax1, headY - 2, ax2, headY + 12);
        roundBordered(context, ax1, headY - 2, ax2, headY + 12, activeHover ? C_ACCENT : C_EDGE, activeHover ? C_CARD_HOVER : C_CARD);
        text(context, activeLabel, ax1 + 6, headY + 1, C_TEXT);
        drawSwitch(context, ax2 - 26, headY, enabled, !config.modEnabled);
        hits.add(new Hit(ax1, headY - 2, ax2, headY + 12, this::toggleCurrent));

        if (!config.modEnabled) {
            text(context, Text.translatable("arnestyles.gui.mod_disabled"), paneX, top + HEADER_H + 26, C_DANGER);
        }

        if (current == StyleCategory.ESSENTIALS) {
            drawEssentials(context, mouseX, mouseY);
            return;
        }

        if (config.modEnabled) {
            Text info;
            int infoColor = C_MUTED;
            Text cloud = CloudStyles.status(current);
            if (cloud != null) {
                info = cloud;
                infoColor = C_WARN;
            } else if (shownTintHover != null && TintedTextures.supports(current)) {
                info = shownTintHover;
            } else if (dirty) {
                info = Text.translatable("arnestyles.gui.pending");
                infoColor = C_WARN;
            } else if (current == StyleCategory.PERFORMANCE) {
                info = Text.translatable("arnestyles.gui.performance_hint");
            } else if (current == StyleCategory.SKY) {
                info = Text.translatable("arnestyles.gui.sky_hint");
            } else {
                info = Text.translatable("arnestyles.gui.folder_info",
                    styles.stream().filter(StyleDefinition::builtIn).count(),
                    styles.stream().filter(st -> !st.isVanilla() && !st.builtIn()).count(),
                    current.folderName());
            }
            String infoText = this.textRenderer.trimToWidth(info.getString(), paneRight - paneX);
            text(context, infoText, paneX, top + HEADER_H + 26, infoColor);
        }

        if (current == StyleCategory.SOUNDS) {
            // Lautstaerke aller Sounds aus eingebauten Packs
            drawSliderRow(context, EssentialSlider.PACK_SOUND_VOLUME, paneX, top + HEADER_H + 42, paneRight - paneX,
                config.modEnabled, mouseX, mouseY, null);
        }
        if (TintedTextures.supports(current)) {
            drawTintRows(context, mouseX, mouseY, config.modEnabled);
        }

        int first = cardScroll * columns;
        int last = Math.min(styles.size(), first + cardRows * columns);
        for (int i = first; i < last; i++) {
            int slot = i - first;
            int cx = paneX + (slot % columns) * (cardW + CARD_GAP);
            int cy = cardsTop + (slot / columns) * (CARD_H + CARD_GAP);
            StyleDefinition style = styles.get(i);
            drawCard(context, style, cx, cy, style.id().equals(selected.id()), enabled && config.modEnabled, mouseX, mouseY);
        }

        if (styles.size() == 1 && columns > 1) {
            int textX = paneX + cardW + CARD_GAP + 6;
            int textY = cardsTop + 6;
            for (OrderedText line : this.textRenderer.wrapLines(Text.translatable("arnestyles.gui.empty", current.folderName()), paneRight - textX)) {
                text(context, line, textX, textY, C_MUTED);
                textY += 10;
            }
        }

        drawScrollMarkers(context);
    }

    @Override
    void drawScrollMarkers(DrawContext context) {
        int max = maxCardScroll();
        if (max <= 0) {
            return;
        }
        // Schmale Bildlaufleiste rechts
        int trackX = right - 5;
        int trackTop = cardsTop;
        int trackBottom = cardsBottom;
        context.fill(trackX, trackTop, trackX + 2, trackBottom, C_EDGE);
        int thumbH = Math.max(12, (trackBottom - trackTop) / (max + 1));
        int thumbY = trackTop + Math.round((trackBottom - trackTop - thumbH) * (cardScroll / (float) max));
        context.fill(trackX, thumbY, trackX + 2, thumbY + thumbH, C_ACCENT);
    }

    private void drawCard(DrawContext context, StyleDefinition style, int x, int y, boolean selected, boolean active, int mouseX, int mouseY) {
        boolean hovered = inside(mouseX, mouseY, x, y, x + cardW, y + CARD_H);
        if (hovered) {
            hoveredStyle = style;
        }
        int border = selected ? C_ACCENT2 : (hovered ? C_EDGE_HOVER : C_EDGE);
        int fill = selected ? GuiTheme.mix(hovered ? C_CARD_HOVER : C_CARD, C_ACCENT2, 0.10f) : hovered ? C_CARD_HOVER : C_CARD;
        roundBordered(context, x, y, x + cardW, y + CARD_H, border, fill);
        if (selected) {
            round(context, x + 1, y + 1, x + cardW - 1, y + 3, C_ACCENT2);
        }

        int px = x + (cardW - PREVIEW) / 2;
        int py = y + 5;
        round(context, px, py, px + PREVIEW, py + PREVIEW, C_FIELD);
        drawPreview(context, style, px, py, PREVIEW);

        String name = this.textRenderer.trimToWidth(style.name().getString(), cardW - 8);
        text(context, name, x + 4, py + PREVIEW + 4, hovered || selected ? C_TEXT : C_TEXT_SOFT);
        if (selected && !active) {
            text(context, Text.translatable("arnestyles.gui.inactive"), x + 4, py + PREVIEW + 14, C_WARN);
        } else {
            String origin = originOf(style);
            text(context, Text.translatable("arnestyles.origin." + origin), x + 4, py + PREVIEW + 14, originColor(origin));
        }
        if (selected && active) {
            // Gruener Haken oben rechts in der Vorschau
            int cx2 = px + PREVIEW - 1;
            round(context, cx2 - 11, py + 1, cx2, py + 12, C_OK);
            text(context, "\u2714", cx2 - 9, py + 3, 0xFF0B1A10);
        }
        hits.add(new Hit(x, y, x + cardW, y + CARD_H, () -> chooseStyle(style)));
    }

    // ---- Eigene Farbe (Stone, Deepslate, Gras, Feuer) ----

    /**
     * Zwei Zeilen ueber den Karten: Schalter "Eigene Farbe" mit Farbfeld und Farbspektrum (Farbton),
     * darunter Saettigung und Helligkeit. Alle Karten zeigen die Farbe sofort (Live-Vorschau).
     */
    private void drawTintRows(DrawContext context, int mouseX, int mouseY, boolean modEnabled) {
        ArneStylesConfig.CategoryTint tint = TintedTextures.get(current);
        int w = paneRight - paneX;
        int half = (w - 4) / 2;
        int y = top + HEADER_H + 42;
        int y2 = y + ESSENTIAL_ROW_H - 2;
        boolean active = modEnabled && tint.on;

        // Schalter mit Farbfeld
        boolean over = inside(mouseX, mouseY, paneX, y, paneX + half, y2);
        round(context, paneX, y, paneX + half, y2, over ? C_CARD_HOVER : C_CARD);
        text(context, Text.translatable("arnestyles.tint.on"), paneX + 8, y + 5, C_TEXT);
        int swatchX = paneX + half - 46;
        round(context, swatchX - 1, y + 2, swatchX + 13, y2 - 2, C_EDGE);
        round(context, swatchX, y + 3, swatchX + 12, y2 - 3, 0xFF000000 | TintedTextures.color(tint));
        drawSwitch(context, paneX + half - 28, y + 3, tint.on, tint.on && !modEnabled);
        hits.add(new Hit(paneX, y, paneX + half, y2, () -> {
            tint.on = !tint.on;
            ConfigManager.save();
            markDirty();
        }));
        if (over) {
            tintHover = Text.translatable(current == StyleCategory.STONE || current == StyleCategory.DEEPSLATE
                ? "arnestyles.tint.on.desc_stone" : "arnestyles.tint.on.desc");
        }

        drawTintSlider(context, new TintSlider(current, TintSlider.Part.HUE), paneX + half + 4, y, w - half - 4, active, mouseX, mouseY);
        int y3 = y + ESSENTIAL_ROW_H + 2;
        drawTintSlider(context, new TintSlider(current, TintSlider.Part.SATURATION), paneX, y3, half, active, mouseX, mouseY);
        drawTintSlider(context, new TintSlider(current, TintSlider.Part.BRIGHTNESS), paneX + half + 4, y3, w - half - 4, active, mouseX, mouseY);

        if (current == StyleCategory.ORES) {
            // Erze: nur die Flecken faerben, und Stein-Hintergrund an die Stone-/Deepslate-Farbe anpassen
            int y4 = y3 + ESSENTIAL_ROW_H + 2;
            drawTintSwitch(context, paneX, y4, half, Text.translatable("arnestyles.tint.ore_spots"), tint.oreSpots,
                "arnestyles.tint.ore_spots.desc", mouseX, mouseY, () -> tint.oreSpots = !tint.oreSpots);
            ArneStylesConfig config = ConfigManager.get();
            drawTintSwitch(context, paneX + half + 4, y4, w - half - 4, Text.translatable("arnestyles.tint.ore_follow"), config.oresFollowStone,
                "arnestyles.tint.ore_follow.desc", mouseX, mouseY, () -> config.oresFollowStone = !config.oresFollowStone);
        }
    }

    /** Zeile mit Namen und Schalter im Farb-Bereich. */
    @Override
    void drawTintSwitch(DrawContext context, int x, int y, int w, Text label, boolean on, String descKey, int mouseX, int mouseY,
                                Runnable toggle) {
        int y2 = y + ESSENTIAL_ROW_H - 2;
        boolean over = inside(mouseX, mouseY, x, y, x + w, y2);
        round(context, x, y, x + w, y2, over ? C_CARD_HOVER : C_CARD);
        text(context, this.textRenderer.trimToWidth(label.getString(), w - 40), x + 8, y + 5, C_TEXT);
        drawSwitch(context, x + w - 28, y + 3, on, false);
        hits.add(new Hit(x, y, x + w, y2, () -> {
            toggle.run();
            ConfigManager.save();
            markDirty();
        }));
        if (over) {
            tintHover = Text.translatable(descKey);
        }
    }

    /**
     * Kompakte Regler-Zeile fuer den Farb-Bereich: der Balken beginnt direkt hinter dem Namen und nutzt den ganzen
     * freien Platz. Beim Farbton ist der Balken ein Farbspektrum, bei Saettigung und Helligkeit ein Verlauf in der Farbe.
     */
    @Override
    void drawTintSlider(DrawContext context, TintSlider slider, int x, int y, int w, boolean active, int mouseX, int mouseY) {
        int y2 = y + ESSENTIAL_ROW_H - 2;
        boolean hovered = inside(mouseX, mouseY, x, y, x + w, y2);
        round(context, x, y, x + w, y2, hovered ? C_CARD_HOVER : C_CARD);
        Text name = Text.translatable(slider.nameKey());
        int barX1 = x + 8 + this.textRenderer.getWidth(name) + 8;
        int barX2 = x + w - this.textRenderer.getWidth("360°") - 12;
        text(context, name, x + 8, y + 5, C_TEXT);
        ArneStylesConfig.CategoryTint tint = slider.current();
        int barY1 = y + 5;
        int barY2 = y2 - 5;
        int steps = Math.max(1, barX2 - barX1);
        float shade = active ? 1.0f : 0.55f;
        for (int i = 0; i < steps; i++) {
            float t = (float) i / steps;
            int rgb = switch (slider.part()) {
                case HUE -> net.minecraft.util.math.MathHelper.hsvToRgb(t, Math.max(0.35f, tint.saturation), shade);
                case SATURATION -> net.minecraft.util.math.MathHelper.hsvToRgb(tint.hue, t, shade);
                case BRIGHTNESS -> net.minecraft.util.math.MathHelper.hsvToRgb(tint.hue, tint.saturation, (0.15f + 0.85f * t) * shade);
            };
            context.fill(barX1 + i, barY1, barX1 + i + 1, barY2, 0xFF000000 | rgb);
        }
        int knob = barX1 + Math.round(steps * slider.fraction());
        round(context, knob - 2, y + 2, knob + 2, y2 - 2, C_TEXT);
        String value = slider.display();
        text(context, value, x + w - this.textRenderer.getWidth(value) - 6, y + 5, active ? C_TEXT : C_MUTED);
        sliderHits.add(new SliderHit(barX1 - 4, y, barX2 + 4, y2, barX1, barX2, slider));
        if (hovered) {
            tintHover = Text.translatable(slider.descriptionKey());
        }
    }

    StylesCategoryPage(@Nullable Screen parent) {
        super(parent);
    }
}

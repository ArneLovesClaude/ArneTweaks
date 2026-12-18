package com.arnestyles.client.gui;

import com.arnestyles.client.essentials.SettingSlider;
import com.arnestyles.client.mods.PerformanceSettings;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.jspecify.annotations.Nullable;
import java.util.List;

/**
 * Styles-Menue, FPS-Seite: Profile, Regler und Schalter der Performance-Einstellungen.
 * Teil von {@link StylesScreen}; aufgeteilt, damit die Datei uebersichtlich bleibt.
 */
abstract class StylesPerformancePage extends StylesEssentialsPage {
    /** Erklaerung der Farb-Zeile unter der Maus (wird oben in der Info-Zeile gezeigt). */
    @Nullable Text tintHover;
    @Nullable Text shownTintHover;

    // ---- Performance-Reiter: FPS-Einstellungen ----

    int performanceLinesVisible() {
        return Math.max(1, (cardsBottom - (top + HEADER_H + 42)) / (ESSENTIAL_ROW_H + 2));
    }

    /**
     * Seite "FPS-Einstellungen": oben die Profile, dann die Regler und die Schalter, je zwei pro Zeile.
     * Alles aendert die echten Minecraft-Optionen und wirkt sofort. Mit dem Mausrad scrollbar.
     */
    void drawPerformanceSettings(DrawContext context, int mouseX, int mouseY) {
        int w = paneRight - paneX;
        int half = (w - 4) / 2;
        int y0 = top + HEADER_H + 42;
        int lineH = ESSENTIAL_ROW_H + 2;
        int visible = performanceLinesVisible();
        cardScroll = Math.max(0, Math.min(cardScroll, Math.max(0, PERFORMANCE_LINES - visible)));

        Text info = shownTintHover != null ? shownTintHover : Text.translatable("arnestyles.gui.performance_settings_hint");
        text(context, this.textRenderer.trimToWidth(info.getString(), w), paneX, top + HEADER_H + 26, C_MUTED);

        int line = 0;
        // Profile: drei Knoepfe nebeneinander
        if (line >= cardScroll && line < cardScroll + visible) {
            int y = y0 + (line - cardScroll) * lineH;
            int y2 = y + ESSENTIAL_ROW_H - 2;
            PerformanceSettings.Profile[] profiles = PerformanceSettings.Profile.values();
            int bw = (w - 4 * (profiles.length - 1)) / profiles.length;
            for (int i = 0; i < profiles.length; i++) {
                PerformanceSettings.Profile profile = profiles[i];
                int x1 = paneX + i * (bw + 4);
                int x2 = i == profiles.length - 1 ? paneRight : x1 + bw;
                boolean over = inside(mouseX, mouseY, x1, y, x2, y2);
                boolean activeProfile = profile.isActive();
                if (activeProfile) {
                    roundBordered(context, x1, y, x2, y2, C_OK, C_CARD);
                } else {
                    roundBordered(context, x1, y, x2, y2, C_ACCENT, over ? C_ACCENT : C_ACCENT_SOFT);
                }
                String label = this.textRenderer.trimToWidth(Text.translatable(profile.nameKey()).getString(), x2 - x1 - 6);
                text(context, label, x1 + (x2 - x1 - this.textRenderer.getWidth(label)) / 2, y + 5, activeProfile ? C_OK : C_TEXT);
                hits.add(new Hit(x1, y, x2, y2, profile::apply));
                if (over) {
                    tintHover = Text.translatable(profile.descriptionKey());
                }
            }
        }
        line++;

        // Regler, je zwei pro Zeile
        List<SettingSlider> sliders = PerformanceSettings.sliders();
        for (int i = 0; i < sliders.size(); i += 2, line++) {
            if (line < cardScroll || line >= cardScroll + visible) {
                continue;
            }
            int y = y0 + (line - cardScroll) * lineH;
            for (int j = 0; j < 2 && i + j < sliders.size(); j++) {
                SettingSlider slider = sliders.get(i + j);
                int x = j == 0 ? paneX : paneX + half + 4;
                int sw = j == 0 ? half : w - half - 4;
                if (drawSliderRow(context, slider, x, y, sw, true, mouseX, mouseY, null)) {
                    tintHover = Text.translatable(slider.descriptionKey());
                }
            }
        }

        // Schalter, je zwei pro Zeile
        PerformanceSettings.Toggle[] toggles = PerformanceSettings.Toggle.values();
        for (int i = 0; i < toggles.length; i += 2, line++) {
            if (line < cardScroll || line >= cardScroll + visible) {
                continue;
            }
            int y = y0 + (line - cardScroll) * lineH;
            for (int j = 0; j < 2 && i + j < toggles.length; j++) {
                PerformanceSettings.Toggle toggle = toggles[i + j];
                int x = j == 0 ? paneX : paneX + half + 4;
                int rowW = j == 0 ? half : w - half - 4;
                int y2 = y + ESSENTIAL_ROW_H - 2;
                boolean over = inside(mouseX, mouseY, x, y, x + rowW, y2);
                round(context, x, y, x + rowW, y2, over ? C_CARD_HOVER : C_CARD);
                text(context, this.textRenderer.trimToWidth(Text.translatable(toggle.nameKey()).getString(), rowW - 40), x + 8, y + 5, C_TEXT);
                drawSwitch(context, x + rowW - 28, y + 3, toggle.isOn(), false);
                hits.add(new Hit(x, y, x + rowW, y2, toggle::toggle));
                if (over) {
                    tintHover = Text.translatable(toggle.descriptionKey());
                }
            }
        }
        drawScrollMarkers(context);
    }

    StylesPerformancePage(@Nullable Screen parent) {
        super(parent);
    }
}

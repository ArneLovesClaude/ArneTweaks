package com.arnestyles.client.gui;

import com.arnestyles.client.config.ConfigManager;
import com.arnestyles.client.config.StyleCategory;
import com.arnestyles.client.mods.ModSetting;
import com.arnestyles.client.style.StyleDefinition;
import com.arnestyles.client.style.StyleRegistry;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import org.jspecify.annotations.Nullable;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/**
 * Styles-Menue, Inspector: rechte Spalte mit Live-Vorschau des Styles bzw. Mods und Vorlagen.
 * Teil von {@link StylesScreen}; aufgeteilt, damit die Datei uebersichtlich bleibt.
 */
abstract class StylesInspector extends StylesPresetsPage {
    /** Reiter im Inspector: Live-Vorschau oder Vorlagen. */
    private boolean inspectorThemes;
    /** Was der Inspector zeigt: Karte unter der Maus bzw. zuletzt gezeigter Mod. */
    @Nullable StyleDefinition hoveredStyle;
    /** Herkunft eigener Styles (aus style.json), damit nicht jedes Bild neu gelesen wird. */
    private final Map<String, String> originCache = new HashMap<>();
    private static final net.minecraft.item.ItemStack TOTEM_STACK = new net.minecraft.item.ItemStack(net.minecraft.item.Items.TOTEM_OF_UNDYING);
    private static final net.minecraft.util.math.random.Random PREVIEW_RANDOM = net.minecraft.util.math.random.Random.create();

    // ---- Inspector: rechte Spalte mit Live-Vorschau ----

    String originOf(StyleDefinition style) {
        if (style.isVanilla()) {
            return "vanilla";
        }
        if (style.builtIn()) {
            return "style";
        }
        return originCache.computeIfAbsent(style.category().name() + "/" + style.id(), k -> {
            Path json = style.root() == null ? null : style.root().resolve("style.json");
            if (json == null || !Files.isRegularFile(json)) {
                return "custom";
            }
            try {
                String content = Files.readString(json);
                return content.contains("\"drawn\": true") || content.contains("\"drawn\":true") ? "drawn"
                    : content.contains("\"imported\": true") || content.contains("\"imported\":true") ? "pack" : "custom";
            } catch (java.io.IOException e) {
                return "custom";
            }
        });
    }

    static int originColor(String origin) {
        return switch (origin) {
            case "vanilla" -> 0xFF929BAD;
            case "style" -> 0xFFE8B44C;
            case "pack" -> 0xFF35D6E8;
            case "drawn" -> 0xFFFF9F43;
            default -> 0xFFF472B6;
        };
    }

    void drawInspector(DrawContext context, int mouseX, int mouseY) {
        int x1 = inspectorX;
        int x2 = right;
        int y1 = top + HEADER_H + 1;
        int y2 = bottom - FOOTER_H;
        context.fill(x1, y1, x2, y2, C_SIDEBAR);
        context.fill(x1, y1, x1 + 1, y2, C_EDGE);

        // Reiter: INSPECTOR | VORLAGEN
        int tx = x1 + 8;
        int ty = y1 + 6;
        Text[] tabs = {Text.translatable("arnestyles.inspector.tab"), Text.translatable("arnestyles.inspector.themes")};
        for (int i = 0; i < 2; i++) {
            boolean active = (i == 1) == inspectorThemes;
            int tw = this.textRenderer.getWidth(tabs[i]);
            boolean over = inside(mouseX, mouseY, tx - 2, ty - 2, tx + tw + 2, ty + 11);
            text(context, tabs[i], tx, ty, active ? C_TEXT : over ? C_TEXT_SOFT : C_MUTED);
            if (active) {
                context.fill(tx, ty + 10, tx + tw, ty + 12, C_ACCENT);
            }
            final boolean themes = i == 1;
            hits.add(new Hit(tx - 2, ty - 2, tx + tw + 2, ty + 11, () -> inspectorThemes = themes));
            tx += tw + 12;
        }
        context.fill(x1 + 1, ty + 14, x2, ty + 15, C_EDGE);
        int cy = ty + 20;
        int w = x2 - x1;
        if (inspectorThemes) {
            drawInspectorTemplates(context, x1, cy, w, y2, mouseX, mouseY);
        } else if (modsOpen) {
            drawInspectorMod(context, x1, cy, w, y2, mouseX, mouseY);
        } else if (!presetsOpen && !shadersOpen && !themesOpen && !importOpen
            && current != StyleCategory.PERFORMANCE_SETTINGS && current != StyleCategory.ESSENTIALS) {
            drawInspectorStyle(context, x1, cy, w, y2, mouseX, mouseY);
        } else {
            int yy = cy;
            for (OrderedText line : this.textRenderer.wrapLines(Text.translatable("arnestyles.inspector.page_hint"), w - 16)) {
                text(context, line, x1 + 8, yy, C_MUTED);
                yy += 10;
            }
        }
    }

    /** Grosse Live-Vorschau der Karte unter der Maus, sonst des gewaehlten Styles. */
    private void drawInspectorStyle(DrawContext context, int x1, int cy, int w, int y2, int mouseX, int mouseY) {
        StyleCategory category = customizing() && customizeCategory != null ? customizeCategory : current;
        StyleDefinition selected = StyleRegistry.getSelected(category);
        StyleDefinition style = hoveredStyle != null ? hoveredStyle : selected;
        boolean isSelected = style.id().equals(selected.id());
        boolean active = isSelected && ConfigManager.get().isEnabled(category) && ConfigManager.get().modEnabled;

        text(context, Text.translatable(hoveredStyle != null ? "arnestyles.inspector.live" : "arnestyles.inspector.current"), x1 + 8, cy, C_ACCENT);
        int size = Math.max(48, Math.min(w - 20, y2 - cy - 92));
        int px = x1 + (w - size) / 2;
        int py = cy + 12;
        roundBordered(context, px - 2, py - 2, px + size + 2, py + size + 2, isSelected ? C_ACCENT2 : C_EDGE, C_FIELD);
        drawPreview(context, style, px, py, size);

        int ty = py + size + 8;
        String name = this.textRenderer.trimToWidth(style.name().getString(), w - 16);
        text(context, name, x1 + 8, ty, C_TEXT);
        text(context, categoryName(category), x1 + 8, ty + 11, C_MUTED);
        String origin = originOf(style);
        Text originText = Text.translatable("arnestyles.origin." + origin);
        text(context, originText, x2(x1, w) - 8 - this.textRenderer.getWidth(originText), ty + 11, originColor(origin));

        int sy = ty + 25;
        if (active) {
            roundBordered(context, x1 + 8, sy, x1 + w - 8, sy + 15, C_OK, GuiTheme.mix(C_CARD, C_OK, 0.18f));
            Text t = Text.translatable("arnestyles.inspector.active");
            text(context, t, x1 + (w - this.textRenderer.getWidth(t)) / 2, sy + 4, C_OK);
        } else {
            // Knopf: diesen Style waehlen
            boolean over = inside(mouseX, mouseY, x1 + 8, sy, x1 + w - 8, sy + 15);
            roundBordered(context, x1 + 8, sy, x1 + w - 8, sy + 15, C_ACCENT2, over ? GuiTheme.mix(C_ACCENT2, 0xFFFFFFFF, 0.15f) : C_ACCENT2);
            Text t = Text.translatable(isSelected ? "arnestyles.inspector.enable" : "arnestyles.inspector.choose");
            text(context, t, x1 + (w - this.textRenderer.getWidth(t)) / 2, sy + 4, 0xFFFFFFFF);
            hits.add(new Hit(x1 + 8, sy, x1 + w - 8, sy + 15, isSelected ? this::toggleCurrent : () -> chooseStyle(style)));
        }
    }

    static int x2(int x1, int w) {
        return x1 + w;
    }

    /** Mod unter der Maus (bleibt stehen, bis ein anderer gezeigt wird): Name, Beschreibung, Status, Vorschau. */
    private void drawInspectorMod(DrawContext context, int x1, int cy, int w, int y2, int mouseX, int mouseY) {
        if (inspectToggle == null && inspectSlider == null) {
            int yy = cy;
            for (OrderedText line : this.textRenderer.wrapLines(Text.translatable("arnestyles.inspector.mod_hint"), w - 16)) {
                text(context, line, x1 + 8, yy, C_MUTED);
                yy += 10;
            }
            return;
        }
        String nameKey = inspectToggle != null ? inspectToggle.nameKey() : inspectSlider.nameKey();
        String descKey = inspectToggle != null ? inspectToggle.descriptionKey() : inspectSlider.descriptionKey();
        text(context, Text.translatable("arnestyles.inspector.live"), x1 + 8, cy, C_ACCENT);
        int bx = x1 + 8;
        int bw = w - 16;
        int bh = Math.min(84, Math.max(56, (y2 - cy) / 3));
        int by = cy + 12;
        roundBordered(context, bx - 1, by - 1, bx + bw + 1, by + bh + 1, C_EDGE, C_FIELD);
        context.enableScissor(bx, by, bx + bw, by + bh);
        boolean drew = drawModPreview(context, nameKey, bx, by, bw, bh);
        context.disableScissor();
        if (!drew) {
            Text none = Text.translatable("arnestyles.inspector.no_preview");
            text(context, none, bx + (bw - this.textRenderer.getWidth(none)) / 2, by + bh / 2 - 4, C_MUTED);
        }

        int ty = by + bh + 8;
        for (OrderedText line : this.textRenderer.wrapLines(Text.translatable(nameKey), w - 16)) {
            text(context, line, x1 + 8, ty, C_TEXT);
            ty += 10;
        }
        ty += 3;
        if (inspectToggle != null) {
            ModSetting.Toggle toggle = inspectToggle;
            boolean on = toggle.value();
            boolean over = inside(mouseX, mouseY, x1 + 8, ty, x1 + w - 8, ty + 15);
            int color = on ? C_OK : C_OFF;
            roundBordered(context, x1 + 8, ty, x1 + w - 8, ty + 15, over ? C_EDGE_HOVER : color, GuiTheme.mix(C_CARD, color, 0.2f));
            Text t = Text.translatable(on ? "arnestyles.inspector.on" : "arnestyles.inspector.off");
            text(context, t, x1 + (w - this.textRenderer.getWidth(t)) / 2, ty + 4, on ? C_OK : C_MUTED);
            hits.add(new Hit(x1 + 8, ty, x1 + w - 8, ty + 15, toggle::toggle));
        } else {
            String value = inspectSlider.display();
            roundBordered(context, x1 + 8, ty, x1 + w - 8, ty + 15, C_EDGE, C_CARD);
            text(context, value, x1 + (w - this.textRenderer.getWidth(value)) / 2, ty + 4, C_ACCENT);
        }
        ty += 22;
        for (OrderedText line : this.textRenderer.wrapLines(Text.translatable(descKey), w - 16)) {
            if (ty > y2 - 12) {
                break;
            }
            text(context, line, x1 + 8, ty, C_MUTED);
            ty += 10;
        }
    }

    /** Kleine bewegte Vorschau fuer einige Mods. false = keine Vorschau fuer diesen Mod. */
    private boolean drawModPreview(DrawContext context, String nameKey, int x, int y, int w, int h) {
        String id = nameKey.substring(nameKey.lastIndexOf('.') + 1);
        long now = System.currentTimeMillis();
        if (id.startsWith("spotify")) {
            int cw = Math.min(w - 12, 150);
            int cx = x + (w - cw) / 2;
            int ch = 44;
            int cy = y + (h - ch) / 2;
            context.fill(cx, cy, cx + cw, cy + ch, 0xD8121212);
            context.fill(cx, cy, cx + 2, cy + ch, com.arnestyles.client.mods.SpotifyHud.accent());
            int tx = cx + 7;
            if (ConfigManager.get().spotifyCover) {
                if (!com.arnestyles.client.mods.SpotifyHud.drawCurrentCover(context, cx + 5, cy + 4, 30)) {
                    context.fill(cx + 5, cy + 4, cx + 35, cy + 34, 0xFF2A2A2A);
                }
                tx = cx + 40;
            }
            text(context, "Song", tx, cy + 5, 0xFFFFFFFF);
            text(context, "Artist", tx, cy + 16, 0xFFB3B3B3);
            boolean lyrics = ConfigManager.get().spotifyLyrics;
            text(context, lyrics ? "\u266A Lyrics \u2026" : "\u266A", tx, cy + 27, com.arnestyles.client.mods.SpotifyHud.accent());
            float f = (now % 8000L) / 8000.0f;
            context.fill(cx + 7, cy + ch - 5, cx + cw - 6, cy + ch - 3, 0x40FFFFFF);
            context.fill(cx + 7, cy + ch - 5, cx + 7 + Math.round((cw - 13) * f), cy + ch - 3, com.arnestyles.client.mods.SpotifyHud.accent());
            return true;
        }
        if (id.startsWith("crosshair") || id.equals("custom_crosshair")) {
            // Eigenes Fadenkreuz gross auf Spiel-Hintergrund, Farbe wie im Spiel
            int s = Math.min(w, h) - 16;
            int bx = x + (w - s) / 2;
            int by = y + (h - s) / 2;
            context.fill(bx, by, bx + s, by + s / 2, 0xFF7FA6D9);
            context.fill(bx, by + s / 2, bx + s, by + s, 0xFF5E8C3A);
            float scale = Math.max(1.0f, (s - 8) / (float) com.arnestyles.client.mods.CustomCrosshair.SIZE);
            int rgb = id.equals("crosshair_target_color") ? ConfigManager.get().crosshairTargetRgb : ConfigManager.get().crosshairRgb;
            com.arnestyles.client.mods.CustomCrosshair.draw(context, bx + s / 2.0f - scale / 2.0f, by + s / 2.0f - scale / 2.0f, rgb, scale);
            return true;
        }
        if (id.startsWith("item_counter") || id.startsWith("count_")) {
            // Kleine Hotbar-Leiste mit den gewaehlten Items
            net.minecraft.item.Item[] items = {net.minecraft.item.Items.TOTEM_OF_UNDYING, net.minecraft.item.Items.ENDER_PEARL,
                net.minecraft.item.Items.END_CRYSTAL, net.minecraft.item.Items.OBSIDIAN, net.minecraft.item.Items.GOLDEN_APPLE,
                net.minecraft.item.Items.EXPERIENCE_BOTTLE};
            int[] counts = {3, 16, 64, 128, 12, 1};
            int cell = 20;
            int bw = items.length * cell + 4;
            int bx = x + (w - bw) / 2;
            int by = y + (h - 30) / 2;
            com.arnestyles.client.mods.HudStyle.background(context, bx, by, bx + bw, by + 30);
            int warn = Math.round(ConfigManager.get().itemCounterWarn);
            for (int i = 0; i < items.length; i++) {
                int ix = bx + 4 + i * cell;
                context.drawItem(new net.minecraft.item.ItemStack(items[i]), ix, by + 2);
                String n = String.valueOf(counts[i]);
                int color = warn > 0 && counts[i] <= warn ? 0xFF000000 | ConfigManager.get().itemCounterWarnRgb
                    : com.arnestyles.client.mods.HudStyle.text();
                context.drawText(this.textRenderer, n, ix + (16 - this.textRenderer.getWidth(n)) / 2, by + 20, color, true);
            }
            return true;
        }
        if (id.startsWith("totem_pop") || id.startsWith("totem_particle")) {
            // Totem fliegt im eingestellten Stil, bunte Partikel drumherum
            float speed = ConfigManager.get().totemPopSpeed;
            float t = ((now * speed) % 2000L) / 2000.0f;
            int cxm = x + w / 2;
            int cym = y + h / 2;
            PREVIEW_RANDOM.setSeed(7L);
            for (int i = 0; i < 18; i++) {
                double a = i * 0.7 + t * 4.0;
                double r = 10 + (i % 5) * 6 + t * 18;
                int rgb = com.arnestyles.client.mods.TotemPop.particleColor(PREVIEW_RANDOM);
                if (rgb < 0) {
                    rgb = (i % 2 == 0) ? 0xC8E85A : 0x8FD14F;
                }
                int px = cxm + (int) Math.round(Math.cos(a) * r);
                int py = cym + (int) Math.round(Math.sin(a) * r * 0.6);
                context.fill(px, py, px + 2, py + 2, 0xFF000000 | rgb);
            }
            var m = context.getMatrices();
            m.pushMatrix();
            float scale = 2.2f * (0.6f + 0.4f * (float) Math.sin(Math.min(1.0f, t * 1.4f) * Math.PI / 2));
            m.translate(cxm, cym);
            if (!com.arnestyles.client.mods.TotemPop.noSpin()) {
                m.rotate((float) (Math.sin(t * Math.PI * 2) * 0.35));
            }
            if (!com.arnestyles.client.mods.TotemPop.centered()) {
                m.translate((float) Math.sin(t * Math.PI * 2) * 8.0f, 0.0f);
            }
            m.scale(scale, scale);
            context.drawItem(TOTEM_STACK, -8, -8);
            m.popMatrix();
            return true;
        }
        return false;
    }

    /** Vorlagen (Farben + Aufbau) mit einem Klick wechseln. */
    private void drawInspectorTemplates(DrawContext context, int x1, int cy, int w, int y2, int mouseX, int mouseY) {
        int y = cy;
        for (GuiLayout.Template template : GuiLayout.TEMPLATES) {
            if (y + 16 > y2 - 2) {
                break;
            }
            boolean on = GuiLayout.matches(template);
            boolean over = inside(mouseX, mouseY, x1 + 6, y, x1 + w - 6, y + 16);
            roundBordered(context, x1 + 6, y, x1 + w - 6, y + 16, on ? C_ACCENT : over ? C_EDGE_HOVER : C_EDGE, over ? C_CARD_HOVER : C_CARD);
            drawThemeSwatches(context, GuiTheme.find(template.theme()), x1 + 10, y + 4);
            String name = this.textRenderer.trimToWidth(Text.translatable(template.nameKey()).getString(), w - 52);
            text(context, name, x1 + 40, y + 4, on ? C_TEXT : C_TEXT_SOFT);
            hits.add(new Hit(x1 + 6, y, x1 + w - 6, y + 16, () -> GuiLayout.apply(template)));
            y += 18;
        }
    }

    StylesInspector(@Nullable Screen parent) {
        super(parent);
    }
}

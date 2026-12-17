package com.arnestyles.client.gui;

import com.arnestyles.client.mods.ArneShaders;
import com.arnestyles.client.mods.ShaderPacks;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.jspecify.annotations.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Styles-Menue, Shader-Seite.
 * Teil von {@link StylesScreen}; aufgeteilt, damit die Datei uebersichtlich bleibt.
 */
abstract class StylesShadersPage extends StylesCustomizePage {
    // ---- Shader ----

    @Override
    void openShaders() {
        shadersOpen = true;
        themesOpen = false;
        importOpen = false;
        presetsOpen = false;
        modsOpen = false;
        cardScroll = 0;
        ShaderPacks.ensureDir();
    }

    /** Eine Zeile der Shader-Seite. */
    record ShaderRow(int kind, Text label, @Nullable String key) {
        static final int SECTION = 0;
        static final int ARNE = 1;
        static final int IRIS_TOGGLE = 2;
        static final int IRIS_PACK = 3;
        static final int NOTE = 4;
        /** Fester Hinweis in Orange (was die ArneTweaks-Shader koennen und was nicht). */
        static final int HINT = 5;
    }

    static List<ShaderRow> shaderRows() {
        List<ShaderRow> rows = new ArrayList<>();
        rows.add(new ShaderRow(ShaderRow.SECTION, Text.translatable("arnestyles.gui.shaders_section_arne"), null));
        rows.add(new ShaderRow(ShaderRow.HINT, Text.translatable("arnestyles.gui.shaders_hint_1"), "arnestyles.gui.shaders_hint.desc"));
        rows.add(new ShaderRow(ShaderRow.HINT, Text.translatable("arnestyles.gui.shaders_hint_2"), "arnestyles.gui.shaders_hint.desc"));
        rows.add(new ShaderRow(ShaderRow.ARNE, Text.translatable("arnestyles.gui.shaders_off"), ""));
        for (ArneShaders.Entry entry : ArneShaders.list()) {
            rows.add(new ShaderRow(ShaderRow.ARNE, entry.name(), entry.key()));
        }
        rows.add(new ShaderRow(ShaderRow.SECTION, Text.translatable("arnestyles.gui.shaders_section_iris"), null));
        if (!ShaderPacks.irisLoaded()) {
            rows.add(new ShaderRow(ShaderRow.NOTE, Text.translatable("arnestyles.gui.shaders_no_iris"), "arnestyles.gui.shaders_no_iris.desc"));
            return rows;
        }
        List<String> packs = ShaderPacks.list();
        if (packs.isEmpty()) {
            rows.add(new ShaderRow(ShaderRow.NOTE, Text.translatable("arnestyles.gui.shaders_empty"), "arnestyles.gui.shaders_empty"));
            return rows;
        }
        rows.add(new ShaderRow(ShaderRow.IRIS_TOGGLE, Text.empty(), null));
        for (String pack : packs) {
            String label = pack.toLowerCase(Locale.ROOT).endsWith(".zip") ? pack.substring(0, pack.length() - 4) : pack;
            rows.add(new ShaderRow(ShaderRow.IRIS_PACK, Text.literal(label), pack));
        }
        return rows;
    }

    /**
     * Shader-Seite. Oben die ArneTweaks-Shader (eingebaut und eigene Ordner mit shader.fsh), die ohne Iris laufen.
     * Darunter normale Shader-Packs (.zip), die nur mit Iris gehen.
     */
    void drawShaders(DrawContext context, int mouseX, int mouseY) {
        int headY = top + HEADER_H + 7;
        drawBigText(context, Text.translatable("arnestyles.gui.shaders"), paneX, headY, 1.3f, C_TEXT);
        int w = paneRight - paneX;
        int infoY = top + HEADER_H + 26;
        int listTopY = top + HEADER_H + 42;

        String arneError = ArneShaders.lastError();
        String irisError = ShaderPacks.irisLoaded() ? ShaderPacks.lastError() : null;
        Text info;
        int infoColor = C_DANGER;
        if (arneError != null) {
            info = Text.translatable("arnestyles.gui.shaders_error", arneError);
        } else if (irisError != null) {
            info = Text.translatable("arnestyles.gui.shaders_error", irisError);
        } else {
            info = Text.translatable("arnestyles.gui.shaders_info");
            infoColor = C_MUTED;
        }

        List<ShaderRow> rows = shaderRows();
        int visible = Math.max(1, (cardsBottom - listTopY + 2) / ESSENTIAL_ROW_H);
        cardScroll = Math.max(0, Math.min(Math.max(0, rows.size() - visible), cardScroll));
        String selected = ArneShaders.selected();
        String irisCurrent = ShaderPacks.irisLoaded() ? ShaderPacks.current() : null;
        boolean irisOn = ShaderPacks.irisLoaded() && ShaderPacks.enabled();
        Text hovered = null;

        for (int i = cardScroll; i < Math.min(rows.size(), cardScroll + visible); i++) {
            ShaderRow row = rows.get(i);
            int y = listTopY + (i - cardScroll) * ESSENTIAL_ROW_H;
            int y2 = y + ESSENTIAL_ROW_H - 2;
            boolean over = inside(mouseX, mouseY, paneX, y, paneX + w, y2);
            switch (row.kind()) {
                case ShaderRow.SECTION -> {
                    int textEnd = paneX + 2 + this.textRenderer.getWidth(row.label());
                    text(context, row.label(), paneX + 2, y + 6, C_ACCENT);
                    context.fill(textEnd + 6, y + 10, paneX + w, y + 11, C_EDGE);
                }
                case ShaderRow.NOTE, ShaderRow.HINT -> {
                    boolean hint = row.kind() == ShaderRow.HINT;
                    text(context, this.textRenderer.trimToWidth(row.label().getString(), w - 8), paneX + 8, y + 5,
                        hint ? C_MOD_BLOCKED : C_MUTED);
                    if (over && row.key() != null) {
                        hovered = Text.translatable(row.key());
                    }
                }
                case ShaderRow.ARNE -> {
                    String key = row.key();
                    boolean active = selected.equals(key);
                    drawShaderRow(context, row.label(), y, y2, w, active, over);
                    hits.add(new Hit(paneX, y, paneX + w, y2, () -> {
                        ArneShaders.select(key);
                        // Nur ein Shader gleichzeitig: Iris aus, wenn ein ArneTweaks-Shader gewaehlt wird
                        if (!key.isEmpty() && ShaderPacks.irisLoaded() && ShaderPacks.enabled()) {
                            ShaderPacks.disable();
                        }
                    }));
                }
                case ShaderRow.IRIS_TOGGLE -> {
                    round(context, paneX, y, paneX + w, y2, over ? C_CARD_HOVER : C_CARD);
                    Text state = irisCurrent == null
                        ? Text.translatable("arnestyles.gui.shaders_none")
                        : Text.translatable("arnestyles.gui.shaders_using", irisCurrent);
                    text(context, this.textRenderer.trimToWidth(state.getString(), w - 44), paneX + 8, y + 5,
                        irisCurrent == null ? C_MUTED : C_TEXT);
                    drawSwitch(context, paneX + w - 28, y + 3, irisOn, false);
                    if (irisCurrent != null) {
                        String current = irisCurrent;
                        hits.add(new Hit(paneX, y, paneX + w, y2, () -> {
                            if (ShaderPacks.enabled()) {
                                ShaderPacks.disable();
                            } else {
                                ArneShaders.select("");
                                ShaderPacks.select(current);
                            }
                        }));
                    }
                }
                case ShaderRow.IRIS_PACK -> {
                    String pack = row.key();
                    drawShaderRow(context, row.label(), y, y2, w, irisOn && pack.equals(irisCurrent), over);
                    hits.add(new Hit(paneX, y, paneX + w, y2, () -> {
                        ArneShaders.select("");
                        ShaderPacks.select(pack);
                    }));
                }
                default -> {
                }
            }
        }
        Text line = hovered != null ? hovered : info;
        text(context, this.textRenderer.trimToWidth(line.getString(), w), paneX, infoY, hovered != null ? C_MUTED : infoColor);
    }

    private void drawShaderRow(DrawContext context, Text label, int y, int y2, int w, boolean active, boolean over) {
        if (active) {
            drawActive(context, paneX, y, paneX + w, y2);
        } else {
            round(context, paneX, y, paneX + w, y2, over ? C_CARD_HOVER : C_CARD);
        }
        text(context, this.textRenderer.trimToWidth(label.getString(), w - 70), paneX + 8, y + 5, C_TEXT);
        if (active) {
            Text tag = Text.translatable("arnestyles.gui.shaders_active");
            text(context, tag, paneX + w - 8 - this.textRenderer.getWidth(tag), y + 5, C_OK);
        }
    }

    StylesShadersPage(@Nullable Screen parent) {
        super(parent);
    }
}

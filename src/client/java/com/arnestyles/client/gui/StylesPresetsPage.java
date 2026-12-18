package com.arnestyles.client.gui;

import com.arnestyles.client.config.ConfigManager;
import com.arnestyles.client.config.PresetManager;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.jspecify.annotations.Nullable;
import java.util.List;

/**
 * Styles-Menue, Presets-Seite: Presets und Tastenbelegungs-Sets speichern, laden und teilen.
 * Teil von {@link StylesScreen}; aufgeteilt, damit die Datei uebersichtlich bleibt.
 */
abstract class StylesPresetsPage extends StylesModsPage {
    final StringBuilder presetName = new StringBuilder();
    private @Nullable String deleteArmed;
    /** Presets-Seite: false = Style-Presets, true = Keybind-Sets. */
    boolean keybindPage;

    @Override
    void openPresets() {
        presetsOpen = true;
        themesOpen = false;
        importOpen = false;
        modsOpen = false;
        shadersOpen = false;
        presetMessage = null;
        deleteArmed = null;
        cardScroll = 0;
    }

    void savePreset() {
        String name = PresetManager.cleanName(presetName.toString());
        if (name.isEmpty()) {
            presetMessage = Text.translatable("arnestyles.gui.preset_need_name").getString();
            presetMessageColor = C_WARN;
            return;
        }
        if (keybindPage ? com.arnestyles.client.config.KeybindSets.save(name) : PresetManager.save(name)) {
            presetMessage = Text.translatable("arnestyles.gui.preset_saved", name).getString();
            presetMessageColor = C_OK;
            presetName.setLength(0);
        } else {
            presetMessage = Text.translatable("arnestyles.gui.preset_error").getString();
            presetMessageColor = C_DANGER;
        }
    }

    /** Preset als Code in die Zwischenablage (zum Teilen in Discord usw.). */
    private void copyPresetCode(PresetManager.Preset preset) {
        String code = PresetManager.exportCode(preset);
        if (code == null || this.client == null) {
            presetMessage = Text.translatable("arnestyles.gui.preset_error").getString();
            presetMessageColor = C_DANGER;
            return;
        }
        this.client.keyboard.setClipboard(code);
        presetMessage = Text.translatable("arnestyles.gui.preset_copied", preset.name()).getString();
        presetMessageColor = C_OK;
    }

    /** Alle aktuellen Einstellungen als Code in die Zwischenablage (Name = eigener Spielername). */
    private void copyCurrentCode() {
        if (this.client == null) {
            return;
        }
        String code = PresetManager.currentCode(this.client.getSession().getUsername());
        if (code == null) {
            presetMessage = Text.translatable("arnestyles.gui.preset_error").getString();
            presetMessageColor = C_DANGER;
            return;
        }
        this.client.keyboard.setClipboard(code);
        presetMessage = Text.translatable("arnestyles.gui.share_copied", code.length()).getString();
        presetMessageColor = C_OK;
    }

    /** Preset-Code aus der Zwischenablage als neues Preset speichern. */
    private void pastePresetCode() {
        String clip = this.client == null ? null : this.client.keyboard.getClipboard();
        String name = clip == null ? null : keybindPage ? com.arnestyles.client.config.KeybindSets.importCode(clip) : PresetManager.importCode(clip);
        if (name == null) {
            presetMessage = Text.translatable("arnestyles.gui.preset_bad_code").getString();
            presetMessageColor = C_WARN;
            return;
        }
        presetMessage = Text.translatable("arnestyles.gui.preset_imported", name).getString();
        presetMessageColor = C_OK;
    }

    private void loadPreset(PresetManager.Preset preset) {
        if (PresetManager.load(preset)) {
            presetMessage = Text.translatable("arnestyles.gui.preset_loaded", preset.name()).getString();
            presetMessageColor = C_OK;
            markDirty();
            previewAssetCache.clear();
        } else {
            presetMessage = Text.translatable("arnestyles.gui.preset_error").getString();
            presetMessageColor = C_DANGER;
        }
    }

    /** Umbenennen: der neue Name kommt aus dem Eingabefeld oben. */
    private void renamePreset(PresetManager.Preset preset) {
        if (presetName.length() == 0) {
            presetMessage = Text.translatable("arnestyles.gui.preset_rename_hint").getString();
            presetMessageColor = C_WARN;
            return;
        }
        String newName = presetName.toString();
        if (PresetManager.rename(preset, newName)) {
            presetMessage = Text.translatable("arnestyles.gui.preset_renamed", preset.name(), PresetManager.cleanName(newName)).getString();
            presetMessageColor = C_OK;
            presetName.setLength(0);
        } else {
            presetMessage = Text.translatable("arnestyles.gui.preset_rename_failed").getString();
            presetMessageColor = C_DANGER;
        }
    }

    private void deletePreset(PresetManager.Preset preset) {
        if (!preset.name().equals(deleteArmed)) {
            deleteArmed = preset.name();
            return;
        }
        PresetManager.delete(preset);
        deleteArmed = null;
        presetMessage = Text.translatable("arnestyles.gui.preset_deleted", preset.name()).getString();
        presetMessageColor = C_MUTED;
    }

    /** Keybind-Set laden, als Code kopieren oder loeschen (Presets-Seite, Reiter Tasten). */
    private void loadKeySet(com.arnestyles.client.config.KeybindSets.KeySet set) {
        boolean ok = com.arnestyles.client.config.KeybindSets.load(set);
        presetMessage = Text.translatable(ok ? "arnestyles.keys.loaded" : "arnestyles.gui.preset_error", set.name()).getString();
        presetMessageColor = ok ? C_OK : C_DANGER;
    }

    private void copyKeySetCode(com.arnestyles.client.config.KeybindSets.KeySet set) {
        String code = com.arnestyles.client.config.KeybindSets.exportCode(set);
        if (code == null || this.client == null) {
            presetMessage = Text.translatable("arnestyles.gui.preset_error").getString();
            presetMessageColor = C_DANGER;
            return;
        }
        this.client.keyboard.setClipboard(code);
        presetMessage = Text.translatable("arnestyles.gui.preset_copied", set.name()).getString();
        presetMessageColor = C_OK;
    }

    private void deleteKeySet(com.arnestyles.client.config.KeybindSets.KeySet set) {
        String armedKey = "keys:" + set.name();
        if (!armedKey.equals(deleteArmed)) {
            deleteArmed = armedKey;
            return;
        }
        com.arnestyles.client.config.KeybindSets.delete(set);
        deleteArmed = null;
        presetMessage = Text.translatable("arnestyles.gui.preset_deleted", set.name()).getString();
        presetMessageColor = C_MUTED;
    }

    void drawPresets(DrawContext context, int mouseX, int mouseY) {
        int headY = top + HEADER_H + 7;
        drawBigText(context, Text.translatable("arnestyles.gui.presets"), paneX, headY, 1.3f, C_TEXT);
        // Reiter: Style-Presets oder Tastenbelegung
        int tabX = paneRight;
        for (int k = 1; k >= 0; k--) {
            boolean keysTab = k == 1;
            Text label = Text.translatable(keysTab ? "arnestyles.keys.tab" : "arnestyles.keys.tab_styles");
            int pw = this.textRenderer.getWidth(label) + 12;
            int x1 = tabX - pw;
            boolean selected = keybindPage == keysTab;
            boolean over = inside(mouseX, mouseY, x1, headY - 2, tabX, headY + 12);
            roundBordered(context, x1, headY - 2, tabX, headY + 12, selected || over ? C_ACCENT : C_EDGE, selected ? C_ACCENT : over ? C_CARD_HOVER : C_CARD);
            text(context, label, x1 + 6, headY + 1, selected ? onAccent() : C_TEXT);
            hits.add(new Hit(x1, headY - 2, tabX, headY + 12, () -> {
                keybindPage = keysTab;
                cardScroll = 0;
                presetMessage = null;
                deleteArmed = null;
            }));
            tabX = x1 - 4;
        }

        String info = presetMessage != null ? presetMessage
            : Text.translatable(keybindPage ? "arnestyles.keys.info" : "arnestyles.gui.presets_info").getString();
        text(context, this.textRenderer.trimToWidth(info, paneRight - paneX), paneX, top + HEADER_H + 26,
            presetMessage != null ? presetMessageColor : C_MUTED);

        // Eingabefeld + Speichern
        int fy = cardsTop;
        Text saveLabel = Text.translatable("arnestyles.gui.preset_save");
        Text pasteLabel = Text.translatable("arnestyles.gui.preset_paste");
        int saveW = this.textRenderer.getWidth(saveLabel) + 12;
        int pasteW = this.textRenderer.getWidth(pasteLabel) + 12;
        int fieldX2 = paneRight - saveW - pasteW - 10;
        roundBordered(context, paneX, fy, fieldX2, fy + 16, presetName.length() > 0 ? C_ACCENT : C_EDGE, C_FIELD);
        if (presetName.length() == 0) {
            text(context, Text.translatable("arnestyles.gui.preset_name"), paneX + 6, fy + 4, C_MUTED);
        } else {
            boolean cursor = (System.currentTimeMillis() / 500L) % 2L == 0L;
            text(context, cursor ? presetName + "_" : presetName.toString(), paneX + 6, fy + 4, C_TEXT);
        }
        int saveX = drawPillRight(context, paneRight, fy + 1, saveLabel, C_OK, mouseX, mouseY, this::savePreset);
        drawPillRight(context, saveX - 4, fy + 1, pasteLabel, C_TEXT, mouseX, mouseY, this::pastePresetCode);
        int listY = fy + 24;
        if (keybindPage) {
            drawKeySets(context, listY, mouseX, mouseY);
            return;
        }

        // Ganzes Setup als normales Texture-Pack exportieren
        {
            int y2 = listY + ESSENTIAL_ROW_H - 2;
            boolean over = inside(mouseX, mouseY, paneX, listY, paneRight, y2);
            round(context, paneX, listY, paneRight, y2, over ? C_CARD_HOVER : C_CARD);
            drawIconAsset(context, "textures/item/bundle.png", paneX + 4, listY + 1);
            text(context, Text.translatable(exporting ? "arnestyles.export.running" : "arnestyles.export.row"), paneX + 24, listY + 5, C_TEXT);
            Text go = Text.translatable("arnestyles.export.button");
            text(context, go, paneRight - 8 - this.textRenderer.getWidth(go), listY + 5, over ? C_ACCENT : C_MUTED);
            hits.add(new Hit(paneX, listY, paneRight, y2, this::exportPack));
            listY += ESSENTIAL_ROW_H;
        }
        // Alle aktuellen Einstellungen direkt als Code kopieren (ohne Preset zu speichern)
        {
            int y2 = listY + ESSENTIAL_ROW_H - 2;
            boolean over = inside(mouseX, mouseY, paneX, listY, paneRight, y2);
            round(context, paneX, listY, paneRight, y2, over ? C_CARD_HOVER : C_CARD);
            drawIconAsset(context, "textures/item/paper.png", paneX + 4, listY + 1);
            text(context, Text.translatable("arnestyles.gui.share_row"), paneX + 24, listY + 5, C_TEXT);
            Text go = Text.translatable("arnestyles.gui.share_button");
            text(context, go, paneRight - 8 - this.textRenderer.getWidth(go), listY + 5, over ? C_ACCENT : C_MUTED);
            hits.add(new Hit(paneX, listY, paneRight, y2, this::copyCurrentCode));
            listY += ESSENTIAL_ROW_H;
        }

        // Liste
        List<PresetManager.Preset> presets = PresetManager.list();
        if (presets.isEmpty()) {
            text(context, Text.translatable("arnestyles.gui.presets_empty"), paneX, listY + 4, C_MUTED);
            return;
        }
        int rowsFit = Math.max(1, (cardsBottom - listY) / ESSENTIAL_ROW_H);
        int maxScroll = Math.max(0, presets.size() - rowsFit);
        cardScroll = Math.max(0, Math.min(maxScroll, cardScroll));
        for (int i = cardScroll; i < Math.min(presets.size(), cardScroll + rowsFit); i++) {
            PresetManager.Preset preset = presets.get(i);
            int y = listY + (i - cardScroll) * ESSENTIAL_ROW_H;
            int y2 = y + ESSENTIAL_ROW_H - 2;
            boolean hovered = inside(mouseX, mouseY, paneX, y, paneRight, y2);
            round(context, paneX, y, paneRight, y2, hovered ? C_CARD_HOVER : C_CARD);
            drawIconAsset(context, "textures/item/writable_book.png", paneX + 4, y + 1);
            boolean armed = preset.name().equals(deleteArmed);
            Text deleteLabel = Text.translatable(armed ? "arnestyles.gui.preset_delete_confirm" : "arnestyles.gui.preset_delete");
            int x = drawPillRight(context, paneRight - 3, y + 2, deleteLabel, armed ? C_DANGER : C_MUTED, mouseX, mouseY, () -> deletePreset(preset));
            x = drawPillRight(context, x - 4, y + 2, Text.translatable("arnestyles.gui.preset_load"), C_TEXT, mouseX, mouseY, () -> loadPreset(preset));
            x = drawPillRight(context, x - 4, y + 2, Text.translatable("arnestyles.gui.preset_copy"), C_MUTED, mouseX, mouseY, () -> copyPresetCode(preset));
            x = drawPillRight(context, x - 4, y + 2, Text.translatable("arnestyles.gui.preset_rename"), C_MUTED, mouseX, mouseY, () -> renamePreset(preset));
            String server = com.arnestyles.client.mods.ServerPresets.currentServer();
            if (server != null) {
                // Auf einem Server: Preset fest an diesen Server binden (wird beim Betreten automatisch geladen)
                boolean bound = preset.name().equals(ConfigManager.get().serverPresets.get(server));
                x = drawPillRight(context, x - 4, y + 2, Text.translatable(bound ? "arnestyles.preset.auto_on" : "arnestyles.preset.auto"),
                    bound ? C_OK : C_MUTED, mouseX, mouseY, () -> {
                        com.arnestyles.client.mods.ServerPresets.toggle(server, preset.name());
                        presetMessage = Text.translatable(bound ? "arnestyles.preset.auto_removed" : "arnestyles.preset.auto_set", preset.name(), server)
                            .getString();
                        presetMessageColor = C_OK;
                    });
            }
            String name = this.textRenderer.trimToWidth(preset.name(), x - paneX - 30);
            text(context, name, paneX + 24, y + 5, C_TEXT);
        }
    }

    /** Liste der Keybind-Sets, oben ein Eintrag "Alles auf Standard". */
    private void drawKeySets(DrawContext context, int listY, int mouseX, int mouseY) {
        List<com.arnestyles.client.config.KeybindSets.KeySet> sets = com.arnestyles.client.config.KeybindSets.list();
        int rowsFit = Math.max(1, (cardsBottom - listY) / ESSENTIAL_ROW_H);
        int total = sets.size() + 1;
        cardScroll = Math.max(0, Math.min(Math.max(0, total - rowsFit), cardScroll));
        for (int i = cardScroll; i < Math.min(total, cardScroll + rowsFit); i++) {
            int y = listY + (i - cardScroll) * ESSENTIAL_ROW_H;
            int y2 = y + ESSENTIAL_ROW_H - 2;
            boolean hovered = inside(mouseX, mouseY, paneX, y, paneRight, y2);
            round(context, paneX, y, paneRight, y2, hovered ? C_CARD_HOVER : C_CARD);
            if (i == 0) {
                // Alle Tasten auf Minecraft-Standard
                drawIconAsset(context, "textures/item/barrier.png", paneX + 4, y + 1);
                boolean armed = "keys:#reset".equals(deleteArmed);
                drawPillRight(context, paneRight - 3, y + 2, Text.translatable(armed ? "arnestyles.gui.preset_delete_confirm" : "arnestyles.keys.reset_button"),
                    armed ? C_DANGER : C_TEXT, mouseX, mouseY, () -> {
                        if ("keys:#reset".equals(deleteArmed)) {
                            com.arnestyles.client.config.KeybindSets.resetAll();
                            deleteArmed = null;
                            presetMessage = Text.translatable("arnestyles.keys.reset_done").getString();
                            presetMessageColor = C_OK;
                        } else {
                            deleteArmed = "keys:#reset";
                        }
                    });
                text(context, Text.translatable("arnestyles.keys.reset"), paneX + 24, y + 5, C_TEXT_SOFT);
                continue;
            }
            com.arnestyles.client.config.KeybindSets.KeySet set = sets.get(i - 1);
            drawIconAsset(context, "textures/item/tripwire_hook.png", paneX + 4, y + 1);
            boolean armed = ("keys:" + set.name()).equals(deleteArmed);
            Text deleteLabel = Text.translatable(armed ? "arnestyles.gui.preset_delete_confirm" : "arnestyles.gui.preset_delete");
            int x = drawPillRight(context, paneRight - 3, y + 2, deleteLabel, armed ? C_DANGER : C_MUTED, mouseX, mouseY, () -> deleteKeySet(set));
            x = drawPillRight(context, x - 4, y + 2, Text.translatable("arnestyles.gui.preset_load"), C_TEXT, mouseX, mouseY, () -> loadKeySet(set));
            x = drawPillRight(context, x - 4, y + 2, Text.translatable("arnestyles.gui.preset_copy"), C_MUTED, mouseX, mouseY, () -> copyKeySetCode(set));
            String name = this.textRenderer.trimToWidth(set.name(), x - paneX - 30);
            text(context, name, paneX + 24, y + 5, C_TEXT);
        }
    }

    StylesPresetsPage(@Nullable Screen parent) {
        super(parent);
    }
}

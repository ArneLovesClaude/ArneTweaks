package com.arnestyles.client.gui;

import com.arnestyles.client.config.StyleCategory;
import com.arnestyles.client.style.PackImporter;
import com.arnestyles.client.style.StyleDefinition;
import com.arnestyles.client.style.StyleRegistry;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import org.jspecify.annotations.Nullable;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Styles-Menue, Import-Seite: Texture-Packs per Drag-and-drop oder Dateiauswahl importieren.
 * Teil von {@link StylesScreen}; aufgeteilt, damit die Datei uebersichtlich bleibt.
 */
abstract class StylesImportPage extends StylesThemesPage {
    /** Pack, dessen Entfernen einmal angeklickt wurde. */
    private @Nullable Path packRemoveArmed;
    private static final int IMPORT_ROW_H = 32;

    @Override
    void openImport() {
        importOpen = true;
        themesOpen = false;
        presetsOpen = false;
        modsOpen = false;
        shadersOpen = false;
        cardScroll = 0;
    }

    /** Packs (.zip oder Ordner) ins Fenster gezogen: sofort importieren. */
    @Override
    public void onFilesDropped(List<Path> paths) {
        boolean any = false;
        for (Path path : paths) {
            if (PackImporter.isPack(path)) {
                PackImporter.addDropped(path);
                PackImporter.enqueue(path);
                any = true;
            }
        }
        if (any) {
            openImport();
        }
    }

    /** Kategorie oeffnen und den importierten Style darin auswaehlen. */
    private void showImported(StyleCategory category, String styleId) {
        select(category);
        for (StyleDefinition style : StyleRegistry.getStyles(category)) {
            if (style.id().equalsIgnoreCase(styleId)) {
                chooseStyle(style);
                return;
            }
        }
    }

    /**
     * Import-Seite: oben die Ablage-Flaeche (Packs ins Fenster ziehen), darunter alle Packs aus dem Import-Ordner.
     * Nach dem Import zeigt jede Zeile, in welche Kategorien das Pack einsortiert wurde; ein Klick darauf oeffnet sie.
     */
    void drawImport(DrawContext context, int mouseX, int mouseY) {
        int headY = top + HEADER_H + 7;
        drawBigText(context, Text.translatable("arnestyles.gui.import"), paneX, headY, 1.3f, C_TEXT);
        // Knoepfe oben rechts: Ordner oeffnen (neutral), Upload Ordner und Upload .zip (violett)
        int bx = drawPillRight(context, paneRight, headY - 2, Text.translatable("arnestyles.import.open_folder"), C_TEXT, mouseX, mouseY, this::openFolder);
        bx = drawAccentButton(context, bx - 4, headY - 2, Text.translatable("arnestyles.import.upload_folder"), mouseX, mouseY, () -> pickPacks(true));
        bx = drawAccentButton(context, bx - 4, headY - 2, Text.translatable("arnestyles.import.upload_zip"), mouseX, mouseY, () -> pickPacks(false));
        int removed = PackImporter.removedCount();
        if (removed > 0) {
            drawPillRight(context, bx - 4, headY - 2, Text.translatable("arnestyles.import.restore", removed), C_WARN, mouseX, mouseY,
                PackImporter::restoreAll);
        }
        int w = paneRight - paneX;
        int infoY = top + HEADER_H + 26;
        int y0 = top + HEADER_H + 42;
        Text hovered = null;

        List<Path> packs = PackImporter.packs();
        // Ablage-Flaeche mit "Alle importieren"
        int boxH = 30;
        context.fill(paneX, y0, paneRight, y0 + boxH, (C_ACCENT2 & 0xFFFFFF) | 0x18000000);
        drawDashedRect(context, paneX, y0, paneRight, y0 + boxH, C_ACCENT2);
        drawIconAsset(context, IMPORT_ICON, paneX + 6, y0 + 7);
        int allX = paneRight - 6;
        if (!packs.isEmpty()) {
            allX = drawPillRight(context, paneRight - 6, y0 + 8, Text.translatable("arnestyles.import.all"), C_OK, mouseX, mouseY, () -> {
                for (Path pack : PackImporter.packs()) {
                    PackImporter.enqueue(pack);
                }
            });
        }
        int textW = allX - paneX - 32;
        text(context, this.textRenderer.trimToWidth(Text.translatable("arnestyles.import.drop").getString(), textW), paneX + 26, y0 + 6, C_TEXT);
        text(context, this.textRenderer.trimToWidth(Text.translatable("arnestyles.import.drop2").getString(), textW), paneX + 26, y0 + 17, C_TEXT_SOFT);
        if (inside(mouseX, mouseY, paneX, y0, allX - 4, y0 + boxH)) {
            hovered = Text.translatable("arnestyles.import.drop.desc");
        }

        int listY = y0 + boxH + 6;
        if (packs.isEmpty()) {
            int ty = listY + 4;
            for (OrderedText line : this.textRenderer.wrapLines(Text.translatable("arnestyles.import.empty"), w)) {
                text(context, line, paneX, ty, C_MUTED);
                ty += 10;
            }
        }
        int visible = Math.max(1, (cardsBottom - listY + 2) / IMPORT_ROW_H);
        cardScroll = Math.max(0, Math.min(Math.max(0, packs.size() - visible), cardScroll));
        Path running = PackImporter.running();
        for (int i = cardScroll; i < Math.min(packs.size(), cardScroll + visible); i++) {
            Path pack = packs.get(i);
            int y = listY + (i - cardScroll) * IMPORT_ROW_H;
            int y2 = y + IMPORT_ROW_H - 3;
            boolean over = inside(mouseX, mouseY, paneX, y, paneRight, y2);
            round(context, paneX, y, paneRight, y2, over ? C_CARD_HOVER : C_CARD);
            boolean zip = !Files.isDirectory(pack);
            drawIconAsset(context, zip ? "textures/item/book.png" : "textures/block/barrel_top.png", paneX + 4, y + 2);

            PackImporter.Result result = PackImporter.result(pack);
            int nameEnd;
            if (pack.equals(running)) {
                Text state = Text.translatable("arnestyles.import.running");
                nameEnd = paneRight - 8 - this.textRenderer.getWidth(state);
                text(context, state, nameEnd, y + 5, C_WARN);
            } else if (PackImporter.isQueued(pack)) {
                Text state = Text.translatable("arnestyles.import.waiting");
                nameEnd = paneRight - 8 - this.textRenderer.getWidth(state);
                text(context, state, nameEnd, y + 5, C_MUTED);
            } else {
                boolean armedRemove = pack.equals(packRemoveArmed);
                nameEnd = drawPillRight(context, paneRight - 3, y + 2,
                    Text.translatable(armedRemove ? "arnestyles.import.remove_confirm" : "arnestyles.import.remove"),
                    armedRemove ? C_DANGER : C_MUTED, mouseX, mouseY, () -> {
                        if (pack.equals(packRemoveArmed)) {
                            PackImporter.remove(pack);
                            packRemoveArmed = null;
                        } else {
                            packRemoveArmed = pack;
                        }
                    });
                nameEnd = drawPillRight(context, nameEnd - 4, y + 2,
                    Text.translatable(result == null ? "arnestyles.import.one" : "arnestyles.import.again"),
                    result == null ? C_OK : C_MUTED, mouseX, mouseY, () -> PackImporter.enqueue(pack));
            }
            String name = this.textRenderer.trimToWidth(PackImporter.displayName(pack), nameEnd - paneX - 30);
            text(context, name, paneX + 24, y + 5, C_TEXT);

            // Zweite Zeile: Ergebnis als anklickbare Kategorien
            int ly = y + 16;
            int lx = paneX + 24;
            if (result == null) {
                if (!pack.equals(running) && !PackImporter.isQueued(pack)) {
                    text(context, this.textRenderer.trimToWidth(Text.translatable("arnestyles.import.not_yet").getString(), w - 30), lx, ly, C_MUTED);
                }
                continue;
            }
            if (result.error() != null) {
                text(context, this.textRenderer.trimToWidth(Text.translatable("arnestyles.import.error", result.error()).getString(), w - 30), lx, ly,
                    C_DANGER);
                continue;
            }
            if (result.categories().isEmpty()) {
                text(context, Text.translatable("arnestyles.import.nothing"), lx, ly, C_WARN);
                continue;
            }
            int shown = 0;
            List<Map.Entry<String, Integer>> entries = new ArrayList<>(result.categories().entrySet());
            for (Map.Entry<String, Integer> entry : entries) {
                StyleCategory category = PackImporter.category(entry.getKey());
                if (category == null) {
                    continue;
                }
                Text label = categoryName(category);
                int cw = this.textRenderer.getWidth(label) + 8;
                int restW = this.textRenderer.getWidth("+99") + 8;
                boolean last = shown == entries.size() - 1;
                if (lx + cw > paneRight - 4 - (last ? 0 : restW)) {
                    Text more = Text.literal("+" + (entries.size() - shown));
                    text(context, more, lx + 2, ly, C_MUTED);
                    if (inside(mouseX, mouseY, lx, ly - 2, lx + restW, ly + 10)) {
                        hovered = Text.literal(importSummary(result));
                    }
                    break;
                }
                boolean chipOver = inside(mouseX, mouseY, lx, ly - 2, lx + cw, ly + 10);
                round(context, lx, ly - 2, lx + cw, ly + 10, chipOver ? C_ACCENT : C_ACCENT_SOFT);
                text(context, label, lx + 4, ly, C_TEXT);
                String styleId = result.styleId();
                hits.add(new Hit(lx, ly - 2, lx + cw, ly + 10, () -> showImported(category, styleId)));
                if (chipOver) {
                    hovered = Text.translatable("arnestyles.import.chip", entry.getValue(), label);
                }
                lx += cw + 3;
                shown++;
            }
            if (over && hovered == null) {
                hovered = Text.literal(importSummary(result));
            }
        }

        Text line;
        int color = C_MUTED;
        if (hovered != null) {
            line = hovered;
        } else if (running != null) {
            line = Text.translatable("arnestyles.import.status_running", PackImporter.displayName(running));
            color = C_WARN;
        } else {
            line = Text.translatable("arnestyles.import.info");
        }
        text(context, this.textRenderer.trimToWidth(line.getString(), w), paneX, infoY, color);
    }

    /** Violetter Hauptknopf, rechtsbuendig bei x2. Gibt die linke Kante zurueck. */
    private int drawAccentButton(DrawContext context, int x2, int y, Text label, int mouseX, int mouseY, Runnable action) {
        int x1 = x2 - this.textRenderer.getWidth(label) - 12;
        boolean over = inside(mouseX, mouseY, x1, y, x2, y + 14);
        roundBordered(context, x1, y, x2, y + 14, C_ACCENT2, over ? GuiTheme.mix(C_ACCENT2, 0xFFFFFFFF, 0.15f) : C_ACCENT2);
        text(context, label, x1 + 6, y + 3, 0xFFFFFFFF);
        hits.add(new Hit(x1, y, x2, y + 14, action));
        return x1;
    }

    /** Gestrichelter Rahmen (Ablage-Flaeche). */
    private static void drawDashedRect(DrawContext context, int x1, int y1, int x2, int y2, int color) {
        for (int x = x1; x < x2; x += 7) {
            int e = Math.min(x + 4, x2);
            context.fill(x, y1, e, y1 + 1, color);
            context.fill(x, y2 - 1, e, y2, color);
        }
        for (int y = y1; y < y2; y += 7) {
            int e = Math.min(y + 4, y2);
            context.fill(x1, y, x1 + 1, e, color);
            context.fill(x2 - 1, y, x2, e, color);
        }
    }

    /** Windows-Dateidialog (eigener Thread, damit das Spiel weiterlaeuft); gewaehlte Packs werden wie gezogene importiert. */
    private void pickPacks(boolean folder) {
        String title = Text.translatable(folder ? "arnestyles.import.upload_folder" : "arnestyles.import.upload_zip").getString();
        String start = PackImporter.importDir().toAbsolutePath() + java.io.File.separator;
        Thread thread = new Thread(() -> {
            String result;
            try {
                if (folder) {
                    result = org.lwjgl.util.tinyfd.TinyFileDialogs.tinyfd_selectFolderDialog(title, start);
                } else {
                    try (org.lwjgl.system.MemoryStack stack = org.lwjgl.system.MemoryStack.stackPush()) {
                        org.lwjgl.PointerBuffer filters = stack.mallocPointer(1);
                        filters.put(stack.UTF8("*.zip"));
                        filters.flip();
                        result = org.lwjgl.util.tinyfd.TinyFileDialogs.tinyfd_openFileDialog(title, start, filters, "Resource Pack (.zip)", true);
                    }
                }
            } catch (Throwable e) {
                com.arnestyles.ArneStyles.LOGGER.warn("Dateidialog nicht verfuegbar: {}", e.toString());
                return;
            }
            if (result == null || result.isBlank()) {
                return;
            }
            List<Path> paths = new ArrayList<>();
            for (String part : result.split("\\|")) {
                if (!part.isBlank()) {
                    paths.add(Path.of(part));
                }
            }
            net.minecraft.client.MinecraftClient.getInstance().execute(() -> onFilesDropped(paths));
        }, "ArneTweaks-FilePicker");
        thread.setDaemon(true);
        thread.start();
    }

    /** "Totems 3, Schwerter 12, ... (5 Dateien ohne Kategorie)" */
    private static String importSummary(PackImporter.Result result) {
        StringBuilder text = new StringBuilder();
        for (Map.Entry<String, Integer> entry : result.categories().entrySet()) {
            StyleCategory category = PackImporter.category(entry.getKey());
            if (category == null) {
                continue;
            }
            if (!text.isEmpty()) {
                text.append(", ");
            }
            text.append(categoryName(category).getString()).append(' ').append(entry.getValue());
        }
        if (result.unsorted() > 0) {
            text.append(Text.translatable("arnestyles.import.unsorted", result.unsorted()).getString());
        }
        return text.toString();
    }

    StylesImportPage(@Nullable Screen parent) {
        super(parent);
    }
}

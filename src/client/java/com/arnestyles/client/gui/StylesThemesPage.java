package com.arnestyles.client.gui;

import com.arnestyles.client.config.ConfigManager;
import com.arnestyles.client.essentials.SettingSlider;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import org.jspecify.annotations.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Styles-Menue, Design-Seite: Farben, Vorlagen und Groesse des Menues sowie die Layout-Seite.
 * Teil von {@link StylesScreen}; aufgeteilt, damit die Datei uebersichtlich bleibt.
 */
abstract class StylesThemesPage extends StylesShadersPage {
    /** Lesbare Textfarbe auf der Akzentfarbe. */
    static int onAccent() {
        return GuiTheme.toHsv(C_ACCENT & 0xFFFFFF)[2] > 0.75f && GuiTheme.toHsv(C_ACCENT & 0xFFFFFF)[1] < 0.8f ? 0xFF101010 : 0xFFFFFFFF;
    }
    static boolean flatHeader;
    /** Design-Seite: false = Farben, true = Aufbau. */
    boolean layoutPage;
    private GuiTheme.Slot themeSlot = GuiTheme.Slot.ACCENT;
    private @Nullable String themeDeleteArmed;

    /** Helligkeit einer Farbe des eigenen Designs. */
    record ThemeValueSlider(GuiTheme.Theme theme, GuiTheme.Slot slot) implements SettingSlider {
        @Override
        public String nameKey() {
            return "arnestyles.tint.brightness";
        }

        @Override
        public String descriptionKey() {
            return "arnestyles.theme.brightness.desc";
        }

        @Override
        public float fraction() {
            return GuiTheme.toHsv(theme.rgb(slot))[2];
        }

        @Override
        public void setFraction(float fraction) {
            float[] hsv = GuiTheme.toHsv(theme.rgb(slot));
            float value = Math.max(0.0f, Math.min(1.0f, fraction));
            GuiTheme.setColor(theme, slot, net.minecraft.util.math.MathHelper.hsvToRgb(hsv[0], hsv[1], value));
        }

        @Override
        public void reset() {
            GuiTheme.setColor(theme, slot, GuiTheme.baseOf(theme).rgb(slot));
            GuiTheme.save(theme);
        }

        @Override
        public String display() {
            return Math.round(fraction() * 100.0f) + "%";
        }
    }

    /** Uebernimmt die Farben des gewaehlten Designs. */
    static void applyTheme() {
        GuiTheme.Theme t = GuiTheme.active();
        C_DIM = t.argb(GuiTheme.Slot.BACKDROP);
        C_PANEL = t.argb(GuiTheme.Slot.PANEL);
        C_EDGE = t.argb(GuiTheme.Slot.EDGE);
        C_HEADER_TOP = t.argb(GuiTheme.Slot.HEADER_TOP);
        C_HEADER_BOTTOM = t.argb(GuiTheme.Slot.HEADER_BOTTOM);
        C_SIDEBAR = t.argb(GuiTheme.Slot.SIDEBAR);
        C_FIELD = t.argb(GuiTheme.Slot.FIELD);
        C_CARD = t.argb(GuiTheme.Slot.CARD);
        C_CARD_HOVER = t.argb(GuiTheme.Slot.CARD_HOVER);
        C_ACCENT = t.argb(GuiTheme.Slot.ACCENT);
        C_ACCENT_SOFT = 0x40000000 | t.rgb(GuiTheme.Slot.ACCENT);
        C_ACCENT2 = t.argb(GuiTheme.Slot.ACCENT2);
        C_TEXT = t.argb(GuiTheme.Slot.TEXT);
        C_MUTED = t.argb(GuiTheme.Slot.MUTED);
        C_OK = t.argb(GuiTheme.Slot.OK);
        C_WARN = t.argb(GuiTheme.Slot.WARN);
        C_DANGER = t.argb(GuiTheme.Slot.DANGER);
        C_OFF = t.argb(GuiTheme.Slot.OFF);
        C_EDGE_HOVER = GuiTheme.mix(C_EDGE, C_ACCENT, 0.35f);
        C_TEXT_SOFT = GuiTheme.mix(C_TEXT, C_MUTED, 0.3f);
        shadow = GuiTheme.toHsv(t.rgb(GuiTheme.Slot.PANEL))[2] < 0.6f;
        corners = GuiLayout.Option.CORNERS.value();
        flatHeader = GuiLayout.Option.HEADER.value() == 1;
        iconSidebar = GuiLayout.Option.SIDEBAR.value() == 1;
        activeStyle = GuiLayout.Option.ACTIVE.value();
        bevel = GuiLayout.Option.BUTTONS.value() == 1;
        switchStyle = GuiLayout.Option.SWITCHES.value();
        inspectorOn = GuiLayout.Option.INSPECTOR.value() == 0;
        bigLayout = GuiLayout.Option.SIZE.value() == 1;
        if (GuiLayout.Option.GLASS.value() == 2) {
            // Leicht durchsichtig: die (von Minecraft verschwommene) Spielwelt bleibt erkennbar, Inhalte gut lesbar
            C_DIM = 0x60000000 | (C_DIM & 0xFFFFFF);
            C_PANEL = 0xD8000000 | (C_PANEL & 0xFFFFFF);
            C_SIDEBAR = 0xC0000000 | (C_SIDEBAR & 0xFFFFFF);
            C_HEADER_TOP = 0xE4000000 | (C_HEADER_TOP & 0xFFFFFF);
            C_HEADER_BOTTOM = 0xE4000000 | (C_HEADER_BOTTOM & 0xFFFFFF);
            C_CARD = 0xE8000000 | (C_CARD & 0xFFFFFF);
        }
        if (GuiLayout.Option.GLASS.value() == 1) {
            // Durchsichtig: Spielwelt scheint durch
            C_DIM = 0x50000000 | (C_DIM & 0xFFFFFF);
            C_PANEL = 0xB0000000 | (C_PANEL & 0xFFFFFF);
            C_SIDEBAR = 0x80000000 | (C_SIDEBAR & 0xFFFFFF);
            C_HEADER_TOP = 0xC8000000 | (C_HEADER_TOP & 0xFFFFFF);
            C_HEADER_BOTTOM = 0xC8000000 | (C_HEADER_BOTTOM & 0xFFFFFF);
            C_CARD = 0xD0000000 | (C_CARD & 0xFFFFFF);
        }
    }

    @Override
    void openThemes() {
        themesOpen = true;
        importOpen = false;
        presetsOpen = false;
        modsOpen = false;
        shadersOpen = false;
        cardScroll = 0;
        themeDeleteArmed = null;
        GuiTheme.reload();
    }

    /** Eine Zeile der Design-Liste: Ueberschrift, Design oder "+ Neues Design". */
    record ThemeRow(int kind, GuiTheme.@Nullable Theme theme, Text label) {
        static final int SECTION = 0;
        static final int THEME = 1;
        static final int NEW = 2;
    }

    private static Text themeName(GuiTheme.Theme theme) {
        return theme.builtIn() ? Text.translatableWithFallback("arnestyles.theme." + theme.id(), theme.name()) : Text.literal(theme.name());
    }

    private static List<ThemeRow> themeRows() {
        List<ThemeRow> rows = new ArrayList<>();
        rows.add(new ThemeRow(ThemeRow.SECTION, null, Text.translatable("arnestyles.theme.section_builtin")));
        for (GuiTheme.Theme theme : GuiTheme.builtIns()) {
            rows.add(new ThemeRow(ThemeRow.THEME, theme, themeName(theme)));
        }
        rows.add(new ThemeRow(ThemeRow.SECTION, null, Text.translatable("arnestyles.theme.section_custom")));
        for (GuiTheme.Theme theme : GuiTheme.custom()) {
            rows.add(new ThemeRow(ThemeRow.THEME, theme, themeName(theme)));
        }
        rows.add(new ThemeRow(ThemeRow.NEW, null, Text.translatable("arnestyles.theme.new")));
        return rows;
    }

    int themeRowCount() {
        return themeRows().size();
    }

    /**
     * Design-Seite. Oben die Groesse, links fertige und eigene Designs, rechts der Editor fuer das eigene Design:
     * Name, alle Farben als Liste, Farbkreis und Helligkeit. Das Menue selbst zeigt jede Aenderung sofort.
     */
    void drawThemes(DrawContext context, int mouseX, int mouseY) {
        int headY = top + HEADER_H + 7;
        drawBigText(context, Text.translatable("arnestyles.gui.themes"), paneX, headY, 1.3f, C_TEXT);
        // Umschalten zwischen Farben und Aufbau
        int px = paneRight;
        for (int k = 1; k >= 0; k--) {
            boolean layoutTab = k == 1;
            Text label = Text.translatable(layoutTab ? "arnestyles.layout.tab.layout" : "arnestyles.layout.tab.colors");
            int pw = this.textRenderer.getWidth(label) + 12;
            int x1 = px - pw;
            boolean selected = layoutPage == layoutTab;
            boolean over = inside(mouseX, mouseY, x1, headY - 2, px, headY + 12);
            roundBordered(context, x1, headY - 2, px, headY + 12, selected || over ? C_ACCENT : C_EDGE, selected ? C_ACCENT : over ? C_CARD_HOVER : C_CARD);
            text(context, label, x1 + 6, headY + 1, selected ? onAccent() : C_TEXT);
            hits.add(new Hit(x1, headY - 2, px, headY + 12, () -> {
                layoutPage = layoutTab;
                cardScroll = 0;
            }));
            px = x1 - 4;
        }
        if (layoutPage) {
            drawLayoutPage(context, mouseX, mouseY);
            return;
        }
        int w = paneRight - paneX;
        int infoY = top + HEADER_H + 26;
        int y0 = top + HEADER_H + 42;
        Text hovered = null;
        if (drawSliderRow(context, SCALE_SLIDER, paneX, y0, w, true, mouseX, mouseY, null)) {
            hovered = Text.translatable(SCALE_SLIDER.descriptionKey());
        }
        if (draggingSlider != null && draggingSlider.slider() == SCALE_SLIDER) {
            hovered = Text.translatable("arnestyles.theme.scale.release");
        }

        int y1 = y0 + ESSENTIAL_ROW_H + 4;
        // Saison-Designs: Weihnachten, Ostern und Halloween automatisch
        String season = GuiTheme.seasonTheme(java.time.LocalDate.now());
        Text seasonLabel = Text.translatable("arnestyles.theme.seasonal");
        drawTintSwitch(context, paneX, y1, w, seasonLabel, ConfigManager.get().seasonalThemes, "arnestyles.theme.seasonal.desc", mouseX, mouseY,
            () -> {
                ConfigManager.get().seasonalThemes = !ConfigManager.get().seasonalThemes;
                ConfigManager.save();
                applyTheme();
            });
        if (inside(mouseX, mouseY, paneX, y1, paneX + w, y1 + ESSENTIAL_ROW_H)) {
            hovered = season != null
                ? Text.translatable("arnestyles.theme.seasonal.now", Text.translatable("arnestyles.theme.season." + season))
                : Text.translatable("arnestyles.theme.seasonal.desc");
        }
        y1 += ESSENTIAL_ROW_H + 2;
        GuiTheme.Theme active = GuiTheme.active();
        int lw = Math.max(130, (w - 8) * 45 / 100);
        int rx = paneX + lw + 8;

        // Links: Liste der Designs
        List<ThemeRow> rows = themeRows();
        int visible = Math.max(1, (cardsBottom - y1 + 2) / ESSENTIAL_ROW_H);
        cardScroll = Math.max(0, Math.min(Math.max(0, rows.size() - visible), cardScroll));
        for (int i = cardScroll; i < Math.min(rows.size(), cardScroll + visible); i++) {
            ThemeRow row = rows.get(i);
            int y = y1 + (i - cardScroll) * ESSENTIAL_ROW_H;
            int y2 = y + ESSENTIAL_ROW_H - 2;
            boolean over = inside(mouseX, mouseY, paneX, y, paneX + lw, y2);
            switch (row.kind()) {
                case ThemeRow.SECTION -> {
                    int textEnd = paneX + 2 + this.textRenderer.getWidth(row.label());
                    text(context, row.label(), paneX + 2, y + 6, C_ACCENT);
                    context.fill(textEnd + 6, y + 10, paneX + lw, y + 11, C_EDGE);
                }
                case ThemeRow.NEW -> {
                    round(context, paneX, y, paneX + lw, y2, over ? C_CARD_HOVER : C_CARD);
                    text(context, this.textRenderer.trimToWidth(row.label().getString(), lw - 12), paneX + 8, y + 5, over ? C_ACCENT : C_TEXT);
                    hits.add(new Hit(paneX, y, paneX + lw, y2, () -> {
                        GuiTheme.createFrom(GuiTheme.active());
                        themeSlot = GuiTheme.Slot.ACCENT;
                    }));
                    if (over) {
                        hovered = Text.translatable("arnestyles.theme.new.desc");
                    }
                }
                default -> {
                    GuiTheme.Theme theme = row.theme();
                    if (theme == null) {
                        continue;
                    }
                    boolean isActive = theme.id().equals(active.id());
                    if (isActive) {
                        drawActive(context, paneX, y, paneX + lw, y2);
                    } else {
                        round(context, paneX, y, paneX + lw, y2, over ? C_CARD_HOVER : C_CARD);
                    }
                    drawThemeSwatches(context, theme, paneX + 6, y + 3);
                    hits.add(new Hit(paneX, y, paneX + lw, y2, () -> {
                        GuiTheme.select(theme.id());
                        themeDeleteArmed = null;
                    }));
                    int nameEnd = paneX + lw - 6;
                    if (!theme.builtIn()) {
                        boolean armed = theme.id().equals(themeDeleteArmed);
                        nameEnd = drawPillRight(context, paneX + lw - 2, y + 2, Text.translatable(armed ? "arnestyles.gui.preset_delete_confirm" : "arnestyles.theme.delete"),
                            armed ? C_DANGER : C_MUTED, mouseX, mouseY, () -> {
                                if (theme.id().equals(themeDeleteArmed)) {
                                    GuiTheme.delete(theme);
                                    themeDeleteArmed = null;
                                } else {
                                    themeDeleteArmed = theme.id();
                                }
                            }) - 4;
                    }
                    if (isActive) {
                        Text tag = Text.translatable("arnestyles.gui.shaders_active");
                        nameEnd -= this.textRenderer.getWidth(tag);
                        text(context, tag, nameEnd, y + 5, C_OK);
                        nameEnd -= 4;
                    }
                    text(context, this.textRenderer.trimToWidth(row.label().getString(), Math.max(10, nameEnd - paneX - 34)), paneX + 32, y + 5, C_TEXT);
                }
            }
        }

        // Rechts: Editor oder Hinweis
        Text editorHover = active.builtIn()
            ? drawThemeHint(context, active, rx, y1, mouseX, mouseY)
            : drawThemeEditor(context, active, rx, y1, mouseX, mouseY);
        if (editorHover != null) {
            hovered = editorHover;
        }

        Text line = hovered != null ? hovered : Text.translatable("arnestyles.theme.info");
        text(context, this.textRenderer.trimToWidth(line.getString(), w), paneX, infoY, C_MUTED);
    }

    /**
     * Aufbau-Seite: links Vorlagen (Farben und Aufbau mit einem Klick), rechts jede Option einzeln.
     * Klick auf eine Option schaltet zum naechsten Wert, die Pfeile gehen vor und zurueck.
     */
    private void drawLayoutPage(DrawContext context, int mouseX, int mouseY) {
        int w = paneRight - paneX;
        int infoY = top + HEADER_H + 26;
        int y0 = top + HEADER_H + 42;
        Text hovered = null;
        if (drawSliderRow(context, SCALE_SLIDER, paneX, y0, w, true, mouseX, mouseY, null)) {
            hovered = Text.translatable(SCALE_SLIDER.descriptionKey());
        }
        int y1 = y0 + ESSENTIAL_ROW_H + 4;
        int lw = Math.max(110, (w - 8) * 40 / 100);
        int rx = paneX + lw + 8;
        int rw = paneRight - rx;

        // Links: Vorlagen
        List<GuiLayout.Template> templates = GuiLayout.TEMPLATES;
        int visible = Math.max(1, (cardsBottom - y1 - 12 + 2) / ESSENTIAL_ROW_H);
        cardScroll = Math.max(0, Math.min(Math.max(0, templates.size() - visible), cardScroll));
        text(context, Text.translatable("arnestyles.layout.templates"), paneX + 2, y1 + 1, C_ACCENT);
        int ly = y1 + 12;
        for (int i = cardScroll; i < Math.min(templates.size(), cardScroll + visible); i++) {
            GuiLayout.Template template = templates.get(i);
            int y = ly + (i - cardScroll) * ESSENTIAL_ROW_H;
            int y2 = y + ESSENTIAL_ROW_H - 2;
            boolean over = inside(mouseX, mouseY, paneX, y, paneX + lw, y2);
            boolean isActive = GuiLayout.matches(template);
            if (isActive) {
                drawActive(context, paneX, y, paneX + lw, y2);
            } else {
                round(context, paneX, y, paneX + lw, y2, over ? C_CARD_HOVER : C_CARD);
            }
            GuiTheme.Theme theme = GuiTheme.builtIns().stream().filter(t -> t.id().equals(template.theme())).findFirst()
                .orElse(GuiTheme.builtIns().get(0));
            drawThemeSwatches(context, theme, paneX + 6, y + 4);
            String letter = String.valueOf((char) ('A' + i));
            text(context, this.textRenderer.trimToWidth(letter + "  " + Text.translatable(template.nameKey()).getString(), lw - 36),
                paneX + 32, y + 5, isActive ? C_TEXT : C_TEXT_SOFT);
            hits.add(new Hit(paneX, y, paneX + lw, y2, () -> GuiLayout.apply(template)));
            if (over) {
                hovered = Text.translatable(template.descriptionKey());
            }
        }

        // Rechts: jede Option einzeln
        text(context, Text.translatable("arnestyles.layout.options"), rx + 2, y1 + 1, C_ACCENT);
        int oy = y1 + 12;
        for (GuiLayout.Option option : GuiLayout.Option.values()) {
            if (oy + ESSENTIAL_ROW_H - 2 > cardsBottom + 1) {
                break;
            }
            int y2 = oy + ESSENTIAL_ROW_H - 2;
            boolean over = inside(mouseX, mouseY, rx, oy, paneRight, y2);
            round(context, rx, oy, paneRight, y2, over ? C_CARD_HOVER : C_CARD);
            hits.add(new Hit(rx, oy, paneRight, y2, () -> option.cycle(1)));
            Text value = Text.translatable(option.valueKey());
            int nx = drawPillRight(context, paneRight - 2, oy + 2, Text.literal(">"), C_TEXT, mouseX, mouseY, () -> option.cycle(1));
            int vw2 = this.textRenderer.getWidth(value);
            text(context, value, nx - 4 - vw2, oy + 5, C_ACCENT);
            int bx = drawPillRight(context, nx - 8 - vw2, oy + 2, Text.literal("<"), C_TEXT, mouseX, mouseY, () -> option.cycle(-1));
            text(context, this.textRenderer.trimToWidth(Text.translatable(option.nameKey()).getString(), Math.max(0, bx - rx - 10)),
                rx + 6, oy + 5, C_TEXT);
            if (over) {
                hovered = Text.translatable(option.descriptionKey());
            }
            oy += ESSENTIAL_ROW_H;
        }
        if (rw < 120 && hovered == null) {
            hovered = Text.translatable("arnestyles.layout.small");
        }
        Text line = hovered != null ? hovered : Text.translatable("arnestyles.layout.info");
        text(context, this.textRenderer.trimToWidth(line.getString(), w), paneX, infoY, C_MUTED);
    }

    /** Vier kleine Farbfelder als Vorschau eines Designs (Kopfzeile, Fenster, Akzent, Text). */
    static void drawThemeSwatches(DrawContext context, GuiTheme.Theme theme, int x, int y) {
        GuiTheme.Slot[] slots = {GuiTheme.Slot.HEADER_TOP, GuiTheme.Slot.PANEL, GuiTheme.Slot.ACCENT, GuiTheme.Slot.TEXT};
        context.fill(x - 1, y - 1, x + slots.length * 5 + 1, y + 11, 0xFF000000);
        for (int i = 0; i < slots.length; i++) {
            context.fill(x + i * 5, y, x + i * 5 + 5, y + 10, 0xFF000000 | theme.rgb(slots[i]));
        }
    }

    /** Fertiges Design gewaehlt: kurze Erklaerung und ein Knopf zum Kopieren. */
    private @Nullable Text drawThemeHint(DrawContext context, GuiTheme.Theme active, int x, int y, int mouseX, int mouseY) {
        int w = paneRight - x;
        round(context, x, y, paneRight, cardsBottom, C_CARD);
        int ty = y + 6;
        for (OrderedText line : this.textRenderer.wrapLines(Text.translatable("arnestyles.theme.builtin_hint", themeName(active)), w - 12)) {
            if (ty + 9 > cardsBottom - 20) {
                break;
            }
            text(context, line, x + 6, ty, C_TEXT_SOFT);
            ty += 10;
        }
        ty += 3;
        // Knopf vor dem Farb-Raster, damit er auch in kleinen Fenstern zu sehen ist
        Text copy = Text.translatable("arnestyles.theme.copy");
        int pillW = this.textRenderer.getWidth(copy) + 12;
        drawPillRight(context, x + 6 + pillW, ty, copy, C_ACCENT, mouseX, mouseY, () -> {
            GuiTheme.createFrom(GuiTheme.active());
            themeSlot = GuiTheme.Slot.ACCENT;
        });
        boolean overCopy = inside(mouseX, mouseY, x + 6, ty, x + 6 + pillW, ty + 14);
        ty += 20;
        // Alle Farben des Designs als Raster (so viel wie hineinpasst)
        GuiTheme.Slot[] slots = GuiTheme.Slot.values();
        int cell = 12;
        int perRow = Math.max(1, (w - 12) / cell);
        for (int i = 0; i < slots.length; i++) {
            int sx = x + 6 + (i % perRow) * cell;
            int sy = ty + (i / perRow) * cell;
            if (sy + 10 > cardsBottom - 2) {
                break;
            }
            context.fill(sx, sy, sx + 10, sy + 10, 0xFF000000);
            context.fill(sx + 1, sy + 1, sx + 9, sy + 9, 0xFF000000 | active.rgb(slots[i]));
        }
        return overCopy ? Text.translatable("arnestyles.theme.new.desc") : null;
    }

    /**
     * Editor fuer das eigene Design: Name, darunter Farbkreis mit Helligkeit und Zuruecksetzen,
     * darunter alle Farben. Bei wenig Platz bekommt die Farbliste mehr Spalten und zeigt nur noch Farbfelder.
     */
    private @Nullable Text drawThemeEditor(DrawContext context, GuiTheme.Theme theme, int x, int y, int mouseX, int mouseY) {
        Text hovered = null;
        int w = paneRight - x;

        // Name (einfach lostippen)
        roundBordered(context, x, y, paneRight, y + 16, C_ACCENT, C_FIELD);
        boolean cursor = (System.currentTimeMillis() / 500L) % 2L == 0L;
        String name = this.textRenderer.trimToWidth(theme.name(), w - 16);
        text(context, cursor ? name + "_" : name, x + 6, y + 4, C_TEXT);
        if (inside(mouseX, mouseY, x, y, paneRight, y + 16)) {
            hovered = Text.translatable("arnestyles.theme.name.desc");
        }
        y += 20;

        // Farbkreis und Helligkeit fuer die gewaehlte Farbe
        GuiTheme.Slot slot = themeSlot;
        float[] hsv = GuiTheme.toHsv(theme.rgb(slot));
        int wheelSize = 2 * ESSENTIAL_ROW_H;
        wheelX = x;
        wheelY = y;
        wheelD = wheelSize;
        drawWheel(context, hsv[0], hsv[1], Math.max(0.3f, hsv[2]), true);
        wheelApply = (hue, saturation) -> {
            float value = GuiTheme.toHsv(theme.rgb(slot))[2];
            // Aus Schwarz heraus wuerde man sonst keine Farbe sehen
            GuiTheme.setColor(theme, slot, net.minecraft.util.math.MathHelper.hsvToRgb(hue, saturation, value < 0.08f ? 0.8f : value));
        };
        int cx = x + wheelSize + 6;
        int cw = paneRight - cx;
        if (drawSliderRow(context, new ThemeValueSlider(theme, slot), cx, y, cw, true, mouseX, mouseY, null)) {
            hovered = Text.translatable("arnestyles.theme.brightness.desc");
        }
        int ry = y + ESSENTIAL_ROW_H + 2;
        round(context, cx, ry + 1, cx + 14, ry + 13, C_EDGE);
        round(context, cx + 1, ry + 2, cx + 13, ry + 12, 0xFF000000 | theme.rgb(slot));
        String slotLabel = String.format(Locale.ROOT, "#%06X  ", theme.rgb(slot)) + Text.translatable("arnestyles.theme.slot." + slot.key()).getString();
        int resetX = drawPillRight(context, paneRight, ry, Text.translatable("arnestyles.customize.reset"), C_MUTED, mouseX, mouseY, () -> {
            GuiTheme.setColor(theme, slot, GuiTheme.baseOf(theme).rgb(slot));
            GuiTheme.save(theme);
        });
        text(context, this.textRenderer.trimToWidth(slotLabel, Math.max(0, resetX - cx - 22)), cx + 18, ry + 4, C_TEXT_SOFT);
        if (inside(mouseX, mouseY, wheelX, wheelY, wheelX + wheelD, wheelY + wheelD)) {
            hovered = Text.translatable("arnestyles.theme.wheel.desc");
        }
        y += wheelSize + 4;

        // Alle Farben
        GuiTheme.Slot[] slots = GuiTheme.Slot.values();
        int cellH = 14;
        int rowsFit = Math.max(1, (cardsBottom - y) / cellH);
        int cols = Math.max(w >= 230 ? 3 : 2, (slots.length + rowsFit - 1) / rowsFit);
        int cellW = w / cols;
        boolean names = cellW >= 64;
        for (int i = 0; i < slots.length; i++) {
            GuiTheme.Slot s = slots[i];
            int sx = x + (i % cols) * cellW;
            int sy = y + (i / cols) * cellH;
            boolean selected = s == themeSlot;
            boolean over = inside(mouseX, mouseY, sx, sy, sx + cellW - 2, sy + cellH - 1);
            if (selected || over) {
                roundBordered(context, sx, sy, sx + cellW - 2, sy + cellH - 1, selected ? C_ACCENT : C_EDGE_HOVER, selected ? C_ACCENT_SOFT : C_CARD_HOVER);
            }
            context.fill(sx + 2, sy + 2, sx + 12, sy + 12, 0xFF000000);
            context.fill(sx + 3, sy + 3, sx + 11, sy + 11, 0xFF000000 | theme.rgb(s));
            Text slotName = Text.translatable("arnestyles.theme.slot." + s.key());
            if (names) {
                text(context, this.textRenderer.trimToWidth(slotName.getString(), cellW - 18), sx + 15, sy + 3, selected ? C_TEXT : C_TEXT_SOFT);
            }
            hits.add(new Hit(sx, sy, sx + cellW - 2, sy + cellH - 1, () -> themeSlot = s));
            if (over) {
                hovered = Text.literal(slotName.getString() + ": " + Text.translatable("arnestyles.theme.slot." + s.key() + ".desc").getString());
            }
        }
        return hovered;
    }

    StylesThemesPage(@Nullable Screen parent) {
        super(parent);
    }
}

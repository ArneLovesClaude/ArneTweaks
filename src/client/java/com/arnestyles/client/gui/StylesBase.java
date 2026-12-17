package com.arnestyles.client.gui;

import com.arnestyles.client.config.ConfigManager;
import com.arnestyles.client.config.StyleCategory;
import com.arnestyles.client.essentials.SettingSlider;
import com.arnestyles.client.mods.PerformanceSettings;
import com.arnestyles.client.style.PreviewTextures;
import com.arnestyles.client.style.StyleDefinition;
import com.arnestyles.client.style.TintSlider;
import com.arnestyles.client.style.TintedTextures;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import org.jspecify.annotations.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * Grundlage des Styles-Menues: Farben, Masse, gemeinsamer Zustand und Zeichen-Helfer,
 * die von allen Teilen des Menues genutzt werden.
 * Teil von {@link StylesScreen}; aufgeteilt, damit die Datei uebersichtlich bleibt.
 */
abstract class StylesBase extends Screen {
    // Farben (dunkles Design mit violettem Akzent)
    static int C_DIM = 0xC0080A10;
    static int C_PANEL = 0xF5121420;
    static int C_EDGE = 0xFF2A2E45;
    static int C_HEADER_TOP = 0xFF1D2036;
    static int C_HEADER_BOTTOM = 0xFF141727;
    static int C_SIDEBAR = 0xFF0E1019;
    static int C_FIELD = 0xFF0B0D15;
    static int C_CARD = 0xFF1A1D2B;
    static int C_CARD_HOVER = 0xFF242842;
    static int C_ACCENT = 0xFF8B5CF6;
    /** Zweiter Akzent (Violett im Arne-Tweaks-Design): Texturen, Auswahl, kreative Bereiche. */
    static int C_ACCENT2 = 0xFFA66AFF;
    static int C_ACCENT_SOFT = 0x408B5CF6;
    static int C_TEXT = 0xFFEDEFF7;
    static int C_MUTED = 0xFF8A90A8;
    static final int C_MOD_BLOCKED = 0xFFE07A5F;
    static int C_OK = 0xFF4ADE80;
    static int C_WARN = 0xFFFBBF24;
    static int C_DANGER = 0xFFF87171;
    static int C_OFF = 0xFF3A3F58;
    /** Rand unter der Maus und etwas gedaempfter Text (aus dem Design gemischt). */
    static int C_EDGE_HOVER = 0xFF3C4266;
    static int C_TEXT_SOFT = 0xFFC9CDE0;

    static final int HEADER_H = 50;
    /** Spielmodus-Leiste in der Kopfzeile (Abstand von oben und Hoehe). */
    static final int TAB_Y = 29;
    static final int TAB_H = 18;
    static final String KEY_OTHER_TAB = "T:OTHER";
    static final String KEY_CUSTOMIZE_TAB = "T:CUSTOMIZE";
    static final int FOOTER_H = 20;
    private static final int LIST_WIDTH_FULL = 128;
    private static final int LIST_WIDTH_ICONS = 32;
    /** Breite der Seitenleiste (schmal, wenn nur Symbole). */
    int LIST_WIDTH = LIST_WIDTH_FULL;
    static final int ROW_HEIGHT = 18;
    private static final int CARD_W = 84;
    static final int PREVIEW = 68;
    static final int CARD_H = PREVIEW + 30;
    static final int CARD_GAP = 6;
    static final int ESSENTIAL_ROW_H = 20;
    /** Zeilen der FPS-Einstellungen: Profile, Regler-Zeilen, dann je zwei Schalter. */
    static final int PERFORMANCE_LINES = 1 + (PerformanceSettings.sliders().size() + 1) / 2
        + (PerformanceSettings.Toggle.values().length + 1) / 2;
    static final int MAX_SEARCH_LENGTH = 16;
    static final long INPUT_GRACE_MS = 150L;
    static final float FIRE_STEP = 0.05f;

    /** Klickbare Flaeche, wird bei jedem Zeichnen neu gesammelt. */
    record Hit(int x1, int y1, int x2, int y2, Runnable action) {
    }

    /** Klickbarer Regler, wird bei jedem Zeichnen neu gesammelt. */
    record SliderHit(int x1, int y1, int x2, int y2, int barX1, int barX2, SettingSlider slider) {
    }

    private final StyleCategory[] allCategories = StyleCategory.values();
    final List<Hit> hits = new ArrayList<>();
    final List<SliderHit> sliderHits = new ArrayList<>();
    @Nullable SliderHit draggingSlider;

    StyleCategory current;
    /** true, wenn rechts die Presets-Seite offen ist. */
    boolean presetsOpen;
    /** true, wenn rechts die Mods-Seite offen ist. */
    boolean modsOpen;
    /** true, wenn rechts die Shader-Seite offen ist. */
    boolean shadersOpen;
    /** true, wenn rechts die Design-Seite (Farben und Groesse des Menues) offen ist. */
    boolean themesOpen;
    /** true, wenn rechts die Pack-Import-Seite offen ist. */
    boolean importOpen;
    /** Bildschirm, zu dem beim Schliessen zurueckgekehrt wird (Mod Menu, Optionen). */
    final @Nullable Screen parent;
    /** true, wenn sich Texturen geaendert haben und beim Schliessen neu geladen werden muss. */
    boolean dirty;

    int left;
    int top;
    int right;
    int bottom;
    int listTop;
    int rowsVisible;
    int paneX;
    int paneRight;
    int cardsTop;
    int cardsBottom;
    int columns;
    int cardRows;
    /** Kartenbreite (fuellt die Zeile). */
    int cardW = CARD_W;
    /** Linke Kante der Inspector-Spalte (= right, wenn sie aus ist). */
    int inspectorX;
    /** Aenderungen seit dem letzten Uebernehmen (fuer den Apply-Knopf). */
    int pendingChanges;

    StyleCategory parseCategory(String name) {
        for (StyleCategory category : allCategories) {
            if (category.name().equals(name)) {
                return category;
            }
        }
        return StyleCategory.CRYSTAL;
    }

    void computeLayout() {
        updateScale();
        LIST_WIDTH = iconSidebar ? LIST_WIDTH_ICONS : LIST_WIDTH_FULL;
        int panelW = Math.min(vw - 16, bigLayout ? 1000 : 600);
        int panelH = Math.min(vh - 16, bigLayout ? 560 : 362);
        this.left = (vw - panelW) / 2;
        this.top = (vh - panelH) / 2;
        this.right = left + panelW;
        this.bottom = top + panelH;
        this.listTop = top + HEADER_H + (iconSidebar ? 6 : 26);
        this.rowsVisible = Math.max(1, (bottom - FOOTER_H - 4 - listTop) / ROW_HEIGHT);
        this.paneX = left + LIST_WIDTH + 12;
        int inspectorW = !inspectorOn ? 0 : panelW >= 760 ? 172 : panelW >= 520 ? 132 : 0;
        this.inspectorX = right - inspectorW;
        this.paneRight = right - 10 - inspectorW;
        boolean stylePage = !presetsOpen && !modsOpen && !shadersOpen && !themesOpen && !importOpen;
        int extraRows = !stylePage || KEY_CUSTOMIZE_TAB.equals(ConfigManager.get().activeTab) ? 0 : current == StyleCategory.SOUNDS ? 22 : current == StyleCategory.ORES ? 66
            : TintedTextures.supports(current) ? 44 : 0;
        this.cardsTop = top + HEADER_H + 44 + extraRows;
        this.cardsBottom = bottom - FOOTER_H - 4;
        this.columns = Math.max(1, (paneRight - paneX + CARD_GAP) / (CARD_W + CARD_GAP));
        // Karten so breit machen, dass sie die Zeile fuellen (hoechstens etwas breiter als normal)
        this.cardW = Math.min(CARD_W + 24, Math.max(CARD_W, (paneRight - paneX + CARD_GAP) / columns - CARD_GAP));
        this.cardRows = Math.max(1, (cardsBottom - cardsTop + CARD_GAP) / (CARD_H + CARD_GAP));
    }

    static boolean inside(double x, double y, int x1, int y1, int x2, int y2) {
        return x >= x1 && x < x2 && y >= y1 && y < y2;
    }

    // ---- Zeichen-Bausteine ----

    /** Rechteck mit abgeschnittenen Ecken (wirkt abgerundet). Eckig oder sehr rund je nach Aufbau. */
    static void round(DrawContext context, int x1, int y1, int x2, int y2, int color) {
        if (corners == 1) {
            context.fill(x1, y1, x2, y2, color);
            return;
        }
        if (corners == 2 && x2 - x1 >= 6 && y2 - y1 >= 6) {
            context.fill(x1 + 2, y1, x2 - 2, y2, color);
            context.fill(x1 + 1, y1 + 1, x1 + 2, y2 - 1, color);
            context.fill(x2 - 2, y1 + 1, x2 - 1, y2 - 1, color);
            context.fill(x1, y1 + 2, x1 + 1, y2 - 2, color);
            context.fill(x2 - 1, y1 + 2, x2, y2 - 2, color);
            return;
        }
        context.fill(x1 + 1, y1, x2 - 1, y2, color);
        context.fill(x1, y1 + 1, x1 + 1, y2 - 1, color);
        context.fill(x2 - 1, y1 + 1, x2, y2 - 1, color);
    }

    /** Abgerundete Flaeche mit 1-Pixel-Rand. Bei Minecraft-Knoepfen mit heller Kante oben links und dunkler unten rechts. */
    static void roundBordered(DrawContext context, int x1, int y1, int x2, int y2, int border, int fill) {
        if (bevel && x2 - x1 >= 8 && y2 - y1 >= 8) {
            // Nur der Rahmen in der Randfarbe, damit eine halb durchsichtige Fuellung nicht eingefaerbt wird
            context.fill(x1, y1, x2, y1 + 1, border);
            context.fill(x1, y2 - 1, x2, y2, border);
            context.fill(x1, y1 + 1, x1 + 1, y2 - 1, border);
            context.fill(x2 - 1, y1 + 1, x2, y2 - 1, border);
            context.fill(x1 + 1, y1 + 1, x2 - 1, y2 - 1, fill);
            int light = GuiTheme.mix(fill, 0xFFFFFFFF, 0.3f);
            int dark = GuiTheme.mix(fill, 0xFF000000, 0.35f);
            context.fill(x1 + 1, y1 + 1, x2 - 1, y1 + 2, light);
            context.fill(x1 + 1, y1 + 1, x1 + 2, y2 - 1, light);
            context.fill(x1 + 1, y2 - 2, x2 - 1, y2 - 1, dark);
            context.fill(x2 - 2, y1 + 2, x2 - 1, y2 - 1, dark);
            return;
        }
        round(context, x1, y1, x2, y2, border);
        round(context, x1 + 1, y1 + 1, x2 - 1, y2 - 1, fill);
    }

    /** Kleiner Kippschalter (22x11), je nach Aufbau als Schalter, AN/AUS-Text oder Kaestchen. */
    void drawSwitch(DrawContext context, int x, int y, boolean on, boolean dimmed) {
        int track = on ? (dimmed ? C_WARN : C_OK) : C_OFF;
        if (switchStyle == 1) {
            Text label = Text.translatable(on ? "arnestyles.layout.on" : "arnestyles.layout.off");
            int tw = this.textRenderer.getWidth(label);
            text(context, label, x + 22 - tw, y + 2, on ? track : C_MUTED);
            return;
        }
        if (switchStyle == 2) {
            int bx = x + 11;
            roundBordered(context, bx, y, bx + 11, y + 11, on ? track : C_OFF, on ? track : C_FIELD);
            if (on) {
                // Haekchen
                int c = 0xFF000000 | (GuiTheme.toHsv(track & 0xFFFFFF)[2] > 0.6f ? 0x101010 : 0xFFFFFF);
                context.fill(bx + 2, y + 5, bx + 4, y + 7, c);
                context.fill(bx + 4, y + 7, bx + 5, y + 8, c);
                context.fill(bx + 5, y + 6, bx + 6, y + 7, c);
                context.fill(bx + 6, y + 5, bx + 7, y + 6, c);
                context.fill(bx + 7, y + 4, bx + 8, y + 5, c);
                context.fill(bx + 8, y + 3, bx + 9, y + 4, c);
            }
            return;
        }
        drawClassicSwitch(context, x, y, track);
    }

    /** Schiebeschalter, unabhaengig vom Aufbau (Hauptschalter in der Kopfzeile). */
    static void drawClassicSwitch(DrawContext context, int x, int y, int track) {
        boolean on = track != C_OFF;
        round(context, x, y, x + 22, y + 11, track);
        int knobX = on ? x + 12 : x + 2;
        round(context, knobX, y + 2, knobX + 8, y + 9, C_TEXT);
    }

    /** Name eines Eintrags der Seitenleiste (nur Symbole: als Schild, wenn die Maus drauf ist). */
    void sideLabel(DrawContext context, Text label, int x, int y, boolean hovered) {
        if (iconSidebar) {
            if (hovered) {
                sideTip = label;
                sideTipY = y;
            }
        } else {
            text(context, label, x, y + 4, C_TEXT);
        }
    }

    /** Pillen-Knopf, rechte Kante bei x2. Gibt die linke Kante zurueck. */
    int drawPillRight(DrawContext context, int x2, int y, Text label, int color, int mouseX, int mouseY, Runnable action) {
        int x1 = x2 - this.textRenderer.getWidth(label) - 12;
        int y2 = y + 14;
        boolean hovered = inside(mouseX, mouseY, x1, y, x2, y2);
        roundBordered(context, x1, y, x2, y2, hovered ? C_ACCENT : C_EDGE, hovered ? C_CARD_HOVER : C_CARD);
        text(context, label, x1 + 6, y + 3, color);
        hits.add(new Hit(x1, y, x2, y2, action));
        return x1;
    }

    /** Text in groesserer Schrift. */
    void drawBigText(DrawContext context, Text text, int x, int y, float scale, int color) {
        context.getMatrices().pushMatrix();
        context.getMatrices().translate(x, y);
        context.getMatrices().scale(scale, scale);
        text(context, text, 0, 0, color);
        context.getMatrices().popMatrix();
    }

    // ---- Gemeinsame Bausteine ----

    /** Regler-Zeile (Name, Balken, Wert). Gibt true zurueck, wenn die Maus darueber ist. */
    boolean drawSliderRow(DrawContext context, SettingSlider slider, int x, int y, int w, boolean active, int mouseX, int mouseY,
                                  @Nullable Text label) {
        int y2 = y + ESSENTIAL_ROW_H - 2;
        boolean hovered = inside(mouseX, mouseY, x, y, x + w, y2);
        round(context, x, y, x + w, y2, hovered ? C_CARD_HOVER : C_CARD);
        String value = slider.display();
        int valueW = this.textRenderer.getWidth("200%");
        int barX1 = x + Math.max(96, w * 46 / 100);
        int barX2 = x + w - valueW - 12;
        Text name = label != null ? label : Text.translatable(slider.nameKey());
        text(context, this.textRenderer.trimToWidth(name.getString(), barX1 - x - 14), x + 8, y + 5, C_TEXT);
        int barY = y + 7;
        round(context, barX1, barY, barX2, barY + 4, C_FIELD);
        int knob = barX1 + Math.round((barX2 - barX1) * Math.max(0.0f, Math.min(1.0f, slider.fraction())));
        if (knob > barX1 + 1) {
            round(context, barX1, barY, knob, barY + 4, active ? C_ACCENT : C_OFF);
        }
        round(context, knob - 3, y + 3, knob + 3, y2 - 3, C_TEXT);
        text(context, value, x + w - this.textRenderer.getWidth(value) - 6, y + 5, active ? C_TEXT : C_MUTED);
        sliderHits.add(new SliderHit(barX1 - 4, y, barX2 + 4, y2, barX1, barX2, slider));
        return hovered;
    }
    /** Groesse des Menues: wird erst nach dem Loslassen des Reglers uebernommen, sonst springt alles unter der Maus weg. */
    float scale = 1.0f;
    /** Breite und Hoehe in Menue-Pixeln (Fenster geteilt durch scale). */
    int vw = 1;
    int vh = 1;
    /** Textschatten nur bei dunklen Designs, auf hellem Grund verschmiert er die Schrift. */
    static boolean shadow = true;
    /** Aufbau (aus GuiLayout, bei jedem Zeichnen uebernommen). */
    static int corners;
    static boolean iconSidebar;
    static boolean bevel;
    static int switchStyle;
    /** Inspector rechts an, grosses Dashboard-Fenster. */
    static boolean inspectorOn = true;
    static boolean bigLayout;
    /** Name des Seitenleisten-Eintrags unter der Maus, wenn nur Symbole zu sehen sind. */
    @Nullable Text sideTip;
    int sideTipY;

    /** Regler fuer die Groesse des ganzen Menues (50 bis 150 %). */
    static final SettingSlider SCALE_SLIDER = new SettingSlider() {
        @Override
        public String nameKey() {
            return "arnestyles.theme.scale";
        }

        @Override
        public String descriptionKey() {
            return "arnestyles.theme.scale.desc";
        }

        @Override
        public float fraction() {
            return (ConfigManager.get().guiScale - 0.5f) / 1.0f;
        }

        @Override
        public void setFraction(float fraction) {
            float value = 0.5f + Math.max(0.0f, Math.min(1.0f, fraction));
            ConfigManager.get().guiScale = Math.round(value * 20.0f) / 20.0f;
        }

        @Override
        public void reset() {
            ConfigManager.get().guiScale = 1.0f;
        }

        @Override
        public String display() {
            return Math.round(ConfigManager.get().guiScale * 100.0f) + "%";
        }
    };

    private void updateScale() {
        if (draggingSlider == null || draggingSlider.slider() != SCALE_SLIDER) {
            float wanted = ConfigManager.get().guiScale;
            if (bigLayout && this.client != null) {
                // Dashboard: eigene, scharfe Pixelgroesse (ganzzahlig), damit bei 1920x1080 ein grosses Fenster mit
                // kleiner Schrift entsteht, unabhaengig von der GUI-Groesse von Minecraft
                var window = this.client.getWindow();
                int eff = Math.max(1, Math.min(window.getFramebufferWidth() / 960, window.getFramebufferHeight() / 540));
                wanted *= eff / (float) window.getScaleFactor();
            } else if (inspectorOn && wanted <= 1.0f && this.client != null) {
                // Normales Fenster mit Live-Vorschau: so weit verkleinern (scharf, ganzzahlig), dass 600 Pixel Breite passen
                var window = this.client.getWindow();
                int eff = Math.max(1, Math.min(window.getFramebufferWidth() / 616, window.getFramebufferHeight() / 378));
                wanted = Math.min(wanted, eff / (float) window.getScaleFactor());
            }
            if (wanted > 1.0f) {
                // Nie so gross, dass das Menue nicht mehr ins Fenster passt
                wanted = Math.max(1.0f, Math.min(wanted, Math.min(this.width / 360.0f, this.height / 240.0f)));
            }
            scale = wanted;
        }
        vw = Math.max(1, (int) Math.floor(this.width / scale));
        vh = Math.max(1, (int) Math.floor(this.height / scale));
    }

    void text(DrawContext context, Text value, int x, int y, int color) {
        context.drawText(this.textRenderer, value, x, y, color, shadow);
    }

    void text(DrawContext context, String value, int x, int y, int color) {
        context.drawText(this.textRenderer, value, x, y, color, shadow);
    }

    void text(DrawContext context, OrderedText value, int x, int y, int color) {
        context.drawText(this.textRenderer, value, x, y, color, shadow);
    }

    void markDirty() {
        dirty = true;
        pendingChanges++;
    }

    /** Laedt geaenderte Texturen sofort (statt erst beim Schliessen). */
    void applyChanges() {
        PerformanceSettings.flush();
        if (dirty && this.client != null) {
            dirty = false;
            PreviewTextures.clear();
            this.client.reloadResources();
        }
        pendingChanges = 0;
    }

    StylesBase(@Nullable Screen parent) {
        super(Text.translatable("arnestyles.gui.title"));
        this.parent = parent;
    }

    // ---- In spaeteren Teilen definiert, aber schon hier gebraucht ----

    abstract void toggleCurrent();
    abstract void chooseStyle(StyleDefinition style);
    abstract void toggleEssential(String key, boolean needsReload);
    abstract void openChild(net.minecraft.client.gui.screen.Screen child);
    abstract void openFolder();
    abstract void drawScrollMarkers(DrawContext context);
    abstract void drawTintSwitch(DrawContext context, int x, int y, int w, Text label, boolean on, String descKey, int mouseX, int mouseY, Runnable toggle);
    abstract void drawTintSlider(DrawContext context, TintSlider slider, int x, int y, int w, boolean active, int mouseX, int mouseY);
    abstract void openShaders();
    abstract void openThemes();
    abstract void openImport();
    abstract void openMods();
    abstract void openPresets();
}

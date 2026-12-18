package com.arnestyles.client.gui;

import com.arnestyles.client.config.ArneStylesConfig;
import com.arnestyles.client.config.ConfigManager;
import com.arnestyles.client.config.PresetManager;
import com.arnestyles.client.config.StyleCategory;
import com.arnestyles.client.mods.PerformanceSettings;
import com.arnestyles.client.mods.ShaderPacks;
import com.arnestyles.client.style.CloudStyles;
import com.arnestyles.client.style.PackImporter;
import com.arnestyles.client.style.PreviewTextures;
import com.arnestyles.client.style.StyleDefinition;
import com.arnestyles.client.style.StyleRegistry;
import com.arnestyles.client.style.TintSlider;
import com.arnestyles.client.style.TintedTextures;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
import java.nio.file.Files;
import java.util.List;

/**
 * Styles-Menue: oben Titel und Hauptschalter, links die Kategorien mit Suche,
 * rechts die Styles als Karten mit Live-Vorschau (bzw. Regler und Schalter bei Essentials).
 * Aenderungen an Texturen werden beim Schliessen des Menues geladen.
 */
public class StylesScreen extends StylesCategoryPage {
    private final long openedAt = System.currentTimeMillis();
    private boolean wheelDragging;
    private boolean resetArmed;
    /** Ein Unterfenster (Zeichen-Editor) ist offen: beim Wechsel dorthin nicht neu laden. */
    private boolean childOpen;
    /** Statisch: Ist ein Download fertig geworden, waehrend das Menue zu war, werden die Caches beim Oeffnen erneuert. */
    private static int cloudGeneration = CloudStyles.generation();
    private static @Nullable String versionText;

    public StylesScreen() {
        this(null);
    }

    /** Mit Eltern-Bildschirm (z. B. Mod Menu oder Optionen): Schliessen kehrt dorthin zurueck. */
    public StylesScreen(@Nullable Screen parent) {
        super(parent);
        this.current = parseCategory(ConfigManager.get().activeCategory);
        revealCurrent();
        CloudStyles.request(current);
    }

    /**
     * Beim Spielstart aufrufen: rechnet die Datei-Arbeit fuer die Vorschauen im Hintergrund vor (zuerst die zuletzt
     * offene Kategorie), damit das erste Oeffnen des Menues nicht haengt.
     */
    public static void preload() {
        StyleCategory active = null;
        for (StyleCategory category : StyleCategory.values()) {
            if (category.name().equals(ConfigManager.get().activeCategory)) {
                active = category;
            }
        }
        if (active != null) {
            preloadUniquePreviews(active, false);
        }
        for (StyleCategory category : StyleCategory.values()) {
            preloadUniquePreviews(category, false);
        }
    }

    @Override
    public void close() {
        if (this.client != null) {
            this.client.setScreen(parent);
        }
    }

    @Override
    protected void init() {
        super.init();
        // Erst hier ist die Fenstergroesse bekannt: Seitenleiste zur aktuellen Kategorie scrollen.
        ensureCategoryVisible();
    }

    /** Unterfenster oeffnen, ohne dass dieses Menue dabei neu laedt. */
    @Override
    void openChild(net.minecraft.client.gui.screen.Screen child) {
        if (this.client == null) {
            return;
        }
        childOpen = true;
        this.client.setScreen(child);
        childOpen = false;
    }

    /** Nach dem Speichern einer Zeichnung: neuen Style einlesen, waehlen und im Customize-Tab zeigen. */
    void drawingSaved(StyleCategory category, String id, String asset) {
        reloadStyles();
        current = category;
        List<StyleDefinition> styles = StyleRegistry.getStyles(category);
        for (int i = 0; i < styles.size(); i++) {
            if (styles.get(i).id().equals(id)) {
                chooseStyle(styles.get(i));
                customizeCategory = category;
                customizeStyle = i;
                customizeAsset = asset;
                break;
            }
        }
        markDirty();
    }

    private void reloadStyles() {
        CloudStyles.retry(current);
        StyleRegistry.reload();
        PreviewTextures.clear();
        clearPreviewCaches();
        cardScroll = 0;
        markDirty();
    }

    @Override
    void openFolder() {
        if (importOpen) {
            try {
                Files.createDirectories(PackImporter.importDir());
            } catch (java.io.IOException e) {
                // Ordner oeffnen klappt dann eben nicht
            }
            Util.getOperatingSystem().open(PackImporter.importDir());
            return;
        }
        if (themesOpen) {
            try {
                Files.createDirectories(GuiTheme.dir());
            } catch (java.io.IOException e) {
                // Ordner oeffnen klappt dann eben nicht
            }
            Util.getOperatingSystem().open(GuiTheme.dir());
            return;
        }
        if (shadersOpen) {
            ShaderPacks.ensureDir();
            Util.getOperatingSystem().open(ShaderPacks.dir());
            return;
        }
        StyleRegistry.reload();
        Util.getOperatingSystem().open(StyleRegistry.categoryDir(current));
    }

    // ---- Eingabe ----

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.key();
        if (hexEditKey != null) {
            if (key == GLFW.GLFW_KEY_BACKSPACE) {
                if (hexBuffer.length() > 0) {
                    hexBuffer.setLength(hexBuffer.length() - 1);
                }
            } else if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                applyHex();
            } else if (key == GLFW.GLFW_KEY_ESCAPE) {
                hexEditKey = null;
                hexBuffer.setLength(0);
            }
            return true;
        }
        if (modsOpen && key == GLFW.GLFW_KEY_ESCAPE && modSearching()) {
            modSearch.setLength(0);
            modFilter = 0;
            cardScroll = 0;
            return true;
        }
        if (modsOpen && key == GLFW.GLFW_KEY_BACKSPACE) {
            if (modSearch.length() > 0) {
                modSearch.setLength(modSearch.offsetByCodePoints(modSearch.length(), -1));
                cardScroll = 0;
            }
            return true;
        }

        if (key == GLFW.GLFW_KEY_DELETE) {
            if (resetArmed) {
                ConfigManager.resetToDefaults();
                search.setLength(0);
                listScroll = 0;
                cardScroll = 0;
                current = parseCategory(ConfigManager.get().activeCategory);
                resetArmed = false;
                markDirty();
            } else {
                resetArmed = true;
            }
            return true;
        }
        resetArmed = false;

        if (themesOpen && key == GLFW.GLFW_KEY_BACKSPACE && !GuiTheme.active().builtIn()) {
            GuiTheme.Theme theme = GuiTheme.active();
            String name = theme.name();
            if (!name.isEmpty()) {
                GuiTheme.rename(theme, name.substring(0, name.offsetByCodePoints(name.length(), -1)));
            }
            return true;
        }
        if (presetsOpen && (key == GLFW.GLFW_KEY_BACKSPACE || key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER)) {
            if (key == GLFW.GLFW_KEY_BACKSPACE) {
                if (presetName.length() > 0) {
                    presetName.setLength(presetName.offsetByCodePoints(presetName.length(), -1));
                }
            } else {
                savePreset();
            }
            return true;
        }
        switch (key) {
            case GLFW.GLFW_KEY_BACKSPACE -> {
                if (search.length() > 0) {
                    search.setLength(search.offsetByCodePoints(search.length(), -1));
                    onSearchChanged();
                }
                return true;
            }
            case GLFW.GLFW_KEY_DOWN -> {
                moveCategory(1);
                return true;
            }
            case GLFW.GLFW_KEY_UP -> {
                moveCategory(-1);
                return true;
            }
            case GLFW.GLFW_KEY_RIGHT -> {
                moveStyle(1);
                return true;
            }
            case GLFW.GLFW_KEY_LEFT -> {
                moveStyle(-1);
                return true;
            }
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> {
                toggleCurrent();
                return true;
            }
            case GLFW.GLFW_KEY_F5 -> {
                reloadStyles();
                return true;
            }
            case GLFW.GLFW_KEY_PAGE_UP -> {
                if (current == StyleCategory.ESSENTIALS) {
                    adjustFireDepth(FIRE_STEP);
                }
                return true;
            }
            case GLFW.GLFW_KEY_PAGE_DOWN -> {
                if (current == StyleCategory.ESSENTIALS) {
                    adjustFireDepth(-FIRE_STEP);
                }
                return true;
            }
            default -> {
                return super.keyPressed(input);
            }
        }
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (System.currentTimeMillis() - openedAt < INPUT_GRACE_MS) {
            return true;
        }
        int codepoint = input.codepoint();
        if (Character.isISOControl(codepoint)) {
            return true;
        }
        if (themesOpen && !GuiTheme.active().builtIn()) {
            GuiTheme.Theme theme = GuiTheme.active();
            if (theme.name().codePointCount(0, theme.name().length()) < THEME_NAME_MAX) {
                GuiTheme.rename(theme, theme.name() + Character.toString(codepoint));
            }
            return true;
        }
        if (presetsOpen) {
            if (presetName.length() < PresetManager.MAX_NAME_LENGTH) {
                presetName.appendCodePoint(codepoint);
            }
            return true;
        }
        if (hexEditKey != null) {
            if (hexBuffer.length() < 6 && Character.digit(codepoint, 16) >= 0) {
                hexBuffer.appendCodePoint(Character.toUpperCase(codepoint));
            }
            return true;
        }
        if (modsOpen) {
            if (modSearch.length() < 24) {
                modSearch.appendCodePoint(codepoint);
                cardScroll = 0;
            }
            return true;
        }
        if (search.codePointCount(0, search.length()) < MAX_SEARCH_LENGTH) {
            search.appendCodePoint(codepoint);
            onSearchChanged();
        }
        return true;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mx = click.x() / scale;
        double my = click.y() / scale;
        if (click.button() == 0 && wheelApply != null && insideWheel(mx, my)) {
            wheelDragging = true;
            applyWheel(mx, my);
            return true;
        }
        // Regler: links klicken/ziehen setzt den Wert, rechts setzt ihn auf normal zurueck.
        for (SliderHit hit : sliderHits) {
            if (inside(mx, my, hit.x1(), hit.y1(), hit.x2(), hit.y2())) {
                resetArmed = false;
                if (click.button() == 1) {
                    hit.slider().reset();
                    ConfigManager.save();
                } else if (click.button() == 0) {
                    draggingSlider = hit;
                    applySlider(hit, mx);
                }
                return true;
            }
        }
        if (click.button() == 0) {
            for (int i = hits.size() - 1; i >= 0; i--) {
                Hit hit = hits.get(i);
                if (inside(mx, my, hit.x1(), hit.y1(), hit.x2(), hit.y2())) {
                    resetArmed = false;
                    hit.action().run();
                    return true;
                }
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseDragged(Click click, double offsetX, double offsetY) {
        if (wheelDragging) {
            applyWheel(click.x() / scale, click.y() / scale);
            return true;
        }
        if (draggingSlider != null) {
            applySlider(draggingSlider, click.x() / scale);
            return true;
        }
        return super.mouseDragged(click, offsetX, offsetY);
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (wheelDragging || draggingSlider != null) {
            wheelDragging = false;
            draggingSlider = null;
            ConfigManager.save();
            if (themesOpen && !GuiTheme.active().builtIn()) {
                GuiTheme.save(GuiTheme.active());
            }
            return true;
        }
        return super.mouseReleased(click);
    }

    private void applySlider(SliderHit hit, double mouseX) {
        float fraction = (float) ((mouseX - hit.barX1()) / Math.max(1, hit.barX2() - hit.barX1()));
        hit.slider().setFraction(fraction);
        if (hit.slider() instanceof TintSlider tintSlider && TintedTextures.get(tintSlider.category()).on) {
            markDirty();
        }
    }

    @Override
    public boolean mouseScrolled(double rawX, double rawY, double horizontalAmount, double verticalAmount) {
        computeLayout();
        double mouseX = rawX / scale;
        int step = (int) Math.signum(verticalAmount);
        if (mouseX < left + LIST_WIDTH) {
            int max = Math.max(0, sidebarRows().size() - rowsVisible);
            listScroll = Math.max(0, Math.min(max, listScroll - step));
        } else {
            cardScroll = Math.max(0, Math.min(maxCardScroll(), cardScroll - step));
        }
        return true;
    }

    @Override
    public void removed() {
        if (childOpen) {
            // Nur kurz im Zeichen-Editor: neu geladen wird erst, wenn das Menue wirklich zugeht
            super.removed();
            return;
        }
        PerformanceSettings.flush();
        if (dirty && this.client != null) {
            dirty = false;
            PreviewTextures.clear();
            this.client.reloadResources();
        } else {
            // Vorschauen behalten, damit das Menue beim naechsten Oeffnen sofort da ist (nur bei sehr vielen freigeben)
            PreviewTextures.trim();
        }
        super.removed();
    }

    // ---- Zeichnen ----

    @Override
    public void render(DrawContext context, int rawMouseX, int rawMouseY, float deltaTicks) {
        if (cloudGeneration != CloudStyles.generation()) {
            // Ein Download ist fertig: Styles neu einlesen, Vorschauen neu aufbauen
            cloudGeneration = CloudStyles.generation();
            StyleRegistry.reload();
            PreviewTextures.clear();
            clearPreviewCaches();
            if (CloudStyles.consumeActiveChanged()) {
                markDirty();
            }
        }
        PreviewTextures.beginFrame();
        applyTheme();
        computeLayout();
        int mouseX = (int) Math.floor(rawMouseX / scale);
        int mouseY = (int) Math.floor(rawMouseY / scale);
        context.getMatrices().pushMatrix();
        context.getMatrices().scale(scale, scale);
        renderScaled(context, mouseX, mouseY);
        context.getMatrices().popMatrix();
    }

    /** Das ganze Menue in eigener Groesse: alle Koordinaten sind durch {@link #scale} geteilt. */
    private void renderScaled(DrawContext context, int mouseX, int mouseY) {
        hits.clear();
        hoveredStyle = null;
        wheelApply = null;
        if (PackImporter.pollFinished()) {
            // Neue Styles: Vorschauen neu laden, beim Schliessen Texturen neu laden
            PreviewTextures.clear();
            clearPreviewCaches();
            markDirty();
        }
        sliderHits.clear();
        shownTintHover = tintHover;
        tintHover = null;
        computeLayout();
        cardScroll = Math.max(0, Math.min(maxCardScroll(), cardScroll));
        ArneStylesConfig config = ConfigManager.get();

        context.fill(0, 0, vw, vh, C_DIM);
        roundBordered(context, left - 1, top - 1, right + 1, bottom + 1, C_EDGE, C_PANEL);

        // Kopfzeile mit Verlauf
        if (flatHeader) {
            context.fill(left, top, right, top + HEADER_H, C_HEADER_TOP);
        } else {
            context.fillGradient(left, top, right, top + HEADER_H, C_HEADER_TOP, C_HEADER_BOTTOM);
        }
        context.fill(left, top + HEADER_H, right, top + HEADER_H + 1, C_EDGE);
        round(context, left + 10, top + 9, left + 14, top + 19, C_ACCENT);
        drawBigText(context, this.title, left + 20, top + 9, 1.15f, C_TEXT);
        hoveredTab = null;
        drawTabs(context, mouseX, mouseY);

        int x = right - 8;
        x = drawPillRight(context, x, top + 7, Text.translatable("arnestyles.gui.reload"), C_TEXT, mouseX, mouseY, this::reloadStyles);
        x = drawPillRight(context, x - 4, top + 7, Text.translatable("arnestyles.gui.open_folder"), C_TEXT, mouseX, mouseY, this::openFolder);
        // Hauptschalter
        Text modLabel = Text.translatable(config.modEnabled ? "arnestyles.gui.mod_on" : "arnestyles.gui.mod_off");
        int switchX2 = x - 8;
        int labelW = this.textRenderer.getWidth(modLabel);
        int switchX1 = switchX2 - labelW - 30;
        boolean modHover = inside(mouseX, mouseY, switchX1, top + 7, switchX2, top + 21);
        roundBordered(context, switchX1, top + 7, switchX2, top + 21, modHover ? C_ACCENT : C_EDGE, modHover ? C_CARD_HOVER : C_CARD);
        drawClassicSwitch(context, switchX1 + 3, top + 8 + 1, config.modEnabled ? C_OK : C_OFF);
        text(context, modLabel, switchX1 + 28, top + 10, config.modEnabled ? C_OK : C_DANGER);
        hits.add(new Hit(switchX1, top + 7, switchX2, top + 21, this::toggleMod));

        // Seitenleiste
        context.fill(left, top + HEADER_H + 1, left + LIST_WIDTH, bottom - FOOTER_H, C_SIDEBAR);
        context.fill(left + LIST_WIDTH, top + HEADER_H + 1, left + LIST_WIDTH + 1, bottom - FOOTER_H, C_EDGE);
        sideTip = null;
        if (!iconSidebar) {
            drawSearchBox(context);
        }
        drawCategoryList(context, mouseX, mouseY);
        drawDetails(context, mouseX, mouseY);
        if (inspectorX < right) {
            drawInspector(context, mouseX, mouseY);
        }
        drawFooter(context, mouseX, mouseY);
        if (sideTip != null) {
            // Seitenleiste nur mit Symbolen: Name des Eintrags unter der Maus
            int tw = this.textRenderer.getWidth(sideTip) + 8;
            int tx = left + LIST_WIDTH + 3;
            roundBordered(context, tx, sideTipY + 1, tx + tw, sideTipY + 15, C_ACCENT, C_PANEL);
            text(context, sideTip, tx + 4, sideTipY + 4, C_TEXT);
        }
        if (hoveredTab != null) {
            // Name des Tabs, der nur als Symbol zu sehen ist
            int tw = this.textRenderer.getWidth(hoveredTab) + 8;
            int ty = top + TAB_Y + TAB_H + 2;
            roundBordered(context, hoveredTabX, ty, hoveredTabX + tw, ty + 13, C_ACCENT, C_PANEL);
            text(context, hoveredTab, hoveredTabX + 4, ty + 3, C_TEXT);
        }
    }

    private static final int THEME_NAME_MAX = 24;

    // ---- Menue direkt auf einer Seite oeffnen (Selbsttest) ----

    /** Menue direkt auf der Design-Seite oeffnen (Selbsttest). */
    public static StylesScreen onThemes() {
        StylesScreen screen = new StylesScreen();
        screen.openThemes();
        return screen;
    }

    /** Fuer den Selbsttest: Design-Seite mit dem Aufbau-Reiter. */
    public static StylesScreen onLayout() {
        StylesScreen screen = onThemes();
        screen.layoutPage = true;
        return screen;
    }

    /** Menue direkt auf der Import-Seite oeffnen (Selbsttest). */
    public static StylesScreen onImport() {
        StylesScreen screen = new StylesScreen();
        screen.openImport();
        return screen;
    }


    /** Menue direkt auf der Mods-Seite oeffnen (Selbsttest). */
    public static StylesScreen onMods() {
        StylesScreen screen = new StylesScreen();
        screen.openMods();
        return screen;
    }

    /** Menue direkt auf der Shader-Seite oeffnen (Selbsttest). */
    public static StylesScreen openShaderPage() {
        StylesScreen screen = new StylesScreen();
        screen.openShaders();
        return screen;
    }

    /** Menue direkt auf der Presets-Seite oeffnen (Selbsttest). */
    public static StylesScreen onPresets() {
        StylesScreen screen = new StylesScreen();
        screen.openPresets();
        return screen;
    }

    /** Fuer den Selbsttest: Presets-Seite mit dem Tasten-Reiter. */
    public static StylesScreen onKeybinds() {
        StylesScreen screen = onPresets();
        screen.keybindPage = true;
        return screen;
    }

    private static String versionText() {
        if (versionText == null) {
            versionText = "v" + net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer(com.arnestyles.ArneStyles.MOD_ID)
                .map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("?");
        }
        return versionText;
    }

    /** Fussleiste: links Version, Mitte Hinweise, rechts Presets und Uebernehmen (mit Anzahl offener Aenderungen). */
    private void drawFooter(DrawContext context, int mouseX, int mouseY) {
        int fy = bottom - FOOTER_H;
        context.fill(left, fy, right, fy + 1, C_EDGE);
        String version = "Arne Tweaks " + versionText();
        text(context, version, left + 10, fy + 6, C_MUTED);
        int textStart = left + 18 + this.textRenderer.getWidth(version);

        // Rechts: Uebernehmen (hervorgehoben, wenn etwas offen ist) und Presets
        boolean pending = dirty || pendingChanges > 0;
        Text applyLabel = pendingChanges > 0
            ? Text.translatable("arnestyles.gui.apply_count", pendingChanges)
            : Text.translatable("arnestyles.gui.apply");
        int bw = this.textRenderer.getWidth(applyLabel) + 14;
        int bx2 = right - 6;
        int bx1 = bx2 - bw;
        int by1 = fy + 3;
        int by2 = bottom - 3;
        boolean over = inside(mouseX, mouseY, bx1, by1, bx2, by2);
        int fill = pending ? (over ? GuiTheme.mix(C_ACCENT, 0xFFFFFFFF, 0.15f) : C_ACCENT) : (over ? C_CARD_HOVER : C_CARD);
        roundBordered(context, bx1, by1, bx2, by2, pending ? C_ACCENT : over ? C_EDGE_HOVER : C_EDGE, fill);
        text(context, applyLabel, bx1 + 7, by1 + 3, pending ? onAccent() : C_MUTED);
        hits.add(new Hit(bx1, by1, bx2, by2, this::applyChanges));
        int x = bx1 - 4;
        Text presets = Text.translatable("arnestyles.gui.presets");
        int pw = this.textRenderer.getWidth(presets) + 12;
        boolean pOver = inside(mouseX, mouseY, x - pw, by1, x, by2);
        roundBordered(context, x - pw, by1, x, by2, pOver ? C_EDGE_HOVER : C_EDGE, pOver ? C_CARD_HOVER : C_CARD);
        text(context, presets, x - pw + 6, by1 + 3, C_TEXT_SOFT);
        hits.add(new Hit(x - pw, by1, x, by2, this::openPresets));
        x -= pw + 8;

        boolean danger = resetArmed;
        String key = resetArmed ? "arnestyles.gui.reset_confirm" : sortMode ? "arnestyles.gui.sort_hint" : "arnestyles.gui.hint";
        int maxWidth = x - textStart;
        if (maxWidth > 30) {
            String hint = this.textRenderer.trimToWidth(Text.translatable(key).getString(), maxWidth);
            text(context, hint, textStart, fy + 6, danger ? C_DANGER : C_MUTED);
        }
    }
}

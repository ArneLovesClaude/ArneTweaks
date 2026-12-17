package com.arnestyles.client.gui;

import com.arnestyles.client.config.ArneStylesConfig;
import com.arnestyles.client.config.CategoryGroup;
import com.arnestyles.client.config.ConfigManager;
import com.arnestyles.client.config.StyleCategory;
import com.arnestyles.client.style.CloudStyles;
import com.arnestyles.client.style.PackImporter;
import com.arnestyles.client.style.PreviewTextures;
import com.arnestyles.client.style.TintedTextures;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.jspecify.annotations.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Styles-Menue, Navigation: Seitenleiste mit Kategorien, Ordnern, Suche und Sortier-Modus,
 * dazu die Spielmodus-Reiter in der Kopfzeile.
 * Teil von {@link StylesScreen}; aufgeteilt, damit die Datei uebersichtlich bleibt.
 */
abstract class StylesNavigation extends StylesBase {
    /** Gras-Oberseite ist in Minecraft grau und wird im Spiel eingefaerbt. Fuer die Vorschau: Wiesengruen. */
    static final int GRASS_TINT = 0xFF79C05A;
    final StringBuilder search = new StringBuilder();
    /** Zuletzt angeklickte Zeile der Seitenleiste (eine Kategorie kann in mehreren Ordnern stehen). */
    private int selectedRow = -1;
    /** Name des Tabs unter der Maus, wenn nur sein Symbol zu sehen ist (wird als kleines Schild gezeigt). */
    @Nullable Text hoveredTab;
    int hoveredTabX;
    /** Sortier-Modus der Seitenleiste: Eintraege mit Pfeilen verschieben. */
    boolean sortMode;
    int listScroll;
    int cardScroll;

    static Text categoryName(StyleCategory category) {
        return Text.translatable("arnestyles.category." + category.folderName());
    }

    /** Eine Zeile in der Seitenleiste: entweder ein Ordner oder eine Kategorie (ggf. eingerueckt in einem Ordner). */
    record Row(@Nullable CategoryGroup group, @Nullable StyleCategory category, boolean child, boolean presets, boolean mods,
                       @Nullable String key) {
        Row(@Nullable CategoryGroup group, @Nullable StyleCategory category, boolean child) {
            this(group, category, child, false, false, null);
        }
    }

    private static final String KEY_PRESETS = "P:PRESETS";
    private static final String KEY_MODS = "P:MODS";
    private static final String KEY_SHADERS = "P:SHADERS";
    private static final String KEY_THEMES = "P:THEMES";
    private static final String KEY_IMPORT = "P:IMPORT";

    private static boolean isShaders(Row row) {
        return KEY_SHADERS.equals(row.key());
    }

    /** Standard-Reihenfolge der obersten Ebene. */
    private static List<String> defaultOrder() {
        List<String> order = new ArrayList<>(List.of(KEY_PRESETS, KEY_MODS, KEY_SHADERS, KEY_THEMES, KEY_IMPORT));
        for (Object entry : CategoryGroup.SIDEBAR) {
            order.add(entry instanceof CategoryGroup g ? "G:" + g.name() : "C:" + ((StyleCategory) entry).name());
        }
        return order;
    }

    /** Reihenfolge der obersten Ebene: die eigene (falls gesetzt), ergaenzt um neue Eintraege. */
    private static List<String> sidebarOrder() {
        List<String> defaults = defaultOrder();
        List<String> order = new ArrayList<>();
        for (String key : ConfigManager.get().sidebarOrder) {
            if (defaults.contains(key) && !order.contains(key)) {
                order.add(key);
            }
        }
        for (String key : defaults) {
            if (!order.contains(key)) {
                order.add(key);
            }
        }
        return order;
    }

    private void moveSidebarEntry(String key, int delta) {
        List<String> order = sidebarOrder();
        int i = order.indexOf(key);
        int j = i + delta;
        if (i < 0 || j < 0 || j >= order.size()) {
            return;
        }
        order.set(i, order.get(j));
        order.set(j, key);
        ConfigManager.get().sidebarOrder = order;
        ConfigManager.save();
    }

    private void resetSidebarOrder() {
        ConfigManager.get().sidebarOrder = new ArrayList<>();
        ConfigManager.save();
    }

    private static @Nullable CategoryGroup groupOf(String key) {
        try {
            return key.startsWith("G:") ? CategoryGroup.valueOf(key.substring(2)) : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static @Nullable StyleCategory categoryOf(String key) {
        try {
            return key.startsWith("C:") ? StyleCategory.valueOf(key.substring(2)) : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private boolean isExpanded(CategoryGroup group) {
        return ConfigManager.get().expandedGroups.contains(group.name());
    }

    static boolean matches(String query, StyleCategory category) {
        return category.name().toLowerCase(Locale.ROOT).contains(query)
            || categoryName(category).getString().toLowerCase(Locale.ROOT).contains(query);
    }

    /** Alle sichtbaren Zeilen. Bei einer Suche: flache Liste aller passenden Kategorien (auch aus Ordnern mit passendem Namen). */
    List<Row> sidebarRows() {
        String query = search.toString().trim().toLowerCase(Locale.ROOT);
        List<Row> rows = new ArrayList<>();
        if (!query.isEmpty()) {
            java.util.Set<StyleCategory> seen = new java.util.LinkedHashSet<>();
            for (Object entry : CategoryGroup.SIDEBAR) {
                if (entry instanceof CategoryGroup group) {
                    boolean groupMatches = Text.translatable(group.nameKey()).getString().toLowerCase(Locale.ROOT).contains(query);
                    for (StyleCategory category : group.categories()) {
                        if (groupMatches || matches(query, category)) {
                            seen.add(category);
                        }
                    }
                } else if (entry instanceof StyleCategory category && matches(query, category)) {
                    seen.add(category);
                }
            }
            for (StyleCategory category : seen) {
                rows.add(new Row(null, category, false));
            }
            return rows;
        }
        for (String key : sidebarOrder()) {
            if (key.equals(KEY_PRESETS)) {
                rows.add(new Row(null, null, false, true, false, key));
                continue;
            }
            if (key.equals(KEY_MODS)) {
                rows.add(new Row(null, null, false, false, true, key));
                continue;
            }
            if (key.equals(KEY_SHADERS) || key.equals(KEY_THEMES) || key.equals(KEY_IMPORT)) {
                rows.add(new Row(null, null, false, false, false, key));
                continue;
            }
            if (!sortMode) {
                // Spielmodi und einzelne Kategorien stehen als Tabs oben, links nur die Items des gewaehlten Tabs
                continue;
            }
            CategoryGroup group = groupOf(key);
            StyleCategory single = categoryOf(key);
            if (group != null) {
                rows.add(new Row(group, null, false, false, false, key));
            } else if (single != null) {
                rows.add(new Row(null, single, false, false, false, key));
            }
        }
        if (!sortMode) {
            for (StyleCategory category : tabCategories(currentTab())) {
                rows.add(new Row(null, category, false));
            }
        }
        return rows;
    }

    // ---- Spielmodus-Leiste (Tabs) ----

    /** Tabs in der Reihenfolge der Seitenleisten-Sortierung: alle Spielmodi, dann "Allgemein" fuer einzelne Kategorien. */
    private static List<String> tabKeys() {
        List<String> tabs = new ArrayList<>();
        boolean singles = false;
        for (String key : sidebarOrder()) {
            if (key.startsWith("G:") && groupOf(key) != null) {
                tabs.add(key);
            } else if (key.startsWith("C:") && categoryOf(key) != null) {
                singles = true;
            }
        }
        if (singles) {
            tabs.add(KEY_OTHER_TAB);
        }
        tabs.add(KEY_CUSTOMIZE_TAB);
        return tabs;
    }

    private static List<StyleCategory> tabCategories(String tab) {
        if (KEY_CUSTOMIZE_TAB.equals(tab)) {
            return TintedTextures.customizableCategories();
        }
        CategoryGroup group = groupOf(tab);
        if (group != null) {
            return group.categories();
        }
        List<StyleCategory> singles = new ArrayList<>();
        for (String key : sidebarOrder()) {
            StyleCategory single = categoryOf(key);
            if (single != null) {
                singles.add(single);
            }
        }
        return singles;
    }

    /** Gewaehlter Tab: der gespeicherte, sonst der erste, der die aktuelle Kategorie enthaelt. */
    String currentTab() {
        List<String> tabs = tabKeys();
        String saved = ConfigManager.get().activeTab;
        if (saved != null && tabs.contains(saved)) {
            return saved;
        }
        for (String tab : tabs) {
            if (tabCategories(tab).contains(current)) {
                return tab;
            }
        }
        return tabs.isEmpty() ? KEY_OTHER_TAB : tabs.get(0);
    }

    private static Text tabName(String tab) {
        CategoryGroup group = groupOf(tab);
        if (KEY_CUSTOMIZE_TAB.equals(tab)) {
            return Text.translatable("arnestyles.gui.tab_customize");
        }
        return group != null ? Text.translatable(group.nameKey()) : Text.translatable("arnestyles.gui.tab_other");
    }

    private static String tabIcon(String tab) {
        CategoryGroup group = groupOf(tab);
        if (KEY_CUSTOMIZE_TAB.equals(tab)) {
            return "textures/item/brush.png";
        }
        return group != null ? group.icon() : "textures/item/paper.png";
    }

    private void openTab(String tab) {
        ConfigManager.get().activeTab = tab;
        ConfigManager.save();
        listScroll = 0;
        selectedRow = -1;
        List<StyleCategory> categories = tabCategories(tab);
        if (!categories.isEmpty()) {
            select(categories.contains(current) ? current : categories.get(0));
        }
    }

    /**
     * Tabs unter Titel und Knoepfen. Passen nicht alle Namen hinein, zeigen die nicht gewaehlten Tabs nur ihr Symbol.
     */
    void drawTabs(DrawContext context, int mouseX, int mouseY) {
        List<String> tabs = tabKeys();
        String active = currentTab();
        int y1 = top + TAB_Y;
        int y2 = y1 + TAB_H;
        int available = right - left - 16;
        int gap = 3;
        int full = 0;
        for (String tab : tabs) {
            full += 24 + this.textRenderer.getWidth(tabName(tab)) + gap;
        }
        boolean compact = full > available;
        int x = left + 8;
        for (String tab : tabs) {
            boolean selected = tab.equals(active);
            boolean showName = !compact || selected;
            int w = showName ? 24 + this.textRenderer.getWidth(tabName(tab)) : 20;
            boolean hovered = inside(mouseX, mouseY, x, y1, x + w, y2);
            if (bigLayout) {
                // Dashboard: keine Kaesten, nur eine Linie unter dem aktiven Reiter
                if (hovered && !selected) {
                    round(context, x, y1, x + w, y2, C_CARD_HOVER);
                }
                if (selected) {
                    context.fill(x + 2, y2 - 1, x + w - 2, y2 + 1, C_ACCENT);
                }
            } else if (selected) {
                roundBordered(context, x, y1, x + w, y2, C_ACCENT, C_ACCENT_SOFT);
            } else {
                roundBordered(context, x, y1, x + w, y2, hovered ? C_ACCENT : C_EDGE, hovered ? C_CARD_HOVER : C_CARD);
            }
            drawIconAsset(context, tabIcon(tab), x + 2, y1 + 1);
            if (showName) {
                text(context, tabName(tab), x + 20, y1 + 5, selected ? C_TEXT : hovered ? C_TEXT_SOFT : C_MUTED);
            }
            final String key = tab;
            hits.add(new Hit(x, y1, x + w, y2, () -> openTab(key)));
            if (hovered && !showName) {
                hoveredTab = tabName(tab);
                hoveredTabX = x;
            }
            x += w + gap;
        }
    }

    /** Index der markierten Zeile: die zuletzt angeklickte, wenn sie noch zur aktuellen Kategorie passt, sonst die erste passende. */
    private int selectedRowIndex(List<Row> rows) {
        if (selectedRow >= 0 && selectedRow < rows.size() && rows.get(selectedRow).category() == current) {
            return selectedRow;
        }
        for (int i = 0; i < rows.size(); i++) {
            if (rows.get(i).category() == current) {
                return i;
            }
        }
        return -1;
    }

    private void toggleGroup(CategoryGroup group) {
        List<String> expanded = ConfigManager.get().expandedGroups;
        if (!expanded.remove(group.name())) {
            expanded.add(group.name());
        }
        ConfigManager.save();
        selectedRow = -1;
    }

    /** Sorgt dafuer, dass die aktuelle Kategorie sichtbar ist: ggf. einen Ordner aufklappen, der sie enthaelt. */
    void revealCurrent() {
        for (Object entry : CategoryGroup.SIDEBAR) {
            if (entry == current) {
                return;
            }
        }
        for (Object entry : CategoryGroup.SIDEBAR) {
            if (entry instanceof CategoryGroup group && isExpanded(group) && group.categories().contains(current)) {
                return;
            }
        }
        for (Object entry : CategoryGroup.SIDEBAR) {
            if (entry instanceof CategoryGroup group && group.categories().contains(current)) {
                ConfigManager.get().expandedGroups.add(group.name());
                return;
            }
        }
    }

    // ---- Aktionen ----

    void select(StyleCategory category) {
        this.presetsOpen = false;
        this.modsOpen = false;
        this.shadersOpen = false;
        this.themesOpen = false;
        this.importOpen = false;
        this.current = category;
        CloudStyles.request(category);
        if (!tabCategories(currentTab()).contains(category)) {
            for (String tab : tabKeys()) {
                if (tabCategories(tab).contains(category)) {
                    ConfigManager.get().activeTab = tab;
                    break;
                }
            }
        }
        this.cardScroll = 0;
        ConfigManager.get().activeCategory = category.name();
        ConfigManager.save();
        ensureCategoryVisible();
    }

    void ensureCategoryVisible() {
        computeLayout();
        if (presetsOpen || modsOpen || shadersOpen || themesOpen || importOpen) {
            // Presets, Mods und Shader stehen oben in der Seitenleiste
            listScroll = 0;
            return;
        }
        int index = selectedRowIndex(sidebarRows());
        if (index < 0) {
            return;
        }
        if (index < listScroll) {
            listScroll = index;
        } else if (index >= listScroll + rowsVisible) {
            listScroll = index - rowsVisible + 1;
        }
    }

    /** Pfeiltasten hoch/runter: zur naechsten Kategorie-Zeile (Ordner werden uebersprungen). */
    void moveCategory(int delta) {
        List<Row> rows = sidebarRows();
        if (rows.isEmpty()) {
            return;
        }
        int index = selectedRowIndex(rows);
        for (int step = 0; step < rows.size(); step++) {
            index = Math.floorMod(index + delta, rows.size());
            if (rows.get(index).category() != null) {
                selectedRow = index;
                select(rows.get(index).category());
                return;
            }
        }
    }

    void onSearchChanged() {
        listScroll = 0;
        selectedRow = -1;
        List<Row> rows = sidebarRows();
        if (!search.isEmpty() && !rows.isEmpty() && rows.stream().noneMatch(r -> r.category() == current)) {
            select(rows.get(0).category());
        }
        ensureCategoryVisible();
    }

    /** Markierung des aktiven Eintrags: Flaeche mit kurzem Strich, Leiste links oder Umrandung. */
    static void drawActive(DrawContext context, int x1, int y1, int x2, int y2) {
        switch (activeStyle) {
            case 1 -> {
                round(context, x1, y1, x2, y2, C_CARD_HOVER);
                context.fill(x1, y1, x1 + 3, y2, C_ACCENT);
            }
            case 2 -> roundBordered(context, x1, y1, x2, y2, C_ACCENT, 0xFF000000 | GuiTheme.mix(C_CARD, C_ACCENT, 0.18f));
            default -> {
                round(context, x1, y1, x2, y2, C_ACCENT_SOFT);
                context.fill(x1, y1 + 2, x1 + 2, y2 - 2, C_ACCENT);
            }
        }
    }

    /** Zeichnet eine (ggf. animierte) Textur als Quadrat. */
    static void drawTile(DrawContext context, PreviewTextures.Entry entry, int x, int y, int size, int color) {
        int frameH = entry.frameHeight();
        context.drawTexture(RenderPipelines.GUI_TEXTURED, entry.id(), x, y, 0.0f, (float) entry.currentFrame() * frameH,
            size, size, entry.width(), frameH, entry.width(), entry.height(), color);
    }

    /** Zeichnet einen Ausschnitt (u, v, w, h in Pixeln einer Textur mit Grundbreite baseWidth). */
    static void drawRegion(DrawContext context, PreviewTextures.Entry entry, int baseWidth, float u, float v, float w, float h,
                                   int x, int y, int drawW, int drawH) {
        float s = entry.width() / (float) baseWidth;
        context.drawTexture(RenderPipelines.GUI_TEXTURED, entry.id(), x, y, u * s, v * s, drawW, drawH,
            Math.round(w * s), Math.round(h * s), entry.width(), entry.height());
    }

    void drawSearchBox(DrawContext context) {
        int x1 = left + 6;
        int y1 = top + HEADER_H + 6;
        int x2 = left + LIST_WIDTH - 26;
        int y2 = y1 + 16;
        // Sortier-Knopf rechts neben der Suche
        int sx1 = x2 + 3;
        int sx2 = left + LIST_WIDTH - 6;
        roundBordered(context, sx1, y1, sx2, y2, sortMode ? C_ACCENT : C_EDGE, sortMode ? C_ACCENT_SOFT : C_FIELD);
        int cx = (sx1 + sx2) / 2;
        drawArrowUp(context, cx - 3, y1 + 4, C_TEXT);
        drawArrowDown(context, cx + 2, y1 + 8, C_TEXT);
        hits.add(new Hit(sx1, y1, sx2, y2, () -> {
            sortMode = !sortMode;
            listScroll = 0;
        }));
        roundBordered(context, x1, y1, x2, y2, search.length() > 0 ? C_ACCENT : C_EDGE, C_FIELD);
        if (search.length() == 0) {
            text(context, Text.translatable("arnestyles.gui.search"), x1 + 6, y1 + 4, C_MUTED);
        } else {
            boolean cursor = (System.currentTimeMillis() / 500L) % 2L == 0L;
            text(context, cursor ? search + "_" : search.toString(), x1 + 6, y1 + 4, C_TEXT);
        }
    }

    void drawCategoryList(DrawContext context, int mouseX, int mouseY) {
        List<Row> rows = sidebarRows();
        if (rows.isEmpty()) {
            text(context, Text.translatable("arnestyles.gui.no_results"), left + 10, listTop + 4, C_MUTED);
            return;
        }
        listScroll = Math.max(0, Math.min(Math.max(0, rows.size() - rowsVisible), listScroll));
        ArneStylesConfig config = ConfigManager.get();
        int marked = presetsOpen || modsOpen || shadersOpen || themesOpen || importOpen ? -1 : selectedRowIndex(rows);
        for (int r = 0; r < rowsVisible; r++) {
            int index = listScroll + r;
            if (index >= rows.size()) {
                break;
            }
            Row row = rows.get(index);
            int y = listTop + r * ROW_HEIGHT;
            int x1 = left + 4;
            int x2 = left + LIST_WIDTH - 4;
            int y2 = y + ROW_HEIGHT - 2;
            boolean hovered = inside(mouseX, mouseY, x1, y, x2, y2);

            if (sortMode && row.key() != null) {
                drawSortRow(context, row, x1, y, x2, y2, mouseX, mouseY);
                continue;
            }
            if (row.mods()) {
                if (modsOpen) {
                    drawActive(context, x1, y, x2, y2);
                } else if (hovered) {
                    round(context, x1, y, x2, y2, C_CARD);
                }
                drawIconAsset(context, "textures/item/command_block_minecart.png", x1 + 3, y + 1);
                sideLabel(context, Text.translatable("arnestyles.gui.mods"), x1 + 22, y, hovered);
                hits.add(new Hit(x1, y, x2, y2, this::openMods));
                continue;
            }
            if (KEY_IMPORT.equals(row.key())) {
                if (importOpen) {
                    drawActive(context, x1, y, x2, y2);
                } else if (hovered) {
                    round(context, x1, y, x2, y2, C_CARD);
                }
                drawIconAsset(context, IMPORT_ICON, x1 + 3, y + 1);
                sideLabel(context, Text.translatable("arnestyles.gui.import"), x1 + 22, y, hovered);
                if (PackImporter.running() != null) {
                    round(context, x2 - 6, y + 6, x2 - 2, y + 10, C_WARN);
                }
                hits.add(new Hit(x1, y, x2, y2, this::openImport));
                continue;
            }
            if (KEY_THEMES.equals(row.key())) {
                if (themesOpen) {
                    drawActive(context, x1, y, x2, y2);
                } else if (hovered) {
                    round(context, x1, y, x2, y2, C_CARD);
                }
                drawIconAsset(context, THEME_ICON, x1 + 3, y + 1);
                sideLabel(context, Text.translatable("arnestyles.gui.themes"), x1 + 22, y, hovered);
                hits.add(new Hit(x1, y, x2, y2, this::openThemes));
                continue;
            }
            if (isShaders(row)) {
                if (shadersOpen) {
                    drawActive(context, x1, y, x2, y2);
                } else if (hovered) {
                    round(context, x1, y, x2, y2, C_CARD);
                }
                drawIconAsset(context, "textures/item/spyglass.png", x1 + 3, y + 1);
                sideLabel(context, Text.translatable("arnestyles.gui.shaders"), x1 + 22, y, hovered);
                hits.add(new Hit(x1, y, x2, y2, this::openShaders));
                continue;
            }
            if (row.presets()) {
                if (presetsOpen) {
                    drawActive(context, x1, y, x2, y2);
                } else if (hovered) {
                    round(context, x1, y, x2, y2, C_CARD);
                }
                drawIconAsset(context, "textures/item/writable_book.png", x1 + 3, y + 1);
                sideLabel(context, Text.translatable("arnestyles.gui.presets"), x1 + 22, y, hovered);
                hits.add(new Hit(x1, y, x2, y2, this::openPresets));
                continue;
            }
            if (row.category() == null) {
                // Ordner
                CategoryGroup group = row.group();
                boolean open = isExpanded(group);
                if (hovered) {
                    round(context, x1, y, x2, y2, C_CARD);
                }
                drawIconAsset(context, group.icon(), x1 + 3, y + 1);
                sideLabel(context, Text.translatable(group.nameKey()), x1 + 22, y, hovered);
                if (group.categories().stream().anyMatch(config::isEnabled)) {
                    int dot = iconSidebar ? 6 : 16;
                    round(context, x2 - dot, y + 6, x2 - dot + 4, y + 10, config.modEnabled ? C_OK : C_WARN);
                }
                if (!iconSidebar) {
                    drawArrow(context, x2 - 8, y + 5, open);
                }
                final int rowIndex = index;
                hits.add(new Hit(x1, y, x2, y2, () -> {
                    toggleGroup(group);
                    selectedRow = -1;
                }));
                continue;
            }

            StyleCategory category = row.category();
            int indent = row.child() && !iconSidebar ? 10 : 0;
            if (index == marked) {
                drawActive(context, x1 + indent, y, x2, y2);
            } else if (hovered) {
                round(context, x1 + indent, y, x2, y2, C_CARD);
            }
            if (row.child() && !iconSidebar) {
                context.fill(x1 + 4, y, x1 + 5, y2 + 2, C_EDGE);
            }
            drawCategoryIcon(context, category, x1 + indent + 3, y + 1);
            if (iconSidebar) {
                if (hovered) {
                    sideTip = categoryName(category);
                    sideTipY = y;
                }
            } else {
                String name = this.textRenderer.trimToWidth(categoryName(category).getString(), x2 - x1 - indent - 34);
                text(context, name, x1 + indent + 22, y + 4, index == marked ? C_TEXT : C_TEXT_SOFT);
            }
            if (config.isEnabled(category)) {
                int dot = iconSidebar ? 6 : 8;
                round(context, x2 - dot, y + 6, x2 - dot + 4, y + 10, config.modEnabled ? C_OK : C_WARN);
            }
            final int rowIndex = index;
            hits.add(new Hit(x1, y, x2, y2, () -> {
                selectedRow = rowIndex;
                select(category);
            }));
        }
        if (listScroll > 0) {
            text(context, "^", left + LIST_WIDTH - 12, listTop - 9, C_MUTED);
        }
        if (listScroll + rowsVisible < rows.size()) {
            text(context, "v", left + LIST_WIDTH - 12, bottom - FOOTER_H - 10, C_MUTED);
        }
    }

    /** Kleines Dreieck: zu (nach rechts) oder offen (nach unten). */
    private static void drawArrow(DrawContext context, int x, int y, boolean open) {
        if (open) {
            context.fill(x - 3, y + 1, x + 4, y + 2, C_MUTED);
            context.fill(x - 2, y + 2, x + 3, y + 3, C_MUTED);
            context.fill(x - 1, y + 3, x + 2, y + 4, C_MUTED);
            context.fill(x, y + 4, x + 1, y + 5, C_MUTED);
        } else {
            context.fill(x - 1, y - 1, x, y + 6, C_MUTED);
            context.fill(x, y, x + 1, y + 5, C_MUTED);
            context.fill(x + 1, y + 1, x + 2, y + 4, C_MUTED);
            context.fill(x + 2, y + 2, x + 3, y + 3, C_MUTED);
        }
    }

    /** Symbol aus einer Minecraft-Textur (Gras wird gruen eingefaerbt). */
    void drawIconAsset(DrawContext context, String asset, int x, int y) {
        PreviewTextures.Entry entry = PreviewTextures.forRoot("icon", null, asset);
        if (entry != null) {
            drawTile(context, entry, x, y, 16, asset.endsWith("grass_block_top.png") ? GRASS_TINT : 0xFFFFFFFF);
        }
    }

    /** Symbol der Kategorie: die erste Vorschau-Textur aus normalem Minecraft. */
    private void drawCategoryIcon(DrawContext context, StyleCategory category, int x, int y) {
        String asset = category.previewAssets().isEmpty() ? null : category.previewAssets().get(0);
        PreviewTextures.Entry entry = asset == null ? null : PreviewTextures.forRoot("icon", null, asset);
        if (entry == null) {
            return;
        }
        if (category == StyleCategory.ARMOR) {
            // Ruestungs-Textur: nur den Helm zeigen
            drawRegion(context, entry, 64, 8, 8, 8, 8, x + 2, y + 2, 12, 12);
        } else if (category == StyleCategory.SHIELD) {
            drawRegion(context, entry, 64, 1, 1, 12, 22, x + 4, y, 8, 15);
        } else if (category == StyleCategory.INVENTORY) {
            drawRegion(context, entry, 256, 0, 0, 176, 166, x, y + 1, 16, 15);
        } else if (category == StyleCategory.HUD) {
            drawRegion(context, entry, entry.width(), 0, 0, 22, 22, x + 1, y + 1, 14, 14);
        } else {
            drawTile(context, entry, x, y, 16, asset.endsWith("grass_block_top.png") ? GRASS_TINT : 0xFFFFFFFF);
        }
    }

    private static void drawArrowUp(DrawContext context, int x, int y, int color) {
        context.fill(x, y, x + 1, y + 1, color);
        context.fill(x - 1, y + 1, x + 2, y + 2, color);
        context.fill(x - 2, y + 2, x + 3, y + 3, color);
    }

    private static void drawArrowDown(DrawContext context, int x, int y, int color) {
        context.fill(x - 2, y, x + 3, y + 1, color);
        context.fill(x - 1, y + 1, x + 2, y + 2, color);
        context.fill(x, y + 2, x + 1, y + 3, color);
    }

    /** Seitenleisten-Zeile im Sortier-Modus: Name und Pfeile zum Verschieben. */
    private void drawSortRow(DrawContext context, Row row, int x1, int y, int x2, int y2, int mouseX, int mouseY) {
        round(context, x1, y, x2, y2, C_CARD);
        Text name;
        String icon;
        if (row.presets()) {
            name = Text.translatable("arnestyles.gui.presets");
            icon = "textures/item/writable_book.png";
        } else if (row.mods()) {
            name = Text.translatable("arnestyles.gui.mods");
            icon = "textures/item/command_block_minecart.png";
        } else if (isShaders(row)) {
            name = Text.translatable("arnestyles.gui.shaders");
            icon = "textures/item/spyglass.png";
        } else if (KEY_THEMES.equals(row.key())) {
            name = Text.translatable("arnestyles.gui.themes");
            icon = THEME_ICON;
        } else if (KEY_IMPORT.equals(row.key())) {
            name = Text.translatable("arnestyles.gui.import");
            icon = IMPORT_ICON;
        } else if (row.group() != null) {
            name = Text.translatable(row.group().nameKey());
            icon = row.group().icon();
        } else {
            name = categoryName(row.category());
            icon = row.category().previewAssets().isEmpty() ? null : row.category().previewAssets().get(0);
        }
        if (icon != null) {
            drawIconAsset(context, icon, x1 + 3, y + 1);
        }
        text(context, this.textRenderer.trimToWidth(name.getString(), x2 - x1 - 50), x1 + 22, y + 4, C_TEXT);
        String key = row.key();
        int bx = x2 - 22;
        boolean upHover = inside(mouseX, mouseY, bx, y, bx + 10, y2);
        boolean downHover = inside(mouseX, mouseY, bx + 11, y, bx + 21, y2);
        drawArrowUp(context, bx + 4, y + 6, upHover ? C_ACCENT : C_MUTED);
        drawArrowDown(context, bx + 15, y + 6, downHover ? C_ACCENT : C_MUTED);
        hits.add(new Hit(bx, y, bx + 10, y2, () -> moveSidebarEntry(key, -1)));
        hits.add(new Hit(bx + 11, y, bx + 21, y2, () -> moveSidebarEntry(key, 1)));
    }


    private static final String THEME_ICON = "textures/item/painting.png";
    static int activeStyle;


    private static final String IMPORT_ICON = "textures/item/bundle.png";

    StylesNavigation(@Nullable Screen parent) {
        super(parent);
    }
}

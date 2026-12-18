package com.arnestyles.client.gui;

import net.minecraft.util.Identifier;
import com.arnestyles.client.config.ArneStylesConfig;
import com.arnestyles.client.config.ConfigManager;
import com.arnestyles.client.config.StyleCategory;
import com.arnestyles.client.style.PreviewTextures;
import com.arnestyles.client.style.StyleDefinition;
import com.arnestyles.client.style.StyleRegistry;
import com.arnestyles.client.style.TintSlider;
import com.arnestyles.client.style.TintedTextures;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.jspecify.annotations.Nullable;
import java.nio.file.Path;
import java.util.List;

/**
 * Styles-Menue, Customize-Reiter: Texturen einzelner Styles einfaerben (Farbkreis, Regler).
 * Teil von {@link StylesScreen}; aufgeteilt, damit die Datei uebersichtlich bleibt.
 */
abstract class StylesCustomizePage extends StylesPerformancePage {
    /** Customize-Tab: Kategorie, Style (Index) und Textur, die gerade bearbeitet werden. */
    @Nullable StyleCategory customizeCategory;
    int customizeStyle = -1;
    @Nullable String customizeAsset;
    int customizeTotalRows;
    int customizeVisibleRows = 1;
    /** Farbkreis: Position, Durchmesser und welche Textur-Farbe er gerade aendert. */
    int wheelX;
    int wheelY;
    int wheelD;
    /** Was ein Klick in den Farbkreis aendert (Farbton, Saettigung). null = kein Farbkreis zu sehen. */
    java.util.function.@Nullable BiConsumer<Float, Float> wheelApply;
    private static @Nullable Identifier wheelTexture;
    /** Hinweis, warum sich eine Textur nicht zeichnen laesst (nur kurz im Info-Text). */
    private @Nullable Text drawError;
    private long drawErrorAt;

    private void openDrawEditor(StyleDefinition style, String asset) {
        Text error = DrawScreen.open((StylesScreen) this, current, style, asset);
        if (error != null) {
            drawError = error;
            drawErrorAt = System.currentTimeMillis();
        }
    }

    // ---- Customize-Tab: jede einzelne Textur einfaerben ----

    boolean customizing() {
        return KEY_CUSTOMIZE_TAB.equals(currentTab()) && !presetsOpen && !modsOpen && !shadersOpen && !themesOpen && !importOpen;
    }

    private static boolean grassLike(String asset) {
        String file = asset.substring(asset.lastIndexOf('/') + 1);
        return file.startsWith("grass_block_top") || file.startsWith("grass_block_side_overlay") || file.startsWith("short_grass")
            || file.startsWith("tall_grass") || file.startsWith("fern") || file.startsWith("large_fern");
    }

    /**
     * Links alle Texturen des gewaehlten Styles, rechts Vorschau, Farbkreis und Einstellungen der gewaehlten Textur.
     * Die Farbe gilt nur fuer diese eine Textur und geht vor der Farbe der Kategorie.
     */
    void drawCustomize(DrawContext context, int mouseX, int mouseY) {
        List<StyleDefinition> styles = StyleRegistry.getStyles(current);
        if (customizeCategory != current || customizeStyle < 0 || customizeStyle >= styles.size()) {
            customizeCategory = current;
            customizeStyle = Math.max(0, styles.indexOf(StyleRegistry.getSelected(current)));
            customizeAsset = null;
            cardScroll = 0;
        }
        StyleDefinition style = styles.get(customizeStyle);
        String styleKey = TintedTextures.styleKey(style);
        Path root = TintedTextures.previewRoot(style);
        // Zustaende (z. B. Anchor-Ladestufen 0 bis 4) sind eine Kachel, ihre Farbe gilt fuer alle
        // Einfach: eine Kachel pro Textur (Farbe fuer alle Zustaende), Erweitert: jeder Zustand einzeln
        boolean advanced = ConfigManager.get().customizeAdvanced;
        List<String> allTextures = TintedTextures.textures(style);
        List<String> textures = advanced ? allTextures : TintedTextures.groupStates(allTextures);
        if (customizeAsset != null && !textures.contains(customizeAsset)) {
            String group = TintedTextures.stateGroup(customizeAsset);
            customizeAsset = textures.stream().filter(t -> TintedTextures.stateGroup(t).equals(group)).findFirst().orElse(null);
        }
        if (customizeAsset == null) {
            customizeAsset = textures.isEmpty() ? null : textures.get(0);
        }

        // Kopfzeile: Kategorie und Style-Auswahl
        int headY = top + HEADER_H + 7;
        drawBigText(context, categoryName(current), paneX, headY, 1.3f, C_TEXT);
        int count = styles.size();
        int x = drawPillRight(context, paneRight, headY - 2, Text.literal(">"), C_TEXT, mouseX, mouseY, () -> {
            customizeStyle = (customizeStyle + 1) % count;
            customizeAsset = null;
            cardScroll = 0;
        });
        String styleName = this.textRenderer.trimToWidth(style.name().getString(), 110);
        int nameW = this.textRenderer.getWidth(styleName);
        text(context, styleName, x - 6 - nameW, headY + 1, C_ACCENT);
        int leftEnd = drawPillRight(context, x - 12 - nameW, headY - 2, Text.literal("<"), C_TEXT, mouseX, mouseY, () -> {
            customizeStyle = (customizeStyle - 1 + count) % count;
            customizeAsset = null;
            cardScroll = 0;
        });

        int infoY = top + HEADER_H + 26;
        // Einfach/Erweitert umschalten: in der Kopfzeile, sonst rechts neben dem Info-Text
        Text modeLabel = Text.translatable(advanced ? "arnestyles.customize.mode.advanced" : "arnestyles.customize.mode.simple");
        int modeW = this.textRenderer.getWidth(modeLabel) + 12;
        int titleEnd = paneX + Math.round(this.textRenderer.getWidth(categoryName(current)) * 1.3f) + 8;
        boolean modeInHeader = leftEnd - 8 - modeW >= titleEnd;
        int modeX2 = modeInHeader ? leftEnd - 8 : paneRight;
        int modeY = modeInHeader ? headY - 2 : infoY - 3;
        drawPillRight(context, modeX2, modeY, modeLabel, C_ACCENT, mouseX, mouseY, () -> {
            ConfigManager.get().customizeAdvanced = !ConfigManager.get().customizeAdvanced;
            ConfigManager.save();
            cardScroll = 0;
        });
        Text modeHover = inside(mouseX, mouseY, modeX2 - modeW, modeY, modeX2, modeY + 14)
            ? Text.translatable(advanced ? "arnestyles.customize.mode.advanced.desc" : "arnestyles.customize.mode.simple.desc") : null;
        int infoW = modeInHeader ? paneRight - paneX : paneRight - modeW - 6 - paneX;
        int y0 = top + HEADER_H + 42;
        int bottomY = cardsBottom;
        int paneW = paneRight - paneX;
        if (customizeAsset == null) {
            text(context, Text.translatable("arnestyles.customize.empty"), paneX, infoY, C_MUTED);
            return;
        }

        // Links: Texturen als Kacheln
        int gridW = Math.max(70, paneW * 42 / 100);
        int step = 23;
        int cols = Math.max(1, gridW / step);
        customizeVisibleRows = Math.max(1, (bottomY - y0 + 3) / step);
        customizeTotalRows = (textures.size() + cols - 1) / cols;
        cardScroll = Math.max(0, Math.min(Math.max(0, customizeTotalRows - customizeVisibleRows), cardScroll));
        Text hovered = modeHover != null ? modeHover : shownTintHover;
        int first = cardScroll * cols;
        int last = Math.min(textures.size(), first + customizeVisibleRows * cols);
        for (int i = first; i < last; i++) {
            String asset = textures.get(i);
            int tx = paneX + ((i - first) % cols) * step;
            int ty = y0 + ((i - first) / cols) * step;
            boolean selected = asset.equals(customizeAsset);
            boolean over = inside(mouseX, mouseY, tx, ty, tx + 20, ty + 20);
            roundBordered(context, tx, ty, tx + 20, ty + 20, selected ? C_ACCENT : over ? C_EDGE_HOVER : C_EDGE, C_FIELD);
            String tileKey = asset;
            PreviewTextures.Entry entry = PreviewTextures.colored(current, styleKey, root, asset,
                () -> PreviewTextures.plain(current.name() + "/" + styleKey, root, tileKey));
            if (entry != null) {
                boolean colored = !TintedTextures.signature(current, styleKey, asset).isEmpty();
                drawTile(context, entry, tx + 2, ty + 2, 16, !colored && grassLike(asset) ? GRASS_TINT : 0xFFFFFFFF);
            }
            if (TintedTextures.textureTint(current, styleKey, asset) != null) {
                context.fill(tx + 15, ty + 1, tx + 19, ty + 5, C_ACCENT);
            }
            int states = advanced ? 1 : TintedTextures.stateCount(allTextures, asset);
            if (states > 1) {
                // Kleine Zahl unten rechts: so viele Zustaende stecken in der Kachel
                String n = String.valueOf(states);
                int nx = tx + 20 - this.textRenderer.getWidth(n);
                context.fill(nx - 1, ty + 12, tx + 20, ty + 20, 0xC0000000);
                text(context, n, nx, ty + 12, 0xFFFFFFFF);
            }
            if (over) {
                String group = TintedTextures.stateGroup(asset);
                String file = group.substring(group.lastIndexOf('/') + 1);
                hovered = states > 1 ? Text.translatable("arnestyles.customize.states", file, states)
                    : Text.literal(asset.substring(asset.lastIndexOf('/') + 1));
            }
            hits.add(new Hit(tx, ty, tx + 20, ty + 20, () -> customizeAsset = tileKey));
        }

        // Rechts: Vorschau, Farbkreis, Einstellungen
        String asset = customizeAsset;
        String key = advanced ? TintedTextures.stateKey(current, styleKey, asset) : TintedTextures.textureKey(current, styleKey, asset);
        ArneStylesConfig.CategoryTint tint = advanced ? TintedTextures.editStateTint(current, styleKey, asset)
            : TintedTextures.editTextureTint(current, styleKey, asset);
        int ex = paneX + cols * step + 8;
        int ew = paneRight - ex;
        int rowStep = ESSENTIAL_ROW_H + 2;
        // Farbkreis links oben, so gross wie Platz ist (mindestens 32, hoechstens 60 Pixel)
        int wheelSize = Math.max(32, Math.min(60, Math.min(ew / 2, bottomY - y0 - 2 * rowStep - 4)));
        wheelX = ex;
        wheelY = y0;
        wheelD = wheelSize;
        wheelApply = (hue, saturation) -> {
            ArneStylesConfig.CategoryTint edit = ConfigManager.get().textureTints.computeIfAbsent(key, k -> new ArneStylesConfig.CategoryTint());
            edit.hue = hue;
            edit.saturation = saturation;
            edit.on = true;
            if (!advanced) {
                // Einfach: die ganze Textur bekommt die Farbe, auch Zustaende mit eigener Farbe
                TintedTextures.clearStateTints(current, styleKey, asset);
            }
            markDirty();
        };
        drawWheel(context, tint);

        // Rechts neben dem Farbkreis: eigene Farbe an/aus und Farbton drehen
        int sx = ex + wheelSize + 6;
        int sw = paneRight - sx;
        drawTintSwitch(context, sx, y0, sw, Text.translatable("arnestyles.customize.own"), tint.on, "arnestyles.customize.own.desc",
            mouseX, mouseY, () -> tint.on = !tint.on);
        drawTintSwitch(context, sx, y0 + rowStep, sw, Text.translatable("arnestyles.customize.shift"), tint.mode == TintedTextures.MODE_SHIFT,
            "arnestyles.customize.shift.desc", mouseX, mouseY, () -> {
                boolean shift = tint.mode != TintedTextures.MODE_SHIFT;
                tint.mode = shift ? TintedTextures.MODE_SHIFT : TintedTextures.MODE_REPLACE;
                // Neutral starten: beim Drehen 0 Grad und 100 %, beim Ersetzen die Standardfarbe
                ArneStylesConfig.CategoryTint defaults = new ArneStylesConfig.CategoryTint();
                tint.hue = shift ? 0.0f : defaults.hue;
                tint.saturation = shift ? 0.5f : defaults.saturation;
                tint.brightness = 0.5f;
                tint.on = true;
            });

        // Regenbogen: nur fuer Texturen, die Minecraft animieren kann (Items, Bloecke, HUD)
        boolean canRainbow = TintedTextures.animatable(asset);
        if (canRainbow) {
            drawTintSwitch(context, sx, y0 + 2 * rowStep, sw, Text.translatable("arnestyles.customize.rainbow"), tint.rainbow,
                "arnestyles.customize.rainbow.desc", mouseX, mouseY, () -> {
                    tint.rainbow = !tint.rainbow;
                    tint.on = true;
                    if (!advanced) {
                        TintedTextures.clearStateTints(current, styleKey, asset);
                    }
                });
        }

        // Darunter: Helligkeit, dann (bei Erzen) Nur-Flecken und die Knoepfe
        int ry = y0 + Math.max(wheelSize, (canRainbow ? 3 : 2) * rowStep) + 4;
        drawTintSlider(context, new TintSlider(current, TintSlider.Part.BRIGHTNESS, key), ex, ry, ew, tint.on, mouseX, mouseY);
        ry += rowStep;
        int bx = drawPillRight(context, paneRight, ry + 2, Text.translatable("arnestyles.customize.all"), C_TEXT, mouseX, mouseY, () -> {
            for (String other : textures) {
                ArneStylesConfig.CategoryTint copy = tint.copy();
                copy.on = true;
                if (advanced) {
                    ConfigManager.get().textureTints.put(TintedTextures.stateKey(current, styleKey, other), copy);
                } else {
                    TintedTextures.clearStateTints(current, styleKey, other);
                    ConfigManager.get().textureTints.put(TintedTextures.textureKey(current, styleKey, other), copy);
                }
            }
            ConfigManager.save();
            markDirty();
        });
        bx = drawPillRight(context, bx - 4, ry + 2, Text.translatable("arnestyles.customize.reset"), C_MUTED, mouseX, mouseY, () -> {
            if (advanced) {
                TintedTextures.clearStateTint(current, styleKey, asset);
            } else {
                TintedTextures.clearTextureTint(current, styleKey, asset);
            }
            ConfigManager.save();
            markDirty();
        });
        // Zeichnen: neben den Knoepfen, wenn Platz ist, sonst in einer eigenen Zeile darunter
        Text drawLabel = Text.translatable("arnestyles.draw.open");
        int drawRowExtra = 0;
        if (bx - 4 - (this.textRenderer.getWidth(drawLabel) + 12) >= ex) {
            bx = drawPillRight(context, bx - 4, ry + 2, drawLabel, C_ACCENT, mouseX, mouseY, () -> openDrawEditor(style, asset));
        } else {
            drawPillRight(context, paneRight, ry + rowStep + 2, drawLabel, C_ACCENT, mouseX, mouseY, () -> openDrawEditor(style, asset));
            drawRowExtra = rowStep;
        }
        if (current == StyleCategory.ORES && asset.contains("_ore") && bx - 4 - ex >= 60) {
            drawTintSwitch(context, ex, ry, bx - 4 - ex, Text.translatable("arnestyles.tint.ore_spots"), tint.oreSpots, "arnestyles.tint.ore_spots.desc",
                mouseX, mouseY, () -> tint.oreSpots = !tint.oreSpots);
        }

        // Vorschau: links das Pack wie auf den Karten, rechts die gewaehlte Textur gross (beides mit der Farbe)
        // Platz rechts unter den Knoepfen oder links unter den Kacheln, je nachdem wo mehr frei ist
        int rightY = ry + rowStep + 4 + drawRowExtra;
        int rightSize = Math.min(bottomY - rightY, Math.min((ew - 6) / 2, 80));
        int usedRows = Math.max(1, Math.min(customizeVisibleRows, customizeTotalRows - cardScroll));
        int leftY = y0 + usedRows * step + 4;
        int leftSize = Math.min(bottomY - leftY, Math.min((cols * step - 9) / 2, 80));
        boolean left = leftSize > rightSize;
        int px = left ? paneX : ex;
        int py = left ? leftY : rightY;
        int size = left ? leftSize : rightSize;
        if (size >= 28) {
            round(context, px, py, px + size, py + size, C_FIELD);
            drawPreview(context, style, px, py, size);
            int tx = px + size + 6;
            round(context, tx, py, tx + size, py + size, C_FIELD);
            PreviewTextures.Entry big = PreviewTextures.colored(current, styleKey, root, asset,
                () -> PreviewTextures.plain(current.name() + "/" + styleKey, root, asset));
            if (big != null) {
                boolean colored = !TintedTextures.signature(current, styleKey, asset).isEmpty();
                drawTile(context, big, tx + 4, py + 4, size - 8, !colored && grassLike(asset) ? GRASS_TINT : 0xFFFFFFFF);
            }
            if (inside(mouseX, mouseY, px, py, px + size, py + size)) {
                hovered = Text.translatable("arnestyles.customize.preview_pack", style.name());
            } else if (inside(mouseX, mouseY, tx, py, tx + size, py + size)) {
                hovered = Text.translatable("arnestyles.customize.preview_texture");
            }
            hits.add(new Hit(tx, py, tx + size, py + size, () -> openDrawEditor(style, asset)));
        }

        if (drawError != null && System.currentTimeMillis() - drawErrorAt > 4000) {
            drawError = null;
        }
        Text info = drawError != null ? drawError : hovered != null ? hovered
            : Text.translatable("arnestyles.customize.info", asset.substring(asset.lastIndexOf('/') + 1));
        text(context, this.textRenderer.trimToWidth(info.getString(), infoW), paneX, infoY, C_MUTED);
    }

    /** Runder Farbkreis: Winkel = Farbton, Abstand zur Mitte = Saettigung. Die Markierung zeigt die aktuelle Farbe. */
    void drawWheel(DrawContext context, ArneStylesConfig.CategoryTint tint) {
        float shade = tint.mode == TintedTextures.MODE_SHIFT ? 1.0f : 0.35f + 0.65f * tint.brightness;
        drawWheel(context, tint.hue, tint.saturation, shade, tint.on);
    }

    /** Farbkreis an (wheelX, wheelY) mit Durchmesser wheelD; shade dunkelt ihn ab (Helligkeit). */
    void drawWheel(DrawContext context, float hue, float saturation, float shade, boolean on) {
        Identifier texture = wheelTexture();
        int v = Math.round(255 * Math.max(0.0f, Math.min(1.0f, shade)));
        int color = 0xFF000000 | (v << 16) | (v << 8) | v;
        context.drawTexture(RenderPipelines.GUI_TEXTURED, texture, wheelX, wheelY, 0.0f, 0.0f, wheelD, wheelD, WHEEL_SIZE, WHEEL_SIZE,
            WHEEL_SIZE, WHEEL_SIZE, color);
        double angle = hue * Math.PI * 2.0;
        double radius = Math.min(1.0, saturation) * (wheelD / 2.0 - 1);
        int mx = (int) Math.round(wheelX + wheelD / 2.0 + Math.cos(angle) * radius);
        int my = (int) Math.round(wheelY + wheelD / 2.0 + Math.sin(angle) * radius);
        context.fill(mx - 3, my - 3, mx + 3, my + 3, 0xFF000000);
        context.fill(mx - 2, my - 2, mx + 2, my + 2, on ? 0xFFFFFFFF : C_MUTED);
    }

    private static final int WHEEL_SIZE = 128;

    /** Farbkreis-Bild, einmal erzeugt. */
    private static Identifier wheelTexture() {
        if (wheelTexture != null) {
            return wheelTexture;
        }
        net.minecraft.client.texture.NativeImage image = new net.minecraft.client.texture.NativeImage(WHEEL_SIZE, WHEEL_SIZE, true);
        double r = WHEEL_SIZE / 2.0;
        for (int y = 0; y < WHEEL_SIZE; y++) {
            for (int x = 0; x < WHEEL_SIZE; x++) {
                double dx = x + 0.5 - r;
                double dy = y + 0.5 - r;
                double dist = Math.sqrt(dx * dx + dy * dy) / r;
                if (dist > 1.0) {
                    image.setColorArgb(x, y, 0);
                    continue;
                }
                float hue = (float) ((Math.atan2(dy, dx) / (Math.PI * 2.0) + 1.0) % 1.0);
                int rgb = net.minecraft.util.math.MathHelper.hsvToRgb(hue, (float) dist, 1.0f);
                // Weicher Rand gegen Treppchen
                int alpha = dist > 0.97 ? (int) Math.round(255 * (1.0 - dist) / 0.03) : 255;
                image.setColorArgb(x, y, (alpha << 24) | (rgb & 0xFFFFFF));
            }
        }
        Identifier id = Identifier.of(com.arnestyles.ArneStyles.MOD_ID, "customize_wheel");
        net.minecraft.client.MinecraftClient.getInstance().getTextureManager()
            .registerTexture(id, new net.minecraft.client.texture.NativeImageBackedTexture(() -> "arnestyles wheel", image));
        wheelTexture = id;
        return id;
    }

    boolean insideWheel(double x, double y) {
        double dx = x - (wheelX + wheelD / 2.0);
        double dy = y - (wheelY + wheelD / 2.0);
        return dx * dx + dy * dy <= (wheelD / 2.0 + 3) * (wheelD / 2.0 + 3);
    }

    /** Klick oder Ziehen im Farbkreis: Farbton aus dem Winkel, Saettigung aus dem Abstand zur Mitte. */
    void applyWheel(double x, double y) {
        if (wheelApply == null) {
            return;
        }
        double dx = x - (wheelX + wheelD / 2.0);
        double dy = y - (wheelY + wheelD / 2.0);
        double dist = Math.min(1.0, Math.sqrt(dx * dx + dy * dy) / (wheelD / 2.0));
        wheelApply.accept((float) ((Math.atan2(dy, dx) / (Math.PI * 2.0) + 1.0) % 1.0), (float) dist);
    }

    StylesCustomizePage(@Nullable Screen parent) {
        super(parent);
    }
}

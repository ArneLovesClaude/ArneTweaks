package com.arnestyles.client.gui;

import com.arnestyles.client.config.StyleCategory;
import com.arnestyles.client.style.PreviewCrystalRenderState;
import com.arnestyles.client.style.PreviewTextures;
import com.arnestyles.client.style.StyleDefinition;
import com.arnestyles.client.style.StyleRegistry;
import com.arnestyles.client.style.TintedTextures;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.entity.EntityType;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Styles-Menue, Vorschauen: zeichnet die Live-Vorschau eines Styles (Texturen, 3D-Modelle,
 * Ruestung, Kristall, Sounds).
 * Teil von {@link StylesScreen}; aufgeteilt, damit die Datei uebersichtlich bleibt.
 */
abstract class StylesPreviews extends StylesNavigation {
    // Die Caches sind statisch, damit sie das Schliessen des Menues ueberleben: beim naechsten Oeffnen muessen
    // die Style-Ordner nicht erneut durchsucht und gelesen werden. Geleert werden sie, wenn sich Styles aendern.
    static final Map<String, String> previewAssetCache = new HashMap<>();
    static final Map<String, Integer> soundCountCache = new HashMap<>();
    static final Map<String, Boolean> styleHasFileCache = new HashMap<>();
    /** Pro Kategorie/Style die Vorschau-Textur, die sonst kein Style der Kategorie zeigt ("" = nur Modelle). */
    static final Map<String, String> uniquePreviewCache = new java.util.concurrent.ConcurrentHashMap<>();

    /** Alle Vorschau-Caches leeren (Styles neu eingelesen, Download fertig, Pack importiert). */
    static void clearPreviewCaches() {
        previewAssetCache.clear();
        soundCountCache.clear();
        styleHasFileCache.clear();
        UNIQUE_GENERATION.incrementAndGet();
        UNIQUE_DONE.clear();
        uniquePreviewCache.clear();
        model3dCache.clear();
        modelFaceCache.clear();
        StylesInspector.originCache.clear();
    }

    // ---- Eindeutige Vorschauen ----

    /** Kategorien, die gerade im Hintergrund vorberechnet werden (je Warteschlange). */
    private static final java.util.Set<StyleCategory> UNIQUE_PENDING = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private static final java.util.Set<StyleCategory> UNIQUE_URGENT = java.util.concurrent.ConcurrentHashMap.newKeySet();
    /** Wird beim Leeren der Caches erhoeht, damit veraltete Hintergrund-Ergebnisse verworfen werden. */
    private static final java.util.concurrent.atomic.AtomicInteger UNIQUE_GENERATION = new java.util.concurrent.atomic.AtomicInteger();
    /** Vorladen beim Spielstart (alle Kategorien nacheinander, niedrige Prioritaet). */
    private static final java.util.concurrent.ExecutorService PRELOAD = preloadThread("ArneTweaks Vorschau-Vorladen", Thread.MIN_PRIORITY);
    /** Die gerade im Menue offene Kategorie: ueberholt das Vorladen, damit sie nicht hinten in der Schlange wartet. */
    private static final java.util.concurrent.ExecutorService URGENT = preloadThread("ArneTweaks Vorschau-Laden", Thread.NORM_PRIORITY);

    private static java.util.concurrent.ExecutorService preloadThread(String name, int priority) {
        return java.util.concurrent.Executors.newSingleThreadExecutor(r -> {
            Thread thread = new Thread(r, name);
            thread.setDaemon(true);
            thread.setPriority(priority);
            return thread;
        });
    }

    /** Nur Karten mit Textur-Vorschau (TILE/FIT) brauchen die eindeutigen Vorschauen. */
    static boolean usesUniquePreviews(StyleCategory category) {
        return category.previewKind() == StyleCategory.PreviewKind.TILE || category.previewKind() == StyleCategory.PreviewKind.FIT;
    }

    /** Kategorien, deren eindeutige Vorschauen fertig sind (ohne String-Bau pro Bild). */
    private static final java.util.Set<StyleCategory> UNIQUE_DONE = java.util.concurrent.ConcurrentHashMap.newKeySet();

    private static boolean uniqueDone(StyleCategory category) {
        return UNIQUE_DONE.contains(category);
    }

    /**
     * Rechnet die eindeutigen Vorschauen einer Kategorie im Hintergrund vor, falls noch nicht geschehen.
     * Das liest viele Dateien (Ordner durchsuchen, Pruefsummen) und hat frueher das erste Bild des Menues
     * rund eine Sekunde blockiert. Der Render-Thread wartet nie darauf: bis das Ergebnis da ist, zeigt die Karte
     * die Standard-Textur der Kategorie.
     *
     * @param urgent true fuer die im Menue offene Kategorie (eigener Thread, wartet nicht auf das Vorladen)
     */
    static void preloadUniquePreviews(StyleCategory category, boolean urgent) {
        java.util.Set<StyleCategory> pending = urgent ? UNIQUE_URGENT : UNIQUE_PENDING;
        if (!usesUniquePreviews(category) || uniqueDone(category) || !pending.add(category)) {
            return;
        }
        int generation = UNIQUE_GENERATION.get();
        (urgent ? URGENT : PRELOAD).execute(() -> {
            try {
                if (uniqueDone(category)) {
                    return;
                }
                long start = System.nanoTime();
                Map<String, String> result = computeUniquePreviews(category);
                long ms = (System.nanoTime() - start) / 1_000_000L;
                if (ms >= 100) {
                    com.arnestyles.ArneStyles.LOGGER.info("Vorschauen fuer {} im Hintergrund vorbereitet ({} ms)", category.name(), ms);
                }
                if (generation == UNIQUE_GENERATION.get()) {
                    uniquePreviewCache.putAll(result);
                    UNIQUE_DONE.add(category);
                }
            } catch (RuntimeException e) {
                // Vorschau bleibt dann bei der Standard-Textur
            } finally {
                pending.remove(category);
            }
        });
    }

    private void computeUniquePreviews() {
        preloadUniquePreviews(current, true);
    }

    /**
     * Waehlt fuer jeden Style der Kategorie eine Vorschau-Textur, die kein anderer Style zeigt.
     * Zuerst die typischen Texturen der Kategorie, dann jede andere Textur des Styles. Laeuft im Hintergrund.
     */
    private static Map<String, String> computeUniquePreviews(StyleCategory category) {
        Map<String, String> result = new HashMap<>();
        java.util.Set<Long> used = new java.util.HashSet<>();
        for (StyleDefinition style : StyleRegistry.getStyles(category)) {
            if (style.isVanilla()) {
                continue;
            }
            Path mc = style.root().resolve("assets").resolve("minecraft");
            List<String> candidates = new ArrayList<>();
            for (String asset : category.previewAssets()) {
                if (Files.isRegularFile(mc.resolve(asset))) {
                    candidates.add(asset);
                }
            }
            Path textures = mc.resolve("textures");
            if (Files.isDirectory(textures)) {
                try (var walk = Files.walk(textures)) {
                    walk.filter(f -> f.toString().endsWith(".png")).limit(400).sorted()
                        .forEach(f -> {
                            String rel = mc.relativize(f).toString().replace('\\', '/');
                            if (!candidates.contains(rel)) {
                                candidates.add(rel);
                            }
                        });
                } catch (java.io.IOException | java.io.UncheckedIOException e) {
                    // dann eben nur die bekannten Texturen
                }
            }
            String chosen = "";
            for (String candidate : candidates) {
                long hash = fileHash(mc.resolve(candidate));
                if (chosen.isEmpty()) {
                    chosen = candidate;
                }
                if (used.add(hash)) {
                    chosen = candidate;
                    break;
                }
            }
            result.put(category.name() + "/" + style.id(), chosen);
        }
        result.put(category.name() + "/#done", "");
        return result;
    }

    private static long fileHash(Path file) {
        try {
            java.util.zip.CRC32 crc = new java.util.zip.CRC32();
            crc.update(Files.readAllBytes(file));
            return crc.getValue();
        } catch (java.io.IOException e) {
            return file.hashCode();
        }
    }

    /** true, wenn der Style in dieser Kategorie keine Texturen hat (aendert nur Modelle, z. B. die Haltung). */
    private boolean modelOnly(StyleDefinition style) {
        if (style.isVanilla()) {
            return false;
        }
        computeUniquePreviews();
        return "".equals(uniquePreviewCache.get(current.name() + "/" + style.id()));
    }

    // ---- Vorschauen ----

    void drawPreview(DrawContext context, StyleDefinition style, int x, int y, int size) {
        switch (current.previewKind()) {
            case CRYSTAL -> drawCrystal(context, style, x, y, size);
            case TILE -> {
                String asset = previewAsset(style);
                boolean tinted = !TintedTextures.signature(current, TintedTextures.styleKey(style), asset).isEmpty();
                PreviewTextures.Entry entry = PreviewTextures.colored(style, asset);
                if (entry == null) {
                    drawNoPreview(context, x, y, size);
                } else {
                    int pad = 8;
                    // Gras faerbt Minecraft je nach Biom, mit eigener Farbe ist die Textur schon fertig gefaerbt
                    int tileColor = !tinted && asset.endsWith("grass_block_top.png") ? GRASS_TINT : 0xFFFFFFFF;
                    boolean model3d = isModel3d(style, asset);
                    // 3D-Modell: aus den Modellteilen zusammensetzen statt den flachen "Bastelbogen" zu zeigen
                    if (!model3d || !drawModel3d(context, style, asset, x + pad, y + pad, size - 2 * pad)) {
                        drawTile(context, entry, x + pad, y + pad, size - 2 * pad, tileColor);
                    }
                    if (modelOnly(style)) {
                        Text badge = Text.translatable("arnestyles.gui.model_only");
                        int bw = this.textRenderer.getWidth(badge) + 6;
                        round(context, x + size - bw - 3, y + 3, x + size - 3, y + 13, C_WARN);
                        text(context, badge, x + size - bw, y + 4, 0xFF1A1D2B);
                    } else if (model3d) {
                        // Eigenes 3D-Modell: die flache Textur ist nur der "Bastelbogen", im Spiel sieht es anders aus.
                        round(context, x + size - 19, y + 3, x + size - 3, y + 13, C_ACCENT);
                        text(context, "3D", x + size - 17, y + 4, C_TEXT);
                    }
                }
            }
            case INVENTORY -> {
                PreviewTextures.Entry entry = PreviewTextures.forStyle(style, previewAsset(style));
                if (entry == null) {
                    drawNoPreview(context, x, y, size);
                } else {
                    // Das Inventar liegt oben links in einer 256x256-Textur (bei HD-Packs entsprechend groesser).
                    float fit = Math.min((size - 4) / 176.0f, (size - 4) / 166.0f);
                    int drawW = Math.round(176 * fit);
                    int drawH = Math.round(166 * fit);
                    drawRegion(context, entry, 256, 0, 0, 176, 166, x + (size - drawW) / 2, y + (size - drawH) / 2, drawW, drawH);
                }
            }
            case FIT -> {
                // Ein eigenes preview.png im Style-Ordner hat Vorrang.
                PreviewTextures.Entry entry = style.previewImage() != null
                    ? PreviewTextures.forFile(style.previewImage())
                    : PreviewTextures.forStyle(style, previewAsset(style));
                if (entry == null) {
                    drawNoPreview(context, x, y, size);
                } else {
                    int pad = 4;
                    int frameH = entry.frameHeight();
                    float fit = Math.min((float) (size - 2 * pad) / entry.width(), (float) (size - 2 * pad) / frameH);
                    int drawW = Math.max(1, Math.round(entry.width() * fit));
                    int drawH = Math.max(1, Math.round(frameH * fit));
                    context.drawTexture(RenderPipelines.GUI_TEXTURED, entry.id(), x + (size - drawW) / 2, y + (size - drawH) / 2,
                        0.0f, (float) entry.currentFrame() * frameH, drawW, drawH, entry.width(), frameH, entry.width(), entry.height());
                }
            }
            case SHIELD -> {
                PreviewTextures.Entry entry = PreviewTextures.forStyle(style, previewAsset(style));
                if (entry == null) {
                    drawNoPreview(context, x, y, size);
                } else {
                    // Vorderseite des Schilds: 12x22 Pixel ab (1, 1) in der 64x64-Schildtextur.
                    int drawH = size - 8;
                    int drawW = Math.round(drawH * 12 / 22.0f);
                    drawRegion(context, entry, 64, 1, 1, 12, 22, x + (size - drawW) / 2, y + 4, drawW, drawH);
                }
            }
            case ARMOR -> drawArmor(context, style, x, y, size);
            case SOUND -> drawSoundPreview(context, style, x, y, size);
            default -> drawNoPreview(context, x, y, size);
        }
    }

    /**
     * Ruestung: Netherite und Diamant nebeneinander als kleine Figur (Helm, Oberkoerper, Arme)
     * aus der Ruestungs-Textur. Bringt der Style nur Item-Bilder mit, werden die Brustplatten-Items gezeigt.
     */
    private void drawArmor(DrawContext context, StyleDefinition style, int x, int y, int size) {
        String[] materials = {"netherite", "diamond"};
        boolean styleHasEquipment = style.isVanilla()
            || hasFile(style, "textures/entity/equipment/humanoid/netherite.png")
            || hasFile(style, "textures/entity/equipment/humanoid/diamond.png");
        int half = size / 2;
        for (int i = 0; i < materials.length; i++) {
            int cx = x + i * half;
            if (styleHasEquipment) {
                PreviewTextures.Entry tex = PreviewTextures.forStyle(style, "textures/entity/equipment/humanoid/" + materials[i] + ".png");
                if (tex == null) {
                    continue;
                }
                // Figur: 16 Einheiten breit (Arm 4, Koerper 8, Arm 4), 20 hoch (Kopf 8, Koerper 12)
                int unit = Math.max(1, Math.min((half - 4) / 16, (size - 8) / 20));
                int fx = cx + (half - 16 * unit) / 2;
                int fy = y + (size - 20 * unit) / 2;
                drawRegion(context, tex, 64, 8, 8, 8, 8, fx + 4 * unit, fy, 8 * unit, 8 * unit);
                drawRegion(context, tex, 64, 20, 20, 8, 12, fx + 4 * unit, fy + 8 * unit, 8 * unit, 12 * unit);
                drawRegion(context, tex, 64, 44, 20, 4, 12, fx, fy + 8 * unit, 4 * unit, 12 * unit);
                drawRegion(context, tex, 64, 44, 20, 4, 12, fx + 12 * unit, fy + 8 * unit, 4 * unit, 12 * unit);
            } else {
                PreviewTextures.Entry item = PreviewTextures.forStyle(style, "textures/item/" + materials[i] + "_chestplate.png");
                if (item != null) {
                    int s = half - 6;
                    drawTile(context, item, cx + 3, y + (size - s) / 2, s, 0xFFFFFFFF);
                }
            }
        }
    }

    private static final Map<String, Boolean> model3dCache = new HashMap<>();

    /** Eine sichtbare Flaeche eines 3D-Modells, von vorne (Suedseite) gesehen: Rechteck, Tiefe, Textur und UV (0 bis 16). */
    record ModelFace(float x1, float y1, float x2, float y2, float depth, String texture, float u1, float v1, float u2, float v2) {
    }

    static final Map<String, List<ModelFace>> modelFaceCache = new HashMap<>();

    /** Liest die Vorderseiten aller Wuerfel eines Item-Modells (ohne Drehung, reicht fuer eine Vorschau). */
    private List<ModelFace> modelFaces(StyleDefinition style, String asset) {
        String item = asset.substring("textures/item/".length(), asset.length() - ".png".length());
        return modelFaceCache.computeIfAbsent(current.name() + "/" + style.id() + "/" + item, key -> {
            List<ModelFace> faces = new ArrayList<>();
            if (style.root() == null) {
                return faces;
            }
            Path model = style.root().resolve("assets").resolve("minecraft").resolve("models").resolve("item").resolve(item + ".json");
            try {
                com.google.gson.JsonObject json = com.google.gson.JsonParser.parseString(Files.readString(model)).getAsJsonObject();
                Map<String, String> textures = new HashMap<>();
                if (json.has("textures")) {
                    for (var e : json.getAsJsonObject("textures").entrySet()) {
                        textures.put(e.getKey(), e.getValue().getAsString());
                    }
                }
                for (var el : json.getAsJsonArray("elements")) {
                    com.google.gson.JsonObject element = el.getAsJsonObject();
                    var from = element.getAsJsonArray("from");
                    var to = element.getAsJsonArray("to");
                    var faceMap = element.getAsJsonObject("faces");
                    if (from == null || to == null || faceMap == null) {
                        continue;
                    }
                    com.google.gson.JsonObject face = faceMap.has("south") ? faceMap.getAsJsonObject("south")
                        : faceMap.has("north") ? faceMap.getAsJsonObject("north") : null;
                    if (face == null || !face.has("texture")) {
                        continue;
                    }
                    String ref = face.get("texture").getAsString();
                    for (int i = 0; i < 5 && ref.startsWith("#"); i++) {
                        ref = textures.getOrDefault(ref.substring(1), "");
                    }
                    if (ref.isEmpty()) {
                        continue;
                    }
                    if (ref.contains(":")) {
                        ref = ref.substring(ref.indexOf(':') + 1);
                    }
                    float[] uv = {0, 0, 16, 16};
                    if (face.has("uv")) {
                        var a = face.getAsJsonArray("uv");
                        for (int i = 0; i < 4; i++) {
                            uv[i] = a.get(i).getAsFloat();
                        }
                    }
                    faces.add(new ModelFace(from.get(0).getAsFloat(), 16 - to.get(1).getAsFloat(), to.get(0).getAsFloat(),
                        16 - from.get(1).getAsFloat(), to.get(2).getAsFloat(), "textures/" + ref + ".png", uv[0], uv[1], uv[2], uv[3]));
                }
                faces.sort(java.util.Comparator.comparingDouble(ModelFace::depth));
            } catch (java.io.IOException | RuntimeException e) {
                faces.clear();
            }
            return faces;
        });
    }

    /** Zeichnet die Vorderansicht eines 3D-Item-Modells ins Quadrat. false, wenn das nicht geht. */
    private boolean drawModel3d(DrawContext context, StyleDefinition style, String asset, int x, int y, int size) {
        List<ModelFace> faces = modelFaces(style, asset);
        if (faces.isEmpty()) {
            return false;
        }
        float minX = Float.MAX_VALUE;
        float minY = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE;
        float maxY = -Float.MAX_VALUE;
        for (ModelFace f : faces) {
            minX = Math.min(minX, f.x1());
            minY = Math.min(minY, f.y1());
            maxX = Math.max(maxX, f.x2());
            maxY = Math.max(maxY, f.y2());
        }
        float span = Math.max(maxX - minX, maxY - minY);
        if (span <= 0) {
            return false;
        }
        float scale = size / span;
        float offX = x + (size - (maxX - minX) * scale) / 2;
        float offY = y + (size - (maxY - minY) * scale) / 2;
        for (ModelFace f : faces) {
            PreviewTextures.Entry tex = PreviewTextures.forStyle(style, f.texture());
            if (tex == null) {
                continue;
            }
            int x1 = Math.round(offX + (f.x1() - minX) * scale);
            int y1 = Math.round(offY + (f.y1() - minY) * scale);
            int x2 = Math.max(x1 + 1, Math.round(offX + (f.x2() - minX) * scale));
            int y2 = Math.max(y1 + 1, Math.round(offY + (f.y2() - minY) * scale));
            float sx = tex.width() / 16.0f;
            float sy = tex.frameHeight() / 16.0f;
            float u = Math.min(f.u1(), f.u2()) * sx;
            float v = Math.min(f.v1(), f.v2()) * sy + tex.currentFrame() * tex.frameHeight();
            int rw = Math.max(1, Math.round(Math.abs(f.u2() - f.u1()) * sx));
            int rh = Math.max(1, Math.round(Math.abs(f.v2() - f.v1()) * sy));
            context.drawTexture(RenderPipelines.GUI_TEXTURED, tex.id(), x1, y1, u, v, x2 - x1, y2 - y1, rw, rh, tex.width(), tex.height());
        }
        return true;
    }

    /** true, wenn der Style fuer dieses Item ein eigenes 3D-Modell (mit "elements") mitbringt. */
    private boolean isModel3d(StyleDefinition style, String asset) {
        if (style.root() == null || !asset.startsWith("textures/item/")) {
            return false;
        }
        String item = asset.substring("textures/item/".length(), asset.length() - ".png".length());
        return model3dCache.computeIfAbsent(current.name() + "/" + style.id() + "/" + item, key -> {
            Path model = style.root().resolve("assets").resolve("minecraft").resolve("models").resolve("item").resolve(item + ".json");
            try {
                return Files.isRegularFile(model) && Files.readString(model).contains("\"elements\"");
            } catch (java.io.IOException e) {
                return false;
            }
        });
    }

    private boolean hasFile(StyleDefinition style, String asset) {
        if (style.root() == null) {
            return false;
        }
        return styleHasFileCache.computeIfAbsent(current.name() + "/" + style.id() + "/" + asset,
            key -> Files.isRegularFile(style.root().resolve("assets").resolve("minecraft").resolve(asset)));
    }

    private void drawSoundPreview(DrawContext context, StyleDefinition style, int x, int y, int size) {
        PreviewTextures.Entry icon = PreviewTextures.forRoot("icon", null, current.previewAssets().get(0));
        int iconSize = size / 2;
        if (icon != null) {
            drawTile(context, icon, x + (size - iconSize) / 2, y + 8, iconSize, 0xFFFFFFFF);
        }
        if (style.root() == null) {
            return;
        }
        int count = soundCountCache.computeIfAbsent(current.name() + "/" + style.id(), key -> {
            Path sounds = style.root().resolve("assets").resolve("minecraft").resolve("sounds");
            if (!Files.isDirectory(sounds)) {
                return 0;
            }
            try (var files = Files.walk(sounds)) {
                return (int) files.filter(p -> p.toString().endsWith(".ogg")).count();
            } catch (java.io.IOException e) {
                return 0;
            }
        });
        Text label = Text.translatable("arnestyles.gui.sound_count", count);
        int w = this.textRenderer.getWidth(label);
        text(context, label, x + (size - w) / 2, y + size - 16, C_MUTED);
    }

    /** Erste Vorschau-Textur der Kategorie, die der Style selbst enthaelt. Sonst die erste aus Minecraft. */
    private String previewAsset(StyleDefinition style) {
        List<String> assets = current.previewAssets();
        if (style.root() != null && (current.previewKind() == StyleCategory.PreviewKind.TILE
            || current.previewKind() == StyleCategory.PreviewKind.FIT)) {
            computeUniquePreviews();
            String unique = uniquePreviewCache.get(current.name() + "/" + style.id());
            return unique == null || unique.isEmpty() ? assets.get(0) : unique;
        }
        if (style.root() == null || assets.size() == 1) {
            return assets.get(0);
        }
        return previewAssetCache.computeIfAbsent(current.name() + "/" + style.id(), key -> {
            for (String asset : assets) {
                if (Files.isRegularFile(style.root().resolve("assets").resolve("minecraft").resolve(asset))) {
                    return asset;
                }
            }
            return assets.get(0);
        });
    }

    /**
     * Groesse und Mitte des Vorschau-Kristalls. Kristall mit Sockel ist etwa 3,5 Bloecke hoch,
     * seine Mitte liegt ungefaehr 0,6 Bloecke ueber dem Ursprung.
     */
    private static final float CRYSTAL_SCALE = 0.26f;
    private static final float CRYSTAL_Y = 0.6f;
    private static final float CRYSTAL_TILT = 0.35f;

    private void drawCrystal(DrawContext context, StyleDefinition style, int x, int y, int size) {
        PreviewTextures.Entry entry = PreviewTextures.colored(style, previewAsset(style));
        if (entry == null) {
            drawNoPreview(context, x, y, size);
            return;
        }
        PreviewCrystalRenderState state = new PreviewCrystalRenderState();
        state.entityType = EntityType.END_CRYSTAL;
        state.texture = entry.id();
        state.age = (System.currentTimeMillis() % 1_000_000L) / 50.0f;
        state.baseVisible = true;
        state.beamOffset = null;
        state.width = 2.0f;
        state.height = 2.0f;
        state.outlineColor = 0;
        // Die GUI zeichnet nach unten positiv, deshalb wird das Modell wie im Inventar um 180 Grad gedreht.
        // Leicht nach vorne gekippt, damit man auf den Sockel schaut.
        Quaternionf rotation = new Quaternionf().rotateZ((float) Math.PI).rotateX(CRYSTAL_TILT);
        // 3D-Modelle zeichnet Minecraft ohne die Groessen-Matrix, deshalb hier selbst umrechnen
        int sx = Math.round(x * scale);
        int sy = Math.round(y * scale);
        int ss = Math.round(size * scale);
        context.addEntity(state, ss * CRYSTAL_SCALE, new Vector3f(0.0f, CRYSTAL_Y, 0.0f), rotation, null, sx, sy, sx + ss, sy + ss);
    }

    private void drawNoPreview(DrawContext context, int x, int y, int size) {
        if (PreviewTextures.loadingDeferred()) {
            // Vorschau wird gerade nachgeladen (Ladebudget): Karte kurz leer lassen statt "keine Vorschau" aufblitzen
            return;
        }
        Text text = Text.translatable("arnestyles.gui.no_preview");
        int lineY = y + size / 2 - 8;
        for (OrderedText line : this.textRenderer.wrapLines(text, size - 6)) {
            int w = this.textRenderer.getWidth(line);
            text(context, line, x + (size - w) / 2, lineY, C_MUTED);
            lineY += 10;
        }
    }

    StylesPreviews(@Nullable Screen parent) {
        super(parent);
    }
}

package com.arnestyles.client.mods;

import com.arnestyles.ArneStyles;
import com.arnestyles.client.config.ArneStylesConfig;
import com.arnestyles.client.config.ConfigManager;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.AssetInfo;
import net.minecraft.util.Identifier;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Eigener Umhang, nur auf deinem Bildschirm sichtbar (andere Spieler sehen ihn nicht, es gibt keinen Server).
 * Muster und Farben stellt man auf der Mods-Seite ein, oder man legt ein eigenes Bild als cape.png in den Ordner.
 * Die Textur wird nur neu gemalt, wenn sich eine Einstellung aendert.
 */
public final class CustomCape {
    public static final String[] STYLES = {"solid", "gradient", "stripes", "rainbow", "border", "checker", "image"};
    public static final int STYLE_IMAGE = 6;
    private static final int W = 64;
    private static final int H = 32;
    /** Minecraft macht daraus den Textur-Pfad arnestyles:textures/cape/custom.png. */
    private static final AssetInfo.TextureAssetInfo ASSET = new AssetInfo.TextureAssetInfo(Identifier.of("arnestyles", "cape/custom"));
    private static final Identifier TEXTURE = Identifier.of("arnestyles", "textures/cape/custom.png");

    private static long builtKey = Long.MIN_VALUE;
    private static boolean ready;
    private static boolean reloadImage = true;
    private static @Nullable SkinTextures lastBase;
    private static @Nullable SkinTextures lastResult;
    private static boolean lastElytra;

    private CustomCape() {
    }

    public static Path dir() {
        return FabricLoader.getInstance().getConfigDir().resolve("arnestyles").resolve("cape");
    }

    /** Nach "Ordner oeffnen": das eigene Bild beim naechsten Zeichnen neu einlesen. */
    public static void requestReload() {
        reloadImage = true;
        builtKey = Long.MIN_VALUE;
    }

    public static String styleName(int style) {
        int s = Math.max(0, Math.min(STYLES.length - 1, style));
        return net.minecraft.text.Text.translatable("arnestyles.cape.style." + STYLES[s]).getString();
    }

    /**
     * Aus PlayerEntityRenderer.updateRenderState, nur fuer den eigenen Spieler:
     * die Skin-Texturen mit dem eigenen Umhang (und auf Wunsch auch der Elytra) oder die alten, wenn aus.
     */
    public static SkinTextures apply(SkinTextures base) {
        if (!ModSetting.Toggle.CUSTOM_CAPE.isActive() || !ensureTexture()) {
            return base;
        }
        boolean elytra = ConfigManager.get().capeElytra;
        if (base == lastBase && lastResult != null && elytra == lastElytra) {
            return lastResult;
        }
        lastBase = base;
        lastElytra = elytra;
        lastResult = SkinTextures.create(base.body(), ASSET, elytra ? ASSET : base.elytra(), base.model());
        return lastResult;
    }

    /** Textur bauen, falls sich Muster oder Farben geaendert haben. false, wenn es (noch) keine gibt. */
    private static boolean ensureTexture() {
        ArneStylesConfig c = ConfigManager.get();
        int style = Math.round(c.capeStyle);
        long key = ((long) style << 50) ^ ((long) (c.capeRgb & 0xFFFFFF) << 25) ^ (c.capeRgb2 & 0xFFFFFF);
        if (key == builtKey && !reloadImage) {
            return ready;
        }
        builtKey = key;
        NativeImage image = null;
        if (style == STYLE_IMAGE) {
            image = readImage();
            reloadImage = false;
        }
        if (image == null) {
            image = new NativeImage(W, H, true);
            paint(image, style == STYLE_IMAGE ? 0 : style, 0xFF000000 | c.capeRgb, 0xFF000000 | c.capeRgb2);
        }
        MinecraftClient.getInstance().getTextureManager().registerTexture(TEXTURE, new NativeImageBackedTexture(() -> "arnestyles cape", image));
        ready = true;
        return true;
    }

    private static @Nullable NativeImage readImage() {
        Path file = dir().resolve("cape.png");
        if (!Files.isRegularFile(file)) {
            return null;
        }
        try (InputStream in = Files.newInputStream(file)) {
            NativeImage image = NativeImage.read(in);
            if (image.getWidth() < 22 || image.getHeight() < 17) {
                image.close();
                return null;
            }
            return image;
        } catch (IOException | RuntimeException e) {
            ArneStyles.LOGGER.warn("Umhang-Bild {} konnte nicht geladen werden.", file, e);
            return null;
        }
    }

    /** Muster ueber die ganze Textur malen (Umhang vorne/hinten/Seiten und Elytra liegen alle darin). */
    private static void paint(NativeImage image, int style, int a, int b) {
        for (int y = 0; y < H; y++) {
            // Hoehe innerhalb des Umhangs (Vorderseite liegt bei y 1 bis 16)
            float v = Math.max(0.0f, Math.min(1.0f, (y - 1) / 15.0f));
            for (int x = 0; x < W; x++) {
                int color = switch (style) {
                    case 1 -> mix(a, b, v);
                    case 2 -> ((y / 2) % 2 == 0) ? a : b;
                    case 3 -> 0xFF000000 | net.minecraft.util.math.MathHelper.hsvToRgb(v * 0.85f, 0.75f, 1.0f);
                    case 4 -> border(x, y) ? b : a;
                    case 5 -> (((x / 2) + (y / 2)) % 2 == 0) ? a : b;
                    default -> a;
                };
                // Leichte Schattierung zum Rand hin, damit der Umhang nicht flach wirkt
                image.setColorArgb(x, y, shade(color, 1.0f - 0.18f * v));
            }
        }
    }

    /** Rahmen um die Vorder- und Rueckseite des Umhangs (je 10 x 16 Pixel). */
    private static boolean border(int x, int y) {
        boolean front = x >= 1 && x <= 10 && y >= 1 && y <= 16;
        boolean back = x >= 12 && x <= 21 && y >= 1 && y <= 16;
        if (!front && !back) {
            return false;
        }
        int lx = front ? x - 1 : x - 12;
        return lx == 0 || lx == 9 || y == 1 || y == 16;
    }

    private static int mix(int a, int b, float t) {
        int r = Math.round(((a >> 16) & 0xFF) * (1 - t) + ((b >> 16) & 0xFF) * t);
        int g = Math.round(((a >> 8) & 0xFF) * (1 - t) + ((b >> 8) & 0xFF) * t);
        int bl = Math.round((a & 0xFF) * (1 - t) + (b & 0xFF) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    private static int shade(int c, float f) {
        int r = Math.round(((c >> 16) & 0xFF) * f);
        int g = Math.round(((c >> 8) & 0xFF) * f);
        int b = Math.round((c & 0xFF) * f);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }
}

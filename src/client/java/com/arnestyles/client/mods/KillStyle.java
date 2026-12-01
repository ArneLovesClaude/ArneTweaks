package com.arnestyles.client.mods;

import com.arnestyles.client.config.ArneStylesConfig;
import com.arnestyles.client.config.ConfigManager;
import net.minecraft.util.math.MathHelper;

/**
 * Gemeinsame Anpassungen fuer alle Kill-Effekte: Farbe (Standard, feste Farbe oder Regenbogen), Groesse der Welt-Effekte,
 * Lautstaerke und Groesse/Deckkraft der Bildschirm-Effekte. Alles liest direkt aus der Config, legt nichts neu an.
 */
public final class KillStyle {
    public static final int STANDARD = -1;
    public static final int RAINBOW = -2;
    /** Farben zur Auswahl im Menue (in dieser Reihenfolge). */
    public static final int[] PALETTE = {
        STANDARD, 0xFFFFFF, 0xFF3344, 0xFF8A1E, 0xFFD23B, 0x5BFF6A, 0x2EE6D6, 0x3B8CFF, 0x9B5CFF, 0xFF5CC8, 0x1A1A22, RAINBOW
    };

    private KillStyle() {
    }

    private static ArneStylesConfig config() {
        return ConfigManager.get();
    }

    /** true, wenn eine eigene Farbe (oder Regenbogen) gewaehlt ist. */
    public static boolean hasColor() {
        return config().killFxColor != STANDARD;
    }

    /** Eigene Farbe oder die Standardfarbe des Effekts. phase verschiebt den Regenbogen (z. B. Partikel-Nummer). */
    public static int tint(int standard, float phase) {
        int c = config().killFxColor;
        if (c == STANDARD) {
            return standard;
        }
        if (c == RAINBOW) {
            return rainbow(phase);
        }
        return c;
    }

    public static int tint(int standard) {
        return tint(standard, 0.0f);
    }

    /** Regenbogen, der mit der Zeit durchlaeuft. */
    public static int rainbow(float phase) {
        float hue = (System.currentTimeMillis() % 2400L) / 2400.0f + phase * 0.083f;
        return MathHelper.hsvToRgb(hue - (float) Math.floor(hue), 0.75f, 1.0f);
    }

    /** Mischt eine Farbe in Richtung Weiss (fuer helle Kerne). */
    public static int lighten(int rgb, float t) {
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;
        r += (int) ((255 - r) * t);
        g += (int) ((255 - g) * t);
        b += (int) ((255 - b) * t);
        return r << 16 | g << 8 | b;
    }

    public static float size() {
        return config().killFxSize;
    }

    public static float volume() {
        return config().killSoundVolume;
    }

    public static float screenSize() {
        return config().killScreenSize;
    }

    public static float screenOpacity() {
        return config().killScreenOpacity;
    }
}

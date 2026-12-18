package com.arnestyles.client.mods;

import com.arnestyles.ArneStyles;
import net.minecraft.client.gui.screen.Screen;
import org.jspecify.annotations.Nullable;

/**
 * Zeitmessung beim Oeffnen von Menues: Wie lange dauern setScreen (Konstruktor laeuft vorher, init hier drin)
 * und das erste Bild? Steht nur im Log, wenn es spuerbar langsam war. So laesst sich im Spiel sehen,
 * welches Menue haengt und an welcher Stelle. Pro Bild nur ein Vergleich, keine Objekte.
 */
public final class ScreenOpenTiming {
    /** Ab dieser Gesamtdauer wird ein Eintrag geschrieben (ca. zwei Bilder bei 60 FPS). */
    private static final long SLOW_MS = 30;

    private static long setScreenStart;
    private static long setScreenNanos;
    private static long frameStart;
    private static @Nullable Screen pending;

    private ScreenOpenTiming() {
    }

    public static void setScreenStart() {
        setScreenStart = System.nanoTime();
    }

    public static void setScreenEnd(@Nullable Screen screen) {
        setScreenNanos = System.nanoTime() - setScreenStart;
        pending = screen;
        if (screen == null && setScreenNanos / 1_000_000L >= SLOW_MS) {
            ArneStyles.LOGGER.info("Menue schliessen hat {} ms gedauert", setScreenNanos / 1_000_000L);
        }
    }

    public static void frameStart(Screen screen) {
        if (screen == pending) {
            frameStart = System.nanoTime();
        }
    }

    public static void frameEnd(Screen screen) {
        if (screen != pending) {
            return;
        }
        pending = null;
        long setMs = setScreenNanos / 1_000_000L;
        long frameMs = (System.nanoTime() - frameStart) / 1_000_000L;
        if (setMs + frameMs >= SLOW_MS) {
            ArneStyles.LOGGER.info("Menue {} oeffnen: setScreen/init {} ms, erstes Bild {} ms",
                screen.getClass().getName(), setMs, frameMs);
        }
    }
}

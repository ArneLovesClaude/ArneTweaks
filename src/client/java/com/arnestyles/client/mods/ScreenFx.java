package com.arnestyles.client.mods;

import com.arnestyles.client.gui.KillEffectsScreen;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import org.joml.Matrix3x2fStack;

import java.util.Random;

/**
 * Bildschirm-Effekte beim Kill, die nichts mit Minecraft zu tun haben (Banner, Comic, Anime-Schnitt, Glitch ...).
 * Gezeichnet wird als HUD-Ebene ueber allem. Pro Bild wird nichts neu angelegt: Zufallswerte (Risse, Geldscheine)
 * werden beim Ausloesen einmal in feste Arrays geschrieben, das Flackern nutzt einen Hash der Tick-Zahl.
 */
public final class ScreenFx {
    public enum Overlay {
        ELIMINATED("eliminated", 44),
        KO("ko", 38),
        SLASH("slash", 34),
        GLITCH("glitch", 26),
        CRACK("crack", 56),
        MARKER("marker", 26),
        MONEY("money", 64),
        SLOWMO("slowmo", 46);

        public final String key;
        public final int ticks;

        Overlay(String key, int ticks) {
            this.key = key;
            this.ticks = ticks;
        }

        public static Overlay byKey(String key) {
            for (Overlay o : values()) {
                if (o.key.equals(key)) {
                    return o;
                }
            }
            return null;
        }
    }

    private static final String ELIMINATED = "ELIMINIERT";
    private static final String KO = "K.O.!";
    private static final String SLASH_SIGN = "斬";
    private static final String GLITCH_TEXT = "TERMINATED";
    private static final String GLITCH_SUB = "> ziel.exe wurde geloescht";
    private static final String MARKER_TEXT = "+1 KILL";
    private static final String MONEY_TEXT = "KASSIERT!";
    private static final String DOLLAR = "$";
    private static final String SLOWMO_TEXT = "Z E I T L U P E";

    private static final int RAYS = 14;
    private static final int SEGS = 4;
    /** Riss-Strahlen: pro Strahl SEGS Teilstuecke mit Winkel und Laenge (relativ zur Bildschirmhoehe). */
    private static final float[] RAY_ANGLE = new float[RAYS * SEGS];
    private static final float[] RAY_LEN = new float[RAYS * SEGS];
    private static final int BILLS = 34;
    private static final float[] BILL_X = new float[BILLS];
    private static final float[] BILL_SPEED = new float[BILLS];
    private static final float[] BILL_PHASE = new float[BILLS];
    private static final float[] BILL_DELAY = new float[BILLS];
    private static final Random RANDOM = new Random();

    private static Overlay active;
    private static String victim = "";
    private static int startTick;
    private static int clientTicks;

    private ScreenFx() {
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            clientTicks++;
            if (active != null && clientTicks - startTick > active.ticks) {
                active = null;
            }
        });
    }

    public static void trigger(Overlay overlay, String victimName) {
        active = overlay;
        victim = victimName == null ? "" : victimName;
        startTick = clientTicks;
        if (overlay == Overlay.CRACK) {
            float base = RANDOM.nextFloat() * 6.283f;
            for (int r = 0; r < RAYS; r++) {
                float angle = base + r * 6.283f / RAYS + (RANDOM.nextFloat() - 0.5f) * 0.3f;
                for (int s = 0; s < SEGS; s++) {
                    angle += (RANDOM.nextFloat() - 0.5f) * 0.5f;
                    RAY_ANGLE[r * SEGS + s] = angle;
                    RAY_LEN[r * SEGS + s] = 0.05f + RANDOM.nextFloat() * (r % 3 == 0 ? 0.16f : 0.09f);
                }
            }
        } else if (overlay == Overlay.MONEY) {
            for (int i = 0; i < BILLS; i++) {
                BILL_X[i] = RANDOM.nextFloat();
                BILL_SPEED[i] = 0.35f + RANDOM.nextFloat() * 0.35f;
                BILL_PHASE[i] = RANDOM.nextFloat() * 6.283f;
                BILL_DELAY[i] = RANDOM.nextFloat() * 1.2f;
            }
        }
    }

    public static boolean isActive() {
        return active != null;
    }

    /** HUD-Ebene. Im Kill-Effekte-Fenster zeichnet das Fenster die Vorschau selbst (ueber seinen Knoepfen). */
    public static void renderHud(DrawContext context, RenderTickCounter counter) {
        if (active == null || MinecraftClient.getInstance().currentScreen instanceof KillEffectsScreen) {
            return;
        }
        render(context, counter.getTickProgress(false));
    }

    public static void render(DrawContext context, float partial) {
        Overlay overlay = active;
        if (overlay == null) {
            return;
        }
        float age = clientTicks - startTick + partial;
        if (age > overlay.ticks) {
            return;
        }
        TextRenderer tr = MinecraftClient.getInstance().textRenderer;
        int w = context.getScaledWindowWidth();
        int h = context.getScaledWindowHeight();
        float t = age / 20.0f;
        float fade = Math.min(1.0f, (overlay.ticks - age) / 8.0f);
        // Einstellungen einmal pro Bild lesen
        opacity = KillStyle.screenOpacity();
        size = KillStyle.screenSize();
        switch (overlay) {
            case ELIMINATED -> eliminated(context, tr, w, h, t, fade);
            case KO -> ko(context, tr, w, h, t, fade);
            case SLASH -> slash(context, tr, w, h, t, fade);
            case GLITCH -> glitch(context, tr, w, h, t, fade);
            case CRACK -> crack(context, w, h, t, fade);
            case MARKER -> marker(context, tr, w, h, t, fade);
            case MONEY -> money(context, tr, w, h, t, fade);
            case SLOWMO -> slowmo(context, tr, w, h, t, fade);
        }
    }

    // ---- Effekte ----

    /** Deckkraft und Groesse aus den Kill-Effekt-Einstellungen (pro Bild gesetzt). */
    private static float opacity = 1.0f;
    private static float size = 1.0f;

    /** Hauptfarbe eines Effekts, bei eigener Farbe ersetzt. */
    private static int main(int standard) {
        return KillStyle.tint(standard);
    }

    private static void eliminated(DrawContext c, TextRenderer tr, int w, int h, float t, float fade) {
        int cy = (int) (h * 0.30f);
        float open = ease(t / 0.12f);
        int bh = (int) (36 * open);
        c.fill(0, cy - bh / 2, w, cy + bh / 2, argb(0x05050A, 0.72f * fade));
        int lw = (int) (w * ease(t / 0.22f));
        c.fill(w / 2 - lw / 2, cy - bh / 2 - 1, w / 2 + lw / 2, cy - bh / 2, argb(main(0xFF2A3A), fade));
        c.fill(w / 2 - lw / 2, cy + bh / 2, w / 2 + lw / 2, cy + bh / 2 + 1, argb(main(0xFF2A3A), fade));
        float pop = 1.0f - ease(t / 0.14f);
        float scale = 3.0f + 3.5f * pop * pop;
        text(c, tr, ELIMINATED, w / 2f + 1.5f, cy, scale, argb(main(0xFF2A3A), 0.9f * fade), false);
        text(c, tr, ELIMINATED, w / 2f, cy, scale, argb(0xFFFFFF, fade), false);
        if (!victim.isEmpty() && t > 0.15f) {
            text(c, tr, victim, w / 2f, cy + 24, 1.0f, argb(0xC8D0E0, fade * Math.min(1.0f, (t - 0.15f) / 0.15f)), true);
        }
    }

    private static void ko(DrawContext c, TextRenderer tr, int w, int h, float t, float fade) {
        float cx = w * 0.5f;
        float cy = h * 0.34f;
        float k = Math.min(1.0f, t / 0.14f);
        float s = k < 1.0f ? k * 1.25f : 1.25f - 0.25f * Math.min(1.0f, (t - 0.14f) / 0.12f);
        float shake = (1.0f - Math.min(1.0f, t / 0.4f)) * 3.0f;
        float sx = (float) Math.sin(t * 70.0) * shake;
        Matrix3x2fStack m = c.getMatrices();
        // Comic-Stern aus gedrehten Quadraten: schwarzer Rand, gelb, orange innen
        float r = 38 * s * size;
        for (int layer = 0; layer < 3; layer++) {
            int size = (int) (layer == 0 ? r + 4 : layer == 1 ? r : r * 0.62f);
            int color = layer == 0 ? argb(0x101010, fade) : layer == 1 ? argb(KillStyle.lighten(main(0xFFE14A), 0.0f), fade) : argb(main(0xFF8A1E), fade);
            for (int i = 0; i < 6; i++) {
                m.pushMatrix();
                m.translate(cx + sx, cy);
                m.rotate(i * 0.2618f + t * 0.6f);
                c.fill(-size, -size, size, size, color);
                m.popMatrix();
            }
        }
        m.pushMatrix();
        m.translate(cx + sx, cy + 2);
        m.rotate(-0.16f);
        float ts = 4.2f * s;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                if (dx != 0 || dy != 0) {
                    text(c, tr, KO, dx * 1.2f, dy * 1.2f, ts, argb(0x000000, fade), false);
                }
            }
        }
        text(c, tr, KO, 0, 0, ts, argb(main(0xE8202A), fade), false);
        m.popMatrix();
    }

    private static void slash(DrawContext c, TextRenderer tr, int w, int h, float t, float fade) {
        // Kinobalken
        int bar = (int) (h * 0.11f * ease(t / 0.15f));
        c.fill(0, 0, w, bar, argb(0x000000, fade));
        c.fill(0, h - bar, w, h, argb(0x000000, fade));
        if (t > 0.08f && t < 0.5f) {
            c.fill(0, 0, w, h, argb(0xFFFFFF, 0.45f * (1.0f - (t - 0.08f) / 0.42f)));
        }
        float diag = (float) Math.sqrt(w * w + h * h);
        float len = diag * ease(t / 0.09f);
        float thick = t < 0.09f ? 1.5f : t < 0.3f ? 1.5f + 4.0f * (float) Math.sin((t - 0.09f) / 0.21f * Math.PI) : 1.0f;
        Matrix3x2fStack m = c.getMatrices();
        m.pushMatrix();
        m.translate(w / 2f, h / 2f);
        m.rotate(-0.38f);
        int half = (int) (len / 2);
        int th = Math.max(1, (int) thick);
        c.fill(-half, -th - 3, half, -th - 2, argb(main(0xFF2040), 0.8f * fade));
        c.fill(-half, -th, half, th, argb(0xFFFFFF, fade));
        c.fill(-half, th + 2, half, th + 3, argb(main(0xFF2040), 0.8f * fade));
        m.popMatrix();
        if (t > 0.15f) {
            float a = fade * Math.min(1.0f, (t - 0.15f) / 0.15f);
            text(c, tr, SLASH_SIGN, w * 0.80f + 2, h * 0.42f + 2, 5.0f, argb(main(0xC0102A), a), false);
            text(c, tr, SLASH_SIGN, w * 0.80f, h * 0.42f, 5.0f, argb(0xFFFFFF, a), false);
        }
    }

    private static void glitch(DrawContext c, TextRenderer tr, int w, int h, float t, float fade) {
        int frame = clientTicks;
        float power = t < 0.35f ? 1.0f : Math.max(0.25f, 1.0f - (t - 0.35f) * 1.2f);
        int bars = (int) (14 * power);
        for (int i = 0; i < bars; i++) {
            int hv = hash(frame * 31 + i);
            int y = (hv & 0x3FF) % Math.max(1, h);
            int bh = 2 + ((hv >>> 10) & 7);
            int kind = (hv >>> 14) & 3;
            int color = kind == 0 ? argb(0x00F0FF, 0.35f) : kind == 1 ? argb(0xFF00D0, 0.35f) : kind == 2 ? argb(0x000000, 0.7f) : argb(0xFFFFFF, 0.25f);
            int off = ((hv >>> 17) & 31) - 16;
            c.fill(Math.max(0, off), y, Math.min(w, w + off), y + bh, argb(color & 0xFFFFFF, ((color >>> 24) / 255.0f) * fade));
        }
        float jx = ((hash(frame) & 7) - 3) * power;
        float cx = w / 2f + jx;
        float cy = h * 0.34f;
        float split = 2.5f * power;
        text(c, tr, GLITCH_TEXT, cx - split, cy, 3.2f, argb(0x00F0FF, 0.85f * fade), false);
        text(c, tr, GLITCH_TEXT, cx + split, cy, 3.2f, argb(0xFF00D0, 0.85f * fade), false);
        text(c, tr, GLITCH_TEXT, cx, cy, 3.2f, argb(0xFFFFFF, fade), false);
        if ((hash(frame + 7) & 3) != 0) {
            text(c, tr, GLITCH_SUB, w / 2f, cy + 22, 1.0f, argb(0x7CFF9A, fade), true);
        }
    }

    private static void crack(DrawContext c, int w, int h, float t, float fade) {
        if (t < 0.1f) {
            c.fill(0, 0, w, h, argb(0xFFFFFF, 0.35f * (1.0f - t / 0.1f)));
        }
        float reveal = ease(t / 0.12f);
        Matrix3x2fStack m = c.getMatrices();
        float ox = w * 0.5f;
        float oy = h * 0.5f;
        for (int pass = 0; pass < 2; pass++) {
            int color = pass == 0 ? argb(0x000000, 0.45f * fade) : argb(0xF4F8FF, 0.85f * fade);
            int th = pass == 0 ? 2 : 1;
            for (int r = 0; r < RAYS; r++) {
                float x = ox;
                float y = oy;
                for (int s = 0; s < SEGS; s++) {
                    if (s >= SEGS * reveal + 1) {
                        break;
                    }
                    float angle = RAY_ANGLE[r * SEGS + s];
                    float len = RAY_LEN[r * SEGS + s] * h;
                    m.pushMatrix();
                    m.translate(x, y);
                    m.rotate(angle);
                    c.fill(0, -th / 2 - (pass == 0 ? 1 : 0), (int) len + 1, th - th / 2, color);
                    m.popMatrix();
                    x += (float) Math.cos(angle) * len;
                    y += (float) Math.sin(angle) * len;
                }
            }
        }
        // kleiner Einschlag in der Mitte
        c.fill((int) ox - 3, (int) oy - 3, (int) ox + 3, (int) oy + 3, argb(0xFFFFFF, 0.6f * fade));
    }

    private static void marker(DrawContext c, TextRenderer tr, int w, int h, float t, float fade) {
        float cx = w / 2f;
        float cy = h / 2f;
        float pop = 1.0f + 0.9f * (1.0f - ease(t / 0.1f));
        Matrix3x2fStack m = c.getMatrices();
        for (int pass = 0; pass < 2; pass++) {
            int color = pass == 0 ? argb(0x000000, 0.5f * fade) : argb(main(0xFF2A2A), fade);
            int grow = pass == 0 ? 1 : 0;
            for (int i = 0; i < 4; i++) {
                m.pushMatrix();
                m.translate(cx, cy);
                m.rotate(0.7854f + i * 1.5708f);
                m.scale(pop * size, pop * size);
                c.fill(4 - grow, -1 - grow, 13 + grow, 1 + grow, color);
                m.popMatrix();
            }
        }
        float rise = ease(t / 0.6f) * 12;
        text(c, tr, MARKER_TEXT, cx + 34, cy - 10 - rise, 1.2f, argb(0xFFD43B, fade), true);
    }

    private static void money(DrawContext c, TextRenderer tr, int w, int h, float t, float fade) {
        Matrix3x2fStack m = c.getMatrices();
        for (int i = 0; i < BILLS; i++) {
            float lt = t - BILL_DELAY[i];
            if (lt < 0) {
                continue;
            }
            float x = BILL_X[i] * w + (float) Math.sin(lt * 3.0f + BILL_PHASE[i]) * 14;
            float y = -12 + lt * BILL_SPEED[i] * h;
            if (y > h + 12) {
                continue;
            }
            m.pushMatrix();
            m.translate(x, y);
            m.rotate((float) Math.sin(lt * 2.4f + BILL_PHASE[i]) * 0.7f);
            float flip = (float) Math.cos(lt * 5.0f + BILL_PHASE[i]);
            m.scale(1.0f, 0.35f + 0.65f * Math.abs(flip));
            c.fill(-9, -5, 9, 5, argb(0x14532A, fade));
            c.fill(-8, -4, 8, 4, argb(0x3FAE55, fade));
            c.fill(-3, -3, 3, 3, argb(0x86DB8F, fade));
            text(c, tr, DOLLAR, 0, 0.5f, 0.75f, argb(0x14532A, fade), false);
            m.popMatrix();
        }
        float pop = 1.0f - ease(t / 0.15f);
        text(c, tr, MONEY_TEXT, w / 2f + 1, h * 0.26f + 1, 3.0f + 2.0f * pop, argb(0x7A4A00, fade), false);
        text(c, tr, MONEY_TEXT, w / 2f, h * 0.26f, 3.0f + 2.0f * pop, argb(0xFFD43B, fade), false);
    }

    private static void slowmo(DrawContext c, TextRenderer tr, int w, int h, float t, float fade) {
        float in = ease(t / 0.25f) * fade;
        c.fill(0, 0, w, h, argb(KillStyle.hasColor() ? main(0x1A2440) : 0x1A2440, 0.22f * in));
        // Vignette aus Rahmen mit abnehmender Deckkraft
        int steps = 14;
        int band = Math.max(2, Math.min(w, h) / 40);
        for (int i = 0; i < steps; i++) {
            float a = 0.09f * in * (1.0f - i / (float) steps);
            int o = i * band;
            int col = argb(0x000000, a);
            c.fill(0, o, w, o + band, col);
            c.fill(0, h - o - band, w, h - o, col);
            c.fill(o, o + band, o + band, h - o - band, col);
            c.fill(w - o - band, o + band, w - o, h - o - band, col);
        }
        // Tempo-Linien, die langsam nach links ziehen
        for (int i = 0; i < 12; i++) {
            int hv = hash(i * 977 + 13);
            int y = (int) (h * (0.1f + 0.8f * ((hv & 0xFF) / 255.0f)));
            float speed = 0.15f + ((hv >>> 8) & 0xFF) / 255.0f * 0.25f;
            int len = 30 + ((hv >>> 16) & 63);
            float x = w - ((t * speed * w + ((hv >>> 4) & 0x3FF)) % (w + len));
            c.fill((int) x, y, (int) x + len, y + 1, argb(0xFFFFFF, 0.25f * in));
        }
        text(c, tr, SLOWMO_TEXT, w / 2f, h * 0.30f, 2.2f, argb(KillStyle.lighten(main(0xE6ECFF), 0.6f), in), true);
    }

    // ---- Hilfen ----

    /** Text mittig um (x, y), skaliert. */
    private static void text(DrawContext c, TextRenderer tr, String s, float x, float y, float scale, int color, boolean shadow) {
        if ((color >>> 24) < 6) {
            return;
        }
        Matrix3x2fStack m = c.getMatrices();
        m.pushMatrix();
        m.translate(x, y);
        m.scale(scale * size, scale * size);
        c.drawText(tr, s, -tr.getWidth(s) / 2, -4, color, shadow);
        m.popMatrix();
    }

    private static int argb(int rgb, float alpha) {
        int a = (int) (Math.max(0.0f, Math.min(1.0f, alpha * opacity)) * 255.0f);
        return (a << 24) | (rgb & 0xFFFFFF);
    }

    private static float ease(float x) {
        float k = Math.max(0.0f, Math.min(1.0f, x));
        return 1.0f - (1.0f - k) * (1.0f - k) * (1.0f - k);
    }

    private static int hash(int x) {
        x ^= x >>> 16;
        x *= 0x7FEB352D;
        x ^= x >>> 15;
        x *= 0x846CA68B;
        x ^= x >>> 16;
        return x & 0x7FFFFFFF;
    }
}

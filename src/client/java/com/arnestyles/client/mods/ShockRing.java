package com.arnestyles.client.mods;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.Arrays;

/**
 * Schockwelle als echter Ring: zwei durchgehende, leuchtende Linien (weisser Kern, hellblauer Schein), die sich flach
 * um den Kill-Punkt ausbreiten und verblassen. Gezeichnet als Flaechen mit additiver Mischung (wie Blitze), dadurch
 * leuchtet der Ring auch vor hellem Himmel. Zeitbasis sind Ticks plus Teil-Tick, also fluessig und unabhaengig von FPS.
 */
public final class ShockRing {
    private static final int MAX = 8;
    private static final int SEGMENTS = 72;
    private static final int CORE = 0xFFFFFF;
    private static final int GLOW = 0x8EC2FF;
    /** Hoehe ueber den Fuessen des Opfers. */
    private static final double HEIGHT = 0.5;

    /** Ein Ring: Startzeit, Verzoegerung, Lebensdauer (Ticks), Start- und Endradius, Helligkeit, Breite des Scheins. */
    private record Spec(int delay, int life, float r0, float r1, float bright, float glowIn, float glowOut) {
    }

    /** Aussen ein grosser, schwacher Ring, innen ein kleinerer, heller (wie im Referenzvideo). */
    private static final Spec[] RINGS = {
        new Spec(0, 18, 0.3f, 5.6f, 0.75f, 0.30f, 0.55f),
        new Spec(3, 17, 0.2f, 3.3f, 1.00f, 0.22f, 0.40f),
    };

    /** Feste Arrays statt Objekte pro Kill, damit beim Zeichnen nichts angelegt wird. */
    private static final double[] X = new double[MAX];
    private static final double[] Y = new double[MAX];
    private static final double[] Z = new double[MAX];
    private static final long[] START = new long[MAX];
    private static final float[] SIZE = new float[MAX];
    /** Farbe beim Start: KillStyle.STANDARD, KillStyle.RAINBOW oder RGB. */
    private static final int[] COLOR = new int[MAX];
    private static final boolean[] USED = new boolean[MAX];
    private static long ticks;

    /** Radien und Farben der Baender quer zur Linie (von innen nach aussen), pro Bild neu befuellt. */
    private static final float[] BAND_R = new float[6];
    private static final int[] BAND_C = new int[6];
    private static final float[] COS = new float[SEGMENTS + 1];
    private static final float[] SIN = new float[SEGMENTS + 1];

    static {
        for (int i = 0; i <= SEGMENTS; i++) {
            double a = i * MathHelper.TAU / SEGMENTS;
            COS[i] = (float) Math.cos(a);
            SIN[i] = (float) Math.sin(a);
        }
    }

    private ShockRing() {
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            ticks++;
            if (client.world == null) {
                Arrays.fill(USED, false);
            }
        });
        WorldRenderEvents.AFTER_ENTITIES.register(ShockRing::render);
    }

    public static void spawn(double x, double y, double z, float size) {
        int slot = 0;
        long oldest = Long.MAX_VALUE;
        for (int i = 0; i < MAX; i++) {
            if (!USED[i]) {
                slot = i;
                break;
            }
            if (START[i] < oldest) {
                oldest = START[i];
                slot = i;
            }
        }
        X[slot] = x;
        Y[slot] = y + HEIGHT;
        Z[slot] = z;
        START[slot] = ticks;
        SIZE[slot] = size;
        COLOR[slot] = com.arnestyles.client.config.ConfigManager.get().killFxColor;
        USED[slot] = true;
    }

    private static void render(WorldRenderContext context) {
        boolean any = false;
        for (boolean u : USED) {
            any |= u;
        }
        if (!any) {
            return;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        float now = ticks + client.getRenderTickCounter().getTickProgress(false);
        Vec3d cam = client.gameRenderer.getCamera().getCameraPos();
        MatrixStack matrices = context.matrices();
        VertexConsumer buffer = context.consumers().getBuffer(RenderLayers.lightning());
        for (int i = 0; i < MAX; i++) {
            if (!USED[i]) {
                continue;
            }
            float age = now - START[i];
            boolean alive = false;
            matrices.push();
            matrices.translate(X[i] - cam.x, Y[i] - cam.y, Z[i] - cam.z);
            MatrixStack.Entry entry = matrices.peek();
            for (Spec s : RINGS) {
                float p = (age - s.delay) / s.life;
                if (p < 0.0f) {
                    alive = true;
                    continue;
                }
                if (p >= 1.0f) {
                    continue;
                }
                alive = true;
                drawRing(buffer, entry, s, p, SIZE[i], COLOR[i]);
            }
            matrices.pop();
            if (!alive) {
                USED[i] = false;
            }
        }
    }

    private static void drawRing(VertexConsumer buffer, MatrixStack.Entry entry, Spec s, float p, float size, int color) {
        float e = 1.0f - (1.0f - p) * (1.0f - p) * (1.0f - p);
        float r = (s.r0 + (s.r1 - s.r0) * e) * size;
        int glowRgb = GLOW;
        int coreRgb = CORE;
        if (color != KillStyle.STANDARD) {
            glowRgb = color == KillStyle.RAINBOW ? KillStyle.rainbow(s.delay) : color;
            coreRgb = KillStyle.lighten(glowRgb, 0.65f);
        }
        // Kurz aufblitzen, dann gleichmaessig ausblenden.
        float a = s.bright * Math.min(1.0f, p * 8.0f) * (1.0f - p) * (1.0f - p * 0.35f);
        // Mit wachsendem Radius wird die Linie etwas breiter und weicher.
        float grow = 0.7f + 0.6f * e;
        float core = 0.05f * grow * size;
        float gi = s.glowIn * grow * size;
        float go = s.glowOut * grow * size;
        BAND_R[0] = Math.max(0.0f, r - gi);
        BAND_R[1] = Math.max(0.0f, r - core - gi * 0.35f);
        BAND_R[2] = Math.max(0.0f, r - core);
        BAND_R[3] = r + core;
        BAND_R[4] = r + core + go * 0.3f;
        BAND_R[5] = r + go;
        BAND_C[0] = argb(0.0f, glowRgb);
        BAND_C[1] = argb(a * 0.45f, glowRgb);
        BAND_C[2] = argb(a, coreRgb);
        BAND_C[3] = argb(a, coreRgb);
        BAND_C[4] = argb(a * 0.5f, glowRgb);
        BAND_C[5] = argb(0.0f, glowRgb);
        for (int seg = 0; seg < SEGMENTS; seg++) {
            float c0 = COS[seg];
            float s0 = SIN[seg];
            float c1 = COS[seg + 1];
            float s1 = SIN[seg + 1];
            for (int b = 0; b < 5; b++) {
                float ra = BAND_R[b];
                float rb = BAND_R[b + 1];
                int ca = BAND_C[b];
                int cb = BAND_C[b + 1];
                // Oberseite
                buffer.vertex(entry, c0 * ra, 0.0f, s0 * ra).color(ca);
                buffer.vertex(entry, c0 * rb, 0.0f, s0 * rb).color(cb);
                buffer.vertex(entry, c1 * rb, 0.0f, s1 * rb).color(cb);
                buffer.vertex(entry, c1 * ra, 0.0f, s1 * ra).color(ca);
                // Unterseite (Rueckseiten werden sonst weggelassen)
                buffer.vertex(entry, c1 * ra, 0.0f, s1 * ra).color(ca);
                buffer.vertex(entry, c1 * rb, 0.0f, s1 * rb).color(cb);
                buffer.vertex(entry, c0 * rb, 0.0f, s0 * rb).color(cb);
                buffer.vertex(entry, c0 * ra, 0.0f, s0 * ra).color(ca);
            }
        }
    }

    private static int argb(float alpha, int rgb) {
        int a = Math.max(0, Math.min(255, (int) (alpha * 255.0f)));
        return a << 24 | rgb;
    }
}

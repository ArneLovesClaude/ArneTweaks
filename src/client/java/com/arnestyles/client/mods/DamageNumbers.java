package com.arnestyles.client.mods;

import com.arnestyles.client.config.ArneStylesConfig;
import com.arnestyles.client.config.ConfigManager;
import it.unimi.dsi.fastutil.ints.Int2FloatOpenHashMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Schadenszahlen: wenn ein Lebewesen in der Naehe Leben verliert, steigt eine Zahl ueber ihm auf
 * (optional auch gruene Zahlen beim Heilen). Nur auf deinem Bildschirm.
 * Das Leben wird einmal pro Tick verglichen; beim Zeichnen werden nur die fertigen Zahlen gemalt.
 */
public final class DamageNumbers {
    private static final double RANGE = 32.0;
    private static final int MAX_NUMBERS = 64;
    private static final int FULL_LIGHT = 0xF000F0;

    private static final class Number {
        double x;
        double y;
        double z;
        String text = "";
        int rgb;
        long startMs;
    }

    private static final List<Number> NUMBERS = new ArrayList<>();
    /** Freie Zahlen zum Wiederverwenden (keine neuen Objekte bei jedem Treffer). */
    private static final List<Number> POOL = new ArrayList<>();
    private static Int2FloatOpenHashMap health = new Int2FloatOpenHashMap();
    private static Int2FloatOpenHashMap nextHealth = new Int2FloatOpenHashMap();

    private DamageNumbers() {
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(DamageNumbers::tick);
        WorldRenderEvents.AFTER_ENTITIES.register(DamageNumbers::render);
    }

    private static boolean active() {
        return ModSetting.Toggle.DAMAGE_NUMBERS.isActive();
    }

    private static void tick(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (player == null || client.world == null || !active()) {
            health.clear();
            NUMBERS.clear();
            return;
        }
        ArneStylesConfig config = ConfigManager.get();
        nextHealth.clear();
        double range2 = RANGE * RANGE;
        for (Entity entity : client.world.getEntities()) {
            if (!(entity instanceof LivingEntity living) || entity == player || entity instanceof ArmorStandEntity
                || entity.squaredDistanceTo(player) > range2) {
                continue;
            }
            float now = living.getHealth() + living.getAbsorptionAmount();
            int id = entity.getId();
            if (health.containsKey(id)) {
                float diff = now - health.get(id);
                if (diff < -0.05f) {
                    spawn(living, -diff, false, config);
                } else if (diff > 0.05f && config.damageNumbersHeal) {
                    spawn(living, diff, true, config);
                }
            }
            nextHealth.put(id, now);
        }
        // Tauschen statt neu anlegen: Lebewesen, die weg sind, fallen so automatisch heraus
        Int2FloatOpenHashMap old = health;
        health = nextHealth;
        nextHealth = old;

        long now = System.currentTimeMillis();
        long lifetime = Math.round(config.damageNumbersTime * 1000.0f);
        for (int i = NUMBERS.size() - 1; i >= 0; i--) {
            if (now - NUMBERS.get(i).startMs > lifetime) {
                POOL.add(NUMBERS.remove(i));
            }
        }
    }

    private static void spawn(LivingEntity entity, float amount, boolean heal, ArneStylesConfig config) {
        if (NUMBERS.size() >= MAX_NUMBERS) {
            POOL.add(NUMBERS.remove(0));
        }
        Number n = POOL.isEmpty() ? new Number() : POOL.remove(POOL.size() - 1);
        ThreadLocalRandom random = ThreadLocalRandom.current();
        // Etwas verstreut, damit schnelle Treffer nicht genau uebereinander liegen
        n.x = entity.getX() + (random.nextDouble() - 0.5) * entity.getWidth();
        n.y = entity.getY() + entity.getHeight() + 0.25;
        n.z = entity.getZ() + (random.nextDouble() - 0.5) * entity.getWidth();
        float shown = config.damageNumbersHearts ? amount / 2.0f : amount;
        String value = shown == Math.round(shown) ? String.valueOf(Math.round(shown)) : String.format(Locale.ROOT, "%.1f", shown);
        String suffix = config.damageNumbersHearts ? "\u2764" : "";
        n.text = (heal ? "+" : "-") + value + suffix;
        n.rgb = (heal ? config.damageHealRgb : config.damageNumberRgb) & 0xFFFFFF;
        n.startMs = System.currentTimeMillis();
        NUMBERS.add(n);
    }

    private static void render(WorldRenderContext context) {
        if (NUMBERS.isEmpty() || !active()) {
            return;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        ArneStylesConfig config = ConfigManager.get();
        Camera camera = client.gameRenderer.getCamera();
        Vec3d cam = camera.getCameraPos();
        MatrixStack matrices = context.matrices();
        TextRenderer font = client.textRenderer;
        long now = System.currentTimeMillis();
        float lifetime = Math.max(0.1f, config.damageNumbersTime) * 1000.0f;
        float size = 0.025f * config.damageNumbersSize;
        for (Number n : NUMBERS) {
            float progress = Math.min(1.0f, (now - n.startMs) / lifetime);
            // Steigt auf und wird langsamer, im letzten Drittel ausblenden
            double rise = 0.8 * (1.0 - (1.0 - progress) * (1.0 - progress));
            float alpha = progress < 0.66f ? 1.0f : 1.0f - (progress - 0.66f) / 0.34f;
            int a = Math.max(8, Math.round(alpha * 255.0f));
            int color = (a << 24) | n.rgb;
            // Kurz groesser beim Erscheinen
            float pop = progress < 0.1f ? 1.0f + (0.1f - progress) * 4.0f : 1.0f;
            matrices.push();
            matrices.translate(n.x - cam.x, n.y + rise - cam.y, n.z - cam.z);
            matrices.multiply(camera.getRotation());
            matrices.scale(size * pop, -size * pop, size * pop);
            Matrix4f matrix = matrices.peek().getPositionMatrix();
            float x = -font.getWidth(n.text) / 2.0f;
            font.draw(n.text, x, 0.0f, color, true, matrix, context.consumers(), TextRenderer.TextLayerType.NORMAL, 0, FULL_LIGHT);
            matrices.pop();
        }
    }
}

package com.arnestyles.client.mods;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.particle.TintedParticleEffect;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.random.Random;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

/**
 * Eigene Kill-Effekte (nur bei dir sichtbar), die es so in Minecraft nicht gibt.
 * Jeder Effekt ist eine kleine Animation ueber mehrere Ticks aus Partikeln und Sounds.
 * Testen: /arnetweaks killfx <name> (oder "all") spielt den Effekt 6 Bloecke vor dir ab.
 */
public final class KillFx {
    /** Alle Effekte; key = Name im Befehl und spaeter in der Config, ticks = Dauer der Animation. */
    public enum Effect {
        SOUL_RISE("soul_rise", 50),
        BLACK_HOLE("black_hole", 42),
        SHOCKWAVE("shockwave", 18),
        LIGHT_PILLAR("light_pillar", 34),
        SKULL("skull", 46),
        GG("gg", 46),
        BLOOD("blood", 14),
        SHATTER("shatter", 8),
        ICE_BURST("ice_burst", 14),
        TORNADO("tornado", 50),
        CONFETTI("confetti", 24),
        HEART_RAIN("heart_rain", 34),
        ZAP("zap", 20);

        public final String key;
        public final int ticks;

        Effect(String key, int ticks) {
            this.key = key;
            this.ticks = ticks;
        }

        public static Effect byKey(String key) {
            for (Effect e : values()) {
                if (e.key.equals(key)) {
                    return e;
                }
            }
            return null;
        }
    }

    private static final class Active {
        final Effect effect;
        final double x;
        final double y;
        final double z;
        /** Rechts-Vektor aus Sicht des Spielers (fuer Bilder aus Partikeln, die zu dir zeigen). */
        final double rightX;
        final double rightZ;
        int age;

        Active(Effect effect, double x, double y, double z, float viewerYaw) {
            this.effect = effect;
            this.x = x;
            this.y = y;
            this.z = z;
            double yaw = Math.toRadians(viewerYaw);
            this.rightX = -Math.cos(yaw);
            this.rightZ = -Math.sin(yaw);
        }
    }

    private static final List<Active> ACTIVE = new ArrayList<>();
    /** Fuer "all": Effekte nacheinander im Abstand von 3 Sekunden. */
    private static final List<Effect> QUEUE = new ArrayList<>();
    private static int queueDelay;

    private static final String[] SKULL_IMG = {
        "..XXXXX..",
        ".XXXXXXX.",
        "XXXXXXXXX",
        "XEEXXXEEX",
        "XEEXXXEEX",
        "XXXXEXXXX",
        ".XXXXXXX.",
        "..XEXEX..",
        "..XXXXX..",
    };
    private static final String[] G_IMG = {".XXX.", "X...X", "X....", "X.XXX", "X...X", "X...X", ".XXX."};
    private static final String[] GG_IMG = new String[G_IMG.length];
    static {
        for (int i = 0; i < G_IMG.length; i++) {
            GG_IMG[i] = G_IMG[i] + "." + G_IMG[i];
        }
    }
    private static final int[] CONFETTI_COLORS = {0xFF3B5C, 0xFFD23B, 0x3BE8FF, 0x7CFF3B, 0xB03BFF, 0xFF8A1A, 0xFFFFFF};

    private KillFx() {
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(KillFx::tick);
        ShockRing.register();
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> dispatcher.register(
            ClientCommandManager.literal("arnetweaks").then(ClientCommandManager.literal("killfx")
                .then(ClientCommandManager.argument("effect", StringArgumentType.word())
                    .suggests((c, builder) -> {
                        builder.suggest("all");
                        for (Effect e : Effect.values()) {
                            builder.suggest(e.key);
                        }
                        return builder.buildFuture();
                    })
                    .executes(c -> test(StringArgumentType.getString(c, "effect").toLowerCase(Locale.ROOT)))))));
    }

    private static int test(String key) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) {
            return 0;
        }
        if (key.equals("all")) {
            QUEUE.clear();
            QUEUE.addAll(List.of(Effect.values()));
            queueDelay = 0;
            return 1;
        }
        Effect effect = Effect.byKey(key);
        if (effect == null) {
            client.player.sendMessage(Text.literal("Unbekannter Effekt: " + key), false);
            return 0;
        }
        playInFront(client, effect, 6.0);
        return 1;
    }

    /** Spielt einen Effekt in festem Abstand vor dem Spieler ab (Test und Demo). */
    public static void playInFront(MinecraftClient client, Effect effect, double distance) {
        if (client.player == null) {
            return;
        }
        float yaw = client.player.getYaw();
        double rad = Math.toRadians(yaw);
        double x = client.player.getX() - Math.sin(rad) * distance;
        double z = client.player.getZ() + Math.cos(rad) * distance;
        play(effect, x, client.player.getY(), z, yaw);
    }

    /** Startet einen Effekt an einer Stelle. viewerYaw = Blickrichtung des Spielers (fuer Partikel-Bilder). */
    public static void play(Effect effect, double x, double y, double z, float viewerYaw) {
        ACTIVE.add(new Active(effect, x, y, z, viewerYaw));
    }

    private static void tick(MinecraftClient client) {
        ClientWorld world = client.world;
        if (world == null) {
            ACTIVE.clear();
            QUEUE.clear();
            return;
        }
        if (!QUEUE.isEmpty() && --queueDelay <= 0) {
            Effect next = QUEUE.remove(0);
            playInFront(client, next, 6.0);
            if (client.player != null) {
                client.player.sendMessage(Text.literal("Kill-Effekt: " + next.key), true);
            }
            queueDelay = 60;
        }
        Iterator<Active> it = ACTIVE.iterator();
        while (it.hasNext()) {
            Active a = it.next();
            run(world, a);
            if (++a.age >= a.effect.ticks) {
                it.remove();
            }
        }
    }

    // ------------------------------------------------------------------ Hilfen

    private static void particle(ClientWorld w, ParticleEffect p, double x, double y, double z, double vx, double vy, double vz) {
        w.addParticleClient(p, true, true, x, y, z, vx, vy, vz);
    }

    private static void sound(ClientWorld w, Active a, SoundEvent s, float volume, float pitch) {
        float v = KillStyle.volume();
        if (v > 0.0f) {
            w.playSoundClient(a.x, a.y, a.z, s, SoundCategory.PLAYERS, volume * v, pitch, false);
        }
    }

    private static DustParticleEffect dust(int rgb, float scale) {
        return new DustParticleEffect(rgb, scale);
    }

    /** Dunkelt eine Farbe ab (f = 0..1). */
    private static int scale(int rgb, float f) {
        return ((int) (((rgb >> 16) & 0xFF) * f)) << 16 | ((int) (((rgb >> 8) & 0xFF) * f)) << 8 | (int) ((rgb & 0xFF) * f);
    }

    private static BlockStateParticleEffect block(BlockState state) {
        return new BlockStateParticleEffect(ParticleTypes.BLOCK, state);
    }

    /** Zeichnet ein Bild aus Partikeln, das zum Spieler zeigt. */
    private static void image(ClientWorld w, Active a, String[] img, double centerY, double pixel, int boneColor, int darkColor) {
        int h = img.length;
        int width = img[0].length();
        for (int row = 0; row < h; row++) {
            for (int col = 0; col < width; col++) {
                char ch = img[row].charAt(col);
                if (ch == '.') {
                    continue;
                }
                double ox = (col - (width - 1) / 2.0) * pixel;
                double oy = ((h - 1) / 2.0 - row) * pixel;
                int color = ch == 'E' ? darkColor : boneColor;
                particle(w, dust(color, ch == 'E' ? 0.8f : 0.9f), a.x + a.rightX * ox, centerY + oy, a.z + a.rightZ * ox, 0, 0, 0);
            }
        }
    }

    // ------------------------------------------------------------------ Effekte

    private static void run(ClientWorld w, Active a) {
        Random r = w.getRandom();
        int t = a.age;
        // Groesse aus den Kill-Effekt-Einstellungen (1.0 = normal)
        double S = KillStyle.size();
        switch (a.effect) {
            case SOUL_RISE -> {
                if (t == 0) {
                    sound(w, a, SoundEvents.PARTICLE_SOUL_ESCAPE.value(), 2.0f, 0.8f);
                    sound(w, a, SoundEvents.ENTITY_WITHER_AMBIENT, 0.4f, 1.6f);
                }
                for (int k = 0; k < 3; k++) {
                    double ang = t * 0.35 + k * MathHelper.TAU / 3;
                    double rad = (0.9 * (1 - t / 55.0) + 0.15) * S;
                    double yy = a.y + 0.2 + t * 0.07 * S;
                    particle(w, ParticleTypes.SOUL_FIRE_FLAME, a.x + Math.cos(ang) * rad, yy, a.z + Math.sin(ang) * rad, 0, 0.01, 0);
                }
                if (t % 4 == 0) {
                    particle(w, ParticleTypes.SOUL, a.x + r.nextGaussian() * 0.3 * S, a.y + 0.5 + t * 0.06 * S, a.z + r.nextGaussian() * 0.3 * S, 0, 0.05, 0);
                    if (KillStyle.hasColor()) {
                        particle(w, dust(KillStyle.tint(0, t), 1.2f), a.x + r.nextGaussian() * 0.3 * S, a.y + 0.5 + t * 0.06 * S, a.z + r.nextGaussian() * 0.3 * S, 0, 0.02, 0);
                    }
                }
            }
            case BLACK_HOLE -> {
                double cy = a.y + 1.4;
                if (t == 0) {
                    sound(w, a, SoundEvents.ENTITY_EVOKER_CAST_SPELL, 1.0f, 0.6f);
                }
                if (t < 32) {
                    for (int i = 0; i < 14; i++) {
                        double th = r.nextDouble() * MathHelper.TAU;
                        double ph = r.nextDouble() * Math.PI;
                        double d = 2.5 * S;
                        particle(w, ParticleTypes.PORTAL, a.x, cy, a.z,
                            Math.sin(ph) * Math.cos(th) * d, Math.cos(ph) * d, Math.sin(ph) * Math.sin(th) * d);
                    }
                    double ring = (2.2 * (1 - t / 32.0) + 0.2) * S;
                    for (int i = 0; i < 20; i++) {
                        double ang = i * MathHelper.TAU / 20 + t * 0.25;
                        particle(w, dust(KillStyle.tint(0x6A1BFF, i), 1.0f), a.x + Math.cos(ang) * ring, cy, a.z + Math.sin(ang) * ring, 0, 0, 0);
                    }
                    particle(w, dust(0x050008, (float) Math.min(4.0, 2.6 * S)), a.x, cy, a.z, 0, 0, 0);
                }
                if (t == 32) {
                    sound(w, a, SoundEvents.ENTITY_ENDERMAN_TELEPORT, 1.5f, 0.5f);
                    sound(w, a, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 0.6f, 1.6f);
                    particle(w, TintedParticleEffect.create(ParticleTypes.FLASH, 0xFF000000 | KillStyle.tint(0xB98CFF)), a.x, cy, a.z, 0, 0, 0);
                    for (int i = 0; i < 80; i++) {
                        particle(w, ParticleTypes.REVERSE_PORTAL, a.x, cy, a.z, r.nextGaussian() * 0.6 * S, r.nextGaussian() * 0.6 * S, r.nextGaussian() * 0.6 * S);
                    }
                }
            }
            case SHOCKWAVE -> {
                if (t == 0) {
                    sound(w, a, SoundEvents.ENTITY_BREEZE_WIND_BURST.value(), 1.5f, 0.7f);
                    sound(w, a, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 0.5f, 0.6f);
                    // Kurzer weisser Blitz in der Mitte, danach breiten sich zwei leuchtende Ringe aus.
                    particle(w, TintedParticleEffect.create(ParticleTypes.FLASH, 0xFF000000 | KillStyle.lighten(KillStyle.tint(0xFFFFFF), 0.6f)),
                        a.x, a.y + 0.6, a.z, 0, 0, 0);
                    ShockRing.spawn(a.x, a.y, a.z, (float) S);
                }
            }
            case LIGHT_PILLAR -> {
                if (t == 0) {
                    sound(w, a, SoundEvents.BLOCK_BEACON_ACTIVATE, 2.0f, 1.4f);
                    sound(w, a, SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, 2.0f, 0.8f);
                }
                if (t < 24 && t % 2 == 0) {
                    boolean own = KillStyle.hasColor();
                    for (double h = 0; h < 14 * S; h += 0.35) {
                        double wob = 0.12 * Math.sin(h * 2 + t * 0.6);
                        particle(w, own ? dust(KillStyle.tint(0, (float) h), 1.3f) : ParticleTypes.END_ROD, a.x + wob, a.y + h, a.z - wob, 0, 0.02, 0);
                    }
                    for (int i = 0; i < 16; i++) {
                        double ang = i * MathHelper.TAU / 16;
                        particle(w, own ? dust(KillStyle.tint(0, i), 1.0f) : ParticleTypes.GLOW, a.x + Math.cos(ang) * 0.8 * S, a.y + 0.2, a.z + Math.sin(ang) * 0.8 * S, 0, 0.05, 0);
                    }
                }
            }
            case SKULL -> {
                if (t == 0) {
                    sound(w, a, SoundEvents.ENTITY_WITHER_SHOOT, 1.0f, 0.7f);
                    for (int i = 0; i < 12; i++) {
                        particle(w, ParticleTypes.SMOKE, a.x, a.y + 0.4, a.z, r.nextGaussian() * 0.05, 0.03, r.nextGaussian() * 0.05);
                    }
                }
                if (t % 3 == 0 && t < 40) {
                    image(w, a, SKULL_IMG, a.y + 1.2 + S + t * 0.012, 0.22 * S, KillStyle.tint(0xF2ECDC, t), 0x120A14);
                }
            }
            case GG -> {
                if (t == 0) {
                    sound(w, a, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1.0f);
                }
                if (t % 3 == 0 && t < 40) {
                    int base = KillStyle.tint(0xFFD23B, t);
                    int color = (t / 6) % 2 == 0 ? base : KillStyle.lighten(base, 0.55f);
                    image(w, a, GG_IMG, a.y + 1.3 + S + t * 0.01, 0.2 * S, color, color);
                }
            }
            case BLOOD -> {
                if (t == 0) {
                    sound(w, a, SoundEvents.ENTITY_SLIME_SQUISH, 1.2f, 0.6f);
                    sound(w, a, SoundEvents.ENTITY_PLAYER_HURT, 1.0f, 0.7f);
                }
                if (t < 5) {
                    for (int i = 0; i < 45; i++) {
                        int main = KillStyle.tint(0xB0101C, i);
                        particle(w, dust(i % 3 == 0 ? (KillStyle.hasColor() ? scale(main, 0.45f) : 0x5A0008) : main, 1.5f), a.x, a.y + 1.1, a.z,
                            r.nextGaussian() * 0.35 * S, r.nextDouble() * 0.4 * S, r.nextGaussian() * 0.35 * S);
                    }
                    for (int i = 0; i < 24; i++) {
                        particle(w, block(Blocks.REDSTONE_BLOCK.getDefaultState()), a.x, a.y + 1.2, a.z,
                            r.nextGaussian() * 0.25 * S, r.nextDouble() * 0.3 * S, r.nextGaussian() * 0.25 * S);
                    }
                }
            }
            case SHATTER -> {
                if (t == 0) {
                    sound(w, a, SoundEvents.BLOCK_GLASS_BREAK, 1.5f, 0.8f);
                    sound(w, a, SoundEvents.BLOCK_AMETHYST_BLOCK_BREAK, 1.5f, 1.0f);
                }
                if (t < 3) {
                    BlockState[] glass = {Blocks.GLASS.getDefaultState(), Blocks.LIGHT_BLUE_STAINED_GLASS.getDefaultState(),
                        Blocks.WHITE_STAINED_GLASS.getDefaultState()};
                    for (int i = 0; i < 70; i++) {
                        particle(w, block(glass[i % 3]), a.x + r.nextGaussian() * 0.3, a.y + 0.4 + r.nextDouble() * 1.4, a.z + r.nextGaussian() * 0.3,
                            r.nextGaussian() * 0.4 * S, r.nextDouble() * 0.35 * S, r.nextGaussian() * 0.4 * S);
                        if (KillStyle.hasColor() && i % 2 == 0) {
                            particle(w, dust(KillStyle.tint(0, i), 1.1f), a.x, a.y + 1.0, a.z,
                                r.nextGaussian() * 0.4 * S, r.nextDouble() * 0.35 * S, r.nextGaussian() * 0.4 * S);
                        }
                    }
                }
            }
            case ICE_BURST -> {
                if (t == 0) {
                    sound(w, a, SoundEvents.BLOCK_GLASS_BREAK, 1.2f, 1.5f);
                    sound(w, a, SoundEvents.BLOCK_POWDER_SNOW_BREAK, 2.0f, 0.8f);
                    for (int i = 0; i < 40; i++) {
                        particle(w, block(Blocks.PACKED_ICE.getDefaultState()), a.x, a.y + 1.0, a.z,
                            r.nextGaussian() * 0.35 * S, r.nextDouble() * 0.4 * S, r.nextGaussian() * 0.35 * S);
                    }
                }
                double rad = (0.3 + t * 0.22) * S;
                for (int i = 0; i < 18; i++) {
                    double ang = i * MathHelper.TAU / 18 + t * 0.1;
                    particle(w, ParticleTypes.SNOWFLAKE, a.x + Math.cos(ang) * rad, a.y + 1.0 + Math.sin(t * 0.5 + i) * 0.3,
                        a.z + Math.sin(ang) * rad, 0, 0.01, 0);
                }
                if (t % 2 == 0) {
                    particle(w, dust(KillStyle.tint(0xA8E8FF, t), 2.0f), a.x, a.y + 1.0, a.z, 0, 0, 0);
                }
            }
            case TORNADO -> {
                if (t == 0) {
                    sound(w, a, SoundEvents.ENTITY_BREEZE_WIND_BURST.value(), 1.5f, 0.5f);
                }
                if (t % 10 == 0) {
                    sound(w, a, SoundEvents.ENTITY_BREEZE_WIND_BURST.value(), 0.6f, 1.2f);
                }
                for (int k = 0; k < 4; k++) {
                    double h = (((t * 0.12) + k * 0.8) % 3.6) * S;
                    double ang = t * 0.7 + k * MathHelper.HALF_PI;
                    double rad = 0.25 * S + h * 0.35;
                    particle(w, ParticleTypes.CLOUD, a.x + Math.cos(ang) * rad, a.y + h, a.z + Math.sin(ang) * rad,
                        -Math.sin(ang) * 0.08, 0.02, Math.cos(ang) * 0.08);
                }
                if (KillStyle.hasColor() && t % 2 == 0) {
                    double h = (t * 0.15 % 3.6) * S;
                    double ang = -t * 0.7;
                    double rad = 0.25 * S + h * 0.35;
                    particle(w, dust(KillStyle.tint(0, t), 1.2f), a.x + Math.cos(ang) * rad, a.y + h, a.z + Math.sin(ang) * rad, 0, 0, 0);
                }
                if (t % 5 == 0) {
                    particle(w, ParticleTypes.SWEEP_ATTACK, a.x, a.y + 1.0 + r.nextDouble() * 1.5, a.z, 0, 0, 0);
                }
            }
            case CONFETTI -> {
                if (t == 0) {
                    sound(w, a, SoundEvents.ENTITY_FIREWORK_ROCKET_TWINKLE, 1.5f, 1.0f);
                    sound(w, a, SoundEvents.ENTITY_PLAYER_LEVELUP, 0.6f, 1.4f);
                }
                if (t < 8) {
                    for (int i = 0; i < 45; i++) {
                        int c = CONFETTI_COLORS[r.nextInt(CONFETTI_COLORS.length)];
                        if (KillStyle.hasColor()) {
                            // Eigene Farbe: helle und dunkle Toene davon statt bunt
                            int own = KillStyle.tint(c, i);
                            c = i % 3 == 0 ? KillStyle.lighten(own, 0.5f) : i % 3 == 1 ? scale(own, 0.7f) : own;
                        }
                        particle(w, dust(c, 1.6f), a.x, a.y + 1.2, a.z, r.nextGaussian() * 0.5 * S, (0.35 + r.nextDouble() * 0.5) * S, r.nextGaussian() * 0.5 * S);
                    }
                }
            }
            case HEART_RAIN -> {
                if (t == 0) {
                    sound(w, a, SoundEvents.ENTITY_ALLAY_ITEM_GIVEN, 1.5f, 1.0f);
                }
                if (t < 26) {
                    for (int i = 0; i < 2; i++) {
                        particle(w, ParticleTypes.HEART, a.x + r.nextGaussian() * 0.9 * S, a.y + 0.5 + r.nextDouble() * 2.5 * S, a.z + r.nextGaussian() * 0.9 * S, 0, 0.05, 0);
                        if (KillStyle.hasColor()) {
                            particle(w, dust(KillStyle.tint(0, t + i), 1.3f), a.x + r.nextGaussian() * 0.9 * S, a.y + 0.5 + r.nextDouble() * 2.5 * S, a.z + r.nextGaussian() * 0.9 * S, 0, -0.02, 0);
                        }
                    }
                }
            }
            case ZAP -> {
                if (t == 0) {
                    sound(w, a, SoundEvents.ITEM_TRIDENT_THUNDER.value(), 0.8f, 1.6f);
                }
                if (t % 2 == 0) {
                    double px = a.x;
                    double py = a.y + 3.2 * S;
                    boolean own = KillStyle.hasColor();
                    double pz = a.z;
                    for (int s = 0; s < 14; s++) {
                        double nx = px + r.nextGaussian() * 0.18 * S;
                        double nz = pz + r.nextGaussian() * 0.18 * S;
                        double ny = py - 0.22 * S;
                        for (int k = 0; k < 3; k++) {
                            double f = k / 3.0;
                            particle(w, own ? dust(KillStyle.tint(0, s), 0.9f) : ParticleTypes.ELECTRIC_SPARK, px + (nx - px) * f, py + (ny - py) * f, pz + (nz - pz) * f, 0, 0, 0);
                        }
                        px = nx; py = ny; pz = nz;
                    }
                    particle(w, ParticleTypes.ELECTRIC_SPARK, a.x, a.y + 0.2, a.z, r.nextGaussian() * 0.3, 0.2, r.nextGaussian() * 0.3);
                }
            }
        }
    }
}

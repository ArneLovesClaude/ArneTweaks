package com.arnestyles.client.mods;

import com.arnestyles.client.config.ConfigManager;
import com.arnestyles.client.mixin.OverlayTextureAccessor;
import it.unimi.dsi.fastutil.ints.IntList;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.component.type.FireworkExplosionComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.random.Random;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * PvP-Optik (nur bei dir sichtbar): eigene Treffer-Farbe, Kill-Effekte, Kristall-Groesse/-Tempo/-Huepfen,
 * Feuer auf Spielern tiefer und eigener Totem-Pop-Sound.
 */
public final class PvpVisuals {
    /** Vanilla: halbtransparentes Rot. */
    private static final int VANILLA_HIT = 0xB2FF0000;
    private static final long KILL_WINDOW_MS = 5000L;
    /** Pop-Sounds zur Auswahl (0 = Minecraft bzw. Sound-Pack). */
    public static final SoundEvent[] POP_SOUNDS = {
        SoundEvents.ITEM_TOTEM_USE, SoundEvents.BLOCK_BELL_USE, SoundEvents.BLOCK_ANVIL_LAND, SoundEvents.ENTITY_PLAYER_LEVELUP,
        SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME,
        SoundEvents.ENTITY_FIREWORK_ROCKET_BLAST, SoundEvents.ENTITY_FIREWORK_ROCKET_TWINKLE, SoundEvents.ENTITY_GENERIC_EXPLODE.value(),
        SoundEvents.BLOCK_GLASS_BREAK, SoundEvents.ENTITY_ITEM_BREAK.value(), SoundEvents.ENTITY_PLAYER_ATTACK_CRIT,
        SoundEvents.ENTITY_ARROW_HIT_PLAYER, SoundEvents.BLOCK_BEACON_ACTIVATE, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE,
        SoundEvents.ENTITY_ENDERMAN_TELEPORT, SoundEvents.BLOCK_RESPAWN_ANCHOR_DEPLETE.value(), SoundEvents.ENTITY_WITHER_SPAWN,
        SoundEvents.ENTITY_ENDER_DRAGON_GROWL, SoundEvents.ENTITY_ELDER_GUARDIAN_CURSE, SoundEvents.ENTITY_GHAST_SCREAM,
        SoundEvents.ENTITY_VILLAGER_NO, SoundEvents.BLOCK_NOTE_BLOCK_BIT.value(), SoundEvents.BLOCK_NOTE_BLOCK_XYLOPHONE.value(),
        SoundEvents.ENTITY_CHICKEN_EGG,
        // Eigene Datei: config/arnestyles/sounds/totem_pop.ogg
        net.minecraft.sound.SoundEvent.of(net.minecraft.util.Identifier.of("arnestyles", "custom_totem_pop"))
    };
    public static final String[] POP_SOUND_KEYS = {"normal", "bell", "anvil", "levelup", "pling", "xp", "chime", "firework", "twinkle",
        "explode", "glass", "item_break", "crit", "arrow", "beacon", "challenge", "teleport", "anchor", "wither", "dragon", "guardian",
        "ghast", "villager", "bit", "xylophone", "egg", "custom"};

    /** Gewaehlter Pop-Sound (Index in POP_SOUNDS). */
    public static int popSoundIndex() {
        return Math.max(0, Math.min(POP_SOUNDS.length - 1, Math.round(ConfigManager.get().totemPopSound)));
    }

    /** Waehlt den Pop-Sound und spielt ihn einmal zur Probe ab. */
    public static void selectPopSound(int index) {
        int n = POP_SOUNDS.length;
        int pick = ((index % n) + n) % n;
        ConfigManager.get().totemPopSound = pick;
        ConfigManager.save();
        previewPopSound();
    }

    public static void previewPopSound() {
        MinecraftClient.getInstance().getSoundManager().play(PositionedSoundInstance.ui(POP_SOUNDS[popSoundIndex()], 1.0f,
            Math.max(0.05f, popVolume())));
    }

    private static @Nullable OverlayTexture overlay;
    private static int appliedHit;
    private static @Nullable LivingEntity lastTarget;
    private static long lastHitAt;

    private PvpVisuals() {
    }

    public static void register() {
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClient() && entity instanceof LivingEntity living && player == MinecraftClient.getInstance().player) {
                lastTarget = living;
                lastHitAt = System.currentTimeMillis();
            }
            return ActionResult.PASS;
        });
        ClientTickEvents.END_CLIENT_TICK.register(PvpVisuals::tick);
    }

    private static void tick(MinecraftClient client) {
        updateHitColor();
        LivingEntity target = lastTarget;
        if (target == null) {
            return;
        }
        if (client.world == null || System.currentTimeMillis() - lastHitAt > KILL_WINDOW_MS) {
            lastTarget = null;
            return;
        }
        boolean dead = target.isDead() || target.getHealth() <= 0.0f || target.getRemovalReason() == Entity.RemovalReason.KILLED;
        if (dead) {
            lastTarget = null;
            if (target instanceof PlayerEntity) {
                Comfort.onPlayerKill();
            }
            if (ModSetting.Toggle.KILL_EFFECTS.isActive() && (!ModSetting.Toggle.KILL_ONLY_PLAYERS.value() || target instanceof PlayerEntity)) {
                killEffect(client, client.world, target.getX(), target.getY(), target.getZ(), target.getName().getString());
            }
        }
    }

    // ---- Treffer-Farbe ----

    public static void onOverlayCreated(OverlayTexture texture) {
        overlay = texture;
        appliedHit = VANILLA_HIT;
    }

    /** Faerbt die Treffer-Flaeche der Overlay-Textur, sobald sich die gewuenschte Farbe aendert. */
    private static void updateHitColor() {
        OverlayTexture texture = overlay;
        if (texture == null) {
            return;
        }
        int wanted = ModSetting.Toggle.HIT_COLOR.isActive() ? 0xB2000000 | (ConfigManager.get().hitColorRgb & 0xFFFFFF) : VANILLA_HIT;
        if (wanted == appliedHit) {
            return;
        }
        NativeImageBackedTexture backed = ((OverlayTextureAccessor) texture).arnestyles$texture();
        NativeImage image = backed.getImage();
        if (image == null) {
            return;
        }
        // Zeilen 0 bis 7 sind die Treffer-Farbe, darunter das weisse Aufblitzen (Creeper usw.)
        for (int y = 0; y < 8; y++) {
            for (int x = 0; x < 16; x++) {
                image.setColorArgb(x, y, wanted);
            }
        }
        backed.upload();
        appliedHit = wanted;
    }

    // ---- Kill-Effekte ----

    /**
     * Auswahl im Kill-Effekte-Fenster. Die ersten Eintraege sind fest ("none", "random", ...), danach folgen die
     * Effekte aus {@link KillFx}, {@link ScreenFx} und {@link KillSounds}. Index FIRST_* = erster echter Effekt (fuer "Zufaellig").
     */
    public static final String[] WORLD_CHOICES;
    public static final String[] SCREEN_CHOICES;
    public static final String[] SOUND_CHOICES;
    private static final int FIRST_WORLD = 3;
    private static final int FIRST_OTHER = 2;

    static {
        List<String> world = new java.util.ArrayList<>(List.of("none", "random", "classic", "lightning", "firework", "totem"));
        for (KillFx.Effect e : KillFx.Effect.values()) {
            world.add(e.key);
        }
        WORLD_CHOICES = world.toArray(new String[0]);
        List<String> screen = new java.util.ArrayList<>(List.of("none", "random"));
        for (ScreenFx.Overlay o : ScreenFx.Overlay.values()) {
            screen.add(o.key);
        }
        SCREEN_CHOICES = screen.toArray(new String[0]);
        List<String> sound = new java.util.ArrayList<>(List.of("none", "random"));
        for (KillSounds.Sound o : KillSounds.Sound.values()) {
            sound.add(o.key);
        }
        SOUND_CHOICES = sound.toArray(new String[0]);
    }

    /** Ohne eigene Auswahl gilt "klassisch" (alte Schalter Blitz/Feuerwerk/Totem). */
    public static String worldChoice() {
        String v = ConfigManager.get().killWorldFx;
        return v != null ? v : "classic";
    }

    public static String screenChoice() {
        String v = ConfigManager.get().killScreenFx;
        return v != null ? v : "none";
    }

    /** Ohne eigene Auswahl wie frueher: Level-Up-Klang, wenn der alte Schalter an war. */
    public static String soundChoice() {
        String v = ConfigManager.get().killSoundFx;
        return v != null ? v : ConfigManager.get().killSound ? "level_up" : "none";
    }

    /** Kill-Effekte an der Stelle des Gegners. Oeffentlich fuer den Selbsttest. */
    public static void killEffect(MinecraftClient client, ClientWorld world, double x, double y, double z) {
        killEffect(client, world, x, y, z, "");
    }

    public static void killEffect(MinecraftClient client, ClientWorld world, double x, double y, double z, String victim) {
        Random random = world.getRandom();
        playWorld(client, world, resolve(worldChoice(), WORLD_CHOICES, FIRST_WORLD, random), x, y, z);
        playScreen(resolve(screenChoice(), SCREEN_CHOICES, FIRST_OTHER, random), victim);
        playSound(resolve(soundChoice(), SOUND_CHOICES, FIRST_OTHER, random));
    }

    private static String resolve(String key, String[] choices, int first, Random random) {
        return "random".equals(key) ? choices[first + random.nextInt(choices.length - first)] : key;
    }

    /** Welt-Effekt an einer Stelle (auch fuer die Vorschau im Kill-Effekte-Fenster). */
    public static void playWorld(MinecraftClient client, ClientWorld world, String key, double x, double y, double z) {
        switch (key) {
            case "none" -> {
            }
            case "classic" -> {
                if (ModSetting.Toggle.KILL_LIGHTNING.value()) {
                    lightning(world, x, y, z);
                }
                if (ModSetting.Toggle.KILL_FIREWORK.value()) {
                    firework(world, x, y, z);
                }
                if (ModSetting.Toggle.KILL_TOTEM.value()) {
                    totem(world, x, y, z);
                }
            }
            case "lightning" -> lightning(world, x, y, z);
            case "firework" -> firework(world, x, y, z);
            case "totem" -> totem(world, x, y, z);
            default -> {
                KillFx.Effect effect = KillFx.Effect.byKey(key);
                if (effect != null) {
                    KillFx.play(effect, x, y, z, client.player != null ? client.player.getYaw() : 0.0f);
                }
            }
        }
    }

    public static void playScreen(String key, String victim) {
        ScreenFx.Overlay overlay = ScreenFx.Overlay.byKey(key);
        if (overlay != null) {
            ScreenFx.trigger(overlay, victim);
        }
    }

    public static void playSound(String key) {
        KillSounds.Sound sound = KillSounds.Sound.byKey(key);
        if (sound != null) {
            KillSounds.play(sound);
        }
    }

    private static void lightning(ClientWorld world, double x, double y, double z) {
        LightningEntity bolt = EntityType.LIGHTNING_BOLT.create(world, SpawnReason.TRIGGERED);
        if (bolt != null) {
            bolt.setPosition(x, y, z);
            bolt.setCosmetic(true);
            world.addEntity(bolt);
        }
    }

    private static void firework(ClientWorld world, double x, double y, double z) {
        int accent = KillStyle.tint(0x8B5CF6);
        FireworkExplosionComponent burst = new FireworkExplosionComponent(FireworkExplosionComponent.Type.LARGE_BALL,
            KillStyle.hasColor() ? IntList.of(accent, KillStyle.lighten(accent, 0.6f), KillStyle.tint(0xF2C14E, 3.0f)) : IntList.of(accent, 0xFFFFFF, 0xF2C14E),
            IntList.of(KillStyle.hasColor() ? KillStyle.lighten(accent, 0.3f) : 0xFF5555), true, true);
        world.addFireworkParticle(x, y + 1.5, z, 0.0, 0.0, 0.0, List.of(burst));
    }

    private static void totem(ClientWorld world, double x, double y, double z) {
        Random random = world.getRandom();
        for (int i = 0; i < 60; i++) {
            world.addParticleClient(ParticleTypes.TOTEM_OF_UNDYING, x, y + 1.0, z,
                random.nextGaussian() * 0.45, random.nextDouble() * 0.7, random.nextGaussian() * 0.45);
        }
    }

    // ---- Kristall ----

    public static float crystalSize() {
        return ConfigManager.get().modEnabled ? ConfigManager.get().crystalSize : 1.0f;
    }

    public static float crystalSpeed() {
        return ConfigManager.get().modEnabled ? ConfigManager.get().crystalRotationSpeed : 1.0f;
    }

    public static boolean crystalBounce() {
        return !ConfigManager.get().modEnabled || ConfigManager.get().crystalBounce;
    }

    // ---- Feuer auf Spielern ----

    /** Wie weit das Feuer auf Spielern nach unten rutscht (0 = normal, 1 = ganz im Boden). */
    public static float playerFireOffset() {
        return ConfigManager.get().modEnabled ? ConfigManager.get().playerFireOffset : 0.0f;
    }

    // ---- Totem-Pop-Sound ----

    public static SoundEvent popSound() {
        int index = Math.round(ConfigManager.get().totemPopSound);
        if (index == POP_SOUNDS.length - 1 && !TotemPop.hasCustomSound()) {
            return SoundEvents.ITEM_TOTEM_USE;
        }
        return ConfigManager.get().modEnabled && index > 0 && index < POP_SOUNDS.length ? POP_SOUNDS[index] : SoundEvents.ITEM_TOTEM_USE;
    }

    public static float popVolume() {
        return ConfigManager.get().modEnabled ? ConfigManager.get().totemPopVolume : 1.0f;
    }
}

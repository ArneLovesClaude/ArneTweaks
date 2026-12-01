package com.arnestyles.client.mods;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;

/**
 * Eigene Kill-Sounds. Jeder Sound ist eine kleine Abfolge aus Vanilla-Klaengen (Toene mit Tonhoehe und Verzoegerung),
 * dadurch klingen sie wie eigene Jingles, brauchen aber keine Sound-Dateien. Abgespielt wird als UI-Sound, also
 * unabhaengig von der Position und immer gleich laut.
 */
public final class KillSounds {
    /** Ein Ton: nach delay Ticks, Klang, Lautstaerke, Tonhoehe. */
    private record Note(int delay, SoundEvent sound, float volume, float pitch) {
    }

    public enum Sound {
        LEVEL_UP("level_up", n(0, SoundEvents.ENTITY_PLAYER_LEVELUP, 1.0f, 1.0f)),
        ARCADE("arcade",
            n(0, SoundEvents.BLOCK_NOTE_BLOCK_BIT.value(), 1.0f, 1.0f), n(2, SoundEvents.BLOCK_NOTE_BLOCK_BIT.value(), 1.0f, 1.335f),
            n(4, SoundEvents.BLOCK_NOTE_BLOCK_BIT.value(), 1.0f, 1.587f), n(6, SoundEvents.BLOCK_NOTE_BLOCK_BIT.value(), 1.0f, 2.0f)),
        COIN("coin",
            n(0, SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 1.0f, 1.335f), n(3, SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 1.0f, 2.0f),
            n(3, SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 0.6f, 1.4f)),
        FANFARE("fanfare",
            n(0, SoundEvents.BLOCK_NOTE_BLOCK_FLUTE.value(), 1.0f, 1.0f), n(3, SoundEvents.BLOCK_NOTE_BLOCK_FLUTE.value(), 1.0f, 1.26f),
            n(6, SoundEvents.BLOCK_NOTE_BLOCK_FLUTE.value(), 1.0f, 1.498f), n(10, SoundEvents.BLOCK_NOTE_BLOCK_FLUTE.value(), 1.0f, 2.0f),
            n(10, SoundEvents.BLOCK_NOTE_BLOCK_BELL.value(), 0.7f, 1.0f)),
        HEADSHOT("headshot",
            n(0, SoundEvents.ENTITY_ARROW_HIT_PLAYER, 1.0f, 1.0f), n(1, SoundEvents.BLOCK_NOTE_BLOCK_BELL.value(), 1.0f, 2.0f),
            n(1, SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, 1.0f, 1.8f)),
        BASS_DROP("bass_drop",
            n(0, SoundEvents.BLOCK_NOTE_BLOCK_BASS.value(), 1.0f, 1.0f), n(2, SoundEvents.BLOCK_NOTE_BLOCK_BASS.value(), 1.0f, 0.75f),
            n(4, SoundEvents.BLOCK_NOTE_BLOCK_BASS.value(), 1.0f, 0.5f), n(5, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 0.5f, 0.6f)),
        GLASS("glass",
            n(0, SoundEvents.BLOCK_GLASS_BREAK, 1.0f, 1.2f), n(2, SoundEvents.BLOCK_AMETHYST_BLOCK_BREAK, 1.0f, 1.0f),
            n(4, SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, 1.0f, 1.5f)),
        THUNDER("thunder", n(0, SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 0.5f, 1.2f), n(0, SoundEvents.ITEM_TRIDENT_THUNDER.value(), 0.6f, 1.0f)),
        BONK("bonk", n(0, SoundEvents.BLOCK_ANVIL_LAND, 0.7f, 1.6f), n(4, SoundEvents.BLOCK_NOTE_BLOCK_COW_BELL.value(), 1.0f, 0.8f)),
        SOUL("soul",
            n(0, SoundEvents.PARTICLE_SOUL_ESCAPE.value(), 1.0f, 0.8f), n(0, SoundEvents.BLOCK_BEACON_DEACTIVATE, 0.8f, 1.4f),
            n(6, SoundEvents.PARTICLE_SOUL_ESCAPE.value(), 1.0f, 1.2f)),
        COMBO("combo",
            n(0, SoundEvents.BLOCK_NOTE_BLOCK_CHIME.value(), 1.0f, 1.0f), n(2, SoundEvents.BLOCK_NOTE_BLOCK_CHIME.value(), 1.0f, 1.189f),
            n(4, SoundEvents.BLOCK_NOTE_BLOCK_CHIME.value(), 1.0f, 1.498f), n(6, SoundEvents.BLOCK_NOTE_BLOCK_CHIME.value(), 1.0f, 1.782f),
            n(8, SoundEvents.BLOCK_NOTE_BLOCK_CHIME.value(), 1.0f, 2.0f)),
        TOTEM("totem", n(0, SoundEvents.ITEM_TOTEM_USE, 0.8f, 1.3f)),
        BOOM("boom", n(0, SoundEvents.ENTITY_FIREWORK_ROCKET_LARGE_BLAST, 1.0f, 1.0f), n(8, SoundEvents.ENTITY_FIREWORK_ROCKET_TWINKLE, 1.0f, 1.0f)),
        SONIC("sonic", n(0, SoundEvents.ENTITY_WARDEN_SONIC_BOOM, 0.5f, 1.5f)),
        VICTORY("victory", n(0, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 1.0f));

        public final String key;
        private final Note[] notes;
        /** Laenge in Ticks (letzter Ton). */
        public final int length;

        Sound(String key, Note... notes) {
            this.key = key;
            this.notes = notes;
            int max = 0;
            for (Note note : notes) {
                max = Math.max(max, note.delay);
            }
            this.length = max;
        }

        public static Sound byKey(String key) {
            for (Sound s : values()) {
                if (s.key.equals(key)) {
                    return s;
                }
            }
            return null;
        }
    }

    private static Note n(int delay, SoundEvent sound, float volume, float pitch) {
        return new Note(delay, sound, volume, pitch);
    }

    /** Gerade laufender Sound und Ticks seit dem Start; nur einer gleichzeitig, ein neuer Kill startet neu. */
    private static Sound playing;
    private static int age;

    private KillSounds() {
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(KillSounds::tick);
    }

    public static void play(Sound sound) {
        playing = sound;
        age = 0;
        // Toene mit Verzoegerung 0 sofort, damit der Klang genau mit dem Kill kommt.
        playDue(MinecraftClient.getInstance(), 0);
    }

    private static void tick(MinecraftClient client) {
        if (playing == null) {
            return;
        }
        age++;
        if (age > playing.length) {
            playing = null;
            return;
        }
        playDue(client, age);
    }

    private static void playDue(MinecraftClient client, int tick) {
        float v = KillStyle.volume();
        if (v <= 0.0f) {
            return;
        }
        for (Note note : playing.notes) {
            if (note.delay == tick) {
                client.getSoundManager().play(PositionedSoundInstance.ui(note.sound, note.pitch, note.volume * v));
            }
        }
    }
}

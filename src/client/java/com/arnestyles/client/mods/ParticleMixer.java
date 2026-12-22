package com.arnestyles.client.mods;

import com.arnestyles.client.config.ArneStylesConfig;
import com.arnestyles.client.config.ConfigManager;
import com.arnestyles.client.essentials.SettingSlider;
import net.minecraft.particle.ParticleType;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import org.jspecify.annotations.Nullable;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Partikel-Mixer: eigene Menge (0 bis 100 %) fuer typische Partikel, wie der Sound-Mixer.
 * Zugeordnet wird ueber die Partikel-ID (z. B. "crit" gehoert zu "Treffer"). Bei weniger als 100 %
 * wird ein passender Anteil der Partikel gar nicht erst erzeugt.
 */
public final class ParticleMixer {
    /** Partikel-Art -> Gruppe (Wert null = keine Gruppe). Wird beim ersten Partikel jeder Art einmal ausgerechnet. */
    private static final Map<ParticleType<?>, @Nullable Group> GROUPS = new IdentityHashMap<>();

    private ParticleMixer() {
    }

    public enum Group implements SettingSlider {
        HITS("hits", List.of("crit", "enchanted_hit", "damage_indicator", "sweep_attack")),
        EXPLOSIONS("explosions", List.of("explosion", "explosion_emitter", "gust", "small_gust", "gust_emitter_large", "gust_emitter_small")),
        POTIONS("potions", List.of("effect", "entity_effect", "instant_effect", "witch")),
        SMOKE("smoke", List.of("smoke", "large_smoke", "white_smoke", "campfire_cosy_smoke", "campfire_signal_smoke")),
        FIRE("fire", List.of("flame", "soul_fire_flame", "small_flame", "copper_fire_flame", "lava")),
        // "block", "block_crumble" und "dust_pillar" erzeugen Block-Partikel, die im Mixin direkt erkannt werden
        BLOCKS("blocks", List.of("falling_dust")),
        DEATH("death", List.of("poof")),
        WEATHER("weather", List.of("rain", "splash", "falling_water", "dripping_water")),
        PORTAL("portal", List.of("portal", "reverse_portal", "enchant")),
        AMBIENT("ambient", List.of("ash", "white_ash", "crimson_spore", "warped_spore", "mycelium", "spore_blossom_air",
            "falling_spore_blossom", "cherry_leaves", "pale_oak_leaves", "tinted_leaves", "firefly", "underwater"));

        private final String id;
        private final List<String> paths;

        Group(String id, List<String> paths) {
            this.id = id;
            this.paths = paths;
        }

        public float amount() {
            Float v = ConfigManager.get().particleAmounts.get(id);
            return v == null ? 1.0f : v;
        }

        @Override
        public String nameKey() {
            return "arnestyles.particle_mixer." + id;
        }

        @Override
        public String descriptionKey() {
            return "arnestyles.particle_mixer." + id + ".desc";
        }

        @Override
        public float fraction() {
            return amount();
        }

        @Override
        public void setFraction(float fraction) {
            float v = Math.round(Math.max(0.0f, Math.min(1.0f, fraction)) * 20.0f) / 20.0f;
            if (v > 0.999f) {
                ConfigManager.get().particleAmounts.remove(id);
            } else {
                ConfigManager.get().particleAmounts.put(id, v);
            }
        }

        @Override
        public void reset() {
            ConfigManager.get().particleAmounts.remove(id);
        }

        @Override
        public String display() {
            return Math.round(amount() * 100) + "%";
        }
    }

    private static @Nullable Group groupOf(ParticleType<?> type) {
        if (GROUPS.containsKey(type)) {
            return GROUPS.get(type);
        }
        Group found = null;
        Identifier id = Registries.PARTICLE_TYPE.getId(type);
        if (id != null) {
            String path = id.getPath();
            for (Group group : Group.values()) {
                if (group.paths.contains(path)) {
                    found = group;
                    break;
                }
            }
        }
        GROUPS.put(type, found);
        return found;
    }

    /** true, wenn dieses Partikel weggelassen werden soll (Menge unter 100 %, Zufall entscheidet). */
    public static boolean skip(ParticleType<?> type) {
        ArneStylesConfig config = ConfigManager.get();
        if (config.particleAmounts.isEmpty() || !config.modEnabled) {
            return false;
        }
        Group group = groupOf(type);
        return group != null && skip(group);
    }

    /** Wie {@link #skip(ParticleType)}, fuer Partikel ohne Typ (Block-Bruch). */
    public static boolean skip(Group group) {
        ArneStylesConfig config = ConfigManager.get();
        if (config.particleAmounts.isEmpty() || !config.modEnabled) {
            return false;
        }
        float amount = group.amount();
        return amount < 1.0f && (amount <= 0.0f || ThreadLocalRandom.current().nextFloat() >= amount);
    }
}

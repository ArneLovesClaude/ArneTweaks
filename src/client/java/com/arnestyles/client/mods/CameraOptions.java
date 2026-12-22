package com.arnestyles.client.mods;

import com.arnestyles.client.essentials.SettingSlider;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.SimpleOption;

import java.util.function.Function;

/**
 * Abschnitt "Kamera und Effekte": Minecraft-eigene Regler (Barrierefreiheit und Video), die viele nicht finden,
 * hier schneller erreichbar. Die Werte bleiben in Minecraft gespeichert (options.txt), nicht in ArneTweaks.
 */
public final class CameraOptions {
    private CameraOptions() {
    }

    public enum Option implements SettingSlider {
        /** Wackeln der Kamera, wenn man Schaden nimmt (Hurt-Cam). */
        DAMAGE_TILT("damage_tilt", 1.0, GameOptions::getDamageTiltStrength),
        /** Sichtfeld-Aenderung beim Sprinten, durch Tempo-Effekte und beim Bogen-Spannen. */
        FOV_EFFECTS("fov_effects", 1.0, GameOptions::getFovEffectScale),
        /** Bildschirm-Verzerrung durch Uebelkeit und Netherportale. */
        DISTORTION("distortion", 1.0, GameOptions::getDistortionEffectScale),
        /** Tempo des Verzauberungs-Glanzes. */
        GLINT_SPEED("glint_speed", 0.5, GameOptions::getGlintSpeed),
        /** Helligkeit des Verzauberungs-Glanzes. */
        GLINT_STRENGTH("glint_strength", 0.75, GameOptions::getGlintStrength);

        private final String id;
        private final double standard;
        private final Function<GameOptions, SimpleOption<Double>> option;

        Option(String id, double standard, Function<GameOptions, SimpleOption<Double>> option) {
            this.id = id;
            this.standard = standard;
            this.option = option;
        }

        private static GameOptions options() {
            return MinecraftClient.getInstance().options;
        }

        private double value() {
            GameOptions options = options();
            if (options == null) {
                return standard;
            }
            Double v = option.apply(options).getValue();
            return v == null ? standard : v;
        }

        private void set(double v) {
            GameOptions options = options();
            if (options == null) {
                return;
            }
            double clamped = Math.max(0.0, Math.min(1.0, v));
            SimpleOption<Double> simple = option.apply(options);
            // Nur speichern, wenn sich wirklich etwas aendert (beim Ziehen kommt jedes Bild ein neuer Wert)
            Double old = simple.getValue();
            if (old == null || Math.abs(old - clamped) > 0.001) {
                simple.setValue(clamped);
                options.write();
            }
        }

        @Override
        public String nameKey() {
            return "arnestyles.camera." + id;
        }

        @Override
        public String descriptionKey() {
            return "arnestyles.camera." + id + ".desc";
        }

        @Override
        public float fraction() {
            return (float) value();
        }

        @Override
        public void setFraction(float fraction) {
            // In 5-%-Schritten, damit options.txt beim Ziehen nicht staendig neu geschrieben wird
            set(Math.round(Math.max(0.0f, Math.min(1.0f, fraction)) * 20.0f) / 20.0);
        }

        @Override
        public void reset() {
            set(standard);
        }

        @Override
        public String display() {
            return Math.round(value() * 100.0) + "%";
        }
    }
}

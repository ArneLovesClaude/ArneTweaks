package com.arnestyles.client.mods;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;

/**
 * Bedingungen fuer die eigenen HUD-Anzeigen: jede Anzeige kann z. B. nur im Kampf oder nur mit einer Waffe
 * in der Hand erscheinen. Eingestellt im HUD-Editor (Mittelklick auf eine Anzeige).
 * Der Zustand wird einmal pro Tick berechnet, beim Zeichnen wird nur noch nachgeschaut.
 */
public final class HudConditions {
    /** So lange nach dem letzten eigenen Schlag oder Treffer gilt man als "im Kampf". */
    private static final long COMBAT_MS = 10_000L;

    public enum Show {
        ALWAYS("always"),
        COMBAT("combat"),
        NO_COMBAT("no_combat"),
        WEAPON("weapon"),
        SNEAKING("sneaking"),
        NEVER("never");

        private final String id;

        Show(String id) {
            this.id = id;
        }

        public String nameKey() {
            return "arnestyles.hud.show." + id;
        }

        /** Naechste Bedingung (Mittelklick im HUD-Editor). */
        public Show next() {
            Show[] all = values();
            return all[(ordinal() + 1) % all.length];
        }

        public static Show of(int index) {
            Show[] all = values();
            return index >= 0 && index < all.length ? all[index] : ALWAYS;
        }
    }

    private static long lastCombat;
    private static boolean inCombat;
    private static boolean holdingWeapon;
    private static boolean sneaking;
    private static Item lastHeld = Items.AIR;

    private HudConditions() {
    }

    /** Eigener Schlag auf ein Lebewesen (aus dem Info-HUD). */
    public static void markCombat() {
        lastCombat = System.currentTimeMillis();
        inCombat = true;
    }

    public static void tick(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (player == null) {
            inCombat = false;
            holdingWeapon = false;
            sneaking = false;
            return;
        }
        long now = System.currentTimeMillis();
        if (player.hurtTime > 0) {
            lastCombat = now;
        }
        inCombat = now - lastCombat < COMBAT_MS;
        sneaking = player.isSneaking();
        ItemStack held = player.getMainHandStack();
        Item item = held.getItem();
        if (item != lastHeld) {
            lastHeld = item;
            holdingWeapon = isWeapon(item);
        }
    }

    private static boolean isWeapon(Item item) {
        if (item == Items.MACE || item == Items.BOW || item == Items.CROSSBOW || item == Items.TRIDENT) {
            return true;
        }
        String path = Registries.ITEM.getId(item).getPath();
        return path.endsWith("_sword") || path.endsWith("_axe") || path.endsWith("_spear");
    }

    /** true, wenn die Anzeige gerade gezeigt werden soll. Im HUD-Editor ist immer alles sichtbar. */
    public static boolean visible(int show) {
        if (show == 0 || HudLayout.editing) {
            return true;
        }
        return switch (Show.of(show)) {
            case ALWAYS -> true;
            case COMBAT -> inCombat;
            case NO_COMBAT -> !inCombat;
            case WEAPON -> holdingWeapon;
            case SNEAKING -> sneaking;
            case NEVER -> false;
        };
    }
}

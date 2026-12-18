package com.arnestyles.client.mixin;

import com.arnestyles.client.mods.AsyncNarrator;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.text2speech.Narrator;
import net.minecraft.client.util.NarratorManager;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Narrator-Fix: Der Vanilla-Narrator spricht blockierend auf dem Render-Thread. Mit eingeschaltetem Narrator
 * haengt dadurch jedes Menue beim Oeffnen kurz (Maus schon da, Menue noch nicht). Hier wird der Narrator beim
 * Erzeugen in {@link AsyncNarrator} verpackt, der alle Sprachaufrufe auf einem eigenen Thread ausfuehrt.
 *
 * <p>Bewusst @WrapOperation statt @Redirect: Ein @Redirect im Konstruktor hat zusammen mit anderen Mods
 * (MixinExtras-Factory-Redirect) das Spiel beim Start abstuerzen lassen. @WrapOperation laesst sich mit
 * anderen Mods verketten; deren Eingriffe laufen weiter (innerhalb von original.call()).
 */
@Mixin(NarratorManager.class)
public abstract class NarratorManagerMixin {
    @Shadow
    @Final
    @Mutable
    private Narrator narrator;

    @WrapOperation(method = "<init>", at = @At(value = "INVOKE",
        target = "Lcom/mojang/text2speech/Narrator;getNarrator()Lcom/mojang/text2speech/Narrator;", remap = false),
        require = 0)
    private Narrator arnestyles$asyncNarrator(Operation<Narrator> original) {
        return AsyncNarrator.wrap(() -> original.call());
    }

    /**
     * Absicherung: Greift die Umleitung oben nicht (z. B. weil Minecraft den Narrator anders erzeugt), wird ein
     * Vanilla-Narrator hier ersetzt: freigeben und auf dem Hintergrund-Thread neu erzeugen, damit alle nativen
     * Aufrufe aus demselben Thread kommen. Einen Narrator, den eine andere Mod gesetzt hat, lassen wir in Ruhe.
     */
    @Inject(method = "<init>", at = @At("TAIL"), require = 0)
    private void arnestyles$ensureAsync(CallbackInfo ci) {
        Narrator current = this.narrator;
        if (current == null || AsyncNarrator.isWrapped(current)
            || !current.getClass().getName().startsWith("com.mojang.text2speech.")) {
            return;
        }
        try {
            LoggerFactory.getLogger("ArneTweaks Narrator").info("Narrator wird nachtraeglich in den Hintergrund verlegt ({})",
                current.getClass().getSimpleName());
            current.destroy();
            this.narrator = AsyncNarrator.wrap(Narrator::getNarrator);
        } catch (RuntimeException | LinkageError e) {
            LoggerFactory.getLogger("ArneTweaks Narrator").warn("Narrator bleibt im Vanilla-Modus", e);
        }
    }
}

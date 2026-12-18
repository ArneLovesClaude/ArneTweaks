package com.arnestyles.client.mixin;

import com.arnestyles.client.mods.AsyncNarrator;
import com.mojang.text2speech.Narrator;
import net.minecraft.client.util.NarratorManager;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Narrator-Fix: Der Vanilla-Narrator spricht blockierend auf dem Render-Thread. Mit eingeschaltetem Narrator
 * haengt dadurch jedes Menue beim Oeffnen kurz (Maus schon da, Menue noch nicht). Hier wird der Narrator beim
 * Erzeugen in {@link AsyncNarrator} verpackt, der alle Sprachaufrufe auf einem eigenen Thread ausfuehrt.
 */
@Mixin(NarratorManager.class)
public abstract class NarratorManagerMixin {
    @Shadow
    @Final
    @Mutable
    private Narrator narrator;

    @Redirect(method = "<init>", at = @At(value = "INVOKE",
        target = "Lcom/mojang/text2speech/Narrator;getNarrator()Lcom/mojang/text2speech/Narrator;", remap = false),
        require = 0)
    private Narrator arnestyles$asyncNarrator() {
        return AsyncNarrator.wrap(Narrator::getNarrator);
    }

    /**
     * Absicherung: Greift die Umleitung oben nicht (z. B. weil Minecraft den Narrator anders erzeugt),
     * wird der fertige Narrator hier ersetzt. Der alte wird freigegeben und auf dem Hintergrund-Thread neu
     * erzeugt, damit alle nativen Aufrufe aus demselben Thread kommen.
     */
    @Inject(method = "<init>", at = @At("TAIL"), require = 0)
    private void arnestyles$ensureAsync(CallbackInfo ci) {
        if (this.narrator == null || AsyncNarrator.isWrapped(this.narrator)) {
            return;
        }
        LoggerFactory.getLogger("ArneTweaks Narrator").info("Narrator wird nachtraeglich in den Hintergrund verlegt ({})",
            this.narrator.getClass().getSimpleName());
        try {
            this.narrator.destroy();
        } catch (RuntimeException e) {
            // alter Narrator ist dann eben schon weg
        }
        this.narrator = AsyncNarrator.wrap(Narrator::getNarrator);
    }
}

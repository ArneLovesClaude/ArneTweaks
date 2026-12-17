package com.arnestyles.client.mixin;

import com.arnestyles.client.mods.AsyncNarrator;
import com.mojang.text2speech.Narrator;
import net.minecraft.client.util.NarratorManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Narrator-Fix: Der Vanilla-Narrator spricht blockierend auf dem Render-Thread. Mit eingeschaltetem Narrator
 * haengt dadurch jedes Menue beim Oeffnen kurz (Maus schon da, Menue noch nicht). Hier wird der Narrator beim
 * Erzeugen in {@link AsyncNarrator} verpackt, der alle Sprachaufrufe auf einem eigenen Thread ausfuehrt.
 */
@Mixin(NarratorManager.class)
public abstract class NarratorManagerMixin {
    @Redirect(method = "<init>", at = @At(value = "INVOKE",
        target = "Lcom/mojang/text2speech/Narrator;getNarrator()Lcom/mojang/text2speech/Narrator;", remap = false),
        require = 0)
    private Narrator arnestyles$asyncNarrator() {
        return AsyncNarrator.wrap(Narrator::getNarrator);
    }
}

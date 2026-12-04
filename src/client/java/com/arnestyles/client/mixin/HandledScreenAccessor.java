package com.arnestyles.client.mixin;

import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.screen.slot.Slot;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(HandledScreen.class)
public interface HandledScreenAccessor {
    @Accessor("focusedSlot")
    @Nullable Slot arnestyles$getFocusedSlot();

    @Accessor("x")
    int arnestyles$getX();

    @Accessor("y")
    int arnestyles$getY();
}

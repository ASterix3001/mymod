package com.automatongrind.mixin;

import com.automatongrind.DropAnimation;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Sees the drop key being pressed on a slot inside the inventory. Changes nothing. */
@Mixin(AbstractContainerScreen.class)
public abstract class ContainerDropMixin {
    @Inject(method = "slotClicked(Lnet/minecraft/world/inventory/Slot;IILnet/minecraft/world/inventory/ContainerInput;)V", at = @At("HEAD"))
    private void automatongrind$onDrop(Slot slot, int slotId, int button, ContainerInput input, CallbackInfo ci) {
        if (input == ContainerInput.THROW && slot != null && !slot.getItem().isEmpty()) {
            DropAnimation.thrown(slot.getItem());
        }
    }
}

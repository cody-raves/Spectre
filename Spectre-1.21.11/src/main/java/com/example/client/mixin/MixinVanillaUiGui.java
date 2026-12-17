package com.example.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.spectre.client.gui.VanillaUi;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class MixinVanillaUiGui {
    @Inject(method = "setScreen", at = @At("HEAD"))
    private void spectre$transition(Screen next, CallbackInfo ci) {
        VanillaUi.changingScreen(next);
    }
}

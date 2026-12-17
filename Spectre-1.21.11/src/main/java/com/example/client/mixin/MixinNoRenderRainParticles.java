package com.example.client.mixin;

import net.minecraft.client.renderer.WeatherEffectRenderer;
import net.spectre.client.module.impl.render.NoRenderModule;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WeatherEffectRenderer.class)
public abstract class MixinNoRenderRainParticles {
    // 1.21.11 moved rain and snow particles out of ClientLevel.
    @Inject(method = "tickRainParticles", at = @At("HEAD"), cancellable = true)
    private void spectre$rain(CallbackInfo ci) {
        if (NoRenderModule.hideWeather()) ci.cancel();
    }
}

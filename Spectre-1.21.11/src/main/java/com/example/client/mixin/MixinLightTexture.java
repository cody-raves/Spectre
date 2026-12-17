package com.example.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.renderer.LightTexture;
import net.spectre.client.module.ModuleRegistry;
import net.spectre.client.module.impl.render.FullbrightModule;
import net.spectre.client.module.impl.render.NoRenderModule;
import net.spectre.client.module.impl.render.XrayModule;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LightTexture.class)
public abstract class MixinLightTexture {
    @Unique
    private Double spectre$savedGamma;

    @Inject(method = "updateLightTexture", at = @At("HEAD"))
    private void spectre$brightenHead(float partialTick, CallbackInfo ci) {
        this.spectre$savedGamma = null;
        if (spectre$wantsFullBright()) {
            OptionInstance<Double> gamma = Minecraft.getInstance().options.gamma();
            this.spectre$savedGamma = gamma.get();
            gamma.set(1.0);
        }
    }

    @Inject(method = "updateLightTexture", at = @At("RETURN"))
    private void spectre$brightenReturn(float partialTick, CallbackInfo ci) {
        if (this.spectre$savedGamma != null) {
            Minecraft.getInstance().options.gamma().set(this.spectre$savedGamma);
            this.spectre$savedGamma = null;
        }
    }

    @ModifyReturnValue(method = "calculateDarknessScale", at = @At("RETURN"))
    private float spectre$darknessScale(float original) {
        return NoRenderModule.hideBlindnessDarkness() || XrayModule.active != null ? 0.0F : original;
    }

    @Unique
    private static boolean spectre$wantsFullBright() {
        FullbrightModule module = ModuleRegistry.get(FullbrightModule.class);
        return XrayModule.active != null || module != null && module.isEnabled();
    }
}

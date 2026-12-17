package com.example.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.spectre.client.module.impl.render.CustomFovModule;
import net.spectre.client.module.impl.render.ZoomModule;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GameRenderer.class)
public abstract class MixinCustomFovGameRenderer {
    @Shadow
    public abstract boolean isPanoramicMode();

    // 1.21.11 computes FOV in GameRenderer.getFov(Camera, float, boolean).
    // The boolean is true for the world FOV and false for the HUD FOV.
    @ModifyReturnValue(method = "getFov", at = @At("RETURN"))
    private float spectre$customFov(float original, @Local(argsOnly = true) Camera camera, @Local(argsOnly = true) boolean useFovSetting) {
        if (isPanoramicMode()) {
            return original;
        }
        var module = CustomFovModule.active;
        if (useFovSetting) {
            return ZoomModule.fov(module == null ? original : module.fov());
        }
        float fov = module != null ? module.fov() : original;
        CustomFovModule.hudFovApplied(original, fov);
        return fov;
    }
}

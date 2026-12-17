package com.example.client.mixin;

import net.minecraft.client.Minecraft;
import net.spectre.client.imgui.ImGuiManager;
import net.spectre.client.module.impl.raven.RavenUtilityEngine;
import net.spectre.client.module.impl.misc.noinvleak.StreamOverlay;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Environment(EnvType.CLIENT)
@Mixin(Minecraft.class)
public abstract class MixinGameRenderer {
   // 1.21.11 copies the main render target to the window from runTick().
   // Draw the menu after that copy so Minecraft cannot cover the ImGui frame.
   @Inject(method = "runTick", at = @At("HEAD"))
   private void spectre$ravenUtilityFrame(CallbackInfo ci) {
      RavenUtilityEngine.frame(Minecraft.getInstance());
   }

   @Inject(method = "runTick", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/pipeline/RenderTarget;blitToScreen()V", shift = At.Shift.AFTER))
   private void spectre$afterSwap(CallbackInfo ci) {
      StreamOverlay.endFrame();
      ImGuiManager.getInstance().renderIfActive();
   }
}

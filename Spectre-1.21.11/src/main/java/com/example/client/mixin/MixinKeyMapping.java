package com.example.client.mixin;

import net.spectre.client.module.impl.raven.RavenUtilityEngine;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Hides snap tap suppressed keys from key bindings and drops their queued presses. */
@Environment(EnvType.CLIENT)
@Mixin(KeyMapping.class)
public abstract class MixinKeyMapping {
   @Shadow
   private int clickCount;

   @Inject(method = "isDown", at = @At("HEAD"), cancellable = true)
   private void raven$snapTapIsDown(CallbackInfoReturnable<Boolean> cir) {
      if (RavenUtilityEngine.snapTapSuppresses((KeyMapping)(Object)this)) {
         cir.setReturnValue(false);
      }
   }

   @Inject(method = "consumeClick", at = @At("HEAD"), cancellable = true)
   private void raven$snapTapConsumeClick(CallbackInfoReturnable<Boolean> cir) {
      if (RavenUtilityEngine.snapTapSuppresses((KeyMapping)(Object)this)) {
         this.clickCount = 0;
         cir.setReturnValue(false);
      }
   }
}

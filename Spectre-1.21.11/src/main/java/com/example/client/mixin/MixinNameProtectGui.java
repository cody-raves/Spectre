package com.example.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.spectre.client.module.impl.misc.NameProtectModule;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.Gui;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Environment(EnvType.CLIENT)
@Mixin(Gui.class)
public abstract class MixinNameProtectGui {
   @ModifyVariable(method = "setTitle", at = @At("HEAD"), argsOnly = true)
   private Component spectre$nameProtectTitle(Component title) {
      return NameProtectModule.protect(title);
   }

   @ModifyVariable(method = "setSubtitle", at = @At("HEAD"), argsOnly = true)
   private Component spectre$nameProtectSubtitle(Component subtitle) {
      return NameProtectModule.protect(subtitle);
   }

   @ModifyVariable(method = "setOverlayMessage", at = @At("HEAD"), argsOnly = true)
   private Component spectre$nameProtectActionBar(Component message) {
      return NameProtectModule.protect(message);
   }

   @ModifyExpressionValue(method = "displayScoreboardSidebar", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/scores/Objective;getDisplayName()Lnet/minecraft/network/chat/Component;"))
   private Component spectre$nameProtectSidebarTitle(Component original) {
      return NameProtectModule.protect(net.spectre.client.gui.DonutNamePrivacy.mask(original));
   }

   @ModifyArg(
      method = "displayScoreboardSidebar",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)V"),
      index = 1
   )
   private Component spectre$nameProtectSidebarLine(Component original) {
      return NameProtectModule.protect(net.spectre.client.gui.DonutNamePrivacy.mask(original));
   }
}

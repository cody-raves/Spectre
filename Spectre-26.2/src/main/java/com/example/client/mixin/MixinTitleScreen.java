package com.example.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.spectre.client.gui.ImGuiScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TitleScreen.class)
public abstract class MixinTitleScreen {
   @Inject(method = "init", at = @At("TAIL"))
   private void spectre$modulesButton(CallbackInfo ci) {
      TitleScreen screen = (TitleScreen)(Object)this;
      ((AccessorScreen)(Object)screen).spectre$addRenderableWidget(Button.builder(Component.literal("Open Modules"), button -> {
         Minecraft.getInstance().gui.setScreen(new ImGuiScreen());
      }).bounds(8, screen.height - 28, 110, 20).build());
   }
}

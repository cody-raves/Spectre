package net.spectre.client.gui;

import net.spectre.client.config.ThemeStore;
import net.spectre.client.imgui.ImGuiManager;
import net.spectre.client.module.impl.client.SpectreZeroModule;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;

@Environment(EnvType.CLIENT)
public final class SpectreTitleScreen extends TitleScreen {
   private final MainMenuRenderer menu = new MainMenuRenderer(this);

   public static boolean enabled() {
      return false;
   }

   @Override
   protected void init() {
      ImGuiManager.getInstance().activate(this.menu::render);
   }

   @Override
   public void tick() {
   }

   @Override
   public boolean keyPressed(KeyEvent event) {
      return this.menu.keyPressed(event.key()) || super.keyPressed(event);
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
      return false;
   }

   @Override
   public void removed() {
      super.removed();
      ImGuiManager.getInstance().deactivate();
   }

   @Override
   public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
      super.renderBackground(graphics, mouseX, mouseY, partialTick);
   }

   @Override
   public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
      super.render(graphics, mouseX, mouseY, partialTick);
   }

   @Override
   public boolean shouldCloseOnEsc() {
      return false;
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }
}

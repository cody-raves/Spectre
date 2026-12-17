package net.spectre.client.module.impl.client;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.spectre.client.gui.SpectreTitleScreen;
import net.spectre.client.module.ClientModule;
import net.spectre.client.module.ModuleCategory;

/**
 * Hides the Spectre look outside the game. While enabled the client uses the
 * normal Minecraft title screen, loading screen, menus, containers and font.
 * In-game modules and the Spectre workspace (Right Shift) keep working.
 */
@Environment(EnvType.CLIENT)
public final class SpectreZeroModule extends ClientModule {
   public static volatile SpectreZeroModule active;

   public SpectreZeroModule() {
      super(
         "spectre-zero",
         "SpectreZero",
         "Use the normal Minecraft title screen, loading screen, menus and font instead of the Spectre look.",
         ModuleCategory.CLIENT
      );
   }

   public static boolean on() {
      return active != null;
   }

   @Override
   protected void onEnable() {
      active = this;
      Minecraft mc = Minecraft.getInstance();
      if (mc != null) {
         mc.execute(() -> {
            if (mc.gui != null && mc.gui.screen() instanceof SpectreTitleScreen) {
               mc.gui.setScreen(new TitleScreen());
            }
         });
      }
   }

   @Override
   protected void onDisable() {
      if (active == this) {
         active = null;
      }

      Minecraft mc = Minecraft.getInstance();
      if (mc != null) {
         mc.execute(() -> {
            if (mc.gui != null && mc.gui.screen() instanceof TitleScreen && !(mc.gui.screen() instanceof SpectreTitleScreen) && SpectreTitleScreen.enabled()) {
               mc.gui.setScreen(new SpectreTitleScreen());
            }
         });
      }
   }
}

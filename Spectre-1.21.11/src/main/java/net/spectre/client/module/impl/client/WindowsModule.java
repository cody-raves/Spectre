package net.spectre.client.module.impl.client;

import com.mojang.blaze3d.platform.Window;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.spectre.client.gui.WindowIcon;
import net.spectre.client.module.ClientModule;
import net.spectre.client.module.ModuleCategory;
import net.spectre.client.module.setting.StringSetting;

@Environment(EnvType.CLIENT)
public final class WindowsModule extends ClientModule {
   private static volatile WindowsModule instance;
   private static volatile String vanillaTitle;

   private final StringSetting title = this.addSetting("title", new StringSetting("Window Name", "Minecraft Pro edition"));
   private final StringSetting iconPath = this.addSetting("icon-path", new StringSetting("Icon File Path", ""));

   public WindowsModule() {
      super("windows", "Windows", "Change the game window name and icon. Enter an image file path for a custom icon.", ModuleCategory.CLIENT);
      instance = this;
      this.title.onChange(this::refreshTitle);
      this.iconPath.onChange(this::refreshIcon);
   }

   public static String titleFor(String requestedTitle) {
      WindowsModule module = instance;
      if (module == null || !module.isEnabled()) {
         vanillaTitle = requestedTitle;
         return requestedTitle;
      }

      if (vanillaTitle == null || (!requestedTitle.equals(vanillaTitle) && !requestedTitle.equals(module.title.get()))) {
         vanillaTitle = requestedTitle;
      }
      String customTitle = module.title.get().trim();
      return customTitle.isEmpty() ? requestedTitle : customTitle;
   }

   public static String customIconPath() {
      WindowsModule module = instance;
      return module == null || !module.isEnabled() ? "" : module.iconPath.get().trim();
   }

   @Override
   protected void onEnable() {
      this.refreshTitle();
      this.refreshIcon();
   }

   @Override
   protected void onDisable() {
      this.refreshTitle();
      this.refreshIcon();
   }

   private void refreshTitle() {
      if (this.isEnabled()) {
         Window window = Minecraft.getInstance().getWindow();
         if (window != null) {
            String baseTitle = vanillaTitle;
            window.setTitle(baseTitle == null ? this.title.get() : baseTitle);
         }
      } else if (vanillaTitle != null) {
         Window window = Minecraft.getInstance().getWindow();
         if (window != null) {
            window.setTitle(vanillaTitle);
         }
      }
   }

   private void refreshIcon() {
      Minecraft client = Minecraft.getInstance();
      if (client != null && client.getWindow() != null) {
         WindowIcon.apply(client.getWindow().handle());
      }
   }
}

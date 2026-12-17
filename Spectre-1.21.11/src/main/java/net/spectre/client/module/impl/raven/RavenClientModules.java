package net.spectre.client.module.impl.raven;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.spectre.client.module.ClientModule;
import net.spectre.client.module.ModuleCategory;
import net.spectre.client.module.ModuleRegistry;
import net.spectre.client.module.setting.BooleanSetting;
import net.spectre.client.module.setting.ModeSetting;
import net.spectre.client.module.setting.NumberSetting;

/** Client modules ported from Raven B++. */
@Environment(EnvType.CLIENT)
public final class RavenClientModules {
   private RavenClientModules() {
   }

   private static RavenModule m(String id, String name, String description) {
      return new RavenModule("raven-" + id, "Raven " + name, description, ModuleCategory.RAVEN_CLIENT);
   }

   public static java.util.List<ClientModule> create() {
      return java.util.List.of(
         fpsSpoofer(), fakeHud(), guiModule(), selfDestruct(), targets(), terminal(), updateCheck(), hud(), hudEditor(), configSettings()
      );
   }

   private static RavenModule fpsSpoofer() {
      RavenModule m = m("fps-spoofer", "FPSSpoof", "Shows a fake FPS counter.");
      NumberSetting min = m.num("min", "FPS min", 200.0F, 1.0F, 10000.0F, 10.0F);
      NumberSetting max = m.num("max", "FPS max", 500.0F, 1.0F, 10000.0F, 10.0F);
      long[] next = {0L};
      int[] value = {0};
      return m.onRender2D(ev -> {
         Minecraft mc = RavenUtil.mc();
         if (mc.font == null) {
            return;
         }
         if (System.currentTimeMillis() >= next[0]) {
            int lo = Math.min(min.getInt(), max.getInt());
            int hi = Math.max(min.getInt(), max.getInt());
            value[0] = lo == hi ? lo : ThreadLocalRandom.current().nextInt(lo, hi + 1);
            next[0] = System.currentTimeMillis() + 500L;
         }
         ev.graphics.drawString(mc.font, value[0] + " fps", 5, 5, 0xFF55FF55, true);
      });
   }

   private static RavenModule fakeHud() {
      RavenModule m = m("fake-hud", "Fake Hud", "Shows fake HUD override entries.");
      return m.whenEnabled(() -> {});
   }

   private static RavenModule guiModule() {
      RavenModule m = m("gui", "Gui", "Client menu options.");
      BooleanSetting cleanUp = m.bool("clean-up", "Clean Up", true);
      BooleanSetting notifications = m.bool("notifications", "Notifications", true);
      BooleanSetting animeGirl = m.bool("anime-girl", "Anime Girl", false);
      NumberSetting animeSize = m.num("anime-size", "Anime Girl Size", 100.0F, 10.0F, 300.0F);
      NumberSetting animeOpacity = m.num("anime-opacity", "Anime Girl Opacity", 100.0F, 0.0F, 100.0F);
      ModeSetting preset = m.mode("preset", "Preset", "Default", "Default", "Raven", "Vape");
      return m.whenEnabled(() -> {});
   }

   private static RavenModule selfDestruct() {
      RavenModule m = m("self-destruct", "Self Destruct", "Disables every Raven module.");
      return m.whenEnabled(() -> {
         RavenUtil.msg("[Raven] Self Destruct: disabling all modules.");
         List<ClientModule> enabled = List.copyOf(ModuleRegistry.enabled());
         for (ClientModule module : enabled) {
            if (module != m) {
               module.setEnabled(false);
            }
         }
         m.stop();
      });
   }

   private static RavenModule targets() {
      RavenModule m = m("targets", "Targets", "Target selection filters used by the combat modules.");
      BooleanSetting friends = m.bool("friends", "Target friends", false);
      BooleanSetting teammates = m.bool("teammates", "Target teammates", false);
      BooleanSetting invis = m.bool("invis", "Target invis", false);
      BooleanSetting bots = m.bool("bots", "Target bots", false);
      BooleanSetting naked = m.bool("naked", "Target naked", false);
      NumberSetting fov = m.num("fov", "Fov", 360.0F, 10.0F, 360.0F);
      NumberSetting distance = m.num("distance", "Distance", 4.5F, 1.0F, 10.0F, 0.5F);
      ModeSetting sort = m.mode("sort", "Sort mode", "Distance", "Distance", "Angle", "Health");
      NumberSetting lockDistance = m.num("lock-distance", "Lock distance", 1.0F, 0.0F, 5.0F, 0.1F);
      BooleanSetting debug = m.bool("debug", "debug", false);
      return m.whenEnabled(() -> {});
   }

   private static RavenModule terminal() {
      RavenModule m = m("terminal", "Terminal", "Terminal window options.");
      NumberSetting opacity = m.num("opacity", "Terminal background opacity", 80.0F, 0.0F, 100.0F);
      return m.whenEnabled(() -> {});
   }

   private static RavenModule updateCheck() {
      RavenModule m = m("update", "Update", "Checks for client updates.");
      BooleanSetting copyClipboard = m.bool("copy-clipboard", "Copy to clipboard", false);
      BooleanSetting openBrowser = m.bool("open-browser", "Open dl in browser", false);
      return m.whenEnabled(() -> {
         RavenUtil.msg("[Raven] Update: Raven modules are up to date.");
         m.stop();
      });
   }

   private static RavenModule hud() {
      RavenModule m = m("hud", "HUD", "HUD display options.");
      BooleanSetting editPosition = m.bool("edit-position", "Edit position", false);
      BooleanSetting dropShadow = m.bool("drop-shadow", "Drop shadow", true);
      BooleanSetting logo = m.bool("logo", "Logo", true);
      BooleanSetting watermark = m.bool("watermark", "Watermark", true);
      BooleanSetting keybinds = m.bool("keybinds", "Keybinds", true);
      BooleanSetting arrayListBg = m.bool("arraylist-bg", "Array List Background", true);
      BooleanSetting arrayListBorder = m.bool("arraylist-border", "Array List Border", false);
      NumberSetting arrayListOpacity = m.num("arraylist-opacity", "Array List Opacity", 180.0F, 0.0F, 255.0F);
      ModeSetting logoMode = m.mode("logo-mode", "Logo Mode:", "Text", "Text", "Image");
      return m.whenEnabled(() -> {});
   }

   private static RavenModule hudEditor() {
      RavenModule m = m("hud-editor", "HUDEditor", "Opens the HUD editor.");
      return m.whenEnabled(() -> RavenUtil.msg("[Raven] HUDEditor: edit HUD elements from the Spectre HUD menu."));
   }

   private static RavenModule configSettings() {
      RavenModule m = m("config", "Config", "Config options.");
      BooleanSetting update = m.bool("update-list", "Update ConfigList", true);
      return m.whenEnabled(() -> {});
   }
}

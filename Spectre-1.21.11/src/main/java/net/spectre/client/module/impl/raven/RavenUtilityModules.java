package net.spectre.client.module.impl.raven;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.spectre.client.module.ClientModule;
import net.spectre.client.module.ModuleCategory;
import net.spectre.client.module.setting.BooleanSetting;
import net.spectre.client.module.setting.ModeSetting;
import net.spectre.client.module.setting.NumberSetting;

/** Modules ported from Utility-X. */
@Environment(EnvType.CLIENT)
public final class RavenUtilityModules {
   private RavenUtilityModules() {
   }

   private static RavenModule m(String id, String name, String description) {
      return new RavenModule("utilityx-" + id, "Utility X " + name, description, ModuleCategory.UTILITY_X, true);
   }

   public static java.util.List<ClientModule> create() {
      return java.util.List.of(aimAssist(), autoClicker(), eagle(), rapidTap(), snapTap());
   }

   private static RavenModule aimAssist() {
      RavenModule m = m("aim-assist", "Aim Assist", "Utility-X smooth aim assist and optional aimbot.");
      BooleanSetting aimbotMode = m.bool("aimbot-mode", "Aimbot Mode", false);
      NumberSetting strength = m.num("strength", "Aim Assist Strength", 55.0F, 1.0F, 100.0F);
      NumberSetting range = m.num("range", "Aim Assist Range", 8.0F, 3.0F, 32.0F);
      NumberSetting fov = m.num("fov", "Aim Assist FOV", 90.0F, 10.0F, 360.0F);
      RavenUtilityEngine.AimAssistEngine engine = new RavenUtilityEngine.AimAssistEngine(aimbotMode, strength, range, fov);
      return m.whenEnabled(() -> {
         engine.reset();
         RavenUtilityEngine.AimAssistEngine.ACTIVE = engine;
      }).whenDisabled(() -> {
         if (RavenUtilityEngine.AimAssistEngine.ACTIVE == engine) {
            RavenUtilityEngine.AimAssistEngine.ACTIVE = null;
         }
         engine.reset();
      });
   }

   private static RavenModule autoClicker() {
      RavenModule m = m("auto-clicker", "Auto Clicker", "Utility-X auto clicker with a CPS ladder for left and right clicks.");
      BooleanSetting leftClick = m.bool("left-click", "Left Click", true);
      NumberSetting leftMin = m.num("left-min-cps", "Left Min CPS", 5.0F, 1.0F, 200.0F);
      NumberSetting leftMax = m.num("left-max-cps", "Left Max CPS", 10.0F, 1.0F, 200.0F);
      BooleanSetting rightClick = m.bool("right-click", "Right Click", true);
      NumberSetting rightMin = m.num("right-min-cps", "Right Min CPS", 5.0F, 1.0F, 200.0F);
      NumberSetting rightMax = m.num("right-max-cps", "Right Max CPS", 10.0F, 1.0F, 200.0F);
      RavenUtilityEngine.AutoClickerEngine engine = new RavenUtilityEngine.AutoClickerEngine(
         leftClick, leftMin, leftMax, rightClick, rightMin, rightMax);
      return m.whenEnabled(() -> {
         engine.reset();
         RavenUtilityEngine.AutoClickerEngine.ACTIVE = engine;
      }).whenDisabled(() -> {
         if (RavenUtilityEngine.AutoClickerEngine.ACTIVE == engine) {
            RavenUtilityEngine.AutoClickerEngine.ACTIVE = null;
         }
         engine.reset();
      }).onPostTick(ev -> engine.tick());
   }

   private static RavenModule eagle() {
      RavenModule m = m("eagle", "Eagle", "Utility-X edge protection. Sneaks at edges on its own.");
      RavenUtilityEngine.EagleEngine engine = new RavenUtilityEngine.EagleEngine();
      return m.whenEnabled(() -> {
         engine.reset();
         RavenUtilityEngine.EagleEngine.ACTIVE = engine;
      }).whenDisabled(() -> {
         if (RavenUtilityEngine.EagleEngine.ACTIVE == engine) {
            RavenUtilityEngine.EagleEngine.ACTIVE = null;
         }
         engine.reset();
      }).onTick(ev -> {
         RavenUtilityEngine.EagleEngine current = RavenUtilityEngine.EagleEngine.ACTIVE;
         if (current != null) {
            current.tick(RavenUtil.mc());
         }
      });
   }

   private static RavenModule rapidTap() {
      RavenModule m = m("rapid-tap", "Rapid Tap", "Utility-X rapid tap (snap tap) for the A/D and W/S pairs.");
      RavenUtilityEngine.RapidTapEngine engine = new RavenUtilityEngine.RapidTapEngine();
      return m.whenEnabled(() -> {
         engine.reset();
         RavenUtilityEngine.RapidTapEngine.ACTIVE = engine;
      }).whenDisabled(() -> {
         if (RavenUtilityEngine.RapidTapEngine.ACTIVE == engine) {
            RavenUtilityEngine.RapidTapEngine.ACTIVE = null;
         }
         engine.reset();
      });
   }

   private static RavenModule snapTap() {
      RavenModule m = m("snap-tap", "Snap Tap", "Utility-X universal snap tap (last input priority) for keyboard keys.");
      ModeSetting groups = m.mode("groups", "Key Groups", "WASD + Arrows", "WASD + Arrows", "WASD", "A/D", "W/S", "Arrows");
      RavenUtilityEngine.SnapTapEngine engine = new RavenUtilityEngine.SnapTapEngine(groups);
      return m.whenEnabled(() -> {
         engine.reset();
         RavenUtilityEngine.SnapTapEngine.ACTIVE = engine;
      }).whenDisabled(() -> {
         if (RavenUtilityEngine.SnapTapEngine.ACTIVE == engine) {
            RavenUtilityEngine.SnapTapEngine.ACTIVE = null;
         }
         engine.reset();
      });
   }
}

package net.spectre.client.gui;

import imgui.ImGui;
import net.spectre.client.config.ClientTheme;
import net.spectre.client.config.Surface;
import net.spectre.client.config.ThemeStore;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class GuiPalette {
   private static int accent = -624588;
   private static int accentHover = -486564;
   private static int panelBg = -349691361;
   private static int cardBg = -149022441;
   private static int tabBarBg = -149022441;
   private static float rounding = 10.0F;
   private static float animationSpeed = 1.0F;
   private static boolean animations = true;
   private static ClientTheme activeTheme = ClientTheme.CRIMSON_NEBULA;
   private static ClientTheme previousTheme;
   private static int curAccent = 0xC026D3;
   private static int curAccent2 = 0xFF3B6B;
   private static int curPanel = 0x1E0B2E;
   private static int curCard = 0x2A103F;
   private static int curText = 0xF5EEFF;
   private static int curMuted = 0xB9A3D6;
   private static int curBorder = 0x7A2E8F;
   private static int curGlow = 0xFF3B6B;
   private static boolean light;
   private static float blend = 1.0F;
   private static String transitionKind = "Ripple";
   private static float transitionElapsed = 1.0F;
   private static float transitionX = -1.0F;
   private static float transitionY = -1.0F;
   private static long lastRefreshNs;
   private static boolean firstRefresh = true;

   private GuiPalette() {
   }

   public static void refresh() {
      ThemeStore theme = ThemeStore.get();
      long now = System.nanoTime();
      float dt = lastRefreshNs == 0L ? 0.016F : Math.min(0.1F, (now - lastRefreshNs) / 1.0E9F);
      lastRefreshNs = now;
      rounding = theme.rounding.get();
      animations = theme.animations.get();
      animationSpeed = animations ? theme.animationSpeed.get() : 0.0F;
      ClientTheme next = ClientTheme.byName(theme.theme.get());
      if (next != activeTheme) {
         previousTheme = firstRefresh ? null : activeTheme;
         activeTheme = next;
         transitionKind = theme.themeChange.get();
         transitionElapsed = firstRefresh ? 1.0F : 0.0F;
         blend = firstRefresh || !transitionKind.equals("Crossfade") || animationSpeed <= 0.0F ? 1.0F : 0.0F;
         try {
            transitionX = ImGui.getIO().getMousePosX();
            transitionY = ImGui.getIO().getMousePosY();
         } catch (RuntimeException ignored) {
            transitionX = -1.0F;
            transitionY = -1.0F;
         }
      }

      firstRefresh = false;
      if (animationSpeed > 0.0F) {
         transitionElapsed += dt * animationSpeed;
         if (blend < 1.0F) {
            blend = Math.min(1.0F, blend + dt * animationSpeed / 0.30F);
         }
      } else {
         transitionElapsed = 1.0F;
         blend = 1.0F;
      }

      float k = 1.0F - (float)Math.pow(1.0F - Math.max(0.0F, Math.min(1.0F, blend)), 2.0F);
      ClientTheme from = previousTheme;
      if (from != null && k < 1.0F) {
         curAccent = mixRgb(from.accent, next.accent, k);
         curAccent2 = mixRgb(from.accent2, next.accent2, k);
         curPanel = mixRgb(from.panel, next.panel, k);
         curCard = mixRgb(from.card, next.card, k);
         curText = mixRgb(from.text, next.text, k);
         curMuted = mixRgb(from.muted, next.muted, k);
         curBorder = mixRgb(from.border, next.border, k);
         curGlow = mixRgb(from.glow, next.glow, k);
         light = k < 0.5F ? from.light : next.light;
      } else {
         curAccent = next.accent;
         curAccent2 = next.accent2;
         curPanel = next.panel;
         curCard = next.card;
         curText = next.text;
         curMuted = next.muted;
         curBorder = next.border;
         curGlow = next.glow;
         light = next.light;
         if (transitionElapsed > 1.2F) {
            previousTheme = null;
         }
      }

      accent = abgr(0xFF000000 | curAccent);
      accentHover = SpectreTheme.lerpColor(accent, -1, 0.2F);
      int panel = mixRgb(curPanel, 0xFF000000 | (theme.panels.color.argb() & 16777215), 0.12F);
      int card = mixRgb(curCard, 0xFF000000 | (theme.cards.color.argb() & 16777215), 0.12F);
      panelBg = fillRgb(panel, theme.panels.opacity.get());
      cardBg = fillRgb(card, theme.cards.opacity.get());
      tabBarBg = fillRgb(card, theme.tabBar.opacity.get());
      HudChrome.TEXT_VALUE = abgr(0xFF000000 | curText);
      HudChrome.TEXT_NAME = abgr(0xFF000000 | curText);
      HudChrome.TEXT_LABEL = abgr(0xFF000000 | curMuted);
      HudChrome.CHIP_FILL = withAlpha(accent, 0.25F);
   }

   public static void tickTransition(float dt) {
      // Transition timing is advanced inside refresh() with real frame time.
   }

   public static int accent() {
      return accent;
   }

   public static int accentHover() {
      return accentHover;
   }

   public static int accent2() {
      return abgr(0xFF000000 | curAccent2);
   }

   public static int text() {
      return abgr(0xFF000000 | curText);
   }

   public static int muted() {
      return abgr(0xFF000000 | curMuted);
   }

   public static int border() {
      return abgr(0xFF000000 | curBorder);
   }

   public static int glow() {
      return abgr(0xFF000000 | curGlow);
   }

   public static int field() {
      return abgr(0xFF000000 | mixRgb(curPanel, curCard, 0.45F));
   }

   public static int surfaceHover() {
      return abgr(0xFF000000 | mixRgb(mixRgb(curPanel, curCard, 0.45F), curAccent, 0.16F));
   }

   public static int track() {
      return abgr(0xFF000000 | mixRgb(curPanel, curBorder, 0.3F));
   }

   public static int knob() {
      return abgr(0xFF000000 | curText);
   }

   public static int panelBg() {
      return panelBg;
   }

   public static int cardBg() {
      return cardBg;
   }

   public static int tabBarBg() {
      return tabBarBg;
   }

   public static float rounding() {
      return rounding;
   }

   public static float animationSpeed() {
      return animationSpeed;
   }

   public static boolean animations() {
      return animations;
   }

   public static ClientTheme theme() {
      return activeTheme;
   }

   public static ClientTheme previousTheme() {
      return previousTheme;
   }

   public static boolean light() {
      return light;
   }

   public static String transitionKind() {
      return transitionKind;
   }

   public static float transitionElapsed() {
      return transitionElapsed;
   }

   public static float transitionX() {
      return transitionX;
   }

   public static float transitionY() {
      return transitionY;
   }

   public static float transitionDuration() {
      return switch (transitionKind) {
         case "Wipe" -> 0.55F;
         case "Dissolve" -> 0.85F;
         case "Crossfade" -> 0.30F;
         default -> 0.68F;
      };
   }

   public static int fill(Surface surface) {
      int rgb = surface.card ? curCard : curPanel;
      int tinted = mixRgb(rgb, 0xFF000000 | (surface.color.argb() & 16777215), 0.15F);
      return fillRgb(tinted, surface.opacity.get());
   }

   public static int fillRgb(int rgb, float opacity) {
      float o = Math.max(0.2F, Math.min(1.0F, opacity));
      int a = Math.round(o * (light ? 0.86F : 1.0F) * 255.0F);
      return abgr(a << 24 | rgb & 16777215);
   }

   public static int abgr(int argb) {
      return argb & -16711936 | argb >> 16 & 0xFF | (argb & 0xFF) << 16;
   }

   public static int withAlpha(int abgrColor, float alpha) {
      int a = Math.round(Math.max(0.0F, Math.min(1.0F, alpha)) * 255.0F);
      return a << 24 | abgrColor & 16777215;
   }

   public static int mixRgb(int a, int b, float t) {
      float k = Math.max(0.0F, Math.min(1.0F, t));
      int r = Math.round(((a >> 16) & 0xFF) + (((b >> 16) & 0xFF) - ((a >> 16) & 0xFF)) * k);
      int g = Math.round(((a >> 8) & 0xFF) + (((b >> 8) & 0xFF) - ((a >> 8) & 0xFF)) * k);
      int bl = Math.round((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * k);
      return 0xFF000000 | r << 16 | g << 8 | bl;
   }

   /** Maps the old workspace hex colors to the active theme. Returns ABGR. */
   public static int studioColor(int rgb, float alpha) {
      int out = switch (rgb & 0xFFFFFF) {
         case 0x1B120C, 0x231810 -> mixRgb(curPanel, 0xFF000000, 0.1F);
         case 0x302218, 0x352B17 -> curCard;
         case 0xCBDC56 -> curAccent;
         case 0xB0DE77, 0x7ACDF4, 0xD9F3C8 -> curAccent2;
         case 0x4C3B2C, 0x55492C, 0x594535, 0x685746 -> curBorder;
         case 0xE7EEF0 -> curText;
         case 0xCDC2B6, 0xAA9987 -> curMuted;
         case 0x8C847A -> mixRgb(curMuted, curPanel, 0.3F);
         default -> rgb & 0xFFFFFF;
      };
      int a = Math.round(Math.max(0.0F, Math.min(1.0F, alpha)) * 255.0F);
      return abgr(a << 24 | out & 0xFFFFFF);
   }
}

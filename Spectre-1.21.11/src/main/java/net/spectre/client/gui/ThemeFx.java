package net.spectre.client.gui;

import imgui.ImDrawList;
import imgui.ImGui;
import net.spectre.client.config.ClientTheme;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

/** Frosted glass drawing helpers plus the theme-change transition overlay. */
@Environment(EnvType.CLIENT)
public final class ThemeFx {
   private static final int PARTICLES = 140;

   private ThemeFx() {
   }

   /** Soft glass sheen: bright top edge, faint accent glow at the bottom, thin themed border. */
   public static void glass(ImDrawList dl, float x, float y, float w, float h, float r, float alpha) {
      if (alpha <= 0.001F || w <= 2.0F || h <= 2.0F) {
         return;
      }
      boolean light = GuiPalette.light();
      int top = GuiPalette.abgr(Math.round((light ? 0.55F : 0.12F) * alpha * 255.0F) << 24 | 0xFFFFFF);
      int clear = top & 0x00FFFFFF;
      float band = Math.min(h, Math.max(18.0F, h * 0.45F));
      dl.addRectFilledMultiColor(x + 1.0F, y + 1.0F, x + w - 1.0F, y + band, top, top, clear, clear);
      int glow = GuiPalette.withAlpha(GuiPalette.glow(), 0.10F * alpha);
      int gclear = glow & 0x00FFFFFF;
      float bottom = Math.max(y + band, y + h - 46.0F);
      dl.addRectFilledMultiColor(x + 1.0F, bottom, x + w - 1.0F, y + h - 1.0F, gclear, gclear, glow, glow);
      dl.addRect(x, y, x + w, y + h, GuiPalette.withAlpha(GuiPalette.border(), 0.85F * alpha), r, 0, 1.0F);
      dl.addRect(x + 1.0F, y + 1.0F, x + w - 1.0F, y + h - 1.0F, GuiPalette.withAlpha(GuiPalette.accent(), 0.28F * alpha), Math.max(0.0F, r - 1.0F), 0, 1.0F);
   }

   /** Used over an already painted card. */
   public static void frostSheen(ImDrawList dl, float x, float y, float w, float h, float r, float alpha) {
      if (alpha <= 0.001F || w <= 2.0F || h <= 2.0F) {
         return;
      }
      boolean light = GuiPalette.light();
      int top = GuiPalette.abgr(Math.round((light ? 0.42F : 0.075F) * alpha * 255.0F) << 24 | 0xFFFFFF);
      int clear = top & 0x00FFFFFF;
      float band = Math.min(h * 0.6F, Math.max(12.0F, h * 0.35F));
      dl.addRectFilledMultiColor(x + 1.0F, y + 1.0F, x + w - 1.0F, y + band, top, top, clear, clear);
   }

   public static void hoverGlow(ImDrawList dl, float x, float y, float w, float h, float r, float alpha) {
      if (alpha <= 0.01F) {
         return;
      }
      int glow = GuiPalette.withAlpha(GuiPalette.glow(), 0.10F * alpha);
      int accent = GuiPalette.withAlpha(GuiPalette.accent(), 0.16F * alpha);
      dl.addRectFilled(x - 3.0F, y - 3.0F, x + w + 3.0F, y + h + 3.0F, glow, r + 3.0F);
      dl.addRectFilled(x - 1.0F, y - 1.0F, x + w + 1.0F, y + h + 1.0F, accent, r + 1.0F);
   }

   /** Theme-specific ambient decoration drawn inside the main frosted frame. */
   public static void drawAmbient(ImDrawList dl, float x, float y, float w, float h, float r, float alpha) {
      if (alpha <= 0.01F || w < 120.0F || h < 120.0F) {
         return;
      }
      String effect = GuiPalette.theme().effect;
      float speed = GuiPalette.animations() ? Math.max(0.1F, GuiPalette.animationSpeed()) : 0.0F;
      double time = speed <= 0.0F ? 0.0 : System.nanoTime() / 1.0E9 * speed;
      int accent = GuiPalette.accent();
      int accent2 = GuiPalette.accent2();
      int glow = GuiPalette.glow();
      dl.pushClipRect(x + 2.0F, y + 2.0F, x + w - 2.0F, y + h - 2.0F, false);
      try {
         switch (effect) {
            case "Stars" -> {
               for (int i = 0; i < 46; i++) {
                  int hash = (i * 73428767) ^ 0x9E3779B9;
                  hash ^= hash >>> 15;
                  float sx = x + ((hash & 0xFFFF) / 65535.0F) * w;
                  hash *= 31;
                  float sy0 = ((hash >>> 8) & 0xFFFF) / 65535.0F;
                  float sy = y + ((sy0 + (float)(time * 0.012) * (0.4F + (i % 5) * 0.2F)) % 1.0F) * h;
                  float tw = 0.45F + 0.55F * (float)Math.sin(time * 1.3 + i * 1.7);
                  int col = i % 4 == 0 ? accent2 : (i % 4 == 1 ? glow : 0xFFFFFFFF);
                  int a = Math.round((i % 3 == 0 ? 170.0F : 110.0F) * Math.max(0.15F, tw) * alpha);
                  float size = 1.0F + (i % 3) * 0.6F;
                  dl.addCircleFilled(sx, sy, size, a << 24 | col & 0xFFFFFF, 6);
               }
               softGlow(dl, x + w * 0.22F, y + h * 0.3F, Math.min(w, h) * 0.55F, glow, 0.10F * alpha);
               softGlow(dl, x + w * 0.78F, y + h * 0.7F, Math.min(w, h) * 0.5F, accent, 0.09F * alpha);
            }
            case "Petals" -> {
               softGlow(dl, x + w * 0.2F, y + h * 0.25F, Math.min(w, h) * 0.5F, accent2, 0.10F * alpha);
               for (int i = 0; i < 22; i++) {
                  int hash = (i * 73428767) ^ 0x51ED270B;
                  hash ^= hash >>> 13;
                  float baseX = ((hash & 0xFFFF) / 65535.0F) * w;
                  float baseY = (((hash >>> 8) & 0xFFFF) / 65535.0F);
                  float fall = (float)(time * (0.035 + (i % 4) * 0.012));
                  float py = y + ((baseY + fall) % 1.0F) * h;
                  float px = x + baseX + (float)Math.sin(time * 0.8 + i * 1.9) * 22.0F;
                  int col = i % 2 == 0 ? accent2 : glow;
                  int a = Math.round(150.0F * alpha);
                  float size = 2.2F + (i % 3) * 1.1F;
                  dl.addCircleFilled(px, py, size, a << 24 | col & 0xFFFFFF, 8);
                  dl.addCircleFilled(px + size * 0.8F, py - size * 0.4F, size * 0.55F, (int)(a * 0.7F) << 24 | col & 0xFFFFFF, 8);
               }
            }
            case "Neon" -> {
               float pulse = speed <= 0.0F ? 0.55F : 0.45F + 0.35F * (float)Math.sin(time * 2.2);
               dl.addRect(x + 3.0F, y + 3.0F, x + w - 3.0F, y + h - 3.0F, GuiPalette.withAlpha(glow, 0.35F * pulse * alpha), r, 0, 2.0F);
               for (int i = 0; i < 5; i++) {
                  float ly = y + h * (0.2F + i * 0.16F);
                  float lx = x + (float)((time * 26.0 + i * 137.0) % Math.max(1.0F, w * 0.7F));
                  dl.addLine(lx, ly, Math.min(x + w - 8.0F, lx + 90.0F), ly, GuiPalette.withAlpha(accent2, 0.16F * pulse * alpha), 1.2F);
               }
               softGlow(dl, x + w * 0.85F, y + h * 0.15F, Math.min(w, h) * 0.4F, glow, 0.12F * alpha);
            }
            case "Gold" -> {
               dl.addRect(x + 4.0F, y + 4.0F, x + w - 4.0F, y + h - 4.0F, GuiPalette.withAlpha(accent2, 0.42F * alpha), r, 0, 1.0F);
               float sweep = speed <= 0.0F ? 0.5F : (float)((time * 0.10) % 1.0);
               float gy = y + 4.0F + sweep * (h - 8.0F);
               dl.addRectFilledMultiColor(x + 4.0F, Math.max(y + 4.0F, gy - 26.0F), x + w - 4.0F, gy, 0, GuiPalette.withAlpha(accent2, 0.0F), GuiPalette.withAlpha(accent2, 0.08F * alpha), GuiPalette.withAlpha(accent2, 0.08F * alpha));
               softGlow(dl, x + w * 0.5F, y + h * 0.5F, Math.min(w, h) * 0.55F, accent2, 0.05F * alpha);
            }
            case "Plasma" -> {
               softGlow(dl, x + w * 0.25F, y + h * 0.75F, Math.min(w, h) * 0.5F, accent2, 0.09F * alpha);
               for (int i = 0; i < 18; i++) {
                  int hash = (i * 912931) ^ 0x2C1B3C6D;
                  hash ^= hash >>> 12;
                  float bx = ((hash & 0xFFFF) / 65535.0F) * w;
                  float by = (((hash >>> 8) & 0xFFFF) / 65535.0F);
                  float rise = (float)((by - time * (0.02 + (i % 3) * 0.008)) % 1.0F);
                  if (rise < 0.0F) rise += 1.0F;
                  float px = x + bx + (float)Math.sin(time + i) * 14.0F;
                  float py = y + rise * h;
                  int a = Math.round((90.0F + 80.0F * (float)Math.sin(time * 2.0 + i)) * alpha);
                  if (a > 4) {
                     dl.addCircleFilled(px, py, 1.6F + (i % 2), a << 24 | accent2 & 0xFFFFFF, 6);
                  }
               }
            }
            default -> {
               float drift = speed <= 0.0F ? 0.0F : (float)Math.sin(time * 0.35) * 30.0F;
               softGlow(dl, x + w * 0.18F + drift, y + h * 0.25F, Math.min(w, h) * 0.7F, glow, 0.13F * alpha);
               softGlow(dl, x + w * 0.82F - drift, y + h * 0.72F, Math.min(w, h) * 0.6F, accent, 0.12F * alpha);
               softGlow(dl, x + w * 0.5F, y + h * 0.1F, Math.min(w, h) * 0.45F, accent2, 0.07F * alpha);
            }
         }
      } finally {
         dl.popClipRect();
      }
   }

   private static void softGlow(ImDrawList dl, float cx, float cy, float radius, int abgrColor, float alpha) {
      if (alpha <= 0.002F) {
         return;
      }
      int col = abgrColor & 0xFFFFFF;
      for (int i = 0; i < 4; i++) {
         float f = 1.0F - i * 0.22F;
         int a = Math.round(alpha * 255.0F * 0.25F * (1.0F - i * 0.18F));
         dl.addCircleFilled(cx, cy, radius * f, a << 24 | col, 24);
      }
   }

   /** Draws the active theme-change animation over the ClickGUI. */
   public static void drawOverlay(float dt) {
      String kind = GuiPalette.transitionKind();
      float elapsed = GuiPalette.transitionElapsed();
      float duration = GuiPalette.transitionDuration();
      if (elapsed >= duration || duration <= 0.0F) {
         return;
      }
      if ("Crossfade".equals(kind)) {
         // Palette colors blend over 300 ms; no overlay is needed.
         return;
      }
      float t = Math.max(0.0F, Math.min(1.0F, elapsed / duration));
      ImDrawList fg = ImGui.getForegroundDrawList();
      float sw = ImGui.getIO().getDisplaySizeX();
      float sh = ImGui.getIO().getDisplaySizeY();
      ClientTheme old = GuiPalette.previousTheme();
      int oldAccent = GuiPalette.abgr(0xFF000000 | (old != null ? old.accent : GuiPalette.theme().accent));
      int oldAccent2 = GuiPalette.abgr(0xFF000000 | (old != null ? old.accent2 : GuiPalette.theme().accent2));
      int oldGlow = GuiPalette.abgr(0xFF000000 | (old != null ? old.glow : GuiPalette.theme().glow));
      int accent = GuiPalette.accent();
      int accent2 = GuiPalette.accent2();
      int glow = GuiPalette.glow();

      switch (kind) {
         case "Wipe" -> {
            float x = -90.0F + t * (sw + 180.0F);
            int trail = GuiPalette.withAlpha(accent2, 0.16F * (1.0F - t * 0.5F));
            fg.addRectFilledMultiColor(Math.max(0.0F, x - 150.0F), 0.0F, Math.max(0.0F, x), sh, 0, trail, trail, 0);
            fg.addRectFilled(x - 6.0F, 0.0F, x + 6.0F, sh, GuiPalette.withAlpha(glow, 0.30F * (1.0F - t * 0.4F)));
            fg.addRectFilled(x - 2.0F, 0.0F, x + 2.0F, sh, GuiPalette.withAlpha(accent, 0.95F * (1.0F - t * 0.5F)));
            fg.addRectFilled(x - 1.0F, 0.0F, x + 1.0F, sh, GuiPalette.withAlpha(GuiPalette.abgr(0xFFFFFFFF), 0.8F * (1.0F - t)));
         }
         case "Dissolve" -> {
            float inv = 1.0F - t;
            for (int i = 0; i < PARTICLES; i++) {
               int hash = i * 73428767 ^ 0x5F3759DF;
               hash ^= hash >>> 13;
               float rx = ((hash & 0xFFFF) / 65535.0F) * sw;
               hash *= 31;
               float ry = (((hash >>> 8) & 0xFFFF) / 65535.0F) * sh;
               hash ^= hash >>> 7;
               float size = 2.0F + ((hash & 31) / 31.0F) * 5.0F;
               float driftX = (((hash >>> 5) & 63) - 31.5F) * 0.6F * t;
               float driftY = -18.0F * t - ((hash >>> 11) & 31) * 0.4F * t;
               int color = (i % 3 == 0) ? oldAccent2 : ((i % 3 == 1) ? oldAccent : oldGlow);
               int alpha = Math.round(210.0F * inv * inv);
               if (alpha > 3) {
                  fg.addCircleFilled(rx + driftX, ry + driftY, size * (0.5F + 0.5F * inv), alpha << 24 | color & 0xFFFFFF, 8);
               }
            }
            fg.addRectFilled(0.0F, 0.0F, sw, sh, Math.round(40.0F * inv * inv) << 24 | accent & 0xFFFFFF);
         }
         default -> {
            float cx = GuiPalette.transitionX() >= 0.0F ? GuiPalette.transitionX() : sw * 0.5F;
            float cy = GuiPalette.transitionY() >= 0.0F ? GuiPalette.transitionY() : sh * 0.5F;
            float maxDist = (float)Math.sqrt(Math.max(cx, sw - cx) * Math.max(cx, sw - cx) + Math.max(cy, sh - cy) * Math.max(cy, sh - cy));
            float eased = 1.0F - (1.0F - t) * (1.0F - t);
            float radius = 10.0F + eased * maxDist;
            int fill = GuiPalette.withAlpha(accent, 0.16F * (1.0F - t));
            fg.addCircleFilled(cx, cy, radius, fill, 64);
            int ring = GuiPalette.withAlpha(glow, 0.85F * (1.0F - t));
            fg.addCircle(cx, cy, radius, ring, 64, 2.0F + 7.0F * (1.0F - t));
            fg.addCircle(cx, cy, Math.max(0.0F, radius - 10.0F), GuiPalette.withAlpha(accent2, 0.5F * (1.0F - t)), 64, 1.5F);
         }
      }
   }
}

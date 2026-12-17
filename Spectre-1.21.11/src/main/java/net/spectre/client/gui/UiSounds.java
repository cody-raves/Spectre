package net.spectre.client.gui;

import imgui.ImGui;
import imgui.ImGuiIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.spectre.client.config.ThemeStore;

/** Plays the ClickGUI feedback sounds. Sounds follow the theme's UI sound settings. */
public final class UiSounds {
   private static final SoundEvent CLICK = sound("match_a_click");
   private static final SoundEvent SCROLL = sound("match_b_scroll_loop");
   private static final SoundEvent HOVER = sound("match_c_hover");
   private static final SoundEvent SLIDER = sound("match_d_slider");
   private static final SoundEvent TOGGLE_ON = sound("match_e_toggle_on");
   private static final SoundEvent TOGGLE_OFF = sound("match_e_toggle_off");
   private static final long SLIDER_INTERVAL_NS = 35_000_000L;
   private static final long SCROLL_TAIL_NS = 150_000_000L;
   private static long lastSliderAt;
   private static long lastScrollAt;
   private static int lastHoveredId;
   private static SoundInstance scrollLoop;

   private UiSounds() {
   }

   private static SoundEvent sound(String name) {
      return SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("spectre", name));
   }

   private static float volume() {
      ThemeStore theme = ThemeStore.get();
      if (!theme.uiSounds.get()) {
         return 0.0F;
      }

      return Math.max(0.0F, Math.min(1.0F, theme.uiSoundVolume.get()));
   }

   private static void play(SoundEvent sound, float pitch) {
      Minecraft mc = Minecraft.getInstance();
      float vol = volume();
      if (mc == null || mc.getSoundManager() == null || vol <= 0.0F) {
         return;
      }

      mc.getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, vol));
   }

   public static void toggle(boolean on) {
      play(on ? TOGGLE_ON : TOGGLE_OFF, 1.0F);
   }

   public static void slider(float value, float min, float max) {
      float vol = volume();
      if (vol <= 0.0F) {
         return;
      }

      long now = System.nanoTime();
      if (now - lastSliderAt < SLIDER_INTERVAL_NS) {
         return;
      }

      float span = max - min;
      float t = span > 0.0F ? Math.max(0.0F, Math.min(1.0F, (value - min) / span)) : 0.0F;
      Minecraft mc = Minecraft.getInstance();
      if (mc == null || mc.getSoundManager() == null) {
         return;
      }

      lastSliderAt = now;
      mc.getSoundManager().play(SimpleSoundInstance.forUI(SLIDER, 0.7F + 0.9F * t, vol));
   }

   public static void scrollMoved() {
      float vol = volume();
      Minecraft mc = Minecraft.getInstance();
      if (vol <= 0.0F || mc == null || mc.getSoundManager() == null) {
         return;
      }

      lastScrollAt = System.nanoTime();
      if (scrollLoop == null || !mc.getSoundManager().isActive(scrollLoop)) {
         scrollLoop = new SimpleSoundInstance(
            SCROLL.location(),
            SoundSource.MASTER,
            vol,
            1.0F,
            RandomSource.create(),
            true,
            0,
            SoundInstance.Attenuation.NONE,
            0.0,
            0.0,
            0.0,
            true
         );
         mc.getSoundManager().play(scrollLoop);
      }
   }

   public static void stopScroll() {
      lastScrollAt = 0L;
      if (scrollLoop != null) {
         Minecraft mc = Minecraft.getInstance();
         if (mc != null && mc.getSoundManager() != null) {
            mc.getSoundManager().stop(scrollLoop);
         }

         scrollLoop = null;
      }
   }

   /** Called once per ClickGUI frame. Handles hover, click and the scroll loop time-out. */
   public static void tick() {
      float vol = volume();
      Minecraft mc = Minecraft.getInstance();
      if (vol <= 0.0F || mc == null || mc.getSoundManager() == null) {
         stopScroll();
         lastHoveredId = 0;
         return;
      }

      if (scrollLoop != null && System.nanoTime() - lastScrollAt > SCROLL_TAIL_NS) {
         stopScroll();
      }

      int hovered = imgui.internal.ImGui.getHoveredID();
      if (hovered != 0 && hovered != lastHoveredId) {
         play(HOVER, 1.0F);
      }

      lastHoveredId = hovered;
      ImGuiIO io = ImGui.getIO();
      if (hovered != 0 && (io.getMouseClicked(0) || io.getMouseClicked(1))) {
         play(CLICK, 1.0F);
      }
   }

   /** Called when the ClickGUI screen closes. */
   public static void onGuiClosed() {
      stopScroll();
      lastHoveredId = 0;
   }
}

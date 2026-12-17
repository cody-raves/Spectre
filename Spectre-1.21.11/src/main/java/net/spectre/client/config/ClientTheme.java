package net.spectre.client.config;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

/** Built-in frosted-glass purple themes. Every color is 0xAARRGGBB. */
@Environment(EnvType.CLIENT)
public enum ClientTheme {
   CRIMSON_NEBULA("Crimson Nebula", false, 0xC026D3, 0xFF3B6B, 0x1E0B2E, 0x2A103F, 0xF5EEFF, 0xB9A3D6, 0x7A2E8F, 0xFF3B6B, "Glow"),
   VOID_PURPLE("Void Purple", false, 0x8B5CF6, 0xC084FC, 0x09060F, 0x120B1D, 0xEDE9FE, 0x8577A8, 0x4C1D95, 0x7C3AED, "Glow"),
   AMETHYST_FROST("Amethyst Frost", true, 0x9B6DFF, 0xC8B6FF, 0xEAE4F7, 0xF6F1FF, 0x2A1745, 0x6B5A8C, 0xC9B8F0, 0xB79CFF, "Glow"),
   NEON_SYNTH("Neon Synth", false, 0xD946EF, 0xFF4FD8, 0x12001F, 0x1E0730, 0xFFF0FF, 0xB48CE0, 0xFF2BD6, 0xF0ABFC, "Neon"),
   GALAXY("Galaxy", false, 0x7C4DFF, 0x3B82F6, 0x080820, 0x11112E, 0xEAE8FF, 0x8B8BC4, 0x4338CA, 0x818CF8, "Stars"),
   ROYAL_GOLD("Royal Gold", false, 0x7C3AED, 0xF2C14E, 0x170B2B, 0x23123D, 0xFBF4E6, 0xB9A47E, 0xD4A437, 0xF2C14E, "Gold"),
   TOXIC_PLASMA("Toxic Plasma", false, 0x9333EA, 0xA3E635, 0x100A1E, 0x1A1030, 0xF3FFE5, 0x9EAF86, 0x65A30D, 0xBEF264, "Plasma"),
   SAKURA_DUSK("Sakura Dusk", false, 0xB565F5, 0xFF8FC7, 0x22102E, 0x2F1740, 0xFFF0F8, 0xCDB0D8, 0xE879B9, 0xFF9ECD, "Petals");

   public final String displayName;
   public final boolean light;
   public final int accent;
   public final int accent2;
   public final int panel;
   public final int card;
   public final int text;
   public final int muted;
   public final int border;
   public final int glow;
   public final String effect;

   ClientTheme(String displayName, boolean light, int accent, int accent2, int panel, int card,
               int text, int muted, int border, int glow, String effect) {
      this.displayName = displayName;
      this.light = light;
      this.accent = accent;
      this.accent2 = accent2;
      this.panel = panel;
      this.card = card;
      this.text = text;
      this.muted = muted;
      this.border = border;
      this.glow = glow;
      this.effect = effect;
   }

   public static String[] names() {
      ClientTheme[] values = values();
      String[] out = new String[values.length];
      for (int i = 0; i < values.length; i++) {
         out[i] = values[i].displayName;
      }
      return out;
   }

   public static ClientTheme byName(String name) {
      if (name != null) {
         for (ClientTheme theme : values()) {
            if (theme.displayName.equals(name) || theme.name().equalsIgnoreCase(name)) {
               return theme;
            }
         }
      }
      return CRIMSON_NEBULA;
   }
}

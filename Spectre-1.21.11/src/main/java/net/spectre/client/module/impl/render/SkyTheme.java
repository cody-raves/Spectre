package net.spectre.client.module.impl.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

/** Sky palettes. Each theme has a day look and a night look. Light themes stay bright. */
@Environment(EnvType.CLIENT)
public enum SkyTheme {
   FOLLOW("Follow Theme", false,
      0x9B7BFF, 0xE6D9FF, 0xF6F0FF, 0xFFB6E0,
      0x140B26, 0x3A2266, 0xC084FC,
      0xC026D3, 0xFF7AD9, 0xF5EEFF, 0xFF6B9E, 0xE0C8FF, 1.0F, 0.8F),
   CRIMSON_NEBULA("Crimson Nebula", false,
      0x7A3BC4, 0xD47AB0, 0xFFE4F0, 0xFF5C7A,
      0x150520, 0x4E0F3A, 0xFF3B6B,
      0xC026D3, 0xFF8FB0, 0xF5EEFF, 0xE0527A, 0xD9A3FF, 1.0F, 0.85F),
   VOID_PURPLE("Void Purple", false,
      0x4C2E8F, 0x8F6BD8, 0xE4D9FF, 0xB98BFF,
      0x05040A, 0x1A0F33, 0x7C3AED,
      0x8B5CF6, 0xC084FC, 0xEDE9FE, 0x6D55B8, 0x9C8CDB, 0.9F, 0.7F),
   AMETHYST_FROST("Amethyst Frost", true,
      0x8E7CF0, 0xE7D8FF, 0xF8F3FF, 0xD9B6FF,
      0x3A2A66, 0x9A84D8, 0xC8B6FF,
      0x9B6DFF, 0xE6D6FF, 0xFFF8FF, 0xC8B6FF, 0xE9DCFF, 0.6F, 0.75F),
   NEON_SYNTH("Neon Synth", false,
      0x7A2BD9, 0xD946EF, 0xFFE0FB, 0xFF4FD8,
      0x0E0018, 0x3A0A5C, 0xFF2BD6,
      0xD946EF, 0xFF8AE2, 0xFFF0FF, 0xB44CC9, 0xE2A6FF, 1.0F, 1.0F),
   GALAXY("Galaxy", false,
      0x2B2E7A, 0x6A6FD8, 0xD6D9FF, 0x8F7BFF,
      0x05061A, 0x1C1C4C, 0x6D7BFF,
      0x6D5CFF, 0x6EA8FF, 0xEAE8FF, 0x4A5AC8, 0x9FA8FF, 1.35F, 0.85F),
   ROYAL_GOLD("Royal Gold", false,
      0x5B2E9A, 0xC99A4E, 0xFFF1CE, 0xF2C14E,
      0x160826, 0x3D1F52, 0xD4A437,
      0x7C3AED, 0xF2C14E, 0xFBF4E6, 0x8A6BC8, 0xE8CC8A, 1.0F, 0.8F),
   TOXIC_PLASMA("Toxic Plasma", false,
      0x5B2A9E, 0x8FBF3F, 0xEFFFCF, 0xA3E635,
      0x0D0518, 0x2A104A, 0xA3E635,
      0x9333EA, 0xBEF264, 0xF3FFE5, 0x6E9A3A, 0xB7D98A, 1.0F, 0.95F),
   SAKURA_DUSK("Sakura Dusk", false,
      0x8A5CD6, 0xFFA8D4, 0xFFEAF5, 0xFF8FC7,
      0x24102E, 0x6B2E66, 0xFF9ECD,
      0xB565F5, 0xFFB6DD, 0xFFF0F8, 0xE07AAE, 0xE9B3D8, 1.0F, 0.85F),
   FROSTED_DAY("Frosted Day", true,
      0xB9A8FF, 0xF4EDFF, 0xFFFFFF, 0xE3C8FF,
      0x6E5BA8, 0xC3B2F0, 0xDCCBFF,
      0xB79CFF, 0xF0E6FF, 0xFFFFFF, 0xCDBFFF, 0xF0E6FF, 0.45F, 0.6F),
   AURORA_BOREALIS("Aurora Borealis", false,
      0x3B4CA8, 0x7FA8D8, 0xE0F0FF, 0x6DDFB0,
      0x071022, 0x123A4A, 0x4FD8B0,
      0x4FD8B0, 0xA58BFA, 0xE8FFF7, 0x5FC8A8, 0x9A90E8, 1.0F, 1.0F),
   CUSTOM("Custom", false,
      0x5B2E9A, 0xC08CD8, 0xF0E0FF, 0xE0A0C0,
      0x140F28, 0x3A2A55, 0xC080FF,
      0x8B5CF6, 0xC084FC, 0xF5EEFF, 0x9A6BC8, 0xC0A0E0, 1.0F, 0.85F);

   public final String displayName;
   public final boolean light;
   public final int dayZenith;
   public final int dayHorizon;
   public final int dayCloud;
   public final int sunset;
   public final int nightZenith;
   public final int nightHorizon;
   public final int twilight;
   public final int auroraLow;
   public final int auroraHigh;
   public final int starTint;
   public final int nebulaTint;
   public final int milkyTint;
   public final float starDensity;
   public final float auroraStrength;

   SkyTheme(String displayName, boolean light,
            int dayZenith, int dayHorizon, int dayCloud, int sunset,
            int nightZenith, int nightHorizon, int twilight,
            int auroraLow, int auroraHigh, int starTint, int nebulaTint, int milkyTint,
            float starDensity, float auroraStrength) {
      this.displayName = displayName;
      this.light = light;
      this.dayZenith = dayZenith;
      this.dayHorizon = dayHorizon;
      this.dayCloud = dayCloud;
      this.sunset = sunset;
      this.nightZenith = nightZenith;
      this.nightHorizon = nightHorizon;
      this.twilight = twilight;
      this.auroraLow = auroraLow;
      this.auroraHigh = auroraHigh;
      this.starTint = starTint;
      this.nebulaTint = nebulaTint;
      this.milkyTint = milkyTint;
      this.starDensity = starDensity;
      this.auroraStrength = auroraStrength;
   }

   public static String[] names() {
      SkyTheme[] values = values();
      String[] out = new String[values.length];
      for (int i = 0; i < values.length; i++) {
         out[i] = values[i].displayName;
      }
      return out;
   }

   public static SkyTheme byName(String name) {
      if (name != null) {
         for (SkyTheme theme : values()) {
            if (theme.displayName.equals(name)) {
               return theme;
            }
         }
      }
      return FOLLOW;
   }
}

package net.spectre.client.module.impl.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Mth;

@Environment(EnvType.CLIENT)
final class AtmosphereMath {
   private AtmosphereMath() {
   }

   static float wave(float s) {
      return 0.5F * Mth.sin(s) + 0.3F * Mth.sin(s * 2.13F + 1.3F) + 0.2F * Mth.sin(s * 4.37F + 2.9F);
   }

   static float wave01(float s) {
      return 0.5F + 0.5F * wave(s);
   }

   static float smoothstep(float x) {
      x = Mth.clamp(x, 0.0F, 1.0F);
      return x * x * (3.0F - 2.0F * x);
   }

   static float fbm(float x, float y, float z) {
      float sum = 0.0F;
      float amplitude = 0.5F;
      float total = 0.0F;
      for (int octave = 0; octave < 3; octave++) {
         sum += amplitude * noise(x, y, z);
         total += amplitude;
         x *= 2.03F;
         y *= 2.03F;
         z *= 2.03F;
         amplitude *= 0.5F;
      }
      return sum / total;
   }

   private static float noise(float x, float y, float z) {
      int ix = Mth.floor(x);
      int iy = Mth.floor(y);
      int iz = Mth.floor(z);
      float fx = x - ix;
      float fy = y - iy;
      float fz = z - iz;
      fx = fx * fx * (3.0F - 2.0F * fx);
      fy = fy * fy * (3.0F - 2.0F * fy);
      fz = fz * fz * (3.0F - 2.0F * fz);
      float x00 = Mth.lerp(fx, hash(ix, iy, iz), hash(ix + 1, iy, iz));
      float x10 = Mth.lerp(fx, hash(ix, iy + 1, iz), hash(ix + 1, iy + 1, iz));
      float x01 = Mth.lerp(fx, hash(ix, iy, iz + 1), hash(ix + 1, iy, iz + 1));
      float x11 = Mth.lerp(fx, hash(ix, iy + 1, iz + 1), hash(ix + 1, iy + 1, iz + 1));
      return Mth.lerp(fz, Mth.lerp(fy, x00, x10), Mth.lerp(fy, x01, x11));
   }

   private static float hash(int x, int y, int z) {
      int h = x * 374761393 + y * 668265263 + z * 1274126177;
      h = (h ^ h >>> 13) * 1274126177;
      return ((h ^ h >>> 16) & 16777215) / 1.6777215E7F;
   }
}

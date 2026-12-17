package net.spectre.client.module.impl.render;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import org.joml.Vector3f;

/**
 * Lightweight sky renderer. Static geometry (stars, band, nebulae, halos, sun and moon) is built once.
 * The dome and aurora are low-poly and only re-uploaded when their colors actually change.
 */
@Environment(EnvType.CLIENT)
final class SkyEngine {
   private static final float R = 100.0F;
   private static final float[] RINGS = new float[]{-30.0F, -10.0F, 0.0F, 8.0F, 20.0F, 36.0F, 58.0F, 90.0F};
   private static final int SEG = 24;
   private static final int STARS = 760;
   private static final int BAND_COLS = 90;
   private static final int BAND_ROWS = 8;
   private static final int NEB_COLS = 36;
   private static final int NEB_ROWS = 18;
   private static final int AURORA_SEG = 24;
   private static final int AURORA_ROWS = 4;
   private static final float[][] CURTAINS = new float[][]{{-40.0F, 22.0F, 78.0F, 18.0F}, {6.0F, 28.0F, 100.0F, 23.0F}, {54.0F, 20.0F, 70.0F, 16.0F}};
   private static final Vector3f BAND_NORMAL = new Vector3f(0.42F, 0.5F, 0.76F).normalize();

   private final SkyGfx dome = new SkyGfx("Spectre sky dome", SkyGfx.PAINT, (RINGS.length - 1) * SEG);
   private final SkyGfx endDome = new SkyGfx("Spectre end sky", SkyGfx.PAINT, (RINGS.length - 1) * SEG);
   private final SkyGfx haloWarm = new SkyGfx("Spectre sun halo", SkyGfx.GLOW, 96);
   private final SkyGfx haloCool = new SkyGfx("Spectre moon halo", SkyGfx.GLOW, 96);
   private final SkyGfx meteor = new SkyGfx("Spectre meteors", SkyGfx.GLOW, 8);
   private final SkyGfx starMesh = new SkyGfx("Spectre stars", SkyGfx.GLOW, STARS + 80);
   private final SkyGfx bandMesh = new SkyGfx("Spectre milky way", SkyGfx.GLOW, BAND_COLS * BAND_ROWS);
   private final SkyGfx nebulaMesh = new SkyGfx("Spectre nebulae", SkyGfx.GLOW, NEB_COLS * NEB_ROWS);
   private final SkyGfx auroraMesh = new SkyGfx("Spectre aurora", SkyGfx.GLOW, CURTAINS.length * AURORA_SEG * AURORA_ROWS);
   private final SkyGfx objects = new SkyGfx("Spectre sky visitors", SkyGfx.PAINT, 128);
   private final SkyGfx moon = new SkyGfx("Spectre ghost moon", SkyGfx.PAINT, 96);
   private final SkyGfx moonGlow = new SkyGfx("Spectre ghost moon glow", SkyGfx.GLOW, 192);
   private final SkyGfx sun = new SkyGfx("Spectre spectral sun", SkyGfx.PAINT, 96);
   private final SkyGfx corona = new SkyGfx("Spectre solar corona", SkyGfx.GLOW, 192);
   private final float[] dirX = new float[STARS];
   private final float[] dirY = new float[STARS];
   private final float[] dirZ = new float[STARS];
   private final float[] starSize = new float[STARS];
   private final float[] starLight = new float[STARS];
   private final int[] starColour = new int[STARS];
   private boolean starsBuilt;
   private int bandTint;
   private int nebulaTint;
   private int sunTint;
   private int moonTint;
   private int domeKey;
   private boolean domeBuilt;
   private float sunAngle;
   private float moonAngle;
   private float sunX;
   private float sunY;
   private int zenith;
   private int horizon;
   private int glowColour;
   private float glowStrength;
   private int sunsetColour;
   private int starTint = 0xFFFFFF;
   private float lightFactor;
   private float rainFactor;
   private float starDensity = 1.0F;
   private boolean ready;
   private long meteorStart;
   private long meteorEnd;
   private long nextMeteor;
   private float mx;
   private float my;
   private float mz;
   private float tx;
   private float ty;
   private float tz;
   private long lastAuroraAt;
   private long lastTwinkleAt;

   void update(float sunAngle, float moonAngle, float rain, float thunder, float flash,
               int zenith, int horizon, int glowColour, float glowStrength, int sunsetColour,
               int starTint, float lightFactor, float starDensity) {
      this.sunAngle = sunAngle;
      this.moonAngle = moonAngle;
      this.sunX = -Mth.sin(sunAngle);
      this.sunY = Mth.cos(sunAngle);
      this.zenith = weather(zenith, rain, thunder, flash);
      this.horizon = weather(horizon, rain, thunder, flash);
      this.glowColour = sunsetColour;
      this.glowStrength = Mth.clamp(glowStrength * (1.0F - rain), 0.0F, 1.0F);
      this.sunsetColour = sunsetColour;
      this.starTint = starTint;
      this.lightFactor = lightFactor;
      this.rainFactor = rain;
      this.starDensity = starDensity;
      this.ready = true;
   }

   private static int weather(int rgb, float rain, float thunder, float flash) {
      if (rain <= 0.001F && thunder <= 0.001F && flash <= 0.001F) {
         return rgb;
      }
      int grey = scale(luma(rgb), 0.88F);
      rgb = ARGB.srgbLerp(rain * 0.45F, rgb, grey);
      rgb = scale(rgb, 1.0F - 0.22F * rain - 0.18F * thunder);
      return flash > 0.0F ? ARGB.srgbLerp(flash * 0.45F, rgb, 15265023) : rgb;
   }

   boolean ready() {
      return this.ready;
   }

   int horizonToward(float x, float z) {
      float len = Mth.sqrt(x * x + z * z);
      return len < 1.0E-4F ? this.horizon : colourAt(x / len, 0.02F, z / len);
   }

   float golden() {
      return 1.0F - Math.min(1.0F, Math.abs(this.sunY - 0.06F) / 0.22F);
   }

   float nightness() {
      return AtmosphereMath.smoothstep((0.05F - this.sunY) / 0.4F) * (1.0F - this.lightFactor * 0.85F);
   }

   int twilightGlow() {
      return this.glowColour;
   }

   int cloudTint() {
      return this.horizon;
   }

   void renderDome(PoseStack pose) {
      int key = this.zenith * 31 + this.horizon;
      key = key * 31 + Float.floatToIntBits(Math.round(this.glowStrength * 32.0F) / 32.0F);
      key = key * 31 + this.glowColour;
      key = key * 31 + Math.round(this.sunX * 16.0F);
      key = key * 31 + Math.round(this.sunY * 16.0F);
      if (!this.domeBuilt || key != this.domeKey) {
         this.domeKey = key;
         this.domeBuilt = true;
         BufferBuilder builder = this.dome.begin();
         this.domeQuads(builder, false);
         this.dome.upload(builder);
      }
      this.dome.draw(pose, 1.0F);
   }

   void renderEndDome(PoseStack pose) {
      if (!this.endDome.isBuilt()) {
         BufferBuilder builder = this.endDome.begin();
         this.domeQuads(builder, true);
         this.endDome.upload(builder);
      }
      this.endDome.draw(pose, 1.0F);
   }

   private void domeQuads(BufferBuilder builder, boolean end) {
      for (int ring = 0; ring < RINGS.length - 1; ring++) {
         for (int s = 0; s < SEG; s++) {
            this.corner(builder, RINGS[ring], s, end);
            this.corner(builder, RINGS[ring], s + 1, end);
            this.corner(builder, RINGS[ring + 1], s + 1, end);
            this.corner(builder, RINGS[ring + 1], s, end);
         }
      }
   }

   private void corner(BufferBuilder builder, float elevationDeg, int segment, boolean end) {
      float el = elevationDeg * (float)(Math.PI / 180.0);
      float az = segment / (float)SEG * (float)(Math.PI * 2);
      float x = Mth.cos(el) * Mth.cos(az);
      float y = Mth.sin(el);
      float z = Mth.cos(el) * Mth.sin(az);
      int rgb = end ? endColour(y) : this.colourAt(x, y, z);
      SkyGfx.vertex(builder, x * R, y * R, z * R, 0xFF000000 | rgb);
   }

   private int colourAt(float x, float y, float z) {
      int rgb = ARGB.srgbLerp((float)Math.sqrt(Math.max(y, 0.0F)), this.horizon, this.zenith);
      if (y < 0.0F) {
         rgb = scale(rgb, 1.0F - 0.25F * AtmosphereMath.smoothstep(-y / 0.4F));
      }
      if (this.glowStrength > 0.002F) {
         float toSun = Math.max(0.0F, x * this.sunX + y * this.sunY);
         float horizontal = Math.max(0.0F, this.sunX < 0.0F ? -x : x);
         float near = (float)(Math.pow(toSun, 6.0) * 0.8 + toSun * toSun * 0.2);
         float band = (float)(Math.exp(-Math.abs(y) * 9.0) * Math.pow(horizontal, 1.5));
         float amount = Mth.clamp(this.glowStrength * (near + band * 0.55F), 0.0F, 1.0F);
         rgb = ARGB.srgbLerp(amount, rgb, this.glowColour);
      }
      return rgb & 0xFFFFFF;
   }

   private static int endColour(float y) {
      return ARGB.srgbLerp((float)Math.sqrt(Math.max(y, 0.0F)), 0x2A1B44, 0x0B0914) & 0xFFFFFF;
   }

   void renderHalos(PoseStack pose, float rainBrightness, float night) {
      float low = 1.0F - AtmosphereMath.smoothstep(this.sunY / 0.35F);
      float sunAlpha = AtmosphereMath.smoothstep((this.sunY + 0.12F) / 0.12F) * rainBrightness * (0.4F + 0.3F * low);
      if (sunAlpha > 0.01F) {
         BufferBuilder builder = this.haloWarm.begin();
         haloQuads(builder, this.sunAngle, 28.0F * (1.0F + 0.5F * low), ARGB.srgbLerp(low, 16773584, 16742963), sunAlpha);
         this.haloWarm.upload(builder);
         this.haloWarm.draw(pose, 1.0F);
      }
      float moonAlpha = 0.28F * night * rainBrightness;
      if (moonAlpha > 0.01F) {
         BufferBuilder builder = this.haloCool.begin();
         haloQuads(builder, this.moonAngle, 34.0F, 0xB9C8FF, moonAlpha);
         this.haloCool.upload(builder);
         this.haloCool.draw(pose, 1.0F);
      }
   }

   private static void haloQuads(BufferBuilder builder, float angle, float radius, int rgb, float alpha) {
      float[] radii = new float[]{0.0F, radius * 0.2F, radius * 0.48F, radius * 0.75F, radius};
      float[] alphas = new float[]{1.0F, 0.5F, 0.2F, 0.06F, 0.0F};
      float cosA = Mth.cos(angle);
      float sinA = Mth.sin(angle);
      for (int ring = 0; ring < 4; ring++) {
         for (int s = 0; s < 16; s++) {
            haloVertex(builder, radii[ring], s, cosA, sinA, rgb, alphas[ring] * alpha);
            haloVertex(builder, radii[ring], s + 1, cosA, sinA, rgb, alphas[ring] * alpha);
            haloVertex(builder, radii[ring + 1], s + 1, cosA, sinA, rgb, alphas[ring + 1] * alpha);
            haloVertex(builder, radii[ring + 1], s, cosA, sinA, rgb, alphas[ring + 1] * alpha);
         }
      }
   }

   private static void haloVertex(BufferBuilder builder, float r, int segment, float cosA, float sinA, int rgb, float alpha) {
      float around = segment / 16.0F * (float)(Math.PI * 2);
      float lx = Mth.cos(around) * r;
      float ly = R;
      float lz = Mth.sin(around) * r;
      float y = ly * cosA - lz * sinA;
      float z = ly * sinA + lz * cosA;
      SkyGfx.vertex(builder, -z, y, lx, Math.round(Mth.clamp(alpha, 0.0F, 1.0F) * 255.0F) << 24 | rgb & 0xFFFFFF);
   }

   void renderStars(PoseStack pose, float alpha, int tint) {
      if (!this.starsBuilt || this.starTint != tint) {
         this.starsBuilt = true;
         this.buildStars(tint);
      }
      long now = System.nanoTime();
      float pulse = 0.88F + 0.12F * (float)Math.sin(now * 1.7E-9);
      this.starMesh.draw(pose, alpha * pulse);
   }

   private void buildStars(int tint) {
      RandomSource random = RandomSource.create(10842L);
      Vector3f a = new Vector3f();
      Vector3f b = new Vector3f();
      bandAxes(a, b);
      BufferBuilder builder = this.starMesh.begin();
      for (int i = 0; i < STARS; i++) {
         float x;
         float y;
         float z;
         if (random.nextFloat() < 0.3F) {
            float along = random.nextFloat() * (float)(Math.PI * 2);
            float across = (float)random.nextGaussian() * 9.0F * (float)(Math.PI / 180.0);
            float ca = Mth.cos(across);
            float sa = Mth.sin(across);
            x = ca * (Mth.cos(along) * a.x + Mth.sin(along) * b.x) + sa * BAND_NORMAL.x;
            y = ca * (Mth.cos(along) * a.y + Mth.sin(along) * b.y) + sa * BAND_NORMAL.y;
            z = ca * (Mth.cos(along) * a.z + Mth.sin(along) * b.z) + sa * BAND_NORMAL.z;
         } else {
            y = random.nextFloat() * 2.0F - 1.0F;
            float around = random.nextFloat() * (float)(Math.PI * 2);
            float flat = Mth.sqrt(1.0F - y * y);
            x = flat * Mth.cos(around);
            z = flat * Mth.sin(around);
         }
         float big = (float)Math.pow(random.nextFloat(), 5.0);
         float size = 0.12F + 0.42F * big;
         float light = Mth.clamp(0.35F + 0.65F * big + 0.2F * random.nextFloat(), 0.0F, 1.0F);
         int rgb = ARGB.srgbLerp(random.nextFloat(), 0xE8ECFF, tint) & 0xFFFFFF;
         float ux;
         float uy;
         float uz;
         if (Math.abs(y) < 0.9F) {
            ux = z;
            uy = 0.0F;
            uz = -x;
         } else {
            ux = 0.0F;
            uy = -z;
            uz = y;
         }
         float ul = Mth.sqrt(ux * ux + uy * uy + uz * uz);
         ux /= ul;
         uy /= ul;
         uz /= ul;
         float vx = y * uz - z * uy;
         float vy = z * ux - x * uz;
         float vz = x * uy - y * ux;
         float cx = x * R;
         float cy = y * R;
         float cz = z * R;
         int argb = Math.round(light * 255.0F) << 24 | rgb;
         SkyGfx.vertex(builder, cx - ux * size - vx * size, cy - uy * size - vy * size, cz - uz * size - vz * size, argb);
         SkyGfx.vertex(builder, cx + ux * size - vx * size, cy + uy * size - vy * size, cz + uz * size - vz * size, argb);
         SkyGfx.vertex(builder, cx + ux * size + vx * size, cy + uy * size + vy * size, cz + uz * size + vz * size, argb);
         SkyGfx.vertex(builder, cx - ux * size + vx * size, cy - uy * size + vy * size, cz - uz * size + vz * size, argb);
      }
      this.starMesh.upload(builder);
   }

   void renderBand(PoseStack pose, float alpha, int tint) {
      if (!this.bandMesh.isBuilt() || this.bandTint != tint) {
         this.bandTint = tint;
         this.buildBand(tint);
      }
      this.bandMesh.draw(pose, alpha);
   }

   private void buildBand(int tint) {
      Vector3f a = new Vector3f();
      Vector3f b = new Vector3f();
      bandAxes(a, b);
      BufferBuilder builder = this.bandMesh.begin();
      float[][] px = new float[BAND_COLS + 1][BAND_ROWS + 1];
      float[][] py = new float[BAND_COLS + 1][BAND_ROWS + 1];
      float[][] pz = new float[BAND_COLS + 1][BAND_ROWS + 1];
      int[][] col = new int[BAND_COLS + 1][BAND_ROWS + 1];
      for (int c = 0; c <= BAND_COLS; c++) {
         float along = c / (float)BAND_COLS * (float)(Math.PI * 2);
         float ax = Mth.cos(along) * a.x + Mth.sin(along) * b.x;
         float ay = Mth.cos(along) * a.y + Mth.sin(along) * b.y;
         float az = Mth.cos(along) * a.z + Mth.sin(along) * b.z;
         float width = 0.55F + 0.45F * AtmosphereMath.fbm(ax * 1.7F, ay * 1.7F, az * 1.7F);
         for (int r = 0; r <= BAND_ROWS; r++) {
            float acrossDeg = (r / (float)BAND_ROWS * 2.0F - 1.0F) * 17.0F;
            float across = acrossDeg * (float)(Math.PI / 180.0);
            float ca = Mth.cos(across);
            float sa = Mth.sin(across);
            float x = ca * ax + sa * BAND_NORMAL.x;
            float y = ca * ay + sa * BAND_NORMAL.y;
            float z = ca * az + sa * BAND_NORMAL.z;
            px[c][r] = x * R;
            py[c][r] = y * R;
            pz[c][r] = z * R;
            float edge = acrossDeg / (17.0F * width);
            float core = (float)Math.exp(-edge * edge * 2.2F);
            float dust = 0.35F + 0.65F * AtmosphereMath.fbm(x * 6.0F, y * 6.0F, z * 6.0F);
            float glow = Mth.clamp(core * dust, 0.0F, 1.0F);
            int rgb = ARGB.srgbLerp(core, 0x6F77C8, tint) & 0xFFFFFF;
            col[c][r] = Math.round(glow * 0.36F * 255.0F) << 24 | rgb;
         }
      }
      for (int c = 0; c < BAND_COLS; c++) {
         for (int r = 0; r < BAND_ROWS; r++) {
            SkyGfx.vertex(builder, px[c][r], py[c][r], pz[c][r], col[c][r]);
            SkyGfx.vertex(builder, px[c + 1][r], py[c + 1][r], pz[c + 1][r], col[c + 1][r]);
            SkyGfx.vertex(builder, px[c + 1][r + 1], py[c + 1][r + 1], pz[c + 1][r + 1], col[c + 1][r + 1]);
            SkyGfx.vertex(builder, px[c][r + 1], py[c][r + 1], pz[c][r + 1], col[c][r + 1]);
         }
      }
      this.bandMesh.upload(builder);
   }

   void renderNebulae(PoseStack pose, float alpha, int tint) {
      if (alpha <= 0.002F) {
         return;
      }
      if (!this.nebulaMesh.isBuilt() || this.nebulaTint != tint) {
         this.nebulaTint = tint;
         this.buildNebulae(tint);
      }
      this.nebulaMesh.draw(pose, alpha);
   }

   private void buildNebulae(int tint) {
      BufferBuilder builder = this.nebulaMesh.begin();
      float[][] px = new float[NEB_COLS + 1][NEB_ROWS + 1];
      float[][] py = new float[NEB_COLS + 1][NEB_ROWS + 1];
      float[][] pz = new float[NEB_COLS + 1][NEB_ROWS + 1];
      int[][] col = new int[NEB_COLS + 1][NEB_ROWS + 1];
      for (int c = 0; c <= NEB_COLS; c++) {
         float around = c / (float)NEB_COLS * (float)(Math.PI * 2);
         for (int r = 0; r <= NEB_ROWS; r++) {
            float el = (r / (float)NEB_ROWS - 0.5F) * (float)Math.PI;
            float x = Mth.cos(el) * Mth.cos(around);
            float y = Mth.sin(el);
            float z = Mth.cos(el) * Mth.sin(around);
            px[c][r] = x * R;
            py[c][r] = y * R;
            pz[c][r] = z * R;
            float density = AtmosphereMath.smoothstep((AtmosphereMath.fbm(x * 2.2F, y * 2.2F, z * 2.2F) - 0.45F) / 0.35F);
            float hue = AtmosphereMath.fbm(x * 1.3F + 11.0F, y * 1.3F, z * 1.3F);
            int rgb = ARGB.srgbLerp(hue * 0.5F, tint, 0xD8E2FF) & 0xFFFFFF;
            col[c][r] = Math.round(density * 0.42F * 255.0F) << 24 | rgb;
         }
      }
      for (int c = 0; c < NEB_COLS; c++) {
         for (int r = 0; r < NEB_ROWS; r++) {
            SkyGfx.vertex(builder, px[c][r], py[c][r], pz[c][r], col[c][r]);
            SkyGfx.vertex(builder, px[c + 1][r], py[c + 1][r], pz[c + 1][r], col[c + 1][r]);
            SkyGfx.vertex(builder, px[c + 1][r + 1], py[c + 1][r + 1], pz[c + 1][r + 1], col[c + 1][r + 1]);
            SkyGfx.vertex(builder, px[c][r + 1], py[c][r + 1], pz[c][r + 1], col[c][r + 1]);
         }
      }
      this.nebulaMesh.upload(builder);
   }

   void renderMeteors(PoseStack pose, float night, float rainBrightness) {
      long now = System.nanoTime();
      if (now >= this.meteorEnd) {
         if (this.nextMeteor == 0L) {
            this.nextMeteor = now + seconds(4.0F + 10.0F * (float)Math.random());
         }
         if (now < this.nextMeteor || night < 0.55F || rainBrightness < 0.8F) {
            return;
         }
         float el = (30.0F + 40.0F * (float)Math.random()) * (float)(Math.PI / 180.0);
         float az = (float)Math.random() * (float)(Math.PI * 2);
         this.mx = Mth.cos(el) * Mth.cos(az);
         this.my = Mth.sin(el);
         this.mz = Mth.cos(el) * Mth.sin(az);
         float dx = -Mth.sin(az);
         float dz = Mth.cos(az);
         float dy = -0.6F - 0.4F * (float)Math.random();
         float dot = dx * this.mx + dy * this.my + dz * this.mz;
         this.tx = dx - dot * this.mx;
         this.ty = dy - dot * this.my;
         this.tz = dz - dot * this.mz;
         float len = Mth.sqrt(this.tx * this.tx + this.ty * this.ty + this.tz * this.tz);
         this.tx /= len;
         this.ty /= len;
         this.tz /= len;
         this.meteorStart = now;
         this.meteorEnd = now + seconds(0.7F + 0.5F * (float)Math.random());
         this.nextMeteor = this.meteorEnd + seconds(6.0F + 16.0F * (float)Math.random());
      }
      float life = (float)(now - this.meteorStart) / (float)(this.meteorEnd - this.meteorStart);
      float fade = Mth.sin((float)Math.PI * Mth.clamp(life, 0.0F, 1.0F)) * night * rainBrightness;
      BufferBuilder builder = this.meteor.begin();
      float travel = life * 0.55F;
      float tail = 0.16F;
      float[] prev = null;
      for (int i = 0; i <= 6; i++) {
         float along = travel - tail * i / 6.0F;
         float[] p = new float[]{(this.mx + this.tx * along) * R, (this.my + this.ty * along) * R, (this.mz + this.tz * along) * R};
         if (prev != null) {
            float a0 = fade * (1.0F - (i - 1.0F) / 6.0F);
            float a1 = fade * (1.0F - i / 6.0F);
            streak(builder, prev, p, a0, a1, this.starTint);
         }
         prev = p;
      }
      this.meteor.upload(builder);
      this.meteor.draw(pose, 1.0F);
   }

   private static void streak(BufferBuilder builder, float[] a, float[] b, float alphaA, float alphaB, int tint) {
      float lx = b[0] - a[0];
      float ly = b[1] - a[1];
      float lz = b[2] - a[2];
      float wx = a[1] * lz - a[2] * ly;
      float wy = a[2] * lx - a[0] * lz;
      float wz = a[0] * ly - a[1] * lx;
      float wl = Mth.sqrt(wx * wx + wy * wy + wz * wz);
      if (wl < 1.0E-5F) {
         return;
      }
      float half = 0.22F / wl;
      wx *= half;
      wy *= half;
      wz *= half;
      int ca = Math.round(Mth.clamp(alphaA, 0.0F, 1.0F) * 255.0F) << 24 | tint & 0xFFFFFF;
      int cb = Math.round(Mth.clamp(alphaB, 0.0F, 1.0F) * 255.0F) << 24 | tint & 0xFFFFFF;
      SkyGfx.vertex(builder, a[0] - wx, a[1] - wy, a[2] - wz, ca);
      SkyGfx.vertex(builder, a[0] + wx, a[1] + wy, a[2] + wz, ca);
      SkyGfx.vertex(builder, b[0] + wx, b[1] + wy, b[2] + wz, cb);
      SkyGfx.vertex(builder, b[0] - wx, b[1] - wy, b[2] - wz, cb);
   }

   void renderAurora(PoseStack pose, float intensity, float time, int low, int high) {
      if (intensity <= 0.01F) {
         return;
      }
      long now = System.nanoTime();
      if (now - this.lastAuroraAt < 45000000L && this.auroraMesh.isBuilt()) {
         this.auroraMesh.draw(pose, intensity);
         return;
      }
      this.lastAuroraAt = now;
      BufferBuilder builder = this.auroraMesh.begin();
      for (int i = 0; i < CURTAINS.length; i++) {
         this.curtain(builder, CURTAINS[i], i, time, low, high);
      }
      this.auroraMesh.upload(builder);
      this.auroraMesh.draw(pose, intensity);
   }

   private void curtain(BufferBuilder builder, float[] shape, int seed, float time, int low, int high) {
      float[][] pts = new float[(AURORA_SEG + 1) * (AURORA_ROWS + 1)][3];
      int[][] cols = new int[(AURORA_SEG + 1) * (AURORA_ROWS + 1)][1];
      for (int c = 0; c <= AURORA_SEG; c++) {
         float t = c / (float)AURORA_SEG;
         float az = shape[0] + (t - 0.5F) * shape[2] + 3.0F * AtmosphereMath.wave(t * 2.1F + time * 0.05F + seed);
         float base = shape[1] + 5.0F * Mth.sin((float)Math.PI * t) + 3.0F * AtmosphereMath.wave(t * 3.7F - time * 0.07F + seed * 2.0F);
         float ends = AtmosphereMath.smoothstep(t / 0.25F) * AtmosphereMath.smoothstep((1.0F - t) / 0.25F);
         float glow = ends * (0.55F + 0.45F * AtmosphereMath.wave01(t * 5.3F + time * 0.11F + seed * 1.3F));
         float rays = 0.72F + 0.28F * AtmosphereMath.wave01(t * 23.0F + time * 0.35F + seed);
         float top = shape[3] * (0.8F + 0.35F * AtmosphereMath.wave01(t * 4.1F + time * 0.06F + seed * 3.0F));
         float cosAz = Mth.cos(az * (float)(Math.PI / 180.0));
         float sinAz = Mth.sin(az * (float)(Math.PI / 180.0));
         for (int r = 0; r <= AURORA_ROWS; r++) {
            float v = r / (float)AURORA_ROWS;
            float el = (base + v * top) * (float)(Math.PI / 180.0);
            float cosEl = Mth.cos(el);
            int i = c * (AURORA_ROWS + 1) + r;
            pts[i][0] = R * cosEl * sinAz;
            pts[i][1] = R * Mth.sin(el);
            pts[i][2] = -R * cosEl * cosAz;
            float profile = v < 0.12F ? AtmosphereMath.smoothstep(v / 0.12F) : (float)Math.pow(1.0F - (v - 0.12F) / 0.88F, 1.5);
            float alpha = Mth.clamp(glow * rays * profile * 0.75F, 0.0F, 1.0F);
            int rgb = ARGB.srgbLerp((float)Math.pow(v, 0.7), low, high) & 0xFFFFFF;
            cols[i][0] = Math.round(alpha * 255.0F) << 24 | rgb;
         }
      }
      for (int c = 0; c < AURORA_SEG; c++) {
         for (int r = 0; r < AURORA_ROWS; r++) {
            int a = c * (AURORA_ROWS + 1) + r;
            int b = (c + 1) * (AURORA_ROWS + 1) + r;
            SkyGfx.vertex(builder, pts[a][0], pts[a][1], pts[a][2], cols[a][0]);
            SkyGfx.vertex(builder, pts[b][0], pts[b][1], pts[b][2], cols[b][0]);
            SkyGfx.vertex(builder, pts[b + 1][0], pts[b + 1][1], pts[b + 1][2], cols[b + 1][0]);
            SkyGfx.vertex(builder, pts[a + 1][0], pts[a + 1][1], pts[a + 1][2], cols[a + 1][0]);
         }
      }
   }

   void renderScenery(PoseStack pose, long now, float visibility, int tint, boolean satellites, boolean ufos, int density) {
      if (visibility < 0.01F || (!satellites && !ufos)) {
         return;
      }
      float time = (now % 3_600_000_000_000L) / 1.0E9F;
      BufferBuilder b = this.objects.begin();
      if (satellites) {
         for (int i = 0; i < density; i++) {
            float a = time * 0.012F + i * 2.1F;
            float el = 0.45F + (float)Math.sin(a * 0.7F) * 0.25F;
            Vector3f centre = new Vector3f((float)Math.cos(a) * (float)Math.cos(el), (float)Math.sin(el), (float)Math.sin(a) * (float)Math.cos(el)).mul(95);
            quad(b, centre, -0.16F, -0.22F, 0.16F, 0.22F, 0xFFCFDCE7);
            quad(b, centre, -0.85F, -0.28F, -0.25F, 0.28F, 0xFF6D5CC8);
            quad(b, centre, 0.25F, -0.28F, 0.85F, 0.28F, 0xFF6D5CC8);
         }
      }
      if (ufos) {
         for (int i = 0; i < density; i++) {
            float cycle = (time + i * 17) % 90;
            if (cycle > 15) {
               continue;
            }
            float phase = cycle / 90;
            float a = phase * 2.7F + i * 1.7F;
            float el = 0.7F + (float)Math.sin(phase * 12) * 0.15F;
            Vector3f centre = new Vector3f((float)Math.cos(a) * (float)Math.cos(el), (float)Math.sin(el), (float)Math.sin(a) * (float)Math.cos(el)).mul(94);
            int metal = 0xFF000000 | ARGB.srgbLerp(0.3F, tint, 0xC8B6E8);
            quad(b, centre, -1.8F, -0.18F, 1.8F, 0.18F, metal);
            quad(b, centre, -1.1F, 0.18F, 1.1F, 0.5F, 0xFF8F7BC8);
            quad(b, centre, -0.6F, 0.5F, 0.6F, 0.85F, 0xFFB79CFF);
         }
      }
      this.objects.upload(b);
      this.objects.draw(pose, visibility);
   }

   private static void quad(BufferBuilder b, Vector3f c, float x0, float y0, float x1, float y1, int color) {
      Vector3f right = new Vector3f(-c.z, 0, c.x).normalize();
      Vector3f up = new Vector3f(c).normalize().cross(right).normalize();
      point(b, c, right, up, x0, y0, color);
      point(b, c, right, up, x1, y0, color);
      point(b, c, right, up, x1, y1, color);
      point(b, c, right, up, x0, y1, color);
   }

   private static void point(BufferBuilder b, Vector3f c, Vector3f right, Vector3f up, float x, float y, int color) {
      SkyGfx.vertex(b, c.x + right.x * x + up.x * y, c.y + right.y * x + up.y * y, c.z + right.z * x + up.z * y, color);
   }

   void renderSun(PoseStack pose, float visibility, int tint, float glow) {
      if (visibility <= 0.002F) {
         return;
      }
      if (!this.sun.isBuilt() || this.sunTint != tint) {
         this.sunTint = tint;
         BufferBuilder b = this.sun.begin();
         int white = 0xFFFFFCF2;
         int edge = 0xFF000000 | ARGB.srgbLerp(0.55F, tint, 0xFFF6CE);
         ring(b, 0.0F, 8.0F, white, white);
         ring(b, 8.0F, 12.0F, white, edge);
         this.sun.upload(b);
         b = this.corona.begin();
         for (int i = 0; i < 4; i++) {
            float inner = 12.0F + i * 3.0F;
            int a = Math.round(90.0F * (1.0F - i / 4.0F) * (1.0F - i / 4.0F));
            int next = Math.round(90.0F * (1.0F - (i + 1) / 4.0F) * (1.0F - (i + 1) / 4.0F));
            ring(b, inner, inner + 3.0F, a << 24 | tint & 0xFFFFFF, next << 24 | tint & 0xFFFFFF);
         }
         this.corona.upload(b);
      }
      this.corona.draw(pose, visibility * glow);
      this.sun.draw(pose, visibility);
   }

   private static void ring(BufferBuilder b, float inner, float outer, int innerColour, int outerColour) {
      int seg = 24;
      for (int i = 0; i < seg; i++) {
         double a = i * Math.PI * 2 / seg;
         double next = (i + 1) * Math.PI * 2 / seg;
         radial(b, inner, a, innerColour);
         radial(b, inner, next, innerColour);
         radial(b, outer, next, outerColour);
         radial(b, outer, a, outerColour);
      }
   }

   private static void radial(BufferBuilder b, float radius, double angle, int color) {
      SkyGfx.vertex(b, (float)Math.cos(angle) * radius, R, (float)Math.sin(angle) * radius, color);
   }

   void renderMoon(PoseStack pose, float visibility, int tint, float glow) {
      if (!this.moon.isBuilt() || this.moonTint != tint) {
         this.moonTint = tint;
         buildMoon(tint);
      }
      pose.pushPose();
      pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(90));
      pose.scale(0.65F, 1.0F, 0.65F);
      this.moonGlow.draw(pose, visibility * glow);
      this.moon.draw(pose, visibility);
      pose.popPose();
   }

   private void buildMoon(int tint) {
      BufferBuilder b = this.moon.begin();
      ghost(b, 1.0F, 0xFFF0FCFF);
      for (int row = 0; row < 12; row++) {
         float z = -6.0F + row * 0.65F;
         float w = 2.5F * (float)Math.sqrt(Math.max(0.0F, 1.0F - Math.pow((z + 2.0F) / 4.0F, 2.0F)));
         flat(b, -6.0F - w, z, -6.0F + w, z + 0.65F, 0xFF1A1230);
         flat(b, 6.0F - w, z, 6.0F + w, z + 0.65F, 0xFF1A1230);
      }
      flat(b, -1.5F, 5.0F, 1.5F, 8.0F, 0xFF1A1230);
      this.moon.upload(b);
      b = this.moonGlow.begin();
      for (int layer = 3; layer >= 1; layer--) {
         ghost(b, 1.0F + layer * 0.07F, ((4 - layer) * 6 << 24) | tint & 0xFFFFFF);
      }
      this.moonGlow.upload(b);
   }

   private static void ghost(BufferBuilder b, float scale, int color) {
      for (int row = 0; row < 30; row++) {
         float z = -18.0F + row * 1.0F;
         float w = z < 0.0F ? (float)Math.sqrt(Math.max(0.0F, 18.0F * 18.0F - z * z)) : 18.0F;
         flat(b, -w * scale, z * scale, w * scale, (z + 1.0F) * scale, color);
      }
      for (int row = 0; row < 8; row++) {
         float z = 12.0F + row * 1.0F;
         float w = 6.0F * (float)Math.sqrt(Math.max(0.0F, 1.0F - Math.pow((z - 12.0F) / 8.4F, 2.0F)));
         for (int foot = -1; foot <= 1; foot++) {
            flat(b, (foot * 12.0F - w) * scale, z * scale, (foot * 12.0F + w) * scale, (z + 1.0F) * scale, color);
         }
      }
   }

   private static void flat(BufferBuilder b, float x0, float z0, float x1, float z1, int color) {
      SkyGfx.vertex(b, x0, R, z0, color);
      SkyGfx.vertex(b, x1, R, z0, color);
      SkyGfx.vertex(b, x1, R, z1, color);
      SkyGfx.vertex(b, x0, R, z1, color);
   }

   private static void bandAxes(Vector3f a, Vector3f b) {
      new Vector3f(0.0F, 1.0F, 0.0F).cross(BAND_NORMAL, a).normalize();
      new Vector3f(BAND_NORMAL).cross(a, b).normalize();
   }

   private static long seconds(float s) {
      return (long)(s * 1.0E9F);
   }

   static int scale(int rgb, float k) {
      int r = Mth.clamp(Math.round((rgb >> 16 & 0xFF) * k), 0, 255);
      int g = Mth.clamp(Math.round((rgb >> 8 & 0xFF) * k), 0, 255);
      int b = Mth.clamp(Math.round((rgb & 0xFF) * k), 0, 255);
      return rgb & 0xFF000000 | r << 16 | g << 8 | b;
   }

   static int luma(int rgb) {
      int l = Math.round(0.2126F * (rgb >> 16 & 0xFF) + 0.7152F * (rgb >> 8 & 0xFF) + 0.0722F * (rgb & 0xFF));
      return rgb & 0xFF000000 | l << 16 | l << 8 | l;
   }

   void close() {
      this.dome.close();
      this.endDome.close();
      this.haloWarm.close();
      this.haloCool.close();
      this.meteor.close();
      this.starMesh.close();
      this.bandMesh.close();
      this.nebulaMesh.close();
      this.auroraMesh.close();
      this.objects.close();
      this.moon.close();
      this.moonGlow.close();
      this.sun.close();
      this.corona.close();
      this.ready = false;
      this.domeBuilt = false;
      this.starsBuilt = false;
      this.bandTint = 0;
      this.nebulaTint = 0;
      this.sunTint = 0;
      this.moonTint = 0;
   }
}

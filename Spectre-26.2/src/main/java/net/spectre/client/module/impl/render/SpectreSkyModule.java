package net.spectre.client.module.impl.render;

import com.example.client.mixin.AccessorAtmosphereClientLevel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.spectre.client.config.ClientTheme;
import net.spectre.client.config.ThemeStore;
import net.spectre.client.module.ClientModule;
import net.spectre.client.module.ModuleCategory;
import net.spectre.client.module.ModuleRegistry;
import net.spectre.client.module.setting.BooleanSetting;
import net.spectre.client.module.setting.ColorSetting;
import net.spectre.client.module.setting.ModeSetting;
import net.spectre.client.module.setting.NumberSetting;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import org.joml.Vector3fc;
import org.joml.Vector4f;

/**
 * Spectre Sky, rewritten. Lightweight cached sky rendering with separate day and night palettes.
 * Supports light themes and a forced light mode so the sky can stay bright.
 */
@Environment(EnvType.CLIENT)
public final class SpectreSkyModule extends ClientModule {
   private static final String FOLLOW = "Follow Theme";
   private static final String CUSTOM = "Custom";
   private static final String MODE_AUTO = "Auto";
   private static final String MODE_LIGHT = "Always Light";
   private static final String MODE_NIGHT = "Always Night";
   private final ModeSetting theme = this.addSetting("theme", new ModeSetting("Sky theme", FOLLOW, SkyTheme.names()));
   private final ModeSetting mode = this.addSetting("sky-mode", new ModeSetting("Sky mode", MODE_AUTO, MODE_AUTO, MODE_LIGHT, MODE_NIGHT));
   private final NumberSetting lightBrightness = this.addSetting("light-brightness", new NumberSetting("Light brightness", 1.0F, 0.5F, 1.5F).step(0.05F));
   private final ModeSetting skyStyle = this.addSetting("sky-style", new ModeSetting("Sky style", "Nebula", "Nebula", "Aurora", "Both"));
   private final BooleanSetting satellites = this.addSetting("satellites", new BooleanSetting("Satellites", true));
   private final BooleanSetting ufos = this.addSetting("ufos", new BooleanSetting("UFO sightings", true));
   private final NumberSetting spaceDensity = this.addSetting("space-density", new NumberSetting("Sky object density", 1, 1, 4).step(1));
   private final BooleanSetting ghostMoon = this.addSetting("ghost-moon", new BooleanSetting("Ghost moon", true));
   private final BooleanSetting spectralSun = this.addSetting("spectral-sun", new BooleanSetting("Spectral sun", true));
   private final NumberSetting sunGlow = this.addSetting("sun-glow", new NumberSetting("Sun corona", 0.8F, 0.0F, 1.0F).step(0.05F));
   private final NumberSetting ghostMoonGlow = this.addSetting("ghost-moon-glow", new NumberSetting("Ghost moon glow", 0.6F, 0.0F, 1.0F).step(0.05F));
   private final ColorSetting nightColor = this.addSetting("night-color", new ColorSetting("Night Sky Color", 0xFF140B26));
   private final ColorSetting sunsetColor = this.addSetting("sunset-color", new ColorSetting("Sunset Color", 0xFFC084FC));
   private final ColorSetting dayColor = this.addSetting("day-color", new ColorSetting("Day Sky Color", 0xFF9B7BFF));
   private final ColorSetting auroraColor = this.addSetting("aurora-color", new ColorSetting("Aurora Color", 0xFF8B5CF6));
   private final ColorSetting auroraTopColor = this.addSetting("aurora-top-color", new ColorSetting("Aurora Top Color", 0xFFC084FC));
   private final BooleanSetting gradientSky = this.addSetting("gradient-sky", new BooleanSetting("Gradient sky", true));
   private final BooleanSetting keepInRain = this.addSetting("keep-in-rain", new BooleanSetting("Keep in rain", true));
   private final BooleanSetting celestialGlow = this.addSetting("sun-moon-glow", new BooleanSetting("Sun & moon glow", true));
   private final BooleanSetting stars = this.addSetting("stars", new BooleanSetting("Stars", true));
   private final NumberSetting starBrightness = this.addSetting("star-brightness", new NumberSetting("Star brightness", 1.3F, 0.5F, 2.0F).step(0.1F));
   private final BooleanSetting milkyWay = this.addSetting("milky-way", new BooleanSetting("Milky Way", true));
   private final NumberSetting milkyWayBrightness = this.addSetting("milky-way-brightness", new NumberSetting("Milky Way brightness", 1.0F, 0.2F, 2.0F).step(0.1F));
   private final BooleanSetting shootingStars = this.addSetting("shooting-stars", new BooleanSetting("Shooting stars", true));
   private final ModeSetting aurora = this.addSetting("aurora", new ModeSetting("Aurora", "Always", "Always", "Cold Biomes", "Off"));
   private final NumberSetting auroraBrightness = this.addSetting("aurora-brightness", new NumberSetting("Aurora brightness", 1.0F, 0.2F, 2.0F).step(0.1F));
   private final NumberSetting auroraSpeed = this.addSetting("aurora-speed", new NumberSetting("Aurora speed", 1.0F, 0.2F, 3.0F).step(0.1F));
   private final BooleanSetting cloudColors = this.addSetting("cloud-colors", new BooleanSetting("Cloud colors", true));
   private final BooleanSetting endSky = this.addSetting("end-sky", new BooleanSetting("End sky", true));
   private final BooleanSetting netherColors = this.addSetting("nether-colors", new BooleanSetting("Nether colors", true));
   private final SkyEngine sky = new SkyEngine();
   private final PoseStack world = new PoseStack();
   private float night;
   private float rainBrightness = 1.0F;
   private float auroraHere;
   private long lastFrame;
   private boolean moonScaled;
   private Look look = Look.follow(ClientTheme.CRIMSON_NEBULA);

   public SpectreSkyModule() {
      super("atmosphere", "Spectre Sky", "Rewritten lightweight sky with new light and dark themes, auroras, stars, a ghost moon and shooting stars.", ModuleCategory.VISUALS);
      this.ghostMoonGlow.visibleWhen(this.ghostMoon::get);
      this.sunGlow.visibleWhen(this.spectralSun::get);
      this.spaceDensity.visibleWhen(() -> this.satellites.get() || this.ufos.get());
      this.nightColor.visibleWhen(() -> this.theme.is(CUSTOM));
      this.dayColor.visibleWhen(() -> this.theme.is(CUSTOM));
      this.sunsetColor.visibleWhen(() -> this.theme.is(CUSTOM));
      this.auroraColor.visibleWhen(() -> this.theme.is(CUSTOM));
      this.auroraTopColor.visibleWhen(() -> this.theme.is(CUSTOM));
      this.starBrightness.visibleWhen(this.stars::get);
      this.milkyWayBrightness.visibleWhen(this.milkyWay::get);
      this.auroraBrightness.visibleWhen(() -> !this.aurora.is("Off") && !this.skyStyle.is("Nebula"));
      this.auroraSpeed.visibleWhen(() -> !this.aurora.is("Off") && !this.skyStyle.is("Nebula"));
      this.lightBrightness.visibleWhen(() -> !this.mode.is(MODE_NIGHT));
   }

   public static SpectreSkyModule get() {
      SpectreSkyModule module = ModuleRegistry.get(SpectreSkyModule.class);
      return module != null && module.isEnabled() ? module : null;
   }

   @Override
   protected void onDisable() {
      this.sky.close();
   }

   public void extract(ClientLevel level, float partialTick, SkyRenderState state) {
      String skyMode = this.mode.get();
      if (this.gradientSky.get()) {
         state.shouldRenderDarkDisc = false;
      }
      if (skyMode.equals(MODE_NIGHT)) {
         state.sunAngle = (float)Math.PI;
         state.moonAngle = 0.0F;
         state.starBrightness = 0.5F;
      } else if (skyMode.equals(MODE_LIGHT)) {
         state.starBrightness = 0.0F;
      }
      float sunY = (float)Math.cos(state.sunAngle);
      float day;
      if (skyMode.equals(MODE_LIGHT)) {
         day = 1.0F;
      } else if (skyMode.equals(MODE_NIGHT)) {
         day = 0.0F;
      } else {
         day = AtmosphereMath.smoothstep((sunY + 0.12F) / 0.30F);
      }
      float clearNight = clearNight(state.sunAngle);
      float stateNight = Mth.clamp(state.starBrightness * 2.0F, 0.0F, 1.0F);
      float rain = 1.0F - state.rainBrightness;
      float thunder = level.getThunderLevel(partialTick);
      if (this.keepInRain.get()) {
         this.night = skyMode.equals(MODE_LIGHT) ? 0.0F : Math.max(stateNight, clearNight * rain);
         state.starBrightness = Math.max(state.starBrightness, this.night * 0.5F);
         state.rainBrightness = 1.0F;
         rain = 0.0F;
         thunder = 0.0F;
      }
      this.rainBrightness = 1.0F - rain;
      Look current = this.currentLook();
      this.look = current;
      if (current.light || skyMode.equals(MODE_LIGHT)) {
         day = Math.max(day, 0.78F);
      }
      float boost = Mth.clamp(this.lightBrightness.get(), 0.5F, 1.5F);
      float light = Mth.clamp(day * boost, 0.0F, 1.0F);
      int zenith = ARGB.srgbLerp(light, current.nightZenith, current.dayZenith);
      int horizon = ARGB.srgbLerp(light, current.nightHorizon, current.dayHorizon);
      if (current.light || skyMode.equals(MODE_LIGHT)) {
         float lift = (skyMode.equals(MODE_LIGHT) ? 0.10F : 0.05F) * boost;
         zenith = brighten(zenith, lift);
         horizon = brighten(horizon, lift * 1.3F);
      }
      float golden = 1.0F - Math.min(1.0F, Math.abs(sunY - 0.06F) / 0.24F);
      float glowStrength = (current.light ? 0.35F : 0.8F) * golden * (0.35F + 0.65F * day);
      int glowColour = current.sunset;
      if (skyMode.equals(MODE_LIGHT)) {
         glowStrength = Math.max(glowStrength, 0.28F);
         glowColour = ARGB.srgbLerp(0.5F, current.dayHorizon, current.sunset);
      }
      this.night = Mth.clamp((float)Math.pow(Mth.clamp(1.0F - day, 0.0F, 1.0F), 1.3F), 0.0F, 1.0F);
      if (skyMode.equals(MODE_LIGHT)) {
         this.night = 0.0F;
      } else if (current.light) {
         this.night *= 0.35F;
      }
      this.night = Math.min(1.0F, this.night * this.starBrightness.get());
      int flash = ((AccessorAtmosphereClientLevel)level).spectre$atmosphereSkyFlash();
      float flashAmount = flash > 0 ? Math.min(1.0F, (flash - partialTick) / 2.0F) : 0.0F;
      this.sky.update(state.sunAngle, state.moonAngle, rain, thunder, flashAmount,
         zenith, horizon, glowColour, glowStrength, glowColour,
         current.starTint, light, current.starDensity);
   }

   private static float clearNight(float sunAngle) {
      float dark = Mth.clamp(0.75F - 2.0F * Mth.cos(sunAngle), 0.0F, 1.0F);
      return dark * dark;
   }

   private static int brighten(int rgb, float amount) {
      return ARGB.srgbLerp(Mth.clamp(amount, 0.0F, 1.0F), rgb, 0xFFFFFF) & 0xFFFFFF;
   }

   public boolean skyDisc() {
      if (this.gradientSky.get() && this.sky.ready()) {
         this.sky.renderDome(this.world);
         return true;
      }
      return false;
   }

   public boolean replacesSunrise() {
      return this.gradientSky.get() && this.sky.ready();
   }

   public boolean stars(PoseStack pose) {
      float clear = this.night * this.rainBrightness;
      Look current = this.look;
      if (!this.skyStyle.is("Aurora")) {
         this.sky.renderNebulae(pose, clear * 0.5F, current.nebulaTint);
      }
      if (this.milkyWay.get()) {
         this.sky.renderBand(pose, clear * this.milkyWayBrightness.get(), current.milkyTint);
      }
      if (!this.stars.get()) {
         return false;
      }
      this.sky.renderStars(pose, clear, current.starTint);
      return true;
   }

   public void beforeMoon(PoseStack pose) {
      this.moonScaled = this.celestialGlow.get() && !this.mode.is(MODE_LIGHT);
      if (this.moonScaled) {
         pose.pushPose();
         pose.scale(1.4F, 1.0F, 1.4F);
      }
   }

   public void afterMoon(PoseStack pose) {
      if (this.moonScaled) {
         pose.popPose();
      }
      this.moonScaled = false;
   }

   public void afterCelestials() {
      long now = System.nanoTime();
      float dt = this.lastFrame == 0L ? 0.0F : Math.min((float)(now - this.lastFrame) / 1.0E9F, 0.1F);
      this.lastFrame = now;
      if (!this.sky.ready()) {
         return;
      }
      Look current = this.look;
      float clear = this.night * this.rainBrightness;
      this.sky.renderScenery(this.world, now, clear, current.auroraLow, this.satellites.get(), this.ufos.get(), Math.round(this.spaceDensity.get()));
      if (this.celestialGlow.get()) {
         this.sky.renderHalos(this.world, this.rainBrightness, this.night);
      }
      if (this.shootingStars.get() && !this.mode.is(MODE_LIGHT)) {
         this.sky.renderMeteors(this.world, this.night, this.rainBrightness);
      }
      this.auroraHere += (this.auroraTarget() - this.auroraHere) * Math.min(1.0F, dt * 0.5F);
      if (this.auroraHere > 0.01F && this.night > 0.01F) {
         float time = (float)(now % 3_600_000_000_000L) / 1.0E9F * this.auroraSpeed.get();
         float intensity = this.auroraHere * this.night * (0.35F + 0.65F * this.rainBrightness) * this.auroraBrightness.get() * current.auroraStrength;
         this.sky.renderAurora(this.world, intensity, time, current.auroraLow, current.auroraHigh);
      }
   }

   private float auroraTarget() {
      if (this.skyStyle.is("Nebula") || this.mode.is(MODE_LIGHT) || this.aurora.is("Off")) {
         return 0.0F;
      }
      if (this.aurora.is("Always")) {
         return 1.0F;
      }
      Minecraft mc = Minecraft.getInstance();
      if (mc.level == null) {
         return 0.0F;
      }
      BlockPos at = BlockPos.containing(mc.gameRenderer.mainCamera().position());
      return mc.level.getBiome(at).value().coldEnoughToSnow(at, mc.level.getSeaLevel()) ? 1.0F : 0.0F;
   }

   public void fog(Camera camera, ClientLevel level, Vector4f color) {
      if (level.dimension() == Level.OVERWORLD) {
         if (!this.gradientSky.get() || !this.sky.ready()) {
            return;
         }
         Vector3fc lookDir = camera.forwardVector();
         int rgb = this.sky.horizonToward(lookDir.x(), lookDir.z());
         color.x = (rgb >> 16 & 0xFF) / 255.0F;
         color.y = (rgb >> 8 & 0xFF) / 255.0F;
         color.z = (rgb & 0xFF) / 255.0F;
      } else if (level.dimension() == Level.NETHER && this.netherColors.get()) {
         float luma = 0.2126F * color.x + 0.7152F * color.y + 0.0722F * color.z;
         color.x = Mth.clamp((luma + (color.x - luma) * 1.45F) * 1.12F, 0.0F, 1.0F);
         color.y = Mth.clamp((luma + (color.y - luma) * 1.45F) * 1.12F, 0.0F, 1.0F);
         color.z = Mth.clamp((luma + (color.z - luma) * 1.45F) * 1.12F, 0.0F, 1.0F);
      }
   }

   public int clouds(int argb) {
      Minecraft mc = Minecraft.getInstance();
      if (this.cloudColors.get() && this.sky.ready() && mc.level != null && mc.level.dimension() == Level.OVERWORLD) {
         Look current = this.look;
         float golden = this.sky.golden();
         float dark = this.sky.nightness();
         int target = ARGB.srgbLerp(golden, ARGB.srgbLerp(dark, current.dayCloud, current.nightHorizon), this.sky.twilightGlow());
         float amount;
         if (this.mode.is(MODE_LIGHT)) {
            amount = Math.max(0.4F, golden * 0.65F);
         } else if (current.light) {
            amount = Math.max(0.25F, golden * 0.6F);
         } else {
            amount = Math.max(golden * 0.7F, dark * 0.5F);
         }
         return keepBrightness(argb, target, Mth.clamp(amount, 0.0F, 1.0F));
      }
      return argb;
   }

   public boolean endSky() {
      if (!this.endSky.get()) {
         return false;
      }
      long now = System.nanoTime();
      this.sky.renderEndDome(this.world);
      PoseStack turning = new PoseStack();
      turning.mulPose(Axis.YP.rotationDegrees((float)(now % 1_200_000_000_000L) / 1.0E9F * 0.3F));
      Look current = this.look;
      this.sky.renderNebulae(turning, 0.6F, current.nebulaTint);
      this.sky.renderStars(turning, 0.9F, current.starTint);
      return true;
   }

   private Look currentLook() {
      SkyTheme selected = SkyTheme.byName(this.theme.get());
      if (selected == SkyTheme.FOLLOW) {
         return Look.follow(ClientTheme.byName(ThemeStore.get().theme.get()));
      }
      if (selected == SkyTheme.CUSTOM) {
         int night = this.nightColor.rgb() & 0xFFFFFF;
         int day = this.dayColor.rgb() & 0xFFFFFF;
         int sunset = this.sunsetColor.rgb() & 0xFFFFFF;
         int auroraLow = this.auroraColor.rgb() & 0xFFFFFF;
         int auroraHigh = this.auroraTopColor.rgb() & 0xFFFFFF;
         return new Look(false, day, 0xE6D9FF, 0xF6F0FF, sunset, night, 0x3A2266, 0xC084FC,
            auroraLow, auroraHigh, 0xF5EEFF, auroraHigh, 0xE0C8FF, 1.0F, 0.85F);
      }
      return new Look(selected.light, selected.dayZenith, selected.dayHorizon, selected.dayCloud, selected.sunset,
         selected.nightZenith, selected.nightHorizon, selected.twilight,
         selected.auroraLow, selected.auroraHigh, selected.starTint, selected.nebulaTint, selected.milkyTint,
         selected.starDensity, selected.auroraStrength);
   }

   public boolean renderGhostMoon(PoseStack pose, float visibility) {
      if (!this.ghostMoon.get()) {
         return false;
      }
      this.sky.renderMoon(pose, visibility, this.look.auroraLow, this.ghostMoonGlow.get());
      return true;
   }

   public boolean renderSpectralSun(PoseStack pose, float visibility) {
      if (!this.spectralSun.get()) {
         return false;
      }
      this.sky.renderSun(pose, visibility, this.look.auroraLow, this.sunGlow.get());
      return true;
   }

   private static int keepBrightness(int argb, int target, float amount) {
      if (amount <= 0.0F) {
         return argb;
      }
      float r = (argb >> 16 & 0xFF) / 255.0F;
      float g = (argb >> 8 & 0xFF) / 255.0F;
      float b = (argb & 0xFF) / 255.0F;
      float tr = (target >> 16 & 0xFF) / 255.0F;
      float tg = (target >> 8 & 0xFF) / 255.0F;
      float tb = (target & 0xFF) / 255.0F;
      float scale = luminance(r, g, b) / Math.max(luminance(tr, tg, tb), 0.001F);
      r = Mth.lerp(amount, r, Math.min(1.0F, tr * scale));
      g = Mth.lerp(amount, g, Math.min(1.0F, tg * scale));
      b = Mth.lerp(amount, b, Math.min(1.0F, tb * scale));
      return argb & 0xFF000000 | channel(r) << 16 | channel(g) << 8 | channel(b);
   }

   private static float luminance(float r, float g, float b) {
      return 0.2126F * r + 0.7152F * g + 0.0722F * b;
   }

   private static int channel(float value) {
      return Mth.clamp(Math.round(value * 255.0F), 0, 255);
   }

   @Environment(EnvType.CLIENT)
   private record Look(boolean light, int dayZenith, int dayHorizon, int dayCloud, int sunset,
                       int nightZenith, int nightHorizon, int twilight,
                       int auroraLow, int auroraHigh, int starTint, int nebulaTint, int milkyTint,
                       float starDensity, float auroraStrength) {
      static Look follow(ClientTheme gui) {
         return new Look(gui.light,
            mix(gui.accent, 0xFFFFFF, 0.25F), mix(gui.accent2, gui.panel, 0.25F), mix(gui.text, 0xFFFFFF, 0.6F), gui.accent2,
            gui.panel, mix(gui.accent, gui.panel, 0.5F), gui.glow,
            gui.glow, gui.accent2, gui.text, gui.accent2, mix(gui.text, 0xFFFFFF, 0.3F),
            1.0F, 0.85F);
      }

      private static int mix(int a, int b, float t) {
         return ARGB.srgbLerp(t, a, b) & 0xFFFFFF;
      }
   }
}

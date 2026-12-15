package net.spectre.client.module.impl.raven;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.spectre.client.module.ClientModule;
import net.spectre.client.module.ModuleCategory;
import net.spectre.client.module.ModuleRegistry;
import net.spectre.client.module.impl.render.FullbrightModule;
import net.spectre.client.module.setting.BooleanSetting;
import net.spectre.client.module.setting.ColorSetting;
import net.spectre.client.module.setting.ModeSetting;
import net.spectre.client.module.setting.NumberSetting;

/** Render modules ported from Raven B++. */
@Environment(EnvType.CLIENT)
public final class RavenRenderModules {
   private RavenRenderModules() {
   }

   private static RavenModule m(String id, String name, String description) {
      return new RavenModule("raven-" + id, "Raven " + name, description, ModuleCategory.RAVEN_RENDER);
   }

   private static long now() {
      return System.currentTimeMillis();
   }

   public static java.util.List<ClientModule> create() {
      return java.util.List.of(
         antiShuffle(), bedEsp(), breadcrumbs(), chams(), chestEsp(), cursorTrail(), enhancedEsp(), entityEsp(),
         fullbright(), leafHat(), nametags(), noHurtCam(), playerEsp(), projectiles(), radar(), targetHud(), tracers()
      );
   }

   private static int tint(ColorSetting color, BooleanSetting rainbow, long offset) {
      return rainbow.get() ? RavenUtil.rainbow(offset) : color.argb();
   }

   private static RavenModule antiShuffle() {
      return m("anti-shuffle", "AntiShuffle", "Removes obfuscated text formatting.").whenEnabled(() -> {});
   }

   private static RavenModule bedEsp() {
      RavenModule m = m("bed-esp", "BedESP", "Highlights nearby beds.");
      ColorSetting color = m.color("color", "Color", 0xFFFF5555);
      BooleanSetting rainbow = m.bool("rainbow", "Rainbow", false);
      List<BlockPos> found = new ArrayList<>();
      long[] next = {0L};
      return m.onTick(ev -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer player = mc.player;
         if (player == null || mc.level == null || now() < next[0]) {
            return;
         }
         next[0] = now() + 500L;
         found.clear();
         BlockPos origin = player.blockPosition();
         for (int x = -16; x <= 16; x++) {
            for (int y = -8; y <= 8; y++) {
               for (int z = -16; z <= 16; z++) {
                  BlockPos pos = origin.offset(x, y, z);
                  if (mc.level.getBlockState(pos).is(BlockTags.BEDS)) {
                     found.add(pos.immutable());
                  }
               }
            }
         }
      }).onRender3D(ev -> {
         int argb = tint(color, rainbow, 0L);
         for (BlockPos pos : found) {
            Gizmos.cuboid(new AABB(pos), GizmoStyle.stroke(argb, 1.5F)).setAlwaysOnTop();
         }
      }).whenDisabled(found::clear);
   }

   private static RavenModule breadcrumbs() {
      RavenModule m = m("breadcrumbs", "Breadcrumbs", "Draws a trail behind you.");
      NumberSetting maxPoints = m.num("max-points", "Max points", 100.0F, 10.0F, 1000.0F, 10.0F);
      NumberSetting lineWidth = m.num("line-width", "Line Width", 2.0F, 0.5F, 8.0F, 0.5F);
      NumberSetting fadeTime = m.num("fade-time", "Fade time (s)", 3.0F, 0.5F, 30.0F, 0.5F);
      BooleanSetting fade = m.bool("fade", "Fade", true);
      ColorSetting color = m.color("color", "Color", 0xFFFF5555);
      List<Vec3> points = new ArrayList<>();
      List<Long> times = new ArrayList<>();
      return m.onTick(ev -> {
         LocalPlayer player = RavenUtil.mc().player;
         if (player == null) {
            return;
         }
         Vec3 pos = player.position();
         if (points.isEmpty() || points.get(points.size() - 1).distanceToSqr(pos) > 0.04) {
            points.add(pos);
            times.add(now());
            while (points.size() > maxPoints.getInt()) {
               points.remove(0);
               times.remove(0);
            }
         }
      }).onRender3D(ev -> {
         Vec3 previous = null;
         long life = (long)(fadeTime.get() * 1000.0F);
         for (int i = 0; i < points.size(); i++) {
            Vec3 point = points.get(i);
            if (previous != null) {
               float alpha = 1.0F;
               if (fade.get()) {
                  alpha = 1.0F - Math.min(1.0F, (float)(now() - times.get(i)) / life);
               }
               if (alpha > 0.02F) {
                  Gizmos.line(previous, point, RavenUtil.withAlpha(color.rgb(), (int)(alpha * 255.0F)), lineWidth.get()).setAlwaysOnTop();
               }
            }
            previous = point;
         }
      }).whenDisabled(() -> {
         points.clear();
         times.clear();
      });
   }

   private static RavenModule chams() {
      return m("chams", "Chams", "Highlights player models through walls.").whenEnabled(() -> {});
   }

   private static RavenModule chestEsp() {
      RavenModule m = m("chest-esp", "ChestESP", "Highlights nearby chests.");
      NumberSetting red = m.num("red", "Red", 255.0F, 0.0F, 255.0F);
      NumberSetting green = m.num("green", "Green", 170.0F, 0.0F, 255.0F);
      NumberSetting blue = m.num("blue", "Blue", 0.0F, 0.0F, 255.0F);
      BooleanSetting rainbow = m.bool("rainbow", "Rainbow", false);
      List<BlockPos> found = new ArrayList<>();
      long[] next = {0L};
      return m.onTick(ev -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer player = mc.player;
         if (player == null || mc.level == null || now() < next[0]) {
            return;
         }
         next[0] = now() + 500L;
         found.clear();
         BlockPos origin = player.blockPosition();
         for (int x = -16; x <= 16; x++) {
            for (int y = -8; y <= 8; y++) {
               for (int z = -16; z <= 16; z++) {
                  BlockPos pos = origin.offset(x, y, z);
                  BlockState state = mc.level.getBlockState(pos);
                  if (state.is(Blocks.CHEST) || state.is(Blocks.TRAPPED_CHEST) || state.is(Blocks.ENDER_CHEST) || state.is(Blocks.BARREL) || state.is(Blocks.SHULKER_BOX)) {
                     found.add(pos.immutable());
                  }
               }
            }
         }
      }).onRender3D(ev -> {
         int argb = rainbow.get() ? RavenUtil.rainbow(0L) : 0xFF000000 | ((int)red.get() << 16) | ((int)green.get() << 8) | (int)blue.get();
         for (BlockPos pos : found) {
            Gizmos.cuboid(new AABB(pos), GizmoStyle.stroke(argb, 1.5F)).setAlwaysOnTop();
         }
      }).whenDisabled(found::clear);
   }

   private static RavenModule cursorTrail() {
      RavenModule m = m("cursor-trail", "Cursor trail", "Draws a trail behind the cursor.");
      NumberSetting length = m.num("length", "length (ms)", 200.0F, 20.0F, 2000.0F, 20.0F);
      List<int[]> points = new ArrayList<>();
      List<Long> times = new ArrayList<>();
      return m.onRender2D(ev -> {
         Minecraft mc = RavenUtil.mc();
         try {
            int x = (int)(mc.mouseHandler.xpos() * ev.graphics.guiWidth() / Math.max(1, mc.getWindow().getWidth()));
            int y = (int)(mc.mouseHandler.ypos() * ev.graphics.guiHeight() / Math.max(1, mc.getWindow().getHeight()));
            points.add(new int[]{x, y});
            times.add(now());
            long life = (long)length.get();
            while (!times.isEmpty() && now() - times.get(0) > life) {
               times.remove(0);
               points.remove(0);
            }
            for (int i = 1; i < points.size(); i++) {
               int[] a = points.get(i - 1);
               int[] b = points.get(i);
               ev.graphics.fill(Math.min(a[0], b[0]), Math.min(a[1], b[1]), Math.max(a[0], b[0]) + 1, Math.max(a[1], b[1]) + 1, 0x88FFFFFF);
            }
         } catch (Throwable ignored) {
         }
      }).whenDisabled(() -> {
         points.clear();
         times.clear();
      });
   }

   private static RavenModule enhancedEsp() {
      RavenModule m = m("enhanced-esp", "EnhancedESP", "ESP with boxes, health bars and tracers.");
      ColorSetting color = m.color("color", "Color", 0xFFFF5555);
      BooleanSetting rainbow = m.bool("rainbow", "Rainbow", false);
      BooleanSetting box = m.bool("box", "Box", true);
      BooleanSetting health = m.bool("health", "Health Bar", true);
      BooleanSetting tracers = m.bool("tracers", "Tracers", true);
      BooleanSetting showInvisible = m.bool("show-invisible", "Show Invisible", false);
      BooleanSetting redOnDamage = m.bool("red-on-damage", "Red on Damage", true);
      NumberSetting boxWidth = m.num("box-width", "Box Width", 1.5F, 0.5F, 5.0F, 0.5F);
      NumberSetting healthWidth = m.num("health-width", "Health Width", 1.5F, 0.5F, 5.0F, 0.5F);
      NumberSetting tracerWidth = m.num("tracer-width", "Tracer Width", 1.5F, 0.5F, 5.0F, 0.5F);
      NumberSetting fadeDistance = m.num("fade-distance", "Fade Distance", 32.0F, 5.0F, 128.0F);
      return m.onRender3D(ev -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer self = mc.player;
         if (self == null || mc.level == null) {
            return;
         }
         int base = tint(color, rainbow, 0L);
         for (Entity entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof LivingEntity living) || entity == self || !living.isAlive() || living.isDeadOrDying()) {
               continue;
            }
            if (!showInvisible.get() && entity.isInvisible()) {
               continue;
            }
            double distance = self.distanceTo(entity);
            if (distance > fadeDistance.get() * 2.0) {
               continue;
            }
            if (box.get()) {
               int argb = redOnDamage.get() && living.hurtTime > 0 ? 0xFFFF0000 : base;
               Gizmos.cuboid(entity.getBoundingBox(), GizmoStyle.stroke(argb, boxWidth.get())).setAlwaysOnTop();
            }
            if (health.get() && living.getMaxHealth() > 0.0F) {
               float ratio = Mth.clamp(living.getHealth() / living.getMaxHealth(), 0.0F, 1.0F);
               AABB bb = entity.getBoundingBox();
               double w = 0.7;
               AABB bar = new AABB(bb.getCenter().x - w / 2.0, bb.maxY + 0.15, bb.getCenter().z - w / 2.0, bb.getCenter().x - w / 2.0 + w * ratio, bb.maxY + 0.22, bb.getCenter().z + w / 2.0);
               int hc = 0xFF000000 | ((int)(255.0F * (1.0F - ratio)) << 16) | ((int)(255.0F * ratio) << 8);
               Gizmos.cuboid(bar, GizmoStyle.strokeAndFill(hc, healthWidth.get(), hc)).setAlwaysOnTop();
            }
            if (tracers.get()) {
               Gizmos.line(self.getEyePosition(), entity.position().add(0.0, entity.getBbHeight() * 0.5, 0.0), base, tracerWidth.get()).setAlwaysOnTop();
            }
         }
      });
   }

   private static int entityColor(Entity entity, ColorSetting playerColor, ColorSetting mobColor, ColorSetting animalColor, ColorSetting itemColor, ColorSetting projectileColor, BooleanSetting rainbow) {
      if (rainbow.get()) {
         return RavenUtil.rainbow(entity.getId() * 300L);
      }
      if (entity instanceof Player) {
         return playerColor.argb();
      }
      if (entity instanceof Enemy) {
         return mobColor.argb();
      }
      if (entity instanceof Animal) {
         return animalColor.argb();
      }
      if (entity instanceof ItemEntity) {
         return itemColor.argb();
      }
      if (entity instanceof Projectile) {
         return projectileColor.argb();
      }
      return 0xFFFFFFFF;
   }

   private static RavenModule entityEsp() {
      RavenModule m = m("entity-esp", "EntityESP", "See all entities through walls.");
      ModeSetting mode = m.mode("mode", "Mode", "Outline", "Outline", "Filled", "Glow");
      ColorSetting playerColor = m.color("player-color", "Player Color", 0xFFFF5555);
      ColorSetting mobColor = m.color("mob-color", "Mob Color", 0xFFFFAA00);
      ColorSetting animalColor = m.color("animal-color", "Animal Color", 0xFF55FF55);
      ColorSetting itemColor = m.color("item-color", "Item Color", 0xFF55FFFF);
      ColorSetting projectileColor = m.color("projectile-color", "Projectile Color", 0xFFFFFF55);
      BooleanSetting rainbow = m.bool("rainbow", "Rainbow", false);
      BooleanSetting showPlayers = m.bool("players", "Show Players", true);
      BooleanSetting showMobs = m.bool("mobs", "Show Mobs", true);
      BooleanSetting showAnimals = m.bool("animals", "Show Animals", false);
      BooleanSetting showItems = m.bool("items", "Show Items", false);
      BooleanSetting showProjectiles = m.bool("projectiles", "Show Projectiles", false);
      BooleanSetting onlyHostile = m.bool("only-hostile", "Only Hostile", false);
      BooleanSetting onlyPassive = m.bool("only-passive", "Only Passive", false);
      BooleanSetting filterInvisible = m.bool("filter-invisible", "Filter Invisible", true);
      BooleanSetting showNames = m.bool("names", "Show Names", true);
      BooleanSetting showHealth = m.bool("health", "Show Health", true);
      BooleanSetting showDistance = m.bool("distance", "Show Distance", true);
      BooleanSetting outline = m.bool("outline", "Outline", true);
      BooleanSetting filled = m.bool("filled", "Filled", false);
      BooleanSetting glow = m.bool("glow", "Glow", false);
      NumberSetting renderDistance = m.num("render-distance", "Render Distance", 64.0F, 8.0F, 256.0F);
      NumberSetting lineWidth = m.num("line-width", "Line Width", 1.5F, 0.5F, 5.0F, 0.5F);
      NumberSetting opacity = m.num("opacity", "Opacity", 200.0F, 0.0F, 255.0F);
      NumberSetting fadeDistance = m.num("fade-distance", "Fade Distance", 64.0F, 8.0F, 256.0F);
      return m.onRender3D(ev -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer self = mc.player;
         if (self == null || mc.level == null) {
            return;
         }
         for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity == self || !entity.isAlive() || self.distanceTo(entity) > renderDistance.get()) {
               continue;
            }
            if (filterInvisible.get() && entity.isInvisible()) {
               continue;
            }
            boolean isPlayer = entity instanceof Player;
            boolean isMob = entity instanceof Enemy;
            boolean isAnimal = entity instanceof Animal;
            boolean isItem = entity instanceof ItemEntity;
            boolean isProjectile = entity instanceof Projectile;
            if (onlyHostile.get() && !isMob) {
               continue;
            }
            if (onlyPassive.get() && !(isAnimal || isPlayer)) {
               continue;
            }
            if ((isPlayer && !showPlayers.get()) || (isMob && !showMobs.get()) || (isAnimal && !showAnimals.get()) || (isItem && !showItems.get()) || (isProjectile && !showProjectiles.get())) {
               continue;
            }
            if (!isPlayer && !isMob && !isAnimal && !isItem && !isProjectile) {
               continue;
            }
            int argb = RavenUtil.withAlpha(entityColor(entity, playerColor, mobColor, animalColor, itemColor, projectileColor, rainbow), opacity.getInt());
            GizmoStyle style = filled.get() ? GizmoStyle.strokeAndFill(argb, lineWidth.get(), RavenUtil.withAlpha(argb, 50)) : GizmoStyle.stroke(argb, lineWidth.get());
            Gizmos.cuboid(entity.getBoundingBox().inflate(0.05), style).setAlwaysOnTop();
         }
      }).onRender2D(ev -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer self = mc.player;
         if (self == null || mc.level == null || !(showNames.get() || showHealth.get() || showDistance.get())) {
            return;
         }
         int y = 60;
         for (Player player : mc.level.players()) {
            if (player == self || !showPlayers.get() || self.distanceTo(player) > renderDistance.get()) {
               continue;
            }
            StringBuilder line = new StringBuilder();
            if (showNames.get()) {
               line.append(player.getGameProfile().name()).append(" ");
            }
            if (showHealth.get()) {
               line.append((int)player.getHealth()).append("hp ");
            }
            if (showDistance.get()) {
               line.append((int)self.distanceTo(player)).append("m");
            }
            ev.graphics.drawString(mc.font, line.toString().trim(), 5, y, tint(playerColor, rainbow, 0L), true);
            y += 10;
         }
      });
   }

   private static RavenModule fullbright() {
      RavenModule m = m("fullbright", "Fullbright", "Makes dark areas bright.");
      ModeSetting mode = m.mode("mode", "Mode", "Gamma", "Gamma", "Night Vision");
      return m.whenEnabled(() -> {
         FullbrightModule spectre = ModuleRegistry.get(FullbrightModule.class);
         if (spectre != null && !spectre.isEnabled()) {
            spectre.setEnabled(true);
         }
      }).whenDisabled(() -> {
         FullbrightModule spectre = ModuleRegistry.get(FullbrightModule.class);
         if (spectre != null && spectre.isEnabled()) {
            spectre.setEnabled(false);
         }
      });
   }

   private static RavenModule leafHat() {
      RavenModule m = m("leaf-hat", "Leafhat", "Draws a leaf block on your head.");
      NumberSetting heightOffset = m.num("height-offset", "Height offset", 0.0F, -1.0F, 1.0F, 0.05F);
      NumberSetting size = m.num("size", "Size", 0.5F, 0.1F, 2.0F, 0.05F);
      return m.onRender3D(ev -> {
         LocalPlayer player = RavenUtil.mc().player;
         if (player == null) {
            return;
         }
         double s = size.get();
         double cx = player.getX();
         double cz = player.getZ();
         double baseY = player.getY() + player.getBbHeight() + heightOffset.get();
         AABB box = new AABB(cx - s, baseY, cz - s, cx + s, baseY + s * 2.0, cz + s);
         Gizmos.cuboid(box, GizmoStyle.strokeAndFill(0xFF55AA33, 1.5F, 0xAA55AA33)).setAlwaysOnTop();
      });
   }

   private static RavenModule nametags() {
      RavenModule m = m("nametags", "Nametags", "Draws health bars and markers above players.");
      NumberSetting offset = m.num("offset", "Offset", 0.3F, 0.0F, 2.0F, 0.05F);
      BooleanSetting rect = m.bool("rect", "Rect", true);
      BooleanSetting showHealth = m.bool("health", "Show health", true);
      BooleanSetting showInvis = m.bool("invis", "Show invis", false);
      BooleanSetting removeTags = m.bool("remove-tags", "Remove tags", false);
      return m.onRender3D(ev -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer self = mc.player;
         if (self == null || mc.level == null) {
            return;
         }
         for (Player player : mc.level.players()) {
            if (player == self || (!showInvis.get() && player.isInvisible())) {
               continue;
            }
            AABB bb = player.getBoundingBox();
            double top = bb.maxY + offset.get();
            double cx = bb.getCenter().x;
            double cz = bb.getCenter().z;
            if (showHealth.get()) {
               float ratio = Mth.clamp(player.getHealth() / Math.max(1.0F, player.getMaxHealth()), 0.0F, 1.0F);
               AABB bar = new AABB(cx - 0.35, top, cz - 0.35, cx - 0.35 + 0.7 * ratio, top + 0.08, cz + 0.35);
               int hc = 0xFF000000 | ((int)(255.0F * (1.0F - ratio)) << 16) | ((int)(255.0F * ratio) << 8);
               Gizmos.cuboid(bar, GizmoStyle.strokeAndFill(hc, 1.5F, hc)).setAlwaysOnTop();
            }
            if (rect.get()) {
               Gizmos.cuboid(new AABB(cx - 0.4, top + 0.1, cz - 0.4, cx + 0.4, top + 0.14, cz + 0.4), GizmoStyle.stroke(0xFF5555FF, 1.0F)).setAlwaysOnTop();
            }
         }
      });
   }

   private static RavenModule noHurtCam() {
      RavenModule m = m("no-hurt-cam", "NoHurtCam", "Removes the hurt camera shake.");
      return m.onTick(ev -> {
         LocalPlayer player = RavenUtil.mc().player;
         if (player != null) {
            player.hurtTime = 0;
         }
      });
   }

   private static RavenModule playerEsp() {
      RavenModule m = m("player-esp", "PlayerESP", "Highlights players.");
      ColorSetting color = m.color("rgb", "RGB", 0xFFFF5555);
      BooleanSetting rainbow = m.bool("rainbow", "Rainbow", false);
      BooleanSetting box = m.bool("box", "Box", true);
      BooleanSetting health = m.bool("health", "Health", true);
      BooleanSetting showInvis = m.bool("invis", "Show invis", false);
      BooleanSetting redOnDamage = m.bool("red-on-damage", "Red on damage", true);
      NumberSetting expand = m.num("expand", "Expand", 0.05F, 0.0F, 1.0F, 0.05F);
      return m.onRender3D(ev -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer self = mc.player;
         if (self == null || mc.level == null) {
            return;
         }
         int base = tint(color, rainbow, 0L);
         for (Player player : mc.level.players()) {
            if (player == self || (!showInvis.get() && player.isInvisible())) {
               continue;
            }
            AABB bb = player.getBoundingBox().inflate(expand.get());
            if (box.get()) {
               Gizmos.cuboid(bb, GizmoStyle.stroke(redOnDamage.get() && player.hurtTime > 0 ? 0xFFFF0000 : base, 1.5F)).setAlwaysOnTop();
            }
            if (health.get()) {
               float ratio = Mth.clamp(player.getHealth() / Math.max(1.0F, player.getMaxHealth()), 0.0F, 1.0F);
               AABB bar = new AABB(bb.minX - 0.1, bb.minY, bb.minZ, bb.minX - 0.06, bb.minY + bb.getYsize() * ratio, bb.minZ + 0.25);
               int hc = 0xFF000000 | ((int)(255.0F * (1.0F - ratio)) << 16) | ((int)(255.0F * ratio) << 8);
               Gizmos.cuboid(bar, GizmoStyle.strokeAndFill(hc, 1.0F, hc)).setAlwaysOnTop();
            }
         }
      });
   }

   private static RavenModule projectiles() {
      RavenModule m = m("projectiles", "Projectiles", "Shows where your projectile will go.");
      NumberSetting thickness = m.num("thickness", "Thickness", 1.5F, 0.5F, 5.0F, 0.5F);
      return m.onRender3D(ev -> {
         LocalPlayer player = RavenUtil.mc().player;
         if (player == null || RavenUtil.mc().level == null) {
            return;
         }
         ItemStack held = player.getMainHandItem();
         boolean bow = held.getItem() instanceof BowItem;
         boolean projectile = bow || held.getItem() instanceof CrossbowItem || held.is(Items.SNOWBALL) || held.is(Items.EGG)
            || held.is(Items.ENDER_PEARL) || held.is(Items.EXPERIENCE_BOTTLE) || held.is(Items.SPLASH_POTION);
         if (!projectile) {
            return;
         }
         double speed = bow ? 1.6 : 0.55;
         Vec3 pos = player.getEyePosition();
         Vec3 motion = player.getViewVector(1.0F).scale(speed);
         for (int i = 0; i < 120; i++) {
            Vec3 next = pos.add(motion);
            BlockPos blockPos = new BlockPos(Mth.floor(next.x), Mth.floor(next.y), Mth.floor(next.z));
            if (!RavenUtil.isAir(RavenUtil.mc(), blockPos)) {
               Gizmos.point(next, 0xFFFF5555, thickness.get()).setAlwaysOnTop();
               break;
            }
            Gizmos.line(pos, next, 0xFFFF5555, thickness.get()).setAlwaysOnTop();
            pos = next;
            motion = motion.add(0.0, -0.05, 0.0);
         }
      });
   }

   private static RavenModule radar() {
      RavenModule m = m("radar", "Radar", "Shows nearby players on a radar.");
      NumberSetting size = m.num("size", "Size", 80.0F, 40.0F, 160.0F, 5.0F);
      NumberSetting scale = m.num("scale", "Scale", 1.0F, 0.25F, 4.0F, 0.25F);
      return m.onRender2D(ev -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer player = mc.player;
         if (player == null || mc.level == null) {
            return;
         }
         int s = size.getInt();
         int x = 5;
         int y = 5;
         ev.graphics.fill(x, y, x + s, y + s, 0x88000000);
         ev.graphics.fill(x, y + s / 2, x + s, y + s / 2 + 1, 0x88555555);
         ev.graphics.fill(x + s / 2, y, x + s / 2 + 1, y + s, 0x88555555);
         double range = 64.0;
         double pixelsPerBlock = (s / 2.0 - 3.0) / range * scale.get();
         float yaw = (float)Math.toRadians(-player.getYRot());
         for (Player other : mc.level.players()) {
            if (other == player) {
               continue;
            }
            double dx = other.getX() - player.getX();
            double dz = other.getZ() - player.getZ();
            double rx = dx * Math.cos(yaw) - dz * Math.sin(yaw);
            double rz = dx * Math.sin(yaw) + dz * Math.cos(yaw);
            int px = x + s / 2 + (int)(rx * pixelsPerBlock);
            int py = y + s / 2 + (int)(rz * pixelsPerBlock);
            if (px > x + 1 && px < x + s - 1 && py > y + 1 && py < y + s - 1) {
               ev.graphics.fill(px - 2, py - 2, px + 2, py + 2, other.isInvisible() ? 0xFFFFAA00 : 0xFFFF5555);
            }
         }
         ev.graphics.fill(x + s / 2 - 2, y + s / 2 - 2, x + s / 2 + 2, y + s / 2 + 2, 0xFF55FF55);
      });
   }

   private static RavenModule targetHud() {
      RavenModule m = m("target-hud", "Target HUD", "Shows the target's name and health.");
      ModeSetting mode = m.mode("mode", "Mode", "Modern", "Modern", "Simple");
      NumberSetting fadeTime = m.num("fade-time", "Fade Time (seconds)", 1.0F, 0.1F, 10.0F, 0.1F);
      BooleanSetting edit = m.bool("edit-position", "Edit Position", false);
      return m.onRender2D(ev -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer player = mc.player;
         if (player == null || mc.level == null) {
            return;
         }
         LivingEntity target = RavenUtil.lastTarget instanceof LivingEntity living && living.isAlive() ? living : null;
         if (target == null && !edit.get()) {
            return;
         }
         String name = target != null && target instanceof Player ? ((Player)target).getGameProfile().name() : target != null ? target.getName().getString() : "Target";
         float health = target != null ? target.getHealth() : 20.0F;
         float max = target != null ? Math.max(1.0F, target.getMaxHealth()) : 20.0F;
         int x = ev.graphics.guiWidth() / 2 - 70;
         int y = ev.graphics.guiHeight() / 2 + 40;
         ev.graphics.fill(x - 4, y - 4, x + 144, y + 34, 0xB0101010);
         ev.graphics.drawString(mc.font, name, x, y, 0xFFFFFFFF, true);
         ev.graphics.fill(x, y + 14, x + 136, y + 24, 0xFF303030);
         int width = (int)(136.0F * Mth.clamp(health / max, 0.0F, 1.0F));
         ev.graphics.fill(x, y + 14, x + width, y + 24, 0xFF55FF55);
         ev.graphics.drawString(mc.font, String.format("%.1f hp", health), x, y + 26, 0xFFCCCCCC, false);
      });
   }

   private static RavenModule tracers() {
      RavenModule m = m("tracers", "Tracers", "Draws lines from you to other players.");
      BooleanSetting showInvis = m.bool("invis", "Show invis", false);
      NumberSetting lineWidth = m.num("line-width", "Line Width", 2.0F, 0.5F, 8.0F, 0.5F);
      NumberSetting distance = m.num("distance", "Distance", 64.0F, 8.0F, 256.0F);
      ColorSetting color = m.color("color", "Color:", 0xFFFF5555);
      BooleanSetting rainbow = m.bool("rainbow", "Rainbow", false);
      BooleanSetting redshift = m.bool("redshift", "Redshift w distance", false);
      return m.onRender3D(ev -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer self = mc.player;
         if (self == null || mc.level == null) {
            return;
         }
         for (Player other : mc.level.players()) {
            if (other == self || (!showInvis.get() && other.isInvisible())) {
               continue;
            }
            double dist = self.distanceTo(other);
            if (dist > distance.get()) {
               continue;
            }
            int argb = rainbow.get() ? RavenUtil.rainbow(other.getId() * 250L) : redshift.get()
               ? 0xFF000000 | ((int)(255.0 * Math.min(1.0, dist / distance.get())) << 16)
               : color.argb();
            Gizmos.line(self.getEyePosition(), other.getBoundingBox().getCenter(), argb, lineWidth.get()).setAlwaysOnTop();
         }
      });
   }
}

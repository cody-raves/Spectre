package net.spectre.client.module.impl.raven;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.spectre.client.module.ClientModule;
import net.spectre.client.module.ModuleCategory;
import net.spectre.client.module.impl.movement.SpeedModule;
import net.spectre.client.module.setting.BooleanSetting;
import net.spectre.client.module.setting.ModeSetting;
import net.spectre.client.module.setting.NumberSetting;

/** Movement modules ported from Raven B++. */
@Environment(EnvType.CLIENT)
public final class RavenMovementModules {
   private RavenMovementModules() {
   }

   private static RavenModule m(String id, String name, String description) {
      return new RavenModule("raven-" + id, "Raven " + name, description, ModuleCategory.RAVEN_MOVEMENT);
   }

   private static long now() {
      return System.currentTimeMillis();
   }

   public static java.util.List<ClientModule> create() {
      return java.util.List.of(
         antiVoid(), autoHeader(), boost(), enhancedSpeed(), fly(), invMove(), jetpack(), keepSprint(), legitSpeed(),
         noSlow(), slyPort(), speedTest(), sprint(), step(), stopMotion(), timer(), vClip()
      );
   }

   private static RavenModule antiVoid() {
      RavenModule m = m("anti-void", "AntiVoid", "Stops you from falling into the void.");
      ModeSetting mode = m.mode("mode", "Mode", "Blink", "Blink", "Hover", "Packet");
      NumberSetting triggerY = m.num("trigger-y", "Trigger Y", 5.0F, 0.0F, 10.0F);
      double[] last = {0.0, 0.0, 0.0};
      boolean[] hasLast = {false};
      boolean[] wasGround = {false};
      return m.onTick(ev -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer player = mc.player;
         if (player == null || mc.level == null) {
            return;
         }
         if (player.onGround()) {
            last[0] = player.getX();
            last[1] = player.getY();
            last[2] = player.getZ();
            hasLast[0] = true;
            wasGround[0] = true;
            return;
         }
         if (player.getY() < triggerY.get() && player.getDeltaMovement().y < 0.0 && RavenUtil.isAir(mc, player.blockPosition().below())) {
            switch (mode.get()) {
               case "Blink" -> {
                  if (hasLast[0]) {
                     player.setPos(last[0], last[1], last[2]);
                     player.setDeltaMovement(0.0, 0.0, 0.0);
                  }
               }
               case "Hover" -> player.setDeltaMovement(player.getDeltaMovement().x, 0.0, player.getDeltaMovement().z);
               default -> {
                  if (wasGround[0]) {
                     RavenUtil.send(new ServerboundMovePlayerPacket.Pos(player.getX(), player.getY(), player.getZ(), true, false));
                     wasGround[0] = false;
                  }
               }
            }
         }
      });
   }

   private static RavenModule autoHeader() {
      RavenModule m = m("auto-header", "AutoHeadHitter", "Spams space bar when under blocks.");
      BooleanSetting cancelShift = m.bool("cancel-shift", "Cancel if sneaking", true);
      BooleanSetting onlyHolding = m.bool("only-holding", "Only when holding jump", true);
      NumberSetting pbs = m.num("jps", "Jump Presses per second", 12.0F, 1.0F, 20.0F);
      long[] next = {0L};
      return m.onTick(ev -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer player = mc.player;
         if (player == null || mc.level == null || mc.screen != null || now() < next[0]) {
            return;
         }
         if ((cancelShift.get() && mc.options.keyShift.isDown()) || (onlyHolding.get() && !mc.options.keyJump.isDown())) {
            return;
         }
         if (player.onGround() && !mc.level.getBlockState(player.blockPosition().above(2)).isAir()) {
            player.jumpFromGround();
            next[0] = now() + (long)(1000.0 / Math.max(1.0, pbs.get()));
         }
      });
   }

   private static RavenModule boost() {
      RavenModule m = m("boost", "Boost", "Temporarily speeds up the game timer.");
      NumberSetting multiplier = m.num("multiplier", "Multiplier", 2.0F, 1.0F, 3.0F, 0.05F);
      NumberSetting time = m.num("time", "Time (ticks)", 15.0F, 1.0F, 80.0F);
      int[] startTick = {-1};
      return m.onTick(ev -> {
         LocalPlayer player = RavenUtil.mc().player;
         if (player == null) {
            return;
         }
         if (startTick[0] < 0) {
            startTick[0] = player.tickCount;
         }
         SpeedModule.timerMultiplier = multiplier.get();
         if (player.tickCount - startTick[0] >= time.getInt()) {
            SpeedModule.timerMultiplier = 1.0F;
            m.setEnabled(false);
         }
      }).whenDisabled(() -> SpeedModule.timerMultiplier = 1.0F);
   }

   private static RavenModule enhancedSpeed() {
      RavenModule m = m("enhanced-speed", "EnhancedSpeed", "Advanced movement speed.");
      ModeSetting mode = m.mode("mode", "Mode", "Vanilla", "Vanilla", "Strafe", "Hypixel");
      BooleanSetting onGround = m.bool("on-ground", "On Ground", true);
      BooleanSetting inAir = m.bool("in-air", "In Air", true);
      BooleanSetting autoJump = m.bool("auto-jump", "Auto Jump", false);
      NumberSetting speed = m.num("speed", "Speed", 1.3F, 0.5F, 5.0F, 0.05F);
      NumberSetting jumpHeight = m.num("jump-height", "Jump Height", 0.42F, 0.1F, 1.0F, 0.01F);
      NumberSetting timerBoost = m.num("timer-boost", "Timer Boost", 1.0F, 0.5F, 5.0F, 0.05F);
      NumberSetting strafeFactor = m.num("strafe-factor", "Strafe Factor", 1.0F, 0.1F, 3.0F, 0.05F);
      return m.onMove(ev -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer player = mc.player;
         if (player == null) {
            return;
         }
         boolean allowed = (player.onGround() && onGround.get()) || (!player.onGround() && inAir.get());
         if (allowed && (player.zza != 0.0F || player.xxa != 0.0F)) {
            double factor = mode.is("Strafe") ? 1.0 + (speed.get() - 1.0) * strafeFactor.get() * 0.05 : speed.get();
            ev.x *= factor;
            ev.z *= factor;
         }
      }).onTick(ev -> {
         LocalPlayer player = RavenUtil.mc().player;
         if (player == null) {
            return;
         }
         SpeedModule.timerMultiplier = timerBoost.get();
         if (autoJump.get() && player.onGround() && mcJumpHeld() && (player.zza != 0.0F || player.xxa != 0.0F)) {
            Vec3 v = player.getDeltaMovement();
            player.setDeltaMovement(v.x, jumpHeight.get(), v.z);
         }
      }).whenDisabled(() -> SpeedModule.timerMultiplier = 1.0F);
   }

   private static boolean mcJumpHeld() {
      return RavenUtil.mc().options.keyJump.isDown();
   }

   private static RavenModule fly() {
      RavenModule m = m("fly", "Fly", "Lets you fly.");
      ModeSetting mode = m.mode("mode", "Mode", "Vanilla", "Vanilla", "Glide");
      NumberSetting speed = m.num("speed", "Speed", 1.0F, 0.1F, 3.0F, 0.05F);
      return m.persistent(false).onTick(ev -> {
         LocalPlayer player = RavenUtil.mc().player;
         if (player == null || player.isSpectator()) {
            return;
         }
         var abilities = player.getAbilities();
         abilities.mayfly = true;
         abilities.flying = true;
         abilities.setFlyingSpeed(0.05F * speed.get());
         if (mode.is("Glide")) {
            Vec3 v = player.getDeltaMovement();
            Vec3 look = player.getViewVector(1.0F);
            player.setDeltaMovement(look.x * 0.3 * speed.get(), v.y * 0.6 - 0.02, look.z * 0.3 * speed.get());
         }
      }).whenDisabled(() -> {
         LocalPlayer player = RavenUtil.mc().player;
         if (player != null && !player.isSpectator()) {
            var abilities = player.getAbilities();
            abilities.flying = false;
            abilities.setFlyingSpeed(0.05F);
            if (!abilities.instabuild) {
               abilities.mayfly = false;
            }
         }
      });
   }

   private static RavenModule invMove() {
      RavenModule m = m("inv-move", "InvMove", "Lets you move with an inventory open.");
      BooleanSetting onlyClickGui = m.bool("only-clickgui", "Only ClickGui", false);
      boolean[] pushed = {false};
      return m.onTick(ev -> {
         Minecraft mc = RavenUtil.mc();
         if (mc.screen == null || mc.player == null) {
            return;
         }
         mc.options.keyUp.setDown(RavenUtil.physicalDown(mc, mc.options.keyUp));
         mc.options.keyDown.setDown(RavenUtil.physicalDown(mc, mc.options.keyDown));
         mc.options.keyLeft.setDown(RavenUtil.physicalDown(mc, mc.options.keyLeft));
         mc.options.keyRight.setDown(RavenUtil.physicalDown(mc, mc.options.keyRight));
         mc.options.keyJump.setDown(RavenUtil.physicalDown(mc, mc.options.keyJump));
         mc.options.keySprint.setDown(RavenUtil.physicalDown(mc, mc.options.keySprint));
         pushed[0] = true;
      }).whenDisabled(() -> {
         if (pushed[0]) {
            Minecraft mc = RavenUtil.mc();
            mc.options.keyUp.setDown(false);
            mc.options.keyDown.setDown(false);
            mc.options.keyLeft.setDown(false);
            mc.options.keyRight.setDown(false);
            mc.options.keyJump.setDown(false);
            mc.options.keySprint.setDown(false);
            pushed[0] = false;
         }
      });
   }

   private static RavenModule jetpack() {
      RavenModule m = m("jetpack", "Jetpack", "Climbs and slows your fall.");
      ModeSetting mode = m.mode("mode", "Mode", "Normal", "Normal", "Static");
      NumberSetting climb = m.num("climb", "Climb Speed", 0.5F, 0.1F, 2.0F, 0.05F);
      NumberSetting fall = m.num("fall", "Fall Speed", 1.0F, 0.1F, 3.0F, 0.05F);
      BooleanSetting noFall = m.bool("no-fall", "No Fall Damage", true);
      BooleanSetting onlyWalls = m.bool("only-walls", "Only Walls", false);
      return m.onTick(ev -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer player = mc.player;
         if (player == null) {
            return;
         }
         Vec3 v = player.getDeltaMovement();
         if (!onlyWalls.get() || player.horizontalCollision) {
            if (mc.options.keyJump.isDown()) {
               player.setDeltaMovement(v.x, climb.get() * 0.2, v.z);
               v = player.getDeltaMovement();
            } else if (mode.is("Static")) {
               player.setDeltaMovement(v.x, -0.08, v.z);
            }
         }
         if (noFall.get() && v.y < -fall.get() * 0.5) {
            player.setDeltaMovement(v.x, -fall.get() * 0.5, v.z);
            player.fallDistance = 0.0;
         }
      });
   }

   private static RavenModule keepSprint() {
      RavenModule m = m("keep-sprint", "KeepSprint", "Keeps your sprint after you hit.");
      NumberSetting slow = m.num("slow", "Slow %", 40.0F, 0.0F, 100.0F);
      BooleanSetting onlyReach = m.bool("only-reach", "Only reduce reach hits", false);
      BooleanSetting stopSprint = m.bool("stop-sprint", "Stop Sprint", false);
      return m.onAttack(ev -> {
         LocalPlayer player = RavenUtil.mc().player;
         if (player == null) {
            return;
         }
         if (stopSprint.get()) {
            player.setSprinting(false);
         } else if (player.zza > 0.0F) {
            player.setSprinting(true);
            if (slow.get() != 100.0F && slow.get() > 0.0F) {
               Vec3 v = player.getDeltaMovement();
               double keep = 1.0 - slow.get() / 200.0;
               player.setDeltaMovement(v.x * keep, v.y, v.z * keep);
            }
         }
      });
   }

   private static RavenModule legitSpeed() {
      RavenModule m = m("legit-speed", "LegitSpeed", "Small speed boost that looks vanilla.");
      BooleanSetting increase = m.bool("increase", "Increase Speed", true);
      NumberSetting speed = m.num("speed", "Speed", 1.2F, 1.0F, 2.0F, 0.05F);
      BooleanSetting fastFall = m.bool("fast-fall", "Fast Fall", false);
      BooleanSetting strafe = m.bool("strafe", "Legit Strafe", true);
      double[] original = {-1.0};
      return m.onTick(ev -> {
         LocalPlayer player = RavenUtil.mc().player;
         if (player == null) {
            return;
         }
         var attribute = player.getAttribute(Attributes.MOVEMENT_SPEED);
         if (attribute != null) {
            if (original[0] < 0.0) {
               original[0] = attribute.getBaseValue();
            }
            attribute.setBaseValue(increase.get() ? original[0] * speed.get() : original[0]);
         }
         if (fastFall.get() && !player.onGround()) {
            Vec3 v = player.getDeltaMovement();
            player.setDeltaMovement(v.x, v.y - 0.08, v.z);
         }
      }).whenDisabled(() -> {
         LocalPlayer player = RavenUtil.mc().player;
         if (player != null && original[0] >= 0.0) {
            var attribute = player.getAttribute(Attributes.MOVEMENT_SPEED);
            if (attribute != null) {
               attribute.setBaseValue(original[0]);
            }
         }
      });
   }

   private static RavenModule noSlow() {
      RavenModule m = m("no-slow", "NoSlow", "Reduces item use slowdown.");
      NumberSetting slow = m.num("slow", "Slow %", 80.0F, 0.0F, 80.0F);
      BooleanSetting noReset = m.bool("no-reset", "No Reset", false);
      return m.onMove(ev -> {
         LocalPlayer player = RavenUtil.mc().player;
         if (player != null && player.isUsingItem() && slow.get() > 0.0F) {
            double factor = 1.0 + slow.get() / 100.0 * 4.0;
            ev.x *= factor;
            ev.z *= factor;
         }
      }).onPacketReceive(ev -> {
         LocalPlayer player = RavenUtil.mc().player;
         if (noReset.get() && player != null && player.isUsingItem() && ev.packet instanceof ClientboundContainerSetContentPacket) {
            ev.setCancelled(true);
         }
      });
   }

   private static RavenModule slyPort() {
      RavenModule m = m("sly-port", "SlyPort", "Teleports behind the closest player.");
      NumberSetting range = m.num("range", "Range", 6.0F, 1.0F, 20.0F);
      BooleanSetting aim = m.bool("aim", "Aim", true);
      BooleanSetting sound = m.bool("sound", "Play sound", true);
      BooleanSetting playersOnly = m.bool("players-only", "Players only", true);
      return m.whenEnabled(() -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer player = mc.player;
         if (player == null || mc.level == null) {
            m.stop();
            return;
         }
         var target = playersOnly.get() ? RavenUtil.target(mc, range.get(), 360.0F) : RavenUtil.nearestLiving(mc, player, range.get());
         if (target == null) {
            m.stop();
            return;
         }
         Vec3 look = Vec3.directionFromRotation(0.0F, target.getYRot());
         Vec3 behind = target.position().subtract(look.scale(1.2));
         player.setPos(behind.x, target.getY(), behind.z);
         if (aim.get()) {
            RavenUtil.rotate(player, RavenUtil.rotationTo(player, target), 1.0F, 1.0F);
         }
         if (sound.get()) {
            player.playSound(SoundEvents.ENDERMAN_TELEPORT, 0.8F, 1.0F);
         }
         m.stop();
      });
   }

   private static RavenModule speedTest() {
      RavenModule m = m("speed-test", "SpeedTest", "Timer test helper.");
      NumberSetting delayTicks = m.num("delay", "Delay", 20.0F, 1.0F, 100.0F);
      NumberSetting stopPercent = m.num("stop-percent", "Stop Percent", 50.0F, 0.0F, 100.0F);
      int[] ticks = {0};
      return m.onTick(ev -> {
         ticks[0]++;
         SpeedModule.timerMultiplier = 1.0F + stopPercent.get() / 100.0F;
         if (ticks[0] >= delayTicks.getInt()) {
            SpeedModule.timerMultiplier = 1.0F;
            m.stop();
         }
      }).whenDisabled(() -> SpeedModule.timerMultiplier = 1.0F);
   }

   private static RavenModule sprint() {
      RavenModule m = m("sprint", "Sprint", "Automatically sprints.");
      BooleanSetting multiDir = m.bool("all-directions", "All Directions", false);
      BooleanSetting ignoreBlindness = m.bool("ignore-blindness", "Ignore Blindness", false);
      return m.onTick(ev -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer player = mc.player;
         if (player == null || mc.screen != null) {
            return;
         }
         boolean moving = player.zza != 0.0F || (multiDir.get() && player.xxa != 0.0F);
         if (moving && (ignoreBlindness.get() || !player.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS))) {
            mc.options.keySprint.setDown(true);
            if (player.zza > 0.0F) {
               player.setSprinting(true);
            }
         }
      }).whenDisabled(() -> {});
   }

   private static RavenModule step() {
      RavenModule m = m("step", "Step", "Lets you step up blocks.");
      NumberSetting height = m.num("height", "Height", 1.0F, 0.5F, 2.5F, 0.1F);
      double[] original = {-1.0};
      return m.onTick(ev -> {
         LocalPlayer player = RavenUtil.mc().player;
         if (player == null) {
            return;
         }
         var attribute = player.getAttribute(Attributes.STEP_HEIGHT);
         if (attribute != null) {
            if (original[0] < 0.0) {
               original[0] = attribute.getBaseValue();
            }
            attribute.setBaseValue(height.get());
         }
      }).whenDisabled(() -> {
         LocalPlayer player = RavenUtil.mc().player;
         if (player != null && original[0] >= 0.0) {
            var attribute = player.getAttribute(Attributes.STEP_HEIGHT);
            if (attribute != null) {
               attribute.setBaseValue(original[0]);
            }
         }
      });
   }

   private static RavenModule stopMotion() {
      RavenModule m = m("stop-motion", "Stop Motion", "Stops your movement on chosen axes.");
      BooleanSetting stopX = m.bool("stop-x", "Stop X", true);
      BooleanSetting stopY = m.bool("stop-y", "Stop Y", false);
      BooleanSetting stopZ = m.bool("stop-z", "Stop Z", true);
      return m.onTick(ev -> {
         LocalPlayer player = RavenUtil.mc().player;
         if (player != null) {
            Vec3 v = player.getDeltaMovement();
            player.setDeltaMovement(stopX.get() ? 0.0 : v.x, stopY.get() ? 0.0 : v.y, stopZ.get() ? 0.0 : v.z);
         }
      });
   }

   private static RavenModule timer() {
      RavenModule m = m("timer", "Timer", "Changes the game speed.");
      NumberSetting speed = m.num("speed", "Speed", 2.0F, 0.1F, 10.0F, 0.05F);
      BooleanSetting strafeOnly = m.bool("strafe-only", "Strafe only", false);
      return m.onTick(ev -> {
         LocalPlayer player = RavenUtil.mc().player;
         if (player == null) {
            return;
         }
         boolean moving = player.zza != 0.0F || player.xxa != 0.0F;
         SpeedModule.timerMultiplier = strafeOnly.get() && !moving ? 1.0F : speed.get();
      }).whenDisabled(() -> SpeedModule.timerMultiplier = 1.0F);
   }

   private static RavenModule vClip() {
      RavenModule m = m("v-clip", "VClip", "Teleports you up or down.");
      NumberSetting distance = m.num("distance", "Distace", 5.0F, -20.0F, 20.0F);
      return m.whenEnabled(() -> {
         LocalPlayer player = RavenUtil.mc().player;
         if (player != null) {
            player.setPos(player.getX(), player.getY() + distance.get(), player.getZ());
         }
         m.stop();
      });
   }
}

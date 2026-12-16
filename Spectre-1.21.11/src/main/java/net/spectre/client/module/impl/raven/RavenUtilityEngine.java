package net.spectre.client.module.impl.raven;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.spectre.client.module.setting.BooleanSetting;
import net.spectre.client.module.setting.ModeSetting;
import net.spectre.client.module.setting.NumberSetting;
import org.lwjgl.glfw.GLFW;

/** Runtime logic for the modules ported from Utility-X. Called by the frame and input mixins. */
@Environment(EnvType.CLIENT)
public final class RavenUtilityEngine {
   private RavenUtilityEngine() {
   }

   public static void frame(Minecraft mc) {
      SnapTapEngine snapTap = SnapTapEngine.ACTIVE;
      if (snapTap != null) {
         snapTap.frame(mc);
      }
      AutoClickerEngine clicker = AutoClickerEngine.ACTIVE;
      if (clicker != null) {
         clicker.frame(mc);
      }
      AimAssistEngine aim = AimAssistEngine.ACTIVE;
      if (aim != null) {
         aim.frame(mc);
      }
      RapidTapEngine rapidTap = RapidTapEngine.ACTIVE;
      if (rapidTap != null) {
         rapidTap.frame(mc);
      }
   }

   public static boolean consumeGeneratedAttack() {
      AutoClickerEngine clicker = AutoClickerEngine.ACTIVE;
      if (clicker == null || clicker.pendingGeneratedAttacks <= 0) {
         return false;
      }
      clicker.pendingGeneratedAttacks--;
      return true;
   }

   public static boolean shouldForceSneak() {
      EagleEngine eagle = EagleEngine.ACTIVE;
      if (eagle == null || !eagle.active) {
         return false;
      }
      Minecraft mc = Minecraft.getInstance();
      return mc.player != null && mc.level != null && mc.screen == null && mc.isWindowActive();
   }

   public static boolean snapTapSuppresses(KeyMapping binding) {
      SnapTapEngine snapTap = SnapTapEngine.ACTIVE;
      if (snapTap == null || !snapTap.active || snapTap.suppressed.isEmpty() || binding == null) {
         return false;
      }
      InputConstants.Key key = KeyBindingHelper.getBoundKeyOf(binding);
      return key != null && key.getType() == InputConstants.Type.KEYSYM && snapTap.suppressed.contains(key.getValue());
   }

   /** Adds the Eagle sneak flag and removes the older key of a held movement pair. */
   public static Input transformInput(Input current) {
      if (current == null) {
         return null;
      }
      RapidTapEngine rapidTap = RapidTapEngine.ACTIVE;
      boolean sneak = current.shift() || shouldForceSneak();
      boolean forward = current.forward() && (rapidTap == null || !rapidTap.suppressForward);
      boolean backward = current.backward() && (rapidTap == null || !rapidTap.suppressBackward);
      boolean left = current.left() && (rapidTap == null || !rapidTap.suppressLeft);
      boolean right = current.right() && (rapidTap == null || !rapidTap.suppressRight);
      if (forward == current.forward() && backward == current.backward() && left == current.left()
            && right == current.right() && sneak == current.shift()) {
         return current;
      }
      return new Input(forward, backward, left, right, current.jump(), sneak, current.sprint());
   }

   /** Smooth aim assist and optional aimbot, ported from Utility-X. */
   public static final class AimAssistEngine {
      public static volatile AimAssistEngine ACTIVE;
      private static final double MIN_EASE_RATE = 1.2D;
      private static final double MAX_EASE_RATE = 17.2D;
      private static final double NOMINAL_FRAME_TIME = 1.0D / 144.0D;
      private static final double MIN_FRAME_TIME = 0.001D;
      private static final double MAX_FRAME_TIME = 0.05D;
      private static final double AIM_POINT_DROP = 0.05D;
      private final BooleanSetting aimbotMode;
      private final NumberSetting strength;
      private final NumberSetting range;
      private final NumberSetting fov;
      private long lastFrameNanos;

      public AimAssistEngine(BooleanSetting aimbotMode, NumberSetting strength, NumberSetting range, NumberSetting fov) {
         this.aimbotMode = aimbotMode;
         this.strength = strength;
         this.range = range;
         this.fov = fov;
      }

      public void reset() {
         this.lastFrameNanos = 0L;
      }

      public void frame(Minecraft mc) {
         LocalPlayer player = mc.player;
         if (player == null || mc.level == null || mc.screen != null || mc.getOverlay() != null
               || !mc.isWindowActive() || !player.isAlive() || player.isSpectator()) {
            this.reset();
            return;
         }

         LivingEntity target = this.findTarget(mc, player);
         if (target == null) {
            this.lastFrameNanos = 0L;
            return;
         }

         Vec3 delta = target.getEyePosition().subtract(player.getEyePosition()).add(0.0D, -AIM_POINT_DROP, 0.0D);
         double distance = delta.length();
         if (distance < 1.0E-4D) {
            return;
         }

         float targetYaw = (float)(Math.toDegrees(Math.atan2(delta.z, delta.x)) - 90.0D);
         float targetPitch = (float)(-Math.toDegrees(Math.atan2(delta.y, Math.hypot(delta.x, delta.z))));

         float yawDelta = net.minecraft.util.Mth.wrapDegrees(targetYaw - player.getYRot());
         float pitchDelta = targetPitch - player.getXRot();

         float fraction;
         if (this.aimbotMode.get()) {
            fraction = 1.0F;
            this.lastFrameNanos = 0L;
         } else {
            fraction = (float)this.easeFraction(this.strength.get());
         }

         float newYaw = player.getYRot() + yawDelta * fraction;
         float newPitch = net.minecraft.util.Mth.clamp(player.getXRot() + pitchDelta * fraction, -90.0F, 90.0F);
         player.setYRot(newYaw);
         player.setXRot(newPitch);
         player.yRotO = newYaw;
         player.xRotO = newPitch;
      }

      private double easeFraction(float setting) {
         long now = System.nanoTime();
         double frameTime = this.lastFrameNanos == 0L ? NOMINAL_FRAME_TIME : (now - this.lastFrameNanos) / 1.0E9D;
         this.lastFrameNanos = now;
         frameTime = Math.max(MIN_FRAME_TIME, Math.min(MAX_FRAME_TIME, frameTime));
         double strengthFraction = Math.max(1.0D, Math.min(100.0D, setting)) / 100.0D;
         double rate = MIN_EASE_RATE + strengthFraction * (MAX_EASE_RATE - MIN_EASE_RATE);
         return 1.0D - Math.exp(-rate * frameTime);
      }

      private LivingEntity findTarget(Minecraft mc, LocalPlayer player) {
         double rangeValue = this.range.get();
         AABB searchBox = player.getBoundingBox().inflate(rangeValue);
         List<LivingEntity> candidates = mc.level.getEntitiesOfClass(
            LivingEntity.class, searchBox,
            entity -> entity != player && entity.isAlive() && !entity.isRemoved() && !entity.isSpectator());

         Vec3 eye = player.getEyePosition();
         Vec3 look = player.getViewVector(1.0F);
         double maxAngle = this.fov.get() / 2.0D;
         double rangeSquared = rangeValue * rangeValue;
         LivingEntity best = null;
         double bestAngle = Double.MAX_VALUE;
         double bestDistance = Double.MAX_VALUE;

         for (LivingEntity candidate : candidates) {
            double distance = candidate.distanceToSqr(player);
            if (distance > rangeSquared || distance < 1.0E-4D || !player.hasLineOfSight(candidate)) {
               continue;
            }
            Vec3 toTarget = candidate.getEyePosition().subtract(eye).add(0.0D, -AIM_POINT_DROP, 0.0D);
            double length = toTarget.length();
            if (length < 1.0E-4D) {
               continue;
            }
            double cosine = look.dot(toTarget) / length;
            double angle = Math.toDegrees(Math.acos(net.minecraft.util.Mth.clamp(cosine, -1.0D, 1.0D)));
            if (angle > maxAngle) {
               continue;
            }
            if (angle < bestAngle - 1.0E-6D || (Math.abs(angle - bestAngle) <= 1.0E-6D && distance < bestDistance)) {
               best = candidate;
               bestAngle = angle;
               bestDistance = distance;
            }
         }
         return best;
      }
   }

   /** Left and right auto clicker with a CPS ladder, ported from Utility-X. */
   public static final class AutoClickerEngine {
      public static volatile AutoClickerEngine ACTIVE;
      private static final long NANOS_PER_SECOND = 1_000_000_000L;
      private static final long RAMP_STEP_NANOS = 300_000_000L;
      private static final long RAMP_STEP_JITTER_NANOS = 150_000_000L;
      private static final double INTERVAL_JITTER = 0.04D;
      private static final int MAX_RAMP_STEPS_PER_FRAME = 8;
      private static final int MAX_CLICKS_PER_FRAME = 32;
      private final BooleanSetting leftEnabled;
      private final NumberSetting leftMin;
      private final NumberSetting leftMax;
      private final BooleanSetting rightEnabled;
      private final NumberSetting rightMin;
      private final NumberSetting rightMax;
      private final Random random = new Random();
      private long tickSerial;
      int pendingGeneratedAttacks;
      private final Clicker left = new Clicker(GLFW.GLFW_MOUSE_BUTTON_LEFT);
      private final Clicker right = new Clicker(GLFW.GLFW_MOUSE_BUTTON_RIGHT);

      public AutoClickerEngine(BooleanSetting leftEnabled, NumberSetting leftMin, NumberSetting leftMax,
            BooleanSetting rightEnabled, NumberSetting rightMin, NumberSetting rightMax) {
         this.leftEnabled = leftEnabled;
         this.leftMin = leftMin;
         this.leftMax = leftMax;
         this.rightEnabled = rightEnabled;
         this.rightMin = rightMin;
         this.rightMax = rightMax;
      }

      public void tick() {
         this.tickSerial++;
         this.pendingGeneratedAttacks = 0;
      }

      public void reset() {
         this.left.reset();
         this.right.reset();
         this.pendingGeneratedAttacks = 0;
      }

      public void frame(Minecraft mc) {
         if (mc.player == null || mc.level == null || mc.gameMode == null || mc.screen != null
               || mc.getOverlay() != null || !mc.isWindowActive()) {
            this.reset();
            return;
         }
         long now = System.nanoTime();
         boolean usingItem = mc.player.isUsingItem();
         this.handleButton(mc, this.left, this.leftEnabled.get(), Math.round(this.leftMin.get()),
            Math.round(this.leftMax.get()), now, false);
         this.handleButton(mc, this.right, this.rightEnabled.get(), Math.round(this.rightMin.get()),
            Math.round(this.rightMax.get()), now, usingItem);
      }

      private void handleButton(Minecraft mc, Clicker clicker, boolean enabled, int minCps, int maxCps,
            long now, boolean blocked) {
         if (!isButtonDown(mc, clicker.button)) {
            clicker.reset();
            return;
         }
         if (!enabled || blocked) {
            return;
         }

         int low = Math.max(1, Math.min(200, minCps));
         int high = Math.max(low, Math.min(200, maxCps));
         if (!clicker.started) {
            clicker.start(low, now);
         }
         clicker.ramp(now, low, high, this.random);

         boolean leftButton = clicker.button == GLFW.GLFW_MOUSE_BUTTON_LEFT;
         int budget = leftButton ? MAX_CLICKS_PER_FRAME : 1;
         while (budget-- > 0 && now >= clicker.nextClick) {
            if (!leftButton && clicker.lastClickSerial == this.tickSerial) {
               break;
            }
            this.click(mc, clicker.button);
            clicker.lastClickSerial = this.tickSerial;
            clicker.nextClick = now + this.nextInterval(clicker.cps, low, high);
         }
      }

      private void click(Minecraft mc, int button) {
         KeyMapping.click(InputConstants.Type.MOUSE.getOrCreate(button));
         if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            this.pendingGeneratedAttacks++;
            mc.missTime = 0;
         }
      }

      private long nextInterval(double cps, int minCps, int maxCps) {
         long fastest = NANOS_PER_SECOND / maxCps;
         long slowest = NANOS_PER_SECOND / minCps;
         double base = NANOS_PER_SECOND / Math.max(0.5D, cps);
         double jitter = 1.0D + (this.random.nextDouble() * 2.0D - 1.0D) * INTERVAL_JITTER;
         long nanos = (long)(base * jitter);
         return Math.max(fastest, Math.min(slowest, nanos));
      }

      private static boolean isButtonDown(Minecraft mc, int button) {
         return mc.getWindow() != null && GLFW.glfwGetMouseButton(mc.getWindow().handle(), button) == GLFW.GLFW_PRESS;
      }

      private static final class Clicker {
         private final int button;
         private boolean started;
         private boolean climbing = true;
         private double cps;
         private long nextRamp;
         private long nextClick;
         private long lastClickSerial = -1L;

         private Clicker(int button) {
            this.button = button;
         }

         private void start(int minCps, long now) {
            this.started = true;
            this.cps = minCps;
            this.climbing = true;
            this.nextRamp = now + RAMP_STEP_NANOS;
            this.nextClick = now;
         }

         private void ramp(long now, int minCps, int maxCps, Random random) {
            int steps = 0;
            while (now >= this.nextRamp && steps++ < MAX_RAMP_STEPS_PER_FRAME) {
               if (maxCps <= minCps) {
                  this.cps = minCps;
               } else if (this.climbing) {
                  this.cps = Math.min(maxCps, this.cps + 1.0D);
                  if (this.cps >= maxCps) {
                     this.climbing = false;
                  }
               } else {
                  this.cps = Math.max(minCps, this.cps - (1.0D + random.nextDouble()));
                  if (this.cps <= minCps) {
                     this.cps = minCps;
                     this.climbing = true;
                  }
               }
               this.nextRamp += RAMP_STEP_NANOS + (long)(random.nextDouble() * RAMP_STEP_JITTER_NANOS);
            }
            this.cps = Math.max(minCps, Math.min(maxCps, this.cps));
         }

         private void reset() {
            this.started = false;
            this.lastClickSerial = -1L;
            this.climbing = true;
            this.cps = 0.0D;
            this.nextRamp = 0L;
            this.nextClick = 0L;
         }
      }
   }

   /** Edge protection that requests sneaking through the input hook, ported from Utility-X. */
   public static final class EagleEngine {
      public static volatile EagleEngine ACTIVE;
      private static final double MIN_SPEED = 0.02D;
      private static final double LOOK_AHEAD = 0.35D;
      private static final int RELEASE_DELAY_TICKS = 2;
      boolean active;
      private int releaseTicks;
      private boolean hasDirection;
      private double directionX;
      private double directionZ;

      public void reset() {
         this.active = false;
         this.releaseTicks = 0;
         this.hasDirection = false;
         this.directionX = 0.0D;
         this.directionZ = 0.0D;
      }

      public void tick(Minecraft mc) {
         if (mc.player == null || mc.level == null || mc.screen != null || !mc.isWindowActive()) {
            this.reset();
            return;
         }
         if (this.isEdgeDanger(mc)) {
            this.active = true;
            this.releaseTicks = 0;
         } else if (this.active && ++this.releaseTicks >= RELEASE_DELAY_TICKS) {
            this.reset();
         }
      }

      private boolean isEdgeDanger(Minecraft mc) {
         LocalPlayer player = mc.player;
         if (player == null || mc.level == null) {
            return false;
         }
         if (!player.isAlive() || player.isSpectator() || player.isSleeping()) {
            return false;
         }
         if (mc.options.keyShift.isDown()) {
            return false;
         }
         if (!player.onGround()) {
            return false;
         }
         if (player.isInWater() || player.isSwimming() || player.isInLava()) {
            return false;
         }
         if (player.onClimbable() || player.isFallFlying() || player.isPassenger()) {
            return false;
         }
         if (player.getAbilities().flying) {
            return false;
         }
         if (player.isUsingItem()) {
            return false;
         }

         Vec3 velocity = player.getDeltaMovement();
         double speed = Math.hypot(velocity.x, velocity.z);
         if (speed >= MIN_SPEED) {
            this.directionX = velocity.x / speed;
            this.directionZ = velocity.z / speed;
            this.hasDirection = true;
         } else if (!this.hasDirection) {
            return false;
         }

         double checkX = player.getX() + this.directionX * LOOK_AHEAD;
         double checkZ = player.getZ() + this.directionZ * LOOK_AHEAD;
         BlockPos wallPos = BlockPos.containing(checkX, player.getY() + 0.1D, checkZ);
         if (!this.isPassable(mc, wallPos)) {
            return false;
         }
         BlockPos supportPos = BlockPos.containing(checkX, player.getY() - 0.1D, checkZ);
         return this.isPassable(mc, supportPos);
      }

      private boolean isPassable(Minecraft mc, BlockPos pos) {
         BlockState state = mc.level.getBlockState(pos);
         return state.getCollisionShape(mc.level, pos).isEmpty();
      }
   }

   /** Last-pressed-key priority for the A/D and W/S pairs, ported from Utility-X. */
   public static final class RapidTapEngine {
      public static volatile RapidTapEngine ACTIVE;
      private boolean leftHeld;
      private boolean rightHeld;
      private boolean forwardHeld;
      private boolean backwardHeld;
      private boolean leftNewest;
      private boolean rightNewest;
      private boolean forwardNewest;
      private boolean backwardNewest;
      boolean suppressLeft;
      boolean suppressRight;
      boolean suppressForward;
      boolean suppressBackward;

      public void reset() {
         this.leftHeld = false;
         this.rightHeld = false;
         this.forwardHeld = false;
         this.backwardHeld = false;
         this.leftNewest = false;
         this.rightNewest = false;
         this.forwardNewest = false;
         this.backwardNewest = false;
         this.suppressLeft = false;
         this.suppressRight = false;
         this.suppressForward = false;
         this.suppressBackward = false;
      }

      public void frame(Minecraft mc) {
         if (mc.options == null || mc.screen != null || mc.getOverlay() != null || !mc.isWindowActive()) {
            this.reset();
            return;
         }

         boolean left = mc.options.keyLeft.isDown();
         boolean right = mc.options.keyRight.isDown();
         boolean forward = mc.options.keyUp.isDown();
         boolean backward = mc.options.keyDown.isDown();

         boolean leftDown = left && !this.leftHeld;
         boolean rightDown = right && !this.rightHeld;
         if (leftDown != rightDown) {
            this.leftNewest = leftDown;
            this.rightNewest = rightDown;
         }

         boolean forwardDown = forward && !this.forwardHeld;
         boolean backwardDown = backward && !this.backwardHeld;
         if (forwardDown != backwardDown) {
            this.forwardNewest = forwardDown;
            this.backwardNewest = backwardDown;
         }

         this.leftHeld = left;
         this.rightHeld = right;
         this.forwardHeld = forward;
         this.backwardHeld = backward;

         this.suppressLeft = left && right && !this.leftNewest;
         this.suppressRight = left && right && !this.rightNewest;
         this.suppressForward = forward && backward && !this.forwardNewest;
         this.suppressBackward = forward && backward && !this.backwardNewest;
      }
   }

   /** Universal snap tap (last input priority) for the chosen key groups. */
   public static final class SnapTapEngine {
      public static volatile SnapTapEngine ACTIVE;
      private final ModeSetting groups;
      private final List<List<Integer>> stacks = new ArrayList<>();
      final Set<Integer> suppressed = new HashSet<>();
      boolean active;

      public SnapTapEngine(ModeSetting groups) {
         this.groups = groups;
      }

      public void reset() {
         this.active = false;
         this.suppressed.clear();
         for (List<Integer> stack : this.stacks) {
            stack.clear();
         }
      }

      public void frame(Minecraft mc) {
         if (mc.options == null || mc.getWindow() == null || mc.player == null || mc.level == null
               || mc.screen != null || mc.getOverlay() != null || !mc.isWindowActive()) {
            this.reset();
            return;
         }
         this.active = true;
         int[][] groups = this.groups(this.groups.get());
         while (this.stacks.size() < groups.length) {
            this.stacks.add(new ArrayList<>());
         }
         while (this.stacks.size() > groups.length) {
            this.stacks.remove(this.stacks.size() - 1);
         }
         this.suppressed.clear();

         for (int index = 0; index < groups.length; index++) {
            int[] group = groups[index];
            List<Integer> stack = this.stacks.get(index);
            stack.removeIf(code -> !contains(group, code) || !InputConstants.isKeyDown(mc.getWindow(), code));
            for (int code : group) {
               if (InputConstants.isKeyDown(mc.getWindow(), code) && !stack.contains(code)) {
                  stack.add(code);
               }
            }
            for (int held = 0; held < stack.size() - 1; held++) {
               this.suppressed.add(stack.get(held));
            }
         }
      }

      private int[][] groups(String mode) {
         return switch (mode) {
            case "WASD" -> new int[][]{
               {GLFW.GLFW_KEY_A, GLFW.GLFW_KEY_D},
               {GLFW.GLFW_KEY_W, GLFW.GLFW_KEY_S}
            };
            case "A/D" -> new int[][]{{GLFW.GLFW_KEY_A, GLFW.GLFW_KEY_D}};
            case "W/S" -> new int[][]{{GLFW.GLFW_KEY_W, GLFW.GLFW_KEY_S}};
            case "Arrows" -> new int[][]{
               {GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_RIGHT},
               {GLFW.GLFW_KEY_UP, GLFW.GLFW_KEY_DOWN}
            };
            default -> new int[][]{
               {GLFW.GLFW_KEY_A, GLFW.GLFW_KEY_D},
               {GLFW.GLFW_KEY_W, GLFW.GLFW_KEY_S},
               {GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_RIGHT},
               {GLFW.GLFW_KEY_UP, GLFW.GLFW_KEY_DOWN}
            };
         };
      }

      private static boolean contains(int[] group, int code) {
         for (int value : group) {
            if (value == code) {
               return true;
            }
         }
         return false;
      }
   }
}

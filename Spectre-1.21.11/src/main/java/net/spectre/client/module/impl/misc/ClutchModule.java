package net.spectre.client.module.impl.misc;

import net.spectre.client.event.EventHandler;
import net.spectre.client.event.impl.TickEvent;
import net.spectre.client.module.ClientModule;
import net.spectre.client.module.ModuleCategory;
import net.spectre.client.module.setting.BooleanSetting;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult.Success;
import net.minecraft.world.InteractionResult.SwingSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

@Environment(EnvType.CLIENT)
public final class ClutchModule extends ClientModule {
   private static final double FOOT_EPSILON = 0.001;
   private static final double REACH_SQR = 36.0;
   private static final float ROTATION_SPEED = 35.0F;
   private static final float AIM_EPSILON = 3.0F;
   private static final Direction[] SUPPORT_DIRS = {
      Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST
   };
   private final BooleanSetting thirdView = this.addSetting("third-view", new BooleanSetting("3rd View", false));
   private final BooleanSetting lookAtBlock = this.addSetting("look-at-block", new BooleanSetting("Look At Block", true));
   private int originalSlot = -1;
   private int selectedSlot = -1;
   private BlockPos lastPlaced;
   private Candidate candidate;
   private CameraType viewBefore;

   public ClutchModule() {
      super("clutch", "Clutch", "Looks at a block side like a player and places a hotbar block beneath you while falling.", ModuleCategory.MISC);
   }

   @Override
   protected void onEnable() {
      this.resetState();
   }

   @Override
   protected void onDisable() {
      this.restoreSlot();
      this.releaseCamera(Minecraft.getInstance());
      this.resetState();
   }

   @EventHandler
   public void onTick(TickEvent event) {
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer player = mc.player;
      MultiPlayerGameMode gameMode = mc.gameMode;
      if (player == null || mc.level == null || gameMode == null || mc.screen != null
         || player.isSpectator() || player.isDeadOrDying() || player.isPassenger() || player.onGround()) {
         this.restoreSlot();
         this.releaseCamera(mc);
         this.resetState();
         return;
      }

      BlockPos target = BlockPos.containing(player.getX(), player.getBoundingBox().minY - FOOT_EPSILON, player.getZ());
      BlockState targetState = mc.level.getBlockState(target);
      if (!targetState.canBeReplaced()) {
         this.restoreSlot();
         this.releaseCamera(mc);
         this.resetState();
         return;
      }

      Inventory inventory = player.getInventory();
      int slot = this.blockSlot(inventory);
      if (slot == -1) {
         this.restoreSlot();
         this.releaseCamera(mc);
         this.resetState();
         return;
      }

      if (this.originalSlot != -1 && inventory.getSelectedSlot() != this.selectedSlot) {
         this.restoreSlot();
         this.resetState();
      }

      this.enterCamera(mc);

      if (this.lastPlaced != null && this.lastPlaced.equals(target)) {
         return;
      }

      if (slot != inventory.getSelectedSlot()) {
         if (this.originalSlot == -1) {
            this.originalSlot = inventory.getSelectedSlot();
         }

         inventory.setSelectedSlot(slot);
         this.selectedSlot = slot;
      }

      if (!this.candidateValid(mc, target)) {
         this.candidate = this.bestCandidate(mc, target, player);
      }

      if (this.candidate == null) {
         return;
      }

      boolean aligned = true;
      if (this.lookAtBlock.get()) {
         aligned = this.aimAt(player, this.candidate.aim());
      }

      if (!aligned) {
         return;
      }

      BlockHitResult hit = this.confirmedHit(mc, player, this.candidate);
      if (hit == null) {
         return;
      }

      this.lastPlaced = target.immutable();
      ItemStack held = player.getMainHandItem();
      int countBefore = held.getCount();
      if (gameMode.useItemOn(player, InteractionHand.MAIN_HAND, hit) instanceof Success success
         && success.swingSource() == SwingSource.CLIENT) {
         player.swing(InteractionHand.MAIN_HAND);
         if (!held.isEmpty() && (held.getCount() != countBefore || player.hasInfiniteMaterials())) {
            mc.gameRenderer.itemInHandRenderer.itemUsed(InteractionHand.MAIN_HAND);
         }
      }

      this.candidate = null;
   }

   private boolean candidateValid(Minecraft mc, BlockPos target) {
      if (this.candidate == null) {
         return false;
      }

      BlockState state = mc.level.getBlockState(this.candidate.clicked());
      return !state.isAir() && state.isFaceSturdy(mc.level, this.candidate.clicked(), this.candidate.face());
   }

   private Candidate bestCandidate(Minecraft mc, BlockPos target, LocalPlayer player) {
      Vec3 eye = player.getEyePosition();
      Candidate best = null;
      double bestDistance = Double.MAX_VALUE;
      for (Direction direction : SUPPORT_DIRS) {
         BlockPos clicked = target.relative(direction);
         Direction face = direction.getOpposite();
         BlockState state = mc.level.getBlockState(clicked);
         if (!state.isAir() && state.isFaceSturdy(mc.level, clicked, face)) {
            Vec3 aim = Vec3.atCenterOf(clicked).add(
               face.getStepX() * 0.5,
               face.getStepY() * 0.5,
               face.getStepZ() * 0.5
            );
            if (aim.distanceToSqr(eye) <= REACH_SQR) {
               double distance = aim.distanceToSqr(eye);
               if (distance < bestDistance) {
                  bestDistance = distance;
                  best = new Candidate(clicked.immutable(), face, aim);
               }
            }
         }
      }

      return best;
   }

   private boolean aimAt(LocalPlayer player, Vec3 aim) {
      Vec3 eyes = player.getEyePosition();
      double dx = aim.x - eyes.x;
      double dy = aim.y - eyes.y;
      double dz = aim.z - eyes.z;
      double horizontal = Math.sqrt(dx * dx + dz * dz);
      float targetYaw = (float)Math.toDegrees(Math.atan2(-dx, dz));
      float targetPitch = (float)(-Math.toDegrees(Math.atan2(dy, horizontal)));
      player.setYRot(player.getYRot() + Mth.clamp(Mth.wrapDegrees(targetYaw - player.getYRot()), -ROTATION_SPEED, ROTATION_SPEED));
      player.setXRot(Mth.clamp(player.getXRot() + Mth.clamp(targetPitch - player.getXRot(), -ROTATION_SPEED, ROTATION_SPEED), -90.0F, 90.0F));
      return Math.abs(Mth.wrapDegrees(targetYaw - player.getYRot())) <= AIM_EPSILON
         && Math.abs(targetPitch - player.getXRot()) <= AIM_EPSILON;
   }

   private BlockHitResult confirmedHit(Minecraft mc, LocalPlayer player, Candidate candidate) {
      Vec3 eye = player.getEyePosition();
      Vec3 end = eye.add(player.getViewVector(1.0F).scale(Math.sqrt(REACH_SQR)));
      BlockHitResult trace = mc.level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
      if (trace.getType() == HitResult.Type.BLOCK
         && trace.getBlockPos().equals(candidate.clicked())
         && trace.getDirection() == candidate.face()) {
         return trace;
      }

      return new BlockHitResult(candidate.aim(), candidate.face(), candidate.clicked(), false);
   }

   private static int blockSlot(Inventory inventory) {
      int selected = inventory.getSelectedSlot();
      if (isPlaceable(inventory.getItem(selected))) {
         return selected;
      }

      for (int slot = 0; slot < 9; slot++) {
         if (isPlaceable(inventory.getItem(slot))) {
            return slot;
         }
      }

      return -1;
   }

   private static boolean isPlaceable(ItemStack stack) {
      return !stack.isEmpty() && stack.getItem() instanceof BlockItem;
   }

   private void enterCamera(Minecraft mc) {
      if (this.thirdView.get() && this.viewBefore == null && mc.options.getCameraType().isFirstPerson()) {
         this.viewBefore = mc.options.getCameraType();
         mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
      }
   }

   private void releaseCamera(Minecraft mc) {
      if (this.viewBefore != null) {
         if (mc.options.getCameraType() == CameraType.THIRD_PERSON_BACK) {
            mc.options.setCameraType(this.viewBefore);
         }

         this.viewBefore = null;
      }
   }

   private void restoreSlot() {
      Minecraft mc = Minecraft.getInstance();
      if (this.originalSlot != -1 && mc.player != null && mc.screen == null
         && mc.player.getInventory().getSelectedSlot() == this.selectedSlot) {
         mc.player.getInventory().setSelectedSlot(this.originalSlot);
      }
   }

   private void resetState() {
      this.originalSlot = -1;
      this.selectedSlot = -1;
      this.lastPlaced = null;
      this.candidate = null;
   }

   private record Candidate(BlockPos clicked, Direction face, Vec3 aim) {
   }
}

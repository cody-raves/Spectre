package net.spectre.client.module.impl.misc;

import net.spectre.client.event.EventHandler;
import net.spectre.client.event.impl.TickEvent;
import net.spectre.client.module.ClientModule;
import net.spectre.client.module.ModuleCategory;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult.Success;
import net.minecraft.world.InteractionResult.SwingSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

@Environment(EnvType.CLIENT)
public final class ClutchModule extends ClientModule {
   private static final double FOOT_EPSILON = 0.001;
   private static final int MAX_PLACEMENTS_PER_TICK = 1;
   private static final Direction[] NEIGHBORS = {
      Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST
   };
   private int originalSlot = -1;
   private int selectedSlot = -1;
   private BlockPos lastAttempt;
   private boolean wasAirborne;

   public ClutchModule() {
      super("clutch", "Clutch", "Places a hotbar block beneath you while falling or moving over an air gap.", ModuleCategory.MISC);
   }

   @Override
   protected void onEnable() {
      this.resetState();
   }

   @Override
   protected void onDisable() {
      this.restoreSlot();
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
         this.resetState();
         return;
      }

      this.wasAirborne = true;
      BlockPos target = BlockPos.containing(player.getX(), player.getBoundingBox().minY - FOOT_EPSILON, player.getZ());
      BlockState targetState = mc.level.getBlockState(target);
      if (!targetState.canBeReplaced()) {
         this.restoreSlot();
         this.resetState();
         return;
      }

      Inventory inventory = player.getInventory();
      int slot = this.blockSlot(inventory);
      if (slot == -1) {
         this.restoreSlot();
         this.resetState();
         return;
      }

      if (this.originalSlot != -1 && inventory.getSelectedSlot() != this.selectedSlot) {
         this.restoreSlot();
         this.resetState();
      }

      if (this.lastAttempt != null && this.lastAttempt.equals(target)) {
         return;
      }

      if (slot != inventory.getSelectedSlot()) {
         if (this.originalSlot == -1) {
            this.originalSlot = inventory.getSelectedSlot();
         }

         inventory.setSelectedSlot(slot);
         this.selectedSlot = slot;
      }

      BlockHitResult hit = this.placementHit(mc, target, player);
      if (hit == null) {
         return;
      }

      this.lastAttempt = target.immutable();
      ItemStack held = player.getMainHandItem();
      int countBefore = held.getCount();
      if (gameMode.useItemOn(player, InteractionHand.MAIN_HAND, hit) instanceof Success success
         && success.swingSource() == SwingSource.CLIENT) {
         player.swing(InteractionHand.MAIN_HAND);
         if (!held.isEmpty() && (held.getCount() != countBefore || player.hasInfiniteMaterials())) {
            mc.gameRenderer.itemInHandRenderer.itemUsed(InteractionHand.MAIN_HAND);
         }
      }
   }

   private BlockHitResult placementHit(Minecraft mc, BlockPos target, LocalPlayer player) {
      for (Direction direction : NEIGHBORS) {
         BlockPos clicked = target.relative(direction.getOpposite());
         BlockState state = mc.level.getBlockState(clicked);
         if (!state.isAir() && state.isFaceSturdy(mc.level, clicked, direction)) {
            Vec3 location = Vec3.atCenterOf(clicked).add(
               direction.getStepX() * 0.5,
               direction.getStepY() * 0.5,
               direction.getStepZ() * 0.5
            );
            if (location.distanceToSqr(player.getEyePosition()) <= 36.0) {
               return new BlockHitResult(location, direction, clicked, false);
            }
         }
      }

      return null;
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
      this.lastAttempt = null;
      this.wasAirborne = false;
   }
}

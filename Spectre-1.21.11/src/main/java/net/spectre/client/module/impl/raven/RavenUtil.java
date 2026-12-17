package net.spectre.client.module.impl.raven;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.InputConstants.Key;
import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.function.Predicate;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.spectre.client.module.impl.combat.melee.MeleeAttacks;
import net.spectre.client.util.pvp.Rotation;
import net.spectre.client.util.pvp.RotationUtils;
import net.spectre.client.util.pvp.TargetingUtils;
import org.lwjgl.glfw.GLFW;

/** Helpers shared by the Raven module ports. */
@Environment(EnvType.CLIENT)
public final class RavenUtil {
   public static volatile Entity lastTarget;

   private RavenUtil() {
   }

   public static Minecraft mc() {
      return Minecraft.getInstance();
   }

   public static void msg(String text) {
      Minecraft mc = mc();
      if (mc.player != null) {
         mc.player.displayClientMessage(Component.literal(text), false);
      }
   }

   public static boolean holdingSword(LocalPlayer player) {
      return player.getMainHandItem().is(ItemTags.SWORDS);
   }

   public static boolean holdingWeapon(LocalPlayer player) {
      return MeleeAttacks.isMeleeWeapon(player.getMainHandItem());
   }

   public static int findHotbar(LocalPlayer player, Predicate<ItemStack> filter) {
      return findHotbar(player, filter, -1);
   }

   public static int findHotbar(LocalPlayer player, Predicate<ItemStack> filter, int prefer) {
      if (prefer >= 0 && prefer < 9 && filter.test(player.getInventory().getItem(prefer))) {
         return prefer;
      }
      for (int slot = 0; slot < 9; slot++) {
         if (slot != prefer && filter.test(player.getInventory().getItem(slot))) {
            return slot;
         }
      }
      return -1;
   }

   public static boolean swapTo(LocalPlayer player, int slot) {
      if (slot >= 0 && slot < 9) {
         player.getInventory().setSelectedSlot(slot);
         return true;
      }
      return false;
   }

   public static Rotation rotationTo(LocalPlayer player, Entity target) {
      return RotationUtils.fromTo(player.getEyePosition(), target.getBoundingBox().getCenter());
   }

   public static void rotate(LocalPlayer player, Rotation target, float yawFactor, float pitchFactor) {
      float yaw = player.getYRot() + Mth.wrapDegrees(target.yaw() - player.getYRot()) * yawFactor;
      float pitch = Mth.clamp(player.getXRot() + (target.pitch() - player.getXRot()) * pitchFactor, -90.0F, 90.0F);
      player.setYRot(yaw);
      player.setXRot(pitch);
      player.yRotO = yaw;
      player.xRotO = pitch;
   }

   public static boolean inFov(LocalPlayer player, Entity entity, float fov) {
      if (fov >= 360.0F) {
         return true;
      }
      Rotation r = rotationTo(player, entity);
      float diff = Math.abs(Mth.wrapDegrees(r.yaw() - player.getYRot())) + Math.abs(r.pitch() - player.getXRot());
      return diff <= fov * 0.5F;
   }

   public static LivingEntity target(Minecraft mc, double range, float fov) {
      LocalPlayer player = mc.player;
      if (player == null || mc.level == null) {
         return null;
      }
      if (fov < 360.0F) {
         LivingEntity best = null;
         double bestScore = Double.MAX_VALUE;
         for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof LivingEntity living && living != player && living.isAlive() && !living.isDeadOrDying()
               && entity.isAttackable() && !(entity instanceof Player other && other.isSpectator())) {
               double distance = player.distanceTo(entity);
               if (distance <= range && inFov(player, entity, fov)) {
                  Rotation rot = rotationTo(player, entity);
                  double angle = Math.abs(Mth.wrapDegrees(rot.yaw() - player.getYRot())) + Math.abs(rot.pitch() - player.getXRot());
                  double score = angle * 4.0 + distance * distance * 0.01;
                  if (score < bestScore) {
                     bestScore = score;
                     best = living;
                  }
               }
            }
         }
         return best;
      }
      return TargetingUtils.findBestLivingTarget(mc, range, fov, true, 0.0, 0.0);
   }

   public static LivingEntity nearestLiving(Minecraft mc, LocalPlayer self, double range) {
      LivingEntity best = null;
      double bestDistance = range * range;
      if (mc.level == null) {
         return null;
      }
      for (Entity entity : mc.level.entitiesForRendering()) {
         if (entity instanceof LivingEntity living && entity != self && living.isAlive() && !living.isDeadOrDying() && entity.isAttackable()) {
            double distance = entity.distanceToSqr(self);
            if (distance <= bestDistance) {
               bestDistance = distance;
               best = living;
            }
         }
      }
      return best;
   }

   public static boolean attack(LocalPlayer player, Entity target) {
      Minecraft mc = mc();
      if (mc.gameMode == null || target == null || MeleeAttacks.attackedThisTick(player)) {
         return false;
      }
      mc.gameMode.attack(player, target);
      player.swing(InteractionHand.MAIN_HAND);
      return true;
   }

   public static void setKey(KeyMapping mapping, boolean down) {
      if (mapping != null) {
         mapping.setDown(down);
      }
   }

   public static boolean physicalDown(Minecraft mc, KeyMapping mapping) {
      if (mapping.isUnbound()) {
         return false;
      }
      Key key = KeyBindingHelper.getBoundKeyOf(mapping);
      int value = key.getValue();
      if (value < 0) {
         return false;
      }
      return switch (key.getType()) {
         case MOUSE -> GLFW.glfwGetMouseButton(mc.getWindow().handle(), value) == 1;
         case KEYSYM -> InputConstants.isKeyDown(mc.getWindow(), value);
         default -> mapping.isDown();
      };
   }

   public static int rainbow(long offset) {
      float hue = ((System.currentTimeMillis() + offset) % 4000L) / 4000.0F;
      return 0xFF000000 | Color.HSBtoRGB(hue, 1.0F, 1.0F);
   }

   public static int withAlpha(int rgb, int alpha) {
      return (Math.max(0, Math.min(255, alpha)) << 24) | (rgb & 0xFFFFFF);
   }

   public static int bestWeaponSlot(LocalPlayer player) {
      int best = -1;
      double score = 0.0;
      for (int slot = 0; slot < 9; slot++) {
         double value = weaponScore(player.getInventory().getItem(slot));
         if (value > score) {
            score = value;
            best = slot;
         }
      }
      return best;
   }

   public static double weaponScore(ItemStack stack) {
      if (stack.isEmpty()) {
         return 0.0;
      }
      if (stack.is(Items.MACE)) {
         return 20.0;
      }
      if (stack.is(Items.TRIDENT)) {
         return 18.0;
      }
      if (stack.is(ItemTags.SWORDS)) {
         return 10.0 + materialBonus(stack);
      }
      if (stack.is(ItemTags.AXES)) {
         return 9.0 + materialBonus(stack);
      }
      return 0.0;
   }

   public static boolean isArmor(ItemStack stack) {
      return stack.is(ItemTags.HEAD_ARMOR) || stack.is(ItemTags.CHEST_ARMOR) || stack.is(ItemTags.LEG_ARMOR) || stack.is(ItemTags.FOOT_ARMOR);
   }

   public static double armorScore(ItemStack stack) {
      return isArmor(stack) ? 1.0 + materialBonus(stack) : 0.0;
   }

   public static double materialBonus(ItemStack stack) {
      String id = stack.getItem().getDescriptionId();
      if (id.contains("netherite")) {
         return 5.0;
      }
      if (id.contains("diamond")) {
         return 4.0;
      }
      if (id.contains("iron")) {
         return 3.0;
      }
      if (id.contains("chain")) {
         return 2.5;
      }
      if (id.contains("gold")) {
         return 2.0;
      }
      if (id.contains("turtle")) {
         return 2.0;
      }
      return 1.0;
   }

   public static int findBlockSlot(LocalPlayer player) {
      return findHotbar(player, stack -> stack.getItem() instanceof BlockItem && !stack.is(Items.TNT) && !stack.is(Items.SCAFFOLDING));
   }

   public static boolean placeBlock(LocalPlayer player, BlockPos neighbor, Direction face) {
      Minecraft mc = mc();
      if (mc.gameMode == null || mc.level == null) {
         return false;
      }
      if (!(player.getMainHandItem().getItem() instanceof BlockItem)) {
         return false;
      }
      Vec3 hit = new Vec3(neighbor.getX() + 0.5 + face.getStepX() * 0.5, neighbor.getY() + 0.5 + face.getStepY() * 0.5, neighbor.getZ() + 0.5 + face.getStepZ() * 0.5);
      return mc.gameMode.useItemOn(player, InteractionHand.MAIN_HAND, new BlockHitResult(hit, face, neighbor, false)).consumesAction();
   }

   public static boolean useItem(LocalPlayer player) {
      Minecraft mc = mc();
      return mc.gameMode != null && mc.gameMode.useItem(player, InteractionHand.MAIN_HAND).consumesAction();
   }

   public static boolean isAir(Minecraft mc, BlockPos pos) {
      return mc.level == null || mc.level.getBlockState(pos).isAir();
   }

   public static void send(Packet<?> packet) {
      Minecraft mc = mc();
      ClientPacketListener connection = mc.getConnection();
      if (connection != null) {
         connection.send(packet);
      }
   }

   public static void flush(Queue<Packet<?>> queue) {
      Minecraft mc = mc();
      ClientPacketListener connection = mc.getConnection();
      if (connection == null) {
         queue.clear();
         return;
      }
      Packet<?> packet;
      while ((packet = queue.poll()) != null) {
         connection.send(packet);
      }
   }

   public static List<Entity> nearbyEntities(Minecraft mc, LocalPlayer player, double radius) {
      List<Entity> list = new ArrayList<>();
      if (mc.level == null) {
         return list;
      }
      double radiusSq = radius * radius;
      for (Entity entity : mc.level.entitiesForRendering()) {
         if (entity != player && entity.distanceToSqr(player) <= radiusSq) {
            list.add(entity);
         }
      }
      return list;
   }

   public static LocalPlayer localPlayer() {
      return mc().player;
   }
}

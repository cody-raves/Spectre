package net.spectre.client.module.impl.raven;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundMoveEntityPacket;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundSwingPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.spectre.client.module.ClientModule;
import net.spectre.client.module.ModuleCategory;
import net.spectre.client.module.setting.BooleanSetting;
import net.spectre.client.module.setting.ModeSetting;
import net.spectre.client.module.setting.NumberSetting;

/** Player modules ported from Raven B++. */
@Environment(EnvType.CLIENT)
public final class RavenPlayerModules {
   private RavenPlayerModules() {
   }

   private static RavenModule m(String id, String name, String description) {
      return new RavenModule("raven-" + id, "Raven " + name, description, ModuleCategory.RAVEN_PLAYER);
   }

   private static long now() {
      return System.currentTimeMillis();
   }

   private static long delay(int min, int max) {
      int lo = Math.min(min, max);
      int hi = Math.max(min, max);
      return lo == hi ? lo : ThreadLocalRandom.current().nextInt(lo, hi + 1);
   }

   private static boolean isFood(LocalPlayer player, ItemStack stack) {
      if (stack.isEmpty() || stack.get(DataComponents.FOOD) == null) {
         return false;
      }
      if (stack.is(Items.ROTTEN_FLESH) || stack.is(Items.SPIDER_EYE) || stack.is(Items.POISONOUS_POTATO) || stack.is(Items.PUFFERFISH)) {
         return false;
      }
      return player.canEat(stack.get(DataComponents.FOOD).canAlwaysEat());
   }

   private static void invClick(Minecraft mc, int menuSlot, int button, ClickType type) {
      if (mc.player != null && mc.gameMode != null) {
         mc.gameMode.handleInventoryMouseClick(mc.player.inventoryMenu.containerId, menuSlot, button, type, mc.player);
      }
   }

   private static Direction facing(LocalPlayer player) {
      Vec3 look = Vec3.directionFromRotation(0.0F, player.getYRot());
      if (Math.abs(look.x) > Math.abs(look.z)) {
         return look.x > 0.0 ? Direction.EAST : Direction.WEST;
      }
      return look.z > 0.0 ? Direction.SOUTH : Direction.NORTH;
   }

   public static java.util.List<ClientModule> create() {
      return java.util.List.of(
         antiAfk(), autoArmour(), autoEat(), autoJump(), autoPlace(), autoPot(), autoTool(), bedAura(), blink(),
         bridgeAssist(), chestAura(), chestStealer(), fallSpeed(), fastBreak(), fastPlace(), freecam(), noFall(),
         parkour(), rightClicker(), safeWalk()
      );
   }

   private static RavenModule antiAfk() {
      RavenModule m = m("anti-afk", "AntiAFK", "Performs an action when you are idle.");
      NumberSetting delaySec = m.num("delay", "Delay (s)", 30.0F, 5.0F, 300.0F);
      ModeSetting action = m.mode("action", "Action", "Jump", "Jump", "Forward", "Backward", "Strafe");
      BooleanSetting rotate = m.bool("rotate", "Rotate", true);
      long[] next = {now() + delaySec.getInt() * 1000L};
      long[] releaseAt = {0L};
      String[] current = {""};
      return m.onTick(ev -> {
         Minecraft mc = RavenUtil.mc();
         if (mc.player == null) {
            return;
         }
         if (releaseAt[0] > 0L) {
            if (now() >= releaseAt[0]) {
               mc.options.keyJump.setDown(false);
               mc.options.keyUp.setDown(false);
               mc.options.keyDown.setDown(false);
               mc.options.keyLeft.setDown(false);
               mc.options.keyRight.setDown(false);
               releaseAt[0] = 0L;
            }
            return;
         }
         if (now() < next[0]) {
            return;
         }
         current[0] = action.get();
         switch (current[0]) {
            case "Forward" -> mc.options.keyUp.setDown(true);
            case "Backward" -> mc.options.keyDown.setDown(true);
            case "Strafe" -> (mc.player.tickCount % 2 == 0 ? mc.options.keyLeft : mc.options.keyRight).setDown(true);
            default -> mc.options.keyJump.setDown(true);
         }
         if (rotate.get()) {
            mc.player.setYRot(mc.player.getYRot() + (mc.player.tickCount % 2 == 0 ? 15.0F : -15.0F));
         }
         releaseAt[0] = now() + 500L;
         next[0] = now() + delaySec.getInt() * 1000L;
      }).whenDisabled(() -> {
         Minecraft mc = RavenUtil.mc();
         mc.options.keyJump.setDown(false);
         mc.options.keyUp.setDown(false);
         mc.options.keyDown.setDown(false);
         mc.options.keyLeft.setDown(false);
         mc.options.keyRight.setDown(false);
      });
   }

   private static RavenModule autoArmour() {
      RavenModule m = m("auto-armour", "AutoArmour", "Equips the best armor from your inventory.");
      NumberSetting openMin = m.num("open-min", "Open delay min", 250.0F, 0.0F, 1000.0F);
      NumberSetting openMax = m.num("open-max", "Open delay max", 450.0F, 0.0F, 1000.0F);
      NumberSetting delayMin = m.num("delay-min", "Delay min", 150.0F, 0.0F, 1000.0F);
      NumberSetting delayMax = m.num("delay-max", "Delay max", 250.0F, 0.0F, 1000.0F);
      BooleanSetting dropWorse = m.bool("drop-worse", "Drop Worse", true);
      BooleanSetting invOpen = m.bool("inv-open", "Inv Open", true);
      long[] next = {0L};
      return m.onTick(ev -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer player = mc.player;
         if (player == null || mc.screen == null || invOpen.get() && !(mc.screen instanceof InventoryScreen)) {
            return;
         }
         if (now() < next[0]) {
            return;
         }
         int[] bestSlots = {-1, -1, -1, -1};
         double[] bestScores = {0.0, 0.0, 0.0, 0.0};
         for (int slot = 9; slot < 45; slot++) {
            ItemStack stack = player.inventoryMenu.getSlot(slot).getItem();
            if (RavenUtil.isArmor(stack)) {
               int type = stack.is(ItemTags.HEAD_ARMOR) ? 0 : stack.is(ItemTags.CHEST_ARMOR) ? 1 : stack.is(ItemTags.LEG_ARMOR) ? 2 : 3;
               double score = RavenUtil.armorScore(stack);
               if (score > bestScores[type]) {
                  bestScores[type] = score;
                  bestSlots[type] = slot;
               }
            }
         }
         for (int type = 0; type < 4; type++) {
            if (bestSlots[type] < 0) {
               continue;
            }
            ItemStack worn = player.inventoryMenu.getSlot(5 + type).getItem();
            double wornScore = RavenUtil.armorScore(worn);
            if (bestScores[type] > wornScore) {
               invClick(mc, bestSlots[type], type + 1, ClickType.SWAP);
               next[0] = now() + delay(delayMin.getInt(), delayMax.getInt());
               return;
            }
            if (dropWorse.get() && wornScore > 0.0 && bestSlots[type] == -1) {
               invClick(mc, 5 + type, 1, ClickType.THROW);
               next[0] = now() + delay(delayMin.getInt(), delayMax.getInt());
               return;
            }
         }
      });
   }

   private static RavenModule autoEat() {
      RavenModule m = m("auto-eat", "AutoEat", "Eats food when health or hunger is low.");
      NumberSetting health = m.num("health", "Health Threshold", 10.0F, 0.0F, 20.0F, 0.5F);
      NumberSetting hunger = m.num("hunger", "Hunger Threshold", 14.0F, 0.0F, 20.0F);
      BooleanSetting preferGapples = m.bool("prefer-gapples", "Prefer Gapples", false);
      BooleanSetting preferGolden = m.bool("prefer-golden", "Prefer Golden Foods", false);
      BooleanSetting checkInv = m.bool("check-inventory", "Check Inventory", false);
      int[] previous = {-1};
      boolean[] eating = {false};
      return m.onTick(ev -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer player = mc.player;
         if (player == null || mc.level == null || mc.screen != null || player.isUsingItem()) {
            return;
         }
         boolean need = player.getHealth() <= health.get() || player.getFoodData().getFoodLevel() <= hunger.getInt();
         if (!need) {
            if (eating[0]) {
               eating[0] = false;
               mc.options.keyUse.setDown(false);
               if (previous[0] >= 0) {
                  RavenUtil.swapTo(player, previous[0]);
               }
            }
            return;
         }
         int slot = RavenUtil.findHotbar(player, stack -> isFood(player, stack)
            && (!preferGapples.get() || stack.is(Items.GOLDEN_APPLE) || stack.is(Items.ENCHANTED_GOLDEN_APPLE))
            && (!preferGolden.get() || stack.is(Items.GOLDEN_APPLE) || stack.is(Items.ENCHANTED_GOLDEN_APPLE) || stack.is(Items.GOLDEN_CARROT)));
         if (slot < 0) {
            return;
         }
         if (!eating[0]) {
            previous[0] = player.getInventory().getSelectedSlot();
            eating[0] = true;
         }
         RavenUtil.swapTo(player, slot);
         mc.options.keyUse.setDown(true);
      }).whenDisabled(() -> {
         Minecraft mc = RavenUtil.mc();
         mc.options.keyUse.setDown(false);
         if (mc.player != null && previous[0] >= 0) {
            RavenUtil.swapTo(mc.player, previous[0]);
         }
      });
   }

   private static RavenModule autoJump() {
      RavenModule m = m("auto-jump", "AutoJump", "Jumps automatically while moving.");
      BooleanSetting cancelShift = m.bool("cancel-shift", "Cancel when shifting", true);
      return m.onTick(ev -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer player = mc.player;
         if (player != null && player.onGround() && !(cancelShift.get() && mc.options.keyShift.isDown()) && (player.zza != 0.0F || player.xxa != 0.0F)) {
            player.jumpFromGround();
         }
      });
   }

   private static RavenModule autoPlace() {
      RavenModule m = m("auto-place", "AutoPlace", "Places blocks faster.");
      NumberSetting frameDelay = m.num("frame-delay", "Frame delay", 0.0F, 0.0F, 10.0F, 0.5F);
      BooleanSetting holdRight = m.bool("hold-right", "Hold right", true);
      long[] next = {0L};
      return m.onTick(ev -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer player = mc.player;
         if (player == null || mc.level == null || mc.screen != null || now() < next[0]) {
            return;
         }
         if (holdRight.get() && !mc.options.keyUse.isDown()) {
            return;
         }
         if (mc.hitResult instanceof BlockHitResult hit && !mc.level.getBlockState(hit.getBlockPos()).isAir()) {
            int slot = RavenUtil.findBlockSlot(player);
            if (slot >= 0) {
               RavenUtil.swapTo(player, slot);
               if (RavenUtil.placeBlock(player, hit.getBlockPos(), hit.getDirection())) {
                  next[0] = now() + 50L + (long)(frameDelay.get() * 10.0F);
               }
            }
         }
      });
   }

   private static RavenModule autoPot() {
      RavenModule m = m("auto-pot", "AutoPot", "Throws a healing potion when health is low.");
      NumberSetting healthPct = m.num("health-pct", "Health %", 60.0F, 0.0F, 100.0F);
      NumberSetting delayMs = m.num("delay", "Delay (ms)", 500.0F, 0.0F, 2000.0F);
      BooleanSetting healOnly = m.bool("heal-only", "Heal only", true);
      long[] next = {0L};
      int[] restore = {-1};
      int[] restoreAt = {0};
      return m.onTick(ev -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer player = mc.player;
         if (player == null || mc.level == null || mc.screen != null) {
            return;
         }
         if (restore[0] >= 0 && (int)(now() / 50L) >= restoreAt[0]) {
            RavenUtil.swapTo(player, restore[0]);
            restore[0] = -1;
         }
         if (now() < next[0] || player.getHealth() / player.getMaxHealth() * 100.0F > healthPct.get()) {
            return;
         }
         int slot = RavenUtil.findHotbar(player, stack -> stack.is(Items.SPLASH_POTION)
            && (!healOnly.get() || (!stack.getHoverName().getString().toLowerCase().contains("harm") && !stack.getHoverName().getString().toLowerCase().contains("poison"))));
         if (slot < 0) {
            return;
         }
         restore[0] = player.getInventory().getSelectedSlot();
         restoreAt[0] = (int)(now() / 50L) + 2;
         RavenUtil.swapTo(player, slot);
         player.setXRot(90.0F);
         player.xRotO = 90.0F;
         RavenUtil.useItem(player);
         next[0] = now() + Math.max(50L, (long)delayMs.getInt());
      });
   }

   private static RavenModule autoTool() {
      RavenModule m = m("auto-tool", "AutoTool", "Switches to the best tool while mining.");
      BooleanSetting hotkeyBack = m.bool("hotkey-back", "Hotkey back", true);
      NumberSetting delayMin = m.num("delay-min", "Max delay min", 0.0F, 0.0F, 500.0F);
      NumberSetting delayMax = m.num("delay-max", "Max delay max", 100.0F, 0.0F, 500.0F);
      int[] origin = {-1};
      long[] restoreAt = {0L};
      return m.onTick(ev -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer player = mc.player;
         if (player == null || mc.level == null) {
            return;
         }
         if (mc.screen == null && mc.options.keyAttack.isDown() && mc.hitResult instanceof BlockHitResult hit && !mc.level.getBlockState(hit.getBlockPos()).isAir()) {
            var state = mc.level.getBlockState(hit.getBlockPos());
            int selected = player.getInventory().getSelectedSlot();
            int best = selected;
            float bestSpeed = player.getInventory().getItem(selected).getDestroySpeed(state);
            for (int slot = 0; slot < 9; slot++) {
               float speed = player.getInventory().getItem(slot).getDestroySpeed(state);
               if (speed > bestSpeed) {
                  bestSpeed = speed;
                  best = slot;
               }
            }
            if (best != selected) {
               if (origin[0] < 0) {
                  origin[0] = selected;
               }
               RavenUtil.swapTo(player, best);
            }
            restoreAt[0] = now() + delay(delayMin.getInt(), delayMax.getInt());
            return;
         }
         if (origin[0] >= 0 && now() >= restoreAt[0]) {
            if (hotkeyBack.get()) {
               RavenUtil.swapTo(player, origin[0]);
            }
            origin[0] = -1;
         }
      });
   }

   private static RavenModule bedAura() {
      RavenModule m = m("bed-aura", "BedAura", "Right clicks nearby beds.");
      NumberSetting range = m.num("range", "Range", 4.0F, 1.0F, 6.0F, 0.5F);
      long[] next = {0L};
      return m.onTick(ev -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer player = mc.player;
         if (player == null || mc.level == null || mc.gameMode == null || mc.screen != null || now() < next[0]) {
            return;
         }
         int r = (int)Math.ceil(range.get());
         BlockPos origin = player.blockPosition();
         for (int x = -r; x <= r; x++) {
            for (int y = -1; y <= 1; y++) {
               for (int z = -r; z <= r; z++) {
                  BlockPos pos = origin.offset(x, y, z);
                  if (mc.level.getBlockState(pos).is(BlockTags.BEDS)) {
                     Vec3 hit = new Vec3(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
                     mc.gameMode.useItemOn(player, InteractionHand.MAIN_HAND, new BlockHitResult(hit, Direction.UP, pos, false));
                     next[0] = now() + 250L;
                     return;
                  }
               }
            }
         }
      });
   }

   private static RavenModule blink() {
      RavenModule m = m("blink-player", "Blink", "Delays your outgoing packets.");
      ModeSetting mode = m.mode("mode", "Mode", "NORMAL", "NORMAL", "MOVEMENT", "COMBAT", "SMART");
      BooleanSetting onlyMovement = m.bool("only-movement", "Only Movement", false);
      BooleanSetting onlyAttacks = m.bool("only-attacks", "Only Attacks", false);
      BooleanSetting autoRelease = m.bool("auto-release", "Auto Release", false);
      BooleanSetting showInfo = m.bool("show-info", "Show Info", true);
      NumberSetting maxPackets = m.num("max-packets", "Max Packets", 100.0F, 10.0F, 500.0F, 10.0F);
      NumberSetting releaseDelay = m.num("release-delay", "Release Delay (ms)", 100.0F, 0.0F, 1000.0F, 50.0F);
      NumberSetting packetLimit = m.num("packet-limit", "Packet Limit", 200.0F, 50.0F, 1000.0F, 50.0F);
      Queue<Packet<?>> packets = new ConcurrentLinkedQueue<>();
      boolean[] flushing = {false};
      long[] lastRelease = {0L};
      Runnable flush = () -> {
         flushing[0] = true;
         RavenUtil.flush(packets);
         flushing[0] = false;
         lastRelease[0] = now();
      };
      return m.onPacketSend(ev -> {
         if (flushing[0] || packets.size() >= packetLimit.getInt()) {
            flush.run();
            return;
         }
         if (!shouldBufferBlink(ev.packet, mode.get(), onlyMovement.get(), onlyAttacks.get())) {
            return;
         }
         ev.setCancelled(true);
         packets.add(ev.packet);
         if (autoRelease.get() && packets.size() >= maxPackets.getInt()) {
            flush.run();
         }
      }).onTick(ev -> {
         if (autoRelease.get() && !packets.isEmpty() && now() - lastRelease[0] >= releaseDelay.getInt()) {
            flush.run();
         }
      }).onRender2D(ev -> {
         if (showInfo.get() && RavenUtil.mc().font != null) {
            int color = packets.size() > maxPackets.getInt() * 0.8 ? 0xFFFF0000 : 0xFF00FF00;
            ev.graphics.drawString(RavenUtil.mc().font, "Blink: " + packets.size() + " packets", 5, ev.graphics.guiHeight() - 30, color, true);
         }
      }).whenDisabled(flush);
   }

   private static boolean shouldBufferBlink(Packet<?> packet, String mode, boolean onlyMovement, boolean onlyAttacks) {
      if (onlyMovement && !(packet instanceof ServerboundMovePlayerPacket)) {
         return false;
      }
      if (onlyAttacks && !(packet instanceof ServerboundInteractPacket || packet instanceof ServerboundSwingPacket || packet instanceof ServerboundUseItemPacket || packet instanceof ServerboundUseItemOnPacket)) {
         return false;
      }
      return switch (mode) {
         case "MOVEMENT" -> packet instanceof ServerboundMovePlayerPacket;
         case "COMBAT" -> packet instanceof ServerboundInteractPacket || packet instanceof ServerboundSwingPacket || packet instanceof ServerboundUseItemPacket || packet instanceof ServerboundUseItemOnPacket;
         default -> true;
      };
   }

   private static RavenModule bridgeAssist() {
      RavenModule m = m("bridge-assist", "Bridge Assist", "Assists with bridging by placing blocks ahead.");
      NumberSetting waitMs = m.num("wait", "Wait time (ms)", 100.0F, 0.0F, 500.0F);
      BooleanSetting onlySneaking = m.bool("only-sneaking", "Work only when sneaking", false);
      NumberSetting range = m.num("assist-range", "Assist range", 1.0F, 0.5F, 4.0F, 0.1F);
      long[] next = {0L};
      return m.onTick(ev -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer player = mc.player;
         if (player == null || mc.level == null || mc.gameMode == null || mc.screen != null || now() < next[0]) {
            return;
         }
         if (onlySneaking.get() && !mc.options.keyShift.isDown()) {
            return;
         }
         if (!player.onGround()) {
            return;
         }
         BlockPos below = player.blockPosition().below();
         if (mc.level.getBlockState(below).isAir()) {
            return;
         }
         Direction dir = facing(player);
         BlockPos front = below.relative(dir);
         if (!mc.level.getBlockState(front).isAir()) {
            return;
         }
         int slot = RavenUtil.findBlockSlot(player);
         if (slot < 0) {
            return;
         }
         RavenUtil.swapTo(player, slot);
         Vec3 hit = new Vec3(below.getX() + 0.5 + dir.getStepX() * 0.45, below.getY() + 1.0, below.getZ() + 0.5 + dir.getStepZ() * 0.45);
         mc.gameMode.useItemOn(player, InteractionHand.MAIN_HAND, new BlockHitResult(hit, Direction.UP, below, false));
         player.swing(InteractionHand.MAIN_HAND);
         next[0] = now() + Math.max(50L, (long)waitMs.getInt());
      });
   }

   private static RavenModule chestAura() {
      RavenModule m = m("chest-aura", "ChestAura", "Opens nearby chests.");
      NumberSetting range = m.num("range", "Range", 4.0F, 1.0F, 6.0F, 0.5F);
      BooleanSetting chests = m.bool("chests", "Chest", true);
      BooleanSetting ender = m.bool("ender-chests", "Ender chest", true);
      long[] next = {0L};
      return m.onTick(ev -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer player = mc.player;
         if (player == null || mc.level == null || mc.gameMode == null || mc.screen != null || now() < next[0]) {
            return;
         }
         int r = (int)Math.ceil(range.get());
         BlockPos origin = player.blockPosition();
         for (int x = -r; x <= r; x++) {
            for (int y = -1; y <= 1; y++) {
               for (int z = -r; z <= r; z++) {
                  BlockPos pos = origin.offset(x, y, z);
                  var state = mc.level.getBlockState(pos);
                  boolean match = (chests.get() && (state.is(Blocks.CHEST) || state.is(Blocks.TRAPPED_CHEST))) || (ender.get() && state.is(Blocks.ENDER_CHEST));
                  if (match) {
                     Vec3 hit = new Vec3(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
                     mc.gameMode.useItemOn(player, InteractionHand.MAIN_HAND, new BlockHitResult(hit, Direction.UP, pos, false));
                     next[0] = now() + 300L;
                     return;
                  }
               }
            }
         }
      });
   }

   private static RavenModule chestStealer() {
      RavenModule m = m("chest-stealer", "ChestStealer", "Takes every item from open containers.");
      NumberSetting openMin = m.num("open-min", "Open delay min", 50.0F, 0.0F, 1000.0F);
      NumberSetting openMax = m.num("open-max", "Open delay max", 150.0F, 0.0F, 1000.0F);
      NumberSetting delayMin = m.num("delay-min", "Delay min", 50.0F, 0.0F, 1000.0F);
      NumberSetting delayMax = m.num("delay-max", "Delay max", 100.0F, 0.0F, 1000.0F);
      BooleanSetting autoClose = m.bool("auto-close", "Auto Close", true);
      NumberSetting closeMin = m.num("close-min", "Close delay min", 100.0F, 0.0F, 1000.0F);
      NumberSetting closeMax = m.num("close-max", "Close delay max", 200.0F, 0.0F, 1000.0F);
      long[] next = {0L};
      int[] index = {0};
      long[] closeAt = {-1L};
      return m.onTick(ev -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer player = mc.player;
         if (player == null || mc.gameMode == null) {
            return;
         }
         if (closeAt[0] > 0L) {
            if (now() >= closeAt[0]) {
               mc.setScreen(null);
               closeAt[0] = -1L;
            }
            return;
         }
         if (!(mc.screen instanceof AbstractContainerScreen<?> screen)) {
            index[0] = 0;
            next[0] = now() + delay(openMin.getInt(), openMax.getInt());
            return;
         }
         int containerId = screen.getMenu().containerId;
         if (containerId == 0 || now() < next[0]) {
            return;
         }
         int chestSlots = screen.getMenu().slots.size() - 36;
         if (chestSlots <= 0) {
            return;
         }
         while (index[0] < chestSlots && screen.getMenu().getSlot(index[0]).getItem().isEmpty()) {
            index[0]++;
         }
         if (index[0] >= chestSlots) {
            if (autoClose.get()) {
               closeAt[0] = now() + delay(closeMin.getInt(), closeMax.getInt());
            }
            return;
         }
         mc.gameMode.handleInventoryMouseClick(containerId, index[0], 0, ClickType.QUICK_MOVE, player);
         index[0]++;
         next[0] = now() + delay(delayMin.getInt(), delayMax.getInt());
      });
   }

   private static RavenModule fallSpeed() {
      RavenModule m = m("fall-speed", "FallSpeed", "Makes you fall faster.");
      NumberSetting motion = m.num("motion", "Motion", 3.92F, 0.0F, 10.0F, 0.01F);
      BooleanSetting disableXZ = m.bool("disable-xz", "Disable XZ motion", false);
      return m.onTick(ev -> {
         LocalPlayer player = RavenUtil.mc().player;
         if (player != null && !player.onGround() && !player.getAbilities().flying) {
            Vec3 v = player.getDeltaMovement();
            player.setDeltaMovement(disableXZ.get() ? 0.0 : v.x, -Math.abs(motion.get()), disableXZ.get() ? 0.0 : v.z);
         }
      });
   }

   private static RavenModule fastBreak() {
      RavenModule m = m("fast-break", "FastBreak", "Breaks blocks faster.");
      ModeSetting mode = m.mode("mode", "Mode", "Vanilla", "Vanilla", "Packet");
      NumberSetting breakSpeed = m.num("break-speed", "Break Speed", 2.0F, 1.0F, 10.0F, 0.5F);
      NumberSetting breakDelay = m.num("break-delay", "Break Delay (ms)", 0.0F, 0.0F, 500.0F);
      NumberSetting range = m.num("range", "Range", 4.5F, 1.0F, 6.0F, 0.1F);
      long[] next = {0L};
      return m.onTick(ev -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer player = mc.player;
         if (player == null || mc.level == null || mc.gameMode == null || mc.screen != null || now() < next[0]) {
            return;
         }
         if (!mc.options.keyAttack.isDown() || !(mc.hitResult instanceof BlockHitResult hit)) {
            return;
         }
         var state = mc.level.getBlockState(hit.getBlockPos());
         if (state.isAir() || player.getEyePosition().distanceToSqr(Vec3.atCenterOf(hit.getBlockPos())) > range.get() * range.get()) {
            return;
         }
         int extra = Math.max(1, (int)Math.ceil(breakSpeed.get()));
         for (int i = 0; i < extra; i++) {
            mc.gameMode.continueDestroyBlock(hit.getBlockPos(), hit.getDirection());
         }
         player.swing(InteractionHand.MAIN_HAND);
         next[0] = now() + (long)breakDelay.getInt();
      });
   }

   private static RavenModule fastPlace() {
      RavenModule m = m("fast-place", "FastPlace", "Places blocks and projectiles faster.");
      NumberSetting delay = m.num("delay", "Delay", 0.0F, 0.0F, 4.0F);
      BooleanSetting blocksOnly = m.bool("blocks-only", "Blocks only", true);
      BooleanSetting projSeparate = m.bool("proj-separate", "Separate Projectile Delay", true);
      NumberSetting projDelay = m.num("proj-delay", "Projectile Delay", 2.0F, 0.0F, 4.0F);
      long[] next = {0L};
      return m.onTick(ev -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer player = mc.player;
         if (player == null || mc.level == null || mc.gameMode == null || mc.screen != null || !mc.options.keyUse.isDown() || now() < next[0]) {
            return;
         }
         ItemStack held = player.getMainHandItem();
         boolean projectile = held.is(Items.SNOWBALL) || held.is(Items.EGG) || held.is(Items.EXPERIENCE_BOTTLE) || held.is(Items.ENDER_PEARL);
         if (blocksOnly.get() && !(held.getItem() instanceof BlockItem) && !(projSeparate.get() && projectile)) {
            return;
         }
         if (mc.hitResult instanceof BlockHitResult hit) {
            mc.gameMode.useItemOn(player, InteractionHand.MAIN_HAND, hit);
         } else {
            RavenUtil.useItem(player);
         }
         player.swing(InteractionHand.MAIN_HAND);
         long ticks = (long)(projectile && projSeparate.get() ? projDelay.get() : delay.get());
         next[0] = now() + Math.max(25L, ticks * 50L);
      });
   }

   private static RavenModule freecam() {
      RavenModule m = m("freecam", "Freecam", "Lets you fly freely through blocks.");
      NumberSetting speed = m.num("speed", "Speed", 1.0F, 0.1F, 5.0F, 0.05F);
      BooleanSetting disableOnDamage = m.bool("disable-on-damage", "Disable on damage", true);
      float[] lastHealth = {20.0F};
      return m.persistent(false).onTick(ev -> {
         LocalPlayer player = RavenUtil.mc().player;
         if (player == null || player.isSpectator()) {
            return;
         }
         if (disableOnDamage.get() && player.getHealth() < lastHealth[0]) {
            m.stop();
            return;
         }
         lastHealth[0] = player.getHealth();
         var abilities = player.getAbilities();
         abilities.mayfly = true;
         abilities.flying = true;
         abilities.setFlyingSpeed(0.05F * speed.get());
         player.noPhysics = true;
      }).whenDisabled(() -> {
         LocalPlayer player = RavenUtil.mc().player;
         if (player != null && !player.isSpectator()) {
            var abilities = player.getAbilities();
            abilities.flying = false;
            abilities.setFlyingSpeed(0.05F);
            if (!abilities.instabuild) {
               abilities.mayfly = false;
            }
            player.noPhysics = false;
         }
      });
   }

   private static RavenModule noFall() {
      RavenModule m = m("no-fall", "NoFall", "Prevents fall damage.");
      ModeSetting mode = m.mode("mode", "Mode", "Spoof", "Spoof", "HypixelSpoof", "Verus", "Packet", "Matrix", "Spartan", "AAC", "Vulcan");
      BooleanSetting onlyOnDamage = m.bool("only-on-damage", "Only on Damage", false);
      BooleanSetting smart = m.bool("smart", "Smart Mode", true);
      BooleanSetting debug = m.bool("debug", "Debug Mode", false);
      NumberSetting fallDistance = m.num("fall-distance", "Fall Distance", 2.5F, 1.0F, 10.0F, 0.5F);
      NumberSetting minHeight = m.num("min-height", "Min Height", 3.0F, 1.0F, 20.0F);
      NumberSetting maxDamage = m.num("max-damage", "Max Damage", 4.0F, 1.0F, 20.0F);
      NumberSetting packetDelay = m.num("packet-delay", "Packet Delay", 100.0F, 0.0F, 500.0F, 10.0F);
      long[] lastPacket = {0L};
      return m.onPacketSend(ev -> {
         LocalPlayer player = RavenUtil.mc().player;
         if (player == null || !(ev.packet instanceof ServerboundMovePlayerPacket move) || move.isOnGround()) {
            return;
         }
         if (player.fallDistance <= fallDistance.get() || onlyOnDamage.get() && player.fallDistance <= maxDamage.get()) {
            return;
         }
         if (mode.is("Packet") && now() - lastPacket[0] < packetDelay.getInt()) {
            return;
         }
         lastPacket[0] = now();
         if (!mode.is("Matrix") && !mode.is("AAC")) {
            ev.setCancelled(true);
            if (move.hasRotation()) {
               RavenUtil.send(new ServerboundMovePlayerPacket.PosRot(player.getX(), player.getY(), player.getZ(), move.getYRot(0.0F), move.getXRot(0.0F), true, player.horizontalCollision));
            } else {
               RavenUtil.send(new ServerboundMovePlayerPacket.Pos(player.getX(), player.getY(), player.getZ(), true, player.horizontalCollision));
            }
         }
      }).onTick(ev -> {
         LocalPlayer player = RavenUtil.mc().player;
         if (player == null) {
            return;
         }
         if (player.fallDistance > fallDistance.get() && (mode.is("Matrix") || mode.is("AAC") || mode.is("HypixelSpoof") || mode.is("Verus") || mode.is("Vulcan"))) {
            Vec3 v = player.getDeltaMovement();
            player.setDeltaMovement(v.x, Math.max(v.y, mode.is("AAC") ? -0.3 : -0.5), v.z);
            if (player.fallDistance > maxDamage.get() * 3.0F) {
               player.fallDistance = 0.0F;
            }
         }
         if (debug.get() && player.tickCount % 20 == 0) {
            RavenUtil.msg(String.format("FallDist: %.2f, OnGround: %s, MotionY: %.3f", player.fallDistance, player.onGround(), player.getDeltaMovement().y));
         }
      });
   }

   private static RavenModule parkour() {
      RavenModule m = m("parkour", "Parkour", "Jumps at block edges while moving.");
      long[] next = {0L};
      return m.onTick(ev -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer player = mc.player;
         if (player == null || mc.level == null || now() < next[0] || !player.onGround() || (player.zza == 0.0F && player.xxa == 0.0F)) {
            return;
         }
         BlockPos ahead = player.blockPosition().relative(facing(player));
         if (mc.level.getBlockState(ahead).isAir() && mc.level.getBlockState(ahead.below()).isAir()) {
            player.jumpFromGround();
            next[0] = now() + 250L;
         }
      });
   }

   private static RavenModule rightClicker() {
      RavenModule m = m("right-clicker", "Right Clicker", "Automatically right clicks at a set CPS.");
      NumberSetting minCps = m.num("min-cps", "RightCPS min", 8.0F, 1.0F, 20.0F, 1.0F);
      NumberSetting maxCps = m.num("max-cps", "RightCPS max", 12.0F, 1.0F, 20.0F, 1.0F);
      NumberSetting jitter = m.num("jitter", "Jitter right", 0.0F, 0.0F, 10.0F);
      NumberSetting rightDelay = m.num("right-delay", "Rightclick delay (ms)", 100.0F, 0.0F, 500.0F);
      BooleanSetting noSword = m.bool("no-sword", "Don't rightclick sword", true);
      BooleanSetting ignoreRods = m.bool("ignore-rods", "Ignore rods", true);
      BooleanSetting blocksOnly = m.bool("blocks-only", "Only rightclick with blocks", false);
      BooleanSetting fastPlace = m.bool("fast-place", "Prefer fast place", false);
      BooleanSetting allowEat = m.bool("allow-eat", "Allow eat & drink", true);
      BooleanSetting allowBow = m.bool("allow-bow", "Allow bow", true);
      long[] next = {0L};
      return m.onTick(ev -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer player = mc.player;
         if (player == null || mc.screen != null || now() < next[0]) {
            return;
         }
         ItemStack held = player.getMainHandItem();
         if (noSword.get() && held.is(ItemTags.SWORDS)) {
            return;
         }
         if (ignoreRods.get() && held.is(Items.FISHING_ROD)) {
            return;
         }
         if (blocksOnly.get() && !(held.getItem() instanceof BlockItem)) {
            return;
         }
         if (allowEat.get() && held.get(DataComponents.FOOD) != null && player.getFoodData().getFoodLevel() <= 14) {
            return;
         }
         if (!allowBow.get() && held.getItem() instanceof BowItem) {
            return;
         }
         KeyMapping.click(KeyBindingHelper.getBoundKeyOf(mc.options.keyUse));
         int cps = (int)delay(minCps.getInt(), maxCps.getInt());
         long interval = Math.max(Math.max(25L, rightDelay.getInt()), 1000L / Math.max(1, cps));
         if (jitter.get() > 0.0F) {
            interval += (long)(ThreadLocalRandom.current().nextDouble(-1.0, 1.0) * jitter.get() * 10.0);
         }
         next[0] = now() + Math.max(25L, interval);
      });
   }

   private static RavenModule safeWalk() {
      RavenModule m = m("safe-walk", "SafeWalk", "Stops you from walking off edges.");
      BooleanSetting shift = m.bool("shift", "Shift", true);
      BooleanSetting shiftDuringJumps = m.bool("shift-jumps", "Shift during jumps", false);
      BooleanSetting blocksOnly = m.bool("blocks-only", "Blocks only", false);
      BooleanSetting lookDown = m.bool("look-down", "Only when looking down", false);
      boolean[] pressing = {false};
      return m.onMove(ev -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer player = mc.player;
         if (player == null || mc.level == null || (blocksOnly.get() && !(player.getMainHandItem().getItem() instanceof BlockItem))) {
            return;
         }
         if (lookDown.get() && player.getXRot() < 30.0F) {
            return;
         }
         if (!player.onGround() && !shiftDuringJumps.get()) {
            return;
         }
         double nx = player.getX() + ev.x * 2.0;
         double nz = player.getZ() + ev.z * 2.0;
         BlockPos below = new BlockPos(Mth.floor(nx), Mth.floor(player.getY() - 0.2), Mth.floor(nz));
         BlockPos feet = player.blockPosition().below();
         boolean edge = mc.level.getBlockState(below).isAir() && !mc.level.getBlockState(feet).isAir();
         if (edge) {
            if (shift.get()) {
               mc.options.keyShift.setDown(true);
               pressing[0] = true;
            } else {
               ev.x = 0.0;
               ev.z = 0.0;
            }
         } else if (pressing[0]) {
            mc.options.keyShift.setDown(false);
            pressing[0] = false;
         }
      }).whenDisabled(() -> {
         if (pressing[0]) {
            RavenUtil.setKey(RavenUtil.mc().options.keyShift, false);
            pressing[0] = false;
         }
      });
   }
}

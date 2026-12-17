package net.spectre.client.module.impl.raven;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundEntityPositionSyncPacket;
import net.minecraft.network.protocol.game.ClientboundMoveEntityPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.spectre.client.module.ClientModule;
import net.spectre.client.module.ModuleCategory;
import net.spectre.client.module.setting.BooleanSetting;
import net.spectre.client.module.setting.ColorSetting;
import net.spectre.client.module.setting.ModeSetting;
import net.spectre.client.module.setting.NumberSetting;
import net.spectre.client.util.pvp.Rotation;

/** Combat modules ported from Raven B++. */
@Environment(EnvType.CLIENT)
public final class RavenCombatModules {
   private RavenCombatModules() {
   }

   private static RavenModule m(String id, String name, String description) {
      return new RavenModule("raven-" + id, "Raven " + name, description, ModuleCategory.RAVEN_COMBAT);
   }

   private static long now() {
      return System.currentTimeMillis();
   }

   private static long delay(int min, int max) {
      int lo = Math.min(min, max);
      int hi = Math.max(min, max);
      return lo == hi ? lo : ThreadLocalRandom.current().nextInt(lo, hi + 1);
   }

   public static java.util.List<ClientModule> create() {
      return java.util.List.of(
         aimAssist(), autoBlock(), autoGHead(), autoSoup(), autoWeapon(), backtrack(), blockHit(), bowAimbot(),
         clickAssist(), clutch(), criticals(), delayRemover(), hitBox(), hitflick(), jumpReset(), leftClicker(),
         legitAura(), reach(), sTap(), shiftTap(), wTap(), targetStrafe(), velocity(), killAura()
      );
   }

   private static RavenModule aimAssist() {
      RavenModule m = m("aim-assist", "AimAssist", "Smoothly aims at the closest target.");
      NumberSetting yawSpeed = m.num("yaw-speed", "Speed 1 (yaw)", 30.0F, 1.0F, 100.0F);
      NumberSetting pitchSpeed = m.num("pitch-speed", "Speed 1 (pitch)", 30.0F, 1.0F, 100.0F);
      NumberSetting fov = m.num("fov", "FOV", 90.0F, 10.0F, 360.0F);
      NumberSetting distance = m.num("distance", "Distance", 4.5F, 1.0F, 10.0F, 0.5F);
      NumberSetting pitchOffSet = m.num("pitch-offset", "pitchOffSet (blocks)", 0.0F, -2.0F, 2.0F, 0.05F);
      BooleanSetting clickAim = m.bool("click-aim", "Click aim", true);
      BooleanSetting weaponOnly = m.bool("weapon-only", "Weapon only", true);
      BooleanSetting blatant = m.bool("blatant", "Blatant mode", false);
      BooleanSetting aimPitch = m.bool("aim-pitch", "Aim pitch", true);
      return m.onTick(ev -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer player = mc.player;
         if (player == null || mc.level == null || mc.screen != null) {
            return;
         }
         if (clickAim.get() && !mc.options.keyAttack.isDown()) {
            return;
         }
         if (weaponOnly.get() && !RavenUtil.holdingWeapon(player)) {
            return;
         }
         LivingEntity target = RavenUtil.target(mc, distance.get(), fov.get());
         if (target == null) {
            return;
         }
         RavenUtil.lastTarget = target;
         Rotation rotation = RavenUtil.rotationTo(player, target);
         if (!aimPitch.get()) {
            rotation = new Rotation(rotation.yaw(), player.getXRot());
         } else if (pitchOffSet.get() != 0.0F) {
            rotation = new Rotation(rotation.yaw(), rotation.pitch() - pitchOffSet.get() * 6.0F);
         }
         float factor = blatant.get() ? 1.0F : Math.min(1.0F, yawSpeed.get() / 100.0F);
         float pitchFactor = blatant.get() ? 1.0F : Math.min(1.0F, pitchSpeed.get() / 100.0F);
         RavenUtil.rotate(player, rotation, factor, pitchFactor);
      });
   }

   private static RavenModule autoBlock() {
      RavenModule m = m("auto-block", "AutoBlock", "Blocks with a sword when a target is in range.");
      NumberSetting durationMin = m.num("duration-min", "Block duration min (MS)", 20.0F, 1.0F, 500.0F);
      NumberSetting durationMax = m.num("duration-max", "Block duration max (MS)", 100.0F, 1.0F, 500.0F);
      NumberSetting distanceMin = m.num("distance-min", "Distance min (blocks)", 0.0F, 0.0F, 6.0F, 0.01F);
      NumberSetting distanceMax = m.num("distance-max", "Distance max (blocks)", 3.0F, 0.0F, 6.0F, 0.01F);
      NumberSetting chance = m.num("chance", "Chance %", 100.0F, 0.0F, 100.0F);
      long[] engagedUntil = {0L};
      return m.onTick(ev -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer player = mc.player;
         if (player == null || mc.screen != null) {
            return;
         }
         if (!RavenUtil.holdingSword(player) || !mc.options.keyAttack.isDown() || !(mc.hitResult instanceof EntityHitResult hit)) {
            if (now() >= engagedUntil[0]) {
               mc.options.keyUse.setDown(false);
            }
            return;
         }
         double distance = player.distanceTo(hit.getEntity());
         if (distance >= distanceMin.get() && distance <= distanceMax.get() && (chance.get() >= 100.0F || Math.random() * 100.0 < chance.get())) {
            mc.options.keyUse.setDown(true);
            engagedUntil[0] = now() + delay(durationMin.getInt(), durationMax.getInt());
         } else if (now() >= engagedUntil[0]) {
            mc.options.keyUse.setDown(false);
         }
      }).whenDisabled(() -> RavenUtil.setKey(RavenUtil.mc().options.keyUse, false));
   }

   private static RavenModule autoGHead() {
      RavenModule m = m("auto-ghead", "AutoGHead", "Eats a golden head or apple when health is low.");
      NumberSetting delayMin = m.num("delay-min", "Delay min", 50.0F, 0.0F, 200.0F);
      NumberSetting delayMax = m.num("delay-max", "Delay max", 100.0F, 0.0F, 200.0F);
      NumberSetting coolMin = m.num("cooldown-min", "Cooldown min (ms)", 1000.0F, 0.0F, 5000.0F);
      NumberSetting coolMax = m.num("cooldown-max", "Cooldown max (ms)", 1200.0F, 0.0F, 5000.0F);
      NumberSetting health = m.num("health", "health", 7.0F, 0.0F, 20.0F, 0.1F);
      long[] next = {0L};
      int[] restoreSlot = {-1};
      int[] restoreAt = {0};
      return m.onTick(ev -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer player = mc.player;
         if (player == null || mc.level == null) {
            return;
         }
         if (restoreSlot[0] >= 0 && (int)(now() / 50L) >= restoreAt[0]) {
            RavenUtil.swapTo(player, restoreSlot[0]);
            restoreSlot[0] = -1;
         }
         if (player.getHealth() >= health.get() || now() < next[0]) {
            return;
         }
         int slot = RavenUtil.findHotbar(player, stack -> (stack.is(Items.PLAYER_HEAD) && stack.getHoverName().getString().toLowerCase().contains("golden"))
            || stack.is(Items.GOLDEN_APPLE) || stack.is(Items.ENCHANTED_GOLDEN_APPLE));
         if (slot < 0) {
            return;
         }
         restoreSlot[0] = player.getInventory().getSelectedSlot();
         restoreAt[0] = (int)(now() / 50L) + 2;
         RavenUtil.swapTo(player, slot);
         RavenUtil.useItem(player);
         next[0] = now() + delay(coolMin.getInt(), coolMax.getInt());
      }).whenDisabled(() -> {});
   }

   private static RavenModule autoSoup() {
      RavenModule m = m("auto-soup", "AutoSoup", "Eats mushroom soup when health is low.");
      NumberSetting delayMs = m.num("delay", "Delay (ms)", 100.0F, 0.0F, 500.0F);
      NumberSetting health = m.num("health", "Health", 14.0F, 0.0F, 20.0F, 0.5F);
      long[] next = {0L};
      int[] restoreSlot = {-1};
      int[] restoreAt = {0};
      return m.onTick(ev -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer player = mc.player;
         if (player == null || mc.level == null) {
            return;
         }
         if (restoreSlot[0] >= 0 && (int)(now() / 50L) >= restoreAt[0]) {
            RavenUtil.swapTo(player, restoreSlot[0]);
            restoreSlot[0] = -1;
         }
         if (player.getHealth() >= health.get() || now() < next[0]) {
            return;
         }
         int slot = RavenUtil.findHotbar(player, stack -> stack.is(Items.MUSHROOM_STEW) || stack.is(Items.SUSPICIOUS_STEW) || stack.is(Items.RABBIT_STEW) || stack.is(Items.BEETROOT_SOUP));
         if (slot < 0) {
            return;
         }
         restoreSlot[0] = player.getInventory().getSelectedSlot();
         restoreAt[0] = (int)(now() / 50L) + 3;
         RavenUtil.swapTo(player, slot);
         RavenUtil.useItem(player);
         next[0] = now() + Math.max(50L, (long)delayMs.getInt());
      });
   }

   private static RavenModule autoWeapon() {
      RavenModule m = m("auto-weapon", "AutoWeapon", "Switches to the best weapon when an entity is under the crosshair.");
      BooleanSetting onlyHolding = m.bool("only-holding", "Only when holding lmb", true);
      BooleanSetting goBack = m.bool("go-back", "Revert to old slot", true);
      int[] prev = {-1};
      boolean[] onWeapon = {false};
      return m.onTick(ev -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer player = mc.player;
         if (player == null || mc.screen != null) {
            return;
         }
         boolean looking = mc.hitResult instanceof EntityHitResult && (!onlyHolding.get() || mc.options.keyAttack.isDown());
         if (!looking) {
            if (onWeapon[0]) {
               onWeapon[0] = false;
               if (goBack.get() && prev[0] >= 0) {
                  RavenUtil.swapTo(player, prev[0]);
               }
            }
            return;
         }
         int best = RavenUtil.bestWeaponSlot(player);
         int selected = player.getInventory().getSelectedSlot();
         if (best >= 0 && best != selected) {
            if (!onWeapon[0]) {
               prev[0] = selected;
               onWeapon[0] = true;
            }
            RavenUtil.swapTo(player, best);
         }
      });
   }

   private static RavenModule backtrack() {
      RavenModule m = m("backtrack", "Backtrack", "Delays position updates for the player you attacked.");
      NumberSetting maxDelay = m.num("max-delay", "Max Delay", 400.0F, 50.0F, 1000.0F);
      NumberSetting minDelay = m.num("min-delay", "Min Delay", 100.0F, 0.0F, 500.0F);
      NumberSetting distance = m.num("distance", "Distance", 6.0F, 1.0F, 20.0F, 0.5F);
      BooleanSetting smart = m.bool("smart", "Smart", true);
      NumberSetting width = m.num("width", "Wireframe Width", 2.0F, 0.5F, 8.0F, 0.5F);
      ColorSetting color = m.color("color", "ESP Color R", 0xFFFF5555);
      Queue<Packet<?>> queue = new ConcurrentLinkedQueue<>();
      int[] targetId = {-1};
      long[] expireAt = {0L};
      return m.onAttack(ev -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer player = mc.player;
         if (player != null && ev.target != null && ev.target.distanceToSqr(player) <= distance.get() * distance.get()) {
            targetId[0] = ev.target.getId();
            expireAt[0] = now() + delay(minDelay.getInt(), maxDelay.getInt());
            RavenUtil.lastTarget = ev.target;
         }
      }).onPacketReceive(ev -> {
         Minecraft mc = RavenUtil.mc();
         if (targetId[0] < 0 || now() > expireAt[0] || mc.level == null) {
            return;
         }
         int id = -1;
         if (ev.packet instanceof ClientboundMoveEntityPacket move) {
            Entity entity = move.getEntity(mc.level);
            id = entity != null ? entity.getId() : -1;
         } else if (ev.packet instanceof ClientboundEntityPositionSyncPacket sync) {
            id = sync.id();
         }
         if (id == targetId[0] && (smart.get() || true)) {
            queue.add(ev.packet);
            ev.setCancelled(true);
         }
      }).onTick(ev -> {
         if (!queue.isEmpty() && now() > expireAt[0]) {
            targetId[0] = -1;
            RavenUtil.flush(queue);
         }
      }).onRender3D(ev -> {
         Minecraft mc = RavenUtil.mc();
         if (targetId[0] >= 0 && mc.level != null) {
            Entity entity = mc.level.getEntity(targetId[0]);
            if (entity != null) {
               Gizmos.cuboid(entity.getBoundingBox().inflate(0.05), GizmoStyle.stroke(color.argb(), width.get())).setAlwaysOnTop();
            }
         }
      }).whenDisabled(() -> RavenUtil.flush(queue));
   }

   private static RavenModule blockHit() {
      RavenModule m = m("block-hit", "BlockHit", "Blocks with a sword right after a hit.");
      NumberSetting duration = m.num("duration", "Action Time (MS)", 120.0F, 10.0F, 500.0F);
      NumberSetting chance = m.num("chance", "Chance %", 100.0F, 0.0F, 100.0F);
      BooleanSetting onlyForward = m.bool("only-forward", "Only when walking forward", false);
      long[] until = {0L};
      return m.onAttack(ev -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer player = mc.player;
         if (player == null || !RavenUtil.holdingSword(player) || (onlyForward.get() && !mc.options.keyUp.isDown())) {
            return;
         }
         if (chance.get() >= 100.0F || Math.random() * 100.0 < chance.get()) {
            mc.options.keyUse.setDown(true);
            until[0] = now() + duration.getInt();
         }
      }).onTick(ev -> {
         if (until[0] > 0L && now() >= until[0]) {
            RavenUtil.setKey(RavenUtil.mc().options.keyUse, false);
            until[0] = 0L;
         }
      }).whenDisabled(() -> RavenUtil.setKey(RavenUtil.mc().options.keyUse, false));
   }

   private static RavenModule bowAimbot() {
      RavenModule m = m("bow-aimbot", "BowAimbot", "Aims your bow at the closest target.");
      NumberSetting fov = m.num("fov", "FOV", 90.0F, 10.0F, 360.0F);
      NumberSetting distance = m.num("distance", "Distance", 40.0F, 5.0F, 100.0F);
      BooleanSetting predict = m.bool("predict", "Predict", true);
      return m.onTick(ev -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer player = mc.player;
         if (player == null || mc.level == null || !player.isUsingItem() || !(player.getUseItem().getItem() instanceof BowItem)) {
            return;
         }
         LivingEntity target = RavenUtil.target(mc, distance.get(), fov.get());
         if (target == null) {
            return;
         }
         double x = target.getX() - player.getX();
         double z = target.getZ() - player.getZ();
         double y = target.getY() + target.getEyeHeight() - 0.1 - player.getY() - player.getEyeHeight();
         double dist = Math.sqrt(x * x + z * z);
         if (predict.get() && dist > 0.01) {
            double ticks = dist / 3.0;
            Vec3 motion = target.getDeltaMovement();
            x += motion.x * ticks;
            z += motion.z * ticks;
            dist = Math.sqrt(x * x + z * z);
         }
         float yaw = (float)(Math.atan2(z, x) * 180.0 / Math.PI) - 90.0F;
         double v = 3.0;
         double g = 0.05;
         double inner = v * v * v * v - g * (g * dist * dist + 2.0 * y * v * v);
         double pitch = inner >= 0.0 ? -Math.toDegrees(Math.atan((v * v - Math.sqrt(inner)) / (g * Math.max(dist, 0.01)))) : -(Math.atan2(y, dist) * 180.0 / Math.PI);
         if (Double.isNaN(pitch)) {
            pitch = -(Math.atan2(y, dist) * 180.0 / Math.PI);
         }
         player.setYRot(Mth.wrapDegrees(yaw));
         player.setXRot(Mth.clamp((float)pitch, -90.0F, 90.0F));
         player.yRotO = player.getYRot();
         player.xRotO = player.getXRot();
      });
   }

   private static RavenModule clickAssist() {
      RavenModule m = m("click-assist", "ClickAssist", "Adds extra clicks while you click.");
      NumberSetting chance = m.num("chance", "Chance", 80.0F, 0.0F, 100.0F);
      BooleanSetting left = m.bool("left", "Left click", true);
      BooleanSetting weaponOnly = m.bool("weapon-only", "Weapon only", true);
      BooleanSetting onlyTargeting = m.bool("only-targeting", "Only while targeting", false);
      BooleanSetting right = m.bool("right", "Right click", false);
      BooleanSetting blocksOnly = m.bool("blocks-only", "Blocks only", true);
      return m.onTick(ev -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer player = mc.player;
         if (player == null || mc.screen != null || player.isUsingItem()) {
            return;
         }
         if (Math.random() * 100.0 >= chance.get()) {
            return;
         }
         if (left.get() && mc.options.keyAttack.isDown()) {
            if (weaponOnly.get() && !RavenUtil.holdingWeapon(player)) {
               return;
            }
            if (onlyTargeting.get() && !(mc.hitResult instanceof EntityHitResult)) {
               return;
            }
            KeyMapping.click(KeyBindingHelper.getBoundKeyOf(mc.options.keyAttack));
         }
         if (right.get() && mc.options.keyUse.isDown()) {
            if (blocksOnly.get() && !(player.getMainHandItem().getItem() instanceof net.minecraft.world.item.BlockItem)) {
               return;
            }
            KeyMapping.click(KeyBindingHelper.getBoundKeyOf(mc.options.keyUse));
         }
      });
   }

   private static RavenModule clutch() {
      RavenModule m = m("clutch", "Clutch", "Places water under you while falling after taking damage.");
      BooleanSetting onlySword = m.bool("only-sword", "Only sword", true);
      float[] lastHealth = {20.0F};
      long[] lastHit = {0L};
      int[] restoreSlot = {-1};
      int[] restoreAt = {0};
      return m.onTick(ev -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer player = mc.player;
         if (player == null || mc.level == null) {
            return;
         }
         if (player.getHealth() < lastHealth[0]) {
            lastHit[0] = now();
         }
         lastHealth[0] = player.getHealth();
         if (restoreSlot[0] >= 0 && (int)(now() / 50L) >= restoreAt[0]) {
            RavenUtil.swapTo(player, restoreSlot[0]);
            restoreSlot[0] = -1;
         }
         if (now() - lastHit[0] > 2000L || player.onGround() || player.getDeltaMovement().y >= -0.05 || (onlySword.get() && !RavenUtil.holdingSword(player))) {
            return;
         }
         int below = Mth.floor(player.getY()) - 1;
         if (!RavenUtil.isAir(mc, new BlockPos(player.getBlockX(), below, player.getBlockZ()))) {
            return;
         }
         int slot = RavenUtil.findHotbar(player, stack -> stack.is(Items.WATER_BUCKET));
         if (slot < 0) {
            return;
         }
         restoreSlot[0] = player.getInventory().getSelectedSlot();
         restoreAt[0] = (int)(now() / 50L) + 2;
         RavenUtil.swapTo(player, slot);
         RavenUtil.useItem(player);
      });
   }

   private static RavenModule criticals() {
      RavenModule m = m("criticals", "Criticals", "Forces critical hits on attack.");
      ModeSetting mode = m.mode("mode", "Mode", "Packet", "Packet", "Jump");
      return m.onAttack(ev -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer player = mc.player;
         if (player == null || !player.onGround()) {
            return;
         }
         if (mode.is("Jump")) {
            player.jumpFromGround();
         } else {
            Vec3 pos = player.position();
            RavenUtil.send(new ServerboundMovePlayerPacket.Pos(pos.x, pos.y + 0.0625, pos.z, true, false));
            RavenUtil.send(new ServerboundMovePlayerPacket.Pos(pos.x, pos.y, pos.z, false, false));
            RavenUtil.send(new ServerboundMovePlayerPacket.Pos(pos.x, pos.y + 1.1E-5, pos.z, false, false));
            RavenUtil.send(new ServerboundMovePlayerPacket.Pos(pos.x, pos.y, pos.z, false, false));
         }
      });
   }

   private static RavenModule delayRemover() {
      RavenModule m = m("delay-remover", "Delay Remover", "Removes the click delay between hits.");
      return m.onTick(ev -> {
         Minecraft mc = RavenUtil.mc();
         if (mc.player != null && !mc.player.isUsingItem()) {
            mc.missTime = 0;
         }
      });
   }

   private static RavenModule hitBox() {
      RavenModule m = m("hit-boxes", "HitBoxes", "Expands entity hitboxes.");
      NumberSetting extra = m.num("extra", "Extra Blocks", 0.2F, 0.05F, 2.0F, 0.05F);
      BooleanSetting vertical = m.bool("vertical", "Vertical", false);
      return m.whenEnabled(() -> {
         RavenHitBox.module = m;
         RavenHitBox.extra = extra;
         RavenHitBox.vertical = vertical;
      }).whenDisabled(() -> {
         if (RavenHitBox.module == m) {
            RavenHitBox.module = null;
         }
      });
   }

   private static RavenModule hitflick() {
      RavenModule m = m("hitflick", "Hitflick", "Flicks your camera on hit.");
      ModeSetting direction = m.mode("direction", "Direction", "Right", "Left", "Right", "Back", "Custom");
      NumberSetting customAngle = m.num("custom-angle", "Custom angle", 90.0F, 1.0F, 180.0F);
      NumberSetting flickDuration = m.num("duration", "Duration (ms)", 100.0F, 10.0F, 500.0F, 10.0F);
      BooleanSetting onlySword = m.bool("only-sword", "Only sword", true);
      BooleanSetting silent = m.bool("silent", "Silent", true);
      boolean[] flicking = {false};
      float[] flickYaw = {0.0F};
      float[] originalYaw = {0.0F};
      long[] flickUntil = {0L};
      m.onAttack(ev -> {
         LocalPlayer player = RavenUtil.mc().player;
         if (player == null || (onlySword.get() && !RavenUtil.holdingSword(player))) {
            return;
         }
         float angle = switch (direction.get()) {
            case "Left" -> -90.0F;
            case "Back" -> 180.0F;
            case "Custom" -> customAngle.get();
            default -> 90.0F;
         };
         originalYaw[0] = player.getYRot();
         flickYaw[0] = originalYaw[0] + angle;
         flickUntil[0] = now() + flickDuration.getInt();
         flicking[0] = true;
         if (!silent.get()) {
            player.setYRot(flickYaw[0]);
            player.yRotO = flickYaw[0];
         }
      });
      m.onTick(ev -> {
         if (!flicking[0]) {
            return;
         }
         LocalPlayer player = RavenUtil.mc().player;
         if (player == null) {
            flicking[0] = false;
            return;
         }
         if (now() < flickUntil[0]) {
            if (!silent.get()) {
               player.setYRot(flickYaw[0]);
               player.yRotO = flickYaw[0];
            }
         } else {
            flicking[0] = false;
            if (!silent.get()) {
               player.setYRot(originalYaw[0]);
               player.yRotO = originalYaw[0];
            }
         }
      });
      return m;
   }

   private static RavenModule jumpReset() {
      RavenModule m = m("jump-reset", "JumpReset", "Jumps when you take knockback.");
      return m.onPacketReceive(ev -> {
         if (ev.packet instanceof ClientboundSetEntityMotionPacket motion) {
            LocalPlayer player = RavenUtil.mc().player;
            if (player != null && motion.getId() == player.getId() && player.onGround()) {
               player.jumpFromGround();
            }
         }
      });
   }

   private static RavenModule leftClicker() {
      RavenModule m = m("left-clicker", "Left Clicker", "Automatically left clicks at a set CPS.");
      NumberSetting minCps = m.num("min-cps", "Left CPS min", 8.0F, 1.0F, 20.0F, 1.0F);
      NumberSetting maxCps = m.num("max-cps", "Left CPS max", 12.0F, 1.0F, 20.0F, 1.0F);
      NumberSetting jitter = m.num("jitter", "Jitter left", 0.0F, 0.0F, 10.0F);
      BooleanSetting weaponOnly = m.bool("weapon-only", "Weapon only", false);
      BooleanSetting breakBlocks = m.bool("break-blocks", "Break blocks", true);
      BooleanSetting hitSelect = m.bool("hit-select", "Hit Select", false);
      long[] next = {0L};
      return m.onTick(ev -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer player = mc.player;
         if (player == null || mc.screen != null || mc.level == null || now() < next[0]) {
            return;
         }
         if (weaponOnly.get() && !RavenUtil.holdingWeapon(player)) {
            return;
         }
         if (breakBlocks.get() && mc.hitResult instanceof BlockHitResult hit && hit.getType() == Type.BLOCK && !mc.level.getBlockState(hit.getBlockPos()).isAir()) {
            return;
         }
         if (hitSelect.get() && player.getAttackStrengthScale(0.5F) < 0.9F) {
            return;
         }
         KeyMapping.click(KeyBindingHelper.getBoundKeyOf(mc.options.keyAttack));
         int cps = (int)delay(minCps.getInt(), maxCps.getInt());
         long interval = Math.max(25L, 1000L / Math.max(1, cps));
         if (jitter.get() > 0.0F) {
            interval += (long)(ThreadLocalRandom.current().nextDouble(-1.0, 1.0) * jitter.get() * 10.0);
         }
         next[0] = now() + Math.max(25L, interval);
      });
   }

   private static RavenModule legitAura() {
      RavenModule m = m("aura", "Aura", "Attacks nearby targets for you.");
      NumberSetting reach = m.num("reach", "Reach (Blocks)", 3.0F, 1.0F, 6.0F, 0.05F);
      NumberSetting rotRange = m.num("rotation-range", "Rotation Range", 4.5F, 1.0F, 8.0F, 0.1F);
      NumberSetting minCps = m.num("min-cps", "Left CPS min", 8.0F, 1.0F, 20.0F, 1.0F);
      NumberSetting maxCps = m.num("max-cps", "Left CPS max", 12.0F, 1.0F, 20.0F, 1.0F);
      NumberSetting fov = m.num("fov", "Fov", 360.0F, 10.0F, 360.0F);
      BooleanSetting mouseDown = m.bool("mouse-down", "Mouse Down", true);
      ModeSetting sort = m.mode("sort", "Sort mode", "Distance", "Distance", "Angle", "Health");
      ModeSetting blockMode = m.mode("block-mode", "Block mode", "Off", "Off", "On");
      long[] next = {0L};
      return m.onTick(ev -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer player = mc.player;
         if (player == null || mc.level == null || mc.gameMode == null || mc.screen != null) {
            return;
         }
         if (mouseDown.get() && !mc.options.keyAttack.isDown()) {
            mc.options.keyUse.setDown(false);
            return;
         }
         LivingEntity target = RavenUtil.target(mc, reach.get(), fov.get());
         if (target == null) {
            RavenUtil.lastTarget = null;
            if (blockMode.is("On")) {
               mc.options.keyUse.setDown(false);
            }
            return;
         }
         RavenUtil.lastTarget = target;
         Rotation rotation = RavenUtil.rotationTo(player, target);
         RavenUtil.rotate(player, rotation, 0.45F, 0.45F);
         if (blockMode.is("On")) {
            mc.options.keyUse.setDown(true);
         }
         if (now() >= next[0] && player.getAttackStrengthScale(0.5F) >= 0.9F) {
            if (RavenUtil.attack(player, target)) {
               next[0] = now() + Math.max(25L, 1000L / Math.max(1, delay(minCps.getInt(), maxCps.getInt())));
            }
         }
      }).whenDisabled(() -> RavenUtil.setKey(RavenUtil.mc().options.keyUse, false));
   }

   private static RavenModule reach() {
      RavenModule m = m("reach", "Reach", "Extends your entity interaction range.");
      NumberSetting reachMin = m.num("reach-min", "Reach min (Blocks)", 3.1F, 3.0F, 6.0F, 0.05F);
      NumberSetting reachMax = m.num("reach-max", "Reach max (Blocks)", 3.3F, 3.0F, 6.0F, 0.05F);
      BooleanSetting weaponOnly = m.bool("weapon-only", "Weapon only", false);
      BooleanSetting movingOnly = m.bool("moving-only", "Moving only", false);
      BooleanSetting sprintOnly = m.bool("sprint-only", "Sprint only", false);
      double[] original = {-1.0};
      return m.onTick(ev -> {
         LocalPlayer player = RavenUtil.mc().player;
         if (player == null) {
            return;
         }
         var attribute = player.getAttribute(Attributes.ENTITY_INTERACTION_RANGE);
         if (attribute == null) {
            return;
         }
         if (original[0] < 0.0) {
            original[0] = attribute.getBaseValue();
         }
         boolean allowed = (!weaponOnly.get() || RavenUtil.holdingWeapon(player))
            && (!movingOnly.get() || player.zza != 0.0F || player.xxa != 0.0F)
            && (!sprintOnly.get() || player.isSprinting());
         attribute.setBaseValue(allowed ? reachMin.get() + Math.random() * Math.max(0.0F, reachMax.get() - reachMin.get()) : original[0]);
      }).whenDisabled(() -> {
         LocalPlayer player = RavenUtil.mc().player;
         if (player != null && original[0] >= 0.0) {
            var attribute = player.getAttribute(Attributes.ENTITY_INTERACTION_RANGE);
            if (attribute != null) {
               attribute.setBaseValue(original[0]);
            }
         }
      });
   }

   private static RavenModule sTap() {
      RavenModule m = m("s-tap", "STap", "Taps S after a hit.");
      NumberSetting pressMin = m.num("press-min", "Press s min (ms)", 100.0F, 10.0F, 1000.0F);
      NumberSetting pressMax = m.num("press-max", "Press s max (ms)", 200.0F, 10.0F, 1000.0F);
      NumberSetting chance = m.num("chance", "Chance %", 100.0F, 0.0F, 100.0F);
      NumberSetting range = m.num("range", "Range", 3.0F, 1.0F, 6.0F);
      long[] until = {0L};
      return m.onAttack(ev -> {
         LocalPlayer player = RavenUtil.mc().player;
         if (player != null && ev.target != null && player.distanceTo(ev.target) <= range.get() && (chance.get() >= 100.0F || Math.random() * 100.0 < chance.get())) {
            until[0] = now() + delay(pressMin.getInt(), pressMax.getInt());
         }
      }).onTick(ev -> {
         Minecraft mc = RavenUtil.mc();
         if (until[0] == 0L) {
            return;
         }
         if (now() < until[0]) {
            RavenUtil.setKey(mc.options.keyDown, true);
         } else {
            until[0] = 0L;
            RavenUtil.setKey(mc.options.keyDown, false);
         }
      }).whenDisabled(() -> RavenUtil.setKey(RavenUtil.mc().options.keyDown, false));
   }

   private static RavenModule shiftTap() {
      RavenModule m = m("shift-tap", "ShiftTap", "Taps sneak after a hit.");
      NumberSetting releaseMin = m.num("release-min", "Release w min (ms)", 100.0F, 10.0F, 1000.0F);
      NumberSetting releaseMax = m.num("release-max", "Release w max (ms)", 200.0F, 10.0F, 1000.0F);
      NumberSetting chance = m.num("chance", "Chance %", 100.0F, 0.0F, 100.0F);
      NumberSetting range = m.num("range", "Range", 3.0F, 1.0F, 6.0F);
      long[] until = {0L};
      return m.onAttack(ev -> {
         LocalPlayer player = RavenUtil.mc().player;
         if (player != null && ev.target != null && player.distanceTo(ev.target) <= range.get() && (chance.get() >= 100.0F || Math.random() * 100.0 < chance.get())) {
            until[0] = now() + delay(releaseMin.getInt(), releaseMax.getInt());
         }
      }).onTick(ev -> {
         Minecraft mc = RavenUtil.mc();
         if (until[0] == 0L) {
            return;
         }
         if (now() < until[0]) {
            RavenUtil.setKey(mc.options.keyShift, true);
         } else {
            until[0] = 0L;
            RavenUtil.setKey(mc.options.keyShift, false);
         }
      }).whenDisabled(() -> RavenUtil.setKey(RavenUtil.mc().options.keyShift, false));
   }

   private static RavenModule wTap() {
      RavenModule m = m("w-tap", "WTap", "Releases W after a hit.");
      NumberSetting releaseMin = m.num("release-min", "Release w min (ms)", 100.0F, 10.0F, 1000.0F);
      NumberSetting releaseMax = m.num("release-max", "Release w max (ms)", 200.0F, 10.0F, 1000.0F);
      NumberSetting chance = m.num("chance", "Chance %", 100.0F, 0.0F, 100.0F);
      NumberSetting range = m.num("range", "Range", 3.0F, 1.0F, 6.0F);
      long[] until = {0L};
      boolean[] hadW = {false};
      return m.onAttack(ev -> {
         LocalPlayer player = RavenUtil.mc().player;
         if (player != null && ev.target != null && player.distanceTo(ev.target) <= range.get() && (chance.get() >= 100.0F || Math.random() * 100.0 < chance.get())) {
            until[0] = now() + delay(releaseMin.getInt(), releaseMax.getInt());
            hadW[0] = RavenUtil.mc().options.keyUp.isDown();
         }
      }).onTick(ev -> {
         Minecraft mc = RavenUtil.mc();
         if (until[0] == 0L) {
            return;
         }
         if (now() < until[0]) {
            RavenUtil.setKey(mc.options.keyUp, false);
         } else {
            until[0] = 0L;
            if (hadW[0]) {
               RavenUtil.setKey(mc.options.keyUp, true);
            }
         }
      }).whenDisabled(() -> {});
   }

   private static RavenModule targetStrafe() {
      RavenModule m = m("target-strafe", "TargetStrafe", "Strafes around your target.");
      NumberSetting speed = m.num("speed", "Speed", 1.0F, 0.5F, 2.0F, 0.1F);
      NumberSetting distance = m.num("distance", "Distance", 2.5F, 1.0F, 5.0F, 0.1F);
      int[] direction = {1};
      return m.onTick(ev -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer player = mc.player;
         if (player == null || mc.level == null || mc.screen != null) {
            return;
         }
         LivingEntity target = RavenUtil.lastTarget instanceof LivingEntity living && living.isAlive() ? living : RavenUtil.nearestLiving(mc, player, 6.0);
         if (target == null) {
            return;
         }
         double dx = player.getX() - target.getX();
         double dz = player.getZ() - target.getZ();
         double length = Math.sqrt(dx * dx + dz * dz);
         if (length < 0.01) {
            return;
         }
         dx /= length;
         dz /= length;
         double dist = player.distanceTo(target);
         Vec3 motion = player.getDeltaMovement();
         if (dist > distance.get() + 0.5) {
            player.setDeltaMovement(-dx * 0.28 * speed.get(), motion.y, -dz * 0.28 * speed.get());
         } else {
            if (player.horizontalCollision) {
               direction[0] = -direction[0];
            }
            player.setDeltaMovement(-dz * 0.28 * speed.get() * direction[0], motion.y, dx * 0.28 * speed.get() * direction[0]);
         }
      });
   }

   private static RavenModule velocity() {
      RavenModule m = m("velocity", "Velocity", "Reduces the knockback you take.");
      NumberSetting horizontal = m.num("horizontal", "Horizontal", 90.0F, -100.0F, 100.0F);
      NumberSetting vertical = m.num("vertical", "Vertical", 100.0F, -100.0F, 100.0F);
      NumberSetting chance = m.num("chance", "Chance", 100.0F, 0.0F, 100.0F);
      BooleanSetting onlyTargeting = m.bool("only-targeting", "Only while targeting", false);
      BooleanSetting disableS = m.bool("disable-s", "Disable while holding S", false);
      BooleanSetting projectiles = m.bool("projectiles", "Different velo for projectiles", false);
      NumberSetting projHorizontal = m.num("proj-horizontal", "Horizontal projectiles", 90.0F, -100.0F, 100.0F);
      NumberSetting projVertical = m.num("proj-vertical", "Vertical projectiles", 100.0F, -100.0F, 100.0F);
      NumberSetting projChance = m.num("proj-chance", "Chance projectiles", 100.0F, 0.0F, 100.0F);
      NumberSetting projDistance = m.num("proj-distance", "Distance projectiles", 3.0F, 0.0F, 20.0F, 0.1F);
      return m.onPacketReceive(ev -> {
         if (!(ev.packet instanceof ClientboundSetEntityMotionPacket motion)) {
            return;
         }
         Minecraft mc = RavenUtil.mc();
         LocalPlayer player = mc.player;
         if (player == null || motion.getId() != player.getId()) {
            return;
         }
         if (onlyTargeting.get() && !(mc.hitResult instanceof EntityHitResult) && !mc.options.keyAttack.isDown()) {
            return;
         }
         if (disableS.get() && mc.options.keyDown.isDown()) {
            return;
         }
         double h = horizontal.get();
         double v = vertical.get();
         if (projectiles.get() && player.invulnerableTime <= 0) {
            h = projHorizontal.get();
            v = projVertical.get();
         }
         if (Math.random() * 100.0 >= chance.get()) {
            return;
         }
         double fx = h / 100.0;
         double fy = v / 100.0;
         Vec3 velocity = motion.getMovement();
         ev.setCancelled(true);
         mc.execute(() -> {
            LocalPlayer current = RavenUtil.mc().player;
            if (current != null) {
               current.setDeltaMovement(velocity.x * fx, velocity.y * fy, velocity.z * fx);
            }
         });
      });
   }

   private static RavenModule killAura() {
      RavenModule m = m("kill-aura", "KillAura", "Attacks nearby targets for you.");
      NumberSetting reach = m.num("reach", "Reach (Blocks)", 3.0F, 1.0F, 6.0F, 0.05F);
      NumberSetting minCps = m.num("min-cps", "Left CPS min", 8.0F, 1.0F, 20.0F, 1.0F);
      NumberSetting maxCps = m.num("max-cps", "Left CPS max", 12.0F, 1.0F, 20.0F, 1.0F);
      NumberSetting smoothness = m.num("smoothness", "Smoothness (RPS)", 30.0F, 1.0F, 100.0F);
      NumberSetting fov = m.num("fov", "FOV", 360.0F, 10.0F, 360.0F);
      ModeSetting sort = m.mode("sort", "Sort Mode", "Distance", "Distance", "Angle", "Health");
      ModeSetting autoBlock = m.mode("auto-block", "AutoBlock", "Off", "Off", "Single", "Smart");
      BooleanSetting raytrace = m.bool("raytrace", "Raytrace", true);
      BooleanSetting movementFix = m.bool("movement-fix", "Movement Fix", true);
      BooleanSetting onlySurvival = m.bool("only-survival", "Only Survival", true);
      BooleanSetting disableAfterTp = m.bool("disable-after-tp", "Disable after tp", false);
      BooleanSetting disableFlying = m.bool("disable-flying", "Disable when flying", false);
      BooleanSetting mouseDown = m.bool("mouse-down", "Mouse Down", false);
      BooleanSetting showAim = m.bool("show-aim", "Show aim", true);
      long[] next = {0L};
      return m.onTick(ev -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer player = mc.player;
         if (player == null || mc.level == null || mc.gameMode == null || mc.screen != null) {
            return;
         }
         if (onlySurvival.get() && mc.gameMode.isSpectator()) {
            return;
         }
         if (disableFlying.get() && player.getAbilities().flying) {
            return;
         }
         if (mouseDown.get() && !mc.options.keyAttack.isDown()) {
            return;
         }
         LivingEntity target = RavenUtil.target(mc, reach.get(), fov.get());
         if (target == null) {
            RavenUtil.lastTarget = null;
            if (!autoBlock.is("Off")) {
               mc.options.keyUse.setDown(false);
            }
            return;
         }
         RavenUtil.lastTarget = target;
         Rotation rotation = RavenUtil.rotationTo(player, target);
         float factor = Math.min(1.0F, Math.max(0.05F, smoothness.get() / 100.0F));
         RavenUtil.rotate(player, rotation, factor, factor);
         if (!autoBlock.is("Off")) {
            mc.options.keyUse.setDown(true);
         }
         if (now() >= next[0] && player.getAttackStrengthScale(0.5F) >= 0.9F) {
            if (RavenUtil.attack(player, target)) {
               next[0] = now() + Math.max(25L, 1000L / Math.max(1, delay(minCps.getInt(), maxCps.getInt())));
            }
         }
      }).onRender3D(ev -> {
         LocalPlayer player = RavenUtil.mc().player;
         Entity target = RavenUtil.lastTarget;
         if (showAim.get() && player != null && target != null && target.isAlive()) {
            Vec3 from = player.getEyePosition();
            Vec3 to = target.getBoundingBox().getCenter();
            Gizmos.line(from, to, 0xFFFF5555, 2.0F).setAlwaysOnTop();
         }
      }).whenDisabled(() -> RavenUtil.setKey(RavenUtil.mc().options.keyUse, false));
   }
}

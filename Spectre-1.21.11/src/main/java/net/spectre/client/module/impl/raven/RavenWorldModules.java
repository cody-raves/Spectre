package net.spectre.client.module.impl.raven;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.HashSet;
import java.util.Set;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.spectre.client.module.ClientModule;
import net.spectre.client.module.ModuleCategory;
import net.spectre.client.module.ModuleRegistry;
import net.spectre.client.module.impl.render.XrayModule;
import net.spectre.client.module.setting.BooleanSetting;
import net.spectre.client.module.setting.ModeSetting;
import net.spectre.client.module.setting.NumberSetting;

/** World modules ported from Raven B++. */
@Environment(EnvType.CLIENT)
public final class RavenWorldModules {
   private static final Set<Integer> BOTS = new HashSet<>();

   private RavenWorldModules() {
   }

   private static RavenModule m(String id, String name, String description) {
      return new RavenModule("raven-" + id, "Raven " + name, description, ModuleCategory.RAVEN_WORLD);
   }

   private static long now() {
      return System.currentTimeMillis();
   }

   public static boolean isBot(Entity entity) {
      return entity != null && BOTS.contains(entity.getId());
   }

   public static java.util.List<ClientModule> create() {
      return java.util.List.of(antiBot(), chatLogger(), enhancedScaffold(), scaffold(), scaffoldPlus(), xRay());
   }

   private static RavenModule antiBot() {
      RavenModule m = m("anti-bot", "AntiBot", "Marks suspected bots so other modules can ignore them.");
      BooleanSetting wait80 = m.bool("wait-80", "Wait 80 ticks", true);
      BooleanSetting removeDead = m.bool("remove-dead", "Remove dead", true);
      int[] ticks = {0};
      return m.onTick(ev -> {
         Minecraft mc = RavenUtil.mc();
         ClientLevel level = mc.level;
         if (level == null || ++ticks[0] % 20 != 0) {
            return;
         }
         Set<Integer> seenIds = new HashSet<>();
         Set<String> names = new HashSet<>();
         for (Player player : level.players()) {
            if (player == mc.player) {
               continue;
            }
            seenIds.add(player.getId());
            String name = player.getGameProfile().name();
            boolean bot = !names.add(name) || (player.isInvisible() && player.isSpectator());
            if (bot && (!wait80.get() || player.tickCount >= 80)) {
               BOTS.add(player.getId());
            }
         }
         BOTS.removeIf(id -> {
            Entity entity = level.getEntity(id);
            return entity == null || (removeDead.get() && !entity.isAlive()) || !seenIds.contains(id);
         });
      }).whenDisabled(BOTS::clear);
   }

   private static RavenModule chatLogger() {
      RavenModule m = m("chat-logger", "Chat Logger", "Writes received chat packets to raven-chat.log.");
      return m.onPacketReceive(ev -> {
         String name = ev.packet.getClass().getSimpleName();
         if (!name.contains("Chat")) {
            return;
         }
         try {
            Files.writeString(Path.of("raven-chat.log"), String.valueOf(ev.packet) + System.lineSeparator(), StandardCharsets.UTF_8,
               StandardOpenOption.CREATE, StandardOpenOption.APPEND);
         } catch (Exception ignored) {
         }
      });
   }

   private static boolean placeUnderAhead(Minecraft mc, LocalPlayer player, Direction dir, boolean tower) {
      if (player == null || mc.level == null || mc.gameMode == null) {
         return false;
      }
      BlockPos below = player.blockPosition().below();
      BlockPos target;
      BlockPos neighbour;
      Direction face;
      if (!mc.level.getBlockState(below).isAir()) {
         target = below.relative(dir);
         neighbour = below;
         face = Direction.UP;
      } else {
         target = below;
         neighbour = null;
         face = Direction.UP;
         for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos side = below.relative(d);
            if (!mc.level.getBlockState(side).isAir()) {
               neighbour = side;
               face = d.getOpposite();
               break;
            }
         }
         if (neighbour == null) {
            return false;
         }
      }
      if (!mc.level.getBlockState(target).isAir()) {
         return false;
      }
      int slot = RavenUtil.findBlockSlot(player);
      if (slot < 0) {
         return false;
      }
      RavenUtil.swapTo(player, slot);
      Vec3 hit = new Vec3(neighbour.getX() + 0.5 + face.getStepX() * 0.45, neighbour.getY() + 0.5 + face.getStepY() * 0.45, neighbour.getZ() + 0.5 + face.getStepZ() * 0.45);
      mc.gameMode.useItemOn(player, InteractionHand.MAIN_HAND, new BlockHitResult(hit, face, neighbour, false));
      player.swing(InteractionHand.MAIN_HAND);
      if (tower && mc.options.keyJump.isDown() && player.onGround()) {
         player.jumpFromGround();
      }
      return true;
   }

   private static Direction facing(LocalPlayer player) {
      Vec3 look = Vec3.directionFromRotation(0.0F, player.getYRot());
      if (Math.abs(look.x) > Math.abs(look.z)) {
         return look.x > 0.0 ? Direction.EAST : Direction.WEST;
      }
      return look.z > 0.0 ? Direction.SOUTH : Direction.NORTH;
   }

   private static RavenModule scaffold() {
      RavenModule m = m("scaffold", "Scaffold", "Automatically places blocks under and ahead of you.");
      BooleanSetting shift = m.bool("shift", "Shift", true);
      NumberSetting rotationSpeed = m.num("rotation-speed", "Rotation speed", 5.0F, 1.0F, 20.0F);
      BooleanSetting render = m.bool("render", "Render", false);
      NumberSetting red = m.num("render-r", "RenderColor-R", 255.0F, 0.0F, 255.0F);
      NumberSetting green = m.num("render-g", "RenderColor-G", 255.0F, 0.0F, 255.0F);
      NumberSetting blue = m.num("render-b", "RenderColor-B", 255.0F, 0.0F, 255.0F);
      NumberSetting alpha = m.num("render-a", "RenderAlpha", 120.0F, 0.0F, 255.0F);
      return m.onTick(ev -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer player = mc.player;
         if (player == null || mc.level == null || mc.gameMode == null || mc.screen != null) {
            return;
         }
         if (shift.get() && player.onGround()) {
            mc.options.keyShift.setDown(true);
         }
         placeUnderAhead(mc, player, facing(player), mc.options.keyJump.isDown());
      }).onRender3D(ev -> {
         if (render.get() && RavenUtil.mc().player != null) {
            BlockPos pos = RavenUtil.mc().player.blockPosition().relative(facing(RavenUtil.mc().player));
            int argb = ((int)alpha.get() << 24) | ((int)red.get() << 16) | ((int)green.get() << 8) | (int)blue.get();
            net.minecraft.gizmos.Gizmos.cuboid(pos, net.minecraft.gizmos.GizmoStyle.strokeAndFill(argb, 1.5F, argb & 0x00FFFFFF | 40 << 24)).setAlwaysOnTop();
         }
      }).whenDisabled(() -> RavenUtil.setKey(RavenUtil.mc().options.keyShift, false));
   }

   private static RavenModule scaffoldPlus() {
      RavenModule m = m("scaffold-plus", "Scaffold+", "Scaffold with tower and safe walk.");
      BooleanSetting tower = m.bool("tower", "Tower", true);
      BooleanSetting keepY = m.bool("keep-y", "Keep Y", false);
      BooleanSetting safeWalk = m.bool("safe-walk", "SafeWalk (Eagle)", false);
      BooleanSetting disableSprint = m.bool("disable-sprint", "Disable Sprint", true);
      ModeSetting rotations = m.mode("rotations", "Rotations", "Reverse", "Reverse", "Normal", "None");
      NumberSetting delayMs = m.num("delay", "Delay (ms)", 50.0F, 0.0F, 500.0F);
      NumberSetting extend = m.num("extend", "Extend", 0.0F, 0.0F, 1.0F, 0.05F);
      BooleanSetting renderTarget = m.bool("render-target", "Render Target", false);
      long[] next = {0L};
      return m.onTick(ev -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer player = mc.player;
         if (player == null || mc.level == null || mc.gameMode == null || mc.screen != null || now() < next[0]) {
            return;
         }
         if (disableSprint.get()) {
            player.setSprinting(false);
         }
         if (safeWalk.get() && player.onGround()) {
            mc.options.keyShift.setDown(true);
         }
         if (placeUnderAhead(mc, player, facing(player), tower.get() && mc.options.keyJump.isDown())) {
            next[0] = now() + (long)delayMs.getInt();
         }
      }).whenDisabled(() -> RavenUtil.setKey(RavenUtil.mc().options.keyShift, false));
   }

   private static RavenModule enhancedScaffold() {
      RavenModule m = m("enhanced-scaffold", "EnhancedScaffold", "Advanced block placement.");
      ModeSetting mode = m.mode("mode", "Mode", "Normal", "Normal", "Tower", "Snap");
      BooleanSetting rotate = m.bool("rotate", "Rotate", true);
      BooleanSetting fastPlace = m.bool("fast-place", "Fast Place", true);
      BooleanSetting antiFall = m.bool("anti-fall", "Anti Fall", true);
      BooleanSetting diagonal = m.bool("diagonal", "Diagonal Mode", false);
      BooleanSetting eagle = m.bool("eagle", "Eagle", false);
      BooleanSetting safeWalk = m.bool("safe-walk", "Safe Walk", true);
      BooleanSetting tower = m.bool("tower", "Tower", true);
      ModeSetting towerMode = m.mode("tower-mode", "Tower Mode", "Normal", "Normal", "Fast", "Static");
      NumberSetting towerSpeed = m.num("tower-speed", "Tower Speed", 1.0F, 0.1F, 5.0F, 0.1F);
      ModeSetting blockSwitch = m.mode("block-switch", "Block Switch", "Normal", "Normal", "Smart");
      NumberSetting switchDelay = m.num("switch-delay", "Switch Delay", 100.0F, 0.0F, 1000.0F);
      NumberSetting expandRadius = m.num("expand-radius", "Expand Radius", 0.0F, 0.0F, 2.0F, 0.1F);
      NumberSetting placeSpeed = m.num("place-speed", "Place Speed", 1.0F, 0.1F, 5.0F, 0.1F);
      NumberSetting placeDelay = m.num("place-delay", "Place Delay", 50.0F, 0.0F, 500.0F);
      NumberSetting reach = m.num("reach", "Reach", 4.5F, 1.0F, 6.0F, 0.1F);
      NumberSetting rotationSpeed = m.num("rotation-speed", "Rotation Speed", 10.0F, 1.0F, 50.0F);
      BooleanSetting showBlockCount = m.bool("show-block-count", "Show Block Count", true);
      BooleanSetting showInfo = m.bool("show-info", "Show Info", true);
      long[] next = {0L};
      return m.onTick(ev -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer player = mc.player;
         if (player == null || mc.level == null || mc.gameMode == null || mc.screen != null || now() < next[0]) {
            return;
         }
         if (safeWalk.get() && player.onGround()) {
            mc.options.keyShift.setDown(true);
         }
         if (antiFall.get() && player.onGround() && !player.horizontalCollision && (player.zza == 0.0F && player.xxa == 0.0F)) {
            mc.options.keyShift.setDown(true);
         }
         boolean towerNow = tower.get() && mode.is("Tower") && mc.options.keyJump.isDown();
         if (placeUnderAhead(mc, player, facing(player), towerNow)) {
            next[0] = now() + (long)Math.max(0.0F, placeDelay.get() / Math.max(0.1F, placeSpeed.get()));
         }
      }).onRender2D(ev -> {
         LocalPlayer player = RavenUtil.mc().player;
         if (player == null || !(showBlockCount.get() || showInfo.get())) {
            return;
         }
         int count = 0;
         for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.getItem() instanceof BlockItem) {
               count += stack.getCount();
            }
         }
         String text = (showBlockCount.get() ? "Blocks: " + count + "  " : "") + (showInfo.get() ? "EnhancedScaffold" : "");
         ev.graphics.drawString(RavenUtil.mc().font, text.trim(), 5, 5, 0xFFFFFFFF, true);
      }).whenDisabled(() -> RavenUtil.setKey(RavenUtil.mc().options.keyShift, false));
   }

   private static RavenModule xRay() {
      RavenModule m = m("x-ray", "XRay", "See through walls.");
      BooleanSetting ores = m.bool("ores", "Show Ores", true);
      BooleanSetting lava = m.bool("lava", "Show Lava", true);
      BooleanSetting water = m.bool("water", "Show Water", true);
      BooleanSetting redstone = m.bool("redstone", "Show Redstone", true);
      BooleanSetting spawners = m.bool("spawners", "Show Spawners", true);
      BooleanSetting chests = m.bool("chests", "Show Chests", true);
      BooleanSetting diamondsOnly = m.bool("diamonds-only", "Diamonds Only", false);
      BooleanSetting fadeDistant = m.bool("fade-distant", "Fade Distant", false);
      NumberSetting renderDistance = m.num("render-distance", "Render Distance", 64.0F, 8.0F, 256.0F);
      NumberSetting opacity = m.num("opacity", "Opacity", 200.0F, 0.0F, 255.0F);
      NumberSetting lineWidth = m.num("line-width", "Line Width", 1.0F, 0.5F, 5.0F, 0.5F);
      return m.whenEnabled(() -> {
         XrayModule spectreXray = ModuleRegistry.get(XrayModule.class);
         if (spectreXray != null && !spectreXray.isEnabled()) {
            spectreXray.setEnabled(true);
         }
      }).whenDisabled(() -> {
         XrayModule spectreXray = ModuleRegistry.get(XrayModule.class);
         if (spectreXray != null && spectreXray.isEnabled()) {
            spectreXray.setEnabled(false);
         }
      });
   }
}

package net.spectre.client.module.impl.raven;

import java.util.HashSet;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ServerboundKeepAlivePacket;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundSwingPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.spectre.client.module.ClientModule;
import net.spectre.client.module.ModuleCategory;
import net.spectre.client.module.setting.BooleanSetting;
import net.spectre.client.module.setting.ModeSetting;
import net.spectre.client.module.setting.NumberSetting;
import net.spectre.client.module.setting.StringSetting;
import org.lwjgl.glfw.GLFW;

/** Other modules ported from Raven B++. */
@Environment(EnvType.CLIENT)
public final class RavenOtherModules {
   public static final String NAME_HIDER_ALIAS = "TheHonoredRaven";

   private RavenOtherModules() {
   }

   private static RavenModule m(String id, String name, String description) {
      return new RavenModule("raven-" + id, "Raven " + name, description, ModuleCategory.RAVEN_OTHER);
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
      return java.util.List.of(blink(), disabler(), fakeChat(), fakeLag(), middleClick(), nameHider(), spectatorDetector(), spin(), waterBucket());
   }

   private static RavenModule blink() {
      RavenModule m = m("blink-other", "Blink (Buffer)", "Buffers packets and releases them after a delay.");
      NumberSetting maxPackets = m.num("max-packets", "Max Packets", 50.0F, 10.0F, 200.0F, 5.0F);
      NumberSetting delay = m.num("delay", "Auto Release Delay (ms)", 1000.0F, 100.0F, 5000.0F, 100.0F);
      BooleanSetting onlyMovement = m.bool("only-movement", "Only Movement", false);
      BooleanSetting showPackets = m.bool("show-packets", "Show Packets Count", true);
      BooleanSetting autoRelease = m.bool("auto-release", "Auto Release", true);
      Queue<Packet<?>> queue = new ConcurrentLinkedQueue<>();
      boolean[] flushing = {false};
      long[] lastRelease = {now()};
      Runnable flush = () -> {
         flushing[0] = true;
         RavenUtil.flush(queue);
         flushing[0] = false;
         lastRelease[0] = now();
      };
      return m.onPacketSend(ev -> {
         LocalPlayer player = RavenUtil.mc().player;
         if (flushing[0] || player == null || ev.packet instanceof ServerboundKeepAlivePacket) {
            return;
         }
         if (!player.onGround() && !player.getAbilities().flying) {
            return;
         }
         if (onlyMovement.get() && !(ev.packet instanceof ServerboundMovePlayerPacket || ev.packet instanceof ServerboundPlayerActionPacket || ev.packet instanceof ServerboundSwingPacket)) {
            return;
         }
         if (autoRelease.get() && now() - lastRelease[0] > delay.getInt() && !queue.isEmpty()) {
            flush.run();
            return;
         }
         ev.setCancelled(true);
         queue.add(ev.packet);
         if (queue.size() >= maxPackets.getInt()) {
            flush.run();
         }
      }).onRender2D(ev -> {
         if (!showPackets.get()) {
            return;
         }
         int color = queue.size() > maxPackets.getInt() * 0.8 ? 0xFFFF0000 : 0xFF00FF00;
         String text = "Blink: " + queue.size() + " packets";
         int x = ev.graphics.guiWidth() / 2 - RavenUtil.mc().font.width(text) / 2;
         int y = ev.graphics.guiHeight() - 30;
         ev.graphics.fill(x - 4, y - 3, x + RavenUtil.mc().font.width(text) + 4, y + 10, 0x88000000);
         ev.graphics.drawString(RavenUtil.mc().font, text, x, y, color, true);
      }).whenDisabled(flush);
   }

   private static RavenModule disabler() {
      RavenModule m = m("disabler", "Disabler", "Delays packets to confuse anti-cheats.");
      ModeSetting mode = m.mode("mode", "Mode", "MMCSafe", "MMCSafe", "Grim", "Watchdog");
      NumberSetting delayMin = m.num("delay-min", "MMCSafe Delay min", 77.0F, 10.0F, 200.0F);
      NumberSetting delayMax = m.num("delay-max", "MMCSafe Delay max", 80.0F, 10.0F, 200.0F);
      Queue<Packet<?>> queue = new ConcurrentLinkedQueue<>();
      boolean[] flushing = {false};
      long[] releaseAt = {0L};
      Runnable flush = () -> {
         flushing[0] = true;
         RavenUtil.flush(queue);
         flushing[0] = false;
         releaseAt[0] = now() + delay(delayMin.getInt(), delayMax.getInt());
      };
      return m.onPacketSend(ev -> {
         if (flushing[0] || queue.size() >= 100) {
            if (queue.size() >= 100) {
               flush.run();
            }
            return;
         }
         if (ev.packet instanceof ServerboundMovePlayerPacket || ev.packet instanceof ServerboundUseItemOnPacket || ev.packet instanceof ServerboundUseItemPacket || ev.packet instanceof ServerboundPlayerActionPacket) {
            ev.setCancelled(true);
            queue.add(ev.packet);
         }
      }).onTick(ev -> {
         if (!queue.isEmpty() && now() >= releaseAt[0]) {
            flush.run();
         }
      }).whenEnabled(() -> releaseAt[0] = now() + delay(delayMin.getInt(), delayMax.getInt())).whenDisabled(flush);
   }

   private static RavenModule fakeChat() {
      RavenModule m = m("fake-chat", "Fake Chat", "Sends a fake chat message to your own chat.");
      StringSetting message = m.text("message", "Message", "&eThis is a fake chat message.");
      return m.whenEnabled(() -> {
         String text = message.get().replace('&', '\u00a7');
         for (String line : text.split("\\\\n")) {
            RavenUtil.msg(line);
         }
         m.stop();
      });
   }

   private static RavenModule fakeLag() {
      RavenModule m = m("fake-lag", "FakeLag", "Delays packet sending.");
      ModeSetting mode = m.mode("mode", "Mode", "NORMAL", "NORMAL", "BURST", "SMOOTH", "SMART");
      BooleanSetting onlyOnAttack = m.bool("only-attack", "Only on Attack", false);
      BooleanSetting onlyOnBreak = m.bool("only-break", "Only on Break", false);
      BooleanSetting onlyOnPlace = m.bool("only-place", "Only on Place", false);
      BooleanSetting debug = m.bool("debug", "Debug Mode", false);
      NumberSetting maxPackets = m.num("max-packets", "Max Packets", 50.0F, 10.0F, 200.0F, 5.0F);
      NumberSetting lagTime = m.num("lag-time", "Lag Time (ms)", 1000.0F, 100.0F, 5000.0F, 100.0F);
      NumberSetting releaseRate = m.num("release-rate", "Release Rate", 10.0F, 1.0F, 50.0F);
      Queue<Packet<?>> queue = new ConcurrentLinkedQueue<>();
      boolean[] flushing = {false};
      long[] lastRelease = {0L};
      long[] lastAttack = {0L};
      Runnable flush = () -> {
         flushing[0] = true;
         int count = 0;
         while (!queue.isEmpty() && count < Math.max(1, releaseRate.getInt() * 10)) {
            Packet<?> packet = queue.poll();
            if (packet != null) {
               RavenUtil.send(packet);
               count++;
            }
         }
         flushing[0] = false;
         if (queue.isEmpty()) {
            lastRelease[0] = now();
         }
      };
      return m.onAttack(ev -> lastAttack[0] = now()).onPacketSend(ev -> {
         if (flushing[0]) {
            return;
         }
         boolean anyFilter = onlyOnAttack.get() || onlyOnBreak.get() || onlyOnPlace.get();
         if (anyFilter) {
            boolean allow = (onlyOnAttack.get() && now() - lastAttack[0] < 1000L)
               || (onlyOnBreak.get() && ev.packet instanceof ServerboundPlayerActionPacket)
               || (onlyOnPlace.get() && ev.packet instanceof ServerboundUseItemOnPacket);
            if (!allow) {
               return;
            }
         }
         ev.setCancelled(true);
         queue.add(ev.packet);
         if (queue.size() >= maxPackets.getInt()) {
            flush.run();
         }
      }).onTick(ev -> {
         if (!queue.isEmpty() && now() - lastRelease[0] >= lagTime.getInt()) {
            flush.run();
         }
         if (debug.get() && queue.size() > 0 && RavenUtil.mc().player != null && RavenUtil.mc().player.tickCount % 20 == 0) {
            RavenUtil.msg("FakeLag queue: " + queue.size());
         }
      }).whenDisabled(() -> {
         flushing[0] = true;
         RavenUtil.flush(queue);
         flushing[0] = false;
      });
   }

   private static RavenModule middleClick() {
      RavenModule m = m("middle-click", "Middleclick", "Does an action on middle click.");
      BooleanSetting showHelp = m.bool("show-help", "Show friend help in chat", true);
      ModeSetting action = m.mode("action", "On click", "Pearl", "Pearl", "Friend", "Gap");
      boolean[] pressed = {false};
      return m.onTick(ev -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer player = mc.player;
         if (player == null || mc.screen != null) {
            pressed[0] = false;
            return;
         }
         boolean down = GLFW.glfwGetMouseButton(mc.getWindow().handle(), GLFW.GLFW_MOUSE_BUTTON_MIDDLE) == GLFW.GLFW_PRESS;
         if (down && !pressed[0]) {
            pressed[0] = true;
            switch (action.get()) {
               case "Pearl" -> {
                  int slot = RavenUtil.findHotbar(player, stack -> stack.is(Items.ENDER_PEARL));
                  if (slot >= 0) {
                     RavenUtil.swapTo(player, slot);
                     RavenUtil.useItem(player);
                  }
               }
               case "Gap" -> {
                  int slot = RavenUtil.findHotbar(player, stack -> stack.is(Items.GOLDEN_APPLE) || stack.is(Items.ENCHANTED_GOLDEN_APPLE));
                  if (slot >= 0) {
                     RavenUtil.swapTo(player, slot);
                     RavenUtil.useItem(player);
                  }
               }
               default -> {
                  if (showHelp.get()) {
                     RavenUtil.msg("[Raven] Middleclick Friend: use the Friends list to add a player.");
                  }
                  var hit = player.pick(64.0, 1.0F, false);
                  RavenUtil.msg("[Raven] Middleclick at " + (int)hit.getLocation().x + ", " + (int)hit.getLocation().y + ", " + (int)hit.getLocation().z);
               }
            }
         } else if (!down) {
            pressed[0] = false;
         }
      });
   }

   private static RavenModule nameHider() {
      RavenModule m = m("name-hider", "Name Hider", "Replaces your name in chat with an alias.");
      StringSetting alias = m.text("alias", "Name", NAME_HIDER_ALIAS);
      return m.whenEnabled(() -> RavenUtil.msg("[Raven] Name Hider active with alias: " + alias.get()));
   }

   private static RavenModule spectatorDetector() {
      RavenModule m = m("spectator-detector", "SpectatorDetector", "Warns you when a player might be spectating you.");
      Set<String> spectators = new HashSet<>();
      int[] ticks = {0};
      return m.onTick(ev -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer self = mc.player;
         if (self == null || mc.level == null || ++ticks[0] % 20 != 0) {
            return;
         }
         for (Player player : mc.level.players()) {
            if (player == self) {
               continue;
            }
            boolean spectating = player.isInvisible() && player.getY() > self.getY() && (player.isSpectator() || player.getAbilities().flying);
            String name = player.getGameProfile().name();
            if (spectating && spectators.add(name)) {
               RavenUtil.msg("[!] " + name + " might be spectating you.");
            } else if (!spectating) {
               spectators.remove(name);
            }
         }
      }).whenDisabled(spectators::clear);
   }

   private static RavenModule spin() {
      RavenModule m = m("spin-other", "Spin", "Spins your camera by a set number of degrees.");
      ModeSetting mode = m.mode("mode", "Mode", "SMOOTH", "SMOOTH", "LINEAR");
      NumberSetting fov = m.num("fov", "fov", 30.0F, -360.0F, 360.0F);
      NumberSetting time = m.num("time", "time (ms)", 200.0F, 0.0F, 1000.0F);
      float[] startYaw = {0.0F};
      long[] startTime = {0L};
      return m.persistent(false).whenEnabled(() -> {
         LocalPlayer player = RavenUtil.mc().player;
         startYaw[0] = player != null ? player.getYRot() : 0.0F;
         startTime[0] = now();
      }).onTick(ev -> {
         LocalPlayer player = RavenUtil.mc().player;
         if (player == null) {
            m.stop();
            return;
         }
         long duration = Math.max(1L, (long)time.get());
         float progress = Math.min(1.0F, (float)(now() - startTime[0]) / duration);
         float eased = mode.is("LINEAR") ? progress : (float)(0.5 * Math.sin(Math.toRadians(180.0 * (progress - 0.5))) + 0.5);
         float yaw = startYaw[0] + fov.get() * eased;
         player.setYRot(yaw);
         player.yRotO = yaw;
         if (progress >= 1.0F) {
            m.stop();
         }
      });
   }

   private static RavenModule waterBucket() {
      RavenModule m = m("water-bucket", "Water bucket", "Places water under you while falling.");
      NumberSetting fallDistance = m.num("fall-distance", "Fall Distance", 3.0F, 0.0F, 20.0F, 0.5F);
      int[] restore = {-1};
      int[] restoreAt = {0};
      return m.onTick(ev -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer player = mc.player;
         if (player == null || mc.level == null || mc.gameMode == null) {
            return;
         }
         if (restore[0] >= 0 && player.tickCount >= restoreAt[0]) {
            RavenUtil.swapTo(player, restore[0]);
            restore[0] = -1;
         }
         if (player.onGround() || player.fallDistance < fallDistance.get() || player.getDeltaMovement().y >= 0.0) {
            return;
         }
         for (int i = 1; i <= 3; i++) {
            if (!RavenUtil.isAir(mc, player.blockPosition().below(i))) {
               return;
            }
         }
         int slot = RavenUtil.findHotbar(player, stack -> stack.is(Items.WATER_BUCKET));
         if (slot < 0) {
            return;
         }
         restore[0] = player.getInventory().getSelectedSlot();
         restoreAt[0] = player.tickCount + 2;
         RavenUtil.swapTo(player, slot);
         player.setXRot(90.0F);
         player.xRotO = 90.0F;
         RavenUtil.useItem(player);
      });
   }
}

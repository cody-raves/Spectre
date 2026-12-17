package net.spectre.client.module.impl.combat;

import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.spectre.client.event.Stage;
import net.spectre.client.event.impl.PacketReceiveNettyEvent;
import net.spectre.client.event.impl.PacketSendEvent;
import net.spectre.client.event.impl.Render3DEvent;
import net.spectre.client.event.impl.TickEvent;
import net.spectre.client.module.ClientModule;
import net.spectre.client.module.ModuleCategory;
import net.spectre.client.module.setting.BooleanSetting;
import net.spectre.client.module.setting.ModeSetting;
import net.spectre.client.module.setting.NumberSetting;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundEntityPositionSyncPacket;
import net.minecraft.network.protocol.game.ClientboundMoveEntityPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Environment(EnvType.CLIENT)
public final class BlinkModule extends ClientModule {
   private static final Logger LOGGER = LoggerFactory.getLogger("Spectre");
   private static final int MAX_BREADCRUMBS = 4096;
   private static final int MAX_HELD = 4096;
   private static final int TRAIL_COLOR = 0xFF61DDC9;

   private final ModeSetting direction = this.addSetting(
      "direction", new ModeSetting("Direction", "Outgoing Only", "Outgoing Only", "Bi-directional")
   );
   private final ModeSetting type = this.addSetting("type", new ModeSetting("Type", "All", "All", "Movement Only"));
   private final BooleanSetting breadcrumbs = this.addSetting("breadcrumbs", new BooleanSetting("Breadcrumbs", true));
   private final BooleanSetting spawnFake = this.addSetting("spawn-fake", new BooleanSetting("Spawn Fake", false));
   private final BooleanSetting autoSend = this.addSetting("auto-send", new BooleanSetting("Auto Send", false));
   private final NumberSetting sendThreshold = this.addSetting(
      "send-threshold", new NumberSetting("Send Threshold", 100.0F, 1.0F, 2000.0F).step(1.0F)
   );

   private final Queue<Packet<?>> outgoing = new ConcurrentLinkedQueue<>();
   private final Queue<Packet<?>> incoming = new ConcurrentLinkedQueue<>();
   private final List<Vec3> trail = new ArrayList<>();
   private RemotePlayer fake;
   private volatile boolean flushing;

   public BlinkModule() {
      super("blink", "Blink", "Chokes the packets you send to the server while enabled.", ModuleCategory.COMBAT);
      this.sendThreshold.visibleWhen(this.autoSend::get);
   }

   @Override
   public boolean persistEnabled() {
      return false;
   }

   @Override
   protected void onEnable() {
      this.outgoing.clear();
      this.incoming.clear();
      this.trail.clear();
      this.fake = null;
      this.on(TickEvent.TYPE, Stage.PRE, event -> this.onTick());
      this.on(PacketSendEvent.TYPE, this::onPacketSend);
      this.on(PacketReceiveNettyEvent.TYPE, this::onPacketReceive);
      this.on(Render3DEvent.TYPE, this::onRender);
   }

   @Override
   protected void onDisable() {
      this.flushAll();
      this.releaseFake();
      this.trail.clear();
   }

   private void onTick() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || mc.level == null) {
         this.requestDisable();
         return;
      }

      if (this.breadcrumbs.get()) {
         this.trail.add(mc.player.position());
         while (this.trail.size() > MAX_BREADCRUMBS) {
            this.trail.remove(0);
         }
      }

      if (this.fake == null && this.spawnFake.get()) {
         this.spawnFake(mc);
      }

      if (this.autoSend.get() && this.outgoing.size() >= this.sendThreshold.getInt()) {
         this.flushAll();
      }
   }

   private void onPacketSend(PacketSendEvent event) {
      if (this.flushing) {
         return;
      }

      if (this.type.is("Movement Only") && !(event.packet instanceof ServerboundMovePlayerPacket)) {
         return;
      }

      if (this.outgoing.size() < MAX_HELD) {
         this.outgoing.add(event.packet);
         event.setCancelled(true);
      }
   }

   private void onPacketReceive(PacketReceiveNettyEvent event) {
      if (this.flushing || !this.direction.is("Bi-directional")) {
         return;
      }

      if (this.type.is("Movement Only") && !(event.packet instanceof ClientboundMoveEntityPacket)
         && !(event.packet instanceof ClientboundEntityPositionSyncPacket)) {
         return;
      }

      if (this.incoming.size() < MAX_HELD) {
         this.incoming.add(event.packet);
         event.setCancelled(true);
      }
   }

   private void onRender(Render3DEvent event) {
      if (this.trail.isEmpty()) {
         return;
      }

      Vec3 origin = this.trail.get(0);
      if (this.breadcrumbs.get() && this.trail.size() >= 2) {
         Vec3 previous = this.trail.get(0);
         for (int i = 1; i < this.trail.size(); i++) {
            Vec3 point = this.trail.get(i);
            if (previous.distanceToSqr(point) > 1.0E-4) {
               Gizmos.line(previous, point, TRAIL_COLOR, 2.0F).setAlwaysOnTop();
            }
            previous = point;
         }
      }

      AABB marker = new AABB(
         origin.x - 0.3, origin.y, origin.z - 0.3, origin.x + 0.3, origin.y + 1.8, origin.z + 0.3
      );
      Gizmos.cuboid(marker, GizmoStyle.stroke(TRAIL_COLOR, 1.5F)).setAlwaysOnTop();
   }

   private void flushAll() {
      this.flushOutgoing();
      this.flushIncoming();
      this.flushOutgoing();
   }

   private void flushOutgoing() {
      Minecraft mc = Minecraft.getInstance();
      ClientPacketListener connection = mc.getConnection();
      if (connection == null) {
         this.outgoing.clear();
         return;
      }

      this.flushing = true;
      try {
         Packet<?> packet;
         while ((packet = this.outgoing.poll()) != null) {
            connection.send(packet);
         }
      } finally {
         this.flushing = false;
      }
   }

   private void flushIncoming() {
      Minecraft mc = Minecraft.getInstance();
      ClientPacketListener connection = mc.getConnection();
      if (connection == null) {
         this.incoming.clear();
         return;
      }

      this.flushing = true;
      try {
         Packet<?> packet;
         while ((packet = this.incoming.poll()) != null) {
            try {
               apply(packet, connection);
            } catch (RuntimeException error) {
               LOGGER.error("Blink dropped a held packet after release", error);
            }
         }
      } finally {
         this.flushing = false;
      }
   }

   @SuppressWarnings("unchecked")
   private static void apply(Packet<?> packet, ClientPacketListener listener) {
      ((Packet<ClientPacketListener>) packet).handle(listener);
   }

   private void spawnFake(Minecraft mc) {
      LocalPlayer player = mc.player;
      if (player == null || mc.level == null) {
         return;
      }

      GameProfile profile = new GameProfile(UUID.randomUUID(), player.getGameProfile().name());
      RemotePlayer ghost = new RemotePlayer(mc.level, profile);
      ghost.setPos(player.getX(), player.getY(), player.getZ());
      ghost.setYRot(player.getYRot());
      ghost.setXRot(player.getXRot());
      ghost.yHeadRot = player.yHeadRot;
      mc.level.addEntity(ghost);
      this.fake = ghost;
   }

   private void releaseFake() {
      Minecraft mc = Minecraft.getInstance();
      if (this.fake != null && mc.level != null) {
         mc.level.removeEntity(this.fake.getId(), Entity.RemovalReason.DISCARDED);
      }

      this.fake = null;
   }
}

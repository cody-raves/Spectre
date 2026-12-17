package net.spectre.client.module.impl.combat;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.spectre.client.event.Stage;
import net.spectre.client.event.impl.PacketReceiveNettyEvent;
import net.spectre.client.event.impl.PlayerAttackEntityEvent;
import net.spectre.client.event.impl.Render3DEvent;
import net.spectre.client.event.impl.TickEvent;
import net.spectre.client.module.ClientModule;
import net.spectre.client.module.ModuleCategory;
import net.spectre.client.module.setting.BooleanSetting;
import net.spectre.client.module.setting.ColorSetting;
import net.spectre.client.module.setting.NumberSetting;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundEntityPositionSyncPacket;
import net.minecraft.network.protocol.game.ClientboundMoveEntityPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Environment(EnvType.CLIENT)
public final class BackTrackModule extends ClientModule {
   private static final Logger LOGGER = LoggerFactory.getLogger("Spectre");
   private static final int MAX_HELD = 512;

   private final NumberSetting latency = this.addSetting(
      "latency", new NumberSetting("Latency", 250.0F, 50.0F, 1000.0F).step(25.0F)
   );
   private final NumberSetting targetDistance = this.addSetting(
      "target-distance", new NumberSetting("Target Distance", 6.0F, 1.0F, 32.0F).step(0.5F)
   );
   private final NumberSetting cooldown = this.addSetting(
      "cooldown", new NumberSetting("Cooldown", 2.0F, 0.0F, 10.0F).step(0.5F)
   );
   private final BooleanSetting render = this.addSetting("render-server-pos", new BooleanSetting("Render Server Pos", true));
   private final ColorSetting color = this.addSetting("color", new ColorSetting("Color", 0xFF61DDC9));

   private final Queue<Packet<?>> held = new ConcurrentLinkedQueue<>();
   private int targetId = -1;
   private long holdUntil;
   private long cooldownUntil;
   private Vec3 serverPos;
   private Vec3 lastTargetPos;

   public BackTrackModule() {
      super("backtrack", "BackTrack", "Temporarily delays position updates for a player you attack while they move away.", ModuleCategory.COMBAT);
      this.color.visibleWhen(this.render::get);
   }

   @Override
   public boolean persistEnabled() {
      return false;
   }

   @Override
   protected void onEnable() {
      this.resetState();
      this.on(TickEvent.TYPE, Stage.PRE, event -> this.onTick());
      this.on(PlayerAttackEntityEvent.TYPE, this::onAttack);
      this.on(PacketReceiveNettyEvent.TYPE, this::onPacketReceive);
      this.on(Render3DEvent.TYPE, this::onRender);
   }

   @Override
   protected void onDisable() {
      this.release();
      this.cooldownUntil = 0L;
   }

   private void onAttack(PlayerAttackEntityEvent event) {
      long now = System.currentTimeMillis();
      if (now < this.cooldownUntil || this.targetId != -1) {
         return;
      }

      if (!(event.target instanceof Player) || event.target.isRemoved()) {
         return;
      }

      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || mc.level == null) {
         return;
      }

      double range = this.targetDistance.get();
      if (event.target.distanceToSqr(mc.player) > range * range) {
         return;
      }

      this.targetId = event.target.getId();
      this.holdUntil = now + (long)this.latency.get();
      this.lastTargetPos = event.target.position();
      this.serverPos = null;
   }

   private void onTick() {
      if (this.targetId == -1) {
         return;
      }

      Minecraft mc = Minecraft.getInstance();
      Entity target = mc.level != null ? mc.level.getEntity(this.targetId) : null;
      if (target == null || target.isRemoved() || mc.player == null || System.currentTimeMillis() >= this.holdUntil) {
         this.release();
         return;
      }

      if (this.isMovingAway(mc, target)) {
         this.lastTargetPos = target.position();
      } else {
         this.release();
      }
   }

   private boolean isMovingAway(Minecraft mc, Entity target) {
      if (this.lastTargetPos == null) {
         return false;
      }

      double before = this.lastTargetPos.distanceTo(mc.player.position());
      double now = target.position().distanceTo(mc.player.position());
      return now > before + 1.0E-3;
   }

   private void onPacketReceive(PacketReceiveNettyEvent event) {
      if (this.targetId == -1) {
         return;
      }

      Packet<?> packet = event.packet;
      Vec3 heldPos = null;
      if (packet instanceof ClientboundEntityPositionSyncPacket sync) {
         if (sync.id() != this.targetId) {
            return;
         }
         heldPos = sync.values().position();
      } else if (packet instanceof ClientboundMoveEntityPacket move) {
         if (!move.hasPosition()) {
            return;
         }

         Minecraft mc = Minecraft.getInstance();
         Entity entity = mc.level != null ? move.getEntity(mc.level) : null;
         if (entity == null || entity.getId() != this.targetId) {
            return;
         }
      } else {
         return;
      }

      this.held.add(packet);
      if (heldPos != null) {
         this.serverPos = heldPos;
      }

      event.setCancelled(true);
      if (this.held.size() >= MAX_HELD) {
         this.release();
      }
   }

   private void onRender(Render3DEvent event) {
      if (!this.render.get() || this.targetId == -1 || this.serverPos == null) {
         return;
      }

      Vec3 pos = this.serverPos;
      AABB box = new AABB(pos.x - 0.3, pos.y, pos.z - 0.3, pos.x + 0.3, pos.y + 1.8, pos.z + 0.3);
      int argb = this.color.argb();
      Gizmos.cuboid(box, GizmoStyle.strokeAndFill(argb, 1.5F, this.color.argbWithAlpha(40))).setAlwaysOnTop();
   }

   private void release() {
      if (this.targetId != -1 || !this.held.isEmpty()) {
         this.flushHeld();
         this.cooldownUntil = System.currentTimeMillis() + (long)(this.cooldown.get() * 1000.0F);
      }

      this.targetId = -1;
      this.holdUntil = 0L;
      this.serverPos = null;
      this.lastTargetPos = null;
   }

   private void flushHeld() {
      Minecraft mc = Minecraft.getInstance();
      ClientPacketListener connection = mc.getConnection();
      try {
         Packet<?> packet;
         while ((packet = this.held.poll()) != null) {
            if (connection == null) {
               continue;
            }

            try {
               apply(packet, connection);
            } catch (RuntimeException error) {
               LOGGER.error("BackTrack failed to apply a held position packet", error);
            }
         }
      } finally {
         this.held.clear();
      }
   }

   @SuppressWarnings("unchecked")
   private static void apply(Packet<?> packet, ClientPacketListener listener) {
      ((Packet<ClientPacketListener>) packet).handle(listener);
   }

   private void resetState() {
      this.held.clear();
      this.targetId = -1;
      this.holdUntil = 0L;
      this.cooldownUntil = 0L;
      this.serverPos = null;
      this.lastTargetPos = null;
   }
}

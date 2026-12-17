package net.spectre.client.module.impl.client;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.spectre.client.chat.ModuleChat;
import net.spectre.client.event.Stage;
import net.spectre.client.event.impl.PlayerAttackEntityEvent;
import net.spectre.client.event.impl.TickEvent;
import net.spectre.client.module.ClientModule;
import net.spectre.client.module.ModuleCategory;
import net.spectre.client.module.setting.BooleanSetting;
import net.spectre.client.module.setting.NumberSetting;

@Environment(EnvType.CLIENT)
public final class AnticheatModule extends ClientModule {
   private static final long ALERT_COOLDOWN_MS = 8000L;
   private final BooleanSetting checkSelf = this.addSetting("check-self", new BooleanSetting("Check Self", true));
   private final BooleanSetting checkOthers = this.addSetting("check-others", new BooleanSetting("Check Other Players", true));
   private final BooleanSetting movementChecks = this.addSetting("movement-checks", new BooleanSetting("Movement Checks", true));
   private final NumberSetting speedThreshold = this.addSetting("speed-threshold", new NumberSetting("Speed Threshold", 0.60F, 0.45F, 1.20F).step(0.05F));
   private final NumberSetting hoverSeconds = this.addSetting("hover-seconds", new NumberSetting("Hover Time (seconds)", 2.0F, 1.0F, 8.0F).step(1.0F));
   private final BooleanSetting reachCheck = this.addSetting("reach-check", new BooleanSetting("Check Your Attack Reach", true));
   private final NumberSetting reachMargin = this.addSetting("reach-margin", new NumberSetting("Reach Margin", 0.75F, 0.25F, 2.0F).step(0.25F));
   private final Map<UUID, MovementTrack> tracks = new HashMap<>();
   private ClientLevel lastLevel;

   public AnticheatModule() {
      super("anticheat", "Anticheat", "Client-side heuristics for suspicious movement and your own attack reach. Flags are indicators, not proof.", ModuleCategory.CLIENT);
      this.speedThreshold.visibleWhen(this.movementChecks::get);
      this.hoverSeconds.visibleWhen(this.movementChecks::get);
      this.reachMargin.visibleWhen(this.reachCheck::get);
   }

   @Override
   protected void onEnable() {
      this.tracks.clear();
      this.lastLevel = null;
      this.on(TickEvent.TYPE, Stage.POST, event -> this.scanPlayers());
      this.on(PlayerAttackEntityEvent.TYPE, this::checkOwnAttack);
   }

   @Override
   protected void onDisable() {
      this.tracks.clear();
      this.lastLevel = null;
   }

   private void scanPlayers() {
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer self = mc.player;
      ClientLevel level = mc.level;
      if (self == null || level == null) {
         this.tracks.clear();
         this.lastLevel = null;
         return;
      }
      if (level != this.lastLevel) {
         this.tracks.clear();
         this.lastLevel = level;
      }

      Set<UUID> seen = new HashSet<>();
      for (AbstractClientPlayer player : level.players()) {
         boolean ownPlayer = player == self;
         if ((ownPlayer && !this.checkSelf.get()) || (!ownPlayer && !this.checkOthers.get())) {
            continue;
         }
         seen.add(player.getUUID());
         if (!this.movementChecks.get() || !this.canCheckMovement(player)) {
            this.tracks.remove(player.getUUID());
            continue;
         }
         this.checkMovement(player, ownPlayer);
      }
      this.tracks.keySet().removeIf(uuid -> !seen.contains(uuid));
   }

   private boolean canCheckMovement(AbstractClientPlayer player) {
      if (player.isSpectator() || player.isCreative() || player.isPassenger() || player.isFallFlying()
         || player.isInWater() || player.isInLava() || player.hasEffect(MobEffects.LEVITATION)) {
         return false;
      }
      if (player instanceof LocalPlayer local) {
         return !local.getAbilities().flying && !local.getAbilities().mayfly;
      }
      return true;
   }

   private void checkMovement(AbstractClientPlayer player, boolean ownPlayer) {
      UUID id = player.getUUID();
      MovementTrack track = this.tracks.computeIfAbsent(id, ignored -> new MovementTrack());
      Vec3 current = player.position();
      if (track.lastPosition != null) {
         double dx = current.x - track.lastPosition.x;
         double dy = current.y - track.lastPosition.y;
         double dz = current.z - track.lastPosition.z;
         double horizontal = Math.sqrt(dx * dx + dz * dz);

         // Large one-tick jumps are treated as teleports/lag corrections, not speed evidence.
         if (horizontal > 2.0 || Math.abs(dy) > 2.5) {
            track.fastTicks = 0;
            track.hoverTicks = 0;
         } else {
            if (this.canCheckSpeed(player) && horizontal > this.speedThreshold.get()) {
               track.fastTicks++;
            } else {
               track.fastTicks = 0;
            }
            if (track.fastTicks >= 3) {
               this.flag(track, "speed", player, ownPlayer,
                  String.format(Locale.ROOT, "movement %.2f blocks/tick", horizontal));
               track.fastTicks = 0;
            }

            if (!player.onGround() && Math.abs(dy) < 0.02) {
               track.hoverTicks++;
            } else {
               track.hoverTicks = 0;
            }
            if (track.hoverTicks >= this.hoverSeconds.getInt() * 20) {
               this.flag(track, "hover", player, ownPlayer, "hovering without flight effects or an ability to fly");
               track.hoverTicks = 0;
            }
         }
      }
      track.lastPosition = current;
   }

   private boolean canCheckSpeed(AbstractClientPlayer player) {
      return !player.hasEffect(MobEffects.SPEED) && !player.hasEffect(MobEffects.JUMP_BOOST);
   }

   private void checkOwnAttack(PlayerAttackEntityEvent event) {
      if (!this.reachCheck.get() || !this.checkSelf.get() || !(event.target instanceof Player target)) {
         return;
      }
      LocalPlayer self = Minecraft.getInstance().player;
      if (self == null || self.isCreative() || self.isSpectator()) {
         return;
      }
      double distance = self.distanceTo(target);
      double allowed = self.entityInteractionRange() + this.reachMargin.get();
      if (distance > allowed) {
         MovementTrack track = this.tracks.computeIfAbsent(self.getUUID(), ignored -> new MovementTrack());
         this.flag(track, "reach", self, true,
            String.format(Locale.ROOT, "attack distance %.2f blocks (expected at most %.2f)", distance, allowed));
      }
   }

   private void flag(MovementTrack track, String check, Player player, boolean ownPlayer, String evidence) {
      long now = System.currentTimeMillis();
      long previous = track.lastAlerts.getOrDefault(check, 0L);
      if (now - previous < ALERT_COOLDOWN_MS) {
         return;
      }
      track.lastAlerts.put(check, now);
      String subject = ownPlayer ? "you" : player.getGameProfile().name();
      ModuleChat.send(this, ModuleChat.body().warn("Suspicious indicator").text(" for ").name(subject)
         .text(": ").value(evidence).text(". Client-side estimate; verify manually."));
   }

   private static final class MovementTrack {
      private Vec3 lastPosition;
      private int fastTicks;
      private int hoverTicks;
      private final Map<String, Long> lastAlerts = new HashMap<>();
   }
}

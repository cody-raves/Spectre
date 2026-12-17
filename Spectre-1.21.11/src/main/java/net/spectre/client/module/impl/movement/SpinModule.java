package net.spectre.client.module.impl.movement;

import net.spectre.client.event.Stage;
import net.spectre.client.event.impl.TickEvent;
import net.spectre.client.module.ClientModule;
import net.spectre.client.module.ModuleCategory;
import net.spectre.client.module.setting.NumberSetting;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/** Spins the camera by a configured number of degrees, then turns itself off. Bind it to a key from the module menu. */
@Environment(EnvType.CLIENT)
public final class SpinModule extends ClientModule {
   private static final int SPIN_TICKS = 10;

   private final NumberSetting degrees = this.addSetting(
      "degrees", new NumberSetting("Degrees", 180.0F, -3600.0F, 3600.0F).step(15.0F)
   );

   private float startYaw;
   private int elapsed;

   public SpinModule() {
      super("spin", "Spin", "Spins your camera by the configured number of degrees.", ModuleCategory.MOVEMENT);
   }

   @Override
   public boolean persistEnabled() {
      return false;
   }

   @Override
   protected void onEnable() {
      this.on(TickEvent.TYPE, Stage.PRE, this::onPreTick);
      this.elapsed = 0;
      Minecraft mc = Minecraft.getInstance();
      this.startYaw = mc.player != null ? mc.player.getYRot() : 0.0F;
   }

   private void onPreTick(TickEvent event) {
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer player = mc.player;
      if (player == null) {
         this.requestDisable();
         return;
      }

      float total = this.degrees.get();
      this.elapsed++;
      float progress = Math.min((float)this.elapsed / (float)SPIN_TICKS, 1.0F);
      float eased = progress * progress * (3.0F - 2.0F * progress);
      float yaw = this.startYaw + total * eased;

      player.setYRot(yaw);
      player.yRotO = yaw;

      if (this.elapsed >= SPIN_TICKS) {
         this.requestDisable();
      }
   }
}

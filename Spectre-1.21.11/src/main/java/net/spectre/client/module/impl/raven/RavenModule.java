package net.spectre.client.module.impl.raven;

import java.util.function.Consumer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.spectre.client.event.Stage;
import net.spectre.client.event.impl.PacketReceiveNettyEvent;
import net.spectre.client.event.impl.PacketSendEvent;
import net.spectre.client.event.impl.PlayerAttackEntityEvent;
import net.spectre.client.event.impl.PlayerMoveEvent;
import net.spectre.client.event.impl.Render2DEvent;
import net.spectre.client.event.impl.Render3DEvent;
import net.spectre.client.event.impl.TickEvent;
import net.spectre.client.module.ClientModule;
import net.spectre.client.module.ModuleCategory;
import net.spectre.client.module.setting.BooleanSetting;
import net.spectre.client.module.setting.ColorSetting;
import net.spectre.client.module.setting.ModeSetting;
import net.spectre.client.module.setting.NumberSetting;
import net.spectre.client.module.setting.StringSetting;

/** Shared base for the modules ported from Raven B++. Each module wires its own callbacks. */
@Environment(EnvType.CLIENT)
public class RavenModule extends ClientModule {
   private Runnable enableAction;
   private Runnable disableAction;
   private Consumer<TickEvent> tickAction;
   private Consumer<TickEvent> postTickAction;
   private Consumer<PacketSendEvent> sendAction;
   private Consumer<PacketReceiveNettyEvent> receiveAction;
   private Consumer<Render3DEvent> render3dAction;
   private Consumer<Render2DEvent> render2dAction;
   private Consumer<PlayerMoveEvent> moveAction;
   private Consumer<PlayerAttackEntityEvent> attackAction;
   private boolean persistent = true;

   public RavenModule(String id, String name, String description, ModuleCategory category) {
      super(id, name, "Raven port: " + description, category);
   }

   public RavenModule(String id, String name, String description, ModuleCategory category, boolean rawDescription) {
      super(id, name, rawDescription ? description : "Raven port: " + description, category);
   }

   public RavenModule persistent(boolean value) {
      this.persistent = value;
      return this;
   }

   @Override
   public boolean persistEnabled() {
      return this.persistent;
   }

   public RavenModule whenEnabled(Runnable action) {
      this.enableAction = action;
      return this;
   }

   public RavenModule whenDisabled(Runnable action) {
      this.disableAction = action;
      return this;
   }

   public RavenModule onTick(Consumer<TickEvent> action) {
      this.tickAction = action;
      return this;
   }

   public RavenModule onPostTick(Consumer<TickEvent> action) {
      this.postTickAction = action;
      return this;
   }

   public RavenModule onPacketSend(Consumer<PacketSendEvent> action) {
      this.sendAction = action;
      return this;
   }

   public RavenModule onPacketReceive(Consumer<PacketReceiveNettyEvent> action) {
      this.receiveAction = action;
      return this;
   }

   public RavenModule onRender3D(Consumer<Render3DEvent> action) {
      this.render3dAction = action;
      return this;
   }

   public RavenModule onRender2D(Consumer<Render2DEvent> action) {
      this.render2dAction = action;
      return this;
   }

   public RavenModule onMove(Consumer<PlayerMoveEvent> action) {
      this.moveAction = action;
      return this;
   }

   public RavenModule onAttack(Consumer<PlayerAttackEntityEvent> action) {
      this.attackAction = action;
      return this;
   }

   public final void stop() {
      this.requestDisable();
   }

   public BooleanSetting bool(String id, String name, boolean value) {
      return this.addSetting(id, new BooleanSetting(name, value));
   }

   public NumberSetting num(String id, String name, float value, float min, float max) {
      return this.num(id, name, value, min, max, 1.0F);
   }

   public NumberSetting num(String id, String name, float value, float min, float max, float step) {
      return this.addSetting(id, new NumberSetting(name, value, min, max).step(step));
   }

   public ModeSetting mode(String id, String name, String value, String... modes) {
      return this.addSetting(id, new ModeSetting(name, value, modes));
   }

   public ColorSetting color(String id, String name, int argb) {
      return this.addSetting(id, new ColorSetting(name, argb));
   }

   public StringSetting text(String id, String name, String value) {
      return this.addSetting(id, new StringSetting(name, value));
   }

   @Override
   protected void onEnable() {
      if (this.tickAction != null) {
         this.on(TickEvent.TYPE, Stage.PRE, this.tickAction);
      }

      if (this.postTickAction != null) {
         this.on(TickEvent.TYPE, Stage.POST, this.postTickAction);
      }

      if (this.sendAction != null) {
         this.on(PacketSendEvent.TYPE, this.sendAction);
      }

      if (this.receiveAction != null) {
         this.on(PacketReceiveNettyEvent.TYPE, this.receiveAction);
      }

      if (this.render3dAction != null) {
         this.on(Render3DEvent.TYPE, this.render3dAction);
      }

      if (this.render2dAction != null) {
         this.on(Render2DEvent.TYPE, this.render2dAction);
      }

      if (this.moveAction != null) {
         this.on(PlayerMoveEvent.TYPE, this.moveAction);
      }

      if (this.attackAction != null) {
         this.on(PlayerAttackEntityEvent.TYPE, this.attackAction);
      }

      if (this.enableAction != null) {
         this.enableAction.run();
      }
   }

   @Override
   protected void onDisable() {
      if (this.disableAction != null) {
         this.disableAction.run();
      }
   }
}

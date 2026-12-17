package net.spectre.client.module.impl.raven;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.spectre.client.module.setting.BooleanSetting;
import net.spectre.client.module.setting.NumberSetting;

/** Bridge between the Raven HitBox module and the entity mixin. */
@Environment(EnvType.CLIENT)
public final class RavenHitBox {
   public static volatile RavenModule module;
   public static volatile NumberSetting extra;
   public static volatile BooleanSetting vertical;

   private RavenHitBox() {
   }

   public static AABB expand(Entity entity, AABB box) {
      RavenModule current = module;
      if (current == null || !current.isEnabled() || !(entity instanceof LivingEntity) || entity == Minecraft.getInstance().player) {
         return null;
      }
      NumberSetting amount = extra;
      if (amount == null || amount.get() <= 0.0F) {
         return null;
      }
      double value = amount.get();
      double y = vertical != null && vertical.get() ? value : 0.0;
      return box.inflate(value, y, value);
   }
}

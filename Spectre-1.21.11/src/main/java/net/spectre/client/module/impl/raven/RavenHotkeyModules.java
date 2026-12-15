package net.spectre.client.module.impl.raven;

import java.util.function.Predicate;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.spectre.client.module.ClientModule;
import net.spectre.client.module.ModuleCategory;
import net.spectre.client.module.setting.BooleanSetting;
import net.spectre.client.module.setting.NumberSetting;

/** Hotkey modules ported from Raven B++. */
@Environment(EnvType.CLIENT)
public final class RavenHotkeyModules {
   private RavenHotkeyModules() {
   }

   private static RavenModule m(String id, String name, String description) {
      return new RavenModule("raven-" + id, "Raven " + name, description, ModuleCategory.RAVEN_HOTKEY);
   }

   public static java.util.List<ClientModule> create() {
      return java.util.List.of(armour(), blocks(), healing(), ladders(), pearl(), trajectories(), weapon());
   }

   private static RavenModule slotHotkey(String id, String name, String description, Predicate<ItemStack> filter) {
      RavenModule m = m(id, name, description);
      BooleanSetting prefer = m.bool("prefer-slot", "Prefer a slot", false);
      NumberSetting slot = m.num("slot", "Prefer wich slot", 5.0F, 1.0F, 9.0F);
      return m.whenEnabled(() -> {
         LocalPlayer player = RavenUtil.mc().player;
         if (player != null) {
            int found = RavenUtil.findHotbar(player, filter, prefer.get() ? slot.getInt() - 1 : -1);
            if (found >= 0) {
               RavenUtil.swapTo(player, found);
            }
         }
         m.stop();
      });
   }

   private static RavenModule armour() {
      RavenModule m = m("armour", "Armour", "Selects an armour piece from your hotbar and equips it.");
      BooleanSetting ignoreEquipped = m.bool("ignore-equipped", "Ignore if already equipped", true);
      return m.whenEnabled(() -> {
         LocalPlayer player = RavenUtil.mc().player;
         if (player != null) {
            int slot = RavenUtil.findHotbar(player, RavenUtil::isArmor);
            if (slot >= 0) {
               RavenUtil.swapTo(player, slot);
               RavenUtil.useItem(player);
            }
         }
         m.stop();
      });
   }

   private static RavenModule blocks() {
      return slotHotkey("blocks", "Blocks", "Selects a block from your hotbar.", stack -> stack.getItem() instanceof BlockItem);
   }

   private static RavenModule healing() {
      return slotHotkey("healing", "Healing", "Selects healing items from your hotbar.",
         stack -> stack.is(Items.GOLDEN_APPLE) || stack.is(Items.ENCHANTED_GOLDEN_APPLE) || stack.is(Items.SPLASH_POTION) || stack.is(Items.POTION) || stack.is(Items.GOLDEN_CARROT));
   }

   private static RavenModule ladders() {
      return slotHotkey("ladders", "Ladders", "Selects ladders from your hotbar.", stack -> stack.is(Items.LADDER));
   }

   private static RavenModule pearl() {
      return slotHotkey("pearl", "Pearl", "Selects ender pearls from your hotbar.", stack -> stack.is(Items.ENDER_PEARL));
   }

   private static RavenModule trajectories() {
      return slotHotkey("trajectories", "Trajectories", "Selects throwable projectiles from your hotbar.",
         stack -> stack.is(Items.SNOWBALL) || stack.is(Items.EGG) || stack.is(Items.FISHING_ROD));
   }

   private static RavenModule weapon() {
      RavenModule m = m("weapon", "Weapon", "Selects your best weapon from your hotbar.");
      return m.whenEnabled(() -> {
         LocalPlayer player = RavenUtil.mc().player;
         if (player != null) {
            int slot = RavenUtil.bestWeaponSlot(player);
            if (slot >= 0) {
               RavenUtil.swapTo(player, slot);
            }
         }
         m.stop();
      });
   }
}

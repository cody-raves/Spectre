package net.spectre.client.module.impl.raven;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.spectre.client.module.ClientModule;
import net.spectre.client.module.ModuleCategory;
import net.spectre.client.module.setting.BooleanSetting;
import net.spectre.client.module.setting.ModeSetting;
import net.spectre.client.module.setting.NumberSetting;

/** Minigame modules ported from Raven B++. */
@Environment(EnvType.CLIENT)
public final class RavenMinigameModules {
   private RavenMinigameModules() {
   }

   private static RavenModule m(String id, String name, String description) {
      return new RavenModule("raven-" + id, "Raven " + name, description, ModuleCategory.RAVEN_MINIGAMES);
   }

   public static java.util.List<ClientModule> create() {
      return java.util.List.of(bedwarsOverlay(), bridgeInfo(), duelsStats(), murderMystery(), sumoFences());
   }

   private static int count(Minecraft mc, java.util.function.Predicate<ItemStack> filter) {
      int total = 0;
      if (mc.player != null) {
         for (int slot = 0; slot < 36; slot++) {
            ItemStack stack = mc.player.getInventory().getItem(slot);
            if (filter.test(stack)) {
               total += stack.getCount();
            }
         }
      }
      return total;
   }

   private static RavenModule bedwarsOverlay() {
      RavenModule m = m("bedwars-overlay", "Bedwars Overlay", "Shows a small bedwars information panel.");
      NumberSetting x = m.num("x", "X", 8.0F, 0.0F, 2000.0F);
      NumberSetting y = m.num("y", "Y", 8.0F, 0.0F, 2000.0F);
      NumberSetting margin = m.num("margin", "Margin Text X", 4.0F, 0.0F, 40.0F);
      NumberSetting marginY = m.num("margin-y", "Margin Text Y", 4.0F, 0.0F, 40.0F);
      BooleanSetting shadow = m.bool("shadow", "Shadow", true);
      return m.onRender2D(ev -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer player = mc.player;
         if (player == null) {
            return;
         }
         int px = x.getInt();
         int py = y.getInt();
         int blocks = count(mc, stack -> stack.getItem() instanceof BlockItem);
         int iron = count(mc, stack -> stack.is(Items.IRON_INGOT));
         int gold = count(mc, stack -> stack.is(Items.GOLD_INGOT));
         int diamonds = count(mc, stack -> stack.is(Items.DIAMOND));
         String[] lines = new String[]{"Bedwars Overlay", "HP: " + (int)player.getHealth(), "Blocks: " + blocks, "Iron: " + iron + "  Gold: " + gold + "  Diamonds: " + diamonds};
         int lineH = 11;
         int boxH = lines.length * lineH + marginY.getInt() * 2;
         int boxW = 140;
         ev.graphics.fill(px, py, px + boxW, py + boxH, 0x90101010);
         for (int i = 0; i < lines.length; i++) {
            ev.graphics.drawString(mc.font, lines[i], px + margin.getInt(), py + marginY.getInt() + i * lineH, i == 0 ? 0xFFFFAA00 : 0xFFFFFFFF, shadow.get());
         }
      });
   }

   private static RavenModule bridgeInfo() {
      RavenModule m = m("bridge-info", "Bridge Info", "Shows bridge height and block counts.");
      BooleanSetting edit = m.bool("edit-position", "Edit position", false);
      return m.onRender2D(ev -> {
         Minecraft mc = RavenUtil.mc();
         LocalPlayer player = mc.player;
         if (player == null) {
            return;
         }
         int blocks = count(mc, stack -> stack.getItem() instanceof BlockItem);
         String text = "Height: " + (int)player.getY() + "  Blocks: " + blocks;
         ev.graphics.drawString(mc.font, text, 8, 30, 0xFFFFFFFF, true);
      });
   }

   private static RavenModule duelsStats() {
      RavenModule m = m("duels-stats", "Duels Stats", "Shows a small duels stats panel.");
      ModeSetting mode = m.mode("mode", "Stats for mode:", "Overall", "Overall", "Sumo", "Bridge", "UHC", "Skywars");
      BooleanSetting sendIgn = m.bool("send-ign", "Send ign on join", false);
      return m.onRender2D(ev -> {
         Minecraft mc = RavenUtil.mc();
         if (mc.player == null) {
            return;
         }
         String text = "Duels (" + mode.get() + "): " + mc.player.getGameProfile().name();
         ev.graphics.drawString(mc.font, text, 8, 44, 0xFF55FFFF, true);
      });
   }

   private static RavenModule murderMystery() {
      RavenModule m = m("murder-mystery", "Murder Mystery", "Alerts you when chat mentions a murderer or detective.");
      BooleanSetting alert = m.bool("alert", "Alert", true);
      BooleanSetting searchDetectives = m.bool("search-detectives", "Search detectives", true);
      BooleanSetting announce = m.bool("announce", "Announce murderer", false);
      return m.onPacketReceive(ev -> {
         if (!ev.packet.getClass().getSimpleName().contains("Chat")) {
            return;
         }
         String text = String.valueOf(ev.packet).toLowerCase();
         if (alert.get() && text.contains("murderer")) {
            RavenUtil.msg("[Raven] Murder Mystery: chat mentions the murderer.");
         }
         if (searchDetectives.get() && text.contains("detective")) {
            RavenUtil.msg("[Raven] Murder Mystery: chat mentions a detective.");
         }
         if (announce.get() && text.contains("murderer")) {
            RavenUtil.msg("[Raven] Murderer announced.");
         }
      });
   }

   private static RavenModule sumoFences() {
      RavenModule m = m("sumo-fences", "Sumo Fences", "Draws virtual fences around the sumo arena.");
      NumberSetting fenceHeight = m.num("fence-height", "Fence height", 3.0F, 1.0F, 6.0F, 0.5F);
      NumberSetting blockType = m.num("block-type", "Block type", 0.0F, 0.0F, 10.0F);
      return m.onRender3D(ev -> {
         LocalPlayer player = RavenUtil.mc().player;
         if (player == null) {
            return;
         }
         double radius = 8.0;
         double height = fenceHeight.get();
         Vec3 center = new Vec3(Math.floor(player.getX()) + 0.5, Math.floor(player.getY()), Math.floor(player.getZ()) + 0.5);
         int color = 0xFFAA55FF;
         int posts = 16;
         for (int i = 0; i < posts; i++) {
            double a0 = (Math.PI * 2.0 * i) / posts;
            double a1 = (Math.PI * 2.0 * (i + 1)) / posts;
            Vec3 p0 = center.add(Math.cos(a0) * radius, 0.0, Math.sin(a0) * radius);
            Vec3 p3 = center.add(Math.cos(a1) * radius, 0.0, Math.sin(a1) * radius);
            Vec3 p0Top = p0.add(0.0, height, 0.0);
            Vec3 p3Top = p3.add(0.0, height, 0.0);
            Gizmos.line(p0, p3, color, 2.0F).setAlwaysOnTop();
            Gizmos.line(p0, p0Top, color, 2.0F).setAlwaysOnTop();
            Gizmos.line(p0Top, p3Top, color, 2.0F).setAlwaysOnTop();
         }
      });
   }
}

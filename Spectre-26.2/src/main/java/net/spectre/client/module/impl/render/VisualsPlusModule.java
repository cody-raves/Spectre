package net.spectre.client.module.impl.render;

import java.util.ArrayList;
import java.util.List;
import net.spectre.client.module.ClientModule;
import net.spectre.client.module.ModuleCategory;
import net.spectre.client.module.setting.BooleanSetting;
import net.spectre.client.module.setting.ColorSetting;
import net.spectre.client.module.setting.ModeSetting;
import net.spectre.client.module.setting.NumberSetting;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

/** Placeholder entries for the planned VisualsPlus section. They intentionally have no behavior. */
@Environment(EnvType.CLIENT)
public final class VisualsPlusModule extends ClientModule {
   private VisualsPlusModule(int number, String name) {
      super("visuals-plus-" + number, name, "Placeholder visual module for VisualsPlus.", ModuleCategory.VISUALS_PLUS);
      this.addSetting("style", new ModeSetting("Style", "Default", "Default", "Outline", "Glow", "Trail"));
      this.addSetting("color", new ColorSetting("Color", 0xFFFFFFFF));
      this.addSetting("size", new NumberSetting("Size", 1.0F, 0.1F, 5.0F).step(0.1F));
      this.addSetting("opacity", new NumberSetting("Opacity", 100.0F, 0.0F, 100.0F).step(1.0F));
      this.addSetting("customize", new BooleanSetting("Customize", false));
   }

   public static List<ClientModule> createPlaceholders() {
      String[] names = {
         "Ambient Occlusion Plus", "Anime Aura", "Armor Layers", "Arrow Trails", "Astral Sky", "Atlas Overlay", "Aurora", "Block Bloom",
         "Block Cracks Plus", "Block Outline Plus", "Block Shadows", "Blood Particles", "Blur Plus", "Boss Bar Plus", "Brightness Plus",
         "Camera Bob Plus", "Camera Shake", "Cel Shading", "Chat Bubbles", "Chunk Borders Plus", "Chunk Fade", "Color Accents",
         "Compass Plus", "Container Preview", "Damage Tint", "Darkness Vision", "Day Counter", "Depth Fog", "Direction Arrows",
         "Distant Horizons", "Dragon Wings", "Dropped Item Glow", "Entity Glow Plus", "Entity Shadows", "Entity Trails", "Explosion Rings",
         "Falling Leaves", "Fireflies", "Fire Overlay Plus", "Fog Changer", "Footstep Particles", "Fps Graph", "Freecam Overlay",
         "Glowing Ores", "Glow Trails", "Hurt Camera Plus", "Item Pickup Particles", "Item Rarity Glow", "Item Stack Count Plus",
         "Keystrokes Plus", "Lightmap Plus", "Liquid Glow", "Map Pins", "Minecart Trails", "Mob Icons", "Mob Spawn Overlay",
         "Moon Phases", "Motion Lines", "Nameplate Distance", "Night Vision Plus", "No Fog Plus", "No Weather Overlay", "Ore Borders",
         "Particle Multiplier", "Particle Trails", "Ping Display", "Player Aura", "Player Glow", "Player Shadows", "Potion Timers",
         "Rainbow Enchant", "Reach Display", "Recording Indicator", "Redstone Overlay", "Region Lines", "Reticle Plus", "Screenshot Flash",
         "Shadow Quality", "Shield Overlay", "Sky Gradient", "Slime Chunk Overlay", "Smooth Camera Plus", "Snowflakes", "Sound Waves",
         "Spawn Radius", "Spectator Arrows", "Status Effects Plus", "Structure Preview", "Sun Halo", "Target Marker Plus", "Team Colors",
         "Text Shadow Plus", "Time Display", "Time Weather Overlay", "Tiny Potions", "Toast Position", "Tool Durability Plus", "Tracer Arrows",
         "Trail Renderer", "Treasure Highlight", "Underwater Vision", "View Bobbing Plus", "Village Border", "Void Particles", "Waypoint Beams",
         "Weather Particles", "World Border Plus", "XP Orb Trails", "Zoom Overlay Plus", "Advanced Nametags", "Animated Armor", "Animated Blocks",
         "Animated Crosshair", "Animated Items", "Animated Totems", "Anti Aliasing Plus", "Area Labels", "Biome Colors", "Block Animation",
         "Block Light Levels", "Block Ownership", "Camera Distance", "Chest Labels", "Circle Overlay", "Climb Particles", "Combat Text",
         "Coordinate Grid", "Custom Clouds", "Custom End Sky", "Custom Nether Sky", "Damage Numbers", "Debug Crosshair", "Entity Distance",
         "Entity Health Bars", "Entity Hitboxes Plus", "Entity Names Plus", "Entity Sounds", "Extra Esp", "Fancy Fire", "Fancy Water",
         "Focus Highlight", "Friend Glow", "Glint Color Plus", "Hand Particles", "Health Bar Plus", "Hitbox Lines", "Inventory Blur",
         "Item Durability Bar", "Item Entity Physics", "Light Rays", "Marker Beacons", "Minimal Particles", "Mob Health", "Outline Colors",
         "Player Model Preview", "Portal Overlay Plus", "Projectile Glow", "Rainbow Sky", "Render Distance Fade", "Screen Vignette", "Simple Shaders",
         "Spawn Highlight", "Spectral Lines", "Status Bar Plus", "Target Lines", "Tile Entity Labels", "Tooltips Plus", "World Tint"
      };
      List<ClientModule> modules = new ArrayList<>(names.length);
      for (int i = 0; i < names.length; i++) {
         modules.add(new VisualsPlusModule(i + 1, names[i]));
      }
      return modules;
   }
}

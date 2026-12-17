package net.spectre.client.map;

import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;

/** Resource reloads keep the same manager instance, so track completion explicitly. */
public final class AtlasResources {
    private static volatile long generation;
    private AtlasResources() {}
    public static long generation(){return generation;}
    public static void install(){
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
            @Override public Identifier getFabricId(){return Identifier.fromNamespaceAndPath("spectre","hive_map");}
            @Override public void onResourceManagerReload(ResourceManager manager){generation++;}
        });
    }
}

package net.spectre.client.util;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.world.level.block.state.BlockState;

/** Isolated submissions for offscreen icons; never drains vanilla's hand/GUI queue. */
public final class RenderBridge {
    private static SubmitNodeStorage icons=new SubmitNodeStorage();
    private RenderBridge(){}
    public static SubmitNodeStorage icons(){return icons;}
    public static void clearIcons(){icons=new SubmitNodeStorage();}
    public static void flushIcons(){
        var mc=Minecraft.getInstance();
        var storage=icons;
        try(FeatureRenderDispatcher features=new FeatureRenderDispatcher(storage,mc.getBlockRenderer(),
                mc.renderBuffers().bufferSource(),mc.getAtlasManager(),mc.renderBuffers().outlineBufferSource(),
                mc.renderBuffers().bufferSource(),mc.font)){
            features.renderAllFeatures();
        }finally{clearIcons();}
    }
    public static boolean translucent(BlockState state){
        return ItemBlockRenderTypes.getChunkRenderType(state)==ChunkSectionLayer.TRANSLUCENT;
    }
    public static int tint(BlockState state){
        return Minecraft.getInstance().getBlockColors().getColor(state,null,null,0);
    }
}

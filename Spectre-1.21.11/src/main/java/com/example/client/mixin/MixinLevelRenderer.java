package com.example.client.mixin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.fog.FogRenderer.FogMode;
import net.spectre.client.module.impl.render.ShaderEspModule;
import net.spectre.client.util.ShaderOverlay;
import com.mojang.blaze3d.systems.RenderSystem;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(GameRenderer.class)
public abstract class MixinLevelRenderer {
    @Inject(method="renderLevel",at=@At("TAIL"))
    private void spectre$afterLevel(CallbackInfo ci){
        var mc=Minecraft.getInstance();var camera=mc.gameRenderer.getMainCamera();
        Matrix4f viewRotation=new Matrix4f().rotation(camera.rotation());
        Matrix4f projection=mc.gameRenderer.getProjectionMatrix(mc.options.fov().get());
        var fog=((AccessorGameRenderer)mc.gameRenderer).spectre$getFogRenderer();
        net.spectre.client.builder.SchematicPreview.INSTANCE.renderTextured(camera.position(),viewRotation,projection,fog.getBuffer(FogMode.WORLD));
        if(ShaderOverlay.pending())ShaderOverlay.render(camera,viewRotation,projection,fog.getBuffer(FogMode.WORLD),fog.getBuffer(FogMode.NONE));
        if(ShaderEspModule.active!=null)ShaderEspModule.afterLevel(camera,viewRotation,projection);
    }
}

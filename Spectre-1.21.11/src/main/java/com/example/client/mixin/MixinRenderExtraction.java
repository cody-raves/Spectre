package com.example.client.mixin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.spectre.client.util.TracerEngine;
import net.spectre.client.util.ShaderOverlay;
import net.spectre.client.event.impl.Render3DEvent;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(LevelRenderer.class)
public abstract class MixinRenderExtraction {
    @Inject(method="renderLevel",at=@At("HEAD"))
    private void spectre$renderEvents(CallbackInfo ci){
        var mc=Minecraft.getInstance();
        Matrix4f viewRotation=new Matrix4f().rotation(mc.gameRenderer.getMainCamera().rotation());
        Matrix4f projection=mc.gameRenderer.getProjectionMatrix(mc.options.fov().get());
        TracerEngine.beginFrame(viewRotation,projection);
        var frustum=((AccessorLevelRenderer)mc.levelRenderer).spectre$capturedFrustum();
        try(var capture=ShaderOverlay.capture()){Render3DEvent.dispatch(mc.getDeltaTracker().getGameTimeDeltaPartialTick(false),frustum);}
    }
}

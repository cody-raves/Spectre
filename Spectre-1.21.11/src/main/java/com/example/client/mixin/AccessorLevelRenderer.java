package com.example.client.mixin;

import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.culling.Frustum;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LevelRenderer.class)
public interface AccessorLevelRenderer {
    @Accessor("skyRenderer") SkyRenderer spectre$skyRenderer();

    @Accessor("capturedFrustum") Frustum spectre$capturedFrustum();
}

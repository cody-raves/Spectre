package com.example.client.mixin;
import net.minecraft.world.level.Level;
import net.spectre.client.module.impl.render.TimeChangerModule;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
/** Override the displayed day time without altering server synchronization or tick rate. */
@Mixin(Level.class)
public abstract class MixinTimeChangerClientLevel {
    @Inject(method="getDayTime",at=@At("RETURN"),cancellable=true)
    private void spectre$displayTime(CallbackInfoReturnable<Long> cir){
        var module=TimeChangerModule.active;
        if(module!=null)cir.setReturnValue(module.forcedDayTime());
    }
}

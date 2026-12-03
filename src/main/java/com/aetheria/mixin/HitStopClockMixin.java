package com.aetheria.mixin;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
/** While a hit-stop holds, the client's clock hands out no ticks and does not let the held time pile up to be run afterwards. */
@Mixin(RenderTickCounter.Dynamic.class)
public abstract class HitStopClockMixin {
    @Shadow private long prevTimeMillis;
    @Shadow private float lastFrameDuration;
    @Inject(method="beginRenderTick(J)I",at=@At("HEAD"),cancellable=true)
    private void aetheria$hold(long timeMillis,CallbackInfoReturnable<Integer> cir){
        if(com.aetheria.client.HitStop.holding(timeMillis)){prevTimeMillis=timeMillis;lastFrameDuration=0;cir.setReturnValue(0);}
    }
}

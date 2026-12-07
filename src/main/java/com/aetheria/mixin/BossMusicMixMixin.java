package com.aetheria.mixin;
import net.minecraft.client.sound.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(SoundSystem.class)
public abstract class BossMusicMixMixin {
    @Inject(method="getAdjustedVolume(Lnet/minecraft/client/sound/SoundInstance;)F",at=@At("RETURN"),cancellable=true)
    private void aetheria$duck(SoundInstance sound,CallbackInfoReturnable<Float> ci){
        if(sound.getCategory()==net.minecraft.sound.SoundCategory.MUSIC&&!(sound instanceof com.aetheria.client.BossMusic.BattleLoop)&&!sound.getId().getPath().equals("music.victory"))ci.setReturnValue(com.aetheria.client.BossMusic.mixAmbient(ci.getReturnValue()));
    }
}

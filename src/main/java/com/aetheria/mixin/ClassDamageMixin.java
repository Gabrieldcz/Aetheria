package com.aetheria.mixin;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import java.util.*;
/** Modifica antes dos frames de invulnerabilidade vanilla; acertos extras depois do dano seriam descartados. */
@Mixin(LivingEntity.class)
public abstract class ClassDamageMixin {
    private static final ThreadLocal<Set<UUID>> AETHERIA_ADJUSTING=ThreadLocal.withInitial(HashSet::new);
    @Inject(method="damage",at=@At("HEAD"),cancellable=true)
    private void aetheria$damage(DamageSource source,float amount,CallbackInfoReturnable<Boolean> result){
        var e=(LivingEntity)(Object)this;if(e.getWorld().isClient||AETHERIA_ADJUSTING.get().contains(e.getUuid()))return;
        float updated=com.aetheria.character.ClassCombat.adjustDamage(e,source,amount);if(updated==amount)return;
        AETHERIA_ADJUSTING.get().add(e.getUuid());try{result.setReturnValue(e.damage(source,updated));}finally{AETHERIA_ADJUSTING.get().remove(e.getUuid());}
    }
}

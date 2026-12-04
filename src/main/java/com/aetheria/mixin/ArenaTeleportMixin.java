package com.aetheria.mixin;

import com.aetheria.dungeon.DungeonService;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.network.packet.s2c.play.PositionFlag;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import java.util.Set;

/** O vanilla não tem evento de pré-teleporte cancelável. Os operadores mantêm o acesso de recuperação. */
@Mixin(ServerPlayerEntity.class)
public abstract class ArenaTeleportMixin {
    @Inject(method="teleport(Lnet/minecraft/server/world/ServerWorld;DDDLjava/util/Set;FF)Z",at=@At("HEAD"),cancellable=true)
    private void aetheria$guard(ServerWorld target,double x,double y,double z,Set<PositionFlag> flags,float yaw,float pitch,CallbackInfoReturnable<Boolean> result) {
        ServerPlayerEntity player=(ServerPlayerEntity)(Object)this;
        if(player.hasPermissionLevel(2)) return;
        DungeonService.find(player.getServerWorld(),player.getBlockPos()).ifPresent(core -> {
            if(core.locks(player) && (target!=player.getServerWorld() || !core.permitsTeleport(player,new Vec3d(x,y,z)))) result.setReturnValue(false);
        });
    }
}

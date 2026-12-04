package com.aetheria.skills;

import com.aetheria.entity.RootWardenEntity;
import net.minecraft.block.Blocks;
import net.minecraft.particle.*;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.*;
import net.minecraft.util.math.Vec3d;

/** Todas as partículas e sons se originam no servidor, para que os jogadores próximos vejam o uso. */
public final class SkillVisuals {
    public static void cast(ServerWorld world, ServerPlayerEntity player, String id) {
        Vec3d origin=player.getEyePos(),look=player.getRotationVector().normalize();
        switch(id) {
            case "echo_strike" -> {
               
                for(int i=-5;i<=5;i++){
                    Vec3d offset=look.rotateY(i*.11F).multiply(2.3);
                    world.spawnParticles(ParticleTypes.SWEEP_ATTACK,origin.x+offset.x,player.getY()+.8,origin.z+offset.z,1,0,0,0,0);
                }
            }
            case "arcane_bolt" -> {
               
                var hit=world.raycast(new net.minecraft.world.RaycastContext(origin,origin.add(look.multiply(16)),net.minecraft.world.RaycastContext.ShapeType.COLLIDER,net.minecraft.world.RaycastContext.FluidHandling.NONE,player));
                double reach=Math.min(16,origin.distanceTo(hit.getPos()));
                for(double d=.5;d<reach;d+=.35){
                    Vec3d point=origin.add(look.multiply(d));
                    world.spawnParticles(ParticleTypes.END_ROD,point.x,point.y,point.z,1,.03,.03,.03,0);
                    world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME,point.x,point.y,point.z,1,.07,.07,.07,0);
                }
            }
            case "stone_skin" -> {
               
                world.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK,Blocks.STONE.getDefaultState()),player.getX(),player.getY()+1,player.getZ(),42,.5,.8,.5,.03);
            }
            case "mist_veil" -> { RootWardenEntity.ring(world,player.getPos(),1.4,ParticleTypes.CLOUD); }
            case "shadow_step" -> { RootWardenEntity.ring(world,player.getPos(),1.2,ParticleTypes.PORTAL); }
            default -> { RootWardenEntity.ring(world,player.getPos(),1.2,ParticleTypes.CRIT); }
        }
        com.aetheria.registry.ModSounds.play(world,player.getPos(),switch(id){case "echo_strike"->"echo_strike";case "arcane_bolt"->"cast_bolt";case "stone_skin"->"stone_skin";case "mist_veil"->"mist_veil";case "shadow_step"->"shadow_step";default->"hit_martial";},SoundCategory.PLAYERS,.9F,1);
        if(id.equals("arcane_bolt"))com.aetheria.registry.ModSounds.play(world,origin.add(look.multiply(6)),"arcane_ping",SoundCategory.PLAYERS,.6F,1);

    }
    public static void trail(ServerWorld world, ServerPlayerEntity player) {
        world.spawnParticles(ParticleTypes.ENCHANT,player.getX(),player.getY()+.5,player.getZ(),10,.3,.5,.3,.05);
    }
    private SkillVisuals() { }
}

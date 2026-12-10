package com.aetheria.ocean;

import com.aetheria.Aetheria;
import com.aetheria.util.DolphinRules;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.passive.DolphinEntity;
import net.minecraft.entity.vehicle.BoatEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * F13: dolphins that play. A player in a boat on the sea, or swimming near its surface, draws the dolphins within 24
 * blocks: up to three swim alongside, ahead and to either side (further ahead, bow-riding, when the boat is fast), and
 * leap out of the water now and then, more often beside a fast boat. Only the dolphins already there take part; no
 * dolphin is spawned here (the SeaLifeDirector brings the pods).
 */
public final class DolphinPlay {
    private DolphinPlay(){}
    private static int escorts,leaps;
    /** QA: dolphin-checks spent keeping company, and leaps made. */
    public static String diagnostics(){return "escorts="+escorts+" leaps="+leaps;}

    public static void init(){
        ServerTickEvents.END_WORLD_TICK.register(w->{
            if(w.getRegistryKey()!=World.OVERWORLD||w.getTime()%10!=3)return;
            for(var p:w.getPlayers())if(!p.isSpectator())tend(w,p);
        });
    }

    private static void tend(ServerWorld w,ServerPlayerEntity p){
        boolean boat=p.getVehicle() instanceof BoatEntity;
        var mover=boat?p.getVehicle():p;
        double depth=w.getSeaLevel()-p.getEyeY();
        if(!DolphinRules.company(boat,p.isTouchingWater()&&!boat,depth,w.getBiome(p.getBlockPos()).isIn(BiomeTags.IS_OCEAN)))return;
        var v=mover.getVelocity();double speed=Math.hypot(v.x,v.z);
        // Which way the player is going: the boat's heading, or where a swimmer looks.
        Vec3d fwd=speed>.05?new Vec3d(v.x,0,v.z).normalize():Vec3d.fromPolar(0,p.getYaw());
        Vec3d side=new Vec3d(-fwd.z,0,fwd.x);
        var near=w.getEntitiesByClass(DolphinEntity.class,p.getBoundingBox().expand(DolphinRules.NOTICE,10,DolphinRules.NOTICE),d->d.isAlive()&&d.isTouchingWater());
        near.sort(java.util.Comparator.comparingDouble(d->d.squaredDistanceTo(p)));
        int sea=w.getSeaLevel();
        for(int k=0;k<Math.min(DolphinRules.MAX,near.size());k++){
            var d=near.get(k);
            double[] s=DolphinRules.spot(k,speed);
            Vec3d to=mover.getPos().add(fwd.multiply(s[0])).add(side.multiply(s[1]));
            d.getNavigation().startMovingTo(to.x,sea-1.5,to.z,speed>.2?2.2:1.3);
            escorts++;
            if(d.getY()>sea-3&&w.random.nextInt(DolphinRules.leapOdds(speed))==0){
                Vec3d dir=speed>.05?fwd:to.subtract(d.getPos()).multiply(1,0,1).normalize();
                d.setVelocity(dir.x*.55,.62,dir.z*.55);d.velocityModified=true;
                d.setYaw((float)Math.toDegrees(Math.atan2(-dir.x,dir.z)));
                w.playSound(null,d.getBlockPos(),SoundEvents.ENTITY_DOLPHIN_JUMP,SoundCategory.NEUTRAL,1F,1F);
                w.spawnParticles(ParticleTypes.SPLASH,d.getX(),sea+.2,d.getZ(),20,.4,.2,.4,.1);
                if(w.random.nextInt(3)==0)w.playSound(null,d.getBlockPos(),SoundEvents.ENTITY_DOLPHIN_PLAY,SoundCategory.NEUTRAL,1F,1F);
                leaps++;
                if(leaps<=3||leaps%25==0)Aetheria.LOGGER.info("[Sea] dolphin leaps beside {} ({})",p.getName().getString(),diagnostics());
            }
        }
    }
}

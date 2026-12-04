package com.aetheria.character;

import com.aetheria.network.DodgePayload;
import com.aetheria.registry.ModSounds;
import com.aetheria.resources.CostType;
import com.aetheria.resources.ResourceService;
import com.aetheria.util.DodgeRules;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The dodge every class has: a short slide in the direction of the movement keys (a step back with none held), paid in
 * vigor, with a brief moment in which blows, shots and blasts pass through. The server decides everything: the client
 * only says which keys were held. Falls, fire, drowning and the void are not dodged.
 */
public final class Dodge {
    /** World tick the next dodge is allowed, and the tick the last one began, per player. */
    private static final Map<UUID,Long> READY=new HashMap<>(),BEGAN=new HashMap<>();
    /** Dodgers still shedding their trail: who, and in which manner. */
    private static final Map<UUID,DodgeRules.Trail> TRAILS=new HashMap<>();

    public static boolean dodging(ServerPlayerEntity p){
        Long at=BEGAN.get(p.getUuid());return at!=null&&DodgeRules.untouchable(p.getServerWorld().getTime(),at);
    }
    /** What a dodge slips past: anything someone or something aimed, never the world itself. */
    private static boolean avoidable(DamageSource s){
        if(s.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY))return false;
        return s.getAttacker()!=null||s.getSource()!=null||s.isIn(DamageTypeTags.IS_EXPLOSION)||s.isIn(DamageTypeTags.IS_PROJECTILE)||s.isOf(DamageTypes.MAGIC)||s.isOf(DamageTypes.INDIRECT_MAGIC);
    }
    static void handle(ServerPlayerEntity p,int forward,int strafe){
        if(p.isRemoved()||!p.isAlive()||p.isSpectator()||p.hasVehicle()||p.isSleeping()||p.isFallFlying()||!CharacterService.get(p).chosen())return;
        var w=p.getServerWorld();long now=w.getTime();UUID id=p.getUuid();
        boolean wet=p.isTouchingWater();
        if(!(p.isOnGround()||wet||p.isClimbing()))return;
        if(!DodgeRules.ready(now,READY.getOrDefault(id,0L)))return;
        if(!ResourceService.spend(p,CostType.VIGOR,DodgeRules.COST,now)){p.sendMessage(Text.translatable("message.aetheria.dodge.no_vigor"),true);return;}
        double[] d=DodgeRules.direction(forward,strafe,p.getYaw());double speed=DodgeRules.SPEED*(wet?DodgeRules.WATER:1);
        p.setVelocity(d[0]*speed,wet?p.getVelocity().y*.5:DodgeRules.HOP,d[1]*speed);p.velocityModified=true;p.fallDistance=0;
        READY.put(id,now+DodgeRules.COOLDOWN);BEGAN.put(id,now);
        // The trail takes the colour of the dodger's class.
        var vocation=CharacterCatalog.vocation(CharacterService.get(p).vocation());int color=vocation==null?0xE8E0D0:vocation.color();
        Vec3d from=p.getPos().add(0,p.getHeight()*.5,0),to=from.add(d[0]*3.1,0,d[1]*3.1);
        AbilityFx.streak(w,from,to,.55,color,false,7);
        TRAILS.put(id,DodgeRules.trail(vocation==null?null:vocation.id()));
        ModSounds.play(w,p.getPos(),ModSounds.first("dodge_whoosh","wind_gust"),SoundCategory.PLAYERS,.7F,.95F+w.random.nextFloat()*.15F);
        ResourceService.syncToClient(p);
        com.aetheria.util.QaCounters.bump("dodge");
    }
    /** While the slide lasts the dodger sheds a few particles of the class: embers, stone chips, foam, wind, smoke, light. */
    private static void tick(net.minecraft.server.MinecraftServer server){
        if(TRAILS.isEmpty())return;
        for(var it=TRAILS.entrySet().iterator();it.hasNext();){
            var e=it.next();var p=server.getPlayerManager().getPlayer(e.getKey());
            if(p==null||!p.isAlive()||!dodging(p)){it.remove();continue;}
            var w=p.getServerWorld();double x=p.getX(),y=p.getY()+.15,z=p.getZ();
            switch(e.getValue()){
                case EMBER -> {w.spawnParticles(net.minecraft.particle.ParticleTypes.FLAME,x,y+.2,z,2,.2,.15,.2,.01);w.spawnParticles(net.minecraft.particle.ParticleTypes.SMALL_FLAME,x,y+.5,z,2,.25,.3,.25,.02);}
                case STONE -> {var ground=w.getBlockState(p.getBlockPos().down());
                    if(!ground.isAir())w.spawnParticles(new net.minecraft.particle.BlockStateParticleEffect(net.minecraft.particle.ParticleTypes.BLOCK,ground),x,y,z,5,.25,.1,.25,.05);
                    w.spawnParticles(net.minecraft.particle.ParticleTypes.POOF,x,y,z,1,.2,.05,.2,.01);}
                case WATER -> {w.spawnParticles(net.minecraft.particle.ParticleTypes.SPLASH,x,y,z,5,.3,.1,.3,.1);w.spawnParticles(net.minecraft.particle.ParticleTypes.BUBBLE_POP,x,y+.4,z,2,.25,.3,.25,.01);}
                case WIND -> {w.spawnParticles(net.minecraft.particle.ParticleTypes.CLOUD,x,y+.3,z,2,.25,.3,.25,.02);w.spawnParticles(net.minecraft.particle.ParticleTypes.WHITE_SMOKE,x,y+.6,z,1,.2,.3,.2,.01);}
                case SHADOW -> {w.spawnParticles(net.minecraft.particle.ParticleTypes.SMOKE,x,y+.5,z,4,.2,.4,.2,.01);w.spawnParticles(net.minecraft.particle.ParticleTypes.LARGE_SMOKE,x,y+.3,z,1,.15,.2,.15,.005);}
                case LIGHT -> {w.spawnParticles(net.minecraft.particle.ParticleTypes.END_ROD,x,y+.6,z,2,.2,.4,.2,.01);w.spawnParticles(net.minecraft.particle.ParticleTypes.WAX_ON,x,y+.5,z,2,.25,.4,.25,.5);}
                case FROST -> w.spawnParticles(net.minecraft.particle.ParticleTypes.SNOWFLAKE,x,y+.5,z,4,.25,.4,.25,.02);
                case ARCANE -> w.spawnParticles(net.minecraft.particle.ParticleTypes.ENCHANT,x,y+.9,z,6,.25,.4,.25,.3);
                case NATURE -> {w.spawnParticles(net.minecraft.particle.ParticleTypes.SPORE_BLOSSOM_AIR,x,y+.6,z,3,.25,.4,.25,.01);w.spawnParticles(net.minecraft.particle.ParticleTypes.COMPOSTER,x,y+.3,z,1,.2,.2,.2,.01);}
                default -> {w.spawnParticles(net.minecraft.particle.ParticleTypes.CRIT,x,y+.5,z,2,.2,.3,.2,.05);w.spawnParticles(net.minecraft.particle.ParticleTypes.POOF,x,y,z,1,.2,.05,.2,.01);}
            }
        }
    }
    public static void init(){
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(Dodge::tick);
        ServerPlayNetworking.registerGlobalReceiver(DodgePayload.ID,(payload,context)->{var player=context.player();context.server().execute(()->handle(player,payload.forward(),payload.strafe()));});
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim,source,amount)->{
            if(!(victim instanceof ServerPlayerEntity p)||!dodging(p)||!avoidable(source))return true;
            com.aetheria.util.QaCounters.bump("dodge_avoided");return false;
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler,server)->{READY.remove(handler.player.getUuid());BEGAN.remove(handler.player.getUuid());TRAILS.remove(handler.player.getUuid());});
        ServerLifecycleEvents.SERVER_STOPPED.register(server->{READY.clear();BEGAN.clear();TRAILS.clear();});
    }
    private Dodge(){}
}

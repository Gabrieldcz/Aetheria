package com.aetheria.underworld;

import com.aetheria.Aetheria;
import com.aetheria.quests.*;
import com.aetheria.util.UnderworldRules;
import net.minecraft.entity.EntityType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.*;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;
import java.util.*;
import static net.minecraft.server.command.CommandManager.*;

/**
 * The two wanderers of the surface. The Cavaleiro Sem Cabeça rides the night (more often under a full moon); the
 * Matriarca Aracnídea waits in the dark below. Rarely by chance, at most once a day per player, and always when a
 * quest sends someone after them. They leave if nobody comes near, and the knight fades at dawn.
 */
public final class WanderingBosses {
    private static final Map<UUID,Long> lastSeen=new HashMap<>();
    private record Wanderer(RegistryKeyHolder world,UUID id){}
    private record RegistryKeyHolder(net.minecraft.registry.RegistryKey<World> key){}
    private static final List<Wanderer> active=new ArrayList<>();
    private static final Map<UUID,Integer> lonely=new HashMap<>();
    public static void init(){
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(WanderingBosses::tick);
        // Wanderers saved with the world are tended again when their chunk loads.
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents.ENTITY_LOAD.register((e,w)->{if(e instanceof UnderworldBoss&&e.getCommandTags().contains("aetheria_wanderer")&&active.stream().noneMatch(a->a.id().equals(e.getUuid())))active.add(new Wanderer(new RegistryKeyHolder(w.getRegistryKey()),e.getUuid()));});
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(s->{lastSeen.clear();active.clear();lonely.clear();});
        net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT.register((d,r,e)->d.register(literal("aetheria").requires(c->c.hasPermissionLevel(2)).then(literal("wanderer")
            .then(literal("knight").executes(c->spawnNear(c.getSource().getPlayerOrThrow(),UnderworldContent.HEADLESS_KNIGHT,true)?1:0))
            .then(literal("brood").executes(c->spawnNear(c.getSource().getPlayerOrThrow(),UnderworldContent.BROOD_MOTHER,false)?1:0))
            .then(literal("wendigo").executes(c->spawnNear(c.getSource().getPlayerOrThrow(),UnderworldContent.WENDIGO,true)?1:0))
            .then(literal("hag").executes(c->spawnNear(c.getSource().getPlayerOrThrow(),UnderworldContent.SWAMP_HAG,true)?1:0))
            .then(literal("medusa").executes(c->spawnNear(c.getSource().getPlayerOrThrow(),UnderworldContent.MEDUSA,true)?1:0))
            .then(literal("scorpion").executes(c->spawnNear(c.getSource().getPlayerOrThrow(),UnderworldContent.SCORPION_KING,true)?1:0)))));
    }
    private static void tick(MinecraftServer s){
        if(s.getTicks()%100==0)tend(s);
        if(s.getTicks()%200!=0)return;
        nether(s);
        var w=s.getOverworld();long now=w.getTime();
        boolean night=w.isNight(),fullMoon=w.getMoonPhase()==0;
        for(var p:w.getPlayers()){
            if(p.isSpectator()||p.isCreative())continue;
            boolean underground=!w.isSkyVisible(p.getBlockPos())&&p.getY()<w.getSeaLevel()-8;
            // One pass over the player's quests for every hunt (it used to be one pass per wanderer).
            var hunts=hunting(p);
            boolean wantKnight=hunts.contains("aetheria:headless_knight"),wantBrood=hunts.contains("aetheria:brood_mother"),wantScorpion=hunts.contains("aetheria:scorpion_king"),wantWendigo=hunts.contains("aetheria:wendigo"),wantHag=hunts.contains("aetheria:swamp_hag"),wantMedusa=hunts.contains("aetheria:medusa");
            long seen=lastSeen.getOrDefault(p.getUuid(),-UnderworldRules.WANDER_COOLDOWN*2L);
            // A quest hunt calls them every few minutes until it is done; chance alone, once in a long while.
            boolean questTurn=now-seen>2400;
            // The desert's king, by day or night, on the sand and the badlands.
            var biome=w.getBiome(p.getBlockPos());
            boolean sand=!underground&&(biome.matchesKey(net.minecraft.world.biome.BiomeKeys.DESERT)||biome.isIn(net.minecraft.registry.tag.BiomeTags.IS_BADLANDS));
            // The wendigo stalks the snows at night; the hag keeps to the swamps, day or night.
            boolean snow=!underground&&biome.value().getPrecipitation(p.getBlockPos())==net.minecraft.world.biome.Biome.Precipitation.SNOW;
            boolean swamp=!underground&&(biome.matchesKey(net.minecraft.world.biome.BiomeKeys.SWAMP)||biome.matchesKey(net.minecraft.world.biome.BiomeKeys.MANGROVE_SWAMP));
            // Medusa keeps to the shores: beaches and stony coasts, day or night.
            boolean shore=!underground&&(biome.isIn(net.minecraft.registry.tag.BiomeTags.IS_BEACH)||biome.matchesKey(net.minecraft.world.biome.BiomeKeys.STONY_SHORE));
            if(shore&&(wantMedusa&&questTurn||UnderworldRules.wanderSpawn(now,seen,w.random.nextDouble(),false))&&!near(w,p,UnderworldContent.MEDUSA)){
                if(spawnNear(p,UnderworldContent.MEDUSA,true)){lastSeen.put(p.getUuid(),now);p.sendMessage(Text.translatable("boss.aetheria.medusa.omen").formatted(Formatting.DARK_GREEN),false);}
                continue;
            }
            if(snow&&night&&(wantWendigo&&questTurn||UnderworldRules.wanderSpawn(now,seen,w.random.nextDouble(),fullMoon))&&!near(w,p,UnderworldContent.WENDIGO)){
                if(spawnNear(p,UnderworldContent.WENDIGO,true)){lastSeen.put(p.getUuid(),now);p.sendMessage(Text.translatable("boss.aetheria.wendigo.omen").formatted(Formatting.AQUA),false);}
                continue;
            }
            if(swamp&&(wantHag&&questTurn||UnderworldRules.wanderSpawn(now,seen,w.random.nextDouble(),false))&&!near(w,p,UnderworldContent.SWAMP_HAG)){
                if(spawnNear(p,UnderworldContent.SWAMP_HAG,true)){lastSeen.put(p.getUuid(),now);p.sendMessage(Text.translatable("boss.aetheria.swamp_hag.omen").formatted(Formatting.DARK_GREEN),false);}
                continue;
            }
            if(sand&&(wantScorpion&&questTurn||UnderworldRules.wanderSpawn(now,seen,w.random.nextDouble(),false))&&!near(w,p,UnderworldContent.SCORPION_KING)){
                if(spawnNear(p,UnderworldContent.SCORPION_KING,true)){lastSeen.put(p.getUuid(),now);p.sendMessage(Text.translatable("boss.aetheria.scorpion_king.omen").formatted(Formatting.GOLD),false);}
                continue;
            }
            if(night&&!underground&&(wantKnight&&questTurn||UnderworldRules.wanderSpawn(now,seen,w.random.nextDouble(),fullMoon))&&!near(w,p,UnderworldContent.HEADLESS_KNIGHT)){
                if(spawnNear(p,UnderworldContent.HEADLESS_KNIGHT,true)){lastSeen.put(p.getUuid(),now);p.sendMessage(Text.translatable("boss.aetheria.headless_knight.omen").formatted(Formatting.GOLD),false);}
            }else if(underground&&(wantBrood&&questTurn||UnderworldRules.wanderSpawn(now,seen,w.random.nextDouble(),false))&&!near(w,p,UnderworldContent.BROOD_MOTHER)){
                if(spawnNear(p,UnderworldContent.BROOD_MOTHER,false)){lastSeen.put(p.getUuid(),now);p.sendMessage(Text.translatable("boss.aetheria.brood_mother.omen").formatted(Formatting.DARK_GREEN),false);}
            }else if(night&&wantBrood&&questTurn&&!near(w,p,UnderworldContent.BROOD_MOTHER)){
                // A quest hunt for the Matriarch above ground: she comes out at night.
                if(spawnNear(p,UnderworldContent.BROOD_MOTHER,true)){lastSeen.put(p.getUuid(),now);p.sendMessage(Text.translatable("boss.aetheria.brood_mother.omen").formatted(Formatting.DARK_GREEN),false);}
            }
        }
    }
    /** Caronte, between crossings, sometimes rows through a soul sand valley (never near the hall, where he has his post). */
    private static void nether(MinecraftServer s){
        var w=s.getWorld(World.NETHER);if(w==null)return;long now=s.getOverworld().getTime();var hall=AsphodelCitadel.center(s);
        for(var p:w.getPlayers()){
            if(p.isSpectator()||p.isCreative()||!w.getBiome(p.getBlockPos()).matchesKey(net.minecraft.world.biome.BiomeKeys.SOUL_SAND_VALLEY))continue;
            if(hall!=null&&p.getBlockPos().getSquaredDistance(hall)<200*200)continue;
            long seen=lastSeen.getOrDefault(p.getUuid(),-UnderworldRules.WANDER_COOLDOWN*2L);
            if(!UnderworldRules.wanderSpawn(now,seen,w.random.nextDouble(),false)||near(w,p,UnderworldContent.CHARON))continue;
            if(spawnNear(p,UnderworldContent.CHARON,false)){lastSeen.put(p.getUuid(),now);p.sendMessage(Text.translatable("boss.aetheria.charon.omen").formatted(Formatting.AQUA),false);}
        }
    }
    /** Every kill an active quest of this player still asks for (open step, count not reached). */
    private static Set<String> hunting(ServerPlayerEntity p){
        var data=QuestDataAttachment.get(p);Set<String> out=null;
        for(var q:Quests.dataDefinitions()){
            if(!data.isActive(q.id()))continue;
            for(int i=0;i<q.objectives().size();i++){var o=q.objectives().get(i);if(o.type()==QuestObjectiveType.KILL_MOB&&QuestRules.stepOpen(q,data,i)&&data.progress(q.id(),i)<o.count()){if(out==null)out=new HashSet<>();out.add(o.target());}}
        }
        return out==null?Set.of():out;
    }
    private static boolean near(ServerWorld w,ServerPlayerEntity p,EntityType<?> type){return !w.getEntitiesByType(type,p.getBoundingBox().expand(UnderworldRules.WANDER_GAP),e->e.isAlive()).isEmpty();}
    static boolean spawnNear(ServerPlayerEntity p,EntityType<? extends UnderworldBoss> type,boolean surface){
        var w=p.getServerWorld();var r=w.random;
        for(int tries=0;tries<24;tries++){
            double a=r.nextDouble()*Math.PI*2,d=surface?22+r.nextDouble()*12:8+r.nextDouble()*10;
            int x=MathHelper.floor(p.getX()+Math.cos(a)*d),z=MathHelper.floor(p.getZ()+Math.sin(a)*d);
            if(!w.isChunkLoaded(x>>4,z>>4))continue;
            BlockPos at;
            if(surface)at=new BlockPos(x,w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,x,z),z);
            else{at=null;for(int dy=4;dy>=-6;dy--){var c=new BlockPos(x,MathHelper.floor(p.getY())+dy,z);if(w.getBlockState(c.down()).isSolidBlock(w,c.down())&&w.getBlockState(c).isAir()&&w.getBlockState(c.up()).isAir()){at=c;break;}}}
            if(at==null||!w.getBlockState(at.down()).isSolidBlock(w,at.down())||!w.getFluidState(at).isEmpty())continue;
            var boss=type.create(w);if(boss==null)return false;
            boss.refreshPositionAndAngles(at.getX()+.5,at.getY(),at.getZ()+.5,r.nextFloat()*360,0);
            if(!w.isSpaceEmpty(boss))continue;
            boss.addCommandTag("aetheria_wanderer");
            if(!w.spawnEntity(boss))return false;
            active.add(new Wanderer(new RegistryKeyHolder(w.getRegistryKey()),boss.getUuid()));
            w.spawnParticles(net.minecraft.particle.ParticleTypes.LARGE_SMOKE,boss.getX(),boss.getY()+1,boss.getZ(),30,.6,1,.6,.02);
            Aetheria.LOGGER.info("[Wanderer] {} at {} for {}",net.minecraft.registry.Registries.ENTITY_TYPE.getId(type),at,p.getName().getString());
            return true;
        }
        return false;
    }
    /** Lone wanderers leave after a minute with nobody near; the knight leaves at dawn when not fighting. */
    private static void tend(MinecraftServer s){
        active.removeIf(wd->{
            var w=s.getWorld(wd.world().key());if(w==null)return true;
            if(!(w.getEntity(wd.id()) instanceof UnderworldBoss b)||!b.isAlive()){lonely.remove(wd.id());return true;}
            boolean someone=w.getClosestPlayer(b,96)!=null;
            int n=someone?0:lonely.merge(wd.id(),1,Integer::sum);
            boolean dawn=b.getType()==UnderworldContent.HEADLESS_KNIGHT&&w.getRegistryKey()==World.OVERWORLD&&w.isDay()&&!b.engaged();
            if(n>12||dawn){w.spawnParticles(net.minecraft.particle.ParticleTypes.LARGE_SMOKE,b.getX(),b.getY()+1,b.getZ(),30,.6,1,.6,.02);b.discard();lonely.remove(wd.id());return true;}
            return false;
        });
    }
    private WanderingBosses(){}
}

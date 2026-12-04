package com.aetheria.worldevents;

import com.aetheria.Aetheria;
import com.aetheria.character.AbilityFx;
import com.aetheria.gear.ElementalGear;
import com.aetheria.registry.ModSounds;
import com.aetheria.util.ElementalGearRules;
import com.aetheria.util.WorldEventRules;
import com.aetheria.util.WorldEventRules.Kind;
import com.aetheria.util.WorldEventRules.Phase;
import com.aetheria.wildlife.AetherCreatureEntity;
import com.aetheria.wildlife.CreatureCatalog;
import com.aetheria.worldcontent.ElementalTerrainService;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleFactory;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleRegistry;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ExperienceOrbEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.GameRules;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Coisas que acontecem ao mundo por conta própria (gamerule {@code aetheriaWorldEvents}): uma <b>tempestade elemental</b> sobre uma
 * região fortalece as habilidades do seu elemento e pode despertar o campeão desse elemento; uma <b>Fenda dos Ecos</b> se abre com um
 * pilar violeta e é selada derrotando três ondas; a <b>caravana de Orun</b> é atacada na estrada e paga quem
 * salvar a carga. Um evento por vez, cada um ligado a um lugar: todos ali veem a mesma barra e dividem a recompensa,
 * que é dropada no mundo. O trabalho por tick é uma passada pelos jogadores duas vezes por segundo enquanto algo está ativo.
 */
public final class WorldEvents {
    public static final GameRules.Key<GameRules.BooleanRule> RULE=GameRuleRegistry.register("aetheriaWorldEvents",GameRules.Category.MISC,GameRuleFactory.createBooleanRule(true));
    private static final String EVENT_TAG="aetheria_event";
    private static final int VIOLET=0xA05CFF;

    private static final class Event {
        final Kind kind;final RegistryKey<World> world;final Vec3d centre;final double radius;final long start;final ServerBossBar bar;final boolean forced;
        Phase shown;boolean championTried,engaged;int wave,waveTotal,cargo=100,failed;long engagedAt;UUID merchant;final List<UUID> mobs=new ArrayList<>();
        Event(Kind kind,RegistryKey<World> world,Vec3d centre,double radius,long start,boolean forced){
            this.kind=kind;this.world=world;this.centre=centre;this.radius=radius;this.start=start;this.forced=forced;
            this.bar=new ServerBossBar(Text.translatable("event.aetheria."+kind.id+".warning"),color(kind),BossBar.Style.PROGRESS);
        }
    }
    private static final List<Event> ACTIVE=new ArrayList<>();
    /** Tick do overworld em que o próximo evento pode começar; -1 até o primeiro tick decidir. */
    private static long nextAt=-1;
    /** True só enquanto esta própria classe está colocando um eco ou um saqueador no mundo (ver a varredura de criaturas obsoletas no init). */
    private static boolean spawning;
    /**
     * Nos mundos de QA isolados (-Daetheria.isolatedQa=true) nada começa sozinho, para que um cenário roteirizado nunca
     * seja atravessado por uma tempestade ou um ataque; os comandos dos operadores ainda iniciam tudo. -Daetheria.worldEventsQa=true traz
     * de volta a agenda natural para um cenário que queira observá-la.
     */
    private static final boolean SCRIPTED_ONLY=Boolean.getBoolean("aetheria.isolatedQa")&&!Boolean.getBoolean("aetheria.worldEventsQa");
    /** Criaturas de um evento que já acabou, encontradas quando o chunk delas carregou; removidas na próxima passada do tick, nunca dentro do próprio carregamento. */
    private static final List<net.minecraft.entity.Entity> STALE=new ArrayList<>();

    private static BossBar.Color color(Kind k){return switch(k){case STORM_FIRE->BossBar.Color.RED;case STORM_WATER->BossBar.Color.BLUE;case STORM_AIR->BossBar.Color.WHITE;case STORM_EARTH->BossBar.Color.YELLOW;case RIFT->BossBar.Color.PURPLE;default->BossBar.Color.GREEN;};}
    private static int tint(Kind k){return switch(k){case STORM_FIRE->0xFF7A2E;case STORM_WATER->0x3F9BFF;case STORM_AIR->0xBFF5E0;case STORM_EARTH->0xD9A45B;case RIFT->VIOLET;default->0xE8C46A;};}

    // ---------------------------------------------------------------- o que o resto do mod pergunta
    /**
     * Por quanto uma habilidade de {@code element} ("earth", "fire", "water", "air", "ice", "void" ou "") é multiplicada em
     * {@code at}: 1.2 dentro de uma tempestade ativa desse elemento, 1.1 para gelo numa tempestade de maré, 1 em qualquer outro lugar. Uma passada
     * pelos eventos ativos (quase sempre nenhum), então é barato o bastante para perguntar a cada acerto.
     */
    public static double power(ServerWorld w,Vec3d at,String element){
        if(ACTIVE.isEmpty()||element==null||element.isEmpty())return 1;
        long now=w.getTime();double best=1;
        for(var e:ACTIVE){
            if(!e.kind.storm()||e.world!=w.getRegistryKey()||WorldEventRules.phase(now,e.start,WorldEventRules.STORM_TICKS)!=Phase.ACTIVE)continue;
            if(!WorldEventRules.inside(at.x-e.centre.x,at.z-e.centre.z,e.radius))continue;
            best=Math.max(best,WorldEventRules.power(e.kind.element,element));
        }
        return best;
    }
    public static int active(){return ACTIVE.size();}
    /** O centro do evento deste tipo em andamento neste mundo, ou null (comandos, QA). */
    public static Vec3d centre(ServerWorld w,String kind){for(var e:ACTIVE)if(e.world==w.getRegistryKey()&&e.kind.id.contains(kind))return e.centre;return null;}
    /** O id do evento que cobre um ponto, ou "" (comandos, QA). */
    public static String at(ServerWorld w,Vec3d at){for(var e:ACTIVE)if(e.world==w.getRegistryKey()&&WorldEventRules.inside(at.x-e.centre.x,at.z-e.centre.z,e.radius))return e.kind.id;return "";}

    // ---------------------------------------------------------------- places
    /** A célula livre sobre chão seco e sólido numa coluna, ou null (não carregada, água, lava, só folhas). */
    static BlockPos surface(ServerWorld w,double x,double z){
        int bx=(int)Math.floor(x),bz=(int)Math.floor(z);
        if(!w.isChunkLoaded(bx>>4,bz>>4))return null;
        var pos=new BlockPos(bx,w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,bx,bz),bz);
        var below=w.getBlockState(pos.down());
        if(pos.getY()<=w.getBottomY()+1||below.isAir()||!below.getFluidState().isEmpty()||below.isOf(Blocks.MAGMA_BLOCK)||!w.getFluidState(pos).isEmpty()||!w.getBlockState(pos).getCollisionShape(w,pos).isEmpty())return null;
        return pos;
    }
    /** Um local seco entre duas distâncias de um ponto, nem muito acima nem muito abaixo dele e fora de todo lugar protegido. */
    static BlockPos spot(ServerWorld w,Vec3d around,double min,double max,Random r){
        for(int i=0;i<16;i++){
            double a=r.nextDouble()*Math.PI*2,d=min+r.nextDouble()*(max-min);
            var pos=surface(w,around.x+Math.cos(a)*d,around.z+Math.sin(a)*d);
            if(pos!=null&&Math.abs(pos.getY()-around.y)<=14&&!ElementalTerrainService.protectedArea(w,pos))return pos;
        }
        return null;
    }
    private static List<ServerPlayerEntity> players(ServerWorld w,Event e,double radius){
        return w.getPlayers(p->!p.isSpectator()&&p.isAlive()&&WorldEventRules.inside(p.getX()-e.centre.x,p.getZ()-e.centre.z,radius));
    }
    private static void tell(ServerWorld w,Event e,Text text){for(var p:players(w,e,e.radius+32))p.sendMessage(text,false);}
    private static AetherCreatureEntity creature(ServerWorld w,List<String> species,BlockPos at,LivingEntity target){
        for(int tries=0;tries<species.size();tries++){
            var type=CreatureCatalog.TYPES.get(species.get(w.random.nextInt(species.size())));if(type==null)continue;
            var mob=type.create(w);if(mob==null)continue;
            mob.refreshPositionAndAngles(at.getX()+.5,at.getY(),at.getZ()+.5,w.random.nextFloat()*360,0);
            // Mantido no mundo enquanto o evento durar (um saqueador que se afastasse e sumisse por despawn seria uma
            // vitória de graça); o evento remove todos eles quando termina.
            mob.initialize(w,w.getLocalDifficulty(at),SpawnReason.EVENT,null);mob.addCommandTag(EVENT_TAG);mob.setPersistent();
            spawning=true;boolean placed;try{placed=w.spawnEntity(mob);}finally{spawning=false;}
            if(!placed)continue;
            if(target!=null)mob.setTarget(target);
            w.spawnParticles(ParticleTypes.PORTAL,at.getX()+.5,at.getY()+1,at.getZ()+.5,24,.4,.8,.4,.3);
            return mob;
        }
        return null;
    }
    private static int alive(ServerWorld w,Event e){int n=0;for(var id:e.mobs)if(w.getEntity(id) instanceof LivingEntity l&&l.isAlive())n++;return n;}
    private static void drop(ServerWorld w,Vec3d at,ItemStack stack){
        var item=new ItemEntity(w,at.x,at.y+.6,at.z,stack);item.setVelocity((w.random.nextDouble()-.5)*.15,.3,(w.random.nextDouble()-.5)*.15);item.setToDefaultPickupDelay();w.spawnEntity(item);
    }

    // ---------------------------------------------------------------- início e fim
    /** Inicia um evento em volta de um jogador. {@code forced} (o comando de um operador) sempre desperta o campeão da tempestade. */
    public static boolean start(Kind kind,ServerPlayerEntity near,boolean forced,boolean skipWarning){
        var w=near.getServerWorld();long now=w.getTime();
        for(var e:ACTIVE)if(e.kind==kind&&e.world==w.getRegistryKey())return false;
        Vec3d centre;double radius;
        if(kind.storm()){centre=near.getPos();radius=WorldEventRules.STORM_RADIUS;}
        else{
            var pos=spot(w,near.getPos(),kind==Kind.RIFT?28:20,kind==Kind.RIFT?52:32,w.random);if(pos==null)return false;
            centre=Vec3d.ofBottomCenter(pos);radius=kind==Kind.RIFT?WorldEventRules.RIFT_RADIUS:WorldEventRules.CARAVAN_RADIUS;
        }
        var e=new Event(kind,w.getRegistryKey(),centre,radius,skipWarning?now-WorldEventRules.WARNING_TICKS:now,forced);
        ACTIVE.add(e);
        if(kind==Kind.CARAVAN&&!caravan(w,e,near)){e.bar.clearPlayers();ACTIVE.remove(e);return false;}
        Text where=kind.storm()?Text.empty():Text.translatable("event.aetheria.where",(int)Math.round(Math.sqrt(near.squaredDistanceTo(centre))),Text.translatable("direction.aetheria."+bearing(near.getPos(),centre)));
        tell(w,e,Text.translatable("event.aetheria."+kind.id+".begins",where).formatted(Formatting.LIGHT_PURPLE));
        ModSounds.play(w,near.getPos(),ModSounds.first(kind==Kind.RIFT?"ominous_wake":kind.storm()?"cave_omen":"bell_toll","portal_rise"),SoundCategory.AMBIENT,1.2F,1);
        Aetheria.LOGGER.info("[WorldEvents] {} begins at {} {} {} (forced={})",kind.id,(int)centre.x,(int)centre.y,(int)centre.z,forced);
        return true;
    }
    private static String bearing(Vec3d from,Vec3d to){
        double dx=to.x-from.x,dz=to.z-from.z;
        return Math.abs(dx)>Math.abs(dz)?(dx>0?"east":"west"):(dz>0?"south":"north");
    }
    private static void end(MinecraftServer s,Event e,String outcome){
        e.bar.clearPlayers();ACTIVE.remove(e);
        var w=s.getWorld(e.world);
        if(w!=null){
            if(outcome!=null)tell(w,e,Text.translatable("event.aetheria."+e.kind.id+"."+outcome).formatted(outcome.equals("won")||outcome.equals("over")?Formatting.GREEN:Formatting.GRAY));
            // Ecos e saqueadores não sobrevivem ao evento que os chamou.
            for(var id:e.mobs)if(w.getEntity(id) instanceof AetherCreatureEntity mob&&mob.isAlive()){w.spawnParticles(ParticleTypes.POOF,mob.getX(),mob.getY()+.6,mob.getZ(),8,.3,.4,.3,.02);mob.discard();}
        }
        nextAt=s.getOverworld().getTime()+WorldEventRules.gap(s.getOverworld().random.nextDouble());
        Aetheria.LOGGER.info("[WorldEvents] {} ends: {}",e.kind.id,outcome);
    }
    private static void endAll(MinecraftServer s){for(var e:List.copyOf(ACTIVE))end(s,e,null);}

    // ---------------------------------------------------------------- os três eventos, duas vezes por segundo
    private static void storm(ServerWorld w,Event e,long now,Phase phase){
        var inside=players(w,e,e.radius);int tint=tint(e.kind);
        // A parte da tempestade no céu (cinzas flutuando, chuva, poeira) só é desenhada para quem está a céu aberto; a força dela chega às cavernas também.
        if(phase==Phase.WARNING){
            for(var p:inside)if(w.isSkyVisible(p.getBlockPos().up()))w.spawnParticles(p,ParticleTypes.WHITE_ASH,false,p.getX(),p.getY()+3,p.getZ(),6,6,2,6,.01);
            return;
        }
        if(inside.isEmpty())return;
        ParticleEffect drift=switch(e.kind){case STORM_FIRE->ParticleTypes.FLAME;case STORM_WATER->ParticleTypes.FALLING_WATER;case STORM_AIR->ParticleTypes.CLOUD;
            default->new BlockStateParticleEffect(ParticleTypes.FALLING_DUST,Blocks.SAND.getDefaultState());};
        for(var p:inside){
            if(!w.isSkyVisible(p.getBlockPos().up()))continue;
            w.spawnParticles(p,drift,false,p.getX(),p.getY()+4,p.getZ(),e.kind==Kind.STORM_AIR?5:10,7,2.5,7,e.kind==Kind.STORM_AIR?.12:.01);
            if(e.kind==Kind.STORM_FIRE)w.spawnParticles(p,ParticleTypes.ASH,false,p.getX(),p.getY()+2,p.getZ(),8,7,3,7,0);
        }
        // A cada oito segundos a tempestade é ouvida, e uma tempestade de terra é sentida.
        if((now-e.start)%160<10){
            var p=inside.get(w.random.nextInt(inside.size()));
            ModSounds.play(w,p.getPos(),ModSounds.first(switch(e.kind){case STORM_FIRE->"breath_fire";case STORM_WATER->"wave_crash";case STORM_AIR->"tornado_howl";default->"earth_quake";},"wind_gust"),SoundCategory.WEATHER,.8F,.8F);
            if(e.kind==Kind.STORM_EARTH)AbilityFx.shake(w,p.getPos(),24,10,.35F);
            AbilityFx.ring(w,p.getPos().add(0,.1,0),10,tint,24);
        }
        if(!e.championTried&&now>=(e.forced?e.start+WorldEventRules.WARNING_TICKS+60:WorldEventRules.championAt(e.start))){
            e.championTried=true;
            // Uma tempestade que veio sozinha só desperta o campeão ao lado de alguém experiente o bastante para enfrentá-lo.
            var ready=inside.stream().filter(p->WorldEventRules.championFor(com.aetheria.stats.StatsAttachment.get(p).level(),e.forced)).toList();
            if(!ready.isEmpty()&&(e.forced||w.random.nextDouble()<WorldEventRules.CHAMPION_CHANCE)){
                var near=ready.get(w.random.nextInt(ready.size()));var pos=spot(w,near.getPos(),12,22,w.random);
                var element=ElementalChampions.Element.of(e.kind.element);
                if(pos!=null&&element!=null)ElementalChampions.spawn(w,pos,element);
            }
        }
    }
    private static void rift(MinecraftServer s,ServerWorld w,Event e,long now,Phase phase){
        Vec3d c=e.centre;
        // O pilar: luz violeta bem acima da fenda, enviada até para quem está muito longe.
        var dust=new DustParticleEffect(Vec3d.unpackRgb(VIOLET).toVector3f(),3.5F);
        for(var p:w.getPlayers(p->p.squaredDistanceTo(c)<192*192))
            for(int i=0;i<12;i++)w.spawnParticles(p,i%3==0?ParticleTypes.REVERSE_PORTAL:dust,true,c.x,c.y+1.5+i*4,c.z,3,.25,1.6,.25,.02);
        if((now-e.start)%40<10){AbilityFx.rift(w,c.add(0,.4,0),c.add(0,5.5,0),1.8,VIOLET,44);ModSounds.play(w,c,ModSounds.first("void_rift","abyss_pulse"),SoundCategory.AMBIENT,.9F,.8F);}
        if(phase==Phase.WARNING)return;
        if(!e.engaged){
            if(!w.getPlayers(p->!p.isSpectator()&&p.isAlive()&&p.squaredDistanceTo(c)<WorldEventRules.RIFT_WAKE*WorldEventRules.RIFT_WAKE).isEmpty()){e.engaged=true;e.engagedAt=now;e.wave=0;}
            else if(phase==Phase.OVER){end(s,e,"faded");}
            return;
        }
        if(now>e.engagedAt+WorldEventRules.RIFT_FIGHT_TICKS){end(s,e,"faded");return;}
        if(alive(w,e)>0)return;
        if(e.wave>=WorldEventRules.RIFT_WAVES){
            // Selada: essências do acaso, fragmentos de cristal e um fragmento de eco, deixados onde a fenda estava.
            int n=WorldEventRules.riftEssences(w.random.nextDouble());
            for(int i=0;i<n;i++){var essence=ElementalGear.essence(ElementalGearRules.ELEMENTS.get(w.random.nextInt(4)));if(essence!=null)drop(w,c,new ItemStack(essence));}
            var shard=Registries.ITEM.get(Identifier.of(Aetheria.MOD_ID,"fragmento_de_cristal"));if(shard!=Items.AIR)drop(w,c,new ItemStack(shard,2+w.random.nextInt(3)));
            drop(w,c,new ItemStack(Items.ECHO_SHARD));ExperienceOrbEntity.spawn(w,c.add(0,1,0),40);
            AbilityFx.reaction(w,c.add(0,1.5,0),4,VIOLET,22);AbilityFx.ring(w,c.add(0,.1,0),8,VIOLET,24);ModSounds.play(w,c,ModSounds.first("ward_break","void_echo"),SoundCategory.AMBIENT,1.4F,1);
            end(s,e,"won");return;
        }
        e.wave++;e.mobs.clear();
        var hunters=w.getPlayers(p->!p.isSpectator()&&p.isAlive()&&p.squaredDistanceTo(c)<32*32);
        int size=WorldEventRules.waveSize(e.wave,hunters.size());
        for(int i=0;i<size;i++){var pos=spot(w,c,5,10,w.random);if(pos==null)continue;var mob=creature(w,WorldEventRules.ECHOES,pos,hunters.isEmpty()?null:hunters.get(i%hunters.size()));if(mob!=null)e.mobs.add(mob.getUuid());}
        e.waveTotal=Math.max(1,e.mobs.size());
        // Sem lugar para os ecos ficarem: a onda é tentada de novo, e uma fenda que nunca pode ser enfrentada simplesmente se fecha (sem loot de graça).
        if(e.mobs.isEmpty()){e.wave--;if(++e.failed>=10)end(s,e,"faded");return;}
        tell(w,e,Text.translatable("event.aetheria.rift.wave",e.wave,WorldEventRules.RIFT_WAVES).formatted(Formatting.LIGHT_PURPLE));
        ModSounds.play(w,c,ModSounds.first("cue_summon","summon_appear"),SoundCategory.HOSTILE,1.2F,.9F);
    }
    /** O caravaneiro e os saqueadores; false quando não há espaço para eles. */
    private static boolean caravan(ServerWorld w,Event e,ServerPlayerEntity near){
        BlockPos at=BlockPos.ofFloored(e.centre);
        var trader=EntityType.WANDERING_TRADER.create(w);if(trader==null)return false;
        trader.refreshPositionAndAngles(at.getX()+.5,at.getY(),at.getZ()+.5,0,0);trader.initialize(w,w.getLocalDifficulty(at),SpawnReason.EVENT,null);
        trader.setCustomName(Text.translatable("entity.aetheria.orun_caravaneer"));trader.setCustomNameVisible(true);trader.setDespawnDelay(WorldEventRules.CARAVAN_TICKS+2400);trader.addCommandTag("aetheria_caravaneer");
        if(!w.spawnEntity(trader))return false;
        e.merchant=trader.getUuid();
        int n=WorldEventRules.raiders(players(w,e,e.radius).size());
        for(int i=0;i<n;i++){var pos=spot(w,e.centre,12,18,w.random);if(pos==null)continue;var mob=creature(w,WorldEventRules.RAIDERS,pos,trader);if(mob!=null)e.mobs.add(mob.getUuid());}
        e.waveTotal=Math.max(1,e.mobs.size());e.engaged=true;
        if(e.mobs.isEmpty()){trader.discard();return false;}
        return true;
    }
    private static void caravanTick(MinecraftServer s,ServerWorld w,Event e,long now,Phase phase){
        var trader=e.merchant==null?null:w.getEntity(e.merchant);
        if(!(trader instanceof LivingEntity merchant)||!merchant.isAlive()){end(s,e,"lost");return;}
        int near=0,alive=0;
        for(var id:e.mobs)if(w.getEntity(id) instanceof AetherCreatureEntity mob&&mob.isAlive()){alive++;if(mob.squaredDistanceTo(merchant)<25)near++;if(mob.getTarget()==null)mob.setTarget(merchant);}
        if(now%20<10)e.cargo=WorldEventRules.cargo(e.cargo,near);
        if(e.cargo<=0){end(s,e,"lost");return;}
        if(alive==0||phase==Phase.OVER){
            Vec3d at=merchant.getPos();
            drop(w,at,new ItemStack(Items.EMERALD,WorldEventRules.caravanEmeralds(e.cargo)));
            var essence=ElementalGear.essence(ElementalGearRules.ELEMENTS.get(w.random.nextInt(4)));if(essence!=null)drop(w,at,new ItemStack(essence));
            // A notícia corre: todo mercador dá um preço melhor por um tempo a quem defendeu a carroça (e aos companheiros de clã por perto), e a cidade mais próxima se lembra.
            String nearCity=w.getRegistryKey()==World.OVERWORLD?com.aetheria.city.CityReputation.nearestCity(w,at.x,at.z,400):null;
            var rewarded=new java.util.LinkedHashSet<ServerPlayerEntity>();
            for(var p:players(w,e,24)){
                rewarded.add(p);
                rewarded.addAll(com.aetheria.social.Clans.alliesNear(w,p,48.0));
            }
            for(var p:rewarded){
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.HERO_OF_THE_VILLAGE,6000,0,false,false,true));
                if(nearCity!=null)com.aetheria.city.CityReputation.award(w,nearCity,p,12);
            }
            ExperienceOrbEntity.spawn(w,at.add(0,1,0),25);ModSounds.play(w,at,ModSounds.first("holy_chime","heal_sparkle"),SoundCategory.NEUTRAL,1.2F,1);
            end(s,e,"won");
        }
    }

    private static void tick(MinecraftServer s){
        if(s.getTicks()%10!=0)return;
        if(!STALE.isEmpty()){for(var entity:STALE)if(entity.isAlive())entity.discard();STALE.clear();}
        var overworld=s.getOverworld();
        if(!overworld.getGameRules().getBoolean(RULE)){if(!ACTIVE.isEmpty())endAll(s);nextAt=-1;return;}
        long clock=overworld.getTime();
        if(nextAt<0)nextAt=clock+WorldEventRules.FIRST_DELAY+WorldEventRules.gap(overworld.random.nextDouble())/3;
        if(ACTIVE.isEmpty()&&clock>=nextAt&&!SCRIPTED_ONLY){
            // Qualquer um no overworld que esteja em campo aberto: nunca dentro de uma cidade, de um santuário, de uma dungeon ou de uma luta contra chefe.
            var free=overworld.getPlayers(p->p.isAlive()&&!p.isSpectator()&&WorldEventRules.eventFor(com.aetheria.stats.StatsAttachment.get(p).level())&&!ElementalTerrainService.protectedArea(overworld,p.getBlockPos()));
            if(free.isEmpty()||!start(WorldEventRules.pick(overworld.random.nextDouble()),free.get(overworld.random.nextInt(free.size())),false,false))nextAt=clock+1200;
        }
        for(var e:List.copyOf(ACTIVE)){
            var w=s.getWorld(e.world);if(w==null){end(s,e,null);continue;}
            long now=w.getTime();var phase=WorldEventRules.phase(now,e.start,WorldEventRules.active(e.kind));
            // A barra pertence a quem estiver dentro da área do evento.
            var inside=players(w,e,e.radius);
            for(var p:inside)e.bar.addPlayer(p);
            for(var p:List.copyOf(e.bar.getPlayers()))if(!inside.contains(p))e.bar.removePlayer(p);
            if(phase!=e.shown){
                e.shown=phase;
                if(phase==Phase.ACTIVE){e.bar.setName(Text.translatable("event.aetheria."+e.kind.id+".active"));if(e.kind.storm())tell(w,e,Text.translatable("event.aetheria."+e.kind.id+".breaks").formatted(Formatting.GOLD));}
            }
            if(e.kind.storm()){
                e.bar.setPercent(WorldEventRules.remaining(now,e.start,WorldEventRules.STORM_TICKS));
                if(phase==Phase.OVER){end(s,e,"over");continue;}
                storm(w,e,now,phase);
            }else if(e.kind==Kind.RIFT){
                e.bar.setPercent(e.engaged&&e.wave>0?Math.clamp(alive(w,e)/(float)e.waveTotal,0F,1F):WorldEventRules.remaining(now,e.start,WorldEventRules.RIFT_TICKS));
                if(e.engaged&&e.wave>0)e.bar.setName(Text.translatable("event.aetheria.rift.bar",e.wave,WorldEventRules.RIFT_WAVES));
                rift(s,w,e,now,phase);
            }else{
                e.bar.setPercent(e.cargo/100F);e.bar.setName(Text.translatable("event.aetheria.caravan.bar",e.cargo));
                caravanTick(s,w,e,now,phase);
            }
        }
    }

    // ---------------------------------------------------------------- operators
    private static int command(ServerCommandSource src,String id,boolean now)throws com.mojang.brigadier.exceptions.CommandSyntaxException{
        var p=src.getPlayerOrThrow();var s=src.getServer();
        if(id.equals("parar")||id.equals("stop")){int n=ACTIVE.size();endAll(s);src.sendFeedback(()->Text.translatable("event.aetheria.command.stopped",n),true);return n;}
        if(id.equals("status")){
            String here=at(p.getServerWorld(),p.getPos());long wait=Math.max(0,nextAt-s.getOverworld().getTime())/20;
            src.sendFeedback(()->Text.translatable("event.aetheria.command.status",ACTIVE.size(),here.isEmpty()?"-":here,wait,ElementalChampions.active()),false);
            Aetheria.LOGGER.info("[WorldEvents] status active={} here={} nextInSeconds={} champions={} fire={} water={} air={} earth={} ice={}",ACTIVE.size(),here.isEmpty()?"-":here,wait,ElementalChampions.active(),
                power(p.getServerWorld(),p.getPos(),"fire"),power(p.getServerWorld(),p.getPos(),"water"),power(p.getServerWorld(),p.getPos(),"air"),power(p.getServerWorld(),p.getPos(),"earth"),power(p.getServerWorld(),p.getPos(),"ice"));
            return ACTIVE.size();
        }
        var kind=Kind.of(id);
        if(kind==null){src.sendError(Text.translatable("event.aetheria.command.unknown",id));return 0;}
        if(!s.getOverworld().getGameRules().getBoolean(RULE)){src.sendError(Text.translatable("event.aetheria.command.rule_off"));return 0;}
        boolean ok=start(kind,p,true,now);
        if(ok)src.sendFeedback(()->Text.translatable("event.aetheria.command.started",kind.id),true);else src.sendError(Text.translatable("event.aetheria.command.no_room",kind.id));
        return ok?1:0;
    }
    public static void init(){
        ElementalChampions.init();
        ServerTickEvents.END_SERVER_TICK.register(WorldEvents::tick);
        ServerLifecycleEvents.SERVER_STARTED.register(s->{ACTIVE.clear();nextAt=-1;});
        ServerLifecycleEvents.SERVER_STOPPING.register(s->{endAll(s);STALE.clear();nextAt=-1;});
        // Um eco ou saqueador deixado num chunk salvo por um crash ou por uma região descarregada no meio do evento não pertence mais a evento nenhum.
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents.ENTITY_LOAD.register((entity,world)->{
            if(spawning||!(entity instanceof AetherCreatureEntity)||!entity.getCommandTags().contains(EVENT_TAG))return;
            for(var e:ACTIVE)if(e.mobs.contains(entity.getUuid()))return;
            STALE.add(entity);
        });
        CommandRegistrationCallback.EVENT.register((dispatcher,registry,environment)->dispatcher.register(CommandManager.literal("aetheria").requires(src->src.hasPermissionLevel(2))
            .then(CommandManager.literal("evento").then(CommandManager.argument("id",StringArgumentType.word())
                .suggests((c,b)->{for(var k:Kind.values())b.suggest(k.id);b.suggest("status");b.suggest("parar");return b.buildFuture();})
                .executes(c->command(c.getSource(),StringArgumentType.getString(c,"id"),false))
                .then(CommandManager.literal("agora").executes(c->command(c.getSource(),StringArgumentType.getString(c,"id"),true)))))
            .then(CommandManager.literal("campeao").then(CommandManager.argument("elemento",StringArgumentType.word())
                .suggests((c,b)->{for(var e:ElementalChampions.Element.values())b.suggest(e.id);return b.buildFuture();})
                .executes(c->{
                    var p=c.getSource().getPlayerOrThrow();var element=ElementalChampions.Element.of(StringArgumentType.getString(c,"elemento"));
                    if(element==null){c.getSource().sendError(Text.translatable("event.aetheria.command.unknown",StringArgumentType.getString(c,"elemento")));return 0;}
                    var pos=spot(p.getServerWorld(),p.getPos(),8,14,p.getServerWorld().random);if(pos==null)pos=p.getBlockPos();
                    var mob=ElementalChampions.spawn(p.getServerWorld(),pos,element);
                    if(mob==null){c.getSource().sendError(Text.translatable("event.aetheria.command.no_room",element.id));return 0;}
                    mob.setTarget(p.isCreative()||p.isSpectator()?null:p);return 1;})))));
        Aetheria.LOGGER.info("[WorldEvents] storms, the Rift of Echoes, Orun's caravan and four champions ready (gamerule aetheriaWorldEvents)");
    }
    private WorldEvents(){}
}

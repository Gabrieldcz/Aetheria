package com.aetheria.city;

import com.aetheria.Aetheria;
import com.aetheria.entity.CitizenEntity;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleFactory;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleRegistry;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket;
import net.minecraft.network.packet.s2c.play.SubtitleS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleFadeS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleS2CPacket;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameRules;
import net.minecraft.world.Heightmap;
import java.util.*;
import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

/**
 * Ataques noturnos às cidades. De vez em quando, depois do anoitecer, com um jogador perto de uma das cidades (ou de Valcoroa), tambores soam
 * e uma horda marcha em ondas contra um dos portões (CityRaidRules): uma boss bar mostra o ataque e a onda, o
 * sino do portão chama os guardas, e os arqueiros nas torres (CityDefense) atiram conforme eles chegam. Quando a última onda
 * cai, a cidade comemora (sinos, fogos de artifício) e todo defensor por perto ganha XP, esmeraldas, uma gema e a
 * gratidão da cidade; ao amanhecer, ou sem ninguém nas muralhas, o ataque se dissipa e a horda some de volta na escuridão.
 * Um ataque por vez, no máximo 16 atacantes vivos, tudo checado uma vez por segundo; {@code /gamerule
 * aetheriaCityRaids false} os desliga. A missão de Véspera e os contratos de defesa da guilda trazem um na noite seguinte.
 */
public final class CityRaids {
    public static final GameRules.Key<GameRules.BooleanRule> ENABLED=GameRuleRegistry.register("aetheriaCityRaids",GameRules.Category.MOBS,GameRuleFactory.createBooleanRule(true));
    public static final String TAG="aetheria_raider",QUEST="def_01_cerco_noturno",TRIAL="city_raid";
    public enum End{VICTORY,DAWN,ABANDONED,STOPPED}

    static final class Raid {
        final String city;final boolean capital,night;final int waves;final long seed;
        final ServerBossBar bar=new ServerBossBar(Text.empty(),BossBar.Color.RED,BossBar.Style.NOTCHED_10);
        int wave,gate,size,spawned,pause,idle,guardKills,playerKills,fled;
        final List<String> queue=new ArrayList<>();
        final Set<UUID> alive=new HashSet<>();final Map<UUID,Integer> missing=new HashMap<>();
        final Map<UUID,Integer> kills=new HashMap<>();final Set<UUID> defenders=new HashSet<>();
        long waveAt;
        Raid(String city,boolean capital,boolean night,long seed){this.city=city;this.capital=capital;this.night=night;this.seed=seed;waves=CityRaidRules.waves(capital);}
    }
    private static final Map<String,Raid> RAIDS=new LinkedHashMap<>();
    /** Id da cidade -> o primeiro dia em que outro ataque pode vir. */
    private static final Map<String,Long> REST=new HashMap<>();
    /** Id da cidade -> o dia (noite) em que terminou seu último ataque: o próximo convocado vem, no mínimo, na noite seguinte. */
    private static final Map<String,Long> ENDED=new HashMap<>();

    public static boolean active(String city){return RAIDS.containsKey(city);}

    public static void init(){
        ServerTickEvents.END_SERVER_TICK.register(CityRaids::tick);
        ServerLifecycleEvents.SERVER_STOPPING.register(s->{for(var r:List.copyOf(RAIDS.values()))finish(s.getOverworld(),r,End.STOPPED);RAIDS.clear();REST.clear();ENDED.clear();});
        ServerLivingEntityEvents.AFTER_DEATH.register((e,source)->{
            if(!e.getCommandTags().contains(TAG))return;
            for(var r:RAIDS.values())if(r.alive.remove(e.getUuid())){
                if(source.getAttacker() instanceof ServerPlayerEntity p){
                    r.playerKills++;r.kills.merge(p.getUuid(),1,Integer::sum);r.defenders.add(p.getUuid());
                    // Cooperação de clã: colegas de clã por perto lutando/curando junto dividem o crédito de defensor.
                    for(var ally:com.aetheria.social.Clans.alliesNear(p.getServerWorld(),p,48.0)){
                        r.defenders.add(ally.getUuid());
                        if(ally!=p&&r.kills.getOrDefault(ally.getUuid(),0)==0)r.kills.put(ally.getUuid(),1);
                    }
                }
                else if(source.getAttacker() instanceof CitizenEntity)r.guardKills++;
                return;
            }
        });
        CommandRegistrationCallback.EVENT.register((d,reg,env)->d.register(literal("aetheria").requires(s->s.hasPermissionLevel(2)).then(literal("raid")
            .then(literal("start").then(argument("city",com.mojang.brigadier.arguments.StringArgumentType.word()).executes(c->{
                var w=c.getSource().getServer().getOverworld();var id=com.mojang.brigadier.arguments.StringArgumentType.getString(c,"city");var r=CityWorldState.get(w).cities.get(id);
                if(r==null||!r.built()||!RAIDS.isEmpty())return 0;start(w,r,CityRaidRules.startHours(w.getTimeOfDay()));return 1;})))
            .then(literal("stop").executes(c->{var w=c.getSource().getServer().getOverworld();int n=RAIDS.size();for(var r:List.copyOf(RAIDS.values()))finish(w,r,End.STOPPED);return n;}))
            .then(literal("status").executes(c->status(c.getSource().getPlayerOrThrow())))
            // QA: aceita um contrato da guilda independentemente do quadro de hoje (um de defesa, para acompanhá-lo durante um ataque).
            .then(literal("contract").then(argument("id",com.mojang.brigadier.arguments.StringArgumentType.word()).executes(c->com.aetheria.exploration.VillageContracts.acceptAny(c.getSource().getPlayerOrThrow(),com.mojang.brigadier.arguments.StringArgumentType.getString(c,"id"))?1:0))))));
    }

    // ---------------------------------------------------------------- quando vem um ataque

    private static void tick(MinecraftServer s){
        var w=s.getOverworld();
        if(!RAIDS.isEmpty()&&s.getTicks()%20==11){
            if(!w.getGameRules().getBoolean(ENABLED)){for(var r:List.copyOf(RAIDS.values()))finish(w,r,End.STOPPED);return;}
            for(var r:List.copyOf(RAIDS.values()))step(w,r);
        }
        if(s.getTicks()%200!=113||!RAIDS.isEmpty()||!w.getGameRules().getBoolean(ENABLED)||!CityRaidRules.startHours(w.getTimeOfDay()))return;
        long day=Math.floorDiv(w.getTimeOfDay(),24000L);
        for(var r:CityWorldState.get(w).cities.values()){
            if(!r.built())continue;
            var near=near(w,r,64);if(near.isEmpty())continue;
            // A missão de Véspera ou um contrato de defesa traz a horda na primeira noite em que um defensor estiver junto às muralhas.
            // (mas nunca na mesma noite do último ataque à cidade)
            boolean called=ENDED.getOrDefault(r.id(),Long.MIN_VALUE)<day&&near.stream().anyMatch(p->wantsRaid(p,r));
            if(!called&&(REST.getOrDefault(r.id(),Long.MIN_VALUE)>day||w.random.nextInt(CityRaidRules.CHANCE)!=0))continue;
            start(w,r,true);return;
        }
    }
    private static boolean wantsRaid(ServerPlayerEntity p,CityRegion r){
        var data=com.aetheria.quests.QuestDataAttachment.get(p);
        if(data.isActive(QUEST)&&data.progress(QUEST,0)<1)return true;
        return com.aetheria.exploration.VillageContracts.wantsDefence(p,r.id());
    }
    /** Jogadores junto à cidade, no mundo dela: dentro das muralhas ou até `margin` além delas. */
    private static List<ServerPlayerEntity> near(ServerWorld w,CityRegion r,int margin){
        var out=new ArrayList<ServerPlayerEntity>();
        for(var p:w.getPlayers())if(!p.isSpectator()&&p.isAlive()&&Math.abs(p.getX()-r.x())<r.radius()+margin&&Math.abs(p.getZ()-r.z())<r.radius()+margin&&Math.abs(p.getY()-r.y())<80)out.add(p);
        return out;
    }
    /** Os portões mais externos da cidade: deslocamento a partir do centro e o índice do seu sino (CityStreetLife), ou -1 em Valcoroa. */
    private static int[][] gates(CityRegion r){
        if(r.id().equals(CapitalCity.ID)){int R=CapitalCity.R;return new int[][]{{0,-R,-1},{R,0,-1},{0,R,-1},{-R,0,-1}};}
        return CityStreetLife.outerGates(r);
    }
    private static Text gateName(int[] g){return Text.translatable("event.aetheria.raid.gate."+(g[1]<0?"north":g[0]>0?"east":g[1]>0?"south":"west"));}
    private static Text cityName(Raid raid){return Text.literal(CityStreetLife.cityName(raid.city));}

    static void start(ServerWorld w,CityRegion r,boolean night){
        var raid=new Raid(r.id(),r.id().equals(CapitalCity.ID),night,w.getTime()^r.id().hashCode());
        RAIDS.put(r.id(),raid);
        for(var p:near(w,r,96))raid.defenders.add(p.getUuid());
        Aetheria.LOGGER.info("[Raid] {} attacked: {} waves, defenders={} night={}",r.id(),raid.waves,raid.defenders.size(),night);
        nextWave(w,r,raid);
        for(var p:near(w,r,128)){
            p.networkHandler.sendPacket(new TitleFadeS2CPacket(10,60,20));
            p.networkHandler.sendPacket(new TitleS2CPacket(Text.translatable("event.aetheria.raid.title").styled(s->s.withColor(0xD9413A))));
            p.networkHandler.sendPacket(new SubtitleS2CPacket(Text.translatable("event.aetheria.raid.subtitle",cityName(raid))));
        }
    }
    private static void nextWave(ServerWorld w,CityRegion r,Raid raid){
        raid.wave++;var g=gates(r);
        raid.gate=raid.wave==1?w.random.nextInt(4):Math.floorMod(raid.gate+1+w.random.nextInt(3),4);
        int players=Math.max(1,near(w,r,64).size());
        raid.queue.clear();raid.queue.addAll(CityRaidRules.wave(raid.wave,raid.waves,players,raid.capital,raid.seed));
        raid.size=raid.queue.size();raid.spawned=0;raid.waveAt=w.getTime();raid.pause=0;raid.missing.clear();
        raid.bar.setColor(BossBar.Color.RED);raid.bar.setPercent(1);bar(raid);
        var gate=g[raid.gate];
        for(var p:near(w,r,128)){
            p.sendMessage(Text.translatable(raid.wave==1?"event.aetheria.raid.start":"event.aetheria.raid.wave",cityName(raid),gateName(gate),raid.wave,raid.waves).styled(s->s.withColor(raid.wave==1?0xE0533F:0xF0B040)),false);
            // A trompa de guerra vinda do lado do portão, como num raid vanilla.
            double gx=r.x()+gate[0]+.5,gz=r.z()+gate[1]+.5,dx=gx-p.getX(),dz=gz-p.getZ(),dl=Math.max(1,Math.hypot(dx,dz));
            p.networkHandler.sendPacket(new PlaySoundS2CPacket(SoundEvents.EVENT_RAID_HORN,SoundCategory.NEUTRAL,p.getX()+dx/dl*13,p.getY(),p.getZ()+dz/dl*13,64F,raid.wave==raid.waves?.85F:1F,w.random.nextLong()));
        }
        if(gate[2]>=0)CityStreetLife.alarm(w,r,gate[2],600);
        Aetheria.LOGGER.info("[Raid] {} wave {}/{}: {} marchers at gate {}",r.id(),raid.wave,raid.waves,raid.size,gateName(gate).getString());
    }
    private static void bar(Raid raid){
        int left=raid.alive.size()+raid.queue.size();
        raid.bar.setName(raid.pause>0?Text.translatable("event.aetheria.raid.bar_next",cityName(raid),raid.wave+1,raid.waves)
            :Text.translatable("event.aetheria.raid.bar",cityName(raid),raid.wave,raid.waves,left));
    }

    // ---------------------------------------------------------------- o ataque, uma vez por segundo

    private static void step(ServerWorld w,Raid raid){
        var r=CityWorldState.get(w).cities.get(raid.city);
        if(r==null){finish(w,raid,End.STOPPED);return;}
        if(raid.night&&CityRaidRules.dawn(w.getTimeOfDay())){finish(w,raid,End.DAWN);return;}
        var near=near(w,r,96);
        if(near.isEmpty()){if(++raid.idle>=30){finish(w,raid,End.ABANDONED);return;}}else raid.idle=0;
        for(var p:near)raid.defenders.add(p.getUuid());
        // A barra para quem estiver junto às muralhas.
        var shown=new HashSet<>(raid.bar.getPlayers());
        for(var p:near(w,r,128))if(!shown.remove(p))raid.bar.addPlayer(p);
        for(var p:shown)raid.bar.removePlayer(p);
        if(raid.pause>0){
            if(--raid.pause==0)nextWave(w,r,raid);
            else{raid.bar.setPercent(1-raid.pause/10F);bar(raid);}
            return;
        }
        var gate=gates(r)[raid.gate];
        // Até quatro atacantes novos por segundo, lá fora na estrada além do portão.
        for(int n=0;n<4&&!raid.queue.isEmpty()&&raid.alive.size()<16;n++){
            var id=raid.queue.removeFirst();var m=spawn(w,r,raid,id,gate);
            if(m!=null){raid.alive.add(m.getUuid());raid.spawned++;}
        }
        // Cada um vai atrás do guarda ou jogador mais próximo, ou marcha pelo portão rumo à praça.
        for(var uuid:List.copyOf(raid.alive)){
            if(!(w.getEntity(uuid) instanceof MobEntity m)){if(raid.missing.merge(uuid,1,Integer::sum)>30){raid.alive.remove(uuid);raid.fled++;}continue;}
            raid.missing.remove(uuid);
            if(!m.isAlive())continue;
            // Perdido longe lá fora (caiu numa ravina, foi levado por um rio): volta para a escuridão.
            if(Math.max(Math.abs(m.getX()-r.x()),Math.abs(m.getZ()-r.z()))>r.radius()+90){m.discard();raid.alive.remove(uuid);raid.fled++;continue;}
            march(w,r,m,gate);
        }
        // Tempo demais nisso: os retardatários da onda desistem e vão embora.
        if(w.getTime()-raid.waveAt>4800&&raid.queue.isEmpty()){for(var uuid:List.copyOf(raid.alive))if(w.getEntity(uuid) instanceof MobEntity m){poof(w,m);m.discard();raid.fled++;}raid.alive.clear();}
        if(gate[2]>=0&&!raid.alive.isEmpty()&&w.getTime()%200<20)CityStreetLife.alarm(w,r,gate[2],400);
        int left=raid.alive.size()+raid.queue.size();
        raid.bar.setPercent(raid.size==0?0:Math.clamp(left/(float)raid.size,0,1));bar(raid);
        if(left==0){
            if(raid.wave>=raid.waves){finish(w,raid,End.VICTORY);return;}
            raid.pause=10;raid.bar.setColor(BossBar.Color.YELLOW);raid.bar.setPercent(0);bar(raid);
            for(var p:near(w,r,128))p.sendMessage(Text.translatable("event.aetheria.raid.wave_down",raid.wave,raid.waves).styled(s->s.withColor(0x9ED36A)),true);
        }
    }
    private static MobEntity spawn(ServerWorld w,CityRegion r,Raid raid,String id,int[] gate){
        boolean captain=id.equals(CityRaidRules.CAPTAIN);
        var type=captain?EntityType.ZOMBIE:Registries.ENTITY_TYPE.getOrEmpty(Identifier.of(id)).orElse(EntityType.ZOMBIE);
        var at=spot(w,r,gate);if(at==null)return null;
        if(!(type.create(w) instanceof MobEntity m))return null;
        m.refreshPositionAndAngles(at.getX()+.5,at.getY(),at.getZ()+.5,w.random.nextFloat()*360,0);
        m.initialize(w,w.getLocalDifficulty(at),SpawnReason.EVENT,null);
        m.addCommandTag(TAG);m.addCommandTag(TAG+"_"+r.id());m.setPersistent();
        if(m instanceof net.minecraft.entity.mob.ZombieEntity z&&z.isBaby())z.setBaby(false);
        if(captain){
            var hp=m.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH);if(hp!=null)hp.setBaseValue(raid.capital?90:60);m.setHealth(m.getMaxHealth());
            var dmg=m.getAttributeInstance(EntityAttributes.GENERIC_ATTACK_DAMAGE);if(dmg!=null)dmg.setBaseValue(6);
            m.equipStack(EquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET));m.equipStack(EquipmentSlot.CHEST,new ItemStack(Items.IRON_CHESTPLATE));m.equipStack(EquipmentSlot.MAINHAND,new ItemStack(Items.IRON_AXE));
            for(var s:EquipmentSlot.values())m.setEquipmentDropChance(s,0);
            m.setCustomName(Text.translatable("entity.aetheria.raid_captain"));m.setCustomNameVisible(true);
            m.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING,StatusEffectInstance.INFINITE,0,false,false));
        }else for(var s:EquipmentSlot.values())m.setEquipmentDropChance(s,0);
        w.spawnEntity(m);
        return m;
    }
    /** Um ponto na estrada além do portão: de 20 a 30 blocos para fora, um pouco para um lado ou outro, em chão seco, longe do nariz de um jogador. */
    private static BlockPos spot(ServerWorld w,CityRegion r,int[] gate){
        double len=Math.max(1,Math.hypot(gate[0],gate[1])),ox=gate[0]/len,oz=gate[1]/len;
        for(int i=0;i<20;i++){
            double out=(i<16?20:12)+w.random.nextInt(10),lat=w.random.nextInt(17)-8;
            int x=r.x()+gate[0]+(int)Math.round(ox*out-oz*lat),z=r.z()+gate[1]+(int)Math.round(oz*out+ox*lat);
            if(!w.isChunkLoaded(x>>4,z>>4))continue;
            int y=w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,x,z);var p=new BlockPos(x,y,z);
            if(Math.abs(y-r.y())>24||!w.getFluidState(p.down()).isEmpty()||!w.getFluidState(p).isEmpty())continue;
            if(!w.getBlockState(p).getCollisionShape(w,p).isEmpty()||!w.getBlockState(p.up()).getCollisionShape(w,p.up()).isEmpty())continue;
            if(w.getClosestPlayer(x+.5,y,z+.5,7,false)!=null)continue;
            return p;
        }
        return null;
    }
    private static void march(ServerWorld w,CityRegion r,MobEntity m,int[] gate){
        var t=m.getTarget();
        if(t!=null&&t.isAlive()&&!(t instanceof PlayerEntity p&&(p.isCreative()||p.isSpectator()))&&m.squaredDistanceTo(t)<24*24)return;
        LivingEntity prey=null;double best=15*15;
        for(var g:w.getEntitiesByClass(CitizenEntity.class,m.getBoundingBox().expand(15,6,15),c->c.isAlive()&&c.guard()&&!c.sentinel())){double d=g.squaredDistanceTo(m);if(d<best){best=d;prey=g;}}
        for(var p:w.getPlayers()){if(p.isCreative()||p.isSpectator())continue;double d=p.squaredDistanceTo(m);if(d<best){best=d;prey=p;}}
        if(prey!=null){m.setTarget(prey);return;}
        if(!m.getNavigation().isIdle()&&w.getTime()%60>=20)return;
        double gx=r.x()+gate[0]+.5,gz=r.z()+gate[1]+.5,len=Math.max(1,Math.hypot(gate[0],gate[1]));
        boolean outside=Math.max(Math.abs(m.getX()-r.x()),Math.abs(m.getZ()-r.z()))>Math.max(Math.abs(gate[0]),Math.abs(gate[1]))-1;
        double tx,tz;
        if(outside&&Math.hypot(m.getX()-gx,m.getZ()-gz)>4){tx=gx+gate[0]/len*2;tz=gz+gate[1]/len*2;}
        else{tx=r.x()+.5+gate[0]*.35;tz=r.z()+.5+gate[1]*.35;}
        int y=w.isChunkLoaded(BlockPos.ofFloored(tx,0,tz))?w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,(int)Math.floor(tx),(int)Math.floor(tz)):r.y()+1;
        m.getNavigation().startMovingTo(tx,Math.min(y,r.y()+2),tz,1.0);
    }
    private static void poof(ServerWorld w,MobEntity m){w.spawnParticles(ParticleTypes.LARGE_SMOKE,m.getX(),m.getBodyY(.5),m.getZ(),8,.3,.5,.3,.02);}

    // ---------------------------------------------------------------- o fim de um ataque

    static void finish(ServerWorld w,Raid raid,End end){
        RAIDS.remove(raid.city);
        var r=CityWorldState.get(w).cities.get(raid.city);
        for(var uuid:raid.alive)if(w.getEntity(uuid) instanceof MobEntity m){poof(w,m);m.discard();}
        raid.bar.clearPlayers();
        long day=Math.floorDiv(w.getTimeOfDay(),24000L);
        REST.put(raid.city,day+(end==End.VICTORY?CityRaidRules.REST_AFTER_VICTORY:CityRaidRules.REST_AFTER_FADE));
        // Um ataque que passou da meia-noite e entrou pela madrugada pertence à noite que começou no dia anterior.
        ENDED.put(raid.city,Math.floorMod(w.getTimeOfDay(),24000L)<12000?day-1:day);
        Aetheria.LOGGER.info("[Raid] {} ends: {} wave={}/{} guardKills={} playerKills={} fled={} defenders={}",raid.city,end,raid.wave,raid.waves,raid.guardKills,raid.playerKills,raid.fled,raid.defenders.size());
        if(r==null)return;
        if(end==End.VICTORY){victory(w,r,raid);return;}
        if(end==End.STOPPED)return;
        for(var p:near(w,r,128))p.sendMessage(Text.translatable(end==End.DAWN?"event.aetheria.raid.dawn":"event.aetheria.raid.abandoned",cityName(raid)).styled(s->s.withColor(0xA0A0A0)),false);
    }
    private static final String[] GEMS={"aetheria:ruby","aetheria:sapphire","aetheria:topaz"};
    private static void victory(ServerWorld w,CityRegion r,Raid raid){
        // Sinos em todos os portões e fogos de artifício sobre a praça.
        if(!raid.capital)for(var g:gates(r))CityStreetLife.alarm(w,r,g[2],1);
        for(int i=0;i<4;i++)firework(w,r.x()+.5+w.random.nextInt(17)-8,r.y()+3,r.z()+.5+w.random.nextInt(17)-8,i);
        int total=raid.guardKills+raid.playerKills;
        for(var uuid:raid.defenders){
            var p=w.getServer().getPlayerManager().getPlayer(uuid);
            if(p==null||p.getServerWorld()!=w||Math.max(Math.abs(p.getX()-r.x()),Math.abs(p.getZ()-r.z()))>r.radius()+160)continue;
            int mine=raid.kills.getOrDefault(uuid,0);var reward=CityRaidRules.reward(raid.waves,mine,raid.capital);
            p.networkHandler.sendPacket(new TitleFadeS2CPacket(10,70,20));
            p.networkHandler.sendPacket(new TitleS2CPacket(Text.translatable("event.aetheria.raid.victory").styled(s->s.withColor(0xF2C94C))));
            p.networkHandler.sendPacket(new SubtitleS2CPacket(Text.translatable("event.aetheria.raid.victory_sub",cityName(raid))));
            p.sendMessage(Text.translatable("event.aetheria.raid.summary",cityName(raid),total,mine,raid.guardKills).styled(s->s.withColor(0x9ED36A)),false);
            int xp=CityServices.applyXpBonus(p,reward.xp());
            com.aetheria.stats.StatsService.set(p,com.aetheria.stats.StatsAttachment.get(p).gainXp(xp));
            var gem=Registries.ITEM.get(Identifier.of(GEMS[w.random.nextInt(GEMS.length)]));
            give(p,new ItemStack(Items.EMERALD,reward.emeralds()));give(p,new ItemStack(gem,reward.gems()));
            int thanks=CityReputation.award(w,r.id(),p,reward.gratitude());
            p.sendMessage(Text.translatable("event.aetheria.raid.reward",xp,reward.emeralds(),reward.gems(),gem.getName()).styled(s->s.withColor(0xC8E6A0)),false);
            p.sendMessage(Text.translatable("event.aetheria.raid.gratitude",cityName(raid),reward.gratitude(),thanks).styled(s->s.withColor(0x7FD1E8)),false);
            com.aetheria.quests.QuestService.onEvent(p,TRIAL);
            com.aetheria.exploration.VillageContracts.defended(p,r.id());
            com.aetheria.exploration.AetheriaAdvancements.grant(p,"raid_defender");
            Aetheria.LOGGER.info("[Raid] {} rewarded: xp={} emeralds={} gems={} {} gratitude={} (total {}) kills={}",p.getName().getString(),reward.xp(),reward.emeralds(),reward.gems(),Registries.ITEM.getId(gem),reward.gratitude(),thanks,mine);
        }
    }
    private static void give(ServerPlayerEntity p,ItemStack s){p.giveItemStack(s);if(!s.isEmpty())p.dropItem(s,false);}
    private static void firework(ServerWorld w,double x,double y,double z,int i){
        var stack=new ItemStack(Items.FIREWORK_ROCKET);
        int[][] colors={{0xF2C94C,0xFFFFFF},{0xD9413A,0xF2C94C},{0x3A7BD9,0xFFFFFF},{0x9ED36A,0xF2C94C}};
        var shape=i%2==0?net.minecraft.component.type.FireworkExplosionComponent.Type.LARGE_BALL:net.minecraft.component.type.FireworkExplosionComponent.Type.STAR;
        var boom=new net.minecraft.component.type.FireworkExplosionComponent(shape,it.unimi.dsi.fastutil.ints.IntList.of(colors[i%4]),it.unimi.dsi.fastutil.ints.IntList.of(0xFFFFFF),true,i%2==1);
        stack.set(net.minecraft.component.DataComponentTypes.FIREWORKS,new net.minecraft.component.type.FireworksComponent(1+i%2,List.of(boom)));
        w.spawnEntity(new net.minecraft.entity.projectile.FireworkRocketEntity(w,x,y,z,stack));
    }

    // ---------------------------------------------------------------- QA

    /** Nível lido de volta pelo QA: 1000 durante um ataque, + onda * 100 + atacantes restantes (na fila e vivos), + 10000 * o portão (0 norte, 1 leste, 2 sul, 3 oeste), +100000 entre ondas. */
    private static int status(ServerPlayerEntity p){
        var raid=RAIDS.values().stream().findFirst().orElse(null);
        int lv=raid==null?0:1000+raid.wave*100+Math.min(99,raid.alive.size()+raid.queue.size())+raid.gate*10000+(raid.pause>0?100000:0);
        p.addExperienceLevels(lv-p.experienceLevel);
        if(raid!=null)Aetheria.LOGGER.info("[Raid] status {} wave={}/{} alive={} queued={} guardKills={} playerKills={}",raid.city,raid.wave,raid.waves,raid.alive.size(),raid.queue.size(),raid.guardKills,raid.playerKills);
        return lv;
    }
    private CityRaids(){}
}

package com.aetheria.worldcontent;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleFactory;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleRegistry;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtHelper;
import net.minecraft.nbt.NbtList;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.GameRules;
import net.minecraft.world.PersistentState;
import net.minecraft.world.World;
import net.minecraft.world.chunk.WorldChunk;
import java.util.*;

/**
 * Todo bloco que uma habilidade elemental muda no mundo passa por aqui, e todos eles são devolvidos.
 *
 * <p>Existem dois tipos de mudança. Um bloco <b>erguido</b> (um muro de terra, um pilar, uma prisão de rocha ou gelo) só é colocado
 * no ar ou numa planta substituível, tem pontos de vida para que mobs pesados possam quebrá-lo, e some sozinho. Um bloco <b>arrancado</b>
 * (o torrão de chão que um Geomante arranca para arremessar) deixa um buraco que se fecha de novo depois de alguns segundos.
 * Nada aqui pode remover um bloco com block entity, bedrock, obsidiana, um portal, algo inquebrável ou um fluido, e
 * dentro de uma cidade, de um santuário, de Atlântida, da cidadela, do Tártaro, do Olimpo, de uma dungeon ou de uma luta contra chefe nada é removido
 * em absoluto: a rocha que voa é uma cópia do chão, e os muros só se erguem no ar vazio.</p>
 *
 * <p>A restauração acontece quando o bloco expira, quando o chunk dele é descarregado, quando o servidor para, quando o dono passa
 * do limite por jogador e, para o que um crash tiver deixado para trás, quando o chunk for carregado de novo (a lista pendente é salva com
 * o mundo). Blocos conjurados nunca dropam itens, seja como for que forem destruídos (ver {@code ConjuredBlockDropsMixin}).</p>
 */
public final class ElementalTerrainService {
    public static final GameRules.Key<GameRules.BooleanRule> ENABLED=GameRuleRegistry.register("aetheriaElementalTerrain",GameRules.Category.PLAYER,GameRuleFactory.createBooleanRule(true));
    public static final GameRules.Key<GameRules.BooleanRule> RESTORE=GameRuleRegistry.register("aetheriaElementalTerrainRestore",GameRules.Category.PLAYER,GameRuleFactory.createBooleanRule(true));
    public enum Kind { WALL, PILLAR, PRISON, ICE, HOLE }
    /** Um bloco alterado. {@code original} é o que volta; {@code placed} é o que fica ali enquanto isso (ar, no caso de um buraco). */
    public static final class Temp {
        public final RegistryKey<World> world;public final BlockPos pos;public final BlockState original,placed;public final UUID owner;
        public final int group;public final Kind kind;public final long created;long expires;float hp;int retries;
        /** A superfície viva (grama, micélio, nylium) sobre a qual este bloco foi erguido, se houver: um bloco sólido em cima dela
         *  a mata em segundos, então ela é devolvida quando o bloco some. Nulo quando nada embaixo dele pode morrer. */
        BlockState ground;
        Temp(RegistryKey<World> world,BlockPos pos,BlockState original,BlockState placed,UUID owner,int group,Kind kind,long created,long expires,float hp){
            this.world=world;this.pos=pos;this.original=original;this.placed=placed;this.owner=owner;this.group=group;this.kind=kind;this.created=created;this.expires=expires;this.hp=hp;
        }
        public float hp(){return hp;}
        public boolean raised(){return kind!=Kind.HOLE;}
    }
    private record Pending(RegistryKey<World> world,BlockPos pos,BlockState state,UUID owner,long due,int life,float hp,int group,Kind kind,int tries){}
    /** Blocos erguidos que um único jogador pode ter de pé ao mesmo tempo; o grupo mais antigo desmorona para abrir espaço. */
    public static final int PER_PLAYER=120;
    /** Ticks até um bloco arrancado crescer de volta. */
    public static final int PLUCK_TICKS=160;
    private static final int FLAGS=Block.NOTIFY_LISTENERS|Block.FORCE_STATE|Block.SKIP_DROPS;
    private static final Map<RegistryKey<World>,Long2ObjectOpenHashMap<Temp>> ACTIVE=new HashMap<>();
    private static final List<Pending> PENDING=new ArrayList<>();
    private static int groups,total;
    private static long crumbleTick=-1;private static int crumbleSounds;

    // ---------------------------------------------------------------- queries
    public static boolean enabled(ServerWorld w){return w.getGameRules().getBoolean(ENABLED);}
    public static int group(){return ++groups;}
    public static int active(){return total;}
    public static Temp get(World w,BlockPos pos){var m=ACTIVE.get(w.getRegistryKey());return m==null?null:m.get(pos.asLong());}
    /** Há um bloco conjurado aqui (um muro, um pilar, uma barra de prisão): a pergunta que a IA das criaturas faz sobre o que a bloqueia. */
    public static boolean isTemp(World w,BlockPos pos){var t=get(w,pos);return t!=null&&t.raised();}
    /** Qualquer mudança registrada, erguida ou arrancada. */
    public static boolean tracked(World w,BlockPos pos){return get(w,pos)!=null;}
    /** O bloco que está aqui é um que este serviço conjurou (e não algo que um jogador colocou depois no lugar dele). */
    public static boolean conjured(World w,BlockPos pos,Block block){var t=get(w,pos);return t!=null&&t.raised()&&t.placed.isOf(block);}
    public static List<Temp> group(ServerWorld w,int group){
        var m=ACTIVE.get(w.getRegistryKey());if(m==null||group==0)return List.of();
        var out=new ArrayList<Temp>();for(var t:m.values())if(t.group==group&&t.raised())out.add(t);return out;
    }
    public static int owned(UUID owner){int n=0;for(var m:ACTIVE.values())for(var t:m.values())if(t.raised()&&t.owner.equals(owner))n++;return n;}

    /** Chão que é terra ou pedra comum: a única coisa que é de fato arrancada do mundo. */
    public static boolean earthen(BlockState s){return earth(s)!=null;}
    /** Do que é feito um muro ou pilar erguido sobre este chão: do próprio material do chão, tornado estável e sem valor (nada
     *  de areia caindo, gelo derretendo nem minério), ou da pedra-base da dimensão quando o piso foi feito por alguém. */
    public static BlockState material(ServerWorld w,BlockPos ground){
        var s=w.getBlockState(ground);var m=earth(s);if(m!=null)return m;
        String id=net.minecraft.registry.Registries.BLOCK.getId(s.getBlock()).getPath();
        if(id.contains("deepslate"))return Blocks.DEEPSLATE.getDefaultState();
        if(w.getRegistryKey()==World.NETHER)return id.contains("blackstone")||id.contains("basalt")?Blocks.BLACKSTONE.getDefaultState():Blocks.NETHERRACK.getDefaultState();
        if(w.getRegistryKey()==World.END)return Blocks.END_STONE.getDefaultState();
        return ground.getY()<0?Blocks.DEEPSLATE.getDefaultState():Blocks.STONE.getDefaultState();
    }
    /** A fileira de cima mantém a superfície de onde o muro subiu (grama continua grama), para parecer chão levantado. */
    public static BlockState cap(ServerWorld w,BlockPos ground){
        var s=w.getBlockState(ground);
        if(s.isOf(Blocks.GRASS_BLOCK)||s.isOf(Blocks.PODZOL)||s.isOf(Blocks.MYCELIUM))return s.getBlock().getDefaultState();
        if(s.isIn(BlockTags.NYLIUM))return s.getBlock().getDefaultState();
        return material(w,ground);
    }
    private static BlockState earth(BlockState s){
        if(s.isAir()||s.hasBlockEntity()||!s.getFluidState().isEmpty())return null;
        if(s.isOf(Blocks.MUD)||s.isOf(Blocks.MUDDY_MANGROVE_ROOTS)||s.isOf(Blocks.PACKED_MUD))return Blocks.PACKED_MUD.getDefaultState();
        if(s.isOf(Blocks.MOSS_BLOCK)||s.isOf(Blocks.COARSE_DIRT)||s.isOf(Blocks.ROOTED_DIRT))return s.getBlock().getDefaultState();
        if(s.isIn(BlockTags.DIRT)||s.isOf(Blocks.FARMLAND)||s.isOf(Blocks.DIRT_PATH))return Blocks.DIRT.getDefaultState();
        if(s.isOf(Blocks.RED_SAND)||s.isOf(Blocks.RED_SANDSTONE))return Blocks.RED_SANDSTONE.getDefaultState();
        if(s.isIn(BlockTags.SAND)||s.isOf(Blocks.SANDSTONE))return Blocks.SANDSTONE.getDefaultState();
        if(s.isOf(Blocks.GRAVEL)||s.isOf(Blocks.SUSPICIOUS_GRAVEL))return Blocks.COBBLESTONE.getDefaultState();
        if(s.isIn(BlockTags.BASE_STONE_OVERWORLD)||s.isIn(BlockTags.BASE_STONE_NETHER)||s.isIn(BlockTags.TERRACOTTA))return s.getBlock().getDefaultState();
        if(s.isIn(BlockTags.NYLIUM))return Blocks.NETHERRACK.getDefaultState();
        if(s.isOf(Blocks.SOUL_SAND)||s.isOf(Blocks.SOUL_SOIL))return Blocks.SOUL_SOIL.getDefaultState();
        if(s.isOf(Blocks.MAGMA_BLOCK))return Blocks.BASALT.getDefaultState();
        if(s.isOf(Blocks.SNOW)||s.isOf(Blocks.SNOW_BLOCK)||s.isOf(Blocks.POWDER_SNOW))return Blocks.SNOW_BLOCK.getDefaultState();
        if(s.isOf(Blocks.ICE)||s.isOf(Blocks.FROSTED_ICE)||s.isOf(Blocks.PACKED_ICE))return Blocks.PACKED_ICE.getDefaultState();
        if(s.isOf(Blocks.BLUE_ICE)||s.isOf(Blocks.COBBLESTONE)||s.isOf(Blocks.MOSSY_COBBLESTONE)||s.isOf(Blocks.COBBLED_DEEPSLATE)||s.isOf(Blocks.CALCITE)||s.isOf(Blocks.DRIPSTONE_BLOCK)
            ||s.isOf(Blocks.SMOOTH_BASALT)||s.isOf(Blocks.END_STONE)||s.isOf(Blocks.CLAY))return s.getBlock().getDefaultState();
        return null;
    }
    /** O que uma rocha arremessada mostra quando o chão embaixo dela não pode ser tirado de verdade: uma cópia do próprio piso. */
    public static BlockState display(ServerWorld w,BlockPos pos){
        var s=w.getBlockState(pos);
        return !s.isAir()&&!s.hasBlockEntity()&&s.getFluidState().isEmpty()&&s.isFullCube(w,pos)?s:material(w,pos);
    }
    private static boolean untouchable(ServerWorld w,BlockPos pos,BlockState s){
        return s.hasBlockEntity()||s.getHardness(w,pos)<0||s.getHardness(w,pos)>6||!s.getFluidState().isEmpty()||s.isIn(BlockTags.PORTALS)||s.isIn(BlockTags.WITHER_IMMUNE)||s.isIn(BlockTags.DRAGON_IMMUNE)
            ||s.isIn(BlockTags.FEATURES_CANNOT_REPLACE)||s.isOf(Blocks.OBSIDIAN)||s.isOf(Blocks.CRYING_OBSIDIAN)||s.isOf(Blocks.BEDROCK)||s.isOf(Blocks.REINFORCED_DEEPSLATE);
    }

    /**
     * Lugares onde o mundo nunca é aberto: as quatro cidades e a capital, os santuários dos selos, Atlântida, a
     * cidadela de Asphodel com seus túneis e o Tártaro, o templo do trovão e todo o céu do Olimpo, as dungeons, e
     * o chão em volta de qualquer chefe vivo.
     */
    public static boolean protectedArea(ServerWorld w,BlockPos p){
        var server=w.getServer();var key=w.getRegistryKey();int x=p.getX(),y=p.getY(),z=p.getZ();
        if(key==com.aetheria.underworld.OlympusSky.KEY)return true;
        var cities=com.aetheria.city.CityWorldState.get(server.getOverworld());
        if(key==World.OVERWORLD)for(var r:cities.cities.values())if(r.contains(x,y,z))return true;
        for(var e:cities.seals.entrySet()){
            boolean end=e.getKey().equals(com.aetheria.city.SealSanctuaries.key(5));
            if(key==(end?World.END:World.OVERWORLD)&&e.getValue().contains(x,y,z))return true;
        }
        if(com.aetheria.atlantis.AtlantisSite.inside(w,x,y,z))return true;
        if(key==World.NETHER){
            var hall=com.aetheria.underworld.AsphodelCitadel.center(server);
            if(hall!=null&&Math.abs(y-hall.getY())<48){
                long dx=x-hall.getX(),dz=z-hall.getZ();int reach=com.aetheria.underworld.AsphodelCitadel.TUNNEL+8;
                if(dx*dx+dz*dz<=(long)reach*reach)return true;
                // O corredor ao sul até o Tártaro e o próprio abismo.
                int pit=com.aetheria.underworld.TartarusPit.OFFSET_Z,r=com.aetheria.underworld.TartarusPit.R+8;
                if(Math.abs(dx)<=8&&dz>=0&&dz<=pit)return true;
                long pz=dz-pit;if(dx*dx+pz*pz<=(long)r*r)return true;
            }
        }
        if(key==World.OVERWORLD){
            var temple=com.aetheria.underworld.OlympusTemple.center(server);
            if(temple!=null&&Math.abs(y-temple.getY())<40){long dx=x-temple.getX(),dz=z-temple.getZ();if(dx*dx+dz*dz<=48*48)return true;}
        }
        if(com.aetheria.dungeon.DungeonService.find(w,p).isPresent())return true;
        return !w.getEntitiesByClass(LivingEntity.class,new Box(p).expand(36,24,36),ElementalTerrainService::boss).isEmpty();
    }
    private static boolean boss(LivingEntity e){
        return e.isAlive()&&(e instanceof com.aetheria.expansion.RealmBossEntity||e instanceof com.aetheria.underworld.UnderworldBoss||e instanceof com.aetheria.lair.BeastBossEntity
            ||e instanceof net.minecraft.entity.boss.WitherEntity||e instanceof net.minecraft.entity.boss.dragon.EnderDragonEntity||e.getMaxHealth()>=300&&e instanceof net.minecraft.entity.mob.MobEntity&&!(e instanceof com.aetheria.dragon.ElementalDragonEntity dragon&&!dragon.wild()));
    }

    // ---------------------------------------------------------------- plucking
    /** O torrão que o Geomante segura: o estado do bloco, e se ele foi de fato tirado do chão. */
    public record Plucked(BlockState state,boolean removed){}
    /**
     * Arranca do chão o bloco em {@code pos} se isso for permitido ali; caso contrário deixa o mundo em paz e
     * devolve uma cópia do piso para arremessar. Um buraco de verdade se fecha de novo depois de {@link #PLUCK_TICKS} (gamerule
     * {@code aetheriaElementalTerrainRestore}; com ela desligada o buraco fica e nada é registrado).
     */
    public static Plucked pluck(ServerPlayerEntity p,BlockPos pos){
        var w=p.getServerWorld();var state=w.getBlockState(pos);
        if(!enabled(w)||!earthen(state)||untouchable(w,pos,state)||!state.isFullCube(w,pos)||tracked(w,pos)||!w.getWorldBorder().contains(pos)
            ||!p.canModifyBlocks()||!p.canModifyAt(w,pos)||protectedArea(w,pos))return new Plucked(display(w,pos),false);
        boolean restore=w.getGameRules().getBoolean(RESTORE);long now=w.getTime();
        // Uma flor ou camada de neve sobre o torrão vai junto com ele e volta junto, em vez de saltar como item.
        var above=pos.up();var top=w.getBlockState(above);
        if(!top.isAir()&&top.isReplaceable()&&top.getFluidState().isEmpty()&&!top.hasBlockEntity()&&!tracked(w,above)){
            w.setBlockState(above,Blocks.AIR.getDefaultState(),FLAGS);
            if(restore)put(new Temp(w.getRegistryKey(),above.toImmutable(),top,Blocks.AIR.getDefaultState(),p.getUuid(),0,Kind.HOLE,now,now+PLUCK_TICKS+2,0),w);
        }
        w.setBlockState(pos,Blocks.AIR.getDefaultState(),FLAGS);
        if(restore)put(new Temp(w.getRegistryKey(),pos.toImmutable(),state,Blocks.AIR.getDefaultState(),p.getUuid(),0,Kind.HOLE,now,now+PLUCK_TICKS,0),w);
        w.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK,state),pos.getX()+.5,pos.getY()+1,pos.getZ()+.5,14,.3,.2,.3,.08);
        return new Plucked(state,true);
    }

    // ---------------------------------------------------------------- erguer
    /** Se um bloco conjurado pode ficar aqui: ar vazio ou uma planta, nunca um fluido, um block entity ou outro bloco conjurado. */
    public static boolean canRaise(ServerWorld w,BlockPos pos){
        if(!w.isInBuildLimit(pos)||!w.isChunkLoaded(pos)||!w.getWorldBorder().contains(pos)||tracked(w,pos))return false;
        var s=w.getBlockState(pos);
        return s.isAir()||s.isReplaceable()&&s.getFluidState().isEmpty()&&!s.hasBlockEntity();
    }
    /**
     * Põe na fila um bloco conjurado para aparecer depois de {@code delay} ticks (as fileiras de um muro sobem uma após a outra) e ficar de pé
     * por {@code life} ticks com {@code hp} pontos de vida. Retorna false quando a regra está desligada ou a célula está ocupada; um ser
     * vivo parado na célula é empurrado para fora e o bloco espera por ele.
     */
    public static boolean raise(ServerPlayerEntity owner,BlockPos pos,BlockState state,int delay,int life,float hp,int group,Kind kind){
        var w=owner.getServerWorld();
        if(!enabled(w)||kind==Kind.HOLE||state.isAir()||state.hasBlockEntity()||!canRaise(w,pos))return false;
        for(var q:PENDING)if(q.world()==w.getRegistryKey()&&q.pos().equals(pos))return false;
        PENDING.add(new Pending(w.getRegistryKey(),pos.toImmutable(),state,owner.getUuid(),w.getTime()+Math.max(0,delay),Math.clamp(life,20,1200),Math.max(1,hp),group,kind,0));
        return true;
    }
    private static void place(ServerWorld w,Pending q){
        if(!enabled(w)||!canRaise(w,q.pos()))return;
        var box=new Box(q.pos());
        var inside=w.getOtherEntities(null,box,e->e instanceof LivingEntity l&&l.isAlive()&&!e.isSpectator());
        if(!inside.isEmpty()&&q.tries()<8){
            // Nunca emparedar ninguém: empurra para fora da célula e tenta de novo alguns ticks depois.
            for(var e:inside){double dx=e.getX()-(q.pos().getX()+.5),dz=e.getZ()-(q.pos().getZ()+.5),l=Math.hypot(dx,dz);if(l<1e-3){dx=1;dz=0;l=1;}
                e.addVelocity(dx/l*.3,q.kind()==Kind.PILLAR?.42:.18,dz/l*.3);e.velocityModified=true;}
            PENDING.add(new Pending(q.world(),q.pos(),q.state(),q.owner(),w.getTime()+2,q.life(),q.hp(),q.group(),q.kind(),q.tries()+1));return;
        }
        if(!inside.isEmpty())return;
        makeRoom(w,q.owner(),q.group());
        var original=w.getBlockState(q.pos());long now=w.getTime();
        var temp=new Temp(q.world(),q.pos(),original,q.state(),q.owner(),q.group(),q.kind(),now,now+q.life(),q.hp());
        var under=w.getBlockState(q.pos().down());
        if(decayed(under)!=null&&!tracked(w,q.pos().down())&&q.state().isOpaqueFullCube(w,q.pos()))temp.ground=under;
        w.setBlockState(q.pos(),q.state(),FLAGS);
        put(temp,w);
        w.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK,q.state()),q.pos().getX()+.5,q.pos().getY()+.2,q.pos().getZ()+.5,5,.35,.15,.35,.06);
        if(now!=placeTick){placeTick=now;placeSounds=0;}
        if(placeSounds++<2)w.playSound(null,q.pos(),q.state().getSoundGroup().getPlaceSound(),SoundCategory.BLOCKS,.9F,.6F+w.random.nextFloat()*.2F);
    }
    private static long placeTick=-1;private static int placeSounds;
    /** Acima do limite por jogador, o grupo mais antigo do dono (nunca o que está sendo construído) desmorona primeiro. */
    private static void makeRoom(ServerWorld w,UUID owner,int building){
        if(owned(owner)<PER_PLAYER)return;
        Temp oldest=null;
        for(var m:ACTIVE.values())for(var t:m.values())if(t.raised()&&t.owner.equals(owner)&&t.group!=building&&(oldest==null||t.created<oldest.created))oldest=t;
        if(oldest==null)return;
        var server=w.getServer();var world=server.getWorld(oldest.world);if(world==null)return;
        if(oldest.group==0)remove(world,oldest,true);else collapse(world,oldest.group);
    }

    // ---------------------------------------------------------------- dano, desmoronamento, restauração
    /** Golpeia um bloco conjurado; true quando isso o quebrou. Mobs pesados e a própria rocha do Geomante usam isto. */
    public static boolean damage(ServerWorld w,BlockPos pos,float amount){
        var t=get(w,pos);if(t==null||!t.raised())return false;
        t.hp-=amount;
        if(t.hp>0){w.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK,t.placed),pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5,6,.3,.3,.3,.05);return false;}
        remove(w,t,true);return true;
    }
    /** Derruba de uma vez um muro, pilar ou prisão inteiros; retorna onde seus blocos estavam. */
    public static List<BlockPos> collapse(ServerWorld w,int group){
        var out=new ArrayList<BlockPos>();for(var t:group(w,group)){out.add(t.pos);remove(w,t,true);}
        PENDING.removeIf(q->q.group()==group&&group!=0);return out;
    }
    /** Tudo o que um jogador ainda tem de pé ou na fila (reset de classe, ao sair da classe). */
    public static void collapseOwner(MinecraftServer server,UUID owner){
        PENDING.removeIf(q->q.owner().equals(owner));
        for(var e:List.copyOf(ACTIVE.entrySet())){var w=server.getWorld(e.getKey());if(w==null)continue;
            for(var t:List.copyOf(e.getValue().values()))if(t.raised()&&t.owner.equals(owner))remove(w,t,true);}
    }
    private static void put(Temp t,ServerWorld w){
        if(ACTIVE.computeIfAbsent(t.world,k->new Long2ObjectOpenHashMap<>()).put(t.pos.asLong(),t)==null)total++;
        Store.get(w.getServer()).markDirty();
    }
    private static void forget(Temp t,MinecraftServer server){
        var m=ACTIVE.get(t.world);if(m!=null&&m.remove(t.pos.asLong())!=null)total--;
        Store.get(server).markDirty();
    }
    /** No que um bloco de superfície viva se transforma quando um bloco sólido fica em cima dele; nulo para o que não morre. */
    private static Block decayed(BlockState surface){
        if(surface.getBlock() instanceof net.minecraft.block.SpreadableBlock)return Blocks.DIRT;
        if(surface.getBlock() instanceof net.minecraft.block.NyliumBlock)return Blocks.NETHERRACK;
        return null;
    }
    /**
     * O que está ali ainda é o que este serviço colocou: o próprio bloco, a água em que o gelo conjurado derrete, ou
     * a terra nua em que uma camada de grama conjurada murcha quando uma segunda conjuração é empilhada em cima dela.
     */
    private static boolean ours(BlockState placed,BlockState now){
        if(now.isOf(placed.getBlock())||placed.isOf(Blocks.ICE)&&now.isOf(Blocks.WATER))return true;
        var withered=decayed(placed);return withered!=null&&now.isOf(withered);
    }
    private static boolean stillOurs(Temp t,BlockState now){return ours(t.placed,now);}
    /** A superfície sobre a qual um bloco conjurado estava morreu embaixo dele: grama, micélio ou nylium volta a ser como era. */
    private static void revive(ServerWorld w,BlockPos pos,BlockState ground){
        if(ground==null)return;var below=pos.down();var withered=decayed(ground);
        if(withered!=null&&w.isChunkLoaded(below)&&w.getBlockState(below).isOf(withered)&&!tracked(w,below))w.setBlockState(below,ground,FLAGS);
    }
    /**
     * Enquanto um buraco ficou aberto, o jogo pode ter deixado a grama (ou o micélio, ou o nylium) se espalhar pela terra no fundo dele.
     * Sob o bloco sólido que acabou de voltar ela morreria de novo sozinha em um minuto; isso é feito na hora,
     * para que o chão fique exatamente como era no momento em que o buraco se fecha.
     */
    private static void settle(ServerWorld w,BlockPos pos,BlockState restored){
        if(!restored.isOpaqueFullCube(w,pos))return;
        var below=pos.down();if(!w.isChunkLoaded(below)||tracked(w,below))return;
        var withered=decayed(w.getBlockState(below));
        if(withered!=null)w.setBlockState(below,withered.getDefaultState(),FLAGS);
    }
    /** Devolve o original se o mundo ainda mostra o que este serviço colocou ali; o bloco de outra pessoa é deixado em paz. */
    private static void remove(ServerWorld w,Temp t,boolean effects){
        forget(t,w.getServer());
        if(!w.isChunkLoaded(t.pos))return;
        var now=w.getBlockState(t.pos);
        if(t.raised()){
            if(!stillOurs(t,now))return;
            revive(w,t.pos,t.ground);
            w.setBlockState(t.pos,t.original.canPlaceAt(w,t.pos)?t.original:Blocks.AIR.getDefaultState(),FLAGS);
            if(effects)crumble(w,t.pos,t.placed);
        }else{
            if(!now.isAir()&&!now.isReplaceable())return;
            if(!t.original.canPlaceAt(w,t.pos)&&!t.original.isFullCube(w,t.pos))return;
            w.setBlockState(t.pos,t.original,FLAGS);
            settle(w,t.pos,t.original);
            if(effects)w.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK,t.original),t.pos.getX()+.5,t.pos.getY()+1,t.pos.getZ()+.5,6,.3,.1,.3,.03);
        }
    }
    private static void crumble(ServerWorld w,BlockPos pos,BlockState state){
        w.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK,state),pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5,10,.3,.3,.3,.08);
        long now=w.getTime();if(now!=crumbleTick){crumbleTick=now;crumbleSounds=0;}
        if(crumbleSounds++<2)w.playSound(null,pos,state.getSoundGroup().getBreakSound(),SoundCategory.BLOCKS,.9F,.7F+w.random.nextFloat()*.2F);
    }
    private static void tick(MinecraftServer server){
        if(!PENDING.isEmpty()){
            var due=new ArrayList<Pending>();
            for(var it=PENDING.iterator();it.hasNext();){var q=it.next();var w=server.getWorld(q.world());if(w==null){it.remove();continue;}if(w.getTime()>=q.due()){due.add(q);it.remove();}}
            for(var q:due){var w=server.getWorld(q.world());if(w!=null)place(w,q);}
        }
        if(total==0)return;
        for(var e:ACTIVE.entrySet()){
            var w=server.getWorld(e.getKey());if(w==null||e.getValue().isEmpty())continue;long now=w.getTime();List<Temp> done=null;
            for(var t:e.getValue().values())if(now>=t.expires){if(done==null)done=new ArrayList<>();done.add(t);}
            if(done==null)continue;
            for(var t:done){
                // Um buraco não se fecha com alguém dentro dele: espera, e então ergue a pessoa para cima do chão restaurado.
                if(!t.raised()&&w.isChunkLoaded(t.pos)){
                    var inside=w.getOtherEntities(null,new Box(t.pos),x->x instanceof LivingEntity l&&l.isAlive()&&!x.isSpectator());
                    if(!inside.isEmpty()){
                        if(t.retries++<5){t.expires=now+20;continue;}
                        for(Entity x:inside)x.requestTeleport(x.getX(),t.pos.getY()+1.02,x.getZ());
                    }
                }
                remove(w,t,true);
            }
        }
    }
    /** Chamado com o chunk ainda na memória, antes de ser gravado: os blocos conjurados dele são desfeitos diretamente nele. */
    private static void unload(ServerWorld w,WorldChunk chunk){
        var m=ACTIVE.get(w.getRegistryKey());if(m==null||m.isEmpty())return;
        ChunkPos cp=chunk.getPos();List<Temp> here=null;
        for(var t:m.values())if(t.pos.getX()>>4==cp.x&&t.pos.getZ()>>4==cp.z){if(here==null)here=new ArrayList<>();here.add(t);}
        if(here==null)return;
        for(var t:here){
            forget(t,w.getServer());var now=chunk.getBlockState(t.pos);
            if(t.raised()?stillOurs(t,now):now.isAir()||now.isReplaceable()){
                chunk.setBlockState(t.pos,t.original,false);
                var withered=t.ground==null?null:decayed(t.ground);
                if(withered!=null&&chunk.getBlockState(t.pos.down()).isOf(withered)&&m.get(t.pos.down().asLong())==null)chunk.setBlockState(t.pos.down(),t.ground,false);
            }
        }
        chunk.setNeedsSaving(true);
    }
    private static void restoreAll(MinecraftServer server){
        PENDING.clear();
        for(var e:List.copyOf(ACTIVE.entrySet())){var w=server.getWorld(e.getKey());if(w==null)continue;for(var t:List.copyOf(e.getValue().values()))remove(w,t,false);}
        ACTIVE.clear();total=0;Store.get(server).markDirty();
    }
    /** Depois de um crash: o que a lista salva ainda citar é desfeito assim que o chunk dele voltar. */
    private static void recover(ServerWorld w,WorldChunk chunk){
        var store=Store.get(w.getServer());if(store.leftovers.isEmpty())return;
        ChunkPos cp=chunk.getPos();boolean changed=false;
        for(var it=store.leftovers.iterator();it.hasNext();){
            var l=it.next();if(!l.world().equals(w.getRegistryKey().getValue())||l.pos().getX()>>4!=cp.x||l.pos().getZ()>>4!=cp.z)continue;
            it.remove();changed=true;var now=chunk.getBlockState(l.pos());
            if(l.raised()?ours(l.placed(),now):now.isAir()||now.isReplaceable()){
                chunk.setBlockState(l.pos(),l.original(),false);
                var withered=l.ground()==null?null:decayed(l.ground());
                if(withered!=null&&chunk.getBlockState(l.pos().down()).isOf(withered))chunk.setBlockState(l.pos().down(),l.ground(),false);
            }
        }
        if(changed){chunk.setNeedsSaving(true);store.markDirty();}
    }

    // ---------------------------------------------------------------- persistência do que está pendente de restauração
    private record Leftover(Identifier world,BlockPos pos,BlockState original,BlockState placed,boolean raised,BlockState ground){}
    private static final class Store extends PersistentState {
        private static final Type<Store> TYPE=new Type<>(Store::new,Store::read,null);
        final List<Leftover> leftovers=new ArrayList<>();
        static Store get(MinecraftServer s){return s.getOverworld().getPersistentStateManager().getOrCreate(TYPE,"aetheria_elemental_terrain");}
        @Override public NbtCompound writeNbt(NbtCompound n,RegistryWrapper.WrapperLookup lookup){
            var list=new NbtList();
            for(var m:ACTIVE.values())for(var t:m.values())list.add(entry(t.world.getValue(),t.pos,t.original,t.placed,t.raised(),t.ground));
            for(var l:leftovers)list.add(entry(l.world(),l.pos(),l.original(),l.placed(),l.raised(),l.ground()));
            n.put("blocks",list);return n;
        }
        private static NbtCompound entry(Identifier world,BlockPos pos,BlockState original,BlockState placed,boolean raised,BlockState ground){
            var c=new NbtCompound();c.putString("world",world.toString());c.putLong("pos",pos.asLong());c.put("original",NbtHelper.fromBlockState(original));c.put("placed",NbtHelper.fromBlockState(placed));c.putBoolean("raised",raised);
            if(ground!=null)c.put("ground",NbtHelper.fromBlockState(ground));return c;
        }
        private static Store read(NbtCompound n,RegistryWrapper.WrapperLookup lookup){
            var s=new Store();var blocks=lookup.getWrapperOrThrow(RegistryKeys.BLOCK);
            for(var e:n.getList("blocks",NbtElement.COMPOUND_TYPE)){
                var c=(NbtCompound)e;var world=Identifier.tryParse(c.getString("world"));if(world==null)continue;
                s.leftovers.add(new Leftover(world,BlockPos.fromLong(c.getLong("pos")),NbtHelper.toBlockState(blocks,c.getCompound("original")),NbtHelper.toBlockState(blocks,c.getCompound("placed")),c.getBoolean("raised"),c.contains("ground",NbtElement.COMPOUND_TYPE)?NbtHelper.toBlockState(blocks,c.getCompound("ground")):null));
            }
            return s;
        }
    }

    public static void init(){
        ServerTickEvents.END_SERVER_TICK.register(ElementalTerrainService::tick);
        ServerChunkEvents.CHUNK_UNLOAD.register(ElementalTerrainService::unload);
        ServerChunkEvents.CHUNK_LOAD.register(ElementalTerrainService::recover);
        ServerLifecycleEvents.SERVER_STARTED.register(server->{ACTIVE.clear();PENDING.clear();total=0;int n=Store.get(server).leftovers.size();if(n>0)com.aetheria.Aetheria.LOGGER.info("[Aetheria] {} bloco(s) elementais de uma sessão interrompida serão restaurados ao carregar seus chunks.",n);});
        ServerLifecycleEvents.SERVER_STOPPING.register(ElementalTerrainService::restoreAll);
        // Minerar um bloco conjurado nunca o rende: ele desmorona, e o que estava ali antes volta.
        PlayerBlockBreakEvents.BEFORE.register((world,player,pos,state,blockEntity)->{
            if(!(world instanceof ServerWorld w))return true;var t=get(w,pos);if(t==null||!t.raised())return true;
            remove(w,t,true);return false;
        });
    }
    private ElementalTerrainService(){}
}

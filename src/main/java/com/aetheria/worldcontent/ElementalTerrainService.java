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
 * Every block an elemental ability changes in the world goes through here, and every one of them is put back.
 *
 * <p>Two kinds of change exist. A <b>raised</b> block (an earth wall, a pillar, a rock or ice prison) is only ever placed
 * into air or a replaceable plant, has hit points so heavy mobs can break it, and vanishes on its own. A <b>plucked</b>
 * block (the lump of ground a Geomancer tears out to throw) leaves a hole that closes again after a few seconds.
 * Nothing here can remove a block with a block entity, bedrock, obsidian, a portal, anything unbreakable or a fluid, and
 * inside a city, a sanctuary, Atlantis, the citadel, Tartarus, Olympus, a dungeon or a boss fight nothing is removed at
 * all: the rock that flies is a copy of the floor and walls stand only in empty air.</p>
 *
 * <p>Restoration happens when the block expires, when its chunk unloads, when the server stops, when the owner runs past
 * the per-player limit and, for whatever a crash left behind, when the chunk next loads (the pending list is saved with
 * the world). Conjured blocks never drop items, however they are destroyed (see {@code ConjuredBlockDropsMixin}).</p>
 */
public final class ElementalTerrainService {
    public static final GameRules.Key<GameRules.BooleanRule> ENABLED=GameRuleRegistry.register("aetheriaElementalTerrain",GameRules.Category.PLAYER,GameRuleFactory.createBooleanRule(true));
    public static final GameRules.Key<GameRules.BooleanRule> RESTORE=GameRuleRegistry.register("aetheriaElementalTerrainRestore",GameRules.Category.PLAYER,GameRuleFactory.createBooleanRule(true));
    public enum Kind { WALL, PILLAR, PRISON, ICE, HOLE }
    /** One changed block. {@code original} is what goes back; {@code placed} is what stands there meanwhile (air for a hole). */
    public static final class Temp {
        public final RegistryKey<World> world;public final BlockPos pos;public final BlockState original,placed;public final UUID owner;
        public final int group;public final Kind kind;public final long created;long expires;float hp;int retries;
        /** The living surface (grass, mycelium, nylium) this block was raised onto, if any: a solid block on top of it
         *  kills it within seconds, so it is put back when the block goes. Null when nothing under it can die. */
        BlockState ground;
        Temp(RegistryKey<World> world,BlockPos pos,BlockState original,BlockState placed,UUID owner,int group,Kind kind,long created,long expires,float hp){
            this.world=world;this.pos=pos;this.original=original;this.placed=placed;this.owner=owner;this.group=group;this.kind=kind;this.created=created;this.expires=expires;this.hp=hp;
        }
        public float hp(){return hp;}
        public boolean raised(){return kind!=Kind.HOLE;}
    }
    private record Pending(RegistryKey<World> world,BlockPos pos,BlockState state,UUID owner,long due,int life,float hp,int group,Kind kind,int tries){}
    /** Raised blocks a single player may have standing at once; the oldest group crumbles to make room. */
    public static final int PER_PLAYER=120;
    /** Ticks before a plucked block grows back. */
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
    /** A conjured block stands here (a wall, a pillar, a prison bar): the question creature AI asks about what blocks it. */
    public static boolean isTemp(World w,BlockPos pos){var t=get(w,pos);return t!=null&&t.raised();}
    /** Any recorded change at all, raised or plucked. */
    public static boolean tracked(World w,BlockPos pos){return get(w,pos)!=null;}
    /** The block standing here is one this service conjured (and not something a player later put in its place). */
    public static boolean conjured(World w,BlockPos pos,Block block){var t=get(w,pos);return t!=null&&t.raised()&&t.placed.isOf(block);}
    public static List<Temp> group(ServerWorld w,int group){
        var m=ACTIVE.get(w.getRegistryKey());if(m==null||group==0)return List.of();
        var out=new ArrayList<Temp>();for(var t:m.values())if(t.group==group&&t.raised())out.add(t);return out;
    }
    public static int owned(UUID owner){int n=0;for(var m:ACTIVE.values())for(var t:m.values())if(t.raised()&&t.owner.equals(owner))n++;return n;}

    /** Ground that is plain earth or stone: the only thing that is really torn out of the world. */
    public static boolean earthen(BlockState s){return earth(s)!=null;}
    /** What a wall or pillar standing on this ground is built of: the ground's own stuff, made stable and worthless (no
     *  falling sand, no melting ice, never an ore), or the dimension's bedrock stone when the floor is man-made. */
    public static BlockState material(ServerWorld w,BlockPos ground){
        var s=w.getBlockState(ground);var m=earth(s);if(m!=null)return m;
        String id=net.minecraft.registry.Registries.BLOCK.getId(s.getBlock()).getPath();
        if(id.contains("deepslate"))return Blocks.DEEPSLATE.getDefaultState();
        if(w.getRegistryKey()==World.NETHER)return id.contains("blackstone")||id.contains("basalt")?Blocks.BLACKSTONE.getDefaultState():Blocks.NETHERRACK.getDefaultState();
        if(w.getRegistryKey()==World.END)return Blocks.END_STONE.getDefaultState();
        return ground.getY()<0?Blocks.DEEPSLATE.getDefaultState():Blocks.STONE.getDefaultState();
    }
    /** The top row keeps the surface the wall rose out of (grass stays grass) so it reads as lifted ground. */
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
    /** What a thrown rock shows when the ground under it cannot really be taken: a copy of the floor itself. */
    public static BlockState display(ServerWorld w,BlockPos pos){
        var s=w.getBlockState(pos);
        return !s.isAir()&&!s.hasBlockEntity()&&s.getFluidState().isEmpty()&&s.isFullCube(w,pos)?s:material(w,pos);
    }
    private static boolean untouchable(ServerWorld w,BlockPos pos,BlockState s){
        return s.hasBlockEntity()||s.getHardness(w,pos)<0||s.getHardness(w,pos)>6||!s.getFluidState().isEmpty()||s.isIn(BlockTags.PORTALS)||s.isIn(BlockTags.WITHER_IMMUNE)||s.isIn(BlockTags.DRAGON_IMMUNE)
            ||s.isIn(BlockTags.FEATURES_CANNOT_REPLACE)||s.isOf(Blocks.OBSIDIAN)||s.isOf(Blocks.CRYING_OBSIDIAN)||s.isOf(Blocks.BEDROCK)||s.isOf(Blocks.REINFORCED_DEEPSLATE);
    }

    /**
     * Places where the world is never opened up: the four cities and the capital, the seal sanctuaries, Atlantis, the
     * citadel of Asphodel with its tunnels and Tartarus, the temple of thunder and the whole sky of Olympus, dungeons, and
     * the ground around any living boss.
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
                // The corridor south to Tartarus and the pit itself.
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
    /** The lump the Geomancer holds: the block's state, and whether it was really taken out of the ground. */
    public record Plucked(BlockState state,boolean removed){}
    /**
     * Tears the block at {@code pos} out of the ground if that is allowed there; otherwise leaves the world alone and
     * returns a copy of the floor to throw. A real hole closes again after {@link #PLUCK_TICKS} (gamerule
     * {@code aetheriaElementalTerrainRestore}; with it off the hole stays and nothing is recorded).
     */
    public static Plucked pluck(ServerPlayerEntity p,BlockPos pos){
        var w=p.getServerWorld();var state=w.getBlockState(pos);
        if(!enabled(w)||!earthen(state)||untouchable(w,pos,state)||!state.isFullCube(w,pos)||tracked(w,pos)||!w.getWorldBorder().contains(pos)
            ||!p.canModifyBlocks()||!p.canModifyAt(w,pos)||protectedArea(w,pos))return new Plucked(display(w,pos),false);
        boolean restore=w.getGameRules().getBoolean(RESTORE);long now=w.getTime();
        // A flower or snow layer sitting on the lump goes with it and comes back with it, instead of popping off as an item.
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

    // ---------------------------------------------------------------- raising
    /** Whether a conjured block may stand here: empty air or a plant, never a fluid, a block entity or another conjured block. */
    public static boolean canRaise(ServerWorld w,BlockPos pos){
        if(!w.isInBuildLimit(pos)||!w.isChunkLoaded(pos)||!w.getWorldBorder().contains(pos)||tracked(w,pos))return false;
        var s=w.getBlockState(pos);
        return s.isAir()||s.isReplaceable()&&s.getFluidState().isEmpty()&&!s.hasBlockEntity();
    }
    /**
     * Queues one conjured block to appear after {@code delay} ticks (rows of a wall rise one after another) and to stand
     * for {@code life} ticks with {@code hp} hit points. Returns false when the rule is off or the cell is taken; a living
     * thing standing in the cell is nudged out and the block waits for it.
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
            // Never entomb anyone: shove them off the cell and try again a couple of ticks later.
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
    /** Over the per-player limit the owner's oldest group (never the one being built) crumbles first. */
    private static void makeRoom(ServerWorld w,UUID owner,int building){
        if(owned(owner)<PER_PLAYER)return;
        Temp oldest=null;
        for(var m:ACTIVE.values())for(var t:m.values())if(t.raised()&&t.owner.equals(owner)&&t.group!=building&&(oldest==null||t.created<oldest.created))oldest=t;
        if(oldest==null)return;
        var server=w.getServer();var world=server.getWorld(oldest.world);if(world==null)return;
        if(oldest.group==0)remove(world,oldest,true);else collapse(world,oldest.group);
    }

    // ---------------------------------------------------------------- damage, collapse, restoration
    /** Hits a conjured block; true when that broke it. Heavy mobs and the Geomancer's own rock use this. */
    public static boolean damage(ServerWorld w,BlockPos pos,float amount){
        var t=get(w,pos);if(t==null||!t.raised())return false;
        t.hp-=amount;
        if(t.hp>0){w.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK,t.placed),pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5,6,.3,.3,.3,.05);return false;}
        remove(w,t,true);return true;
    }
    /** Brings a whole wall, pillar or prison down at once; returns where its blocks stood. */
    public static List<BlockPos> collapse(ServerWorld w,int group){
        var out=new ArrayList<BlockPos>();for(var t:group(w,group)){out.add(t.pos);remove(w,t,true);}
        PENDING.removeIf(q->q.group()==group&&group!=0);return out;
    }
    /** Everything a player still has standing or queued (class reset, leaving the class). */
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
    /** What a living surface block turns into once a solid block sits on it; null for anything that does not die. */
    private static Block decayed(BlockState surface){
        if(surface.getBlock() instanceof net.minecraft.block.SpreadableBlock)return Blocks.DIRT;
        if(surface.getBlock() instanceof net.minecraft.block.NyliumBlock)return Blocks.NETHERRACK;
        return null;
    }
    /**
     * What stands there is still what this service put there: the block itself, the water conjured ice melts into, or
     * the bare dirt a conjured grass cap withers to when a second conjuration is stacked on top of it.
     */
    private static boolean ours(BlockState placed,BlockState now){
        if(now.isOf(placed.getBlock())||placed.isOf(Blocks.ICE)&&now.isOf(Blocks.WATER))return true;
        var withered=decayed(placed);return withered!=null&&now.isOf(withered);
    }
    private static boolean stillOurs(Temp t,BlockState now){return ours(t.placed,now);}
    /** The surface a conjured block stood on died under it: grass, mycelium or nylium goes back as it was. */
    private static void revive(ServerWorld w,BlockPos pos,BlockState ground){
        if(ground==null)return;var below=pos.down();var withered=decayed(ground);
        if(withered!=null&&w.isChunkLoaded(below)&&w.getBlockState(below).isOf(withered)&&!tracked(w,below))w.setBlockState(below,ground,FLAGS);
    }
    /**
     * While a hole stood open the game may have let grass (or mycelium, or nylium) creep onto the earth at its bottom.
     * Under the solid block that has just gone back it would die again on its own within a minute; it is done at once,
     * so the ground is exactly as it was the moment the hole closes.
     */
    private static void settle(ServerWorld w,BlockPos pos,BlockState restored){
        if(!restored.isOpaqueFullCube(w,pos))return;
        var below=pos.down();if(!w.isChunkLoaded(below)||tracked(w,below))return;
        var withered=decayed(w.getBlockState(below));
        if(withered!=null)w.setBlockState(below,withered.getDefaultState(),FLAGS);
    }
    /** Puts the original back if the world still shows what this service put there; someone else's block is left alone. */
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
                // A hole does not close on someone standing in it: wait, then lift them onto the restored ground.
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
    /** Called with the chunk still in memory, before it is written: its conjured blocks are undone directly in it. */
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
    /** After a crash: whatever the saved list still names is undone as soon as its chunk is back. */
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

    // ---------------------------------------------------------------- persistence of what is pending restoration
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
        // Mining a conjured block never yields it: it crumbles, and what stood there before comes back.
        PlayerBlockBreakEvents.BEFORE.register((world,player,pos,state,blockEntity)->{
            if(!(world instanceof ServerWorld w))return true;var t=get(w,pos);if(t==null||!t.raised())return true;
            remove(w,t,true);return false;
        });
    }
    private ElementalTerrainService(){}
}

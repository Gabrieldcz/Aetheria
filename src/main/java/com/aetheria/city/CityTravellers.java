package com.aetheria.city;

import static net.minecraft.server.command.CommandManager.literal;

import com.aetheria.Aetheria;
import com.aetheria.entity.CitizenEntity;
import com.aetheria.entity.ModEntities;
import com.aetheria.util.RoadRules;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.passive.LlamaEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;

/**
 * F12: people on the roads between the cities (CityRoads). By day, near a player within reach of a road, now and then
 * someone comes along it from a little way off, walking towards the player and on past: a lone traveller, two walking
 * together, or a caravan - a merchant leading two pack llamas. They are townsfolk of the city they set out from
 * (CitizenEntity: their looks, voices, greetings and small talk), follow the road a dozen blocks at a time, and are gone
 * at its end or once nobody is near; none is ever saved with the world.
 */
public final class CityTravellers {
    public static final String TAG="aetheria_traveller";
    /** How close a player must be to a road, how far along it the newcomers start, and when they are let go. */
    static final int REACH=48,AHEAD=48,GONE=128;
    private static final List<List<UUID>> GROUPS=new ArrayList<>();
    private static final Set<UUID> LIVE=new HashSet<>();
    private static final List<Entity> STRAYS=new ArrayList<>();

    /** Where one traveller is on the road and which way they go. */
    public static final class Trip {
        final List<RoadRules.P> bends;final double[] lengths;final int dir;double along;
        /** Set for those sitting out the night at a wayside camp: they keep to its fire instead of walking on. */
        final BlockPos camp;
        Trip(List<RoadRules.P> bends,double along,int dir){this.bends=bends;this.lengths=RoadRules.lengths(bends);this.along=along;this.dir=dir;camp=null;}
        Trip(BlockPos spot){bends=null;lengths=null;dir=0;camp=spot;}
        public boolean camping(){return camp!=null;}
        /** The next spot to walk to, a dozen blocks on; null at the road's end. */
        public BlockPos next(ServerWorld w,Vec3d at){
            if(camp!=null)return at.squaredDistanceTo(Vec3d.ofBottomCenter(camp))>4?camp:null;
            double here=RoadRules.nearest(bends,lengths,at.x,at.z)[0];
            along=dir>0?Math.max(along,here):Math.min(along,here);
            double to=along+dir*12,total=lengths[lengths.length-1];
            if(to<=0||to>=total)return null;
            var p=RoadRules.at(bends,lengths,to);int x=(int)Math.floor(p[0]),z=(int)Math.floor(p[1]);
            if(w.getChunkManager().getWorldChunk(x>>4,z>>4)==null)return null;
            return new BlockPos(x,w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,x,z),z);
        }
    }

    public static void init(){
        ServerLifecycleEvents.SERVER_STOPPED.register(s->{GROUPS.clear();LIVE.clear();STRAYS.clear();});
        // A llama of a caravan that was saved with its chunk (only citizens refuse to be saved) goes when it comes back.
        ServerEntityEvents.ENTITY_LOAD.register((e,w)->{if(e.getCommandTags().contains(TAG)&&!LIVE.contains(e.getUuid()))STRAYS.add(e);});
        ServerTickEvents.END_SERVER_TICK.register(CityTravellers::tick);
        CommandRegistrationCallback.EVENT.register((d,r,env)->d.register(literal("city").requires(s->s.hasPermissionLevel(2))
            .then(literal("traveller").executes(c->spawnNear(c.getSource().getPlayerOrThrow(),true,24,null)?1:0)
                .then(literal("caravan").executes(c->spawnNear(c.getSource().getPlayerOrThrow(),true,24,"caravan")?1:0))
                .then(literal("desert").executes(c->desertCaravan(c.getSource().getPlayerOrThrow(),true)?1:0)))));
    }

    private static void tick(MinecraftServer s){
        if(!STRAYS.isEmpty()){STRAYS.forEach(Entity::discard);STRAYS.clear();}
        if(s.getTicks()%100!=17)return;
        var w=s.getOverworld();
        tidy(w);
        boolean roads=!CityRoads.routes().isEmpty();
        if(!day(w)){if(roads)for(var p:w.getPlayers())campers(w,p);return;}
        for(var p:w.getPlayers()){
            if(p.isSpectator()||!noneNear(w,p))continue;
            if(roads&&w.random.nextInt(8)==0&&spawnNear(p,false,AHEAD,null))continue;
            // F14: out in the dunes, with no road, a caravan of camels now and then crosses the sand past the player.
            if(w.random.nextInt(12)==0&&w.getBiome(p.getBlockPos()).isIn(DUNES))desertCaravan(p,false);
        }
    }
    static final net.minecraft.registry.tag.TagKey<net.minecraft.world.biome.Biome> DUNES=net.minecraft.registry.tag.TagKey.of(net.minecraft.registry.RegistryKeys.BIOME,net.minecraft.util.Identifier.of("aetheria","land/dune_land"));

    /**
     * F14: a merchant leading two camels in a straight line over the sand, passing six blocks from the player: from
     * 40 blocks off on one side to 40 beyond. Called up (QA), they come from where the player looks.
     */
    static boolean desertCaravan(ServerPlayerEntity p,boolean forced){
        var w=p.getServerWorld();var r=w.random;
        double a=r.nextDouble()*Math.PI*2,dx=Math.cos(a),dz=Math.sin(a);
        if(forced){var look=p.getRotationVector();double l=Math.max(1e-3,Math.hypot(look.x,look.z));dx=-look.x/l;dz=-look.z/l;}
        double px=p.getX()-dz*6,pz=p.getZ()+dx*6;
        int back=forced?30:48;
        var bends=List.of(new RoadRules.P((int)Math.round(px-dx*back),(int)Math.round(pz-dz*back)),new RoadRules.P((int)Math.round(px+dx*40),(int)Math.round(pz+dz*40)));
        var lead=ground(w,bends,8);
        if(lead==null)return no(forced,"desert: chunk not ready");
        var under=w.getBlockState(lead.down());
        if(!under.isIn(net.minecraft.registry.tag.BlockTags.SAND)&&!under.isIn(net.minecraft.registry.tag.BlockTags.TERRACOTTA)&&!under.isOf(net.minecraft.block.Blocks.SANDSTONE))
            return no(forced,"desert: not sand at "+lead.down()+": "+under);
        var group=new ArrayList<UUID>();String from=CityRoads.nearestTown(lead);
        var c=citizen(w,bends,8,1,1,from,group);if(c==null)return no(forced,"desert: merchant not placed");
        for(int k=1;k<=2;k++){
            var at=ground(w,bends,8-2.5*k);if(at==null)break;
            var camel=EntityType.CAMEL.create(w);if(camel==null)break;
            camel.refreshPositionAndAngles(at.getX()+.5,at.getY(),at.getZ()+.5,0,0);
            camel.initialize(w,w.getLocalDifficulty(at),SpawnReason.EVENT,null);camel.setTame(true);camel.addCommandTag(TAG);
            LIVE.add(camel.getUuid());if(!w.spawnEntity(camel)){LIVE.remove(camel.getUuid());continue;}
            camel.attachLeash(c,true);group.add(camel.getUuid());
        }
        GROUPS.add(group);
        Aetheria.LOGGER.info("[Travellers] desert caravan of {} at {} {} {} camels {}",from,lead.getX(),lead.getY(),lead.getZ(),group.size()-1);
        return true;
    }
    private static boolean day(ServerWorld w){long t=Math.floorMod(w.getTimeOfDay(),24000L);return t<12000;}
    private static boolean noneNear(ServerWorld w,ServerPlayerEntity p){
        return w.getEntitiesByClass(CitizenEntity.class,p.getBoundingBox().expand(96,32,96),CitizenEntity::traveller).isEmpty();
    }

    /** By night, two travellers by the fire of each laid camp within 48 blocks of the player. */
    private static void campers(ServerWorld w,ServerPlayerEntity p){
        for(var c:CityRoads.camps(w)){
            if(c.getSquaredDistance(p.getPos())>48*48)continue;
            var fire=c.up();
            if(!w.getEntitiesByClass(CitizenEntity.class,new net.minecraft.util.math.Box(fire).expand(12),CitizenEntity::traveller).isEmpty())continue;
            var group=new ArrayList<UUID>();var r=w.random;String from=CityRoads.nearestTown(c);
            for(int[] seat:new int[][]{{-1,-1},{1,1}}){
                var spot=fire.add(seat[0],0,seat[1]);
                var e=ModEntities.CITIZEN.create(w);if(e==null)continue;
                e.setup(2+r.nextInt(4),from,null);e.travel(new Trip(spot));e.addCommandTag(TAG);
                float yaw=(float)Math.toDegrees(Math.atan2(-(fire.getX()-spot.getX()),fire.getZ()-spot.getZ()));
                e.refreshPositionAndAngles(spot.getX()+.5,spot.getY(),spot.getZ()+.5,yaw,0);e.setHeadYaw(yaw);
                LIVE.add(e.getUuid());if(!w.spawnEntity(e)){LIVE.remove(e.getUuid());continue;}
                group.add(e.getUuid());
            }
            if(group.isEmpty())continue;
            GROUPS.add(group);Aetheria.LOGGER.info("[Travellers] camp of {} at {} {} {} people {}",from,fire.getX(),fire.getY(),fire.getZ(),group.size());
        }
    }
    /** Anyone within the distance, spectators too (getClosestPlayer leaves them out, and a QA camera is one). */
    public static boolean watched(ServerWorld w,Entity e,double r){
        for(var p:w.getPlayers())if(p.squaredDistanceTo(e)<r*r)return true;
        return false;
    }
    /** Drops those far from everyone, and the llamas of a merchant who is gone. */
    private static void tidy(ServerWorld w){
        for(var it=GROUPS.iterator();it.hasNext();){
            var g=it.next();var lead=w.getEntity(g.get(0));
            boolean keep=lead!=null&&lead.isAlive()&&watched(w,lead,GONE);
            if(keep){Aetheria.LOGGER.debug("[Travellers] lead at {}",lead.getBlockPos());continue;}
            Aetheria.LOGGER.info("[Travellers] gone: {}",lead==null?"lead missing":!lead.isAlive()?"lead dead or arrived":"nobody near");
            for(var id:g){var e=w.getEntity(id);if(e!=null)e.discard();LIVE.remove(id);}
            it.remove();
        }
    }

    /** A group on the road nearest the player, {@code ahead} blocks along it, coming towards them. */
    static boolean spawnNear(ServerPlayerEntity p,boolean forced,int ahead,String only){
        var w=p.getServerWorld();var routes=CityRoads.routes();if(routes.isEmpty())return no(forced,"no roads yet");
        int best=-1;double[] near=null;
        for(int i=0;i<routes.size();i++){var b=routes.get(i);var n=RoadRules.nearest(b,RoadRules.lengths(b),p.getX(),p.getZ());if(near==null||n[1]<near[1]){near=n;best=i;}}
        if(near==null||near[1]>REACH&&!forced)return no(forced,"no road near");
        var bends=routes.get(best);var lengths=RoadRules.lengths(bends);var r=w.random;
        int side=r.nextBoolean()?1:-1;
        if(forced){ // called up (QA): on the side the player is looking towards
            var look=p.getRotationVector();var f=RoadRules.at(bends,lengths,near[0]+ahead);
            side=(f[0]-p.getX())*look.x+(f[1]-p.getZ())*look.z>=0?1:-1;}
        double start=near[0]+side*ahead;
        if(start<=8||start>=lengths[lengths.length-1]-8){side=-side;start=near[0]+side*ahead;}
        var at=RoadRules.at(bends,lengths,start);int x=(int)Math.floor(at[0]),z=(int)Math.floor(at[1]);
        if(w.getChunkManager().getWorldChunk(x>>4,z>>4)==null)return no(forced,"chunk not ready at "+x+" "+z);
        if(CityRoads.inTown(w,x,z))return no(forced,"in a town at "+x+" "+z);
        int y=w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,x,z);
        var under=w.getBlockState(new BlockPos(x,y-1,z));
        // Something to stand on: the beaten earth of the road is not a full block (isSolidBlock said no to it).
        if(!under.getFluidState().isEmpty()||under.getCollisionShape(w,new BlockPos(x,y-1,z)).isEmpty())return no(forced,"no footing at "+x+" "+(y-1)+" "+z+": "+w.getBlockState(new BlockPos(x,y-1,z)));
        String[] ends=CityRoads.name(best).split("-");String from=side>0?ends[1]:ends[0]; // walking back along the road: from its far end
        int roll=r.nextInt(8);String kind=only!=null?only:roll<4?"lone":roll<6?"pair":"caravan";
        var group=new ArrayList<UUID>();
        if(kind.equals("caravan")){
            var lead=citizen(w,bends,start,-side,1,from,group);if(lead==null)return false;
            for(int k=1;k<=2;k++)llama(w,bends,lengths,start+side*2.5*k,lead,r,group);
        }else{
            int n=kind.equals("pair")?2:1;
            for(int k=0;k<n;k++)if(citizen(w,bends,start+side*1.5*k,-side,2+r.nextInt(4),from,group)==null)break;
        }
        if(group.isEmpty())return no(forced,"nobody could be placed");
        GROUPS.add(group);LIVE.addAll(group);
        Aetheria.LOGGER.info("[Travellers] {} of {} on {} at {} {} {} walking {}",kind,from,CityRoads.name(best),x,y,z,-side>0?"on":"back");
        return true;
    }
    /** Why no one came (said only when called up by command, for QA). */
    private static boolean no(boolean forced,String why){if(forced)Aetheria.LOGGER.info("[Travellers] none: {}",why);return false;}
    private static CitizenEntity citizen(ServerWorld w,List<RoadRules.P> bends,double along,int dir,int kind,String from,List<UUID> group){
        var c=ModEntities.CITIZEN.create(w);if(c==null)return null;
        var pos=ground(w,bends,along);if(pos==null)return null;
        c.setup(kind,from,null);c.travel(new Trip(bends,along,dir));c.addCommandTag(TAG);
        c.refreshPositionAndAngles(pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);
        LIVE.add(c.getUuid()); // before the spawn: ENTITY_LOAD fires inside it, and would take them for strays
        if(!w.spawnEntity(c)){LIVE.remove(c.getUuid());return null;}
        group.add(c.getUuid());return c;
    }
    private static void llama(ServerWorld w,List<RoadRules.P> bends,double[] lengths,double along,CitizenEntity lead,Random r,List<UUID> group){
        var l=EntityType.LLAMA.create(w);if(l==null)return;
        var pos=ground(w,bends,along);if(pos==null)return;
        l.refreshPositionAndAngles(pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);
        l.initialize(w,w.getLocalDifficulty(pos),SpawnReason.EVENT,null);
        l.setTame(true);l.setHasChest(true);l.addCommandTag(TAG);
        l.equipStack(EquipmentSlot.BODY,new ItemStack(r.nextBoolean()?Items.BROWN_CARPET:Items.ORANGE_CARPET));
        LIVE.add(l.getUuid());
        if(!w.spawnEntity(l)){LIVE.remove(l.getUuid());return;}
        l.attachLeash(lead,true);group.add(l.getUuid());
    }
    private static BlockPos ground(ServerWorld w,List<RoadRules.P> bends,double along){
        var at=RoadRules.at(bends,RoadRules.lengths(bends),along);int x=(int)Math.floor(at[0]),z=(int)Math.floor(at[1]);
        if(w.getChunkManager().getWorldChunk(x>>4,z>>4)==null)return null;
        return new BlockPos(x,w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,x,z),z);
    }
    private CityTravellers(){}
}

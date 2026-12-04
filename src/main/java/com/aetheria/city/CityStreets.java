package com.aetheria.city;

import com.aetheria.Aetheria;
import net.minecraft.block.*;
import net.minecraft.block.enums.BlockHalf;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import java.util.List;
import java.util.Set;

/**
 * Paved streets for the cities: stone setts laid in natural patches (each city its own stone), worn spots, a kerb on
 * each side with an iron drain now and then, a mosaic at every crossing and wooden lamp posts whose arm holds a
 * hanging lantern; beyond the kerb, a living verge of shrubs, flowers and tall grass. Laid when a city is built, and once over the old streets of cities built before.
 */
public final class CityStreets {
    public static final int VERSION=5;
    record Palette(Block[] setts,Block[] wear,Block kerb,Block kerbAlt,Block ring,Block mosaic,Block post){}
    static Palette palette(String city){
        return switch(city){
            case "vidral"->new Palette(new Block[]{Blocks.TUFF_BRICKS,Blocks.POLISHED_TUFF,Blocks.TUFF,Blocks.STONE_BRICKS,Blocks.TUFF_BRICKS},
                new Block[]{Blocks.MOSSY_STONE_BRICKS,Blocks.CRACKED_STONE_BRICKS,Blocks.ANDESITE},Blocks.SMOOTH_STONE,Blocks.POLISHED_TUFF,Blocks.POLISHED_ANDESITE,Blocks.CHISELED_TUFF_BRICKS,Blocks.DARK_OAK_FENCE);
            case "forjaluto"->new Palette(new Block[]{Blocks.COBBLED_DEEPSLATE,Blocks.DEEPSLATE_BRICKS,Blocks.DEEPSLATE_TILES,Blocks.POLISHED_DEEPSLATE,Blocks.COBBLED_DEEPSLATE},
                new Block[]{Blocks.CRACKED_DEEPSLATE_BRICKS,Blocks.CRACKED_DEEPSLATE_TILES,Blocks.BLACKSTONE},Blocks.POLISHED_BLACKSTONE_BRICKS,Blocks.POLISHED_BLACKSTONE,Blocks.POLISHED_BLACKSTONE,Blocks.CHISELED_POLISHED_BLACKSTONE,Blocks.DARK_OAK_FENCE);
            // Sea town: sandstone setts in patches with grey andesite, old cobbles worn through, a grey kerb with now and then a dark sea-stone.
            case "mare_vela"->new Palette(new Block[]{Blocks.SMOOTH_SANDSTONE,Blocks.SANDSTONE,Blocks.ANDESITE,Blocks.CUT_SANDSTONE,Blocks.SANDSTONE},
                new Block[]{Blocks.COBBLESTONE,Blocks.MOSSY_COBBLESTONE,Blocks.STONE_BRICKS},Blocks.STONE_BRICKS,Blocks.DARK_PRISMARINE,Blocks.DARK_PRISMARINE,Blocks.CHISELED_SANDSTONE,Blocks.SPRUCE_FENCE);
            default->new Palette(new Block[]{Blocks.COBBLESTONE,Blocks.STONE_BRICKS,Blocks.ANDESITE,Blocks.COBBLESTONE,Blocks.POLISHED_ANDESITE},
                new Block[]{Blocks.MOSSY_COBBLESTONE,Blocks.CRACKED_STONE_BRICKS,Blocks.TUFF},Blocks.SMOOTH_STONE,Blocks.STONE_BRICKS,Blocks.POLISHED_ANDESITE,Blocks.CHISELED_STONE_BRICKS,Blocks.SPRUCE_FENCE);
        };
    }
    /** Ground a kerb may cover: earth and the first streets' loose surface, never a building's floor. */
    static final Set<Block> OPEN_GROUND=Set.of(Blocks.GRASS_BLOCK,Blocks.DIRT,Blocks.COARSE_DIRT,Blocks.GRAVEL,Blocks.DIRT_PATH,Blocks.PODZOL,Blocks.MUD);
    /** The old streets' blocks, repaved in place. */
    private static final Set<Block> OLD_ROAD=Set.of(Blocks.COARSE_DIRT,Blocks.GRAVEL,Blocks.STONE_BRICKS,Blocks.OAK_PLANKS,Blocks.SPRUCE_PLANKS);

    public static void pave(ServerWorld w,CityRegion r,CityBlueprint b){pave(w,r,b,true);}
    /** `verges` is false while a city is still being built: the shrubs wait until the houses (and their doors) stand. */
    public static void pave(ServerWorld w,CityRegion r,CityBlueprint b,boolean verges){
        var p=palette(r.id());var xs=b.streets().x();var zs=b.streets().z();int laid=0,lamps=0;
        clearOldLamps(w,r,b);
        for(int x=-61;x<=61;x++)for(int z=-61;z<=61;z++){
            if(Math.abs(x)<=18&&Math.abs(z)<=18)continue; // the plaza has its own floor
            int dx=nearest(xs,x),dz=nearest(zs,z);
            boolean road=dx<=1||dz<=1,kerb=!road&&(dx==2||dz==2),verge=!road&&!kerb&&(dx==3||dz==3);
            if(!road&&!kerb&&!verge)continue;
            var at=new BlockPos(r.x()+x,r.y(),r.z()+z);var ground=w.getBlockState(at).getBlock();
            if(verge){if(verges)verge(w,at,x,z);continue;}
            if(!w.getBlockState(at.up()).isReplaceable())continue;
            if(road){
                if(!OPEN_GROUND.contains(ground)&&!OLD_ROAD.contains(ground)&&!ours(p,ground))continue;
                set(w,at,dx<=1&&dz<=1?crossing(p,xs,zs,x,z):sett(p,x,z));laid++;
            }else{
                if(!OPEN_GROUND.contains(ground)&&!ours(p,ground))continue;
                if(hash(x,z,7)%23==0){ // an iron drain set into the kerb
                    set(w,at,Blocks.IRON_TRAPDOOR.getDefaultState().with(TrapdoorBlock.HALF,BlockHalf.TOP));set(w,at.down(),Blocks.MUD.getDefaultState());
                }else set(w,at,(hash(x,z,3)%7==0?p.kerbAlt():p.kerb()).getDefaultState());
                laid++;
            }
            // Plants left standing on a new paving stone are cleared.
            if(w.getBlockState(at.up()).getBlock() instanceof PlantBlock)w.setBlockState(at.up(),Blocks.AIR.getDefaultState(),Block.NOTIFY_LISTENERS);
        }
        // Lamp posts on the kerbs every twelve blocks, sides alternating, the arm reaching over the road.
        for(int sx:xs)for(int z=-52;z<=52;z+=12){if(Math.abs(sx)<=18&&Math.abs(z)<=18)continue;int side=(z/12)%2==0?-2:2;
            if(lamp(w,r,p,sx+side,z,side<0?Direction.EAST:Direction.WEST))lamps++;}
        for(int sz:zs)for(int x=-46;x<=46;x+=12){if(Math.abs(sz)<=18&&Math.abs(x)<=18)continue;int side=(x/12)%2==0?-2:2;
            if(lamp(w,r,p,x,sz+side,side<0?Direction.SOUTH:Direction.NORTH))lamps++;}
        CityWorldState.get(w).streets.put(r.id(),VERSION);CityWorldState.get(w).markDirty();
        Aetheria.LOGGER.info("[City] streets paved id={} blocks={} lamps={}",r.id(),laid,lamps);
    }

    /** On open lawn just past the kerb: now a low shrub, now a few flowers, now a tuft of tall grass. */
    static void verge(ServerWorld w,BlockPos at,int x,int z){
        var top=at.up();
        if(!w.getBlockState(at).isOf(Blocks.GRASS_BLOCK)||!w.getBlockState(top).isAir())return;
        int h=hash(x,z,17)%20;
        // No shrub in front of a door: the doorway path stays open.
        if(h<=1)for(var near:BlockPos.iterate(top.add(-2,0,-2),top.add(2,1,2)))if(w.getBlockState(near).getBlock() instanceof DoorBlock){h=5;break;}
        if(h==0)set(w,top,Blocks.AZALEA_LEAVES.getDefaultState().with(LeavesBlock.PERSISTENT,true));
        else if(h==1)set(w,top,Blocks.OAK_LEAVES.getDefaultState().with(LeavesBlock.PERSISTENT,true));
        else if(h<=4)set(w,top,List.of(Blocks.POPPY,Blocks.DANDELION,Blocks.AZURE_BLUET,Blocks.CORNFLOWER,Blocks.OXEYE_DAISY).get(hash(x,z,19)%5));
        else if(h<=8)set(w,top,Blocks.SHORT_GRASS);
    }
    private static int nearest(List<Integer> lines,int v){int d=Integer.MAX_VALUE;for(int l:lines)d=Math.min(d,Math.abs(v-l));return d;}
    static boolean ours(Palette p,Block b){
        if(b==p.kerb()||b==p.kerbAlt()||b==p.ring()||b==p.mosaic()||b==Blocks.IRON_TRAPDOOR)return true;
        for(var s:p.setts())if(s==b)return true;for(var s:p.wear())if(s==b)return true;return false;
    }
    private static void set(ServerWorld w,BlockPos at,Block b){set(w,at,b.getDefaultState());}
    private static void set(ServerWorld w,BlockPos at,BlockState s){if(!w.getBlockState(at).equals(s))w.setBlockState(at,s,Block.NOTIFY_LISTENERS|Block.SKIP_DROPS);}

    /** Setts in soft patches (value noise over a 4-block lattice), with a worn stone here and there. */
    static Block sett(Palette p,int x,int z){
        if(hash(x,z,11)%100<9)return p.wear()[hash(x,z,13)%p.wear().length];
        double n=noise(x/4.0,z/4.0);
        return p.setts()[MathHelper.clamp((int)(n*p.setts().length),0,p.setts().length-1)];
    }
    /** A 3x3 mosaic at every crossing: a carved stone in the middle, a ring of the trim stone around it. */
    private static Block crossing(Palette p,List<Integer> xs,List<Integer> zs,int x,int z){
        int cx=0,cz=0;for(int l:xs)if(Math.abs(x-l)<=1)cx=l;for(int l:zs)if(Math.abs(z-l)<=1)cz=l;
        return x==cx&&z==cz?p.mosaic():p.ring();
    }
    static boolean lamp(ServerWorld w,CityRegion r,Palette p,int x,int z,Direction toRoad){
        var base=new BlockPos(r.x()+x,r.y(),r.z()+z);
        if(!w.getBlockState(base).isSideSolidFullSquare(w,base,Direction.UP))return false;
        for(int y=1;y<=4;y++)if(!w.getBlockState(base.up(y)).isReplaceable())return false;
        var arm=base.up(4).offset(toRoad);if(!w.getBlockState(arm).isReplaceable()||!w.getBlockState(arm.down()).isReplaceable())return false;
        var fence=p.post().getDefaultState();
        for(int y=1;y<=3;y++)set(w,base.up(y),fence);
        set(w,base.up(4),fence.with(side(toRoad),true));
        set(w,arm,fence.with(side(toRoad.getOpposite()),true));
        set(w,arm.down(),Blocks.LANTERN.getDefaultState().with(LanternBlock.HANGING,true));
        return true;
    }
    private static net.minecraft.state.property.BooleanProperty side(Direction d){
        return switch(d){case NORTH->FenceBlock.NORTH;case SOUTH->FenceBlock.SOUTH;case EAST->FenceBlock.EAST;default->FenceBlock.WEST;};
    }
    /** The first streets had lanterns on stacks of stone wall, two blocks off the west side of each north-south street. */
    private static void clearOldLamps(ServerWorld w,CityRegion r,CityBlueprint b){
        for(int x:List.of(-60,-32,-4,24,60))for(int z=-56;z<=56;z+=b.lamps().spacing()){
            var at=new BlockPos(r.x()+x,r.y()+1,r.z()+z);
            if(w.getBlockState(at).isOf(Blocks.STONE_BRICK_WALL)&&w.getBlockState(at.up()).isOf(Blocks.STONE_BRICK_WALL)&&w.getBlockState(at.up(2)).isOf(Blocks.LANTERN))
                for(int y=0;y<3;y++)w.setBlockState(at.up(y),Blocks.AIR.getDefaultState(),Block.NOTIFY_LISTENERS);
        }
    }

    static int hash(int x,int z,int salt){int h=x*73856093^z*19349663^salt*83492791;h^=h>>>13;h*=0x5bd1e995;h^=h>>>15;return h&0x7fffffff;}
    private static double lattice(int x,int z){return (hash(x,z,29)%1000)/1000.0;}
    private static double noise(double x,double z){
        int x0=MathHelper.floor(x),z0=MathHelper.floor(z);double fx=x-x0,fz=z-z0;
        fx=fx*fx*(3-2*fx);fz=fz*fz*(3-2*fz);
        double a=MathHelper.lerp(fx,lattice(x0,z0),lattice(x0+1,z0)),c=MathHelper.lerp(fx,lattice(x0,z0+1),lattice(x0+1,z0+1));
        return MathHelper.lerp(fz,a,c);
    }
    private CityStreets(){}
}

package com.aetheria.city;

import com.aetheria.Aetheria;
import net.minecraft.block.*;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructureStart;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.*;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;

/**
 * Each city's graveyard and catacombs, outside its walls on one of the four diagonals: a ring of graves around the
 * mausoleum of `aetheria:catacumba_cidade` (tools/generate_crypts.py), whose rooms run underground down to the
 * Founders' Crypt. Laid once per city, when the city is first completed; a rebuild keeps them.
 */
public final class CityCatacombs {
    private static final Identifier STRUCTURE=Identifier.of("aetheria","catacumba_cidade");
    private static final int DISTANCE=96;
    /** Starts laid in this server session, for QA (/aetheria crypt report|tp); the blocks themselves persist. */
    public static final java.util.Map<String,StructureStart> PLACED=new java.util.concurrent.ConcurrentHashMap<>();

    /** Places the catacombs of a finished city unless they already exist; never fails the city itself. */
    static void ensure(ServerWorld w,CityRegion city){
        var state=CityWorldState.get(w);
        if(state.catacombs.containsKey(city.id()))return;
        try{
            var at=place(w,city);
            if(at==null){Aetheria.LOGGER.warn("[Catacombs] no clear site for {}",city.id());return;}
            state.catacombs.put(city.id(),at.asLong());state.markDirty();
        }catch(Exception e){Aetheria.LOGGER.error("[Catacombs] failed for {}",city.id(),e);}
    }

    private static BlockPos place(ServerWorld w,CityRegion city){
        var structure=w.getRegistryManager().get(RegistryKeys.STRUCTURE).get(STRUCTURE);
        if(structure==null)throw new IllegalStateException("missing "+STRUCTURE);
        var gen=w.getChunkManager().getChunkGenerator();
        // Driest, flattest diagonal first; then several layouts per diagonal until one keeps clear of the city.
        int[][] diagonals={{1,1},{-1,1},{1,-1},{-1,-1}};
        java.util.Arrays.sort(diagonals,java.util.Comparator.comparingInt(d->siteCost(w,city,d)));
        for(int[] d:diagonals){
            int x=city.x()+d[0]*DISTANCE,z=city.z()+d[1]*DISTANCE;
            if(siteCost(w,city,d)>=1000)continue;
            for(int attempt=0;attempt<8;attempt++){
                var cp=new ChunkPos((x>>4)+(attempt%3)-1,(z>>4)+(attempt/3)-1);
                StructureStart start=structure.createStructureStart(w.getRegistryManager(),gen,gen.getBiomeSource(),w.getChunkManager().getNoiseConfig(),
                    w.getStructureTemplateManager(),w.getSeed()+city.id().hashCode()*31L+attempt,cp,0,w,b->true);
                if(!start.hasChildren()||intrudes(start,city))continue;
                var box=start.getBoundingBox();
                for(int cx=box.getMinX()>>4;cx<=box.getMaxX()>>4;cx++)for(int cz=box.getMinZ()>>4;cz<=box.getMaxZ()>>4;cz++){
                    w.getChunk(cx,cz);
                    start.place(w,w.getStructureAccessor(),gen,w.getRandom(),new BlockBox(cx<<4,w.getBottomY(),cz<<4,(cx<<4)+15,w.getTopY(),(cz<<4)+15),new ChunkPos(cx,cz));
                }
                var entrance=start.getChildren().get(0).getBoundingBox();
                graveyard(w,city,entrance,d);PLACED.put(city.id(),start);
                ensureLoreStele(w,city,entrance.getCenter());
                seedExplorationMap(w,box,city.id().hashCode());
                Aetheria.LOGGER.info("[Catacombs] city={} diagonal={},{} attempt={} pieces={} entrance={} box={}",city.id(),d[0],d[1],attempt,start.getChildren().size(),entrance,box);
                return entrance.getCenter();
            }
        }
        return null;
    }

    /** Places one genuine exploration map inside a catacomb vault chest so explorers find lairs and sanctuaries organically. */
    private static void seedExplorationMap(ServerWorld w,BlockBox box,long seed){
        for(int cx=box.getMinX()>>4;cx<=box.getMaxX()>>4;cx++)for(int cz=box.getMinZ()>>4;cz<=box.getMaxZ()>>4;cz++){
            if(!w.isChunkLoaded(cx,cz))continue;
            for(var be:w.getChunk(cx,cz).getBlockEntities().values()){
                if(be instanceof net.minecraft.block.entity.ChestBlockEntity chest&&box.contains(chest.getPos())){
                    var map=com.aetheria.exploration.ExplorationMaps.randomTreasureMap(w,chest.getPos(),seed);
                    if(!map.isEmpty()){
                        for(int slot=0;slot<chest.size();slot++)if(chest.getStack(slot).isEmpty()){chest.setStack(slot,map);chest.markDirty();return;}
                    }
                    return;
                }
            }
        }
    }

    /** Water or a steep drop at the site makes it a poor graveyard. */
    private static int siteCost(ServerWorld w,CityRegion city,int[] d){
        int x=city.x()+d[0]*DISTANCE,z=city.z()+d[1]*DISTANCE,cost=0;
        for(int[] o:new int[][]{{0,0},{-10,-10},{10,-10},{-10,10},{10,10}}){
            int px=x+o[0],pz=z+o[1];w.getChunk(px>>4,pz>>4);
            int h=w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,px,pz);
            if(!w.getFluidState(new BlockPos(px,h-1,pz)).isEmpty())cost+=1000;
            cost+=Math.abs(h-city.y());
        }
        return cost;
    }

    /** No piece may reach under the walled city above the depth of its deepest foundations. */
    private static boolean intrudes(StructureStart start,CityRegion city){
        int r=city.radius()+12;
        for(var piece:start.getChildren()){var b=piece.getBoundingBox();
            boolean under=b.getMaxX()>=city.x()-r&&b.getMinX()<=city.x()+r&&b.getMaxZ()>=city.z()-r&&b.getMinZ()<=city.z()+r;
            if(under&&b.getMaxY()>=city.y()-20)return true;}
        return false;
    }

    /** Rows of graves around the mausoleum, a low mossy wall with a gap toward the city, candles and flowers. */
    private static void graveyard(ServerWorld w,CityRegion city,BlockBox entrance,int[] d){
        var center=entrance.getCenter();var rng=Random.create(city.id().hashCode());
        int R=17;
        Block[] flowers={Blocks.POPPY,Blocks.CORNFLOWER,Blocks.LILY_OF_THE_VALLEY,Blocks.AZURE_BLUET,Blocks.OXEYE_DAISY};
        // A clearing first: trees, leaves and undergrowth over the graveyard go (leaves left outside decay on their own).
        for(int dx=-R-3;dx<=R+3;dx++)for(int dz=-R-3;dz<=R+3;dz++){
            if(Math.hypot(dx,dz)>R+3)continue;int x=center.getX()+dx,z=center.getZ()+dz;
            for(int y=w.getTopY(Heightmap.Type.MOTION_BLOCKING,x,z);y>w.getBottomY();y--){var q=new BlockPos(x,y,z);var s=w.getBlockState(q);
                if(entrance.contains(q))break;
                boolean tree=s.isIn(net.minecraft.registry.tag.BlockTags.LOGS)||s.isIn(net.minecraft.registry.tag.BlockTags.LEAVES)||s.isOf(Blocks.VINE)||s.isOf(Blocks.MOSS_CARPET)
                    ||s.isOf(Blocks.MUSHROOM_STEM)||s.isOf(Blocks.RED_MUSHROOM_BLOCK)||s.isOf(Blocks.BROWN_MUSHROOM_BLOCK)||s.isOf(Blocks.BAMBOO)||s.isIn(net.minecraft.registry.tag.BlockTags.WART_BLOCKS);
                if(tree||s.isReplaceable()&&!s.isAir()&&s.getFluidState().isEmpty())w.setBlockState(q,Blocks.AIR.getDefaultState(),Block.NOTIFY_LISTENERS);
                else if(!s.isAir())break;}
        }
        for(int dx=-R;dx<=R;dx++)for(int dz=-R;dz<=R;dz++){
            int x=center.getX()+dx,z=center.getZ()+dz;
            if(entrance.contains(new BlockPos(x,entrance.getMaxY()-2,z))||Math.abs(x-center.getX())<=7&&Math.abs(z-center.getZ())<=7)continue;
            double r=Math.hypot(dx,dz);if(r>R)continue;
            int y=w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,x,z);var ground=new BlockPos(x,y-1,z);
            if(!w.getFluidState(ground).isEmpty()||!w.getBlockState(ground).isSideSolidFullSquare(w,ground,Direction.UP))continue;
            var top=ground.up();
            if(r>R-1){
                // The wall leaves a gate on the side that faces the city.
                boolean gate=(dx*-d[0]+dz*-d[1])/(r*Math.sqrt(2))>.93;
                if(!gate)w.setBlockState(top,Blocks.MOSSY_COBBLESTONE_WALL.getDefaultState(),Block.NOTIFY_LISTENERS);
                continue;
            }
            // Graves on a grid of rows: a headstone, a mound of coarse dirt before it, sometimes candles or flowers.
            if(Math.floorMod(dx,4)==0&&Math.floorMod(dz,3)==0&&r>8){
                w.setBlockState(top,(rng.nextInt(3)==0?Blocks.MOSSY_STONE_BRICK_WALL:Blocks.STONE_BRICK_WALL).getDefaultState(),Block.NOTIFY_LISTENERS);
                var mound=ground.offset(Direction.SOUTH);
                if(w.getBlockState(mound).isOf(Blocks.GRASS_BLOCK)||w.getBlockState(mound).isOf(Blocks.DIRT))w.setBlockState(mound,Blocks.COARSE_DIRT.getDefaultState(),Block.NOTIFY_LISTENERS);
                var foot=mound.up();
                if(w.getBlockState(foot).isReplaceable()){
                    int k=rng.nextInt(5);
                    if(k==0)w.setBlockState(foot,Blocks.CANDLE.getDefaultState().with(CandleBlock.CANDLES,1+rng.nextInt(3)).with(CandleBlock.LIT,true),Block.NOTIFY_LISTENERS);
                    else if(k<3)w.setBlockState(foot,flowers[rng.nextInt(flowers.length)].getDefaultState(),Block.NOTIFY_LISTENERS);
                }
            }else if(w.getBlockState(top).isReplaceable()&&rng.nextInt(9)==0&&w.getBlockState(ground).isOf(Blocks.GRASS_BLOCK))
                w.setBlockState(top,Blocks.SHORT_GRASS.getDefaultState(),Block.NOTIFY_LISTENERS);
        }
        // Two old yews by the gate.
        for(int side:new int[]{-1,1}){
            int gx=center.getX()-d[0]*(R-3)+side*d[1]*4,gz=center.getZ()-d[1]*(R-3)-side*d[0]*4;
            int y=w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,gx,gz);
            for(int h=0;h<5;h++)w.setBlockState(new BlockPos(gx,y+h,gz),Blocks.DARK_OAK_LOG.getDefaultState(),Block.NOTIFY_LISTENERS);
            for(int lx=-2;lx<=2;lx++)for(int lz=-2;lz<=2;lz++)for(int ly=3;ly<=6;ly++){
                if(Math.abs(lx)+Math.abs(lz)+Math.abs(ly-5)>3)continue;var q=new BlockPos(gx+lx,y+ly,gz+lz);
                if(w.getBlockState(q).isAir())w.setBlockState(q,Blocks.SPRUCE_LEAVES.getDefaultState().with(LeavesBlock.PERSISTENT,true),Block.NOTIFY_LISTENERS);}
        }
    }

    /**
     * Places a waxed founder lore stele framed by soul lanterns outside the catacombs entrance.
     * Idempotent so existing saves also receive it once the graveyard chunk is loaded.
     */
    public static void ensureLoreStele(ServerWorld w,CityRegion city){
        var at=entrance(w,city.id());if(at!=null)ensureLoreStele(w,city,at);
    }
    private static void ensureLoreStele(ServerWorld w,CityRegion city,BlockPos entranceCenter){
        int dx=Integer.signum(city.x()-entranceCenter.getX());
        int dz=Integer.signum(city.z()-entranceCenter.getZ());
        if(dx==0&&dz==0)dz=-1;
        int sx=entranceCenter.getX()+dx*9,sz=entranceCenter.getZ()+dz*9;
        if(!w.isChunkLoaded(sx>>4,sz>>4))return;
        int sy=w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,sx,sz);
        BlockPos base=new BlockPos(sx,sy-1,sz);
        if(!w.getFluidState(base).isEmpty())return;
        BlockPos signPos=base.up();
        if(w.getBlockState(signPos).getBlock() instanceof net.minecraft.block.AbstractSignBlock)return;
        w.setBlockState(base,Blocks.CHISELED_STONE_BRICKS.getDefaultState(),Block.NOTIFY_LISTENERS);
        int rot=Math.floorMod((int)Math.round(Math.atan2(city.z()-sz,city.x()-sx)*8.0/Math.PI)-4,16);
        w.setBlockState(signPos,Blocks.DARK_OAK_SIGN.getDefaultState().with(SignBlock.ROTATION,rot),Block.NOTIFY_ALL);
        if(w.getBlockEntity(signPos) instanceof net.minecraft.block.entity.SignBlockEntity sign){
            String cid=switch(city.id()){case "limiar","vidral","forjaluto","mare_vela"->city.id();default->"limiar";};
            var front=new net.minecraft.block.entity.SignText()
                .withMessage(0,net.minecraft.text.Text.translatable("stele.aetheria.catacomb."+cid+".0"))
                .withMessage(1,net.minecraft.text.Text.translatable("stele.aetheria.catacomb."+cid+".1"))
                .withMessage(2,net.minecraft.text.Text.translatable("stele.aetheria.catacomb."+cid+".2"))
                .withMessage(3,net.minecraft.text.Text.translatable("stele.aetheria.catacomb."+cid+".3"))
                .withGlowing(true);
            sign.setText(front,true);
            sign.setWaxed(true);
            sign.markDirty();
        }
        // Soul-lantern pillars flanking the founder stele for dramatic graveyard atmosphere.
        int px=-dz,pz=dx;
        for(int side:new int[]{-2,2}){
            int lx=sx+px*side,lz=sz+pz*side;
            if(!w.isChunkLoaded(lx>>4,lz>>4))continue;
            int ly=w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,lx,lz);
            BlockPos pBase=new BlockPos(lx,ly,lz);
            if(!w.getFluidState(pBase.down()).isEmpty())continue;
            w.setBlockState(pBase,Blocks.MOSSY_STONE_BRICK_WALL.getDefaultState(),Block.NOTIFY_LISTENERS);
            w.setBlockState(pBase.up(),Blocks.SOUL_LANTERN.getDefaultState().with(LanternBlock.HANGING,false),Block.NOTIFY_LISTENERS);
        }
    }

    static BlockPos entrance(ServerWorld w,String id){var v=CityWorldState.get(w).catacombs.get(id);return v==null?null:BlockPos.fromLong(v);}
    private CityCatacombs(){}
}

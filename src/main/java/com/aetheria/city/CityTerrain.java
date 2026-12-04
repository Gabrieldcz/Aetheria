package com.aetheria.city;

import com.aetheria.Aetheria;
import it.unimi.dsi.fastutil.longs.*;
import net.minecraft.block.*;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.Heightmap;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeKeys;
import net.minecraft.world.gen.feature.ConfiguredFeature;
import net.minecraft.world.gen.feature.TreeConfiguredFeatures;
import java.util.*;

/**
 * How a city sits on its land, shared by the four cities, their outer districts and the capital.
 *
 * <p>The walled town is levelled (its templates need a flat floor); outside the wall an apron runs back down (or up) to
 * the land it found. The apron's width follows the land all round - wider where the drop is bigger, wider still along
 * the roads out of the gates, and swelled or narrowed by a slow noise so no square shows - and it is dressed in the
 * ground each column had before (grass, sand, red sand, snow, podzol, mycelium, terracotta, stone...) over the matching
 * subsoil, with stone on the steep faces, now and then a rocky outcrop or a terraced step, snow where the biome snows and
 * its own plants and a few small trees grown back on it. Everything above a reshaped column is cleared up to the sky, and
 * a cleanup afterwards removes whatever the cut left hanging: logs no longer standing on the ground, the natural leaves
 * they held, chunks of earth left in the air and the plants on them. Placed (persistent) leaves and the city's builds stay.
 */
final class CityTerrain {
    static final int FLAGS=Block.NOTIFY_LISTENERS|Block.SKIP_DROPS;
    /** Column kinds a site remembers. */
    static final byte NONE=0,TOWN=1,APRON=2,ROAD=3;

    // ---------------------------------------------------------------- the ground each column had

    enum Soil {GRASS,PODZOL,MYCELIUM,COARSE,MOSS,MUD,SAND,RED_SAND,TERRACOTTA,SNOW,GRAVEL,STONE;
        BlockState surface(){return switch(this){
            case GRASS->Blocks.GRASS_BLOCK.getDefaultState();case PODZOL->Blocks.PODZOL.getDefaultState();case MYCELIUM->Blocks.MYCELIUM.getDefaultState();
            case COARSE->Blocks.COARSE_DIRT.getDefaultState();case MOSS->Blocks.MOSS_BLOCK.getDefaultState();case MUD->Blocks.MUD.getDefaultState();
            case SAND->Blocks.SAND.getDefaultState();case RED_SAND->Blocks.RED_SAND.getDefaultState();case TERRACOTTA->Blocks.TERRACOTTA.getDefaultState();
            case SNOW->Blocks.SNOW_BLOCK.getDefaultState();case GRAVEL->Blocks.GRAVEL.getDefaultState();case STONE->Blocks.STONE.getDefaultState();};}
        /** The few blocks right under the surface. */
        BlockState sub(int y){return switch(this){
            case SAND->Blocks.SANDSTONE.getDefaultState();case RED_SAND,TERRACOTTA->band(y);case MUD->Blocks.MUD.getDefaultState();
            case SNOW->Blocks.SNOW_BLOCK.getDefaultState();case GRAVEL,STONE->Blocks.STONE.getDefaultState();default->Blocks.DIRT.getDefaultState();};}
        /** Deeper down. */
        BlockState deep(int y){return switch(this){case SAND->Blocks.SANDSTONE.getDefaultState();case RED_SAND,TERRACOTTA->band(y);default->Blocks.STONE.getDefaultState();};}
        /** Bare rock on a steep face or an outcrop. */
        BlockState rock(int h,int y){return switch(this){
            case SAND->(h%4==0?Blocks.SMOOTH_SANDSTONE:Blocks.SANDSTONE).getDefaultState();
            case RED_SAND,TERRACOTTA->band(y);
            case SNOW->(h%5==0?Blocks.PACKED_ICE:h%3==0?Blocks.ANDESITE:Blocks.STONE).getDefaultState();
            case PODZOL,MOSS,MUD->(h%3==0?Blocks.MOSSY_COBBLESTONE:h%3==1?Blocks.STONE:Blocks.ANDESITE).getDefaultState();
            default->(h%7==0?Blocks.MOSSY_COBBLESTONE:h%5==0?Blocks.COBBLESTONE:h%3==0?Blocks.ANDESITE:Blocks.STONE).getDefaultState();};}
        /** The road out of a gate: a trodden path in the middle (v 0-1), worn edges (v 2). */
        BlockState path(int v,int h){
            boolean sandy=this==SAND,red=this==RED_SAND||this==TERRACOTTA;
            if(v<=1)return sandy?(h%3==0?Blocks.SANDSTONE:Blocks.SMOOTH_SANDSTONE).getDefaultState():red?(h%3==0?Blocks.RED_SANDSTONE:Blocks.SMOOTH_RED_SANDSTONE).getDefaultState()
                :this==STONE||this==GRAVEL?(h%3==0?Blocks.COBBLESTONE:Blocks.GRAVEL).getDefaultState():Blocks.DIRT_PATH.getDefaultState();
            return sandy?Blocks.SAND.getDefaultState():red?Blocks.RED_SAND.getDefaultState():h%3==0?Blocks.COARSE_DIRT.getDefaultState():this==SNOW||this==STONE||this==GRAVEL?Blocks.GRAVEL.getDefaultState():surface();
        }
        boolean snowable(){return this!=SAND&&this!=RED_SAND&&this!=TERRACOTTA&&this!=MUD;}
        boolean green(){return this==GRASS||this==PODZOL||this==COARSE||this==MOSS;}
        private static BlockState band(int y){return (switch(Math.floorMod(y,9)){case 0,1->Blocks.ORANGE_TERRACOTTA;case 3->Blocks.YELLOW_TERRACOTTA;case 5->Blocks.RED_TERRACOTTA;case 6->Blocks.WHITE_TERRACOTTA;case 8->Blocks.BROWN_TERRACOTTA;default->Blocks.TERRACOTTA;}).getDefaultState();}
    }
    record Ground(int y,Soil soil,boolean water){}

    /** Natural terrain: earth, sand, stone, terracotta, snow and ice, gravel, clay, ores. */
    static boolean natural(BlockState s){
        return s.isIn(BlockTags.DIRT)||s.isIn(BlockTags.SAND)||s.isIn(BlockTags.BASE_STONE_OVERWORLD)||s.isIn(BlockTags.TERRACOTTA)
            ||s.isOf(Blocks.GRAVEL)||s.isOf(Blocks.SANDSTONE)||s.isOf(Blocks.RED_SANDSTONE)||s.isOf(Blocks.SNOW_BLOCK)||s.isOf(Blocks.POWDER_SNOW)||s.isOf(Blocks.ICE)||s.isOf(Blocks.PACKED_ICE)
            ||s.isOf(Blocks.CLAY)||s.isOf(Blocks.CALCITE)||s.isOf(Blocks.DRIPSTONE_BLOCK)||s.isIn(BlockTags.COAL_ORES)||s.isIn(BlockTags.IRON_ORES)||s.isIn(BlockTags.COPPER_ORES);
    }
    static boolean logLike(BlockState s){return s.isIn(BlockTags.LOGS)||s.isOf(Blocks.MUSHROOM_STEM);}
    static boolean leafLike(BlockState s){return s.isIn(BlockTags.LEAVES)||s.isOf(Blocks.BROWN_MUSHROOM_BLOCK)||s.isOf(Blocks.RED_MUSHROOM_BLOCK)||s.isOf(Blocks.BEE_NEST);}
    static boolean persistent(BlockState s){return s.contains(LeavesBlock.PERSISTENT)&&s.get(LeavesBlock.PERSISTENT);}
    /** Things that hang on something and drop when it goes: plants, vines, snow layers, lichen, cocoa. */
    static boolean plantLike(BlockState s){Block b=s.getBlock();return b instanceof PlantBlock||b instanceof VineBlock||b instanceof SnowBlock||b instanceof CocoaBlock||b instanceof MultifaceGrowthBlock||b instanceof AbstractPlantPartBlock||b instanceof HangingRootsBlock||s.isOf(Blocks.MOSS_CARPET);}
    /** Tree and plant cover that is not ground: skipped when looking for the land under it. */
    private static boolean cover(BlockState s){return logLike(s)||leafLike(s)||s.isOf(Blocks.PUMPKIN)||s.isOf(Blocks.MELON)||s.isOf(Blocks.MANGROVE_ROOTS)||s.isIn(BlockTags.LOGS)||s.isOf(Blocks.BAMBOO);}

    /** The land under a column, below any tree, plant or snow: its height and what it is made of (water counts as ground at its surface). */
    static Ground survey(ServerWorld w,int x,int z){
        var m=new BlockPos.Mutable(x,0,z);
        for(int y=w.getTopY(Heightmap.Type.MOTION_BLOCKING,x,z)-1;y>w.getBottomY();y--){
            m.setY(y);var s=w.getBlockState(m);
            if(s.isAir()||cover(s))continue;
            if(!s.getFluidState().isEmpty())return new Ground(y,biomeSoil(w,m),true);
            if(!s.isSolidBlock(w,m))continue;
            return new Ground(y,soilOf(w,s,m),false);
        }
        return new Ground(w.getSeaLevel(),Soil.GRASS,false);
    }
    static Soil soilOf(ServerWorld w,BlockState s,BlockPos at){
        if(s.isOf(Blocks.GRASS_BLOCK)||s.isOf(Blocks.DIRT)||s.isOf(Blocks.ROOTED_DIRT))return Soil.GRASS;
        if(s.isOf(Blocks.PODZOL))return Soil.PODZOL;
        if(s.isOf(Blocks.MYCELIUM))return Soil.MYCELIUM;
        if(s.isOf(Blocks.COARSE_DIRT))return Soil.COARSE;
        if(s.isOf(Blocks.MOSS_BLOCK))return Soil.MOSS;
        if(s.isOf(Blocks.MUD)||s.isOf(Blocks.MUDDY_MANGROVE_ROOTS))return Soil.MUD;
        if(s.isOf(Blocks.RED_SAND)||s.isOf(Blocks.RED_SANDSTONE))return Soil.RED_SAND;
        if(s.isIn(BlockTags.SAND)||s.isOf(Blocks.SANDSTONE)||s.isOf(Blocks.CLAY))return Soil.SAND;
        if(s.isIn(BlockTags.TERRACOTTA))return Soil.TERRACOTTA;
        if(s.isOf(Blocks.SNOW_BLOCK)||s.isOf(Blocks.POWDER_SNOW)||s.isOf(Blocks.ICE)||s.isOf(Blocks.PACKED_ICE)||s.isOf(Blocks.BLUE_ICE))return Soil.SNOW;
        if(s.isOf(Blocks.GRAVEL))return Soil.GRAVEL;
        if(natural(s))return Soil.STONE;
        return biomeSoil(w,at); // a road, a ruin, an old build: what the biome would have there
    }
    /** What a new shore is made of: mud in a swamp, gravel where it snows, sand elsewhere. */
    static Soil shore(ServerWorld w,BlockPos at){
        var b=w.getBiome(at);
        if(b.matchesKey(BiomeKeys.SWAMP)||b.matchesKey(BiomeKeys.MANGROVE_SWAMP))return Soil.MUD;
        if(b.value().isCold(at))return Soil.GRAVEL;
        return b.isIn(BiomeTags.IS_BADLANDS)?Soil.RED_SAND:Soil.SAND;
    }
    static Soil biomeSoil(ServerWorld w,BlockPos at){
        var b=w.getBiome(at);
        if(b.isIn(BiomeTags.IS_BADLANDS))return Soil.RED_SAND;
        if(b.matchesKey(BiomeKeys.DESERT)||b.isIn(BiomeTags.IS_BEACH)||b.isIn(BiomeTags.IS_OCEAN)||b.isIn(BiomeTags.IS_RIVER))return Soil.SAND;
        if(b.matchesKey(BiomeKeys.MUSHROOM_FIELDS))return Soil.MYCELIUM;
        return Soil.GRASS;
    }

    // ---------------------------------------------------------------- noise

    static double hash01(long seed,int a,int b){
        long h=seed*0x9E3779B97F4A7C15L+a*0xC2B2AE3D27D4EB4FL+b*0x165667B19E3779F9L;
        h^=h>>>29;h*=0xBF58476D1CE4E5B9L;h^=h>>>32;h*=0x94D049BB133111EBL;h^=h>>>29;return (h>>>11)*0x1.0p-53;
    }
    static int hash(long seed,int a,int b){return (int)(hash01(seed,a,b)*1_000_000);}
    static double smooth(double t){t=MathHelper.clamp(t,0,1);return t*t*(3-2*t);}
    /** Smooth value noise in the plane, about one feature per unit. */
    static double noise2(long seed,double x,double z){
        int x0=MathHelper.floor(x),z0=MathHelper.floor(z);double fx=smooth(x-x0),fz=smooth(z-z0);
        double a=MathHelper.lerp(fx,hash01(seed,x0,z0),hash01(seed,x0+1,z0)),b=MathHelper.lerp(fx,hash01(seed,x0,z0+1),hash01(seed,x0+1,z0+1));
        return MathHelper.lerp(fz,a,b);
    }
    /** Smooth value noise around a circle: `cycles` bumps per turn. */
    static double noiseRing(long seed,double turn,int cycles){
        double u=(turn-Math.floor(turn))*cycles;int i=MathHelper.floor(u);double f=smooth(u-i);
        return MathHelper.lerp(f,hash01(seed,Math.floorMod(i,cycles),17),hash01(seed,Math.floorMod(i+1,cycles),17));
    }

    // ---------------------------------------------------------------- a site: the columns one generator shapes

    /** Distance outwards from the level town floor (0 or less inside it). */
    interface Reach {double at(int x,int z);}
    /** The columns one city job shapes, centred on the city; remembers each column's new top, kind and soil. */
    static final class Site {
        final String id;final int cx,cy,cz,half,n;final double minW,maxW;final Reach reach;final long seed;
        final short[] top;final byte[] kind,soil;
        final double[] width=new double[SECTORS],terrace=new double[SECTORS];private final double[] raw=new double[SECTORS];
        int sampled,minTop=Integer.MAX_VALUE,maxClear=Integer.MIN_VALUE,waited;
        /**
         * True when the chunk holding this column is loaded. The job's build ticket loads the site in the background;
         * reading an unloaded chunk would generate it inside the tick (seconds). After 20 s of waiting it goes ahead anyway.
         */
        boolean ready(ServerWorld w,int x,int z){
            if(w.getChunkManager().getWorldChunk((cx+x)>>4,(cz+z)>>4)!=null)return true;
            return ++waited>400;
        }
        static final int SECTORS=64;
        Site(String id,int cx,int cy,int cz,int half,double minW,double maxW,Reach reach){
            this.id=id;this.cx=cx;this.cy=cy;this.cz=cz;this.half=half;this.minW=minW;this.maxW=maxW;this.reach=reach;
            n=2*half+1;top=new short[n*n];kind=new byte[n*n];soil=new byte[n*n];seed=id.hashCode()*0x5DEECE66DL+cx*31L+cz;
        }
        boolean inside(int x,int z){return Math.abs(x)<=half&&Math.abs(z)<=half;}
        int index(int x,int z){return (x+half)*n+(z+half);}
        byte kind(int x,int z){return inside(x,z)?kind[index(x,z)]:NONE;}
        int top(int x,int z){return top[index(x,z)];}
        Soil soil(int x,int z){return Soil.values()[soil[index(x,z)]];}
        void mark(int x,int z,int y,byte k,Soil s){int i=index(x,z);top[i]=(short)y;kind[i]=k;soil[i]=(byte)s.ordinal();minTop=Math.min(minTop,y);}
        /** Samples the land around the town, a few sectors a tick; true once the whole rim is known. */
        boolean sampleRim(ServerWorld w,int perTick){
            for(int k=0;k<perTick&&sampled<SECTORS;k++,sampled++){
                double a=2*Math.PI*sampled/SECTORS,ca=Math.cos(a),sa=Math.sin(a);int g12=Integer.MIN_VALUE,g24=Integer.MIN_VALUE;
                int[] p12=null,p24=null;
                for(int r=0;r<=half+40;r++){int x=(int)Math.round(r*ca),z=(int)Math.round(r*sa);double d=reach.at(x,z);
                    if(p12==null&&d>=12)p12=new int[]{x,z};
                    if(d>=24){p24=new int[]{x,z};break;}}
                if(p12!=null&&!ready(w,p12[0],p12[1])||p24!=null&&!ready(w,p24[0],p24[1]))return false;
                if(p12!=null)g12=survey(w,cx+p12[0],cz+p12[1]).y();
                if(p24!=null)g24=survey(w,cx+p24[0],cz+p24[1]).y();
                int diff=Math.max(Math.abs(g12==Integer.MIN_VALUE?0:g12-cy),Math.abs(g24==Integer.MIN_VALUE?0:g24-cy));
                raw[sampled]=7+0.9*Math.min(diff,60);
            }
            if(sampled<SECTORS)return false;
            for(int k=0;k<SECTORS;k++){
                double s=0;for(int o=-2;o<=2;o++)s+=raw[Math.floorMod(k+o,SECTORS)]*(3-Math.abs(o));s/=9;
                double turn=(double)k/SECTORS;
                width[k]=MathHelper.clamp(s*(0.78+0.44*noiseRing(seed,turn,6)),minW,maxW);
                terrace[k]=noiseRing(seed+7,turn,5);
            }
            return true;
        }
        private double sector(double[] v,int x,int z){double u=(Math.atan2(z,x)/(2*Math.PI)+1)%1*SECTORS;int i=(int)Math.floor(u);double f=u-i;return MathHelper.lerp(f,v[Math.floorMod(i,SECTORS)],v[Math.floorMod(i+1,SECTORS)]);}
        double width(int x,int z){return sector(width,x,z);}
        double terrace(int x,int z){return sector(terrace,x,z);}
    }

    /** Logs a job tick that took 50 ms or more (QA: where the worst ticks come from). */
    static void slow(String what,long t0){long ms=(System.nanoTime()-t0)/1_000_000;if(ms>=50)Aetheria.LOGGER.info("[City] slow tick {} ms: {}",ms,what);}

    // ---------------------------------------------------------------- shaping one column

    /** Replaces a block; a chest or spawner the world generator left unloaded is loaded first, so it goes cleanly. */
    private static void replace(ServerWorld w,BlockPos p,BlockState old,BlockState s){if(old.hasBlockEntity())w.getBlockEntity(p);w.setBlockState(p,s,FLAGS);}
    private static void put(ServerWorld w,BlockPos p,BlockState s){var old=w.getBlockState(p);if(!old.equals(s))replace(w,p,old,s);}
    /** Everything above the new top goes, up to the highest block the column holds (trees and overhangs included). */
    private static void clearAbove(ServerWorld w,Site s,int x,int z,int top){
        int high=w.getTopY(Heightmap.Type.WORLD_SURFACE,x,z)+1;var m=new BlockPos.Mutable(x,0,z);
        for(int y=top+1;y<=high;y++){m.setY(y);var old=w.getBlockState(m);if(!old.isAir())replace(w,m,old,Blocks.AIR.getDefaultState());}
        s.maxClear=Math.max(s.maxClear,high);
    }
    private static boolean firm(ServerWorld w,BlockPos p,BlockState s){return s.isFullCube(w,p)&&s.getFluidState().isEmpty()&&!cover(s);}
    /** Under the top: `subDepth` blocks of subsoil (replacing natural ground too), then fill down to firm ground with the deep block. */
    private static void fill(ServerWorld w,int x,int z,int top,Soil soil,BlockState sub,int subDepth,BlockState deep){
        var m=new BlockPos.Mutable(x,0,z);
        for(int y=top-1,k=1;y>w.getBottomY();y--,k++){
            m.setY(y);var st=w.getBlockState(m);
            if(k<=subDepth){if(firm(w,m,st)&&!natural(st))break;put(w,m,sub);continue;}
            if(firm(w,m,st))break;
            put(w,m,deep==null?soil.deep(y):deep);
        }
    }
    /** A column of the level town floor: grass over three of earth, then the land's own rock down to firm ground. */
    static void town(ServerWorld w,Site s,int x,int z){
        int wx=s.cx+x,wz=s.cz+z;var g=survey(w,wx,wz);
        clearAbove(w,s,wx,wz,s.cy);
        fill(w,wx,wz,s.cy,g.soil(),Blocks.DIRT.getDefaultState(),3,null);
        put(w,new BlockPos(wx,s.cy,wz),Blocks.GRASS_BLOCK.getDefaultState());
        s.mark(x,z,s.cy,TOWN,g.soil());
    }
    private static int height(int y0,int diff,double d,double W,boolean terraced){
        double t=MathHelper.clamp(d/W,0,1),q=diff*smooth(t);
        if(terraced&&t>0.12&&t<0.88)q=3*Math.round(q/3);
        return y0+(int)Math.round(q);
    }
    /**
     * One apron column `d` blocks out from the town floor: returns false (and leaves it alone) beyond the apron's edge.
     * `gates`: the four roads out run along the axes and get a gentler slope and a trodden path.
     */
    static boolean apron(ServerWorld w,Site s,int x,int z,double d,boolean gates){
        double W=s.width(x,z);int v=Math.min(Math.abs(x),Math.abs(z));
        int wx=s.cx+x,wz=s.cz+z;var g=survey(w,wx,wz);int diff=Math.max(-24,g.y()-s.cy);
        if(gates){double mix=1-smooth((v-3)/9.0);if(mix>0){double road=MathHelper.clamp(10+1.6*Math.abs(diff),s.minW,s.maxW);if(road>W)W+=(road-W)*mix;}}
        // Over a river, lake or the sea the apron is only a short shore: the water stays.
        if(g.water())W=Math.min(W,5+Math.abs(diff));
        if(d>=W)return false;
        boolean terraced=Math.abs(diff)>=8&&v>6&&s.terrace(x,z)>0.6;
        int top=height(s.cy,diff,d,W,terraced),grad=Math.max(Math.abs(height(s.cy,diff,d+1,W,terraced)-top),Math.abs(top-height(s.cy,diff,Math.max(0,d-1),W,terraced)));
        boolean road=gates&&v<=2,lane=gates&&v<=5;
        int h=hash(s.seed,wx,wz);Soil soil=g.water()?shore(w,new BlockPos(wx,g.y(),wz)):g.soil();
        double t=d/W;boolean outcrop=!lane&&t>0.15&&t<0.95&&noise2(s.seed+3,wx/7.0,wz/7.0)>0.84;
        BlockState surface,sub;BlockState deep=null;int subDepth=3;
        if(road){surface=soil.path(v,h);sub=soil.sub(top-1);}
        else if(grad>=4||outcrop){surface=soil.rock(h,top);sub=soil.rock(h>>3,top-1);subDepth=2;deep=soil.rock(h>>5,top-3);}
        else if(grad>=2){surface=soil.surface();sub=soil.sub(top-1);subDepth=1;deep=soil.rock(h>>4,top-2);}
        else{surface=soil.surface();sub=soil.sub(top-1);}
        clearAbove(w,s,wx,wz,top);
        fill(w,wx,wz,top,soil,sub,subDepth,deep);
        var at=new BlockPos(wx,top,wz);
        boolean snow=!road&&soil.snowable()&&w.getBiome(at.up()).value().isCold(at.up());
        if(snow&&surface.contains(SnowyBlock.SNOWY))surface=surface.with(SnowyBlock.SNOWY,true);
        put(w,at,surface);
        if(outcrop&&grad<2&&h%9==0){put(w,at.up(),soil.rock(h>>2,top+1));if(h%4==0)put(w,at.up(2),soil.rock(h>>6,top+2));}
        else if(snow)put(w,at.up(),Blocks.SNOW.getDefaultState());
        s.mark(x,z,top,road?ROAD:APRON,soil);
        return true;
    }

    // ---------------------------------------------------------------- growing the apron back

    /** Plants, bushes and now and then a small tree of the biome on one row of the reshaped apron (never on the roads). */
    static void regrow(ServerWorld w,Site s,int x){
        for(int z=-s.half;z<=s.half;z++){
            if(s.kind(x,z)!=APRON)continue;int v=Math.min(Math.abs(x),Math.abs(z));if(v<=5)continue;
            double d=s.reach.at(x,z);if(d<3)continue;
            int wx=s.cx+x,wz=s.cz+z,y=s.top(x,z);var ground=new BlockPos(wx,y,wz);var above=ground.up();
            var gs=w.getBlockState(ground);var soil=s.soil(x,z);
            var up=w.getBlockState(above);boolean snowed=up.isOf(Blocks.SNOW);
            if(!gs.isOf(soil.surface().getBlock())||!up.isAir()&&!snowed)continue;
            var biome=w.getBiome(above);int h=hash(s.seed+11,wx,wz);
            // One tree candidate per 7x7 cell, jittered.
            int cellX=Math.floorDiv(x,7),cellZ=Math.floorDiv(z,7),hx=hash(s.seed+13,cellX,cellZ);
            if(Math.floorMod(x,7)==hx%7&&Math.floorMod(z,7)==(hx/7)%7&&d>=5&&v>=8){
                var tree=tree(biome,soil,hx);double chance=treeChance(biome,soil);
                if(tree!=null&&hash01(s.seed+17,cellX,cellZ)<chance&&grow(w,tree,above,hx))continue;
            }
            if(snowed)continue; // under snow nothing more grows
            int p=h%1000;
            switch(soil){
                case GRASS->{
                    if(p<90)plant(w,above,Blocks.SHORT_GRASS.getDefaultState());
                    else if(p<104)plant(w,above,flower(biome,h));
                    else if(p<109)bush(w,above,biome,h);
                    else if(p<114&&biome.isIn(BiomeTags.IS_TAIGA))plant(w,above,Blocks.FERN.getDefaultState());
                }
                case PODZOL->{if(p<70)plant(w,above,Blocks.FERN.getDefaultState());else if(p<76)plant(w,above,Blocks.SWEET_BERRY_BUSH.getDefaultState().with(SweetBerryBushBlock.AGE,3));else if(p<84)plant(w,above,Blocks.BROWN_MUSHROOM.getDefaultState());else if(p<89)bush(w,above,biome,h);}
                case COARSE->{if(p<45)plant(w,above,Blocks.SHORT_GRASS.getDefaultState());else if(p<50)plant(w,above,Blocks.DEAD_BUSH.getDefaultState());}
                case MOSS->{if(p<60)plant(w,above,Blocks.MOSS_CARPET.getDefaultState());else if(p<70)plant(w,above,Blocks.AZALEA.getDefaultState());}
                case MYCELIUM->{if(p<12)plant(w,above,(h%2==0?Blocks.RED_MUSHROOM:Blocks.BROWN_MUSHROOM).getDefaultState());}
                case SAND->{if(biome.matchesKey(BiomeKeys.DESERT)||biome.isIn(BiomeTags.IS_BADLANDS)){if(p<14)plant(w,above,Blocks.DEAD_BUSH.getDefaultState());else if(p<18)cactus(w,above,1+h%3);}}
                case RED_SAND,TERRACOTTA->{if(p<16)plant(w,above,Blocks.DEAD_BUSH.getDefaultState());else if(p<18&&soil==Soil.RED_SAND)cactus(w,above,1+h%2);}
                default->{}
            }
        }
    }
    private static boolean plant(ServerWorld w,BlockPos at,BlockState s){if(!s.canPlaceAt(w,at))return false;w.setBlockState(at,s,FLAGS);return true;}
    private static void cactus(ServerWorld w,BlockPos at,int tall){for(int i=0;i<tall;i++)if(!plant(w,at.up(i),Blocks.CACTUS.getDefaultState()))return;}
    private static BlockState flower(RegistryEntry<Biome> b,int h){
        Block[] set=b.matchesKey(BiomeKeys.MEADOW)||b.matchesKey(BiomeKeys.FLOWER_FOREST)?new Block[]{Blocks.CORNFLOWER,Blocks.ALLIUM,Blocks.OXEYE_DAISY,Blocks.AZURE_BLUET,Blocks.POPPY}
            :b.isIn(BiomeTags.IS_TAIGA)?new Block[]{Blocks.FERN,Blocks.POPPY,Blocks.LILY_OF_THE_VALLEY}
            :b.isIn(BiomeTags.IS_SAVANNA)?new Block[]{Blocks.DANDELION,Blocks.SHORT_GRASS,Blocks.POPPY}
            :new Block[]{Blocks.DANDELION,Blocks.POPPY,Blocks.OXEYE_DAISY,Blocks.AZURE_BLUET,Blocks.CORNFLOWER};
        return set[(h>>4)%set.length].getDefaultState();
    }
    /** A low bush of the biome's leaves, placed (persistent) so it never decays. */
    private static void bush(ServerWorld w,BlockPos at,RegistryEntry<Biome> b,int h){
        Block leaves=b.isIn(BiomeTags.IS_TAIGA)||b.value().isCold(at)?Blocks.SPRUCE_LEAVES:b.isIn(BiomeTags.IS_JUNGLE)?Blocks.JUNGLE_LEAVES:b.isIn(BiomeTags.IS_SAVANNA)?Blocks.ACACIA_LEAVES:Blocks.OAK_LEAVES;
        var s=leaves.getDefaultState().with(LeavesBlock.PERSISTENT,true);
        w.setBlockState(at,s,FLAGS);
        if(h%3==0){var side=at.offset(Direction.Type.HORIZONTAL.random(net.minecraft.util.math.random.Random.create(h)));if(w.getBlockState(side).isAir()&&w.getBlockState(side.down()).isSolidBlock(w,side.down()))w.setBlockState(side,s,FLAGS);}
    }
    private static RegistryKey<ConfiguredFeature<?,?>> tree(RegistryEntry<Biome> b,Soil soil,int h){
        if(!soil.green())return null;
        if(b.isIn(BiomeTags.IS_SAVANNA))return TreeConfiguredFeatures.ACACIA;
        if(b.isIn(BiomeTags.IS_TAIGA)||b.matchesKey(BiomeKeys.SNOWY_PLAINS)||b.matchesKey(BiomeKeys.GROVE)||b.matchesKey(BiomeKeys.WINDSWEPT_FOREST))return h%3==0?TreeConfiguredFeatures.PINE:TreeConfiguredFeatures.SPRUCE;
        if(b.isIn(BiomeTags.IS_JUNGLE))return TreeConfiguredFeatures.JUNGLE_BUSH;
        if(b.matchesKey(BiomeKeys.CHERRY_GROVE))return TreeConfiguredFeatures.CHERRY;
        if(b.matchesKey(BiomeKeys.SWAMP))return TreeConfiguredFeatures.SWAMP_OAK;
        if(b.matchesKey(BiomeKeys.BIRCH_FOREST)||b.matchesKey(BiomeKeys.OLD_GROWTH_BIRCH_FOREST))return TreeConfiguredFeatures.BIRCH;
        if(b.matchesKey(BiomeKeys.MEADOW))return h%5==0?TreeConfiguredFeatures.BIRCH:null;
        return h%4==0?TreeConfiguredFeatures.BIRCH:TreeConfiguredFeatures.OAK;
    }
    private static double treeChance(RegistryEntry<Biome> b,Soil soil){
        if(b.isIn(BiomeTags.IS_FOREST)||b.isIn(BiomeTags.IS_TAIGA)||b.isIn(BiomeTags.IS_JUNGLE)||b.matchesKey(BiomeKeys.DARK_FOREST)||b.matchesKey(BiomeKeys.SWAMP)||soil==Soil.PODZOL)return 0.4;
        if(b.isIn(BiomeTags.IS_SAVANNA)||b.matchesKey(BiomeKeys.SNOWY_PLAINS)||b.matchesKey(BiomeKeys.CHERRY_GROVE))return 0.16;
        return 0.08;
    }
    private static boolean grow(ServerWorld w,RegistryKey<ConfiguredFeature<?,?>> key,BlockPos at,int h){
        var entry=w.getRegistryManager().get(RegistryKeys.CONFIGURED_FEATURE).getEntry(key);
        if(entry.isEmpty())return false;
        // A snow layer is replaceable: the tree takes its place.
        try{return entry.get().value().generate(w,w.getChunkManager().getChunkGenerator(),net.minecraft.util.math.random.Random.create(h),at);}
        catch(RuntimeException e){Aetheria.LOGGER.warn("[City] apron tree {} failed at {}",key.getValue(),at,e);return false;}
    }

    // ---------------------------------------------------------------- what the cut left hanging

    interface ColumnTest {boolean test(int x,int z);}
    /** Lowest Y above which a natural block with air under it is checked for support; Integer.MAX_VALUE: not checked here. */
    interface ColumnFloor {int floor(int x,int z);}
    /**
     * Finds (and unless auditing removes), in a box, a few chunks a tick: logs no chain of logs joins to firm ground,
     * natural leaves (and huge-mushroom caps, bee nests) more than six steps from a standing log, pieces of natural earth
     * or rock touching nothing below, and then the plants, vines and snow left on nothing. In `built` columns logs count
     * as standing and nothing but loose natural leaves and plants is touched.
     */
    static final class Cleanup {
        static final int MARGIN=6,FLOOD=4096;
        final ServerWorld w;final String id;final boolean remove;final int minX,maxX,minZ,maxZ,minY,maxY;
        final ColumnTest built;final ColumnFloor rim;final int flood;
        /** Only here is anything removed (null: the whole box); the audit counts everywhere. */
        ColumnTest near;
        private int phase,chunk,column,removedAt;
        private final LongOpenHashSet logs=new LongOpenHashSet(),leaves=new LongOpenHashSet(),passable=new LongOpenHashSet();
        private final LongArrayList plants=new LongArrayList(),overhangs=new LongArrayList(),doomed=new LongArrayList();
        int floatingLogs,floatingLeaves,floatingTerrain,loosePlants;
        /** A few of each, for the audit's log. */
        final List<String> samples=new ArrayList<>();
        private void sample(String kind,BlockPos p){if(!remove&&samples.size()<24&&samples.stream().filter(x->x.startsWith(kind)).count()<6)samples.add(kind+"@"+p.getX()+","+p.getY()+","+p.getZ()+"="+net.minecraft.registry.Registries.BLOCK.getId(w.getBlockState(p).getBlock()).getPath()+"/below="+net.minecraft.registry.Registries.BLOCK.getId(w.getBlockState(p.down()).getBlock()).getPath());}
        Cleanup(ServerWorld w,String id,boolean remove,int minX,int maxX,int minZ,int maxZ,int minY,int maxY,ColumnTest built,ColumnFloor rim,int flood){
            this.w=w;this.id=id;this.remove=remove;this.minX=minX;this.maxX=maxX;this.minZ=minZ;this.maxZ=maxZ;
            this.minY=Math.max(w.getBottomY()+1,minY);this.maxY=Math.min(w.getTopY()-1,maxY);this.built=built;this.rim=rim;this.flood=flood;
        }
        boolean done(){return phase==6;}
        int total(){return floatingLogs+floatingLeaves+floatingTerrain+loosePlants;}
        private boolean inBox(int x,int z){return x>=minX&&x<=maxX&&z>=minZ&&z<=maxZ;}
        /** One slice of work; true when finished. */
        boolean step(){
            switch(phase){
                case 0->{ // logs, leaves and plants, read straight from the chunk sections that hold any
                    int x0=(minX-MARGIN)>>4,x1=(maxX+MARGIN)>>4,z0=(minZ-MARGIN)>>4,z1=(maxZ+MARGIN)>>4,cw=x1-x0+1,count=cw*(z1-z0+1);
                    for(int k=0;k<6&&chunk<count;k++,chunk++)scanChunk(x0+chunk%cw,z0+chunk/cw);
                    if(chunk>=count)phase++;
                }
                case 1->{ // earth and rock with nothing under it, in the columns beside a cut
                    int w0=maxX-minX+1,count=w0*(maxZ-minZ+1);
                    for(int k=0;k<1500&&column<count;k++,column++)overhangColumn(minX+column%w0,minZ+column/w0);
                    if(column>=count)phase++;
                }
                case 2->{solve();phase++;}
                case 5->{if(floods())phase=3;}
                case 3->{
                    if(!floodsDone){phase=5;return false;}
                    if(!remove){removedAt=doomed.size();}
                    for(int k=0;k<4096&&removedAt<doomed.size();k++,removedAt++)w.setBlockState(BlockPos.fromLong(doomed.getLong(removedAt)),Blocks.AIR.getDefaultState(),FLAGS);
                    if(removedAt>=doomed.size())phase++;
                }
                case 4->{plants();phase=6;
                    Aetheria.LOGGER.info("[City] terrain {} id={} floatingLogs={} floatingLeaves={} floatingTerrain={} loosePlants={} box={}x{}x{}",remove?"cleanup":"audit",id,floatingLogs,floatingLeaves,floatingTerrain,loosePlants,maxX-minX+1,maxY-minY+1,maxZ-minZ+1);}
                default->{}
            }
            return done();
        }
        void runAll(){while(!done())step();}
        private static boolean candidate(BlockState s){return logLike(s)||leafLike(s)||plantLike(s);}
        private void scanChunk(int cx,int cz){
            var chunk=w.getChunk(cx,cz);var sections=chunk.getSectionArray();
            int lo=Math.max(0,chunk.getSectionIndex(minY)),hi=Math.min(sections.length-1,chunk.getSectionIndex(maxY));
            for(int i=lo;i<=hi;i++){
                if(sections[i].isEmpty()||!sections[i].hasAny(Cleanup::candidate))continue;
                int base=chunk.sectionIndexToCoord(i)<<4;
                for(int lx=0;lx<16;lx++)for(int lz=0;lz<16;lz++){
                    int x=(cx<<4)+lx,z=(cz<<4)+lz;
                    if(x<minX-MARGIN||x>maxX+MARGIN||z<minZ-MARGIN||z>maxZ+MARGIN)continue;
                    boolean in=inBox(x,z);
                    for(int ly=0;ly<16;ly++){int y=base+ly;if(y<minY||y>maxY)continue;
                        var s=sections[i].getBlockState(lx,ly,lz);if(!candidate(s))continue;
                        long p=BlockPos.asLong(x,y,z);
                        if(logLike(s))logs.add(p);
                        else if(leafLike(s)){if(in&&!persistent(s))leaves.add(p);else passable.add(p);}
                        else if(in)plants.add(p);
                    }
                }
            }
        }
        private void overhangColumn(int x,int z){
            int floor=rim.floor(x,z);if(floor==Integer.MAX_VALUE||built.test(x,z))return;
            int high=Math.min(maxY,w.getTopY(Heightmap.Type.WORLD_SURFACE,x,z));var m=new BlockPos.Mutable(x,0,z);
            boolean below=true; // what is under the block being read: solid?
            m.setY(floor);below=w.getBlockState(m).isSolidBlock(w,m);
            for(int y=floor+1;y<=high;y++){m.setY(y);var s=w.getBlockState(m);boolean solid=s.isSolidBlock(w,m);
                if(!below&&natural(s))overhangs.add(BlockPos.asLong(x,y,z));below=solid;}
        }
        private boolean anchored(long p){
            var at=BlockPos.fromLong(p);int x=at.getX(),z=at.getZ();
            if(!inBox(x,z)||built.test(x,z)||at.getY()<=minY)return true;
            long down=BlockPos.offset(p,Direction.DOWN);if(logs.contains(down))return false;
            var b=BlockPos.fromLong(down);var s=w.getBlockState(b);
            return (s.isSolidBlock(w,b)||s.isOf(Blocks.MANGROVE_ROOTS))&&!leafLike(s)&&!logLike(s);
        }
        private boolean close(BlockPos a){return near==null||near.test(a.getX(),a.getZ());}
        private void solve(){
            // Logs: those standing on firm ground (or in the town, or outside the box) hold every log joined to them.
            var standing=new LongOpenHashSet();var queue=new LongArrayFIFOQueue();
            for(long p:logs)if(anchored(p)){standing.add(p);queue.enqueue(p);}
            while(!queue.isEmpty()){long p=queue.dequeueLong();var a=BlockPos.fromLong(p);
                for(int dx=-1;dx<=1;dx++)for(int dy=-1;dy<=1;dy++)for(int dz=-1;dz<=1;dz++){long q=BlockPos.asLong(a.getX()+dx,a.getY()+dy,a.getZ()+dz);if(logs.contains(q)&&standing.add(q))queue.enqueue(q);}}
            for(long p:logs){var a=BlockPos.fromLong(p);if(!standing.contains(p)&&inBox(a.getX(),a.getZ())&&close(a)){doomed.add(p);floatingLogs++;sample("log",a);}}
            // Leaves: six steps from a standing log, as leaf decay counts them.
            var reached=new LongOpenHashSet();var frontier=new LongArrayList(standing);
            for(int depth=0;depth<6&&!frontier.isEmpty();depth++){var next=new LongArrayList();
                for(long p:frontier)for(var d:Direction.values()){long q=BlockPos.offset(p,d);if((leaves.contains(q)||passable.contains(q))&&reached.add(q))next.add(q);}
                frontier=next;}
            for(long p:leaves)if(!reached.contains(p)&&close(BlockPos.fromLong(p))){doomed.add(p);floatingLeaves++;sample("leaf",BlockPos.fromLong(p));}
        }
        private final LongOpenHashSet seen=new LongOpenHashSet(),held=new LongOpenHashSet();private int nextOverhang;private boolean floodsDone;
        /** Earth and rock: a piece no wider than the flood limit that rests on nothing. About 60 000 blocks looked at a tick. */
        private boolean floods(){
            int budget=60_000;
            for(;nextOverhang<overhangs.size()&&budget>0;nextOverhang++){long start=overhangs.getLong(nextOverhang);if(seen.contains(start))continue;
                var piece=new LongArrayList();var q=new LongArrayFIFOQueue();q.enqueue(start);seen.add(start);boolean rests=false;
                while(!q.isEmpty()&&!rests){long p=q.dequeueLong();piece.add(p);if(piece.size()>flood){rests=true;break;}
                    var a=BlockPos.fromLong(p);if(!inBox(a.getX(),a.getZ())||built.test(a.getX(),a.getZ())){rests=true;break;}
                    for(var d:Direction.values()){long n=BlockPos.offset(p,d);var b=BlockPos.fromLong(n);var s=w.getBlockState(b);
                        if(natural(s)){if(held.contains(n))rests=true;else if(seen.add(n))q.enqueue(n);}
                        else if(d==Direction.DOWN&&s.isSolidBlock(w,b)&&!leafLike(s))rests=true;}}
                budget-=piece.size();
                if(rests){held.addAll(piece);while(!q.isEmpty())held.add(q.dequeueLong());continue;}
                if(close(BlockPos.fromLong(start))){doomed.addAll(piece);floatingTerrain+=piece.size();sample("earth",BlockPos.fromLong(start));}
            }
            floodsDone=nextOverhang>=overhangs.size();return floodsDone;
        }
        private void plants(){
            // Leaves and logs are gone first; then whatever stood on them, a few passes for vines hanging from vines.
            for(int pass=0;pass<6;pass++){int changed=0;
                for(int i=0;i<plants.size();i++){long p=plants.getLong(i);if(p==Long.MIN_VALUE)continue;var b=BlockPos.fromLong(p);var s=w.getBlockState(b);
                    if(!plantLike(s)){plants.set(i,Long.MIN_VALUE);continue;}
                    if(s.canPlaceAt(w,b)||!close(b))continue;
                    // Upper halves are judged by the lower one.
                    if(s.contains(TallPlantBlock.HALF)&&s.get(TallPlantBlock.HALF)==net.minecraft.block.enums.DoubleBlockHalf.UPPER&&w.getBlockState(b.down()).isOf(s.getBlock()))continue;
                    if(remove){w.setBlockState(b,Blocks.AIR.getDefaultState(),FLAGS);plants.set(i,Long.MIN_VALUE);changed++;}
                    loosePlants++;sample("plant",b);}
                if(changed==0||!remove)break;}
        }
    }

    /** Surface mix of a ring of land outside a town, for the logs and QA: block id -> columns. */
    static Map<String,Integer> surfaceMix(ServerWorld w,int cx,int cz,Reach reach,double from,double to,int half){
        var mix=new TreeMap<String,Integer>();var m=new BlockPos.Mutable();
        for(int x=-half;x<=half;x+=2)for(int z=-half;z<=half;z+=2){
            double d=reach.at(x,z);if(d<from||d>to||Math.min(Math.abs(x),Math.abs(z))<=5)continue;
            int wx=cx+x,wz=cz+z;String found=null;
            for(int y=w.getTopY(Heightmap.Type.WORLD_SURFACE,wx,wz)-1;y>w.getBottomY()&&found==null;y--){m.set(wx,y,wz);var s=w.getBlockState(m);
                if(s.isAir()||plantLike(s)||leafLike(s)||logLike(s))continue;
                found=!s.getFluidState().isEmpty()?"water":net.minecraft.registry.Registries.BLOCK.getId(s.getBlock()).getPath();}
            if(found!=null)mix.merge(found,1,Integer::sum);
        }
        return mix;
    }

    /** Columns beside an apron column that were left as they were: earth there resting on nothing is looked for above the cut. */
    static ColumnFloor rimOf(Site s){
        return (wx,wz)->{int x=wx-s.cx,z=wz-s.cz;if(s.kind(x,z)!=NONE)return Integer.MAX_VALUE;int f=Integer.MAX_VALUE;
            for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++){byte k=s.kind(x+dx,z+dz);if(k==APRON||k==ROAD)f=Math.min(f,s.top(x+dx,z+dz));}
            return f;};
    }
    /** The cleanup after a job: the site's box, from just under its lowest new top to the highest block it cleared. */
    static Cleanup cleanupOf(ServerWorld w,Site s,ColumnTest alsoBuilt,CityRegion town){
        int low=Math.min(s.minTop,s.cy)-24,out=s.half+12;var builds=builtOf(w,town);
        ColumnTest built=(x,z)->s.kind(x-s.cx,z-s.cz)==TOWN||alsoBuilt.test(x,z)||builds.test(x,z);
        ColumnTest[] scope=new ColumnTest[1];
        var c=new Cleanup(w,s.id,true,s.cx-out,s.cx+out,s.cz-out,s.cz+out,low,w.getTopY()-1,built,
            (x,z)->scope[0].test(x,z)?s.cy-2:Integer.MAX_VALUE,FLOOD_JOB);
        // Only within ten columns of a reshaped one: a village or a ruin further out is not the cut's doing.
        int n=s.n,R=10;boolean[] edited=new boolean[n*n],rows=new boolean[n*n],near=new boolean[n*n];
        for(int i=0;i<n*n;i++)edited[i]=s.kind[i]!=NONE;
        for(int a=0;a<n;a++){int last=-1000;for(int b=0;b<n;b++){if(edited[a*n+b])last=b;rows[a*n+b]=b-last<=R;}
            last=1000+n;for(int b=n-1;b>=0;b--){if(edited[a*n+b])last=b;rows[a*n+b]|=last-b<=R;}}
        for(int b=0;b<n;b++){int last=-1000;for(int a=0;a<n;a++){if(rows[a*n+b])last=a;near[a*n+b]=a-last<=R;}
            last=1000+n;for(int a=n-1;a>=0;a--){if(rows[a*n+b])last=a;near[a*n+b]|=last-a<=R;}}
        c.near=(x,z)->{int dx=x-s.cx,dz=z-s.cz;return s.inside(dx,dz)&&near[s.index(dx,dz)];};scope[0]=c.near;
        String key=s.id.endsWith("_outskirts")?s.id.substring(0,s.id.length()-10):s.id;
        CUTS.computeIfAbsent(key,k->new ArrayList<>());
        if(!s.id.endsWith("_outskirts"))CUTS.get(key).clear(); // a (re)build starts the record again
        CUTS.get(key).add(c.near);
        return c;
    }
    /** QA: per town, where its jobs reshaped the land (ten columns round each reshaped one), this server session. */
    static final Map<String,List<ColumnTest>> CUTS=new HashMap<>();
    static ColumnTest cutOf(String town){var l=CUTS.get(town);if(l==null||l.isEmpty())return null;var copy=List.copyOf(l);return (x,z)->{for(var t:copy)if(t.test(x,z))return true;return false;};
    }
    static final int FLOOD_JOB=4096;
    /** A town's own builds, its graveyard and every other town or sanctuary: logs there stand, nothing there is taken away. */
    static ColumnTest builtOf(ServerWorld w,CityRegion r){
        Reach reach=reachOf(r);
        var state=CityWorldState.get(w);var cat=CityCatacombs.entrance(w,r.id());var others=new ArrayList<CityRegion>();
        for(var o:state.cities.values())if(!o.id().equals(r.id()))others.add(o);others.addAll(state.seals.values());
        return (x,z)->{
            int dx=x-r.x(),dz=z-r.z();if(reach.at(dx,dz)<=1||Math.abs(dx)<=r.radius()+6&&Math.abs(dz)<=r.radius()+6&&reach.at(dx,dz)<=6)return true;
            if(cat!=null&&Math.abs(x-cat.getX())<=30&&Math.abs(z-cat.getZ())<=30)return true;
            for(var o:others)if(Math.abs(x-o.x())<=o.radius()+8&&Math.abs(z-o.z())<=o.radius()+8)return true;
            return false;};
    }
    /** How far a column lies outside a town's level floor, for each kind of town. */
    static Reach reachOf(CityRegion r){
        if(r.id().equals(CapitalCity.ID))return (x,z)->Math.hypot(Math.max(0,Math.abs(x)-CapitalCity.R),Math.max(0,Math.abs(z)-CapitalCity.R))-4;
        if(CityOutskirts.expanded(r))return CityOutskirts::outside;
        return (x,z)->Math.hypot(Math.max(0,Math.abs(x)-56),Math.max(0,Math.abs(z)-56))-8;
    }
    /**
     * The QA audit (`/aetheria city terrain <id>`): counts, without touching anything, what hangs in the air around a
     * finished town - logs, natural leaves, earth and rock, loose plants - plus natural blocks left high over the town
     * itself and the ground the land around it is now dressed in. Returns the number of floating things.
     */
    static int audit(ServerWorld w,CityRegion r){
        int reachOut=r.radius()+36;Reach reach=reachOf(r);
        var built=builtOf(w,r);
        var all=new Cleanup(w,r.id()+"/box",false,r.x()-reachOut,r.x()+reachOut,r.z()-reachOut,r.z()+reachOut,r.y()-24,w.getTopY()-1,built,(x,z)->r.y()-2,100_000);
        all.runAll();
        // What counts: within ten columns of land this town's jobs reshaped (the rest of the box is the world as generated:
        // ruins, villages, odd trees). Before any job ran this session (or with the old code) the whole box counts.
        var cut=cutOf(r.id());
        var c=all;
        if(cut!=null){c=new Cleanup(w,r.id(),false,r.x()-reachOut,r.x()+reachOut,r.z()-reachOut,r.z()+reachOut,r.y()-24,w.getTopY()-1,built,(x,z)->r.y()-2,100_000);c.near=cut;c.runAll();}
        // Natural blocks, logs or natural leaves high over the town floor (the old cut stopped 40 blocks up).
        int aloft=0;var m=new BlockPos.Mutable();
        for(int x=-r.radius();x<=r.radius();x++)for(int z=-r.radius();z<=r.radius();z++){int wx=r.x()+x,wz=r.z()+z;
            if(reach.at(x,z)>0)continue;int high=w.getTopY(Heightmap.Type.WORLD_SURFACE,wx,wz);
            for(int y=r.y()+45;y<high;y++){m.set(wx,y,wz);var s=w.getBlockState(m);if(natural(s)||logLike(s)||leafLike(s)&&!persistent(s))aloft++;}}
        var mix=surfaceMix(w,r.x(),r.z(),reach,2,30,reachOut);
        if(!c.samples.isEmpty())Aetheria.LOGGER.info("[City] terrain audit id={} samples (reach from the town floor): {}",r.id(),c.samples.stream().map(x->{var q=x.substring(x.indexOf('@')+1,x.indexOf('=')).split(",");
            return x+"(r"+(int)reach.at(Integer.parseInt(q[0])-r.x(),Integer.parseInt(q[2])-r.z())+")";}).toList());
        Aetheria.LOGGER.info("[City] terrain audit id={} center={} {} {} radius={} biome={} floating={} (logs={} leaves={} terrain={} plants={}) aloft={} scope={} wholeBox={} apron={}",r.id(),r.x(),r.y(),r.z(),r.radius(),
            w.getBiome(new BlockPos(r.x(),r.y(),r.z())).getKey().map(k->k.getValue().toString()).orElse("?"),c.total(),c.floatingLogs,c.floatingLeaves,c.floatingTerrain,c.loosePlants,aloft,cut==null?"box":"cut",all.total(),mix);
        return c.total()+aloft;
    }

    private CityTerrain(){}
}

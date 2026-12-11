package com.aetheria.expansion;

import com.aetheria.util.HorizonGrid;
import net.minecraft.block.*;
import net.minecraft.registry.Registries;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.state.property.Properties;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.Heightmap;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.util.FeatureContext;

import java.util.Arrays;

/**
 * F12: landmarks big enough to be seen from afar, one per {@link HorizonGrid} cell (about ten in every 1000 x 1000
 * blocks), so the land always has something on the horizon without any biome growing larger. Four kinds, chosen by
 * the land: a colossal ruined statue with glowing eyes, a watchtower with a fire on top (smoke by day, light by night,
 * a ladder inside to climb and look around), a natural stone arch, and a giant tree. Everything stays within 22
 * blocks of the chunk's centre, inside the area a feature may write to.
 */
public final class HorizonMarkFeature extends Feature<DefaultFeatureConfig> {
    public HorizonMarkFeature(){super(DefaultFeatureConfig.CODEC);}
    // Heights from OCEAN_FLOOR, not OCEAN_FLOOR_WG: the _WG maps are not updated after caves and ravines are carved.
    /** Furthest any block goes from the centre, on each horizontal axis. */
    static final int REACH=22;
    enum Kind{STATUE,TOWER,ARCH,TREE}
    /** In isolated QA runs every landmark and every refusal is logged, so a run can be checked against the grid. */
    private static final boolean QA=Boolean.getBoolean("aetheria.isolatedQa");
    private static final org.slf4j.Logger LOG=org.slf4j.LoggerFactory.getLogger("aetheria-horizon");
    private static boolean skip(int x,int z,String why){if(QA)LOG.info("[horizon] skip chunk {} {}: {}",x,z,why);return false;}

    @Override public boolean generate(FeatureContext<DefaultFeatureConfig> context){
        var w=context.getWorld();int chunkX=context.getOrigin().getX()>>4,chunkZ=context.getOrigin().getZ()>>4;long seed=w.getSeed();
        if(!HorizonGrid.holds(seed,chunkX,chunkZ))return false;
        int cx=(chunkX<<4)+8,cz=(chunkZ<<4)+8;
        if(com.aetheria.city.CitySites.reserved(cx,cz))return skip(chunkX,chunkZ,"city");
        if(nearStructure(w,chunkX,chunkZ))return skip(chunkX,chunkZ,"structure");
        if(bigStructureNear(w,chunkX,chunkZ))return skip(chunkX,chunkZ,"big structure");
        int top=w.getTopY(Heightmap.Type.OCEAN_FLOOR,cx,cz);
        var centre=new BlockPos(cx,top,cz);var biome=w.getBiome(centre);
        if(biome.isIn(BiomeTags.IS_OCEAN)||biome.isIn(BiomeTags.IS_DEEP_OCEAN)||biome.isIn(BiomeTags.IS_RIVER)||!w.getFluidState(centre).isEmpty())return skip(chunkX,chunkZ,"water");
        if(!biome.isIn(BiomeTags.IS_OVERWORLD))return skip(chunkX,chunkZ,"not overworld");
        Kind kind=kind(biome,HorizonGrid.roll(seed,chunkX,chunkZ,1));
        int base=ground(w,cx,cz,kind);
        // Too steep for the kind drawn: the watchtower stands on less, and its footing reaches down 40 blocks.
        if(base==Integer.MIN_VALUE&&kind!=Kind.TOWER){kind=Kind.TOWER;base=ground(w,cx,cz,kind);}
        if(base==Integer.MIN_VALUE)return skip(chunkX,chunkZ,"slope");
        if(base==Integer.MAX_VALUE)return skip(chunkX,chunkZ,"built");
        var p=new Palette(biome,w);
        Direction face=Direction.fromHorizontal((int)(HorizonGrid.roll(seed,chunkX,chunkZ,2)*4));
        var rnd=new Rnd(seed,chunkX,chunkZ);
        switch(kind){
            case STATUE->statue(w,cx,base,cz,face,p,rnd);
            case TOWER->{int[] spot=hilltop(w,cx,cz);int b2=spot==null?base:ground(w,cx+spot[0],cz+spot[1],Kind.TOWER);
                if(spot==null||b2==Integer.MIN_VALUE||b2==Integer.MAX_VALUE)tower(w,cx,base,cz,face,p,rnd,0,0);else tower(w,cx,b2,cz,face,p,rnd,spot[0],spot[1]);}
            case ARCH->arch(w,cx,base,cz,face,p,rnd);
            case TREE->tree(w,cx,base,cz,p,rnd);
        }
        if(QA)LOG.info("[horizon] {} at chunk {} {} y {}",kind,chunkX,chunkZ,base);
        return true;
    }

    /** The median ground height under the footprint; MIN_VALUE when too steep, MAX_VALUE when something built is in the way. */
    static int ground(StructureWorldAccess w,int cx,int cz,Kind kind){
        int r=kind==Kind.TREE?11:kind==Kind.ARCH?12:kind==Kind.STATUE?7:5;
        int[] hs=new int[25];int k=0;
        for(int i=-2;i<=2;i++)for(int j=-2;j<=2;j++){
            int x=cx+i*r/2,z=cz+j*r/2;hs[k++]=w.getTopY(Heightmap.Type.OCEAN_FLOOR,x,z);
            if(built(w,x,hs[k-1],z))return Integer.MAX_VALUE;
        }
        Arrays.sort(hs);
        int limit=kind==Kind.ARCH?24:kind==Kind.TOWER?20:14;
        return hs[24]-hs[0]>limit?Integer.MIN_VALUE:hs[12];
    }

    static Kind kind(RegistryEntry<Biome> b,double roll){
        boolean wooded=b.isIn(BiomeTags.IS_FOREST)||b.isIn(BiomeTags.IS_JUNGLE)||b.isIn(BiomeTags.IS_TAIGA);
        if(BiomeKinds.sandy(b))return roll<.55?Kind.STATUE:roll<.85?Kind.ARCH:Kind.TOWER;
        if(BiomeKinds.snowy(b))return roll<.45?Kind.ARCH:roll<.8?Kind.TOWER:Kind.STATUE;
        if(wooded)return roll<.55?Kind.TREE:roll<.8?Kind.TOWER:Kind.STATUE;
        return roll<.35?Kind.TOWER:roll<.65?Kind.STATUE:roll<.85?Kind.ARCH:Kind.TREE;
    }

    /** Structures on the surface (villages, outposts, ruins, the mod's own) are planned before features run: never on them. */
    private static boolean nearStructure(StructureWorldAccess w,int chunkX,int chunkZ){
        var reg=w.getRegistryManager().get(net.minecraft.registry.RegistryKeys.STRUCTURE);
        for(int a=-1;a<=1;a++)for(int b=-1;b<=1;b++){
            var refs=w.getChunk(chunkX+a,chunkZ+b).getStructureReferences();
            for(var e:refs.entrySet()){
                if(e.getValue().isEmpty())continue;
                var id=reg.getId(e.getKey());String p=id==null?"":id.getPath();
                if(p.contains("mineshaft")||p.contains("stronghold")||p.contains("buried")||p.contains("ancient_city")||p.contains("trial")||p.contains("ocean")||p.contains("shipwreck"))continue;
                return true;
            }
        }
        return false;
    }
    /** Mansions, villages and outposts reach far beyond the 3 x 3 chunks a feature can read (a statue once rose 50
     *  blocks from a mansion): their placement grid says where one may start, without loading anything. */
    private static final java.util.List<net.minecraft.registry.RegistryKey<net.minecraft.structure.StructureSet>> BIG=java.util.List.of(
            net.minecraft.structure.StructureSetKeys.WOODLAND_MANSIONS,net.minecraft.structure.StructureSetKeys.VILLAGES,net.minecraft.structure.StructureSetKeys.PILLAGER_OUTPOSTS);
    private static final int[] BIG_REACH={6,4,3};
    private static boolean bigStructureNear(StructureWorldAccess w,int chunkX,int chunkZ){
        var sw=w.toServerWorld();if(sw==null)return false;
        var calc=sw.getChunkManager().getStructurePlacementCalculator();
        var sets=w.getRegistryManager().get(net.minecraft.registry.RegistryKeys.STRUCTURE_SET);
        for(int i=0;i<BIG.size();i++){
            var set=sets.getEntry(BIG.get(i));if(set.isEmpty())continue;var placement=set.get().value().placement();int r=BIG_REACH[i];
            for(int a=-r;a<=r;a++)for(int b=-r;b<=r;b++)if(placement.shouldGenerate(calc,chunkX+a,chunkZ+b))return true;
        }
        return false;
    }
    /** Villages, ruins and the mod's own buildings come first: a landmark never lands on them. */
    private static boolean built(StructureWorldAccess w,int x,int top,int z){
        var m=new BlockPos.Mutable(x,0,z);
        for(int y=top-2;y<=top+6;y++){m.setY(y);var s=w.getBlockState(m);
            if(s.isIn(BlockTags.PLANKS)||s.isIn(BlockTags.STAIRS)||s.isIn(BlockTags.SLABS)||s.isIn(BlockTags.DOORS)||s.isIn(BlockTags.BEDS)
                    ||s.isIn(BlockTags.WOOL)||s.isOf(Blocks.GLASS_PANE)||s.isOf(Blocks.STONE_BRICKS)||s.isOf(Blocks.CHEST)||s.isOf(Blocks.BELL))return true;}
        return false;
    }

    // ---------------------------------------------------------------- materials

    /** The stone, wood and light of a landmark, from the land it stands on. */
    static final class Palette{
        final BlockState main,worn,trim,cap,light,log,leaves;
        Palette(RegistryEntry<Biome> b,StructureWorldAccess w){
            String path=b.getKey().map(k->k.getValue().getPath()).orElse("");
            boolean red=b.isIn(BiomeTags.IS_BADLANDS);
            if(BiomeKinds.sandy(b)){
                main=(red?Blocks.RED_SANDSTONE:Blocks.SANDSTONE).getDefaultState();worn=(red?Blocks.SMOOTH_RED_SANDSTONE:Blocks.SMOOTH_SANDSTONE).getDefaultState();
                trim=(red?Blocks.CUT_RED_SANDSTONE:Blocks.CHISELED_SANDSTONE).getDefaultState();cap=(red?Blocks.RED_SAND:Blocks.SAND).getDefaultState();
            }else if(BiomeKinds.snowy(b)){
                main=Blocks.STONE_BRICKS.getDefaultState();worn=Blocks.PACKED_ICE.getDefaultState();trim=Blocks.CHISELED_STONE_BRICKS.getDefaultState();cap=Blocks.SNOW_BLOCK.getDefaultState();
            }else if(path.equals("cinder_forest")){
                main=Blocks.POLISHED_BLACKSTONE_BRICKS.getDefaultState();worn=Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.getDefaultState();trim=Blocks.GILDED_BLACKSTONE.getDefaultState();cap=Blocks.COARSE_DIRT.getDefaultState();
            }else if(path.equals("prism_forest")){
                main=Blocks.CALCITE.getDefaultState();worn=Blocks.SMOOTH_QUARTZ.getDefaultState();trim=Blocks.AMETHYST_BLOCK.getDefaultState();cap=Blocks.MOSS_BLOCK.getDefaultState();
            }else{
                main=Blocks.STONE_BRICKS.getDefaultState();worn=Blocks.MOSSY_STONE_BRICKS.getDefaultState();trim=Blocks.CRACKED_STONE_BRICKS.getDefaultState();cap=Blocks.MOSS_BLOCK.getDefaultState();
            }
            light=BiomeKinds.snowy(b)?Blocks.SEA_LANTERN.getDefaultState():path.equals("cinder_forest")?Blocks.SHROOMLIGHT.getDefaultState():Blocks.GLOWSTONE.getDefaultState();
            Block lg=Blocks.OAK_LOG,lv=Blocks.OAK_LEAVES;
            if(path.equals("prism_forest")||path.equals("moonlit_forest")||path.equals("cinder_forest")){
                String n=path.equals("prism_forest")?"prism":path.equals("moonlit_forest")?"moon":"cinder";
                Block ml=Registries.BLOCK.get(Identifier.of("aetheria",n+"_log")),mv=Registries.BLOCK.get(Identifier.of("aetheria",n+"_leaves"));
                if(ml!=Blocks.AIR&&mv!=Blocks.AIR){lg=ml;lv=mv;}
            }else if(b.isIn(BiomeTags.IS_JUNGLE)){lg=Blocks.JUNGLE_LOG;lv=Blocks.JUNGLE_LEAVES;}
            else if(b.isIn(BiomeTags.IS_TAIGA)||BiomeKinds.snowy(b)){lg=Blocks.SPRUCE_LOG;lv=Blocks.SPRUCE_LEAVES;}
            else if(path.contains("dark")||path.equals("mata_fechada")){lg=Blocks.DARK_OAK_LOG;lv=Blocks.DARK_OAK_LEAVES;}
            else if(path.contains("birch")){lg=Blocks.BIRCH_LOG;lv=Blocks.BIRCH_LEAVES;}
            else if(b.isIn(BiomeTags.IS_SAVANNA)){lg=Blocks.ACACIA_LOG;lv=Blocks.ACACIA_LEAVES;}
            log=lg.getDefaultState();
            var leafState=lv.getDefaultState();
            leaves=leafState.contains(Properties.PERSISTENT)?leafState.with(Properties.PERSISTENT,true):leafState;
        }
        /** Stone with wear: mostly the main block, some worn and some trim, by position. */
        BlockState stone(Rnd r){double v=r.next();return v<.72?main:v<.94?worn:trim;}
    }

    /** A small seeded random, so the same chunk always builds the same landmark. */
    static final class Rnd{
        private long s;Rnd(long seed,int x,int z){s=seed^(x*0x9E3779B97F4A7C15L)^(z*0xBF58476D1CE4E5B9L)^0x5DEECE66DL;}
        double next(){s^=s<<13;s^=s>>>7;s^=s<<17;return (s>>>11)*0x1.0p-53;}
        int nextInt(int n){return (int)(next()*n);}
    }

    // ---------------------------------------------------------------- writing

    private static boolean within(int dx,int dz){return Math.abs(dx)<=REACH&&Math.abs(dz)<=REACH;}
    private static void put(StructureWorldAccess w,int cx,int cz,int dx,int y,int dz,BlockState s){
        if(!within(dx,dz))return;w.setBlockState(new BlockPos(cx+dx,y,cz+dz),s,Block.NOTIFY_LISTENERS);}
    /** A block of the landmark at offset (a, b) turned to face `face` (a across, b forward). */
    private static void putF(StructureWorldAccess w,int cx,int cz,Direction face,int a,int y,int b,BlockState s){
        int dx,dz;switch(face){case NORTH->{dx=a;dz=-b;}case SOUTH->{dx=-a;dz=b;}case EAST->{dx=b;dz=a;}default->{dx=-b;dz=-a;}}
        put(w,cx,cz,dx,y,dz,s);
    }
    /** Fills from the ground up to `y` - 1 under a column, so nothing hangs over a dip. */
    private static void footing(StructureWorldAccess w,int x,int z,int y,BlockState s){
        var m=new BlockPos.Mutable(x,y-1,z);
        for(int i=0;i<40&&m.getY()>w.getBottomY();i++,m.move(Direction.DOWN)){
            var at=w.getBlockState(m);if(at.isSolidBlock(w,m)&&!at.isIn(BlockTags.LOGS)&&!at.isIn(BlockTags.LEAVES))break;
            w.setBlockState(m,s,Block.NOTIFY_LISTENERS);
        }
    }
    /** Clears trees and plants in a box, so no trunk or crown grows through the landmark. */
    private static void clear(StructureWorldAccess w,int cx,int cz,int rx,int y0,int y1){clearAt(w,cx,cz,0,0,rx,y0,y1);}
    private static void clearAt(StructureWorldAccess w,int cx,int cz,int ox,int oz,int rx,int y0,int y1){
        var m=new BlockPos.Mutable();
        for(int dx=ox-rx;dx<=ox+rx;dx++)for(int dz=oz-rx;dz<=oz+rx;dz++){if(!within(dx,dz))continue;
            for(int y=y0;y<=y1;y++){m.set(cx+dx,y,cz+dz);var s=w.getBlockState(m);
                if(s.isIn(BlockTags.LOGS)||s.isIn(BlockTags.LEAVES)||s.isReplaceable()&&!s.isAir()&&s.getFluidState().isEmpty())w.setBlockState(m,Blocks.AIR.getDefaultState(),Block.NOTIFY_LISTENERS);}}
    }

    /** The highest dry ground within 12 blocks of the centre (a tower on a slope hid behind its own hill), or null. */
    static int[] hilltop(StructureWorldAccess w,int cx,int cz){
        int best=Integer.MIN_VALUE;int[] at=null;
        for(int ox=-12;ox<=12;ox+=4)for(int oz=-12;oz<=12;oz+=4){
            int y=w.getTopY(Heightmap.Type.OCEAN_FLOOR,cx+ox,cz+oz);
            if(!w.getFluidState(new BlockPos(cx+ox,y,cz+oz)).isEmpty())continue;
            if(y>best){best=y;at=new int[]{ox,oz};}
        }
        return at;
    }
    /** The highest canopy around a spot, so the tower's fire clears the trees. */
    private static int canopy(StructureWorldAccess w,int x,int z){
        int top=Integer.MIN_VALUE;
        for(int ox=-8;ox<=8;ox+=4)for(int oz=-8;oz<=8;oz+=4)top=Math.max(top,w.getTopY(Heightmap.Type.MOTION_BLOCKING,x+ox,z+oz));
        return top;
    }

    // ---------------------------------------------------------------- the four kinds

    /** A colossus, about 34 blocks to the sword's tip: plinth, legs, torso, one arm raised with a blade, glowing eyes. Weathered. */
    static void statue(StructureWorldAccess w,int cx,int y0,int cz,Direction face,Palette p,Rnd r){
        clear(w,cx,cz,8,y0,y0+40);
        double erosion=.04+r.next()*.08;boolean headless=r.next()<.3;
        // Plinth, stepped.
        for(int a=-6;a<=6;a++)for(int b=-6;b<=6;b++)for(int y=0;y<3;y++){
            int edge=Math.max(Math.abs(a),Math.abs(b));if(edge>6-y)continue;
            putF(w,cx,cz,face,a,y0+y,b,y==2&&edge==4?p.trim:p.stone(r));
            if(y==0){int dx=face==Direction.NORTH?a:face==Direction.SOUTH?-a:face==Direction.EAST?b:-b,dz=face==Direction.NORTH?-b:face==Direction.SOUTH?b:face==Direction.EAST?a:-a;footing(w,cx+dx,cz+dz,y0,p.main);}
        }
        int y=y0+3;
        // Legs. Seen side-on the figure must still read as a body, not a pillar: every part is as deep as it is wide.
        for(int a:new int[]{-3,-2,-1,1,2,3})for(int b=-2;b<=2;b++)for(int h=0;h<10;h++)if(r.next()>erosion*.5)putF(w,cx,cz,face,a,y+h,b,p.stone(r));
        // Torso, narrowing.
        for(int h=10;h<20;h++){int half=h<16?4:3;for(int a=-half;a<=half;a++)for(int b=-3;b<=3;b++)if(r.next()>erosion*(h-8)/12.0)putF(w,cx,cz,face,a,y+h,b,p.stone(r));}
        // Belt.
        for(int a=-4;a<=4;a++)for(int b=-3;b<=3;b++)putF(w,cx,cz,face,a,y+10,b,p.trim);
        // A cloak down the back, flaring out: from the side it gives the figure a sloped, solid outline.
        for(int h=4;h<19;h++){int depth=4+(19-h)/5;for(int a=-3;a<=3;a++)if(r.next()>erosion)putF(w,cx,cz,face,a,y+h,-depth,p.worn);}
        // Left arm down, right arm up holding a blade.
        for(int h=9;h<19;h++)for(int a=-6;a<=-5;a++)for(int b=-2;b<=1;b++)if(r.next()>erosion)putF(w,cx,cz,face,a,y+h,b,p.stone(r));
        // A round shield on the lowered arm, flat to the side: seen side-on it is a broad disc, not a column.
        for(int h=8;h<=18;h++)for(int b=-5;b<=5;b++){double e=((h-13)*(h-13))/30.0+(b*b)/30.0;if(e>1||r.next()<erosion)continue;
            putF(w,cx,cz,face,-7,y+h,b,e<.15?p.trim:p.stone(r));}
        for(int h=15;h<25;h++)for(int a=5;a<=6;a++)for(int b=-2;b<=1;b++)if(r.next()>erosion)putF(w,cx,cz,face,a,y+h,b,p.stone(r));
        for(int a=4;a<=7;a++)putF(w,cx,cz,face,a,y+25,-1,p.trim);
        // A standard hung from the raised arm, flat to the side like the shield: from the blade's side the figure was still a column.
        for(int h=11;h<=23;h++)for(int b=-6;b<=4;b++){if(h<14&&(b+h)%3==0||r.next()<erosion)continue;
            putF(w,cx,cz,face,7,y+h,b,h==23||b==-6?p.trim:p.worn);}
        // Pauldrons, broad over both shoulders.
        for(int a:new int[]{-5,-4,4,5})for(int b=-4;b<=3;b++)for(int h=18;h<=19;h++)putF(w,cx,cz,face,a,y+h,b,p.trim);
        for(int h=26;h<34;h++)if(r.next()>erosion*2)putF(w,cx,cz,face,6,y+h,-1,Blocks.POLISHED_ANDESITE.getDefaultState());
        // Head with two eyes of light facing forward, or a fallen head at its feet.
        if(!headless){
            for(int h=20;h<25;h++)for(int a=-2;a<=2;a++)for(int b=-3;b<=3;b++)putF(w,cx,cz,face,a,y+h,b,p.stone(r));
            putF(w,cx,cz,face,-1,y+22,4,p.light);putF(w,cx,cz,face,1,y+22,4,p.light);
            putF(w,cx,cz,face,-1,y+22,3,p.light);putF(w,cx,cz,face,1,y+22,3,p.light);
        }else{
            int fa=-11,fb=4;int g=w.getTopY(Heightmap.Type.OCEAN_FLOOR,cx+fa,cz+fb);
            for(int h=0;h<5;h++)for(int a=0;a<5;a++)for(int b=0;b<5;b++)if(h<4||r.next()<.6)putF(w,cx,cz,face,fa+a,g-1+h,fb+b,p.stone(r));
            putF(w,cx,cz,face,fa+1,g+2,fb+5,p.light);putF(w,cx,cz,face,fa+3,g+2,fb+5,p.light);
        }
        // Rubble at its feet.
        for(int i=0;i<14;i++){int a=r.nextInt(19)-9,b=r.nextInt(19)-9;if(Math.max(Math.abs(a),Math.abs(b))<7)continue;
            int dx=face==Direction.NORTH?a:face==Direction.SOUTH?-a:face==Direction.EAST?b:-b,dz=face==Direction.NORTH?-b:face==Direction.SOUTH?b:face==Direction.EAST?a:-a;
            if(!within(dx,dz))continue;int g=w.getTopY(Heightmap.Type.OCEAN_FLOOR,cx+dx,cz+dz);put(w,cx,cz,dx,g,dz,p.stone(r));}
    }

    /** A round watchtower, 24 to 31 high: a door, slit windows, a ladder inside, battlements and a fire on top. */
    static void tower(StructureWorldAccess w,int cx,int y0,int cz,Direction face,Palette p,Rnd r,int ox,int oz){
        // At least 6 above the highest crown around it, never above 40.
        int H=Math.min(40,Math.max(24+r.nextInt(8),canopy(w,cx+ox,cz+oz)-y0+6));double R=3.6;boolean breach=r.next()<.5;int breachAt=12+r.nextInt(H-16);
        clearAt(w,cx,cz,ox,oz,6,y0,y0+H+4);
        for(int dx=-5;dx<=5;dx++)for(int dz=-5;dz<=5;dz++){
            double d=Math.sqrt(dx*dx+dz*dz);if(d>R+.5)continue;
            boolean wall=d>R-1;
            footing(w,cx+ox+dx,cz+oz+dz,y0,p.main);
            put(w,cx,cz,ox+dx,y0,oz+dz,wall?p.stone(r):p.trim);
            for(int h=1;h<H;h++){
                if(!wall){put(w,cx,cz,ox+dx,y0+h,oz+dz,Blocks.AIR.getDefaultState());continue;}
                boolean door=h<=2&&dx==face.getOffsetX()*3&&dz==face.getOffsetZ()*3;
                boolean window=h%6==3&&(dx==0||dz==0)&&!door;
                boolean broken=breach&&h>=breachAt&&h<breachAt+5&&dx>=1&&dz>=1&&r.next()<.7;
                // The highest ring of windows burns: a band of light that reads at night from any side.
                boolean lit=window&&h+6>=H;
                put(w,cx,cz,ox+dx,y0+h,oz+dz,lit?p.light:door||window||broken?Blocks.AIR.getDefaultState():p.stone(r));
            }
            // Floor on top, then battlements on the rim.
            put(w,cx,cz,ox+dx,y0+H,oz+dz,wall?p.trim:p.main);
            // Every battlement carries a light: four alone were dots at sixty blocks.
            if(wall&&(Math.floorMod(dx+dz,2)==0)){put(w,cx,cz,ox+dx,y0+H+1,oz+dz,p.stone(r));put(w,cx,cz,ox+dx,y0+H+2,oz+dz,p.light);}
        }
        // Ladder up the inside of the back wall, through a hole in the top floor.
        Direction back=face.getOpposite();int lx=back.getOffsetX()*2,lz=back.getOffsetZ()*2;
        for(int h=1;h<=H;h++){put(w,cx,cz,ox+lx,y0+h,oz+lz,Blocks.LADDER.getDefaultState().with(Properties.HORIZONTAL_FACING,face));}
        // The fire: a lit campfire (smoke by day) ringed by four lights.
        put(w,cx,cz,ox,y0+H+1,oz,Blocks.CAMPFIRE.getDefaultState().with(Properties.LIT,true));
        for(var d:Direction.Type.HORIZONTAL)put(w,cx,cz,ox+d.getOffsetX()*2,y0+H+1,oz+d.getOffsetZ()*2,p.light);
    }

    /** A natural stone arch, 14 to 22 across and 12 to 20 high, capped with the land's ground. */
    static void arch(StructureWorldAccess w,int cx,int y0,int cz,Direction face,Palette p,Rnd r){
        // 7 to 9 deep: thinner, it read as a wall from the side.
        double a=7+r.next()*4,bH=12+r.next()*8,th=3+r.next()*1.5;int half=3+r.nextInt(2);
        clear(w,cx,cz,(int)a+3,y0,y0+(int)bH+4);
        for(int u=-(int)a-1;u<=(int)a+1;u++)for(int v=0;v<=(int)bH+1;v++){
            double outer=(u*u)/(a*a)+(v*v)/(bH*bH),inner=(u*u)/((a-th)*(a-th))+(v*v)/((bH-th)*(bH-th));
            if(outer>1||inner<1)continue;
            boolean top=(u*u)/(a*a)+((v+1)*(v+1))/(bH*bH)>1;
            for(int s=-half;s<=half;s++){
                double wob=Math.sin(u*.7+s*1.3)*.6;if(Math.abs(s)==half&&r.next()<.35+wob*.2)continue;
                BlockState st=top&&v>bH*.5?p.cap:p.stone(r);
                int dx=face.getAxis()==Direction.Axis.Z?u:s,dz=face.getAxis()==Direction.Axis.Z?s:u;
                put(w,cx,cz,dx,y0+v,dz,st);
                if(v==0)footing(w,cx+dx,cz+dz,y0,p.main);
            }
        }
    }

    /** A giant tree, 30 to 38 high on a 4 x 4 trunk, with flared roots, long boughs and wide crowns. Leaves never decay. */
    static void tree(StructureWorldAccess w,int cx,int y0,int cz,Palette p,Rnd r){
        int H=30+r.nextInt(9);
        clear(w,cx,cz,12,y0,y0+H+8);
        BlockState log=p.log;BlockState side=log.contains(Properties.AXIS)?log.with(Properties.AXIS,Direction.Axis.X):log;
        for(int dx=-1;dx<=2;dx++)for(int dz=-1;dz<=2;dz++){footing(w,cx+dx,cz+dz,y0,log);for(int h=0;h<H;h++)put(w,cx,cz,dx,y0+h,dz,log);}
        // Roots.
        for(var d:Direction.Type.HORIZONTAL){int len=3+r.nextInt(3);
            for(int i=1;i<=len;i++){int dx=d.getOffsetX()*(1+i)+(d.getOffsetX()==0?r.nextInt(2):0),dz=d.getOffsetZ()*(1+i)+(d.getOffsetZ()==0?r.nextInt(2):0);
                int g=w.getTopY(Heightmap.Type.OCEAN_FLOOR,cx+dx,cz+dz);put(w,cx,cz,dx,Math.min(g,y0+2-i/2),dz,log.contains(Properties.AXIS)?log.with(Properties.AXIS,d.getAxis()):log);}}
        // Boughs and crowns.
        int boughs=5+r.nextInt(3);
        for(int i=0;i<boughs;i++){
            double ang=i*(2*Math.PI/boughs)+r.next()*.6;int len=5+r.nextInt(4);int yb=y0+H/2+r.nextInt(H/2-2);
            int ex=0,ez=0,ey=yb;
            for(int s=1;s<=len;s++){ex=(int)Math.round(Math.cos(ang)*s)+(Math.cos(ang)>0?1:0);ez=(int)Math.round(Math.sin(ang)*s)+(Math.sin(ang)>0?1:0);ey=yb+s/2;
                put(w,cx,cz,ex,ey,ez,Math.abs(Math.cos(ang))>Math.abs(Math.sin(ang))?side:(log.contains(Properties.AXIS)?log.with(Properties.AXIS,Direction.Axis.Z):log));}
            crown(w,cx,cz,ex,ey+1,ez,3.2+r.next()*1.5,p,r);
        }
        crown(w,cx,cz,0,y0+H,0,5+r.next()*1.5,p,r);
    }
    private static void crown(StructureWorldAccess w,int cx,int cz,int x,int y,int z,double rad,Palette p,Rnd r){
        int R=(int)Math.ceil(rad);var m=new BlockPos.Mutable();
        for(int dx=-R;dx<=R;dx++)for(int dy=-R/2;dy<=R;dy++)for(int dz=-R;dz<=R;dz++){
            double d=dx*dx+dy*dy*2.2+dz*dz;if(d>rad*rad-r.next()*2)continue;
            int ax=x+dx,az=z+dz;if(!within(ax,az))continue;m.set(cx+ax,y+dy,cz+az);
            if(w.getBlockState(m).isAir())w.setBlockState(m,p.leaves,Block.NOTIFY_LISTENERS);
        }
    }
    static int clamp(int v,int lo,int hi){return MathHelper.clamp(v,lo,hi);}
}

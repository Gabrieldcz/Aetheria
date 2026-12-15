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
 * Como uma cidade se assenta no seu terreno, compartilhado pelas quatro cidades, seus distritos externos e a capital.
 *
 * <p>A cidade murada é nivelada (seus templates precisam de um piso plano); fora da muralha uma rampa desce (ou sobe) de volta até
 * o terreno que encontrou. A largura da rampa acompanha o terreno em toda a volta - mais larga onde o desnível é maior, mais larga ainda ao longo
 * das estradas que saem dos portões, e alargada ou estreitada por um ruído lento para que nenhum quadrado apareça - e é revestida com o
 * chão que cada coluna tinha antes (grama, areia, areia vermelha, neve, podzol, micélio, terracota, pedra...) sobre o
 * subsolo correspondente, com pedra nas faces íngremes, de vez em quando um afloramento rochoso ou um degrau em terraço, neve onde o bioma neva e
 * as plantas dele e algumas arvorezinhas crescidas de volta nela. Tudo acima de uma coluna remodelada é limpo até o céu, e
 * uma limpeza depois remove o que o corte deixou pendurado: troncos que não estão mais apoiados no chão, as folhas naturais
 * que eles seguravam, torrões de terra deixados no ar e as plantas em cima deles. Folhas colocadas (persistentes) e as construções da cidade ficam.
 */
final class CityTerrain {
    static final int FLAGS=Block.NOTIFY_LISTENERS|Block.SKIP_DROPS;
    /** Tipos de coluna que um local guarda. */
    static final byte NONE=0,TOWN=1,APRON=2,ROAD=3;

    // ---------------------------------------------------------------- o chão que cada coluna tinha

    enum Soil {GRASS,PODZOL,MYCELIUM,COARSE,MOSS,MUD,SAND,RED_SAND,TERRACOTTA,SNOW,GRAVEL,STONE;
        BlockState surface(){return switch(this){
            case GRASS->Blocks.GRASS_BLOCK.getDefaultState();case PODZOL->Blocks.PODZOL.getDefaultState();case MYCELIUM->Blocks.MYCELIUM.getDefaultState();
            case COARSE->Blocks.COARSE_DIRT.getDefaultState();case MOSS->Blocks.MOSS_BLOCK.getDefaultState();case MUD->Blocks.MUD.getDefaultState();
            case SAND->Blocks.SAND.getDefaultState();case RED_SAND->Blocks.RED_SAND.getDefaultState();case TERRACOTTA->Blocks.TERRACOTTA.getDefaultState();
            case SNOW->Blocks.SNOW_BLOCK.getDefaultState();case GRAVEL->Blocks.GRAVEL.getDefaultState();case STONE->Blocks.STONE.getDefaultState();};}
        /** Os poucos blocos logo abaixo da superfície. */
        BlockState sub(int y){return switch(this){
            case SAND->Blocks.SANDSTONE.getDefaultState();case RED_SAND,TERRACOTTA->band(y);case MUD->Blocks.MUD.getDefaultState();
            case SNOW->Blocks.SNOW_BLOCK.getDefaultState();case GRAVEL,STONE->Blocks.STONE.getDefaultState();default->Blocks.DIRT.getDefaultState();};}
        /** Mais para baixo. */
        BlockState deep(int y){return switch(this){case SAND->Blocks.SANDSTONE.getDefaultState();case RED_SAND,TERRACOTTA->band(y);default->Blocks.STONE.getDefaultState();};}
        /** Rocha nua numa face íngreme ou num afloramento. */
        BlockState rock(int h,int y){return switch(this){
            case SAND->(h%4==0?Blocks.SMOOTH_SANDSTONE:Blocks.SANDSTONE).getDefaultState();
            case RED_SAND,TERRACOTTA->band(y);
            case SNOW->(h%5==0?Blocks.PACKED_ICE:h%3==0?Blocks.ANDESITE:Blocks.STONE).getDefaultState();
            case PODZOL,MOSS,MUD->(h%3==0?Blocks.MOSSY_COBBLESTONE:h%3==1?Blocks.STONE:Blocks.ANDESITE).getDefaultState();
            default->(h%7==0?Blocks.MOSSY_COBBLESTONE:h%5==0?Blocks.COBBLESTONE:h%3==0?Blocks.ANDESITE:Blocks.STONE).getDefaultState();};}
        /** A estrada que sai de um portão: uma trilha batida no meio (v 0-1), bordas gastas (v 2). */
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

    /** Terreno natural: terra, areia, pedra, terracota, neve e gelo, cascalho, argila, minérios. */
    static boolean natural(BlockState s){
        return s.isIn(BlockTags.DIRT)||s.isIn(BlockTags.SAND)||s.isIn(BlockTags.BASE_STONE_OVERWORLD)||s.isIn(BlockTags.TERRACOTTA)
            ||s.isOf(Blocks.GRAVEL)||s.isOf(Blocks.SANDSTONE)||s.isOf(Blocks.RED_SANDSTONE)||s.isOf(Blocks.SNOW_BLOCK)||s.isOf(Blocks.POWDER_SNOW)||s.isOf(Blocks.ICE)||s.isOf(Blocks.PACKED_ICE)
            ||s.isOf(Blocks.CLAY)||s.isOf(Blocks.CALCITE)||s.isOf(Blocks.DRIPSTONE_BLOCK)||s.isIn(BlockTags.COAL_ORES)||s.isIn(BlockTags.IRON_ORES)||s.isIn(BlockTags.COPPER_ORES);
    }
    static boolean logLike(BlockState s){return s.isIn(BlockTags.LOGS)||s.isOf(Blocks.MUSHROOM_STEM);}
    static boolean leafLike(BlockState s){return s.isIn(BlockTags.LEAVES)||s.isOf(Blocks.BROWN_MUSHROOM_BLOCK)||s.isOf(Blocks.RED_MUSHROOM_BLOCK)||s.isOf(Blocks.BEE_NEST);}
    static boolean persistent(BlockState s){return s.contains(LeavesBlock.PERSISTENT)&&s.get(LeavesBlock.PERSISTENT);}
    /** Coisas que ficam presas em algo e caem quando ele some: plantas, trepadeiras, camadas de neve, líquen, cacau. */
    static boolean plantLike(BlockState s){Block b=s.getBlock();return b instanceof PlantBlock||b instanceof VineBlock||b instanceof SnowBlock||b instanceof CocoaBlock||b instanceof MultifaceGrowthBlock||b instanceof AbstractPlantPartBlock||b instanceof HangingRootsBlock||s.isOf(Blocks.MOSS_CARPET);}
    /** Cobertura de árvores e plantas que não é chão: ignorada ao procurar o terreno debaixo dela. */
    private static boolean cover(BlockState s){return logLike(s)||leafLike(s)||s.isOf(Blocks.PUMPKIN)||s.isOf(Blocks.MELON)||s.isOf(Blocks.MANGROVE_ROOTS)||s.isIn(BlockTags.LOGS)||s.isOf(Blocks.BAMBOO);}

    /** O terreno sob uma coluna, abaixo de qualquer árvore, planta ou neve: sua altura e do que é feito (água conta como chão na superfície dela). */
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
        return biomeSoil(w,at); // uma estrada, uma ruína, uma construção antiga: o que o bioma teria ali
    }
    /** Do que é feita uma margem nova: lama num pântano, cascalho onde neva, areia no resto. */
    static Soil shore(ServerWorld w,BlockPos at){
        var b=w.getBiome(at);
        if(com.aetheria.expansion.BiomeKinds.marsh(b))return Soil.MUD;
        if(b.value().isCold(at))return Soil.GRAVEL;
        return b.isIn(BiomeTags.IS_BADLANDS)?Soil.RED_SAND:Soil.SAND;
    }
    static Soil biomeSoil(ServerWorld w,BlockPos at){
        var b=w.getBiome(at);
        if(b.isIn(BiomeTags.IS_BADLANDS))return Soil.RED_SAND;
        if(com.aetheria.expansion.BiomeKinds.sandy(b)||b.isIn(BiomeTags.IS_BEACH)||b.isIn(BiomeTags.IS_OCEAN)||b.isIn(BiomeTags.IS_RIVER))return Soil.SAND;
        if(b.matchesKey(BiomeKeys.MUSHROOM_FIELDS))return Soil.MYCELIUM;
        return Soil.GRASS;
    }

    // ---------------------------------------------------------------- ruído

    static double hash01(long seed,int a,int b){
        long h=seed*0x9E3779B97F4A7C15L+a*0xC2B2AE3D27D4EB4FL+b*0x165667B19E3779F9L;
        h^=h>>>29;h*=0xBF58476D1CE4E5B9L;h^=h>>>32;h*=0x94D049BB133111EBL;h^=h>>>29;return (h>>>11)*0x1.0p-53;
    }
    static int hash(long seed,int a,int b){return (int)(hash01(seed,a,b)*1_000_000);}
    static double smooth(double t){t=MathHelper.clamp(t,0,1);return t*t*(3-2*t);}
    /** Value noise suave no plano, cerca de uma feição por unidade. */
    static double noise2(long seed,double x,double z){
        int x0=MathHelper.floor(x),z0=MathHelper.floor(z);double fx=smooth(x-x0),fz=smooth(z-z0);
        double a=MathHelper.lerp(fx,hash01(seed,x0,z0),hash01(seed,x0+1,z0)),b=MathHelper.lerp(fx,hash01(seed,x0,z0+1),hash01(seed,x0+1,z0+1));
        return MathHelper.lerp(fz,a,b);
    }
    /** Value noise suave em volta de um círculo: `cycles` ondulações por volta. */
    static double noiseRing(long seed,double turn,int cycles){
        double u=(turn-Math.floor(turn))*cycles;int i=MathHelper.floor(u);double f=smooth(u-i);
        return MathHelper.lerp(f,hash01(seed,Math.floorMod(i,cycles),17),hash01(seed,Math.floorMod(i+1,cycles),17));
    }

    // ---------------------------------------------------------------- um local: as colunas que um gerador molda

    /** Distância para fora a partir do piso nivelado da cidade (0 ou menos dentro dele). */
    interface Reach {double at(int x,int z);}
    /** As colunas que um job de cidade molda, centradas na cidade; guarda o novo topo, o tipo e o solo de cada coluna. */
    static final class Site {
        final String id;final int cx,cy,cz,half,n;final double minW,maxW;final Reach reach;final long seed;
        final short[] top;final byte[] kind,soil;
        final double[] width=new double[SECTORS],terrace=new double[SECTORS];private final double[] raw=new double[SECTORS];
        int sampled,minTop=Integer.MAX_VALUE,maxClear=Integer.MIN_VALUE;long waitingSince=-1;
        /**
         * Verdadeiro quando o chunk que contém esta coluna está carregado. O ticket de build do job carrega o local em segundo plano;
         * reading an unloaded chunk would generate it inside the tick (seconds). After 60 s of waiting (counted in game
         * ticks since the first wait; it used to count calls, two a tick, and gave up after 10 s on a far, fresh site,
         * generating chunks inside the tick: 1 s ticks in F11 QA) it goes ahead anyway.
         */
        boolean ready(ServerWorld w,int x,int z){
            // The neighbours count too: shaping a column on a chunk's edge reads the blocks beside it.
            if(com.aetheria.util.LoadedAround.all(w,cx+x,cz+z))return true;
            if(waitingSince<0)waitingSince=w.getTime();
            return w.getTime()-waitingSince>1200;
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
        /** Amostra o terreno em volta da cidade, alguns setores por tick; verdadeiro quando toda a borda é conhecida. */
        boolean sampleRim(ServerWorld w,int perTick){
            for(int k=0;k<perTick&&sampled<SECTORS;k++,sampled++){
                double a=2*Math.PI*sampled/SECTORS,ca=Math.cos(a),sa=Math.sin(a);int g12=Integer.MIN_VALUE,g24=Integer.MIN_VALUE;
                int[] p12=null,p24=null;double near=Math.max(12,maxW*.4),far=Math.max(24,maxW*.85);
                for(int r=0;r<=half+40;r++){int x=(int)Math.round(r*ca),z=(int)Math.round(r*sa);double d=reach.at(x,z);
                    if(!inside(x,z))break;
                    if(p12==null&&d>=near)p12=new int[]{x,z};
                    if(d>=far){p24=new int[]{x,z};break;}}
                if(p12!=null&&!ready(w,p12[0],p12[1])||p24!=null&&!ready(w,p24[0],p24[1]))return false;
                if(p12!=null)g12=survey(w,cx+p12[0],cz+p12[1]).y();
                if(p24!=null)g24=survey(w,cx+p24[0],cz+p24[1]).y();
                int diff=Math.max(Math.abs(g12==Integer.MIN_VALUE?0:g12-cy),Math.abs(g24==Integer.MIN_VALUE?0:g24-cy));
                // F11: about 1.7 blocks of apron per block of height (it was 0.9), so a hill becomes a slope, not a ramp of rock.
                raw[sampled]=8+1.7*Math.min(diff,60);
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

    /** Registra um tick de job que levou 50 ms ou mais (QA: de onde vêm os piores ticks). */
    static void slow(String what,long t0){long ms=(System.nanoTime()-t0)/1_000_000;if(ms>=50)Aetheria.LOGGER.info("[City] slow tick {} ms: {}",ms,what);}

    // ---------------------------------------------------------------- moldando uma coluna

    /** Substitui um bloco; um baú ou spawner que o gerador de mundo deixou sem carregar é carregado antes, para sair de forma limpa. */
    private static void replace(ServerWorld w,BlockPos p,BlockState old,BlockState s){if(old.hasBlockEntity())w.getBlockEntity(p);w.setBlockState(p,s,FLAGS);}
    private static void put(ServerWorld w,BlockPos p,BlockState s){var old=w.getBlockState(p);if(!old.equals(s))replace(w,p,old,s);}
    /** Tudo acima do novo topo some, até o bloco mais alto que a coluna tem (árvores e saliências incluídas). */
    private static void clearAbove(ServerWorld w,Site s,int x,int z,int top){
        int high=w.getTopY(Heightmap.Type.WORLD_SURFACE,x,z)+1;var m=new BlockPos.Mutable(x,0,z);
        for(int y=top+1;y<=high;y++){m.setY(y);var old=w.getBlockState(m);if(!old.isAir())replace(w,m,old,Blocks.AIR.getDefaultState());}
        s.maxClear=Math.max(s.maxClear,high);
    }
    private static boolean firm(ServerWorld w,BlockPos p,BlockState s){return s.isFullCube(w,p)&&s.getFluidState().isEmpty()&&!cover(s);}
    /** Sob o topo: `subDepth` blocos de subsolo (substituindo também o chão natural), depois preenche até o chão firme com o bloco profundo. */
    private static void fill(ServerWorld w,int x,int z,int top,Soil soil,BlockState sub,int subDepth,BlockState deep){
        var m=new BlockPos.Mutable(x,0,z);
        for(int y=top-1,k=1;y>w.getBottomY();y--,k++){
            m.setY(y);var st=w.getBlockState(m);
            if(k<=subDepth){if(firm(w,m,st)&&!natural(st))break;put(w,m,sub);continue;}
            if(firm(w,m,st))break;
            put(w,m,deep==null?soil.deep(y):deep);
        }
    }
    /** Uma coluna do piso nivelado da cidade: grama sobre três de terra, depois a própria rocha do terreno até o chão firme. */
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
     * Uma coluna da rampa a `d` blocos do piso da cidade: retorna false (e a deixa em paz) além da borda da rampa.
     * `gates`: as quatro estradas de saída correm ao longo dos eixos e ganham uma inclinação mais suave e uma trilha batida.
     */
    static boolean apron(ServerWorld w,Site s,int x,int z,double d,boolean gates){
        double W=s.width(x,z);int v=Math.min(Math.abs(x),Math.abs(z));
        int wx=s.cx+x,wz=s.cz+z;var g=survey(w,wx,wz);
        // F11: the fill goes down as far as the width is planned for (60, see sampleRim). It stopped at 24, so a town on
        // a high meadow stood on a flat octagon with a 20-30 block cliff at the apron's edge (F11 QA seed 20261207).
        int diff=Math.max(-60,g.y()-s.cy);
        if(gates){double mix=1-smooth((v-3)/9.0);if(mix>0){double road=MathHelper.clamp(12+2.2*Math.abs(diff),s.minW,s.maxW);if(road>W)W+=(road-W)*mix;}}
        // Sobre um rio, lago ou o mar a rampa é só uma margem curta: a água fica.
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
        // F11: where the apron is raised (or kept level) the trees on it stay, their foot buried in the new ground; where
        // it is cut, everything above goes, as before (keeping the crowns over a cut left more leaves without a trunk
        // than the cleanup found: F11 QA seed 20261207), and the cleanup takes what the cut tree leaves hanging.
        if(top<g.y()||g.water())clearAbove(w,s,wx,wz,top);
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

    // ---------------------------------------------------------------- fazendo a rampa crescer de volta

    /** Plantas, arbustos e de vez em quando uma arvorezinha do bioma numa fileira da rampa remodelada (nunca nas estradas). */
    static void regrow(ServerWorld w,Site s,int x){
        for(int z=-s.half;z<=s.half;z++){
            if(s.kind(x,z)!=APRON)continue;int v=Math.min(Math.abs(x),Math.abs(z));if(v<=5)continue;
            double d=s.reach.at(x,z);if(d<3)continue;
            int wx=s.cx+x,wz=s.cz+z,y=s.top(x,z);var ground=new BlockPos(wx,y,wz);var above=ground.up();
            var gs=w.getBlockState(ground);var soil=s.soil(x,z);
            var up=w.getBlockState(above);boolean snowed=up.isOf(Blocks.SNOW);
            if(!gs.isOf(soil.surface().getBlock())||!up.isAir()&&!snowed)continue;
            var biome=w.getBiome(above);int h=hash(s.seed+11,wx,wz);
            // Um candidato a árvore por célula 7x7, com deslocamento aleatório.
            int cellX=Math.floorDiv(x,7),cellZ=Math.floorDiv(z,7),hx=hash(s.seed+13,cellX,cellZ);
            if(Math.floorMod(x,7)==hx%7&&Math.floorMod(z,7)==(hx/7)%7&&d>=5&&v>=8){
                var tree=tree(biome,soil,hx);double chance=treeChance(biome,soil);
                if(tree!=null&&hash01(s.seed+17,cellX,cellZ)<chance&&grow(w,tree,above,hx))continue;
            }
            if(snowed)continue; // sob a neve nada mais cresce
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
                case SAND->{if(com.aetheria.expansion.BiomeKinds.sandy(biome)){if(p<14)plant(w,above,Blocks.DEAD_BUSH.getDefaultState());else if(p<18)cactus(w,above,1+h%3);}}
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
    /** Um arbusto baixo com as folhas do bioma, colocadas (persistentes) para nunca apodrecerem. */
    private static void bush(ServerWorld w,BlockPos at,RegistryEntry<Biome> b,int h){
        Block leaves=b.isIn(BiomeTags.IS_TAIGA)||b.value().isCold(at)?Blocks.SPRUCE_LEAVES:b.isIn(BiomeTags.IS_JUNGLE)?Blocks.JUNGLE_LEAVES:b.isIn(BiomeTags.IS_SAVANNA)?Blocks.ACACIA_LEAVES:Blocks.OAK_LEAVES;
        var s=leaves.getDefaultState().with(LeavesBlock.PERSISTENT,true);
        w.setBlockState(at,s,FLAGS);
        if(h%3==0){var side=at.offset(Direction.Type.HORIZONTAL.random(net.minecraft.util.math.random.Random.create(h)));if(w.getBlockState(side).isAir()&&w.getBlockState(side.down()).isSolidBlock(w,side.down()))w.setBlockState(side,s,FLAGS);}
    }
    private static RegistryKey<ConfiguredFeature<?,?>> tree(RegistryEntry<Biome> b,Soil soil,int h){
        if(!soil.green())return null;
        if(b.isIn(BiomeTags.IS_SAVANNA))return TreeConfiguredFeatures.ACACIA;
        if(b.isIn(BiomeTags.IS_TAIGA)||com.aetheria.expansion.BiomeKinds.snowy(b)||b.matchesKey(BiomeKeys.GROVE)||b.matchesKey(BiomeKeys.WINDSWEPT_FOREST))return h%3==0?TreeConfiguredFeatures.PINE:TreeConfiguredFeatures.SPRUCE;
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
        // Uma camada de neve é substituível: a árvore toma o lugar dela.
        try{return entry.get().value().generate(w,w.getChunkManager().getChunkGenerator(),net.minecraft.util.math.random.Random.create(h),at);}
        catch(RuntimeException e){Aetheria.LOGGER.warn("[City] apron tree {} failed at {}",key.getValue(),at,e);return false;}
    }

    // ---------------------------------------------------------------- o que o corte deixou pendurado

    interface ColumnTest {boolean test(int x,int z);}
    /** Y mais baixo acima do qual um bloco natural com ar embaixo é verificado quanto a apoio; Integer.MAX_VALUE: não verificado aqui. */
    interface ColumnFloor {int floor(int x,int z);}
    /**
     * Encontra (e, salvo em auditoria, remove), numa caixa, alguns chunks por tick: troncos que nenhuma cadeia de troncos liga ao chão firme,
     * folhas naturais (e chapéus de cogumelo gigante, colmeias) a mais de seis passos de um tronco de pé, pedaços de terra natural
     * ou rocha sem tocar nada embaixo, e depois as plantas, trepadeiras e neve deixadas sobre o nada. Nas colunas `built` os troncos contam
     * como de pé e só folhas naturais soltas e plantas são mexidas.
     */
    static final class Cleanup {
        static final int MARGIN=6,FLOOD=4096;
        final ServerWorld w;final String id;final boolean remove;final int minX,maxX,minZ,maxZ,minY,maxY;
        /**
         * F11: logs are also read down to here (32 under the box), only to hold up the crowns in the box. A tree on the
         * ground beyond a deep apron grows from below the box; with its trunk unseen its crown counted as floating
         * (F11 QA seed 20261207: up to 269 "floating" leaves of standing trees in the audit). Leaves down there are read
         * too, as the path from such a trunk to its crown. Nothing below the box is removed.
         */
        final int trunkY;
        final ColumnTest built;final ColumnFloor rim;final int flood;
        /** Só aqui algo é removido (null: a caixa inteira); a auditoria conta em todo lugar. */
        ColumnTest near;
        private int phase,chunk,column,removedAt;
        private final LongOpenHashSet logs=new LongOpenHashSet(),leaves=new LongOpenHashSet(),passable=new LongOpenHashSet();
        private final LongArrayList plants=new LongArrayList(),overhangs=new LongArrayList(),doomed=new LongArrayList();
        int floatingLogs,floatingLeaves,floatingTerrain,loosePlants;
        /** Alguns de cada, para o log da auditoria. */
        final List<String> samples=new ArrayList<>();
        private void sample(String kind,BlockPos p){if(!remove&&samples.size()<24&&samples.stream().filter(x->x.startsWith(kind)).count()<6)samples.add(kind+"@"+p.getX()+","+p.getY()+","+p.getZ()+"="+net.minecraft.registry.Registries.BLOCK.getId(w.getBlockState(p).getBlock()).getPath()+"/below="+net.minecraft.registry.Registries.BLOCK.getId(w.getBlockState(p.down()).getBlock()).getPath());}
        Cleanup(ServerWorld w,String id,boolean remove,int minX,int maxX,int minZ,int maxZ,int minY,int maxY,ColumnTest built,ColumnFloor rim,int flood){
            this.w=w;this.id=id;this.remove=remove;this.minX=minX;this.maxX=maxX;this.minZ=minZ;this.maxZ=maxZ;
            this.minY=Math.max(w.getBottomY()+1,minY);this.maxY=Math.min(w.getTopY()-1,maxY);this.trunkY=Math.max(w.getBottomY()+1,this.minY-32);this.built=built;this.rim=rim;this.flood=flood;
        }
        boolean done(){return phase==6;}
        int total(){return floatingLogs+floatingLeaves+floatingTerrain+loosePlants;}
        private boolean inBox(int x,int z){return x>=minX&&x<=maxX&&z>=minZ&&z<=maxZ;}
        /** Uma fatia de trabalho; verdadeiro quando terminou. */
        /** For the slow-tick log: which phase is running (0 scan, 1 overhangs, 2 solve, 5 floods, 3 removal, 4 plants). */
        int phase(){return phase;}
        /** F11: a slice also ends after this much wall time (the counted budgets alone let ticks reach 70-125 ms). */
        static final long STEP_NANOS=18_000_000L;
        private long deadline=Long.MAX_VALUE;
        private boolean time(){return System.nanoTime()<deadline;}
        boolean step(){
            deadline=System.nanoTime()+STEP_NANOS;
            try{return stepSlice();}finally{deadline=Long.MAX_VALUE;}
        }
        private boolean stepSlice(){
            switch(phase){
                case 0->{ // troncos, folhas e plantas, lidos direto das seções de chunk que têm algum
                    int x0=(minX-MARGIN)>>4,x1=(maxX+MARGIN)>>4,z0=(minZ-MARGIN)>>4,z1=(maxZ+MARGIN)>>4,cw=x1-x0+1,count=cw*(z1-z0+1);
                    for(int k=0;k<6&&chunk<count&&time();k++,chunk++)scanChunk(x0+chunk%cw,z0+chunk/cw);
                    if(chunk>=count)phase++;
                }
                case 1->{ // terra e rocha sem nada embaixo, nas colunas ao lado de um corte
                    int w0=maxX-minX+1,count=w0*(maxZ-minZ+1);
                    for(int k=0;k<1500&&column<count&&(k%64!=0||time());k++,column++)overhangColumn(minX+column%w0,minZ+column/w0);
                    if(column>=count)phase++;
                }
                case 2->{if(solveStep())phase++;}
                case 5->{if(floods())phase=3;}
                case 3->{
                    if(!floodsDone){phase=5;return false;}
                    if(!remove){removedAt=doomed.size();}
                    for(int k=0;k<4096&&removedAt<doomed.size()&&(k%128!=0||time());k++,removedAt++)w.setBlockState(BlockPos.fromLong(doomed.getLong(removedAt)),Blocks.AIR.getDefaultState(),FLAGS);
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
            int lo=Math.max(0,chunk.getSectionIndex(trunkY)),hi=Math.min(sections.length-1,chunk.getSectionIndex(maxY));
            for(int i=lo;i<=hi;i++){
                if(sections[i].isEmpty()||!sections[i].hasAny(Cleanup::candidate))continue;
                int base=chunk.sectionIndexToCoord(i)<<4;
                for(int lx=0;lx<16;lx++)for(int lz=0;lz<16;lz++){
                    int x=(cx<<4)+lx,z=(cz<<4)+lz;
                    if(x<minX-MARGIN||x>maxX+MARGIN||z<minZ-MARGIN||z>maxZ+MARGIN)continue;
                    boolean in=inBox(x,z);
                    for(int ly=0;ly<16;ly++){int y=base+ly;if(y<trunkY||y>maxY)continue;
                        var s=sections[i].getBlockState(lx,ly,lz);if(!candidate(s))continue;
                        long p=BlockPos.asLong(x,y,z);
                        if(logLike(s))logs.add(p);
                        else if(leafLike(s)){if(in&&y>=minY&&!persistent(s))leaves.add(p);else passable.add(p);} // under the box: a path to the crowns, never removed
                        else if(in&&y>=minY)plants.add(p);
                    }
                }
            }
        }
        private void overhangColumn(int x,int z){
            int floor=rim.floor(x,z);if(floor==Integer.MAX_VALUE||built.test(x,z))return;
            int high=Math.min(maxY,w.getTopY(Heightmap.Type.WORLD_SURFACE,x,z));var m=new BlockPos.Mutable(x,0,z);
            boolean below=true; // o que há sob o bloco sendo lido: sólido?
            m.setY(floor);below=w.getBlockState(m).isSolidBlock(w,m);
            for(int y=floor+1;y<=high;y++){m.setY(y);var s=w.getBlockState(m);boolean solid=s.isSolidBlock(w,m);
                if(!below&&natural(s))overhangs.add(BlockPos.asLong(x,y,z));below=solid;}
        }
        private boolean anchored(long p){
            var at=BlockPos.fromLong(p);int x=at.getX(),z=at.getZ();
            if(!inBox(x,z)||built.test(x,z)||at.getY()<=trunkY)return true;
            long down=BlockPos.offset(p,Direction.DOWN);if(logs.contains(down))return false;
            var b=BlockPos.fromLong(down);var s=w.getBlockState(b);
            return (s.isSolidBlock(w,b)||s.isOf(Blocks.MANGROVE_ROOTS))&&!leafLike(s)&&!logLike(s);
        }
        private boolean close(BlockPos a){return near==null||near.test(a.getX(),a.getZ());}
        // F12: the floating logs and leaves are found in slices of SOLVE_BUDGET blocks a tick. Done in one go it was the
        // slowest tick of a city's finish (65 to 78 ms); the answer is the same, in the same order.
        private static final int SOLVE_BUDGET=20_000;
        private int solveStage,solveAt,solveDepth;private long[] logOrder,leafOrder;
        private final LongOpenHashSet standing=new LongOpenHashSet(),reached=new LongOpenHashSet();private final LongArrayFIFOQueue solveQueue=new LongArrayFIFOQueue();
        private LongArrayList frontier,nextFrontier;
        /** One slice of the solve; true once it is complete. */
        private boolean solveStep(){
            int budget=time()?SOLVE_BUDGET:0;
            switch(solveStage){
                case 0->{ // logs standing on firm ground (or in the town, or outside the box)
                    if(logOrder==null){logOrder=logs.toLongArray();solveAt=0;}
                    for(;solveAt<logOrder.length&&budget>0;solveAt++,budget--){long p=logOrder[solveAt];if(anchored(p)){standing.add(p);solveQueue.enqueue(p);}}
                    if(solveAt>=logOrder.length)solveStage++;
                }
                case 1->{ // ...hold every log joined to them
                    while(!solveQueue.isEmpty()&&budget>0){long p=solveQueue.dequeueLong();budget-=27;var a=BlockPos.fromLong(p);
                        for(int dx=-1;dx<=1;dx++)for(int dy=-1;dy<=1;dy++)for(int dz=-1;dz<=1;dz++){long q=BlockPos.asLong(a.getX()+dx,a.getY()+dy,a.getZ()+dz);if(logs.contains(q)&&standing.add(q))solveQueue.enqueue(q);}}
                    if(solveQueue.isEmpty()){solveStage++;solveAt=0;}
                }
                case 2->{ // the rest of the logs in the box are doomed
                    for(;solveAt<logOrder.length&&budget>0;solveAt++,budget--){long p=logOrder[solveAt];var a=BlockPos.fromLong(p);
                        if(!standing.contains(p)&&a.getY()>=minY&&inBox(a.getX(),a.getZ())&&close(a)){doomed.add(p);floatingLogs++;sample("log",a);}}
                    if(solveAt>=logOrder.length){solveStage++;frontier=new LongArrayList(standing);nextFrontier=new LongArrayList();solveAt=0;solveDepth=0;}
                }
                case 3->{ // leaves: six steps from a standing log, as leaf decay counts them
                    while(solveDepth<6&&budget>0){
                        if(frontier.isEmpty()){solveDepth=6;break;}
                        for(;solveAt<frontier.size()&&budget>0;solveAt++,budget-=6){long p=frontier.getLong(solveAt);
                            for(var d:Direction.values()){long q=BlockPos.offset(p,d);if((leaves.contains(q)||passable.contains(q))&&reached.add(q))nextFrontier.add(q);}}
                        if(solveAt>=frontier.size()){frontier=nextFrontier;nextFrontier=new LongArrayList();solveAt=0;solveDepth++;}
                    }
                    if(solveDepth>=6){solveStage++;leafOrder=leaves.toLongArray();solveAt=0;}
                }
                case 4->{
                    for(;solveAt<leafOrder.length&&budget>0;solveAt++,budget--){long p=leafOrder[solveAt];if(!reached.contains(p)&&close(BlockPos.fromLong(p))){doomed.add(p);floatingLeaves++;sample("leaf",BlockPos.fromLong(p));}}
                    if(solveAt>=leafOrder.length){solveStage++;logOrder=leafOrder=null;frontier=nextFrontier=null;}
                }
                default->{}
            }
            return solveStage>4;
        }
        private final LongOpenHashSet seen=new LongOpenHashSet(),held=new LongOpenHashSet();private int nextOverhang;private boolean floodsDone;
        /** Terra e rocha: um pedaço não mais largo que o limite de inundação que se apoia no nada. Cerca de 60 000 blocos examinados por tick. */
        private boolean floods(){
            int budget=60_000;
            for(;nextOverhang<overhangs.size()&&budget>0&&time();nextOverhang++){long start=overhangs.getLong(nextOverhang);if(seen.contains(start))continue;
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
            // Folhas e troncos vão primeiro; depois o que estava sobre eles, algumas passadas para trepadeiras penduradas em trepadeiras.
            for(int pass=0;pass<6;pass++){int changed=0;
                for(int i=0;i<plants.size();i++){long p=plants.getLong(i);if(p==Long.MIN_VALUE)continue;var b=BlockPos.fromLong(p);var s=w.getBlockState(b);
                    if(!plantLike(s)){plants.set(i,Long.MIN_VALUE);continue;}
                    if(s.canPlaceAt(w,b)||!close(b))continue;
                    // Metades de cima são julgadas pela de baixo.
                    if(s.contains(TallPlantBlock.HALF)&&s.get(TallPlantBlock.HALF)==net.minecraft.block.enums.DoubleBlockHalf.UPPER&&w.getBlockState(b.down()).isOf(s.getBlock()))continue;
                    if(remove){w.setBlockState(b,Blocks.AIR.getDefaultState(),FLAGS);plants.set(i,Long.MIN_VALUE);changed++;}
                    loosePlants++;sample("plant",b);}
                if(changed==0||!remove)break;}
        }
    }

    /** Mistura de superfície de um anel de terreno fora de uma cidade, para os logs e o QA: id do bloco -> colunas. */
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

    /** Colunas ao lado de uma coluna da rampa que ficaram como estavam: terra ali apoiada no nada é procurada acima do corte. */
    static ColumnFloor rimOf(Site s){
        return (wx,wz)->{int x=wx-s.cx,z=wz-s.cz;if(s.kind(x,z)!=NONE)return Integer.MAX_VALUE;int f=Integer.MAX_VALUE;
            for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++){byte k=s.kind(x+dx,z+dz);if(k==APRON||k==ROAD)f=Math.min(f,s.top(x+dx,z+dz));}
            return f;};
    }
    /** A limpeza depois de um job: a caixa do local, de logo abaixo do seu novo topo mais baixo até o bloco mais alto que ele limpou. */
    static Cleanup cleanupOf(ServerWorld w,Site s,ColumnTest alsoBuilt,CityRegion town){
        int low=Math.min(s.minTop,s.cy)-24,out=s.half+24;var builds=builtOf(w,town); // F11: +24 (was +12), a crown reaches past the wider apron
        ColumnTest built=(x,z)->s.kind(x-s.cx,z-s.cz)==TOWN||alsoBuilt.test(x,z)||builds.test(x,z);
        ColumnTest[] scope=new ColumnTest[1];
        var c=new Cleanup(w,s.id,true,s.cx-out,s.cx+out,s.cz-out,s.cz+out,low,w.getTopY()-1,built,
            (x,z)->scope[0].test(x,z)?s.cy-2:Integer.MAX_VALUE,FLOOD_JOB);
        // Só a até dez colunas de uma remodelada: uma vila ou ruína mais longe não é obra do corte.
        int n=s.n,R=10;boolean[] edited=new boolean[n*n],rows=new boolean[n*n],near=new boolean[n*n];
        for(int i=0;i<n*n;i++)edited[i]=s.kind[i]!=NONE;
        for(int a=0;a<n;a++){int last=-1000;for(int b=0;b<n;b++){if(edited[a*n+b])last=b;rows[a*n+b]=b-last<=R;}
            last=1000+n;for(int b=n-1;b>=0;b--){if(edited[a*n+b])last=b;rows[a*n+b]|=last-b<=R;}}
        for(int b=0;b<n;b++){int last=-1000;for(int a=0;a<n;a++){if(rows[a*n+b])last=a;near[a*n+b]=a-last<=R;}
            last=1000+n;for(int a=n-1;a>=0;a--){if(rows[a*n+b])last=a;near[a*n+b]|=last-a<=R;}}
        c.near=(x,z)->{int dx=x-s.cx,dz=z-s.cz;return s.inside(dx,dz)&&near[s.index(dx,dz)];};scope[0]=c.near;
        String key=s.id.endsWith("_outskirts")?s.id.substring(0,s.id.length()-10):s.id;
        CUTS.computeIfAbsent(key,k->new ArrayList<>());
        if(!s.id.endsWith("_outskirts"))CUTS.get(key).clear(); // uma (re)construção começa o registro de novo
        CUTS.get(key).add(c.near);
        return c;
    }
    /** QA: por cidade, onde seus jobs remodelaram o terreno (dez colunas em volta de cada remodelada), nesta sessão do servidor. */
    static final Map<String,List<ColumnTest>> CUTS=new HashMap<>();
    static ColumnTest cutOf(String town){var l=CUTS.get(town);if(l==null||l.isEmpty())return null;var copy=List.copyOf(l);return (x,z)->{for(var t:copy)if(t.test(x,z))return true;return false;};
    }
    static final int FLOOD_JOB=4096;
    /** As construções da própria cidade, seu cemitério e toda outra cidade ou santuário: os troncos ali ficam de pé, nada ali é removido. */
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
    /** A que distância uma coluna fica fora do piso nivelado de uma cidade, para cada tipo de cidade. */
    static Reach reachOf(CityRegion r){
        if(r.id().equals(CapitalCity.ID))return (x,z)->Math.hypot(Math.max(0,Math.abs(x)-CapitalCity.R),Math.max(0,Math.abs(z)-CapitalCity.R))-4;
        if(CityOutskirts.expanded(r))return CityOutskirts::outside;
        return (x,z)->Math.hypot(Math.max(0,Math.abs(x)-56),Math.max(0,Math.abs(z)-56))-8;
    }
    /**
     * A auditoria de QA (`/aetheria city terrain <id>`): conta, sem mexer em nada, o que fica pendurado no ar em volta de uma
     * cidade pronta - troncos, folhas naturais, terra e rocha, plantas soltas - mais os blocos naturais deixados no alto sobre a
     * própria cidade e o chão com que o terreno em volta está revestido agora. Retorna o número de coisas flutuando.
     */
    static int audit(ServerWorld w,CityRegion r){
        int reachOut=r.radius()+60;Reach reach=reachOf(r); // F11: the apron reaches further out
        var built=builtOf(w,r);
        var all=new Cleanup(w,r.id()+"/box",false,r.x()-reachOut,r.x()+reachOut,r.z()-reachOut,r.z()+reachOut,r.y()-24,w.getTopY()-1,built,(x,z)->r.y()-2,100_000);
        all.runAll();
        // O que conta: até dez colunas do terreno que os jobs desta cidade remodelaram (o resto da caixa é o mundo como foi gerado:
        // ruínas, vilas, árvores esquisitas). Antes de qualquer job rodar nesta sessão (ou com o código antigo) a caixa inteira conta.
        var cut=cutOf(r.id());
        var c=all;
        if(cut!=null){c=new Cleanup(w,r.id(),false,r.x()-reachOut,r.x()+reachOut,r.z()-reachOut,r.z()+reachOut,r.y()-24,w.getTopY()-1,built,(x,z)->r.y()-2,100_000);c.near=cut;c.runAll();}
        // Blocos naturais, troncos ou folhas naturais muito acima do piso da cidade (o corte antigo parava 40 blocos acima).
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

package com.aetheria.city;

import com.aetheria.Aetheria;
import net.minecraft.block.*;
import net.minecraft.block.entity.BannerBlockEntity;
import net.minecraft.block.entity.BannerPattern;
import net.minecraft.block.entity.BannerPatterns;
import net.minecraft.block.entity.HangingSignBlockEntity;
import net.minecraft.block.entity.LootableContainerBlockEntity;
import net.minecraft.block.enums.*;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.BannerPatternsComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.loot.LootTables;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.DyeColor;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Map;
import java.util.TreeMap;

/**
 * Os bairros habitados de uma cidade, assentados uma vez sobre toda cidade pronta (nova ou antiga): os gramados vazios entre os grandes
 * prédios se enchem de sobrados estreitos - térreo de pedra, andares de enxaimel avançando sobre a rua,
 * empenas íngremes, chaminés que fumegam, venezianas e floreiras, uma placa de loja sobre a porta e cômodos mobiliados em todo
 * andar. A muralha ganha torres redondas nos cantos e torres de portão, e as velhas bandeiras de lã viram estandartes de verdade com o
 * brasão da cidade. Cada casa é sorteada a partir de uma seed do seu lote, então a cidade sempre reconstrói as mesmas ruas.
 */
public final class CityQuarters {
    public static final int VERSION=3;
    private static final int FLAGS=Block.NOTIFY_LISTENERS|Block.SKIP_DROPS|Block.FORCE_STATE;
    private static final int MAX_HOUSES=22;

    /** Materiais de construção por cidade: embasamento, madeira, reboco, telhados (escadas, laje, bloco), pisos, marcenaria e cor. */
    record Style(Block base,Block baseAlt,Block frame,Block beam,Block[] plaster,Block[][] roofs,Block floor,Block trapdoor,
                         Block door,Block fence,Block chimney,DyeColor color,DyeColor trim,Block bed,Block carpet){}
    static Style style(String city){
        return switch(city){
            case "vidral"->new Style(Blocks.TUFF_BRICKS,Blocks.POLISHED_TUFF,Blocks.DARK_OAK_LOG,Blocks.STRIPPED_DARK_OAK_LOG,
                new Block[]{Blocks.CALCITE,Blocks.POLISHED_DIORITE,Blocks.SMOOTH_QUARTZ},
                new Block[][]{{Blocks.DEEPSLATE_TILE_STAIRS,Blocks.DEEPSLATE_TILE_SLAB,Blocks.DEEPSLATE_TILES},{Blocks.PURPUR_STAIRS,Blocks.PURPUR_SLAB,Blocks.PURPUR_BLOCK},{Blocks.DARK_OAK_STAIRS,Blocks.DARK_OAK_SLAB,Blocks.DARK_OAK_PLANKS}},
                Blocks.BIRCH_PLANKS,Blocks.DARK_OAK_TRAPDOOR,Blocks.DARK_OAK_DOOR,Blocks.DARK_OAK_FENCE,Blocks.TUFF_BRICKS,DyeColor.PURPLE,DyeColor.WHITE,Blocks.PURPLE_BED,Blocks.PURPLE_CARPET);
            case "forjaluto"->new Style(Blocks.POLISHED_BLACKSTONE_BRICKS,Blocks.CHISELED_POLISHED_BLACKSTONE,Blocks.DARK_OAK_LOG,Blocks.STRIPPED_DARK_OAK_LOG,
                new Block[]{Blocks.BRICKS,Blocks.PACKED_MUD,Blocks.MUD_BRICKS},
                new Block[][]{{Blocks.DEEPSLATE_TILE_STAIRS,Blocks.DEEPSLATE_TILE_SLAB,Blocks.DEEPSLATE_TILES},{Blocks.BLACKSTONE_STAIRS,Blocks.BLACKSTONE_SLAB,Blocks.BLACKSTONE},{Blocks.DEEPSLATE_BRICK_STAIRS,Blocks.DEEPSLATE_BRICK_SLAB,Blocks.DEEPSLATE_BRICKS}},
                Blocks.SPRUCE_PLANKS,Blocks.SPRUCE_TRAPDOOR,Blocks.SPRUCE_DOOR,Blocks.DARK_OAK_FENCE,Blocks.POLISHED_BLACKSTONE_BRICKS,DyeColor.ORANGE,DyeColor.BLACK,Blocks.ORANGE_BED,Blocks.ORANGE_CARPET);
            case "mare_vela"->new Style(Blocks.CUT_SANDSTONE,Blocks.CHISELED_SANDSTONE,Blocks.STRIPPED_SPRUCE_LOG,Blocks.STRIPPED_SPRUCE_LOG,
                new Block[]{Blocks.CALCITE,Blocks.SMOOTH_SANDSTONE,Blocks.WHITE_TERRACOTTA},
                new Block[][]{{Blocks.PRISMARINE_BRICK_STAIRS,Blocks.PRISMARINE_BRICK_SLAB,Blocks.PRISMARINE_BRICKS},{Blocks.DARK_PRISMARINE_STAIRS,Blocks.DARK_PRISMARINE_SLAB,Blocks.DARK_PRISMARINE},{Blocks.SPRUCE_STAIRS,Blocks.SPRUCE_SLAB,Blocks.SPRUCE_PLANKS}},
                Blocks.SPRUCE_PLANKS,Blocks.SPRUCE_TRAPDOOR,Blocks.SPRUCE_DOOR,Blocks.SPRUCE_FENCE,Blocks.STONE_BRICKS,DyeColor.CYAN,DyeColor.WHITE,Blocks.CYAN_BED,Blocks.CYAN_CARPET);
            default->new Style(Blocks.COBBLESTONE,Blocks.STONE_BRICKS,Blocks.DARK_OAK_LOG,Blocks.STRIPPED_DARK_OAK_LOG,
                new Block[]{Blocks.CALCITE,Blocks.MUD_BRICKS,Blocks.SMOOTH_SANDSTONE},
                new Block[][]{{Blocks.BRICK_STAIRS,Blocks.BRICK_SLAB,Blocks.BRICKS},{Blocks.SPRUCE_STAIRS,Blocks.SPRUCE_SLAB,Blocks.SPRUCE_PLANKS},{Blocks.DARK_OAK_STAIRS,Blocks.DARK_OAK_SLAB,Blocks.DARK_OAK_PLANKS}},
                Blocks.OAK_PLANKS,Blocks.SPRUCE_TRAPDOOR,Blocks.SPRUCE_DOOR,Blocks.SPRUCE_FENCE,Blocks.STONE_BRICKS,DyeColor.RED,DyeColor.YELLOW,Blocks.RED_BED,Blocks.RED_CARPET);
        };
    }

    /** Para que serve o térreo; as lojas penduram uma placa sobre a porta. */
    enum Trade{HOME(null),BAKERY("Padaria"),TAILOR("Alfaiataria"),APOTHECARY("Boticário"),TAVERN("Taberna"),COBBLER("Sapateiro"),CARPENTER("Carpintaria"),SCRIBE("Copista"),
        SMITHY("Ferraria"),POTTER("Olaria"),CHANDLER("Velaria"),BUTCHER("Açougue"),JEWELER("Joalheria");
        final String sign;Trade(String sign){this.sign=sign;}}
    private static final String[] TAVERNS={"do Javali","da Lua Torta","do Sino","da Âncora","do Corvo","da Brasa"};

    /** Assenta os bairros uma vez; também roda para cidades construídas antes de eles existirem. */
    public static void build(ServerWorld w,CityRegion r,CityBlueprint b){
        var st=style(r.id());
        boolean[][] taken=occupancy(w,r,b);
        var lots=lots(taken,CityLayout.of(w,r.id(),b),new Random(r.id().hashCode()*31L+7+CitySiting.salt()));
        int houses=0;
        for(var lot:lots){if(house(w,r,st,lot))houses++;}
        int towers=towers(w,r,st,b);
        // As torres construídas agora já vêm com as plataformas de vigia; as da muralha externa ganham as suas quando CityOutskirts as ergue.
        if(CityWorldState.get(w).outskirts.getOrDefault(r.id(),0)<CityOutskirts.VERSION)CityDefense.done(w,r.id());
        int banners=banners(w,r,st);
        CityWorldState.get(w).quarters.put(r.id(),VERSION);CityWorldState.get(w).markDirty();
        Aetheria.LOGGER.info("[City] quarters id={} houses={} towers={} banners={} openColumns={} refusedGround={} refusedBuilt={}",r.id(),houses,towers,banners,open,top(GROUND),top(BUILT));
    }

    /**
     * F11 item 6: {@link #build} spread over ticks - the survey a few rows at a time, then one house a tick, then the
     * towers and banners. Same draw and order as build, so the same town. Done in one tick it took 273-378 ms.
     */
    static final class Build {
        final ServerWorld w;final CityRegion r;final CityBlueprint b;final Style st;final boolean[][] t=new boolean[113][113];
        int x=-56,next,houses,tower,flagRow=-63,banners,waited;boolean loaded;List<Lot> lots;List<int[]> towers;final int[] lifts=new int[4];
        Build(ServerWorld w,CityRegion r,CityBlueprint b){this.w=w;this.r=r;this.b=b;this.st=style(r.id());GROUND.clear();BUILT.clear();open=0;}
        /** One slice; true once the quarters stand. */
        boolean step(){
            // The town's chunks are held and loaded by the ticket first. isChunkLoaded only says the ticket wants a chunk:
            // the first survey slice then read the town while it was still coming off the disk, and the server thread
            // loaded the rest itself (JFR, run jfr1: getBlockState > getChunk > ChunkSerializer.deserialize, 39-88 ms).
            // Waiting for each chunk to be whole, as CityRoads does, keeps that out of the tick.
            CityGenerator.holdSite(w,r.x(),r.z(),72);
            if(!loaded&&++waited<400){ // up to 20 s; then on regardless, as before
                for(int cx=(r.x()-64)>>4;cx<=(r.x()+64)>>4;cx++)for(int cz=(r.z()-64)>>4;cz<=(r.z()+64)>>4;cz++)
                    if(w.getChunkManager().getWorldChunk(cx,cz)==null)return false;
                loaded=true;return false;
            }
            loaded=true;
            if(lots==null){
                if(x<=56){
                    // QA only: where the first slice's time goes (it alone passed 60 ms in lift12), row by row.
                    boolean qa=Boolean.getBoolean("aetheria.isolatedQa")&&x==-56;long t0=System.nanoTime();var rows=qa?new StringBuilder():null;
                    if(qa){CityLayout.of(w,r.id(),b);rows.append("layout=").append((System.nanoTime()-t0)/100_000/10.0);}
                    for(int n=0;n<8&&x<=56;n++,x++){long a=System.nanoTime();surveyRow(w,r,b,t,x);if(qa)rows.append(' ').append((System.nanoTime()-a)/100_000/10.0);}
                    if(qa)Aetheria.LOGGER.info("[City] first survey slice id={} waitedTicks={} total={} ms parts={}",r.id(),waited,(System.nanoTime()-t0)/100_000/10.0,rows);
                    return false;}
                // The choice of lots on a tick of its own (with the last rows it reached 63-68 ms).
                var L=CityLayout.of(w,r.id(),b);var grid=settle(t,b,L);var before=Boolean.getBoolean("aetheria.isolatedQa")?copy(grid):null;
                lots=CityQuarters.lots(grid,L,new Random(r.id().hashCode()*31L+7+CitySiting.salt()));
                if(before!=null)dump(r.id(),before,L,lots);
                return false;
            }
            if(next<lots.size()){var l=lots.get(next++);int up=lift(w,r,l);lifts[up]++;if(house(w,r,st,l,null,up))houses++;return false;}
            // The towers too, one a tick (all twelve in one tick took 130-206 ms).
            if(towers==null)towers=CityDefense.innerTowers(b.wall().radius());
            if(tower<towers.size()){var q=towers.get(tower++);tower(w,r,st,q[0],q[1],q[2],q[3]);return false;}
            // The old flags become banners, 16 rows of the town a tick (the whole sweep took 60-110 ms).
            if(flagRow<=63){int to=Math.min(63,flagRow+15);banners+=banners(w,r,st,flagRow,to);flagRow=to+1;return false;}
            if(CityWorldState.get(w).outskirts.getOrDefault(r.id(),0)<CityOutskirts.VERSION)CityDefense.done(w,r.id());
            CityWorldState.get(w).quarters.put(r.id(),VERSION);CityWorldState.get(w).markDirty();
            Aetheria.LOGGER.info("[City] quarters id={} houses={} towers={} banners={} openColumns={} refusedGround={} refusedBuilt={} lotsFitting={} noVerge={} noPath={} lifts={}",r.id(),houses,tower,banners,open,top(GROUND),top(BUILT),fitting,noVerge,noPath,java.util.Arrays.toString(lifts));
            return true;
        }
        String stage(){return lots==null?"survey x="+x:next<lots.size()?"house "+next+"/"+lots.size():towers==null||tower<towers.size()?"tower "+tower:flagRow<=63?"flags x="+flagRow:"done";}
    }

    /** Mais sobrados nos gramados ainda livres dentro da muralha velha, sorteados como os primeiros (CityOutskirts os constrói um por tick). */
    static List<Lot> infill(ServerWorld w,CityRegion r,CityBlueprint b,int max){return lots(occupancy(w,r,b),CityLayout.of(w,r.id(),b),new Random(r.id().hashCode()*131L+29+CitySiting.salt()),max);}

    // ---------------------------------------------------------------- achando os lotes

    /** Colunas já usadas dentro das muralhas: prédios, jardins, a praça, as ruas e suas margens. */
    /** Por que colunas de gramado foram recusadas no último levantamento (registrado por build, para diagnóstico). */
    private static final Map<String,Integer> GROUND=new TreeMap<>(),BUILT=new TreeMap<>();private static int open;
    private static boolean[][] occupancy(ServerWorld w,CityRegion r,CityBlueprint b){
        GROUND.clear();BUILT.clear();open=0;
        var t=new boolean[113][113];
        for(int x=-56;x<=56;x++)surveyRow(w,r,b,t,x);
        return settle(t,b,CityLayout.of(w,r.id(),b));
    }
    /**
     * F11: the same survey spread over ticks, a few rows at a time (all 113 rows in one tick took up to 54 ms in the
     * outskirts' stage 5).
     */
    static final class InfillSurvey {
        final ServerWorld w;final CityRegion r;final CityBlueprint b;final boolean[][] t=new boolean[113][113];int x=-56;
        InfillSurvey(ServerWorld w,CityRegion r,CityBlueprint b){this.w=w;this.r=r;this.b=b;GROUND.clear();BUILT.clear();open=0;}
        /** Surveys up to `rows` rows; true when all are done. */
        boolean step(int rows){for(int n=0;n<rows&&x<=56;n++,x++)surveyRow(w,r,b,t,x);return x>56;}
        boolean done(){return x>56;}
        List<Lot> lots(int max){var L=CityLayout.of(w,r.id(),b);return CityQuarters.lots(settle(t,b,L),L,new Random(r.id().hashCode()*131L+29+CitySiting.salt()),max);}
    }
    private static void surveyRow(ServerWorld w,CityRegion r,CityBlueprint b,boolean[][] t,int x){
        var L=CityLayout.of(w,r.id(),b);
        for(int z=-56;z<=56;z++){
            boolean used=Math.abs(x)<=21&&Math.abs(z)<=21||L.dx(x,z)<=3||L.dz(x,z)<=3||Math.hypot(Math.max(0,Math.abs(x)-50),Math.max(0,Math.abs(z)-50))>3;
            if(!used){
                var ground=w.getBlockState(new BlockPos(r.x()+x,r.y(),r.z()+z));
                // Qualquer piso natural: gramados no interior, areia e cascalho no litoral (Maré-Vela).
                if(!ground.isIn(net.minecraft.registry.tag.BlockTags.DIRT)&&!ground.isIn(net.minecraft.registry.tag.BlockTags.SAND)&&!ground.isOf(Blocks.GRAVEL)){used=true;GROUND.merge(net.minecraft.registry.Registries.BLOCK.getId(ground.getBlock()).getPath(),1,Integer::sum);}
                else for(int y=1;y<=14&&!used;y++){var s=w.getBlockState(new BlockPos(r.x()+x,r.y()+y,r.z()+z));if(!s.isAir()&&!s.isReplaceable()){used=true;BUILT.merge(net.minecraft.registry.Registries.BLOCK.getId(s.getBlock()).getPath(),1,Integer::sum);}}
                if(!used)open++;
            }
            t[x+56][z+56]=used;
        }
    }

    private static boolean[][] settle(boolean[][] t,CityBlueprint b,CityLayout L){
        for(var res:b.residents())for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++)mark(t,res.x()+dx,res.z()+dz);
        // Mantém um beco de um bloco em volta de tudo o que já está de pé.
        var grown=new boolean[113][113];
        for(int x=0;x<113;x++)for(int z=0;z<113;z++)if(t[x][z])for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++){
            int a=x+dx,c=z+dz;if(a<0||c<0||a>=113||c>=113)continue;
            // As ruas não empurram o beco: as casas dão a frente direto para a margem.
            int wx=x-56,wz=z-56;if(L.dx(wx,wz)<=3||L.dz(wx,wz)<=3)continue;
            grown[a][c]=true;}
        for(int x=0;x<113;x++)for(int z=0;z<113;z++)t[x][z]|=grown[x][z];
        return t;
    }
    private static boolean[][] copy(boolean[][] t){var c=new boolean[t.length][];for(int i=0;i<t.length;i++)c[i]=t[i].clone();return c;}
    /**
     * Isolated QA only: the town's ground as the lots saw it, one character a column (x across, z down), into the run
     * folder: '#' taken, '.' free, '=' street band, and each lot drawn with a letter of its own.
     */
    private static void dump(String id,boolean[][] t,CityLayout L,List<Lot> lots){
        var g=new char[113][113];
        for(int x=0;x<113;x++)for(int z=0;z<113;z++)g[z][x]=L.dx(x-56,z-56)<=3||L.dz(x-56,z-56)<=3?'=':t[x][z]?'#':'.';
        for(int i=0;i<lots.size();i++){var l=lots.get(i);for(int x=l.x();x<l.x()+l.w();x++)for(int z=l.z();z<l.z()+l.d();z++)if(Math.abs(x)<=56&&Math.abs(z)<=56)g[z+56][x+56]=(char)('A'+i%26);}
        var sb=new StringBuilder();for(var row:g)sb.append(row).append('\n');
        try{java.nio.file.Files.writeString(java.nio.file.Path.of("city-lots-"+id+".txt"),sb);}catch(java.io.IOException e){Aetheria.LOGGER.warn("[City] lots dump failed",e);}
    }
    private static String top(Map<String,Integer> m){return m.entrySet().stream().sorted(Map.Entry.<String,Integer>comparingByValue().reversed()).limit(6).map(e->e.getKey()+"="+e.getValue()).toList().toString();}
    private static void mark(boolean[][] t,int x,int z){if(Math.abs(x)<=56&&Math.abs(z)<=56)t[x+56][z+56]=true;}
    private static boolean free(boolean[][] t,int x,int z){return Math.abs(x)<=56&&Math.abs(z)<=56&&!t[x+56][z+56];}

    /** Um lote de casa: canto relativo ao mundo, largura ao longo da rua (w) e profundidade (d), e o lado voltado para a rua. */
    record Lot(int x,int z,int w,int d,Direction front,int gap,long seed){}
    private static List<Lot> lots(boolean[][] t,CityLayout L,Random rnd){return lots(t,L,rnd,MAX_HOUSES);}
    /** Of the last choice of lots: squares that fit, those with no row in front on a verge, those whose path was blocked. */
    private static int fitting,noVerge,noPath;
    private static List<Lot> lots(boolean[][] t,CityLayout L,Random rnd,int max){
        var out=new ArrayList<Lot>();fitting=noVerge=noPath=0;
        // Casas estreitas de seis de largura por último: elas preenchem os gramados recortados de uma cidade litorânea (Maré-Vela: lagos, cais) onde nada mais largo cabe.
        int[][] sizes={{9,11},{9,10},{8,10},{9,9},{8,9},{7,9},{8,8},{7,8},{7,7},{6,9},{6,8},{6,7}};
        int[][] sum=taken(t);
        for(int[] size:sizes)for(int z=-56;z<=56;z++)for(int x=-56;x<=56;x++){
            if(out.size()>=max)return out;
            for(var f:new Direction[]{Direction.NORTH,Direction.SOUTH,Direction.WEST,Direction.EAST}){
                boolean alongX=f.getAxis()==Direction.Axis.Z;int lw=alongX?size[0]:size[1],ld=alongX?size[1]:size[0];
                if(!fits(sum,x,z,lw,ld))continue;
                fitting++;boolean verge=false;
                // A borda da frente fica sobre uma margem, ou alguns passos recuada com um caminho até ela (verificado livre e mantido livre).
                int gap=-1;
                for(int g=0;g<=6&&gap<0;g++){
                    // The row in front touches the verge and nowhere comes nearer the road. In a bowed street (CityLayout)
                    // the verge runs on a curve, so it is read along the whole front; on a straight one every column agrees.
                    int near=Integer.MAX_VALUE;
                    for(int k=0;k<(alongX?lw:ld);k++)near=Math.min(near,switch(f){
                        case NORTH->L.dz(x+k,z-1-g);case SOUTH->L.dz(x+k,z+ld+g);case WEST->L.dx(x-1-g,z+k);default->L.dx(x+lw+g,z+k);});
                    boolean fronts=near==3;
                    if(!fronts)continue;
                    verge=true;
                    boolean clear=true;int mid=alongX?x+lw/2:z+ld/2;
                    for(int k=0;k<g&&clear;k++){int px=switch(f){case WEST->x-1-k;case EAST->x+lw+k;default->mid;},pz=switch(f){case NORTH->z-1-k;case SOUTH->z+ld+k;default->mid;};
                        clear=free(t,px,pz);}
                    if(clear)gap=g;
                }
                if(gap<0){if(verge)noPath++;else noVerge++;continue;}
                out.add(new Lot(x,z,lw,ld,f,gap,rnd.nextLong()));
                for(int a=x-1;a<x+lw+1;a++)for(int c=z-1;c<z+ld+1;c++)mark(t,a,c);
                for(int k=0;k<gap+2;k++){int mid=alongX?x+lw/2:z+ld/2;
                    int px=switch(f){case WEST->x-1-k;case EAST->x+lw+k;default->mid;},pz=switch(f){case NORTH->z-1-k;case SOUTH->z+ld+k;default->mid;};
                    for(int s2=-1;s2<=1;s2++)mark(t,alongX?px+s2:px,alongX?pz:pz+s2);}
                sum=taken(t); // the lot and its path are taken now
                break;
            }
        }
        return out;
    }
    private static boolean fits(boolean[][] t,int x,int z,int w,int d){for(int a=x;a<x+w;a++)for(int c=z;c<z+d;c++)if(!free(t,a,c))return false;return true;}
    /**
     * F11: a summed-area table of the taken columns, so a lot is checked in four reads, not w*d (the old way took up to
     * 49 ms for the outskirts' 24 lots). sum[a][c] counts the taken columns with index below a and below c.
     */
    static int[][] taken(boolean[][] t){
        int n=t.length;var sum=new int[n+1][n+1];
        for(int a=0;a<n;a++)for(int c=0;c<n;c++)sum[a+1][c+1]=(t[a][c]?1:0)+sum[a][c+1]+sum[a+1][c]-sum[a][c];
        return sum;
    }
    /** As {@link #fits(boolean[][],int,int,int,int)}: every column inside the square and none taken. */
    static boolean fits(int[][] sum,int x,int z,int w,int d){
        int a0=x+56,c0=z+56,a1=a0+w,c1=c0+d,n=sum.length-1;
        if(a0<0||c0<0||a1>n||c1>n)return false;
        return sum[a1][c1]-sum[a0][c1]-sum[a1][c0]+sum[a0][c0]==0;
    }

    // ---------------------------------------------------------------- uma casa

    /** Referencial local de uma casa: lx corre ao longo da rua (da esquerda para a direita, visto dela), lz vai da parede da frente para os fundos, ly sobe a partir do piso. */
    static final class Frame{
        final ServerWorld w;final BlockPos origin;final BlockRotation rot;
        Frame(ServerWorld w,CityRegion r,Lot lot,int width,int depth){this(w,r,lot,width,depth,0);}
        /** `lift`: the floor stands that many blocks over the town's (a lot terraced into the old hillside). */
        Frame(ServerWorld w,CityRegion r,Lot lot,int width,int depth,int lift){
            this.w=w;rot=switch(lot.front()){case SOUTH->BlockRotation.CLOCKWISE_180;case EAST->BlockRotation.CLOCKWISE_90;case WEST->BlockRotation.COUNTERCLOCKWISE_90;default->BlockRotation.NONE;};
            var a=new BlockPos(0,0,0).rotate(rot);var c=new BlockPos(width-1,0,depth-1).rotate(rot);
            origin=new BlockPos(r.x()+lot.x()-Math.min(a.getX(),c.getX()),r.y()+lift,r.z()+lot.z()-Math.min(a.getZ(),c.getZ()));
        }
        BlockPos at(int x,int y,int z){return origin.add(new BlockPos(x,y,z).rotate(rot));}
        void set(int x,int y,int z,BlockState s){var p=at(x,y,z);var rs=s.rotate(rot);if(!w.getBlockState(p).equals(rs))w.setBlockState(p,rs,FLAGS);}
        void set(int x,int y,int z,Block b){set(x,y,z,b.getDefaultState());}
        BlockState get(int x,int y,int z){return w.getBlockState(at(x,y,z));}
        /** Direção no mundo de uma direção desenhada no referencial local. */
        Direction dir(Direction local){return rot.rotate(local);}
    }

    static boolean house(ServerWorld w,CityRegion r,Style st,Lot lot){return house(w,r,st,lot,null);}
    /** `forced` define o ofício do térreo (a estalagem dos arredores); null o sorteia pela seed do lote, como qualquer outra casa. */
    static boolean house(ServerWorld w,CityRegion r,Style st,Lot lot,Trade forced){return house(w,r,st,lot,forced,0);}
    /**
     * F11 item 2: how high a lot stands over the town floor. The town was levelled out of whatever the land was; where the
     * old ground (read from the world generator, nothing loaded) rose over the floor, the house keeps a third of that rise
     * as a terrace, up to three blocks and never more than the steps its path to the street has room for.
     */
    static int lift(ServerWorld w,CityRegion r,Lot lot){
        var gen=w.getChunkManager().getChunkGenerator();var noise=w.getChunkManager().getNoiseConfig();
        int ground=gen.getHeight(r.x()+lot.x()+lot.w()/2,r.z()+lot.z()+lot.d()/2,net.minecraft.world.Heightmap.Type.OCEAN_FLOOR_WG,w,noise)-1;
        int up=lift(ground-r.y(),lot.gap());
        if(Boolean.getBoolean("aetheria.isolatedQa"))Aetheria.LOGGER.info("[City] lift id={} lot={},{} gap={} rise={} lift={}",r.id(),lot.x(),lot.z(),lot.gap(),ground-r.y(),up);
        return up;
    }
    /**
     * A lot fronting the verge (no path) still takes up to two blocks: its front row holds the steps, one straight up to
     * the door for a single block, two climbing along the row (beside the door, then onto the sill) for two.
     */
    static int lift(int rise,int gap){return Math.max(0,Math.min(maxLift(gap),rise/3));}
    static int maxLift(int gap){return gap==0?2:Math.min(3,gap);}
    static boolean house(ServerWorld w,CityRegion r,Style st,Lot lot,Trade forced,int lift){
        var rnd=new Random(lot.seed());
        int W=lot.front().getAxis()==Direction.Axis.Z?lot.w():lot.d(),D=lot.front().getAxis()==Direction.Axis.Z?lot.d():lot.w();
        var f=new Frame(w,r,lot,W,D,lift);
        int body=D-1;                            // a última fileira fica para a chaminé
        int floors=W>=8&&rnd.nextInt(3)>0?3:2;
        boolean jetty=rnd.nextInt(4)>0;
        var plaster=st.plaster()[rnd.nextInt(st.plaster().length)];
        var roof=st.roofs()[rnd.nextInt(st.roofs().length)];
        // Sorteado entre os oito primeiros para que as casas de cidades construídas antes dos ofícios novos mantenham suas lojas antigas.
        var trade=Trade.values()[rnd.nextInt(8)];if(lot.seed()%3==0)trade=Trade.values()[8+(int)Math.floorMod(lot.seed()>>>8,5)];if(forced!=null)trade=forced;
        int top=floors*4;                       // o piso do sótão
        int door=W/2;
        // F11 item 4: the facade's own draws, from a stream of their own so the rest of the house comes out as before.
        var face=new Random(lot.seed()*0x5DEECE66DL+11);
        int bay=face.nextInt(3)==0?2:3;          // close studding on a third of the houses, wide bays on the rest
        boolean balcony=!jetty&&floors>1&&W>=8&&face.nextInt(3)==0;
        boolean ivy=face.nextInt(3)==0;

        // Limpa o lote (e o espaço aéreo do balanço e do beiral do telhado).
        for(int x=-1;x<=W;x++)for(int z=-2;z<=D;z++)for(int y=1;y<=top+W/2+4;y++){
            var s=f.get(x,y,z);if(!s.isAir()&&(s.isReplaceable()||s.isIn(net.minecraft.registry.tag.BlockTags.LEAVES)||z>=0&&x>=0&&x<W&&z<D))f.set(x,y,z,Blocks.AIR);}

        // A terraced lot: a stone retaining wall round a dirt fill under the house and the front step row.
        if(lift>0)for(int x=0;x<W;x++)for(int z=-1;z<D;z++)for(int y=-lift;y<=(z<0?0:-1);y++){
            boolean edge=x==0||x==W-1||z==-1||z==D-1;
            f.set(x,y,z,!edge?Blocks.DIRT:y==0||y==-1&&z>=0?st.baseAlt():st.base());
        }
        // Térreo: paredes de embasamento de pedra, piso de tábuas.
        for(int x=0;x<W;x++)for(int z=0;z<body;z++){
            boolean edge=x==0||x==W-1||z==0||z==body-1;
            f.set(x,0,z,edge?st.base():st.floor());
            for(int y=-3;y<0;y++)if(f.get(x,y,z).isReplaceable())f.set(x,y,z,Blocks.DIRT);
            if(!edge)continue;
            boolean corner=(x==0||x==W-1)&&(z==0||z==body-1);
            for(int y=1;y<=3;y++)f.set(x,y,z,corner?st.baseAlt():st.base());
        }
        // Andares de cima: enxaimel por fora, reboco entre as vigas, e a frente um bloco sobre a rua quando em balanço.
        for(int s=1;s<floors;s++){
            int y0=s*4,front=jetty?-1:0;
            for(int x=0;x<W;x++)for(int z=front;z<body;z++){
                boolean edge=x==0||x==W-1||z==front||z==body-1;
                // Faixa do piso: vigas horizontais em volta da borda, tábuas por dentro.
                f.set(x,y0,z,edge?beam(st,z==front||z==body-1?Direction.Axis.X:Direction.Axis.Z):st.floor().getDefaultState());
                if(!edge)continue;
                boolean corner=(x==0||x==W-1)&&(z==front||z==body-1);
                boolean post=corner||(z==front||z==body-1)&&(x%bay==0)||(x==0||x==W-1)&&(z-front)%bay==0;
                for(int y=y0+1;y<=y0+3;y++)f.set(x,y,z,post?st.frame().getDefaultState():plaster.getDefaultState());
            }
            if(jetty)for(int x=0;x<W;x+=3){ // mísulas sob o andar em balanço
                f.set(x,y0-1,-1,Blocks.SPRUCE_STAIRS.getDefaultState().with(StairsBlock.FACING,Direction.SOUTH).with(StairsBlock.HALF,BlockHalf.TOP));}
            if(jetty)f.set(W-1,y0-1,-1,Blocks.SPRUCE_STAIRS.getDefaultState().with(StairsBlock.FACING,Direction.SOUTH).with(StairsBlock.HALF,BlockHalf.TOP));
        }
        // Piso do sótão.
        int front=floors>1&&jetty?-1:0;
        for(int x=0;x<W;x++)for(int z=front;z<body;z++)f.set(x,top,z,(x==0||x==W-1||z==front||z==body-1)?beam(st,Direction.Axis.X):st.floor().getDefaultState());

        // Porta, degrau e lâmpada.
        f.set(door,1,0,st.door().getDefaultState().with(DoorBlock.FACING,Direction.NORTH).with(DoorBlock.HALF,DoubleBlockHalf.LOWER).with(DoorBlock.HINGE,DoorHinge.LEFT));
        f.set(door,2,0,st.door().getDefaultState().with(DoorBlock.FACING,Direction.NORTH).with(DoorBlock.HALF,DoubleBlockHalf.UPPER).with(DoorBlock.HINGE,DoorHinge.LEFT));
        f.set(door,3,0,st.baseAlt());
        for(int x=door-1;x<=door+1;x++){f.set(x,1,-1,Blocks.AIR);f.set(x,1,-2,Blocks.AIR);}
        f.set(door,0,-1,Blocks.POLISHED_ANDESITE);
        // Um caminho até a rua para as casas recuadas.
        for(int k=2;k<=lot.gap()+1;k++){
            // Down a terrace, a flight of steps (on a stone footing) until the path meets the street's level.
            if(k<=lift){int y=1-k;for(int d=-lift;d<y;d++)f.set(door,d,-k,st.base());
                f.set(door,y,-k,Blocks.STONE_BRICK_STAIRS.getDefaultState().with(StairsBlock.FACING,Direction.SOUTH));for(int u=y+1;u<=y+2;u++)f.set(door,u,-k,Blocks.AIR);continue;}
            f.set(door,-lift,-k,k%3==0?Blocks.COBBLESTONE:Blocks.DIRT_PATH);for(int y=1-lift;y<=2-lift;y++)f.set(door,y,-k,Blocks.AIR);}
        if(lift==1&&lot.gap()==0)f.set(door,0,-1,Blocks.STONE_BRICK_STAIRS.getDefaultState().with(StairsBlock.FACING,Direction.SOUTH));
        if(lift==2&&lot.gap()==0){
            // Two blocks over the verge and no path: the flight runs along the front row, up from the verge beside the
            // door and then sideways onto the sill, so the facade stays as it is.
            f.set(door-1,-1,-1,Blocks.STONE_BRICK_STAIRS.getDefaultState().with(StairsBlock.FACING,Direction.SOUTH));
            f.set(door-1,0,-1,Blocks.AIR);
            f.set(door,0,-1,Blocks.STONE_BRICK_STAIRS.getDefaultState().with(StairsBlock.FACING,Direction.EAST));
        }
        f.set(door,1,-1,Blocks.AIR);
        if(jetty&&floors>1)f.set(door+1,3,-1,Blocks.LANTERN.getDefaultState().with(LanternBlock.HANGING,true));
        else{f.set(door+1,3,-1,Blocks.SPRUCE_TRAPDOOR.getDefaultState().with(TrapdoorBlock.HALF,BlockHalf.TOP));f.set(door+1,2,-1,Blocks.LANTERN.getDefaultState().with(LanternBlock.HANGING,true));}

        // Janelas: frente, laterais e fundos, em todo andar; venezianas e floreiras na frente.
        for(int s=0;s<floors;s++){
            int y=s*4+2,fz=s>0&&jetty?-1:0;
            if(s==0){
                boolean shop=trade!=Trade.HOME;
                // Detalhe em arco de pedra no térreo sobre a porta da loja e toldo listrado da cidade sobre as vitrines.
                if(shop&&W>=7){
                    f.set(door-1,3,0,st.baseAlt());f.set(door+1,3,0,st.baseAlt());
                    if(!jetty){
                        for(int x=1;x<W-1;x++){
                            if(x==door-1||x==door+1)continue; // deixa livres a lanterna e a placa pendurada
                            f.set(x,3,-1,wool((x&1)==0?st.color():st.trim()));
                        }
                    }
                }
                for(int x:new int[]{door-2,door+2}){
                    if(x<1||x>W-2)continue;
                    f.set(x,y,fz,pane(true));if(shop)f.set(x,y-1,fz,pane(true));
                    if(!shop){
                        if(x-1>=0&&Math.abs(x-1-door)>1)f.set(x-1,y,fz-1,shutter(st));
                        if(x+1<W&&Math.abs(x+1-door)>1)f.set(x+1,y,fz-1,shutter(st));
                        if((lot.seed()&1)==0)f.set(x,y-1,fz-1,st.trapdoor().getDefaultState().with(TrapdoorBlock.HALF,BlockHalf.TOP));
                    }
                }
            }else for(int x=1;x+1<W;x+=3){
                // Um par de janelas de batente em cada vão do enxaimel, uma floreira embaixo e uma marquise nos vãos mais largos.
                boolean pair=x+1<W-1;
                f.set(x,y,fz,pane(true));if(pair)f.set(x+1,y,fz,pane(true));
                for(int k=0;k<(pair?2:1);k++){
                    if(balcony&&s==1)continue; // the balcony's rail stands there instead
                    f.set(x+k,y-1,fz-1,st.trapdoor().getDefaultState().with(TrapdoorBlock.HALF,BlockHalf.TOP));
                    f.set(x+k,y,fz-1,pot(rnd));
                    if(W>=8&&(lot.seed()&3)==1&&s==1)f.set(x+k,y+1,fz-1,Blocks.SPRUCE_STAIRS.getDefaultState().with(StairsBlock.FACING,Direction.SOUTH).with(StairsBlock.HALF,BlockHalf.TOP));
                }
            }
            for(int z=fz+2;z<body-1;z+=3){f.set(0,y,z,pane(false));f.set(W-1,y,z,pane(false));}
            f.set(W/2,y,body-1,pane(true));
        }

        if(balcony){
            // A plank balcony along the first storey, on beams, with a rail; a glazed door opens onto it over the entrance.
            var fence=st.fence().getDefaultState();
            for(int x=0;x<W;x++){
                f.set(x,4,-1,Blocks.SPRUCE_SLAB.getDefaultState().with(SlabBlock.TYPE,SlabType.TOP));
                f.set(x,5,-1,fence.with(FenceBlock.EAST,x<W-1).with(FenceBlock.WEST,x>0));
            }
            for(int x:new int[]{0,W-1})f.set(x,3,-1,Blocks.SPRUCE_STAIRS.getDefaultState().with(StairsBlock.FACING,Direction.SOUTH).with(StairsBlock.HALF,BlockHalf.TOP));
            f.set(door,5,-1,Blocks.AIR);f.set(door,5,0,st.door().getDefaultState().with(DoorBlock.FACING,Direction.NORTH).with(DoorBlock.HALF,DoubleBlockHalf.LOWER).with(DoorBlock.HINGE,DoorHinge.RIGHT));
            f.set(door,6,0,st.door().getDefaultState().with(DoorBlock.FACING,Direction.NORTH).with(DoorBlock.HALF,DoubleBlockHalf.UPPER).with(DoorBlock.HINGE,DoorHinge.RIGHT));
            f.set(door-1,5,-1,fence.with(FenceBlock.WEST,door-1>0));f.set(door+1,5,-1,fence.with(FenceBlock.EAST,door+1<W-1));
            if(door-1>=0)f.set(door-1,6,-1,pot(rnd));
        }
        if(ivy){
            // Ivy up one side wall from the ground, ragged at the top.
            int side=face.nextBoolean()?0:W-1,out=side==0?-1:W;var hang=side==0?VineBlock.EAST:VineBlock.WEST;
            for(int z=0;z<body;z++){int h=2+face.nextInt(Math.max(2,floors*4-2));
                // Only up a face it can cling to: a window pane stops it (the vine would hang loose).
                var vine=Blocks.VINE.getDefaultState().with(hang,true);
                for(int y=1;y<=h;y++){if(!f.get(out,y,z).isAir()||!vine.rotate(f.rot).canPlaceAt(w,f.at(out,y,z)))break;f.set(out,y,z,vine);}}
        }
        // Telhado: uma empena íngreme; a cumeeira vai da rua para os fundos nas casas estreitas e acompanha a rua nas largas.
        boolean ridgeBack=W<=9;
        gable(f,st,roof,plaster,W,body,front,top,ridgeBack);

        // Chaminé contra a parede dos fundos, fumegando acima da cumeeira com um capelo arrumado de alçapão.
        int cx=rnd.nextBoolean()?1:W-2,peak=top+(ridgeBack?(W+1)/2:(body-front+1)/2)+2;
        for(int y=0;y<=peak;y++)f.set(cx,y,body,st.chimney());
        f.set(cx,peak+1,body,Blocks.CAMPFIRE.getDefaultState().with(CampfireBlock.LIT,true).with(CampfireBlock.SIGNAL_FIRE,false));
        for(var d:Direction.Type.HORIZONTAL){
            int tx=cx+d.getOffsetX(),tz=body+d.getOffsetZ();
            if(f.get(tx,peak+1,tz).isAir())f.set(tx,peak+1,tz,st.trapdoor().getDefaultState().with(TrapdoorBlock.FACING,d).with(TrapdoorBlock.OPEN,true));
        }

        interior(f,st,trade,rnd,W,body,floors,jetty,top);
        sign(f,st,trade,rnd,door,jetty&&floors>1);
        return true;
    }
    /** Uma vidraça ligada à parede dos dois lados (paredes da frente e dos fundos correm ao longo de x, as laterais ao longo de z). */
    static BlockState pane(boolean alongX){
        return Blocks.GLASS_PANE.getDefaultState().with(PaneBlock.EAST,alongX).with(PaneBlock.WEST,alongX).with(PaneBlock.NORTH,!alongX).with(PaneBlock.SOUTH,!alongX);
    }
    private static BlockState beam(Style st,Direction.Axis axis){var s=st.beam().getDefaultState();return s.contains(PillarBlock.AXIS)?s.with(PillarBlock.AXIS,axis):s;}
    private static BlockState shutter(Style st){return st.trapdoor().getDefaultState().with(TrapdoorBlock.FACING,Direction.NORTH).with(TrapdoorBlock.OPEN,true);}
    static BlockState pot(Random rnd){
        Block[] pots={Blocks.POTTED_POPPY,Blocks.POTTED_RED_TULIP,Blocks.POTTED_CORNFLOWER,Blocks.POTTED_AZURE_BLUET,Blocks.POTTED_FERN,Blocks.POTTED_ALLIUM,Blocks.POTTED_DANDELION,Blocks.POTTED_OXEYE_DAISY};
        return pots[rnd.nextInt(pots.length)].getDefaultState();
    }

    /** Telhado de duas águas sobre a casa com beiral de um bloco; as empenas são de enxaimel e têm uma janela de sótão. */
    private static void gable(Frame f,Style st,Block[] roof,Block plaster,int W,int body,int front,int top,boolean ridgeBack){
        var stairs=roof[0].getDefaultState();var slab=roof[1].getDefaultState();var full=roof[2].getDefaultState();
        int span=ridgeBack?W:body-front,half=(span+1)/2;
        for(int i=0;i<=half;i++){
            int y=top+i;
            if(ridgeBack){
                int l=-1+i,rr=W-i;
                for(int z=front-1;z<=body;z++){
                    if(l<rr){f.set(l,y,z,stairs.with(StairsBlock.FACING,Direction.EAST));f.set(rr,y,z,stairs.with(StairsBlock.FACING,Direction.WEST));}
                    else if(l==rr){f.set(l,y,z,full);f.set(l,y+1,z,slab);}
                    else if(l==rr+1)continue;
                    // Preenche as empenas e o espaço sob a inclinação.
                    if(z==front||z==body-1)for(int x=Math.max(0,l+1);x<=Math.min(W-1,rr-1);x++)f.set(x,y,z,x==W/2?st.frame().getDefaultState():plaster.getDefaultState());
                }
            }else{
                int a=front-1+i,b=body-i;
                for(int x=-1;x<=W;x++){
                    if(a<b){f.set(x,y,a,stairs.with(StairsBlock.FACING,Direction.SOUTH));f.set(x,y,b,stairs.with(StairsBlock.FACING,Direction.NORTH));}
                    else if(a==b){f.set(x,y,a,full);f.set(x,y+1,a,slab);}
                    if(x==0||x==W-1)for(int z=Math.max(front,a+1);z<=Math.min(body-1,b-1);z++)f.set(x,y,z,z==(front+body-1)/2?st.frame().getDefaultState():plaster.getDefaultState());
                }
            }
        }
        // Janelas de sótão nas empenas.
        int y=top+2;
        if(ridgeBack){f.set(W/2-1,y,front,pane(true));f.set(W/2+1,y,front,pane(true));f.set(W/2,y,body-1,pane(true));}
        else{int mz=(front+body-1)/2;f.set(0,y,mz-1,pane(false));f.set(W-1,y,mz+1,pane(false));}
    }

    /** Cômodos: o ofício (ou a cozinha da família) embaixo, quartos em cima, um depósito no sótão; uma escada os liga. */
    private static void interior(Frame f,Style st,Trade trade,Random rnd,int W,int body,int floors,boolean jetty,int top){
        int lx=W-2,lz=body-2;
        for(int y=1;y<top;y++)f.set(lx,y,lz,Blocks.LADDER.getDefaultState().with(LadderBlock.FACING,Direction.NORTH));
        for(int s=1;s<=floors;s++)f.set(lx,s*4,lz,Blocks.LADDER.getDefaultState().with(LadderBlock.FACING,Direction.NORTH));
        f.set(lx,top+1,lz,Blocks.AIR);
        int cx=W/2;
        // Lâmpadas pendem de todos os tetos.
        for(int s=0;s<floors;s++)f.set(cx,s*4+3,body/2,Blocks.LANTERN.getDefaultState().with(LanternBlock.HANGING,true));
        f.set(cx,top+1,body/2,Blocks.LANTERN);

        // Térreo.
        var back=Direction.NORTH;
        int tz=Math.max(3,body/2);   // os móveis encostados na parede dos fundos ficam virados para o cômodo
        switch(trade){
            case BAKERY->{f.set(1,1,body-2,Blocks.SMOKER.getDefaultState().with(AbstractFurnaceBlock.FACING,back));f.set(2,1,body-2,Blocks.SMOKER.getDefaultState().with(AbstractFurnaceBlock.FACING,back));
                f.set(3,1,body-2,Blocks.HAY_BLOCK);f.set(1,1,2,Blocks.BARREL.getDefaultState().with(BarrelBlock.FACING,Direction.UP));table(f,cx,tz,Blocks.CAKE.getDefaultState());}
            case TAILOR->{f.set(1,1,body-2,Blocks.LOOM.getDefaultState().with(LoomBlock.FACING,back));f.set(2,1,body-2,wool(st.color()));f.set(2,2,body-2,wool(st.trim()));f.set(1,1,2,wool(DyeColor.WHITE));table(f,cx,tz,Blocks.WHITE_CARPET.getDefaultState());}
            case APOTHECARY->{f.set(1,1,body-2,Blocks.BREWING_STAND);f.set(2,1,body-2,Blocks.WATER_CAULDRON.getDefaultState().with(LeveledCauldronBlock.LEVEL,3));f.set(1,1,2,Blocks.BOOKSHELF);f.set(1,2,2,Blocks.POTTED_BROWN_MUSHROOM);table(f,cx,tz,Blocks.POTTED_RED_MUSHROOM.getDefaultState());}
            case TAVERN->{for(int z=2;z<body-1;z+=2)f.set(1,1,z,Blocks.BARREL.getDefaultState().with(BarrelBlock.FACING,Direction.EAST));table(f,cx,tz,Blocks.CANDLE.getDefaultState().with(CandleBlock.LIT,false));}
            case COBBLER->{f.set(1,1,body-2,Blocks.SMITHING_TABLE);f.set(2,1,body-2,Blocks.BARREL.getDefaultState().with(BarrelBlock.FACING,Direction.UP));f.set(1,1,2,Blocks.BROWN_WOOL);table(f,cx,tz,Blocks.BROWN_CARPET.getDefaultState());}
            case CARPENTER->{f.set(1,1,body-2,Blocks.CRAFTING_TABLE);f.set(2,1,body-2,Blocks.STONECUTTER);f.set(1,1,2,Blocks.STRIPPED_OAK_LOG);f.set(1,2,2,Blocks.OAK_SLAB);table(f,cx,tz,Blocks.AIR.getDefaultState());}
            case SCRIBE->{f.set(1,1,body-2,Blocks.LECTERN.getDefaultState().with(LecternBlock.FACING,back));f.set(2,1,body-2,Blocks.BOOKSHELF);f.set(2,2,body-2,Blocks.BOOKSHELF);f.set(1,1,2,Blocks.CARTOGRAPHY_TABLE);table(f,cx,tz,Blocks.CANDLE.getDefaultState().with(CandleBlock.LIT,false));}
            case SMITHY->{f.set(1,1,body-2,Blocks.ANVIL);f.set(2,1,body-2,Blocks.BLAST_FURNACE.getDefaultState().with(AbstractFurnaceBlock.FACING,back));f.set(1,1,2,Blocks.GRINDSTONE);table(f,cx,tz,Blocks.AIR.getDefaultState());}
            case POTTER->{f.set(1,1,body-2,Blocks.FURNACE.getDefaultState().with(AbstractFurnaceBlock.FACING,back));f.set(2,1,body-2,Blocks.CLAY);f.set(1,1,2,Blocks.DECORATED_POT);f.set(1,2,2,Blocks.FLOWER_POT);table(f,cx,tz,Blocks.DECORATED_POT.getDefaultState());}
            case CHANDLER->{f.set(1,1,body-2,Blocks.CAULDRON);f.set(2,1,body-2,Blocks.BEEHIVE);f.set(1,1,2,Blocks.BARREL.getDefaultState().with(BarrelBlock.FACING,Direction.UP));table(f,cx,tz,Blocks.CANDLE.getDefaultState().with(CandleBlock.CANDLES,3));}
            case BUTCHER->{f.set(1,1,body-2,Blocks.SMOKER.getDefaultState().with(AbstractFurnaceBlock.FACING,back));f.set(2,1,body-2,Blocks.BARREL.getDefaultState().with(BarrelBlock.FACING,Direction.UP));f.set(1,1,2,Blocks.HAY_BLOCK);table(f,cx,tz,Blocks.AIR.getDefaultState());}
            case JEWELER->{f.set(1,1,body-2,Blocks.CARTOGRAPHY_TABLE);f.set(2,1,body-2,Blocks.CHEST.getDefaultState().with(ChestBlock.FACING,Direction.SOUTH));f.set(1,1,2,Blocks.GLASS);f.set(1,2,2,Blocks.AMETHYST_CLUSTER);table(f,cx,tz,Blocks.AMETHYST_CLUSTER.getDefaultState());}
            default->{f.set(1,1,body-2,Blocks.FURNACE.getDefaultState().with(AbstractFurnaceBlock.FACING,back));f.set(2,1,body-2,Blocks.CRAFTING_TABLE);f.set(1,1,2,Blocks.BARREL.getDefaultState().with(BarrelBlock.FACING,Direction.UP));table(f,cx,tz,Blocks.FLOWER_POT.getDefaultState());}
        }
        // Andares de cima: uma cama, um baú com alguns pertences, prateleiras e um tapete.
        for(int s=1;s<floors;s++){
            int y=s*4+1,fz=jetty?0:1;
            f.set(1,y,body-2,st.bed().getDefaultState().with(BedBlock.FACING,Direction.SOUTH).with(BedBlock.PART,BedPart.HEAD));
            f.set(1,y,body-3,st.bed().getDefaultState().with(BedBlock.FACING,Direction.SOUTH).with(BedBlock.PART,BedPart.FOOT));
            f.set(2,y,body-2,Blocks.CHEST.getDefaultState().with(ChestBlock.FACING,Direction.NORTH));
            if(s==1&&f.w.getBlockEntity(f.at(2,y,body-2)) instanceof LootableContainerBlockEntity c)c.setLootTable(LootTables.VILLAGE_PLAINS_CHEST,f.w.random.nextLong());
            f.set(W-2,y,fz+1,Blocks.BOOKSHELF);
            if(W>=8)f.set(W-3,y,fz+1,s%2==0?Blocks.LECTERN.getDefaultState().with(LecternBlock.FACING,Direction.SOUTH):Blocks.BARREL.getDefaultState().with(BarrelBlock.FACING,Direction.UP));
            for(int x=2;x<=Math.min(W-3,4);x++)for(int z=fz+2;z<=Math.min(body-3,fz+3);z++)if(f.get(x,y,z).isAir())f.set(x,y,z,st.carpet());
        }
        // Sótão: sacos e caixotes.
        f.set(1,top+1,body-2,Blocks.HAY_BLOCK);f.set(2,top+1,body-2,Blocks.BARREL.getDefaultState().with(BarrelBlock.FACING,Direction.UP));
        if(rnd.nextBoolean())f.set(1,top+1,body-3,Blocks.COMPOSTER);
    }
    static BlockState wool(DyeColor c){Block b=switch(c){case RED->Blocks.RED_WOOL;case PURPLE->Blocks.PURPLE_WOOL;case ORANGE->Blocks.ORANGE_WOOL;case CYAN->Blocks.CYAN_WOOL;case YELLOW->Blocks.YELLOW_WOOL;case BLACK->Blocks.BLACK_WOOL;default->Blocks.WHITE_WOOL;};return b.getDefaultState();}
    /** Uma mesinha (poste de cerca com tampo de placa de pressão) com duas cadeiras, e algo em cima quando há espaço. */
    static void table(Frame f,int x,int z,BlockState on){
        f.set(x,1,z,Blocks.OAK_FENCE);f.set(x,2,z,on.isAir()?Blocks.OAK_PRESSURE_PLATE.getDefaultState():on);
        f.set(x-1,1,z,Blocks.OAK_STAIRS.getDefaultState().with(StairsBlock.FACING,Direction.WEST));
        f.set(x+1,1,z,Blocks.OAK_STAIRS.getDefaultState().with(StairsBlock.FACING,Direction.EAST));
    }

    /** Uma placa pendurada num suporte de ferro ao lado da porta dá o nome da loja; as moradias não têm. */
    private static void sign(Frame f,Style st,Trade trade,Random rnd,int door,boolean jetty){
        if(trade.sign==null)return;
        String name=trade==Trade.TAVERN?trade.sign+" "+TAVERNS[rnd.nextInt(TAVERNS.length)]:trade.sign;
        int x=door-1;var state=Blocks.SPRUCE_WALL_HANGING_SIGN.getDefaultState().with(WallHangingSignBlock.FACING,Direction.EAST);
        f.set(x,3,-1,state);
        if(f.w.getBlockEntity(f.at(x,3,-1)) instanceof HangingSignBlockEntity be){
            String[] words=name.split(" ",2);
            var text=be.getFrontText().withMessage(1,Text.literal(words[0]));if(words.length>1)text=text.withMessage(2,Text.literal(words[1]));
            be.setText(text,true);be.setText(text,false);be.setWaxed(true);be.markDirty();
        }
    }

    // ---------------------------------------------------------------- a muralha

    /** Torres redondas nos quatro cantos da muralha e um par de torres em cada portão. */
    private static int towers(ServerWorld w,CityRegion r,Style st,CityBlueprint b){
        int n=0;
        for(var t:CityDefense.innerTowers(b.wall().radius())){tower(w,r,st,t[0],t[1],t[2],t[3]);n++;}
        return n;
    }
    static void tower(ServerWorld w,CityRegion r,Style st,int cx,int cz,int rad,int height){
        var roof=st.roofs()[0];
        var in=CityDefense.inward(cx,cz);var ladder=CityDefense.ladderSide(in);
        for(int dx=-rad-1;dx<=rad+1;dx++)for(int dz=-rad-1;dz<=rad+1;dz++){
            double d=Math.hypot(dx,dz);if(d>rad+.5)continue;
            boolean shell=d>rad-.5,ladderWall=dx==ladder.getOffsetX()*rad&&dz==ladder.getOffsetZ()*rad;
            for(int y=0;y<=height;y++){
                var p=new BlockPos(r.x()+cx+dx,r.y()+y,r.z()+cz+dz);
                if(y==0)put(w,p,Blocks.DEEPSLATE_BRICKS);
                else if(shell)put(w,p,(y%4==2&&(dx==0||dz==0)&&!ladderWall)?Blocks.AIR:(y+dx+dz)%5==0?Blocks.CRACKED_DEEPSLATE_BRICKS:Blocks.DEEPSLATE_BRICKS);
                else put(w,p,y==height?Blocks.SPRUCE_PLANKS:Blocks.AIR);
            }
            // Fundações até o chão fora do piso da cidade.
            for(int y=-1;y>=-12;y--){var p=new BlockPos(r.x()+cx+dx,r.y()+y,r.z()+cz+dz);if(w.getBlockState(p).isFullCube(w,p)&&w.getFluidState(p).isEmpty())break;put(w,p,Blocks.DEEPSLATE_BRICKS);}
        }
        // A plataforma de vigia: parapeito com ameias e, sobre ele, o telhado cônico na cor da cidade erguido em postes.
        var base=new BlockPos(r.x()+cx,r.y(),r.z()+cz);
        CityDefense.watchTop(w,base,rad,height,CityDefense.city(roof),in);
        // Um estandarte com o brasão da cidade na face externa da torre.
        var out=Math.abs(cx)>=Math.abs(cz)?(cx>0?Direction.EAST:Direction.WEST):(cz>0?Direction.SOUTH:Direction.NORTH);
        var bannerAt=new BlockPos(r.x()+cx,r.y()+height-2,r.z()+cz).offset(out,rad+1);
        if(w.getBlockState(bannerAt).isAir())banner(w,bannerAt,st,out);
        // Lanterna dentro para nada dar spawn; uma escada até um alçapão na plataforma, e uma porta onde o chão está aberto.
        put(w,new BlockPos(r.x()+cx,r.y()+1,r.z()+cz),Blocks.LANTERN.getDefaultState());
        CityDefense.access(w,base,rad,height,in,Blocks.SPRUCE_DOOR.getDefaultState(),Blocks.SPRUCE_TRAPDOOR.getDefaultState());
    }
    private static void put(ServerWorld w,BlockPos p,Block b){put(w,p,b.getDefaultState());}
    private static void put(ServerWorld w,BlockPos p,BlockState s){if(!w.getBlockState(p).equals(s))w.setBlockState(p,s,FLAGS);}

    // ---------------------------------------------------------------- estandartes

    /** As bandeiras antigas (um bloco de lã num poste de cerca) viram estandartes de verdade com o brasão da cidade. */
    private static int banners(ServerWorld w,CityRegion r,Style st){return banners(w,r,st,-63,63);}
    /** The flags in rows x0..x1 of the town. */
    private static int banners(ServerWorld w,CityRegion r,Style st,int x0,int x1){
        int n=0;Block wool=switch(st.color()){case RED->Blocks.RED_WOOL;case PURPLE->Blocks.PURPLE_WOOL;case ORANGE->Blocks.ORANGE_WOOL;default->Blocks.CYAN_WOOL;};
        for(int x=x0;x<=x1;x++)for(int z=-63;z<=63;z++)for(int y=2;y<=5;y++){
            var p=new BlockPos(r.x()+x,r.y()+y,r.z()+z);
            if(!w.getBlockState(p).isOf(wool))continue;
            var below=w.getBlockState(p.down());
            if(!(below.getBlock() instanceof FenceBlock))continue;
            // Um único bloco de lã num poste (não um trecho de toldo): o estandarte do poste.
            boolean run=false;for(var d:Direction.Type.HORIZONTAL)if(w.getBlockState(p.offset(d)).isOf(wool))run=true;
            if(run)continue;
            put(w,p,Blocks.AIR);
            put(w,p,standing(st).with(BannerBlock.ROTATION,(Math.abs(x)>Math.abs(z)?(x>0?12:4):(z>0?0:8))));
            arms(w,p,st);n++;
        }
        return n;
    }
    static BlockState standing(Style st){Block b=switch(st.color()){case RED->Blocks.RED_BANNER;case PURPLE->Blocks.PURPLE_BANNER;case ORANGE->Blocks.ORANGE_BANNER;default->Blocks.CYAN_BANNER;};return b.getDefaultState();}
    static void banner(ServerWorld w,BlockPos p,Style st,Direction facing){
        var b=switch(st.color()){case RED->Blocks.RED_WALL_BANNER;case PURPLE->Blocks.PURPLE_WALL_BANNER;case ORANGE->Blocks.ORANGE_WALL_BANNER;default->Blocks.CYAN_WALL_BANNER;};
        put(w,p,b.getDefaultState().with(WallBannerBlock.FACING,facing));arms(w,p,st);
    }
    /** O brasão de cada cidade: Limiar, um sol dourado sobre campo vermelho; Vidral, uma lua branca sobre roxo; Forjaluto, uma divisa-bigorna negra sobre laranja; Maré-Vela, ondas brancas sobre ciano. */
    static void arms(ServerWorld w,BlockPos p,Style st){
        if(!(w.getBlockEntity(p) instanceof BannerBlockEntity be))return;
        var reg=w.getRegistryManager().get(RegistryKeys.BANNER_PATTERN);
        var layers=new BannerPatternsComponent.Builder();
        java.util.function.BiConsumer<RegistryKey<BannerPattern>,DyeColor> add=(k,c)->reg.getEntry(k).ifPresent(e->layers.add(e,c));
        switch(st.color()){
            case RED->{add.accept(BannerPatterns.BORDER,DyeColor.YELLOW);add.accept(BannerPatterns.CIRCLE,DyeColor.YELLOW);add.accept(BannerPatterns.STRIPE_TOP,DyeColor.YELLOW);}
            case PURPLE->{add.accept(BannerPatterns.GRADIENT,DyeColor.BLACK);add.accept(BannerPatterns.CIRCLE,DyeColor.WHITE);add.accept(BannerPatterns.FLOWER,DyeColor.PURPLE);add.accept(BannerPatterns.BORDER,DyeColor.WHITE);}
            case ORANGE->{add.accept(BannerPatterns.TRIANGLE_BOTTOM,DyeColor.BLACK);add.accept(BannerPatterns.STRIPE_MIDDLE,DyeColor.BLACK);add.accept(BannerPatterns.BORDER,DyeColor.BLACK);add.accept(BannerPatterns.GRADIENT_UP,DyeColor.RED);}
            default->{add.accept(BannerPatterns.STRIPE_BOTTOM,DyeColor.WHITE);add.accept(BannerPatterns.TRIANGLES_BOTTOM,DyeColor.WHITE);add.accept(BannerPatterns.CIRCLE,DyeColor.YELLOW);add.accept(BannerPatterns.BORDER,DyeColor.BLUE);}
        }
        var stack=new ItemStack(Items.WHITE_BANNER);stack.set(DataComponentTypes.BANNER_PATTERNS,layers.build());
        be.readFrom(stack,st.color());be.markDirty();
        w.getChunkManager().markForUpdate(p);
    }

    private CityQuarters(){}
}

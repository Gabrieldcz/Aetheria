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
 * Ruas calçadas para as cidades: paralelepípedos de pedra assentados em manchas naturais (cada cidade com sua pedra), pontos gastos, um meio-fio em
 * cada lado com um bueiro de ferro de vez em quando, um mosaico em cada cruzamento e postes de madeira cujo braço segura uma
 * lanterna pendurada; além do meio-fio, uma margem viva de arbustos, flores e grama alta. Assentadas quando a cidade é construída, e uma vez sobre as ruas antigas das cidades construídas antes.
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
            // Cidade do mar: paralelepípedos de arenito em manchas com andesito cinza, pedregulhos velhos gastos, um meio-fio cinza com, de vez em quando, uma pedra escura do mar.
            case "mare_vela"->new Palette(new Block[]{Blocks.SMOOTH_SANDSTONE,Blocks.SANDSTONE,Blocks.ANDESITE,Blocks.CUT_SANDSTONE,Blocks.SANDSTONE},
                new Block[]{Blocks.COBBLESTONE,Blocks.MOSSY_COBBLESTONE,Blocks.STONE_BRICKS},Blocks.STONE_BRICKS,Blocks.DARK_PRISMARINE,Blocks.DARK_PRISMARINE,Blocks.CHISELED_SANDSTONE,Blocks.SPRUCE_FENCE);
            default->new Palette(new Block[]{Blocks.COBBLESTONE,Blocks.STONE_BRICKS,Blocks.ANDESITE,Blocks.COBBLESTONE,Blocks.POLISHED_ANDESITE},
                new Block[]{Blocks.MOSSY_COBBLESTONE,Blocks.CRACKED_STONE_BRICKS,Blocks.TUFF},Blocks.SMOOTH_STONE,Blocks.STONE_BRICKS,Blocks.POLISHED_ANDESITE,Blocks.CHISELED_STONE_BRICKS,Blocks.SPRUCE_FENCE);
        };
    }
    /** Chão que um meio-fio pode cobrir: terra e a superfície solta das primeiras ruas, nunca o piso de um prédio. */
    static final Set<Block> OPEN_GROUND=Set.of(Blocks.GRASS_BLOCK,Blocks.DIRT,Blocks.COARSE_DIRT,Blocks.GRAVEL,Blocks.DIRT_PATH,Blocks.PODZOL,Blocks.MUD);
    /** Os blocos das ruas antigas, recalçados no lugar. */
    private static final Set<Block> OLD_ROAD=Set.of(Blocks.COARSE_DIRT,Blocks.GRAVEL,Blocks.STONE_BRICKS,Blocks.OAK_PLANKS,Blocks.SPRUCE_PLANKS);

    public static void pave(ServerWorld w,CityRegion r,CityBlueprint b){pave(w,r,b,true);}
    /** `verges` é false enquanto a cidade ainda está sendo construída: os arbustos esperam até as casas (e suas portas) estarem de pé. */
    public static void pave(ServerWorld w,CityRegion r,CityBlueprint b,boolean verges){
        clearOldLamps(w,r,b);int laid=paveRows(w,r,b,verges,-REACH,REACH);finish(w,r,b,laid);
    }
    static final int REACH=61;
    /** The paving of the columns from..to (east-west), so that a standing town can be repaved a few of them a tick. */
    static int paveRows(ServerWorld w,CityRegion r,CityBlueprint b,boolean verges,int from,int to){
        var p=palette(r.id());var L=CityLayout.of(w,r.id(),b);int laid=0;
        for(int x=from;x<=to;x++)for(int z=-REACH;z<=REACH;z++){
            if(Math.abs(x)<=18&&Math.abs(z)<=18)continue; // a praça tem o próprio piso
            int dx=L.dx(x,z),dz=L.dz(x,z);
            boolean road=dx<=1||dz<=1,kerb=!road&&(dx==2||dz==2),verge=!road&&!kerb&&(dx==3||dz==3);
            if(!road&&!kerb&&!verge)continue;
            var at=new BlockPos(r.x()+x,r.y(),r.z()+z);var ground=w.getBlockState(at).getBlock();
            if(verge){if(verges)verge(w,at,x,z);continue;}
            if(!w.getBlockState(at.up()).isReplaceable())continue;
            if(road){
                if(!OPEN_GROUND.contains(ground)&&!OLD_ROAD.contains(ground)&&!ours(p,ground))continue;
                set(w,at,dx<=1&&dz<=1?crossing(p,L,x,z):sett(p,x,z));laid++;
            }else{
                if(!OPEN_GROUND.contains(ground)&&!ours(p,ground))continue;
                if(hash(x,z,7)%23==0){ // um bueiro de ferro embutido no meio-fio
                    set(w,at,Blocks.IRON_TRAPDOOR.getDefaultState().with(TrapdoorBlock.HALF,BlockHalf.TOP));set(w,at.down(),Blocks.MUD.getDefaultState());
                }else set(w,at,(hash(x,z,3)%7==0?p.kerbAlt():p.kerb()).getDefaultState());
                laid++;
            }
            // Plantas que ficaram em cima de uma pedra nova do calçamento são removidas.
            if(w.getBlockState(at.up()).getBlock() instanceof PlantBlock)w.setBlockState(at.up(),Blocks.AIR.getDefaultState(),Block.NOTIFY_LISTENERS);
        }
        return laid;
    }
    /** The lamp posts, then the city is marked as paved. */
    static void finish(ServerWorld w,CityRegion r,CityBlueprint b,int laid){
        var p=palette(r.id());var xs=b.streets().x();var zs=b.streets().z();var L=CityLayout.of(w,r.id(),b);int lamps=0;
        // Postes nos meios-fios a cada doze blocos, alternando os lados, com o braço avançando sobre a rua.
        // In a bowed street (CityLayout) the post follows the kerb where it stands.
        for(int i=0;i<xs.size();i++)for(int z=-52;z<=52;z+=12){int sx=L.nsAt(i,z);if(Math.abs(xs.get(i))<=18&&Math.abs(z)<=18)continue;int side=(z/12)%2==0?-2:2;
            if(lamp(w,r,p,sx+side,z,side<0?Direction.EAST:Direction.WEST))lamps++;}
        for(int i=0;i<zs.size();i++)for(int x=-46;x<=46;x+=12){int sz=L.ewAt(i,x);if(Math.abs(zs.get(i))<=18&&Math.abs(x)<=18)continue;int side=(x/12)%2==0?-2:2;
            if(lamp(w,r,p,x,sz+side,side<0?Direction.SOUTH:Direction.NORTH))lamps++;}
        CityWorldState.get(w).streets.put(r.id(),VERSION);CityWorldState.get(w).markDirty();
        Aetheria.LOGGER.info("[City] streets paved id={} blocks={} lamps={}",r.id(),laid,lamps);
    }

    /** Em gramado aberto logo depois do meio-fio: ora um arbusto baixo, ora algumas flores, ora um tufo de grama alta. */
    static void verge(ServerWorld w,BlockPos at,int x,int z){
        var top=at.up();
        if(!w.getBlockState(at).isOf(Blocks.GRASS_BLOCK)||!w.getBlockState(top).isAir())return;
        int h=hash(x,z,17)%20;
        // Nenhum arbusto na frente de uma porta: o caminho da porta fica livre.
        if(h<=1)for(var near:BlockPos.iterate(top.add(-2,0,-2),top.add(2,1,2)))if(w.getBlockState(near).getBlock() instanceof DoorBlock){h=5;break;}
        if(h==0)set(w,top,Blocks.AZALEA_LEAVES.getDefaultState().with(LeavesBlock.PERSISTENT,true));
        else if(h==1)set(w,top,Blocks.OAK_LEAVES.getDefaultState().with(LeavesBlock.PERSISTENT,true));
        else if(h<=4)set(w,top,List.of(Blocks.POPPY,Blocks.DANDELION,Blocks.AZURE_BLUET,Blocks.CORNFLOWER,Blocks.OXEYE_DAISY).get(hash(x,z,19)%5));
        else if(h<=8)set(w,top,Blocks.SHORT_GRASS);
    }
    static boolean ours(Palette p,Block b){
        if(b==p.kerb()||b==p.kerbAlt()||b==p.ring()||b==p.mosaic()||b==Blocks.IRON_TRAPDOOR)return true;
        for(var s:p.setts())if(s==b)return true;for(var s:p.wear())if(s==b)return true;return false;
    }
    private static void set(ServerWorld w,BlockPos at,Block b){set(w,at,b.getDefaultState());}
    private static void set(ServerWorld w,BlockPos at,BlockState s){if(!w.getBlockState(at).equals(s))w.setBlockState(at,s,Block.NOTIFY_LISTENERS|Block.SKIP_DROPS);}

    /** Paralelepípedos em manchas suaves (value noise sobre uma grade de 4 blocos), com uma pedra gasta aqui e ali. */
    static Block sett(Palette p,int x,int z){
        if(hash(x,z,11)%100<9)return p.wear()[hash(x,z,13)%p.wear().length];
        double n=noise(x/4.0,z/4.0);
        return p.setts()[MathHelper.clamp((int)(n*p.setts().length),0,p.setts().length-1)];
    }
    /** Um mosaico 3x3 em cada cruzamento: uma pedra entalhada no meio e um anel da pedra de acabamento em volta. */
    private static Block crossing(Palette p,CityLayout L,int x,int z){
        return x==L.nsCentre(x,z)&&z==L.ewCentre(x,z)?p.mosaic():p.ring();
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
    /** As primeiras ruas tinham lanternas sobre pilhas de muro de pedra, a dois blocos do lado oeste de cada rua norte-sul. */
    static void clearOldLamps(ServerWorld w,CityRegion r,CityBlueprint b){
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

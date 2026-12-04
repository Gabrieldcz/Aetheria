package com.aetheria.expansion;

import net.minecraft.block.*;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.*;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.feature.*;
import net.minecraft.world.gen.feature.util.FeatureContext;

/**
 * Florestas com árvores de todos os tamanhos: arbustos, mudas crescidas pequenas, copas médias, grandes árvores com tronco 2x2 e
 * raízes alargadas, e raras gigantes com tronco 3x3, raízes de contraforte, dois andares de copa e um oco na base onde
 * alguém escondeu um baú. A madeira segue o bioma (carvalho, bétula, pinheiro, carvalho-escuro, selva, cerejeira, mangue, acácia).
 * Toda árvore confere seu volume antes da primeira escrita e nunca substitui nada além de ar, plantas e folhas.
 */
public final class WildwoodTreeFeature extends Feature<DefaultFeatureConfig> {
    public static final RegistryKey<net.minecraft.loot.LootTable> CACHE=RegistryKey.of(RegistryKeys.LOOT_TABLE,Identifier.of("aetheria","chests/hidden_cache"));
    public WildwoodTreeFeature(){super(DefaultFeatureConfig.CODEC);}

    private record Wood(Block log,Block leaves,Block wood){}
    private static Wood wood(String biome){
        if(biome.contains("taiga")||biome.equals("grove")||biome.contains("snowy"))return new Wood(Blocks.SPRUCE_LOG,Blocks.SPRUCE_LEAVES,Blocks.SPRUCE_WOOD);
        if(biome.contains("birch"))return new Wood(Blocks.BIRCH_LOG,Blocks.BIRCH_LEAVES,Blocks.BIRCH_WOOD);
        if(biome.contains("dark_forest"))return new Wood(Blocks.DARK_OAK_LOG,Blocks.DARK_OAK_LEAVES,Blocks.DARK_OAK_WOOD);
        if(biome.contains("jungle")||biome.equals("selva_esmeralda"))return new Wood(Blocks.JUNGLE_LOG,Blocks.JUNGLE_LEAVES,Blocks.JUNGLE_WOOD);
        if(biome.equals("cherry_grove"))return new Wood(Blocks.CHERRY_LOG,Blocks.CHERRY_LEAVES,Blocks.CHERRY_WOOD);
        if(biome.contains("mangrove"))return new Wood(Blocks.MANGROVE_LOG,Blocks.MANGROVE_LEAVES,Blocks.MANGROVE_WOOD);
        if(biome.contains("savanna"))return new Wood(Blocks.ACACIA_LOG,Blocks.ACACIA_LEAVES,Blocks.ACACIA_WOOD);
        return new Wood(Blocks.OAK_LOG,Blocks.OAK_LEAVES,Blocks.OAK_WOOD);
    }

    @Override public boolean generate(FeatureContext<DefaultFeatureConfig> c){
        var w=c.getWorld();var o=c.getOrigin();var r=c.getRandom();
        if(!w.getBlockState(o.down()).isIn(BlockTags.DIRT)||!w.getFluidState(o).isEmpty())return false;
        var wood=wood(w.getBiome(o).getKey().map(k->k.getValue().getPath()).orElse("forest"));
        int roll=r.nextInt(100);
        // Na maioria árvores pequenas e médias, algumas grandes e uma gigante rara a cada tantos chunks.
        if(roll<30)return bush(w,o,r,wood);
        if(roll<62)return small(w,o,r,wood);
        if(roll<88)return medium(w,o,r,wood);
        if(roll<98)return great(w,o,r,wood,2,16+r.nextInt(8),false);
        return great(w,o,r,wood,3,26+r.nextInt(12),true);
    }

    /** Faz crescer uma árvore da classe de tamanho dada (bush, small, medium, great, giant), para comandos e QA. */
    public static boolean grow(StructureWorldAccess w,BlockPos o,Random r,String size){
        var wood=wood(w.getBiome(o).getKey().map(k->k.getValue().getPath()).orElse("forest"));
        return switch(size){case "bush"->bush(w,o,r,wood);case "small"->small(w,o,r,wood);case "medium"->medium(w,o,r,wood);case "great"->great(w,o,r,wood,2,20,false);default->great(w,o,r,wood,3,32,true);};
    }

    private static boolean free(StructureWorldAccess w,BlockPos p){var s=w.getBlockState(p);return s.isAir()||s.isReplaceable()||s.isIn(BlockTags.LEAVES)||s.isIn(BlockTags.FLOWERS);}
    private static boolean clear(StructureWorldAccess w,BlockPos o,int radius,int height,int trunk){
        // As mesmas células de antes, rejeições mais baratas primeiro: a coluna do tronco, depois a copa de cima para baixo,
        // onde uma copa vizinha tem mais chance de estar no caminho.
        var p=new BlockPos.Mutable();
        for(int y=0;y<=height;y++)for(int x=0;x<trunk;x++)for(int z=0;z<trunk;z++)if(!free(w,p.set(o,x,y,z)))return false;
        for(int y=height;y>=height*2/3;y--)for(int x=-radius;x<=radius;x++)for(int z=-radius;z<=radius;z++){
            if(x>=0&&x<trunk&&z>=0&&z<trunk)continue;
            if(!free(w,p.set(o,x,y,z)))return false;
        }
        return true;
    }
    private static void log(StructureWorldAccess w,BlockPos p,Block log,Direction.Axis axis){if(free(w,p))w.setBlockState(p,log.getDefaultState().with(PillarBlock.AXIS,axis),2);}
    private static void leaf(StructureWorldAccess w,BlockPos p,Block leaves){
        var s=w.getBlockState(p);if(s.isAir()||s.isReplaceable()&&!s.isIn(BlockTags.LEAVES))w.setBlockState(p,leaves.getDefaultState().with(LeavesBlock.DISTANCE,1).with(LeavesBlock.PERSISTENT,true),2);
    }
    /** Uma bolha de folhas, achatada por `flat`, com bordas irregulares. */
    private static void crown(StructureWorldAccess w,BlockPos c,Random r,Block leaves,double radius,double flat){
        int R=(int)Math.ceil(radius);
        for(int x=-R;x<=R;x++)for(int y=-R;y<=R;y++)for(int z=-R;z<=R;z++){
            double d=x*x+z*z+(y*y)/(flat*flat);
            if(d<=radius*radius-(r.nextInt(3)==0?radius:0))leaf(w,c.add(x,y,z),leaves);
        }
    }

    private static boolean bush(StructureWorldAccess w,BlockPos o,Random r,Wood t){
        if(!clear(w,o,1,2,1))return false;
        log(w,o,t.log(),Direction.Axis.Y);
        crown(w,o.up(),r,t.leaves(),1.8,.8);
        return true;
    }

    private static boolean small(StructureWorldAccess w,BlockPos o,Random r,Wood t){
        int h=4+r.nextInt(3);
        if(!clear(w,o,2,h+2,1))return false;
        for(int y=0;y<h;y++)log(w,o.up(y),t.log(),Direction.Axis.Y);
        crown(w,o.up(h),r,t.leaves(),2.3,1.1);
        crown(w,o.up(h-2),r,t.leaves(),1.7,.7);
        return true;
    }

    private static boolean medium(StructureWorldAccess w,BlockPos o,Random r,Wood t){
        int h=8+r.nextInt(5);
        if(!clear(w,o,4,h+3,1))return false;
        for(int y=0;y<h;y++)log(w,o.up(y),t.log(),Direction.Axis.Y);
        int branches=3+r.nextInt(2);
        for(int b=0;b<branches;b++){
            double a=b*Math.PI*2/branches+r.nextDouble()*.6;int by=h-3-r.nextInt(3);BlockPos tip=o.up(by);
            for(int s=1;s<=3;s++){tip=o.add((int)Math.round(Math.cos(a)*s),by+s/2,(int)Math.round(Math.sin(a)*s));log(w,tip,t.log(),Math.abs(Math.cos(a))>.7?Direction.Axis.X:Direction.Axis.Z);}
            crown(w,tip.up(),r,t.leaves(),2.4,.9);
        }
        crown(w,o.up(h),r,t.leaves(),3,1.2);
        return true;
    }

    /** tronco 2 (grande árvore) ou 3 (gigante): raízes alargadas, galhos longos, copas em camadas; as gigantes escondem um baú num oco. */
    private static boolean great(StructureWorldAccess w,BlockPos o,Random r,Wood t,int trunk,int h,boolean giant){
        int spread=giant?10:7;
        for(int x=0;x<trunk;x++)for(int z=0;z<trunk;z++)if(!w.getBlockState(o.add(x,-1,z)).isSolidBlock(w,o.add(x,-1,z)))return false;
        if(!clear(w,o,spread,h+4,trunk))return false;
        for(int y=0;y<h;y++)for(int x=0;x<trunk;x++)for(int z=0;z<trunk;z++)log(w,o.add(x,y,z),t.log(),Direction.Axis.Y);
        // Raízes: blocos de madeira se abrindo para fora e para baixo no solo, de todos os lados.
        double cx=o.getX()+(trunk-1)/2.0,cz=o.getZ()+(trunk-1)/2.0;
        int roots=giant?7:5;
        for(int i=0;i<roots;i++){
            double a=i*Math.PI*2/roots+r.nextDouble()*.4;int len=(giant?5:3)+r.nextInt(2);
            for(int s=0;s<len;s++){
                int y=Math.max(-1,(giant?3:2)-s);
                var p=BlockPos.ofFloored(cx+Math.cos(a)*(trunk/2.0+s),o.getY()+y,cz+Math.sin(a)*(trunk/2.0+s));
                var below=w.getBlockState(p);
                if(free(w,p)||below.isIn(BlockTags.DIRT))w.setBlockState(p,t.wood().getDefaultState(),2);
            }
        }
        // Galhos em dois andares, cada um terminando numa copa.
        int tiers=giant?3:2;
        for(int tier=0;tier<tiers;tier++){
            int limbs=giant?6-tier:5-tier,base=(int)(h*(.42+.2*tier));
            for(int b=0;b<limbs;b++){
                double a=b*Math.PI*2/limbs+tier*.9+r.nextDouble()*.5;int len=spread-1-tier*2;
                BlockPos tip=null;
                for(int s=1;s<=len;s++){
                    tip=BlockPos.ofFloored(cx+Math.cos(a)*(trunk/2.0+s),o.getY()+base+s*0.6,cz+Math.sin(a)*(trunk/2.0+s));
                    log(w,tip,t.log(),Math.abs(Math.cos(a))>.7?Direction.Axis.X:Direction.Axis.Z);
                }
                if(tip!=null){crown(w,tip.up(),r,t.leaves(),(giant?4.4:3.4)-tier*.4,1.1);crown(w,tip.add(0,-1,0),r,t.leaves(),(giant?2.6:2),.6);}
            }
        }
        crown(w,BlockPos.ofFloored(cx,o.getY()+h,cz),r,t.leaves(),giant?6.5:4.8,giant?1.5:1.3);
        crown(w,BlockPos.ofFloored(cx,o.getY()+h-3,cz),r,t.leaves(),giant?5.5:4,1);
        if(giant)hollow(w,o,r,trunk);
        return true;
    }

    /** Um oco escuro escavado na base da gigante, virado para um lado aleatório, com um baú antigo dentro. */
    private static void hollow(StructureWorldAccess w,BlockPos o,Random r,int trunk){
        var face=Direction.Type.HORIZONTAL.random(r);
        BlockPos inner=o.add(1,0,1);
        BlockPos door=inner.offset(face);
        w.setBlockState(door,Blocks.AIR.getDefaultState(),2);w.setBlockState(door.up(),Blocks.AIR.getDefaultState(),2);
        w.setBlockState(inner.up(),Blocks.AIR.getDefaultState(),2);
        w.setBlockState(inner,Blocks.CHEST.getDefaultState().with(ChestBlock.FACING,face),2);
        if(w.getBlockEntity(inner) instanceof ChestBlockEntity chest)chest.setLootTable(CACHE,r.nextLong());
        w.setBlockState(inner.up(2),Blocks.SHROOMLIGHT.getDefaultState(),2);
    }
}

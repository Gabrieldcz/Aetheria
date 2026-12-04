package com.aetheria.city;

import net.minecraft.block.*;
import net.minecraft.block.entity.BannerBlockEntity;
import net.minecraft.block.entity.BannerPattern;
import net.minecraft.block.entity.BannerPatterns;
import net.minecraft.block.enums.*;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.BannerPatternsComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.DyeColor;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

/**
 * O chão, a muralha e os grandes lugares de Valcoroa (CapitalCity): calçamento (paralelepípedos nas ruas, mosaico de
 * ondas preto e branco na praça e nos passeios das avenidas), a muralha com torres redondas e quatro portarias, a praça com
 * o chafariz de três andares e quatro estátuas de paladinos, o palácio real, o templo, o mercado, o parque, e os
 * jardins e hortas atrás das casas.
 */
final class CapitalLandmarks {
    private static final int FLAGS=CapitalBuildings.FLAGS;
    private static final int R=CapitalCity.R;

    static void set(ServerWorld w,CityRegion r,int x,int y,int z,BlockState s){var p=new BlockPos(r.x()+x,r.y()+y,r.z()+z);if(!w.getBlockState(p).equals(s))w.setBlockState(p,s,FLAGS);}
    static void set(ServerWorld w,CityRegion r,int x,int y,int z,Block b){set(w,r,x,y,z,b.getDefaultState());}
    static BlockState get(ServerWorld w,CityRegion r,int x,int y,int z){return w.getBlockState(new BlockPos(r.x()+x,r.y()+y,r.z()+z));}
    private static int hash(int x,int z){int h=x*734287+z*912271;h^=h>>>13;h*=0x5bd1e995;return (h^(h>>>15))&0x7fffffff;}

    // ---------------------------------------------------------------- o chão

    static void ground(ServerWorld w,CityRegion r,CapitalCity.Plan p,int x,int z){
        byte t=p.at(x,z);
        BlockState s=switch(t){
            case CapitalCity.STREET->paving(x,z);
            case CapitalCity.PLAZA->Math.hypot(x,z)<=9.5?(Math.round(Math.hypot(x,z))%3==0?Blocks.POLISHED_ANDESITE:Blocks.SMOOTH_STONE).getDefaultState():waves(x,z);
            default->Blocks.GRASS_BLOCK.getDefaultState();
        };
        set(w,r,x,0,z,s);
        for(int y=-1;y>=-3;y--)if(get(w,r,x,y,z).isAir()||get(w,r,x,y,z).isReplaceable())set(w,r,x,y,z,Blocks.DIRT);
    }
    /** Mosaico de ondas preto e branco, o da praça e o dos passeios das avenidas. */
    static BlockState waves(int x,int z){
        int phase=z+(int)Math.round(2*Math.sin(x*Math.PI/12));
        return (Math.floorMod(phase,8)<2?Blocks.POLISHED_DEEPSLATE:Blocks.CALCITE).getDefaultState();
    }
    private static BlockState paving(int x,int z){
        int m=Math.max(Math.abs(x),Math.abs(z)),h=hash(x,z);
        if(m>=101){int k=h%20;return (k<8?Blocks.COBBLESTONE:k<13?Blocks.ANDESITE:k<17?Blocks.STONE_BRICKS:k<19?Blocks.MOSSY_COBBLESTONE:Blocks.CRACKED_STONE_BRICKS).getDefaultState();}
        boolean ax=Math.abs(x)<=4,az=Math.abs(z)<=4;
        if(ax||az){
            if(ax&&az)return ((x+z)%2==0?Blocks.CHISELED_STONE_BRICKS:Blocks.POLISHED_ANDESITE).getDefaultState();
            int v=Math.abs(ax?x:z),along=ax?z:x;
            if(v<=2)return (v==0&&Math.floorMod(along,12)==0?Blocks.CHISELED_STONE_BRICKS:(along+v)%2==0?Blocks.POLISHED_ANDESITE:Blocks.STONE_BRICKS).getDefaultState();
            if(v==3)return Blocks.SMOOTH_STONE.getDefaultState();
            return ax?waves(z,x):waves(x,z);
        }
        int vx=Math.min(Math.abs(Math.abs(x)-40),Math.abs(Math.abs(x)-78)),vz=Math.min(Math.abs(Math.abs(z)-40),Math.abs(Math.abs(z)-78));
        if(vx<=2&&vz<=2)return (vx+vz<=1?Blocks.CHISELED_STONE_BRICKS:Blocks.POLISHED_ANDESITE).getDefaultState();
        int v=vx<=2?vx:vz;
        if(v==2)return Blocks.POLISHED_ANDESITE.getDefaultState();
        int k=h%16;return (k<6?Blocks.STONE_BRICKS:k<10?Blocks.ANDESITE:k<13?Blocks.COBBLESTONE:k<15?Blocks.POLISHED_ANDESITE:Blocks.CRACKED_STONE_BRICKS).getDefaultState();
    }

    // ---------------------------------------------------------------- a muralha

    static int[][] towers(){
        var list=new java.util.ArrayList<int[]>();int c=108;
        for(int sx:new int[]{-1,1})for(int sz:new int[]{-1,1})list.add(new int[]{sx*c,sz*c,5,17});
        for(int t:new int[]{-72,-36,36,72})for(int[] side:new int[][]{{0,-1},{0,1},{-1,0},{1,0}})list.add(side[0]==0?new int[]{t,side[1]*111,3,12}:new int[]{side[0]*111,t,3,12});
        for(int t:new int[]{-8,8})for(int[] side:new int[][]{{0,-1},{0,1},{-1,0},{1,0}})list.add(side[0]==0?new int[]{t,side[1]*111,3,14}:new int[]{side[0]*111,t,3,14});
        return list.toArray(new int[0][]);
    }
    /** Um passo da muralha: os quatro panos de muralha, depois cada torre, depois as quatro portarias. True quando termina. */
    static boolean wall(ServerWorld w,CityRegion r,int step){
        var tw=towers();
        if(step<4){
            int[] side={0,-1,0,1,-1,0,1,0};int sx=side[step*2],sz=side[step*2+1];
            for(int t=-112;t<=112;t++)for(int d=110;d<=112;d++){
                int x=sx==0?t:sx*d,z=sz==0?t:sz*d;
                boolean gate=Math.abs(t)<=3;
                for(int y=1;y<=7;y++){
                    BlockState s;
                    if(gate&&(y<=4||y==5&&Math.abs(t)<=2))s=Blocks.AIR.getDefaultState();
                    else if(gate&&y==5)s=Blocks.STONE_BRICK_STAIRS.getDefaultState().with(StairsBlock.HALF,BlockHalf.TOP).with(StairsBlock.FACING,t<0?(sx==0?Direction.EAST:Direction.SOUTH):(sx==0?Direction.WEST:Direction.NORTH));
                    else{int h=hash(x*3+y,z*5-y)%13;s=(y==1?Blocks.POLISHED_ANDESITE:h==0?Blocks.MOSSY_STONE_BRICKS:h==1?Blocks.CRACKED_STONE_BRICKS:Blocks.STONE_BRICKS).getDefaultState();}
                    set(w,r,x,y,z,s);
                }
                if(gate)set(w,r,x,0,z,Blocks.POLISHED_ANDESITE);
                // Ameias na borda externa, um parapeito baixo na interna, lanternas ao longo do adarve.
                if(d==112&&t%2==0)set(w,r,x,8,z,Blocks.STONE_BRICKS);
                if(d==110&&Math.floorMod(t,12)==6)set(w,r,x,8,z,Blocks.LANTERN);
                for(int y=-1;y>=-10;y--){var q=new BlockPos(r.x()+x,r.y()+y,r.z()+z);if(w.getBlockState(q).isFullCube(w,q)&&w.getFluidState(q).isEmpty())break;set(w,r,x,y,z,Blocks.STONE_BRICKS);}
            }
            // Degraus de pedra subindo ao adarve por dentro, ao lado de cada portão.
            for(int k=0;k<7;k++){int t=-12-k,d=109-0;int x=sx==0?t:sx*d,z=sz==0?t:sz*d;
                var face=sx==0?Direction.WEST:Direction.NORTH;set(w,r,x,k+1,z,Blocks.STONE_BRICK_STAIRS.getDefaultState().with(StairsBlock.FACING,face.getOpposite()));
                for(int y=1;y<=k;y++)set(w,r,x,y,z,Blocks.STONE_BRICKS);}
            return false;
        }
        int i=step-4;
        if(i<tw.length){var t=tw[i];tower(w,r,t[0],t[1],t[2],t[3]);return false;}
        int g=i-tw.length;
        if(g<4){gatehouse(w,r,g);return g==3;}
        return true;
    }
    static void tower(ServerWorld w,CityRegion r,int cx,int cz,int rad,int height){
        var in=CityDefense.inward(cx,cz);var ladder=CityDefense.ladderSide(in);
        for(int dx=-rad;dx<=rad;dx++)for(int dz=-rad;dz<=rad;dz++){
            double d=Math.hypot(dx,dz);if(d>rad+.5)continue;boolean shell=d>rad-.6,ladderWall=dx==ladder.getOffsetX()*rad&&dz==ladder.getOffsetZ()*rad;
            for(int y=0;y<=height;y++){
                BlockState s;
                if(y==0)s=Blocks.STONE_BRICKS.getDefaultState();
                else if(shell)s=(y%5==3&&(dx==0||dz==0)&&!ladderWall)?Blocks.AIR.getDefaultState():(y==1?Blocks.POLISHED_ANDESITE:hash(cx+dx+y,cz+dz)%9==0?Blocks.MOSSY_STONE_BRICKS:Blocks.STONE_BRICKS).getDefaultState();
                else s=(y==height?Blocks.SPRUCE_PLANKS:y==8?Blocks.SPRUCE_PLANKS:Blocks.AIR).getDefaultState();
                set(w,r,cx+dx,y,cz+dz,s);
            }
            for(int y=-1;y>=-12;y--){var q=new BlockPos(r.x()+cx+dx,r.y()+y,r.z()+cz+dz);if(w.getBlockState(q).isFullCube(w,q)&&w.getFluidState(q).isEmpty())break;set(w,r,cx+dx,y,cz+dz,Blocks.STONE_BRICKS);}
        }
        // A plataforma de vigia: um parapeito ameado, o telhado cônico erguido sobre postes acima dele, um remate dourado.
        var base=new BlockPos(r.x()+cx,r.y(),r.z()+cz);
        CityDefense.watchTop(w,base,rad,height,CityDefense.CAPITAL,in);
        set(w,r,cx,1,cz,Blocks.LANTERN);set(w,r,cx,9,cz,Blocks.LANTERN);
        CityDefense.access(w,base,rad,height,in,Blocks.DARK_OAK_DOOR.getDefaultState(),Blocks.DARK_OAK_TRAPDOOR.getDefaultState());
        var out=Math.abs(cx)>=Math.abs(cz)?(cx>0?Direction.EAST:Direction.WEST):(cz>0?Direction.SOUTH:Direction.NORTH);
        var at=new BlockPos(cx,height-3,cz).offset(out,rad+1);
        if(get(w,r,at.getX(),at.getY(),at.getZ()).isAir())banner(w,r,at.getX(),at.getY(),at.getZ(),out);
    }
    /** A muralha erguida entre as duas torres do portão, ameada, com o estandarte da cidade sobre o arco por dentro e por fora. */
    private static void gatehouse(ServerWorld w,CityRegion r,int g){
        int[] side={0,-1,0,1,-1,0,1,0};int sx=side[g*2],sz=side[g*2+1];
        for(int t=-5;t<=5;t++)for(int d=110;d<=112;d++){
            int x=sx==0?t:sx*d,z=sz==0?t:sz*d;
            for(int y=8;y<=10;y++)set(w,r,x,y,z,y==10?Blocks.CHISELED_STONE_BRICKS:Blocks.STONE_BRICKS);
            if((d==112||d==110)&&t%2==0)set(w,r,x,11,z,Blocks.STONE_BRICKS);
        }
        for(int d:new int[]{109,113}){int x=sx==0?0:sx*d,z=sz==0?0:sz*d;
            var face=sx==0?(d==113?(sz>0?Direction.SOUTH:Direction.NORTH):(sz>0?Direction.NORTH:Direction.SOUTH)):(d==113?(sx>0?Direction.EAST:Direction.WEST):(sx>0?Direction.WEST:Direction.EAST));
            banner(w,r,x,9,z,face);
            for(int t:new int[]{-4,4}){int lx=sx==0?t:x,lz=sz==0?t:z;set(w,r,lx,4,lz,Blocks.LANTERN.getDefaultState().with(LanternBlock.HANGING,false));set(w,r,lx,3,lz,Blocks.STONE_BRICK_WALL);}}
    }
    /** Degraus descendo de cada portão até o terreno lá fora, onde o piso da cidade fica acima dele. */
    static void approaches(ServerWorld w,CityRegion r){
        for(int[] dir:new int[][]{{1,0},{-1,0},{0,1},{0,-1}})for(int n=1;n<=32;n++){
            int d=R+n,dy=-n;var center=new BlockPos(r.x()+dir[0]*d,r.y()+dy,r.z()+dir[1]*d);
            if(CityGenerator.meetsRoad(w,center.up()))break; // a rampa já sobe até a estrada aqui
            boolean grounded=w.getBlockState(center).isFullCube(w,center);
            for(int side=-3;side<=3;side++){
                int x=dir[0]*d+dir[1]*side,z=dir[1]*d+dir[0]*side;
                for(int h=dy+1;h<=dy+5;h++)set(w,r,x,h,z,Blocks.AIR);
                var facing=dir[0]>0?Direction.WEST:dir[0]<0?Direction.EAST:dir[1]>0?Direction.NORTH:Direction.SOUTH;
                set(w,r,x,dy,z,Math.abs(side)==3?Blocks.STONE_BRICKS.getDefaultState():Blocks.STONE_BRICK_STAIRS.getDefaultState().with(StairsBlock.FACING,facing));
                for(int h=dy-1;r.y()+h>=w.getBottomY();h--){var q=new BlockPos(r.x()+x,r.y()+h,r.z()+z);if(w.getBlockState(q).isFullCube(w,q))break;set(w,r,x,h,z,Blocks.STONE_BRICKS);}
            }
            if(grounded)break;
        }
    }

    // ---------------------------------------------------------------- estandartes

    /** O brasão de Valcoroa: uma coroa dourada e um sol sobre azul real. */
    static void banner(ServerWorld w,CityRegion r,int x,int y,int z,Direction facing){
        set(w,r,x,y,z,Blocks.BLUE_WALL_BANNER.getDefaultState().with(WallBannerBlock.FACING,facing));arms(w,new BlockPos(r.x()+x,r.y()+y,r.z()+z));
    }
    static void standing(ServerWorld w,CityRegion r,int x,int y,int z,int rotation){
        set(w,r,x,y,z,Blocks.BLUE_BANNER.getDefaultState().with(BannerBlock.ROTATION,rotation));arms(w,new BlockPos(r.x()+x,r.y()+y,r.z()+z));
    }
    private static void arms(ServerWorld w,BlockPos p){
        if(!(w.getBlockEntity(p) instanceof BannerBlockEntity be))return;
        var reg=w.getRegistryManager().get(RegistryKeys.BANNER_PATTERN);var layers=new BannerPatternsComponent.Builder();
        java.util.function.BiConsumer<RegistryKey<BannerPattern>,DyeColor> add=(k,c)->reg.getEntry(k).ifPresent(e->layers.add(e,c));
        add.accept(BannerPatterns.CIRCLE,DyeColor.YELLOW);add.accept(BannerPatterns.TRIANGLES_TOP,DyeColor.YELLOW);add.accept(BannerPatterns.STRIPE_BOTTOM,DyeColor.YELLOW);add.accept(BannerPatterns.BORDER,DyeColor.YELLOW);
        var stack=new ItemStack(Items.BLUE_BANNER);stack.set(DataComponentTypes.BANNER_PATTERNS,layers.build());
        be.readFrom(stack,DyeColor.BLUE);be.markDirty();w.getChunkManager().markForUpdate(p);
    }

    // ---------------------------------------------------------------- os grandes lugares

    /** Praça, palácio, templo, mercado, parque: um por passo. True quando termina. */
    static boolean landmark(ServerWorld w,CityRegion r,CapitalCity.Plan p,int step){
        switch(step){
            case 0->plaza(w,r,p);
            case 1->palace(w,r,-75,-75);
            case 2->temple(w,r,43,-75);
            case 3->market(w,r,43,43);
            case 4->park(w,r,-75,43);
        }
        return step>=4;
    }

    private static void plaza(ServerWorld w,CityRegion r,CapitalCity.Plan p){
        // O chafariz: um tanque rebaixado, uma bacia sobre uma coluna despejando quatro jatos, um obelisco dourado.
        for(int x=-8;x<=8;x++)for(int z=-8;z<=8;z++){
            double d=Math.hypot(x,z);
            if(d<=6.5){set(w,r,x,-2,z,Blocks.STONE_BRICKS);set(w,r,x,-1,z,Blocks.PRISMARINE_BRICKS);set(w,r,x,0,z,Blocks.WATER);}
            else if(d<=7.5){set(w,r,x,0,z,Blocks.POLISHED_ANDESITE);set(w,r,x,1,z,Blocks.SMOOTH_STONE_SLAB);}
        }
        for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++){
            double d=Math.hypot(x,z);
            if(d<=1.5)for(int y=0;y<=3;y++)set(w,r,x,y,z,Blocks.QUARTZ_PILLAR);
            if(d<=2.5)set(w,r,x,3,z,Blocks.CHISELED_QUARTZ_BLOCK);
            if(d<=2.5&&d>1.5)set(w,r,x,4,z,Blocks.WATER);
            else if(d>2.5&&d<=3.5&&!(x==0||z==0))set(w,r,x,4,z,Blocks.QUARTZ_SLAB);
        }
        for(int y=4;y<=11;y++)set(w,r,0,y,0,y==4?Blocks.CHISELED_QUARTZ_BLOCK:Blocks.QUARTZ_PILLAR);
        set(w,r,0,12,0,Blocks.GOLD_BLOCK);set(w,r,0,13,0,Blocks.LIGHTNING_ROD);
        for(var d:Direction.Type.HORIZONTAL){set(w,r,d.getOffsetX(),9,d.getOffsetZ(),Blocks.LANTERN.getDefaultState().with(LanternBlock.HANGING,false));
            set(w,r,d.getOffsetX(),8,d.getOffsetZ(),Blocks.QUARTZ_STAIRS.getDefaultState().with(StairsBlock.FACING,d.getOpposite()).with(StairsBlock.HALF,BlockHalf.TOP));}
        // Bancos voltados para o chafariz e floreiras entre eles.
        for(int a=0;a<16;a++){
            double ang=a*Math.PI/8;int x=(int)Math.round(Math.cos(ang)*11),z=(int)Math.round(Math.sin(ang)*11);
            if(Math.abs(x)<=2||Math.abs(z)<=2)continue; // mantém as avenidas livres
            var face=Math.abs(x)>Math.abs(z)?(x>0?Direction.EAST:Direction.WEST):(z>0?Direction.SOUTH:Direction.NORTH);
            if(a%2==0)set(w,r,x,1,z,Blocks.SPRUCE_STAIRS.getDefaultState().with(StairsBlock.FACING,face));
            else{set(w,r,x,0,z,Blocks.ROOTED_DIRT);set(w,r,x,1,z,Blocks.FLOWERING_AZALEA);}
        }
        // Postes altos em círculo, os quatro paladinos em seus pedestais.
        for(int a=0;a<8;a++){double ang=Math.PI/8+a*Math.PI/4;int x=(int)Math.round(Math.cos(ang)*18),z=(int)Math.round(Math.sin(ang)*18);lamp(w,r,x,z,4);}
        String[] gems={"ruby","sapphire","emerald","topaz"};int i=0;
        for(int sx:new int[]{-1,1})for(int sz:new int[]{-1,1}){
            int x=sx*14,z=sz*14;set(w,r,x,1,z,Blocks.CHISELED_STONE_BRICKS);set(w,r,x,2,z,Blocks.POLISHED_ANDESITE);
            for(var d:Direction.Type.HORIZONTAL)set(w,r,x+d.getOffsetX(),1,z+d.getOffsetZ(),Blocks.STONE_BRICK_STAIRS.getDefaultState().with(StairsBlock.FACING,d.getOpposite()));
            statue(w,r,x,3,z,gems[i++],(float)Math.toDegrees(Math.atan2(-sx,sz)));
        }
        // Jardins nos cantos da praça: uma árvore e flores dentro de uma sebe aparada.
        for(int x=-22;x<=22;x++)for(int z=-22;z<=22;z++){
            if(p.at(x,z)!=CapitalCity.GREEN)continue;
            boolean edge=p.at(x+1,z)==CapitalCity.PLAZA||p.at(x-1,z)==CapitalCity.PLAZA||p.at(x,z+1)==CapitalCity.PLAZA||p.at(x,z-1)==CapitalCity.PLAZA;
            set(w,r,x,0,z,Blocks.GRASS_BLOCK);
            if(edge)set(w,r,x,1,z,Blocks.AZALEA_LEAVES.getDefaultState().with(LeavesBlock.PERSISTENT,true));
            else if(hash(x,z)%3==0)set(w,r,x,1,z,flower(hash(z,x)));
        }
        for(int sx:new int[]{-1,1})for(int sz:new int[]{-1,1})tree(w,r,sx*20,sz*20,hash(sx,sz)%3);
        // Mastros de estandarte nas quatro entradas.
        for(int[] e:new int[][]{{-6,-23},{6,-23},{-6,23},{6,23},{-23,-6},{-23,6},{23,-6},{23,6}}){
            for(int y=1;y<=4;y++)set(w,r,e[0],y,e[1],Blocks.DARK_OAK_FENCE);
            standing(w,r,e[0],5,e[1],Math.abs(e[0])>Math.abs(e[1])?(e[0]>0?12:4):(e[1]>0?0:8));
        }
    }
    /** Um paladino de armadura de gema sobre um pedestal, espada erguida: suportes de armadura que não podem ser despidos. */
    private static void statue(ServerWorld w,CityRegion r,int x,int y,int z,String gem,float yaw){
        var e=new ArmorStandEntity(w,r.x()+x+.5,r.y()+y,r.z()+z+.5);
        var n=new NbtCompound();n.putInt("DisabledSlots",4144959);n.putBoolean("ShowArms",true);n.putBoolean("NoBasePlate",true);
        var pose=new NbtCompound();var arm=new net.minecraft.nbt.NbtList();for(float v:new float[]{-110,0,10})arm.add(net.minecraft.nbt.NbtFloat.of(v));pose.put("RightArm",arm);n.put("Pose",pose);
        e.readCustomDataFromNbt(n);e.setYaw(yaw);e.setBodyYaw(yaw);e.setHeadYaw(yaw);
        var g=com.aetheria.gear.GemGear.GEAR;
        e.equipStack(EquipmentSlot.HEAD,new ItemStack(g.get(gem+"_helmet")));e.equipStack(EquipmentSlot.CHEST,new ItemStack(g.get(gem+"_chestplate")));
        e.equipStack(EquipmentSlot.LEGS,new ItemStack(g.get(gem+"_leggings")));e.equipStack(EquipmentSlot.FEET,new ItemStack(g.get(gem+"_boots")));
        e.equipStack(EquipmentSlot.MAINHAND,new ItemStack(g.get(gem+"_sword")));e.equipStack(EquipmentSlot.OFFHAND,new ItemStack(Items.SHIELD));
        e.setInvulnerable(true);e.addCommandTag(CapitalBuildings.TAG);w.spawnEntity(e);
    }

    /** O palácio real no fundo do seu quarteirão, um jardim formal à frente e um gradil com portão para a rua. */
    private static void palace(ServerWorld w,CityRegion r,int bx,int bz){
        int x0=bx+4,x1=bx+28,z0=bz+2,z1=bz+16,mid=(x0+x1)/2,H=13;
        // Jardim: caminhos de cascalho, sebes aparadas, um espelho d'água, o gradil.
        for(int x=bx;x<=bx+32;x++)for(int z=bz;z<=bz+32;z++){
            boolean rail=x==bx||x==bx+32||z==bz||z==bz+32;
            set(w,r,x,0,z,Math.abs(x-mid)<=1&&z>z1?Blocks.POLISHED_ANDESITE.getDefaultState():(z==z1+6||z==z1+12)&&x>x0&&x<x1?Blocks.GRAVEL.getDefaultState():Blocks.GRASS_BLOCK.getDefaultState());
            if(rail&&!(z==bz+32&&Math.abs(x-mid)<=1)){set(w,r,x,1,z,Blocks.POLISHED_ANDESITE);set(w,r,x,2,z,(x+z)%4==0?Blocks.STONE_BRICK_WALL:Blocks.IRON_BARS);if((x+z)%8==0)set(w,r,x,3,z,Blocks.LANTERN);}
            else if(z>z1+1&&z<bz+31&&x>bx+1&&x<bx+31&&Math.abs(x-mid)>1&&z!=z1+6&&z!=z1+12){
                int k=hash(x,z)%9;boolean border=x==bx+2||x==bx+30||z==z1+2||z==bz+30;
                if(border)set(w,r,x,1,z,Blocks.OAK_LEAVES.getDefaultState().with(LeavesBlock.PERSISTENT,true));
                else if(k<2)set(w,r,x,1,z,flower(hash(z,x)));
            }
        }
        for(int x=mid-3;x<=mid+3;x++)for(int z=z1+8;z<=z1+10;z++)if(Math.abs(x-mid)>1){set(w,r,x,0,z,Blocks.WATER);set(w,r,x,-1,z,Blocks.PRISMARINE_BRICKS);}
        for(int y=1;y<=3;y++)for(int x:new int[]{mid-2,mid+2})set(w,r,x,y,bz+32,y==3?Blocks.GOLD_BLOCK:Blocks.QUARTZ_PILLAR);
        lamp(w,r,mid-3,bz+30,4);lamp(w,r,mid+3,bz+30,4);
        // O bloco principal: quartzo e calcita, pilastras lavradas, janelas altas, três andares.
        for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++){
            boolean edge=x==x0||x==x1||z==z0||z==z1;
            set(w,r,x,0,z,edge?Blocks.POLISHED_ANDESITE:(Math.abs(x-mid)<=1?Blocks.RED_WOOL:Blocks.POLISHED_DIORITE));
            for(int y=1;y<=H;y++){
                BlockState s=Blocks.AIR.getDefaultState();
                if(edge){boolean pil=(x-x0)%4==0&&(z==z0||z==z1)||(z-z0)%4==0&&(x==x0||x==x1);
                    s=(y==1?Blocks.POLISHED_ANDESITE:y==5||y==9||y==H?Blocks.CHISELED_QUARTZ_BLOCK:pil?Blocks.QUARTZ_PILLAR:Blocks.CALCITE).getDefaultState();
                    boolean win=!pil&&(y%4==2||y%4==3)&&((x-x0)%4==2||(z-z0)%4==2);
                    if(win)s=CapitalBuildings.pane(z==z0||z==z1);}
                else if(y==9)s=Blocks.DARK_OAK_PLANKS.getDefaultState();
                set(w,r,x,y,z,s);
            }
        }
        // Telhado: telhado de quatro águas em ardósia azul-esverdeada real, cumeeira dourada.
        for(int i=0;i<=8;i++){
            for(int x=x0-1+i;x<=x1+1-i;x++)for(int z=z0-1+i;z<=z1+1-i;z++){
                boolean ring=x==x0-1+i||x==x1+1-i||z==z0-1+i||z==z1+1-i;if(!ring)continue;
                if(z1+1-i<=z0-1+i){set(w,r,x,H+1+i,z,Blocks.DARK_PRISMARINE);continue;}
                Direction face=z==z0-1+i?Direction.SOUTH:z==z1+1-i?Direction.NORTH:x==x0-1+i?Direction.EAST:Direction.WEST;
                set(w,r,x,H+1+i,z,Blocks.DARK_PRISMARINE_STAIRS.getDefaultState().with(StairsBlock.FACING,face));
            }
            if(z1+1-i<=z0-1+i){for(int x=x0-1+i;x<=x1+1-i;x+=3)set(w,r,x,H+2+i,(z0+z1)/2,Blocks.GOLD_BLOCK);break;}
        }
        // Torreões de canto com cones.
        for(int cx:new int[]{x0,x1})for(int cz:new int[]{z0,z1}){
            for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++){if(Math.hypot(dx,dz)>2.5)continue;boolean shell=Math.hypot(dx,dz)>1.5;
                for(int y=1;y<=H+5;y++)set(w,r,cx+dx,y,cz+dz,(shell?(y%4==3&&(dx==0||dz==0)?CapitalBuildings.pane(dz==0):Blocks.CALCITE.getDefaultState()):Blocks.AIR.getDefaultState()));
                if(shell&&(dx+dz)%2==0)set(w,r,cx+dx,H+6,cz+dz,Blocks.QUARTZ_SLAB);}
            for(int l=0;l<=4;l++){int rr=3-l;if(rr<0){set(w,r,cx,H+6+l,cz,Blocks.GOLD_BLOCK);set(w,r,cx,H+7+l,cz,Blocks.LIGHTNING_ROD);break;}
                for(int dx=-rr;dx<=rr;dx++)for(int dz=-rr;dz<=rr;dz++){double d=Math.hypot(dx,dz);if(d>rr+.5||d<rr-.6&&rr>0)continue;
                    if(rr==0){set(w,r,cx+dx,H+6+l,cz+dz,Blocks.DARK_PRISMARINE);continue;}
                    var face=Math.abs(dx)>=Math.abs(dz)?(dx>0?Direction.WEST:Direction.EAST):(dz>0?Direction.NORTH:Direction.SOUTH);
                    set(w,r,cx+dx,H+6+l,cz+dz,Blocks.DARK_PRISMARINE_STAIRS.getDefaultState().with(StairsBlock.FACING,face));}}
        }
        // Pórtico: degraus, colunas, a grande porta, uma sacada com estandartes.
        for(int x=mid-3;x<=mid+3;x++){set(w,r,x,1,z1+1,Blocks.QUARTZ_STAIRS.getDefaultState().with(StairsBlock.FACING,Direction.NORTH));
            if(Math.abs(x-mid)==3)for(int y=1;y<=7;y++)set(w,r,x,y,z1+2,Blocks.QUARTZ_PILLAR);
            set(w,r,x,8,z1+2,Blocks.QUARTZ_SLAB.getDefaultState().with(SlabBlock.TYPE,SlabType.BOTTOM));set(w,r,x,8,z1+1,Blocks.CHISELED_QUARTZ_BLOCK);}
        for(int x=mid-1;x<=mid+1;x++)for(int y=1;y<=4;y++)set(w,r,x,y,z1,y==4?Blocks.CHISELED_QUARTZ_BLOCK.getDefaultState():Blocks.AIR.getDefaultState());
        for(int x=mid-3;x<=mid+3;x++)set(w,r,x,9,z1+2,Blocks.IRON_BARS);
        for(int x:new int[]{mid-2,mid+2})banner(w,r,x,7,z1+3,Direction.SOUTH);
        // A sala do trono: um tapete vermelho até o trono, estandartes, lustres.
        for(int z=z0+1;z<z1;z++)set(w,r,mid,1,z,Blocks.RED_CARPET);
        int tz=z0+2;set(w,r,mid,1,tz,Blocks.GOLD_BLOCK);set(w,r,mid,2,tz,Blocks.QUARTZ_STAIRS.getDefaultState().with(StairsBlock.FACING,Direction.NORTH));
        set(w,r,mid,3,tz-1,Blocks.GOLD_BLOCK);set(w,r,mid-1,2,tz,Blocks.QUARTZ_SLAB);set(w,r,mid+1,2,tz,Blocks.QUARTZ_SLAB);
        for(int x=mid-1;x<=mid+1;x++)set(w,r,x,1,tz+1,Blocks.QUARTZ_STAIRS.getDefaultState().with(StairsBlock.FACING,Direction.SOUTH));
        for(int x:new int[]{mid-3,mid+3})banner(w,r,x,5,z0+1,Direction.SOUTH);
        for(int x=x0+4;x<x1;x+=8)for(int z=z0+4;z<z1;z+=6){set(w,r,x,8,z,Blocks.CHAIN);set(w,r,x,7,z,Blocks.LANTERN.getDefaultState().with(LanternBlock.HANGING,true));}
        for(int x=x0+2;x<x1-1;x+=4){set(w,r,x,1,z0+1,Blocks.BOOKSHELF);set(w,r,x,1,z1-1,Blocks.POTTED_AZALEA_BUSH);}
        for(int x=x0+2;x<x1;x+=6)for(int z=z0+3;z<z1;z+=5){set(w,r,x,10,z,Blocks.LANTERN);}
        for(int y=1;y<=8;y++)set(w,r,x1-2,y,z0+1,Blocks.LADDER.getDefaultState().with(LadderBlock.FACING,Direction.SOUTH));
    }

    /** O templo: uma nave longa de pedra clara com contrafortes e vitrais coloridos, um campanário nos fundos. */
    private static void temple(ServerWorld w,CityRegion r,int bx,int bz){
        int x0=bx+9,x1=bx+23,z0=bz+6,z1=bz+28,mid=(x0+x1)/2,H=11;
        for(int x=bx;x<=bx+32;x++)for(int z=bz;z<=bz+32;z++){
            set(w,r,x,0,z,Math.abs(x-mid)<=2&&z>z1?Blocks.POLISHED_ANDESITE.getDefaultState():Blocks.GRASS_BLOCK.getDefaultState());
            if((x==bx||x==bx+32||z==bz)&&!(Math.abs(x-mid)<=2)){set(w,r,x,1,z,Blocks.STONE_BRICK_WALL);}
            else if(z==bz+32&&Math.abs(x-mid)>2){set(w,r,x,1,z,Blocks.STONE_BRICK_WALL);}
            else if(x>bx&&x<bx+32&&z>bz&&(x<x0-2||x>x1+2)&&hash(x,z)%11==0)set(w,r,x,1,z,flower(hash(z,x)));
        }
        Block[] glass={Blocks.BLUE_STAINED_GLASS_PANE,Blocks.YELLOW_STAINED_GLASS_PANE,Blocks.WHITE_STAINED_GLASS_PANE,Blocks.LIGHT_BLUE_STAINED_GLASS_PANE};
        for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++){
            boolean edge=x==x0||x==x1||z==z0||z==z1;
            set(w,r,x,0,z,edge?Blocks.STONE_BRICKS:Math.abs(x-mid)<=1?Blocks.POLISHED_DIORITE:Blocks.POLISHED_ANDESITE);
            for(int y=1;y<=H;y++){
                BlockState s=Blocks.AIR.getDefaultState();
                if(edge){s=(y==1?Blocks.POLISHED_ANDESITE:y==H?Blocks.CHISELED_STONE_BRICKS:Blocks.CALCITE).getDefaultState();
                    if((x==x0||x==x1)&&(z-z0)%4==2&&y>=3&&y<=8)s=glass[Math.floorMod(y+z,glass.length)].getDefaultState().with(PaneBlock.NORTH,true).with(PaneBlock.SOUTH,true);}
                set(w,r,x,y,z,s);
            }
            // Contrafortes entre as janelas.
            if((x==x0||x==x1)&&(z-z0)%4==0)for(int y=1;y<=7;y++){int ox=x==x0?-1:1;set(w,r,x+ox,y,z,y==7?Blocks.STONE_BRICK_SLAB.getDefaultState():Blocks.STONE_BRICKS.getDefaultState());if(y<=4)set(w,r,x+2*ox,y,z,y==4?Blocks.STONE_BRICK_SLAB.getDefaultState():Blocks.STONE_BRICKS.getDefaultState());}
        }
        // Telhado íngreme ao longo da nave.
        int span=x1-x0+2,half=(span+1)/2;
        for(int i=0;i<=half;i++){int l=x0-1+i,rr=x1+1-i,y=H+1+i;
            for(int z=z0-1;z<=z1+1;z++){
                if(l<rr){set(w,r,l,y,z,Blocks.DEEPSLATE_TILE_STAIRS.getDefaultState().with(StairsBlock.FACING,Direction.EAST));set(w,r,rr,y,z,Blocks.DEEPSLATE_TILE_STAIRS.getDefaultState().with(StairsBlock.FACING,Direction.WEST));}
                else if(l==rr){set(w,r,l,y,z,Blocks.DEEPSLATE_TILES);set(w,r,l,y+1,z,Blocks.DEEPSLATE_TILE_SLAB);}
                if(z==z0||z==z1)for(int x=Math.max(x0,l+1);x<=Math.min(x1,rr-1);x++)set(w,r,x,y,z,Blocks.CALCITE);
            }}
        // Fachada: uma porta ogival, uma rosácea acima dela.
        for(int x=mid-1;x<=mid+1;x++)for(int y=1;y<=5;y++)set(w,r,x,y,z1,y==5&&x!=mid?Blocks.CHISELED_STONE_BRICKS.getDefaultState():Blocks.AIR.getDefaultState());
        for(int x=mid-2;x<=mid+2;x++)set(w,r,x,0,z1+1,Blocks.STONE_BRICK_STAIRS.getDefaultState().with(StairsBlock.FACING,Direction.NORTH));
        for(int dx=-3;dx<=3;dx++)for(int dy=-3;dy<=3;dy++){double d=Math.hypot(dx,dy);int y=H+3+dy;
            if(d<=3.2)set(w,r,mid+dx,y,z1,d>2.4?Blocks.CHISELED_STONE_BRICKS.getDefaultState():(d<1?Blocks.YELLOW_STAINED_GLASS_PANE:(dx+dy)%2==0?Blocks.BLUE_STAINED_GLASS_PANE:Blocks.WHITE_STAINED_GLASS_PANE).getDefaultState().with(PaneBlock.EAST,true).with(PaneBlock.WEST,true));}
        lamp(w,r,mid-3,z1+3,4);lamp(w,r,mid+3,z1+3,4);
        // Bancos, corredor, altar, velas e lustres.
        for(int z=z0+6;z<z1-1;z+=2)for(int x=x0+1;x<x1;x++)if(Math.abs(x-mid)>1)set(w,r,x,1,z,Blocks.DARK_OAK_STAIRS.getDefaultState().with(StairsBlock.FACING,Direction.SOUTH));
        for(int z=z0+3;z<z1;z++)set(w,r,mid,1,z,Blocks.RED_CARPET);
        for(int x=mid-2;x<=mid+2;x++){set(w,r,x,1,z0+3,Blocks.CHISELED_QUARTZ_BLOCK);set(w,r,x,2,z0+3,Math.abs(x-mid)==2?Blocks.CANDLE.getDefaultState().with(CandleBlock.CANDLES,4).with(CandleBlock.LIT,true):x==mid?Blocks.GOLD_BLOCK.getDefaultState():Blocks.AIR.getDefaultState());}
        set(w,r,mid,1,z0+1,Blocks.LECTERN);
        for(int x:new int[]{mid-3,mid+3})banner(w,r,x,6,z0+1,Direction.SOUTH);
        for(int z=z0+5;z<z1;z+=6){set(w,r,mid,H-1,z,Blocks.CHAIN);set(w,r,mid,H-2,z,Blocks.CHAIN);set(w,r,mid,H-3,z,Blocks.LANTERN.getDefaultState().with(LanternBlock.HANGING,true));}
        for(int z=z0+2;z<z1;z+=4){set(w,r,x0+1,1,z,Blocks.CANDLE.getDefaultState().with(CandleBlock.CANDLES,3).with(CandleBlock.LIT,true));set(w,r,x1-1,1,z,Blocks.CANDLE.getDefaultState().with(CandleBlock.CANDLES,3).with(CandleBlock.LIT,true));}
        // Campanário atrás da abside.
        int tx=mid,tz=z0-3;
        for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++){boolean edge=Math.abs(dx)==2||Math.abs(dz)==2;
            for(int y=0;y<=24;y++){BlockState s;
                if(y==0)s=Blocks.STONE_BRICKS.getDefaultState();
                else if(edge)s=(y>=18&&y<=21&&dx!=-2&&dx!=2&&(Math.abs(dz)==2)||y>=18&&y<=21&&dz!=-2&&dz!=2&&Math.abs(dx)==2)?Blocks.AIR.getDefaultState():((Math.abs(dx)==2&&Math.abs(dz)==2)?Blocks.CHISELED_STONE_BRICKS:Blocks.STONE_BRICKS).getDefaultState();
                else s=(y==17||y==24?Blocks.SPRUCE_PLANKS:Blocks.AIR).getDefaultState();
                set(w,r,tx+dx,y,tz+dz,s);}}
        set(w,r,tx,22,tz,Blocks.OAK_FENCE);set(w,r,tx,21,tz,Blocks.BELL.getDefaultState().with(BellBlock.ATTACHMENT,Attachment.CEILING));
        for(int l=0;l<=3;l++){int rr=3-l,y=25+l*2;
            for(int dx=-rr;dx<=rr;dx++)for(int dz=-rr;dz<=rr;dz++){if(Math.max(Math.abs(dx),Math.abs(dz))!=rr)continue;
                var face=Math.abs(dx)>=Math.abs(dz)?(dx>0?Direction.WEST:Direction.EAST):(dz>0?Direction.NORTH:Direction.SOUTH);
                set(w,r,tx+dx,y,tz+dz,rr==0?Blocks.DEEPSLATE_TILES.getDefaultState():Blocks.DEEPSLATE_TILE_STAIRS.getDefaultState().with(StairsBlock.FACING,face));
                if(rr>0)set(w,r,tx+dx,y+1,tz+dz,Blocks.DEEPSLATE_TILES);}}
        set(w,r,tx,32,tz,Blocks.GOLD_BLOCK);set(w,r,tx,33,tz,Blocks.LIGHTNING_ROD);
    }

    /** Onde ficam os feirantes do mercado (atrás dos balcões das barracas), relativo ao centro. */
    static final int[][] STALLS={{50,51},{58,51},{66,51},{50,67},{58,67},{66,67}};
    /** O mercado: largo de pedras, doze barracas listradas com mercadorias, um poço coberto, caixotes e feno. */
    private static void market(ServerWorld w,CityRegion r,int bx,int bz){
        DyeColor[][] stripes={{DyeColor.RED,DyeColor.WHITE},{DyeColor.BLUE,DyeColor.YELLOW},{DyeColor.GREEN,DyeColor.WHITE},{DyeColor.ORANGE,DyeColor.BROWN},{DyeColor.PURPLE,DyeColor.WHITE},{DyeColor.CYAN,DyeColor.WHITE}};
        for(int x=bx;x<=bx+32;x++)for(int z=bz;z<=bz+32;z++)set(w,r,x,0,z,hash(x,z)%7==0?Blocks.ANDESITE:(x+z)%2==0?Blocks.COBBLESTONE:Blocks.STONE_BRICKS);
        Block[] goods={Blocks.MELON,Blocks.PUMPKIN,Blocks.HAY_BLOCK,Blocks.BARREL,Blocks.COMPOSTER,Blocks.BEE_NEST,Blocks.CARVED_PUMPKIN,Blocks.DRIED_KELP_BLOCK};
        int i=0;
        for(int row:new int[]{bz+5,bz+21})for(int col=bx+4;col<=bx+24;col+=8){
            int s=i%stripes.length;var a=stripes[s][0];var b=stripes[s][1];i++;
            // Uma barraca 5x4: postes nos cantos, toldo listrado, balcão de mercadorias na frente.
            for(int dx=0;dx<5;dx++)for(int dz=0;dz<4;dz++){
                if((dx==0||dx==4)&&(dz==0||dz==3))for(int y=1;y<=3;y++)set(w,r,col+dx,y,row+dz,Blocks.SPRUCE_FENCE);
                set(w,r,col+dx,4,row+dz,CapitalBuildings.wool(dx%2==0?a:b));
            }
            for(int dx=1;dx<4;dx++){set(w,r,col+dx,1,row,goods[(i*3+dx)%goods.length]);}
            set(w,r,col+1,2,row,Blocks.CANDLE.getDefaultState().with(CandleBlock.LIT,false));
            set(w,r,col+2,3,row+1,Blocks.LANTERN.getDefaultState().with(LanternBlock.HANGING,true));
        }
        // O poço no meio.
        int cx=bx+16,cz=bz+16;
        for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++){
            set(w,r,cx+dx,0,cz+dz,dx==0&&dz==0?Blocks.WATER:Blocks.STONE_BRICKS);
            if(dx!=0||dz!=0)set(w,r,cx+dx,1,cz+dz,Blocks.STONE_BRICK_WALL);
            if(Math.abs(dx)==1&&Math.abs(dz)==1){set(w,r,cx+dx,2,cz+dz,Blocks.SPRUCE_FENCE);set(w,r,cx+dx,3,cz+dz,Blocks.SPRUCE_FENCE);}
            set(w,r,cx+dx,4,cz+dz,Blocks.SPRUCE_SLAB);
        }
        for(int y=-1;y>=-4;y--)set(w,r,cx,y,cz,Blocks.WATER);set(w,r,cx,-5,cz,Blocks.STONE_BRICKS);
        set(w,r,cx,3,cz,Blocks.CHAIN);
        // Caixotes, feno, barris e lampiões pela borda; árvores nos cantos.
        for(int k=0;k<14;k++){int x=bx+2+hash(k,7)%29,z=bz+(k%2==0?2:30);if(get(w,r,x,1,z).isAir())set(w,r,x,1,z,goods[k%goods.length]);}
        for(int[] c:new int[][]{{bx+2,bz+2},{bx+30,bz+2},{bx+2,bz+30},{bx+30,bz+30}}){set(w,r,c[0],0,c[1],Blocks.GRASS_BLOCK);tree(w,r,c[0],c[1],hash(c[0],c[1])%3);}
        for(int x=bx+8;x<=bx+24;x+=8){lamp(w,r,x,bz+14,4);lamp(w,r,x,bz+18,4);}
    }

    /** O parque: uma sebe em volta, caminhos de cascalho, um lago com ponte, um coreto, árvores, flores e bancos. */
    private static void park(ServerWorld w,CityRegion r,int bx,int bz){
        int cx=bx+16,cz=bz+16;
        for(int x=bx;x<=bx+32;x++)for(int z=bz;z<=bz+32;z++){
            int dx=x-cx,dz=z-cz;boolean edge=x==bx||x==bx+32||z==bz||z==bz+32;boolean gap=Math.abs(dx)<=1||Math.abs(dz)<=1;
            double d=Math.hypot(dx+5,dz+3);
            boolean walk=Math.abs(dx)<=1&&!(d<=6.5)||Math.abs(dz)<=1&&!(d<=6.5)||Math.abs(Math.hypot(dx,dz)-12)<=.7;
            set(w,r,x,0,z,walk?Blocks.GRAVEL:Blocks.GRASS_BLOCK);
            if(d<=6.5){set(w,r,x,0,z,Blocks.WATER);set(w,r,x,-1,z,d<=5?Blocks.WATER:Blocks.CLAY);set(w,r,x,-2,z,Blocks.CLAY);if(hash(x,z)%9==0&&d<=5)set(w,r,x,1,z,Blocks.LILY_PAD);continue;}
            if(edge&&!gap){set(w,r,x,1,z,Blocks.OAK_LEAVES.getDefaultState().with(LeavesBlock.PERSISTENT,true));set(w,r,x,2,z,hash(x,z)%5==0?Blocks.FLOWERING_AZALEA_LEAVES.getDefaultState().with(LeavesBlock.PERSISTENT,true):Blocks.AIR.getDefaultState());continue;}
            if(!walk&&!edge){int k=hash(x,z)%23;if(k<4)set(w,r,x,1,z,flower(hash(z,x)));else if(k==4)set(w,r,x,1,z,Blocks.SHORT_GRASS);}
        }
        // Uma ponte de tábuas no lado estreito do lago.
        for(int x=cx-12;x<=cx+1;x++){if(get(w,r,x,0,cz).isOf(Blocks.WATER)||get(w,r,x,0,cz).isOf(Blocks.LILY_PAD)){set(w,r,x,1,cz,Blocks.AIR);set(w,r,x,0,cz,Blocks.SPRUCE_PLANKS);set(w,r,x,1,cz-1,Blocks.SPRUCE_FENCE);set(w,r,x,1,cz+1,Blocks.SPRUCE_FENCE);}}
        // O coreto: oito postes, um anel de bancos, telhado pontudo com uma lanterna.
        int gx=cx+8,gz=cz+8;
        for(int dx=-3;dx<=3;dx++)for(int dz=-3;dz<=3;dz++){double d=Math.hypot(dx,dz);if(d>3.4)continue;set(w,r,gx+dx,0,gz+dz,Blocks.SMOOTH_STONE);
            if(d>2.5&&(Math.abs(dx)==Math.abs(dz)||dx==0||dz==0)&&!(dz==-3&&dx==0))for(int y=1;y<=3;y++)set(w,r,gx+dx,y,gz+dz,Blocks.DARK_OAK_FENCE);}
        for(int l=0;l<=4;l++){int rr=4-l;for(int dx=-rr;dx<=rr;dx++)for(int dz=-rr;dz<=rr;dz++){double d=Math.hypot(dx,dz);if(d>rr+.5||d<rr-.6&&rr>0)continue;
            if(rr==0){set(w,r,gx,4+l,gz,Blocks.DARK_OAK_PLANKS);continue;}
            var face=Math.abs(dx)>=Math.abs(dz)?(dx>0?Direction.WEST:Direction.EAST):(dz>0?Direction.NORTH:Direction.SOUTH);
            set(w,r,gx+dx,4+l,gz+dz,Blocks.DARK_OAK_STAIRS.getDefaultState().with(StairsBlock.FACING,face));}}
        set(w,r,gx,3,gz,Blocks.LANTERN.getDefaultState().with(LanternBlock.HANGING,true));
        for(var d:Direction.Type.HORIZONTAL)if(d!=Direction.NORTH)set(w,r,gx+d.getOffsetX()*2,1,gz+d.getOffsetZ()*2,Blocks.SPRUCE_STAIRS.getDefaultState().with(StairsBlock.FACING,d));
        // Árvores em toda a volta, bancos ao longo dos caminhos, lampiões.
        int[][] trees={{-12,-12},{12,-12},{-12,12},{-6,10},{4,-9},{10,2},{-11,1},{0,13},{13,13},{-13,-4},{7,-13},{-4,-13}};
        for(int k=0;k<trees.length;k++){int x=cx+trees[k][0],z=cz+trees[k][1];if(get(w,r,x,0,z).isOf(Blocks.GRASS_BLOCK))tree(w,r,x,z,k%3);}
        for(int k=-10;k<=10;k+=5)if(k!=0){set(w,r,cx+2,1,cz+k,Blocks.SPRUCE_STAIRS.getDefaultState().with(StairsBlock.FACING,Direction.EAST));set(w,r,cx+k,1,cz-2,Blocks.SPRUCE_STAIRS.getDefaultState().with(StairsBlock.FACING,Direction.NORTH));}
        for(int[] l:new int[][]{{-2,-8},{2,8},{-8,2},{8,-2},{-2,14},{14,-2}})lamp(w,r,cx+l[0],cz+l[1],4);
    }

    // ---------------------------------------------------------------- jardins e mobiliário urbano

    /** Uma célula de jardim atrás das casas: hortas, árvores frutíferas, poços, feno, flores e grama. */
    static void yard(ServerWorld w,CityRegion r,CapitalCity.Plan p,int x,int z){
        int h=hash(x,z);
        if(!get(w,r,x,1,z).isAir())return;
        set(w,r,x,0,z,Blocks.GRASS_BLOCK);
        // Canteiros numa grade de 6 blocos onde um 5x5 inteiro é jardim.
        if(Math.floorMod(x,6)==0&&Math.floorMod(z,6)==0&&all(p,x-2,z-2,x+2,z+2)){
            switch(h%5){
                case 0,1->{ // uma horta em volta de um buraco d'água
                    Block crop=new Block[]{Blocks.WHEAT,Blocks.CARROTS,Blocks.POTATOES,Blocks.BEETROOTS}[h%4];
                    for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++){
                        if(dx==0&&dz==0){set(w,r,x,0,z,Blocks.WATER);continue;}
                        if(Math.abs(dx)==2||Math.abs(dz)==2){if(get(w,r,x+dx,1,z+dz).isAir())set(w,r,x+dx,1,z+dz,Blocks.SPRUCE_FENCE);set(w,r,x+dx,0,z+dz,Blocks.COARSE_DIRT);continue;}
                        set(w,r,x+dx,0,z+dz,Blocks.FARMLAND.getDefaultState().with(FarmlandBlock.MOISTURE,7));
                        var state=crop.getDefaultState();if(crop instanceof CropBlock c)state=c.withAge(c.getMaxAge());set(w,r,x+dx,1,z+dz,state);
                    }
                    set(w,r,x,1,z-2,Blocks.SPRUCE_FENCE_GATE.getDefaultState().with(FenceGateBlock.FACING,Direction.NORTH));
                }
                case 2->tree(w,r,x,z,h%3);
                case 3->{for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++){set(w,r,x+dx,0,z+dz,dx==0&&dz==0?Blocks.WATER:Blocks.COBBLESTONE);if(dx!=0||dz!=0)set(w,r,x+dx,1,z+dz,Blocks.COBBLESTONE_WALL);}
                    for(int y=-1;y>=-3;y--)set(w,r,x,y,z,Blocks.WATER);set(w,r,x,-4,z,Blocks.COBBLESTONE);
                    for(int dx:new int[]{-1,1}){set(w,r,x+dx,2,z,Blocks.OAK_FENCE);set(w,r,x+dx,3,z,Blocks.OAK_FENCE);}for(int dx=-1;dx<=1;dx++)set(w,r,x+dx,4,z,Blocks.OAK_SLAB);}
                default->{set(w,r,x,1,z,Blocks.HAY_BLOCK);set(w,r,x+1,1,z,Blocks.HAY_BLOCK);set(w,r,x,2,z,Blocks.HAY_BLOCK);set(w,r,x-1,1,z,Blocks.COMPOSTER);}
            }
            return;
        }
        int k=h%40;
        if(k<5)set(w,r,x,1,z,flower(h/40));
        else if(k<11)set(w,r,x,1,z,Blocks.SHORT_GRASS);
        else if(k==11)set(w,r,x,1,z,Blocks.OAK_LEAVES.getDefaultState().with(LeavesBlock.PERSISTENT,true));
    }
    private static boolean all(CapitalCity.Plan p,int x0,int z0,int x1,int z1){for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++)if(p.at(x,z)!=CapitalCity.YARD)return false;return true;}
    static BlockState flower(int h){
        Block[] f={Blocks.POPPY,Blocks.DANDELION,Blocks.CORNFLOWER,Blocks.AZURE_BLUET,Blocks.OXEYE_DAISY,Blocks.ALLIUM,Blocks.RED_TULIP,Blocks.WHITE_TULIP,Blocks.PINK_TULIP,Blocks.LILY_OF_THE_VALLEY,Blocks.BLUE_ORCHID};
        return f[Math.floorMod(h,f.length)].getDefaultState();
    }
    /** Uma árvore pequena e redonda: carvalho, bétula ou cerejeira. */
    static void tree(ServerWorld w,CityRegion r,int x,int z,int kind){
        Block log=kind==0?Blocks.OAK_LOG:kind==1?Blocks.BIRCH_LOG:Blocks.CHERRY_LOG,leaves=kind==0?Blocks.OAK_LEAVES:kind==1?Blocks.BIRCH_LEAVES:Blocks.CHERRY_LEAVES;
        int h=4+Math.floorMod(x*7+z,2);
        for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++)for(int y=h-1;y<=h+2;y++){
            double d=Math.hypot(dx,dz)+Math.abs(y-h-.3)*.9;if(d>2.6)continue;
            if(get(w,r,x+dx,y,z+dz).isAir())set(w,r,x+dx,y,z+dz,leaves.getDefaultState().with(LeavesBlock.PERSISTENT,true));}
        for(int y=1;y<=h;y++)set(w,r,x,y,z,log);
        set(w,r,x,0,z,Blocks.GRASS_BLOCK);
    }
    /** Um poste de luz: base de pedra, haste escura de ferro e carvalho, uma lanterna no topo. */
    static void lamp(ServerWorld w,CityRegion r,int x,int z,int height){
        set(w,r,x,1,z,Blocks.STONE_BRICK_WALL);for(int y=2;y<height;y++)set(w,r,x,y,z,Blocks.DARK_OAK_FENCE);set(w,r,x,height,z,Blocks.LANTERN);
    }
    /** Postes ao longo das avenidas e nas esquinas, floreiras entre eles, nunca em frente a uma porta. */
    static void furniture(ServerWorld w,CityRegion r,CapitalCity.Plan p){
        for(int a=24;a<=99;a++)for(int sign:new int[]{-1,1})for(int side:new int[]{-4,4}){
            int along=sign*a;
            // Avenida norte-sul (x = lado), avenida leste-oeste (z = lado).
            for(int axis=0;axis<2;axis++){
                int x=axis==0?side:along,z=axis==0?along:side;
                if(CapitalCity.avenue(x,z)&&p.at(x,z)==CapitalCity.STREET&&!crossing(x,z)&&!door(w,r,x+(axis==0?Integer.signum(side):0),z+(axis==1?Integer.signum(side):0))&&!door(w,r,x+(axis==1?1:0),z+(axis==0?1:0))&&!door(w,r,x-(axis==1?1:0),z-(axis==0?1:0))){
                    if(Math.floorMod(a,12)==0)lamp(w,r,x,z,4);
                    else if(Math.floorMod(a,12)==6){set(w,r,x,0,z,Blocks.ROOTED_DIRT);set(w,r,x,1,z,(a/12)%2==0?Blocks.FLOWERING_AZALEA:Blocks.AZALEA);}
                }
            }
        }
        // Cantos de cada cruzamento de ruas.
        int[] lines={-78,-40,40,78};
        for(int cx:lines)for(int cz:lines)for(int sx:new int[]{-1,1})for(int sz:new int[]{-1,1}){int x=cx+sx*2,z=cz+sz*2;if(p.at(x,z)==CapitalCity.STREET&&!door(w,r,x+sx,z)&&!door(w,r,x,z+sz))lamp(w,r,x,z,3);}
        for(int c:lines)for(int s:new int[]{-1,1})for(int t:new int[]{-1,1}){
            // Onde as ruas encontram as avenidas.
            int x=c+s*2,z=t*4;if(p.at(x,z)==CapitalCity.STREET&&!door(w,r,x,z+t))lamp(w,r,x,z,3);
            x=t*4;z=c+s*2;if(p.at(x,z)==CapitalCity.STREET&&!door(w,r,x+t,z))lamp(w,r,x,z,3);
        }
        // O anel viário: postes do lado da muralha, flores e árvores jovens na margem.
        for(int t=-104;t<=104;t+=13)for(int[] s:new int[][]{{0,-1},{0,1},{-1,0},{1,0}}){int x=s[0]==0?t:s[0]*106,z=s[1]==0?t:s[1]*106;if(Math.abs(t)>8)lamp(w,r,x,z,4);}
        for(int t=-108;t<=108;t++)for(int[] s:new int[][]{{0,-1},{0,1},{-1,0},{1,0}})for(int d=107;d<=109;d++){
            int x=s[0]==0?t:s[0]*d,z=s[1]==0?t:s[1]*d;if(Math.abs(t)<=8||!get(w,r,x,1,z).isAir())continue;
            int h=hash(x,z)%30;if(h<5)set(w,r,x,1,z,flower(h));else if(h<9)set(w,r,x,1,z,Blocks.SHORT_GRASS);else if(h==9&&d==108&&Math.floorMod(t,13)==6)tree(w,r,x,z,hash(z,x)%3);
        }
    }
    private static boolean crossing(int x,int z){int[] l={-78,-40,40,78};for(int c:l)if(Math.abs(Math.abs(x)-Math.abs(c))<=3||Math.abs(Math.abs(z)-Math.abs(c))<=3)return true;return false;}
    private static boolean door(ServerWorld w,CityRegion r,int x,int z){var s=get(w,r,x,1,z);return s.getBlock() instanceof DoorBlock||!s.isAir()&&s.getBlock() instanceof FenceGateBlock;}
    private CapitalLandmarks(){}
}

package com.aetheria.city;

import net.minecraft.block.*;
import net.minecraft.block.entity.HangingSignBlockEntity;
import net.minecraft.block.entity.LootableContainerBlockEntity;
import net.minecraft.block.enums.*;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.decoration.ItemFrameEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.loot.LootTables;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.DyeColor;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import java.util.List;
import java.util.Random;

/**
 * As casas e lojas de Valcoroa (CapitalCity). Casas geminadas ficam parede com parede ao longo de cada rua: chalés de um
 * pavimento, sobrados de enxaimel, casas estreitas de pedra com cinco andares, casas de mercador de tijolo e solares largos,
 * cada uma tirada da seed do seu lote. As sete grandes lojas em volta da praça têm um balcão com o lojista atrás
 * e as mercadorias à mostra: suportes de armadura com armaduras de gema, espadas e arcos nas paredes, anéis sobre veludo.
 */
final class CapitalBuildings {
    static final int FLAGS=Block.NOTIFY_LISTENERS|Block.SKIP_DROPS|Block.FORCE_STATE;
    static final String TAG="aetheria_capital";

    /** Referencial local de um lote: x corre ao longo da rua (da esquerda para a direita, visto dela), z para trás a partir da fachada, y para cima a partir do piso. */
    static final class Frame {
        final ServerWorld w;final BlockPos origin;final BlockRotation rot;final int W,D;
        Frame(ServerWorld w,int cornerX,int y,int cornerZ,int sx,int sz,Direction front){
            this.w=w;
            rot=switch(front){case SOUTH->BlockRotation.CLOCKWISE_180;case EAST->BlockRotation.CLOCKWISE_90;case WEST->BlockRotation.COUNTERCLOCKWISE_90;default->BlockRotation.NONE;};
            W=front.getAxis()==Direction.Axis.Z?sx:sz;D=front.getAxis()==Direction.Axis.Z?sz:sx;
            var a=new BlockPos(0,0,0).rotate(rot);var c=new BlockPos(W-1,0,D-1).rotate(rot);
            origin=new BlockPos(cornerX-Math.min(a.getX(),c.getX()),y,cornerZ-Math.min(a.getZ(),c.getZ()));
        }
        BlockPos at(int x,int y,int z){return origin.add(new BlockPos(x,y,z).rotate(rot));}
        void set(int x,int y,int z,BlockState s){var p=at(x,y,z);var rs=s.rotate(rot);if(!w.getBlockState(p).equals(rs))w.setBlockState(p,rs,FLAGS);}
        void set(int x,int y,int z,Block b){set(x,y,z,b.getDefaultState());}
        /** Só em ar ou plantas: beirais e arremates nunca invadem o vizinho. */
        void soft(int x,int y,int z,BlockState s){var cur=get(x,y,z);if(cur.isAir()||cur.isReplaceable()||cur.isIn(net.minecraft.registry.tag.BlockTags.LEAVES))set(x,y,z,s);}
        BlockState get(int x,int y,int z){return w.getBlockState(at(x,y,z));}
        Direction dir(Direction local){return rot.rotate(local);}
    }

    enum Walls{TIMBER,BRICK,STONE,PLASTER}
    /** Ofícios do térreo das casas comuns; os que têm nome penduram uma placa. */
    enum Trade{HOME(null),BAKERY("Padaria"),TAILOR("Alfaiataria"),FLORIST("Floricultura"),COBBLER("Sapateiro"),CARPENTER("Carpintaria"),SCRIBE("Copista"),CANDLES("Velaria"),BOOKS("Livraria"),CLOCKS("Relojoeiro");
        final String sign;Trade(String sign){this.sign=sign;}}

    record House(int floors,Walls walls,boolean jetty,Block base,Block baseAlt,Block frame,Block beam,Block plaster,Block[] roof,boolean ridgeBack,boolean flat,
                 Trade trade,Block floor,Block door,Block trapdoor,Block bed,Block carpet,DyeColor color,boolean balcony){}

    private static final Block[] PLASTERS={Blocks.CALCITE,Blocks.WHITE_TERRACOTTA,Blocks.YELLOW_TERRACOTTA,Blocks.SMOOTH_SANDSTONE,Blocks.LIGHT_GRAY_TERRACOTTA,Blocks.ORANGE_TERRACOTTA,Blocks.PACKED_MUD,Blocks.TERRACOTTA};
    private static final Block[][] ROOFS={
        {Blocks.DEEPSLATE_TILE_STAIRS,Blocks.DEEPSLATE_TILE_SLAB,Blocks.DEEPSLATE_TILES},{Blocks.BRICK_STAIRS,Blocks.BRICK_SLAB,Blocks.BRICKS},
        {Blocks.DARK_OAK_STAIRS,Blocks.DARK_OAK_SLAB,Blocks.DARK_OAK_PLANKS},{Blocks.SPRUCE_STAIRS,Blocks.SPRUCE_SLAB,Blocks.SPRUCE_PLANKS},
        {Blocks.MUD_BRICK_STAIRS,Blocks.MUD_BRICK_SLAB,Blocks.MUD_BRICKS},{Blocks.POLISHED_GRANITE_STAIRS,Blocks.POLISHED_GRANITE_SLAB,Blocks.POLISHED_GRANITE},
        {Blocks.RED_NETHER_BRICK_STAIRS,Blocks.RED_NETHER_BRICK_SLAB,Blocks.RED_NETHER_BRICKS},{Blocks.DEEPSLATE_TILE_STAIRS,Blocks.DEEPSLATE_TILE_SLAB,Blocks.DEEPSLATE_TILES}};
    private static final DyeColor[] COLORS={DyeColor.BLUE,DyeColor.RED,DyeColor.GREEN,DyeColor.YELLOW,DyeColor.PURPLE,DyeColor.CYAN,DyeColor.ORANGE,DyeColor.LIGHT_BLUE};

    /** Uma casa para um lote de `W` de largura; `zone` 0 praça, 1 avenida, 2 rua, 3 junto à muralha: quanto mais perto do centro, mais alta e rica. */
    static House design(Random rnd,int W,int zone){
        int floors=switch(zone){
            case 0,1->3+rnd.nextInt(3);
            case 2->{int r=rnd.nextInt(20);yield r<3?1:r<9?2:r<16?3:4;}
            default->{int r=rnd.nextInt(10);yield r<4?1:r<8?2:3;}
        };
        if(W<=5)floors=Math.max(floors,zone<=1?4:2);           // as casas mais estreitas crescem para cima
        if(W>=11)floors=Math.min(floors,3);
        Walls walls;int r=rnd.nextInt(10);
        if(floors>=4)walls=r<5?Walls.STONE:r<8?Walls.BRICK:Walls.PLASTER;
        else walls=r<4?Walls.TIMBER:r<6?Walls.BRICK:r<8?Walls.PLASTER:Walls.STONE;
        Block base,baseAlt;
        switch(walls){
            case BRICK->{base=Blocks.BRICKS;baseAlt=rnd.nextBoolean()?Blocks.STONE_BRICKS:Blocks.POLISHED_ANDESITE;}
            case STONE->{int s=rnd.nextInt(3);base=s==0?Blocks.STONE_BRICKS:s==1?Blocks.POLISHED_ANDESITE:Blocks.TUFF_BRICKS;baseAlt=s==2?Blocks.CHISELED_TUFF_BRICKS:Blocks.CHISELED_STONE_BRICKS;}
            default->{int s=rnd.nextInt(3);base=s==0?Blocks.COBBLESTONE:s==1?Blocks.STONE_BRICKS:Blocks.MOSSY_STONE_BRICKS;baseAlt=Blocks.POLISHED_ANDESITE;}
        }
        boolean dark=rnd.nextBoolean();
        Block frame=dark?Blocks.DARK_OAK_LOG:Blocks.SPRUCE_LOG,beam=dark?Blocks.STRIPPED_DARK_OAK_LOG:Blocks.STRIPPED_SPRUCE_LOG;
        Block plaster=PLASTERS[rnd.nextInt(PLASTERS.length)];
        Block[] roof=ROOFS[rnd.nextInt(ROOFS.length)];
        boolean ridgeBack=W<=7||W<=9&&rnd.nextBoolean();
        boolean flat=walls==Walls.STONE&&floors>=3&&rnd.nextInt(4)==0;
        Trade trade=Trade.HOME;
        if(rnd.nextInt(zone<=1?3:6)==0)trade=Trade.values()[1+rnd.nextInt(Trade.values().length-1)];
        var color=COLORS[rnd.nextInt(COLORS.length)];
        Block floor=dark?Blocks.DARK_OAK_PLANKS:rnd.nextBoolean()?Blocks.SPRUCE_PLANKS:Blocks.OAK_PLANKS;
        Block door=dark?Blocks.DARK_OAK_DOOR:Blocks.SPRUCE_DOOR,trap=dark?Blocks.DARK_OAK_TRAPDOOR:Blocks.SPRUCE_TRAPDOOR;
        return new House(floors,walls,walls==Walls.TIMBER&&floors>=2&&rnd.nextInt(3)>0,base,baseAlt,frame,beam,plaster,roof,ridgeBack,flat,trade,floor,door,trap,
            bed(color),carpet(color),color,walls!=Walls.TIMBER&&floors>=3&&rnd.nextInt(3)==0);
    }

    // ---------------------------------------------------------------- uma casa

    /** Constrói uma casa preenchendo o referencial; `left`/`right` dizem se as paredes laterais dão para terreno aberto (janelas) ou para um vizinho. */
    static void house(Frame f,House h,Random rnd,boolean left,boolean right){
        int W=f.W,D=f.D,body=D-1,floors=h.floors(),top=floors*4,door=W/2;
        boolean jetty=h.jetty();int front=jetty?-1:0;
        // Limpa o lote até o céu.
        for(int x=0;x<W;x++)for(int z=0;z<D;z++)for(int y=1;y<=top+W/2+D/2+4;y++)if(!f.get(x,y,z).isAir())f.set(x,y,z,Blocks.AIR);
        // Piso e fundações.
        for(int x=0;x<W;x++)for(int z=0;z<D;z++){
            boolean in=z<body,edge=x==0||x==W-1||z==0||z==body-1;
            f.set(x,0,z,!in?Blocks.COARSE_DIRT.getDefaultState():edge?h.base().getDefaultState():h.floor().getDefaultState());
            for(int y=-1;y>=-4;y--)if(f.get(x,y,z).isReplaceable()||f.get(x,y,z).isAir())f.set(x,y,z,Blocks.DIRT);
        }
        // Andares.
        for(int s=0;s<floors;s++){
            int y0=s*4,fz=s>0?front:0;
            for(int x=0;x<W;x++)for(int z=fz;z<body;z++){
                boolean edge=x==0||x==W-1||z==fz||z==body-1;
                if(s>0)f.set(x,y0,z,edge?band(h,s,z==fz||z==body-1?Direction.Axis.X:Direction.Axis.Z):h.floor().getDefaultState());
                if(!edge)continue;
                boolean corner=(x==0||x==W-1)&&(z==fz||z==body-1);
                for(int y=y0+1;y<=y0+3;y++)f.set(x,y,z,wall(h,s,x,z-fz,corner,W));
            }
            if(s>0&&jetty){ // mísulas sob o andar em balanço
                for(int x=0;x<W;x+=2)f.set(x,y0-1,-1,Blocks.SPRUCE_STAIRS.getDefaultState().with(StairsBlock.FACING,Direction.SOUTH).with(StairsBlock.HALF,BlockHalf.TOP));
                f.set(W-1,y0-1,-1,Blocks.SPRUCE_STAIRS.getDefaultState().with(StairsBlock.FACING,Direction.SOUTH).with(StairsBlock.HALF,BlockHalf.TOP));
            }
        }
        // Teto do último andar: o piso do sótão, ou um terraço com parapeito.
        for(int x=0;x<W;x++)for(int z=front;z<body;z++){
            boolean edge=x==0||x==W-1||z==front||z==body-1;
            f.set(x,top,z,edge?band(h,floors,Direction.Axis.X):h.floor().getDefaultState());
        }
        // Porta com degrau e lampião.
        f.set(door,1,0,h.door().getDefaultState().with(DoorBlock.FACING,Direction.NORTH).with(DoorBlock.HALF,DoubleBlockHalf.LOWER).with(DoorBlock.HINGE,DoorHinge.LEFT));
        f.set(door,2,0,h.door().getDefaultState().with(DoorBlock.FACING,Direction.NORTH).with(DoorBlock.HALF,DoubleBlockHalf.UPPER).with(DoorBlock.HINGE,DoorHinge.LEFT));
        f.set(door,3,0,h.baseAlt());
        // Uma lanterna num suporte de ferro ao lado da porta.
        if(W>=6){if(!jetty)f.soft(door+1,4,-1,Blocks.DARK_OAK_FENCE.getDefaultState());f.soft(door+1,3,-1,wallLamp());}
        // Janelas em todos os andares.
        for(int s=0;s<floors;s++)windows(f,h,rnd,s,left,right,body,front,door);
        // Sacada no segundo andar das casas altas de pedra e de tijolo.
        if(h.balcony()&&!jetty&&W>=6){
            int y=5;for(int x=door-1;x<=door+1;x++){f.soft(x,y-1,-1,Blocks.STONE_BRICK_SLAB.getDefaultState().with(SlabBlock.TYPE,SlabType.TOP));f.soft(x,y,-1,Blocks.AIR.getDefaultState());}
            for(int x=door-2;x<=door+2;x++){f.soft(x,y,-2,ironRail());}f.soft(door-2,y,-1,ironRail());f.soft(door+2,y,-1,ironRail());
            for(int x=door-2;x<=door+2;x++)f.soft(x,y-1,-2,Blocks.STONE_BRICK_SLAB.getDefaultState().with(SlabBlock.TYPE,SlabType.TOP));
            f.soft(door-2,y-1,-1,Blocks.STONE_BRICK_SLAB.getDefaultState().with(SlabBlock.TYPE,SlabType.TOP));f.soft(door+2,y-1,-1,Blocks.STONE_BRICK_SLAB.getDefaultState().with(SlabBlock.TYPE,SlabType.TOP));
            f.set(door,y,0,h.door().getDefaultState().with(DoorBlock.FACING,Direction.NORTH).with(DoorBlock.HALF,DoubleBlockHalf.LOWER).with(DoorBlock.HINGE,DoorHinge.RIGHT));
            f.set(door,y+1,0,h.door().getDefaultState().with(DoorBlock.FACING,Direction.NORTH).with(DoorBlock.HALF,DoubleBlockHalf.UPPER).with(DoorBlock.HINGE,DoorHinge.RIGHT));
            f.soft(door+1,y,-2,pot(rnd));
        }
        // Telhado.
        int roofTop;
        if(h.flat()){roofTop=terrace(f,h,rnd,W,body,top);}
        else roofTop=gable(f,h,W,body,front,top);
        // Chaminé nos fundos com um alçapão servindo de capelo.
        int cx=rnd.nextBoolean()?1:W-2,peak=roofTop+2;
        for(int y=1;y<=peak;y++)f.set(cx,y,body,h.walls()==Walls.BRICK?Blocks.STONE_BRICKS:Blocks.BRICKS);
        f.set(cx,peak+1,body,Blocks.CAMPFIRE.getDefaultState().with(CampfireBlock.LIT,true).with(CampfireBlock.SIGNAL_FIRE,false));
        for(var d:Direction.Type.HORIZONTAL)f.soft(cx+d.getOffsetX(),peak+1,body+d.getOffsetZ(),h.trapdoor().getDefaultState().with(TrapdoorBlock.FACING,d).with(TrapdoorBlock.OPEN,true));
        interior(f,h,rnd,W,body,floors,top,door);
        sign(f,h.trade().sign,door,rnd);
    }
    private static BlockState wallLamp(){return Blocks.LANTERN.getDefaultState().with(LanternBlock.HANGING,true);}
    private static BlockState ironRail(){return Blocks.IRON_BARS.getDefaultState();}

    private static BlockState band(House h,int s,Direction.Axis axis){
        return switch(h.walls()){
            case TIMBER,PLASTER->{var b=h.beam().getDefaultState();yield b.contains(PillarBlock.AXIS)?b.with(PillarBlock.AXIS,axis):b;}
            default->h.baseAlt().getDefaultState();
        };
    }
    /** O bloco de parede em `x` ao longo da fachada, `d` para trás dela, no andar `s`. */
    private static BlockState wall(House h,int s,int x,int d,boolean corner,int W){
        return switch(h.walls()){
            case TIMBER->{if(s==0)yield (corner?h.baseAlt():h.base()).getDefaultState();
                boolean post=corner||x%3==0&&d==0||d%3==0;yield (post&&(corner||x==0||x==W-1||d==0)?h.frame():h.plaster()).getDefaultState();}
            case BRICK->(corner?h.baseAlt():Blocks.BRICKS).getDefaultState();
            case STONE->(corner?h.baseAlt():h.base()).getDefaultState();
            case PLASTER->(s==0?(corner?h.baseAlt():h.base()):corner?h.baseAlt():h.plaster()).getDefaultState();
        };
    }
    /** Janelas da frente, dos fundos e (quando abertas) laterais de um andar. */
    private static void windows(Frame f,House h,Random rnd,int s,boolean left,boolean right,int body,int front,int door){
        int W=f.W,y=s*4+2,fz=s>0?front:0;boolean tall=h.walls()==Walls.STONE||h.walls()==Walls.BRICK;
        if(s==0){
            boolean shop=h.trade()!=Trade.HOME;
            for(int x:new int[]{door-2,door+2}){
                if(x<1||x>W-2)continue;
                f.set(x,y,fz,pane(true));if(shop||tall)f.set(x,y-1,fz,pane(true));
                if(!shop)box(f,h,rnd,x,y-1,fz-1,true);
            }
            if(shop&&W>=8){ // um toldo listrado na cor da casa sobre a frente da loja
                for(int x=1;x<W-1;x++)if(Math.abs(x-door)>1)f.soft(x,3,-1,wool((x&1)==0?h.color():DyeColor.WHITE));
            }
        }else{
            int step=tall?2:3;
            for(int x=1;x<W-1;x+=step){
                if(h.balcony()&&s==1&&Math.abs(x-door)<=0)continue;
                f.set(x,y,fz,pane(true));if(tall)f.set(x,y-1,fz,pane(true));
                if(!tall&&x+1<W-1){f.set(x+1,y,fz,pane(true));box(f,h,rnd,x+1,y-1,fz-1,false);}
                box(f,h,rnd,x,y-(tall?2:1),fz-1,tall);
                if(tall)f.soft(x,y+1,fz-1,h.walls()==Walls.BRICK?Blocks.STONE_BRICK_STAIRS.getDefaultState().with(StairsBlock.FACING,Direction.SOUTH).with(StairsBlock.HALF,BlockHalf.TOP)
                    :Blocks.POLISHED_ANDESITE_STAIRS.getDefaultState().with(StairsBlock.FACING,Direction.SOUTH).with(StairsBlock.HALF,BlockHalf.TOP));
            }
        }
        for(int z=fz+2;z<body-1;z+=3){if(left)f.set(0,y,z,pane(false));if(right)f.set(W-1,y,z,pane(false));}
        if(W>=5)f.set(W/2,y,body-1,pane(true));
    }
    /** Sob uma janela: venezianas e floreira nas casas de madeira, um peitoril de pedra nas de pedra e de tijolo. */
    private static void box(Frame f,House h,Random rnd,int x,int y,int z,boolean sill){
        if(sill){f.soft(x,y,z,Blocks.STONE_BRICK_SLAB.getDefaultState().with(SlabBlock.TYPE,SlabType.TOP));return;}
        f.soft(x,y,z,h.trapdoor().getDefaultState().with(TrapdoorBlock.HALF,BlockHalf.TOP));
        f.soft(x,y+1,z,pot(rnd));
    }
    static BlockState pane(boolean alongX){
        return Blocks.GLASS_PANE.getDefaultState().with(PaneBlock.EAST,alongX).with(PaneBlock.WEST,alongX).with(PaneBlock.NORTH,!alongX).with(PaneBlock.SOUTH,!alongX);
    }
    static BlockState pot(Random rnd){
        Block[] pots={Blocks.POTTED_POPPY,Blocks.POTTED_RED_TULIP,Blocks.POTTED_CORNFLOWER,Blocks.POTTED_AZURE_BLUET,Blocks.POTTED_FERN,Blocks.POTTED_ALLIUM,Blocks.POTTED_DANDELION,Blocks.POTTED_OXEYE_DAISY,Blocks.POTTED_PINK_TULIP,Blocks.POTTED_AZALEA_BUSH};
        return pots[rnd.nextInt(pots.length)].getDefaultState();
    }

    /** Uma empena íngreme com beiral suave; devolve a altura da cumeeira. */
    private static int gable(Frame f,House h,int W,int body,int front,int top){
        var roof=h.roof();var stairs=roof[0].getDefaultState();var slab=roof[1].getDefaultState();var full=roof[2].getDefaultState();
        boolean back=h.ridgeBack();int span=back?W:body-front,half=(span+1)/2;
        var fill=h.walls()==Walls.TIMBER||h.walls()==Walls.PLASTER?h.plaster().getDefaultState():(h.walls()==Walls.BRICK?Blocks.BRICKS:h.base()).getDefaultState();
        for(int i=0;i<=half;i++){
            int y=top+i;
            if(back){
                int l=-1+i,r=W-i;
                for(int z=front-1;z<=body;z++){
                    boolean out=z<front||z>=body;
                    if(l<r){put(f,l,y,z,stairs.with(StairsBlock.FACING,Direction.EAST),l<0||out);put(f,r,y,z,stairs.with(StairsBlock.FACING,Direction.WEST),r>=W||out);}
                    else if(l==r){put(f,l,y,z,full,out);put(f,l,y+1,z,slab,out);}
                    if(z==front||z==body-1)for(int x=Math.max(0,l+1);x<=Math.min(W-1,r-1);x++)f.set(x,y,z,x==W/2&&h.walls()==Walls.TIMBER?h.frame().getDefaultState():fill);
                }
            }else{
                int a=front-1+i,b=body-i;
                for(int x=-1;x<=W;x++){
                    boolean out=x<0||x>=W;
                    if(a<b){put(f,x,y,a,stairs.with(StairsBlock.FACING,Direction.SOUTH),out||a<front);put(f,x,y,b,stairs.with(StairsBlock.FACING,Direction.NORTH),out||b>=body);}
                    else if(a==b){put(f,x,y,a,full,out);put(f,x,y+1,a,slab,out);}
                    if(x==0||x==W-1)for(int z=Math.max(front,a+1);z<=Math.min(body-1,b-1);z++)f.set(x,y,z,fill);
                }
            }
        }
        // Janelas de sótão nas empenas, uma água-furtada do lado da rua nos telhados largos.
        int y=top+2;
        if(back){if(W>=7){f.set(W/2-1,y,front,pane(true));f.set(W/2+1,y,front,pane(true));}else f.set(W/2,y,front,pane(true));f.set(W/2,y,body-1,pane(true));}
        else{int mz=(front+body-1)/2;f.set(0,y,mz,pane(false));f.set(W-1,y,mz,pane(false));
            if(W>=9){int dx=W/2;f.set(dx,top+1,front+1,pane(true));f.set(dx-1,top+1,front+1,h.roof()[2]);f.set(dx+1,top+1,front+1,h.roof()[2]);
                f.set(dx,top+2,front+1,h.roof()[0].getDefaultState().with(StairsBlock.FACING,Direction.SOUTH));f.set(dx,top+1,front+2,Blocks.AIR);}}
        return top+half+1;
    }
    private static void put(Frame f,int x,int y,int z,BlockState s,boolean outside){if(outside)f.soft(x,y,z,s);else f.set(x,y,z,s);}
    /** Um terraço com parapeito ameado, vasos de plantas e um alçapão para descer. */
    private static int terrace(Frame f,House h,Random rnd,int W,int body,int top){
        for(int x=0;x<W;x++)for(int z=0;z<body;z++){
            boolean edge=x==0||x==W-1||z==0||z==body-1;
            if(edge){f.set(x,top+1,z,h.base());if((x+z)%2==0)f.set(x,top+2,z,Blocks.STONE_BRICK_WALL);}
            else if(rnd.nextInt(7)==0)f.set(x,top+1,z,pot(rnd));
        }
        f.set(W-2,top,body-2,h.trapdoor().getDefaultState().with(TrapdoorBlock.HALF,BlockHalf.TOP));
        f.set(1,top+1,1,Blocks.LANTERN);
        return top+2;
    }

    /** Cômodos em todos os andares; uma escada de mão no fundo à direita os liga. */
    private static void interior(Frame f,House h,Random rnd,int W,int body,int floors,int top,int door){
        int lx=W-2,lz=body-2;
        for(int y=1;y<top+(h.flat()?1:0);y++)f.set(lx,y,lz,Blocks.LADDER.getDefaultState().with(LadderBlock.FACING,Direction.NORTH));
        for(int s=1;s<=floors;s++)if(s<floors||h.flat())f.set(lx,s*4,lz,Blocks.LADDER.getDefaultState().with(LadderBlock.FACING,Direction.NORTH));
        f.set(lx,top,lz,h.flat()?h.trapdoor().getDefaultState().with(TrapdoorBlock.HALF,BlockHalf.TOP):Blocks.LADDER.getDefaultState().with(LadderBlock.FACING,Direction.NORTH));
        int cx=Math.max(1,Math.min(W-3,W/2));
        for(int s=0;s<floors;s++)f.set(cx,s*4+3,Math.max(1,body/2),wallLamp());
        if(!h.flat())f.set(cx,top+1,Math.max(1,body/2),Blocks.LANTERN);
        if(W<5||body<4)return;
        // Térreo.
        int back=body-2;
        switch(h.trade()){
            case BAKERY->{f.set(1,1,back,Blocks.SMOKER.getDefaultState().with(AbstractFurnaceBlock.FACING,Direction.NORTH));if(lx>2)f.set(2,1,back,Blocks.HAY_BLOCK);f.set(1,1,1,Blocks.BARREL.getDefaultState().with(BarrelBlock.FACING,Direction.UP));table(f,W,body,Blocks.CAKE.getDefaultState());}
            case TAILOR->{f.set(1,1,back,Blocks.LOOM.getDefaultState().with(LoomBlock.FACING,Direction.NORTH));if(lx>2)f.set(2,1,back,wool(h.color()));f.set(1,1,1,Blocks.WHITE_WOOL);table(f,W,body,Blocks.WHITE_CARPET.getDefaultState());}
            case FLORIST->{for(int z=1;z<back;z++)f.set(1,1,z,pot(rnd));f.set(1,1,back,Blocks.FLOWERING_AZALEA);table(f,W,body,pot(rnd));}
            case COBBLER->{f.set(1,1,back,Blocks.SMITHING_TABLE);f.set(1,1,1,Blocks.BROWN_WOOL);table(f,W,body,Blocks.BROWN_CARPET.getDefaultState());}
            case CARPENTER->{f.set(1,1,back,Blocks.CRAFTING_TABLE);if(lx>2)f.set(2,1,back,Blocks.STONECUTTER);f.set(1,1,1,Blocks.STRIPPED_OAK_LOG);table(f,W,body,Blocks.AIR.getDefaultState());}
            case SCRIBE,BOOKS->{f.set(1,1,back,Blocks.LECTERN.getDefaultState().with(LecternBlock.FACING,Direction.SOUTH));for(int z=1;z<back;z++){f.set(1,1,z,Blocks.BOOKSHELF);f.set(1,2,z,Blocks.BOOKSHELF);}table(f,W,body,Blocks.CANDLE.getDefaultState().with(CandleBlock.LIT,false));}
            case CANDLES->{for(int z=1;z<back;z++)f.set(1,1,z,Blocks.CANDLE.getDefaultState().with(CandleBlock.CANDLES,1+rnd.nextInt(4)).with(CandleBlock.LIT,false));f.set(1,1,back,Blocks.BEEHIVE);table(f,W,body,Blocks.WHITE_CANDLE.getDefaultState());}
            case CLOCKS->{f.set(1,1,back,Blocks.CRAFTING_TABLE);f.set(1,1,1,Blocks.TARGET);table(f,W,body,Blocks.LIGHTNING_ROD.getDefaultState());}
            default->{f.set(1,1,back,Blocks.FURNACE.getDefaultState().with(AbstractFurnaceBlock.FACING,Direction.SOUTH));if(lx>2)f.set(2,1,back,Blocks.CRAFTING_TABLE);f.set(1,1,1,Blocks.BARREL.getDefaultState().with(BarrelBlock.FACING,Direction.UP));table(f,W,body,pot(rnd));}
        }
        // Andares de cima: quarto, sala de estar ou escritório, alternando; o baú do primeiro quarto guarda alguns pertences.
        for(int s=1;s<floors;s++){
            int y=s*4+1;int kind=(s+(int)(f.origin.asLong()&1))%3;
            if(kind==0||s==1){
                f.set(1,y,back,h.bed().getDefaultState().with(BedBlock.FACING,Direction.SOUTH).with(BedBlock.PART,BedPart.HEAD));
                f.set(1,y,back-1,h.bed().getDefaultState().with(BedBlock.FACING,Direction.SOUTH).with(BedBlock.PART,BedPart.FOOT));
                if(lx>2){f.set(2,y,back,Blocks.CHEST.getDefaultState().with(ChestBlock.FACING,Direction.NORTH));
                    if(s==1&&f.w.getBlockEntity(f.at(2,y,back)) instanceof LootableContainerBlockEntity c)c.setLootTable(LootTables.VILLAGE_PLAINS_CHEST,f.w.random.nextLong());}
            }else if(kind==1){
                for(int z=1;z<Math.min(back,4);z++)f.set(1,y,z,Blocks.BOOKSHELF);
                if(W>=6)table(f,W,body,y,Blocks.FLOWER_POT.getDefaultState());
            }else{
                f.set(1,y,back,Blocks.LECTERN.getDefaultState().with(LecternBlock.FACING,Direction.SOUTH));
                for(int z=1;z<back;z++)f.set(1,y,z,z%2==0?Blocks.CHISELED_BOOKSHELF.getDefaultState():Blocks.BOOKSHELF.getDefaultState());
            }
            for(int x=2;x<=Math.min(W-3,4);x++)for(int z=1;z<=Math.min(back-1,3);z++)if(f.get(x,y,z).isAir())f.set(x,y,z,h.carpet());
        }
        if(!h.flat()){f.set(1,top+1,back,Blocks.HAY_BLOCK);if(lx>2)f.set(2,top+1,back,Blocks.BARREL.getDefaultState().with(BarrelBlock.FACING,Direction.UP));}
    }
    private static void table(Frame f,int W,int body,BlockState on){table(f,W,body,1,on);}
    private static void table(Frame f,int W,int body,int y,BlockState on){
        int x=W/2,z=Math.max(2,body/2);if(W<6||z>=body-2)return;
        f.set(x,y,z,Blocks.OAK_FENCE);f.set(x,y+1,z,on.isAir()?Blocks.OAK_PRESSURE_PLATE.getDefaultState():on);
        f.set(x-1,y,z,Blocks.OAK_STAIRS.getDefaultState().with(StairsBlock.FACING,Direction.WEST));
        if(x+1<W-2)f.set(x+1,y,z,Blocks.OAK_STAIRS.getDefaultState().with(StairsBlock.FACING,Direction.EAST));
    }

    /** Uma placa pendurada num suporte ao lado da porta, com o nome da loja nas duas faces. */
    static void sign(Frame f,String name,int door,Random rnd){
        if(name==null)return;
        int x=door-1;if(x<0)return;
        f.soft(x,3,-1,Blocks.SPRUCE_WALL_HANGING_SIGN.getDefaultState().with(WallHangingSignBlock.FACING,Direction.EAST));
        if(f.w.getBlockEntity(f.at(x,3,-1)) instanceof HangingSignBlockEntity be){
            String[] words=name.split(" ",3);
            var text=be.getFrontText();
            for(int i=0;i<words.length&&i<3;i++)text=text.withMessage(i+(words.length==1?1:0),Text.literal(words[i]));
            be.setText(text,true);be.setText(text,false);be.setWaxed(true);be.markDirty();
        }
    }
    static BlockState wool(DyeColor c){return net.minecraft.registry.Registries.BLOCK.get(net.minecraft.util.Identifier.ofVanilla(c.getName()+"_wool")).getDefaultState();}
    static Block bed(DyeColor c){return net.minecraft.registry.Registries.BLOCK.get(net.minecraft.util.Identifier.ofVanilla(c.getName()+"_bed"));}
    static Block carpet(DyeColor c){return net.minecraft.registry.Registries.BLOCK.get(net.minecraft.util.Identifier.ofVanilla(c.getName()+"_carpet"));}
    static Block banner(DyeColor c,boolean wall){return net.minecraft.registry.Registries.BLOCK.get(net.minecraft.util.Identifier.ofVanilla(c.getName()+(wall?"_wall_banner":"_banner")));}

    // ---------------------------------------------------------------- as grandes lojas

    /** Constrói uma das sete lojas; devolve onde o lojista fica. */
    static BlockPos shop(Frame f,Shops.Kind k,Random rnd){
        int W=f.W,D=f.D,body=D-1,door=W/2;
        var color=switch(k){case ARMORY->DyeColor.RED;case JEWELER->DyeColor.PURPLE;case GROCER->DyeColor.GREEN;case ARMORER->DyeColor.BLUE;case LAPIDARY->DyeColor.CYAN;case APOTHECARY->DyeColor.LIME;case TAVERN->DyeColor.ORANGE;};
        Block[] roof=switch(k){case ARMORY,ARMORER->ROOFS[0];case JEWELER->new Block[]{Blocks.PURPUR_STAIRS,Blocks.PURPUR_SLAB,Blocks.PURPUR_BLOCK};case GROCER,TAVERN->ROOFS[3];case LAPIDARY->ROOFS[7];default->ROOFS[1];};
        Block base=k==Shops.Kind.JEWELER?Blocks.POLISHED_DEEPSLATE:k==Shops.Kind.TAVERN?Blocks.COBBLESTONE:Blocks.STONE_BRICKS;
        var h=new House(3,k==Shops.Kind.TAVERN||k==Shops.Kind.GROCER?Walls.TIMBER:Walls.STONE,false,base,Blocks.CHISELED_STONE_BRICKS,Blocks.DARK_OAK_LOG,Blocks.STRIPPED_DARK_OAK_LOG,
            k==Shops.Kind.JEWELER?Blocks.SMOOTH_QUARTZ:Blocks.CALCITE,roof,false,false,Trade.HOME,Blocks.DARK_OAK_PLANKS,Blocks.DARK_OAK_DOOR,Blocks.DARK_OAK_TRAPDOOR,bed(color),carpet(color),color,true);
        house(f,h,rnd,false,false);
        int back=body-2,counter=Math.max(4,body-4);
        // Térreo sem os móveis da casa, com um tapete e a iluminação da loja.
        for(int x=1;x<W-1;x++)for(int z=1;z<body-1;z++)for(int y=1;y<=3;y++)if(!(x==W-2&&z==back))f.set(x,y,z,Blocks.AIR);
        for(int x=2;x<W-2;x++)for(int z=1;z<counter;z++)f.set(x,0,z,(x+z)%2==0?Blocks.POLISHED_ANDESITE:Blocks.DARK_OAK_PLANKS);
        for(int x=1;x<W-1;x++)for(int z=counter+1;z<body-1;z++)f.set(x,0,z,Blocks.SPRUCE_PLANKS);
        // Duas lanternas sobre o piso, uma de cada lado da passagem, para o lojista continuar à vista.
        for(int x:new int[]{2,W-3})f.set(x,3,counter/2,Blocks.LANTERN.getDefaultState().with(LanternBlock.HANGING,true));
        // Vitrines largas dos dois lados da porta.
        for(int x=1;x<W-1;x++)if(Math.abs(x-door)>=2){f.set(x,1,0,pane(true));f.set(x,2,0,pane(true));}
        // O balcão, com uma abertura na ponta direita para passar para trás dele.
        for(int x=1;x<W-2;x++)f.set(x,1,counter,x==1||x==W-3?Blocks.STRIPPED_DARK_OAK_LOG.getDefaultState().with(PillarBlock.AXIS,Direction.Axis.Y):Blocks.DARK_OAK_PLANKS.getDefaultState());
        f.set(W-2,1,counter,h.trapdoor().getDefaultState().with(TrapdoorBlock.HALF,BlockHalf.TOP).with(TrapdoorBlock.OPEN,true).with(TrapdoorBlock.FACING,Direction.WEST));
        // Estandartes da loja, toldo nobre listrado sobre as vitrines largas e a placa sobre a porta.
        for(int x=1;x<W-1;x++)if(Math.abs(x-door)>=2)f.soft(x,3,-1,wool((x&1)==0?color:DyeColor.WHITE));
        for(int x:new int[]{1,W-2})f.soft(x,4,-1,banner(color,true).getDefaultState().with(WallBannerBlock.FACING,Direction.NORTH));
        bigSign(f,k.sign,door);
        // Mercadorias e acessórios.
        var show=new java.util.ArrayList<Runnable>();
        switch(k){
            case ARMORY->{
                int i=0;var gems=com.aetheria.gear.GemGear.Gem.values();
                for(int z=1;z<counter;z++){frame(f,1,2,z,Direction.EAST,gear(gems[i%7],i%2==0?"sword":"bow"));frame(f,W-2,2,z,Direction.WEST,gear(gems[(i+3)%7],i%2==0?"axe":"sword"));i++;}
                f.set(1,1,back,Blocks.ANVIL.getDefaultState().with(AnvilBlock.FACING,Direction.EAST));f.set(2,1,back,Blocks.GRINDSTONE.getDefaultState().with(GrindstoneBlock.FACE,BlockFace.FLOOR));
                f.set(3,1,back,Blocks.SMITHING_TABLE);f.set(1,1,counter-1,Blocks.BARREL.getDefaultState().with(BarrelBlock.FACING,Direction.UP));
                stand(f,door-2,1,2,"ruby",Direction.SOUTH);stand(f,door+2,1,2,"obsidian",Direction.SOUTH);
                for(int x=1;x<W-2;x+=2)frame(f,x,2,counter,Direction.UP,new ItemStack(i++%2==0?Items.ARROW:Items.SPECTRAL_ARROW));
            }
            case ARMORER->{
                var gems=com.aetheria.gear.GemGear.Gem.values();int i=0;
                for(int z=1;z<counter&&i<gems.length;z+=2){stand(f,1,1,z,gems[i++].id,Direction.EAST);if(i<gems.length)stand(f,W-2,1,z,gems[i++].id,Direction.WEST);}
                if(i<gems.length)stand(f,door,1,counter-1,gems[i].id,Direction.SOUTH);
                f.set(1,1,back,Blocks.ANVIL.getDefaultState().with(AnvilBlock.FACING,Direction.EAST));f.set(2,1,back,Blocks.BLAST_FURNACE.getDefaultState().with(AbstractFurnaceBlock.FACING,Direction.NORTH));
                for(int x=1;x<W-2;x+=2)frame(f,x,2,counter,Direction.UP,gear(gems[(x/2)%7],"helmet"));
            }
            case JEWELER->{
                var rings=Accessory.rings();var masks=Accessory.masks();int i=0;
                // Duas vitrines de veludo com os anéis em cima, as máscaras nas paredes.
                for(int z:new int[]{2,4})if(z<counter-1)for(int x=door-2;x<=door+2;x++){if(x==door)continue;f.set(x,1,z,Blocks.RED_WOOL);if(i<rings.size())frame(f,x,2,z,Direction.UP,rings.get(i++));}
                int m=0;for(int z=1;z<counter&&m<masks.size();z+=2){frame(f,1,2,z,Direction.EAST,masks.get(m++));if(m<masks.size())frame(f,W-2,2,z,Direction.WEST,masks.get(m++));}
                for(int x=1;x<W-2;x++)if(x%2==1&&i<rings.size())frame(f,x,2,counter,Direction.UP,rings.get(i++));
                f.set(1,1,back,Blocks.GOLD_BLOCK);f.set(1,2,back,Blocks.AMETHYST_CLUSTER);f.set(2,1,back,Blocks.AMETHYST_BLOCK);f.set(2,2,back,Blocks.AMETHYST_CLUSTER);
                f.set(3,1,back,Blocks.CHISELED_BOOKSHELF);
                for(int x:new int[]{1,W-2})for(int z:new int[]{1,counter-1})if(f.get(x,1,z).isAir())f.set(x,1,z,Blocks.CANDLE.getDefaultState().with(CandleBlock.CANDLES,3).with(CandleBlock.LIT,true));
                for(int x:new int[]{2,W-3})f.set(x,3,counter/2,Blocks.SOUL_LANTERN.getDefaultState().with(LanternBlock.HANGING,true));
            }
            case GROCER->{
                Item[] food={Items.BREAD,Items.APPLE,Items.CARROT,Items.COOKED_SALMON,Items.PUMPKIN_PIE,Items.MELON_SLICE,Items.COOKED_BEEF,Items.COOKIE,Items.SWEET_BERRIES,Items.BAKED_POTATO};int i=0;
                for(int z=1;z<counter;z++){f.set(1,1,z,(z%3==0?Blocks.HAY_BLOCK:Blocks.BARREL).getDefaultState());frame(f,1,2,z,Direction.EAST,new ItemStack(food[i++%food.length]));
                    f.set(W-2,1,z,z%2==0?Blocks.PUMPKIN.getDefaultState():Blocks.MELON.getDefaultState());frame(f,W-2,2,z,Direction.WEST,new ItemStack(food[i++%food.length]));}
                f.set(door-1,2,counter,Blocks.CAKE);f.set(1,1,back,Blocks.SMOKER.getDefaultState().with(AbstractFurnaceBlock.FACING,Direction.SOUTH));f.set(2,1,back,Blocks.COMPOSTER);f.set(3,1,back,Blocks.BARREL.getDefaultState().with(BarrelBlock.FACING,Direction.UP));
            }
            case LAPIDARY->{
                Block[] gems={Blocks.AMETHYST_BLOCK,net.minecraft.registry.Registries.BLOCK.get(net.minecraft.util.Identifier.of("aetheria","ruby_block")),net.minecraft.registry.Registries.BLOCK.get(net.minecraft.util.Identifier.of("aetheria","sapphire_block")),
                    net.minecraft.registry.Registries.BLOCK.get(net.minecraft.util.Identifier.of("aetheria","topaz_block")),Blocks.EMERALD_BLOCK};int i=0;
                for(int z=2;z<counter-1;z+=2)for(int x:new int[]{door-2,door+2})f.set(x,1,z,gems[i++%gems.length]);
                var g=com.aetheria.gear.GemGear.Gem.values();int j=0;
                for(int z=1;z<counter;z++){frame(f,1,2,z,Direction.EAST,gear(g[j%7],"pickaxe"));frame(f,W-2,2,z,Direction.WEST,gear(g[(j+2)%7],"shovel"));j++;}
                f.set(1,1,back,Blocks.STONECUTTER);f.set(2,1,back,Blocks.GRINDSTONE.getDefaultState().with(GrindstoneBlock.FACE,BlockFace.FLOOR));f.set(3,1,back,Blocks.AMETHYST_BLOCK);f.set(3,2,back,Blocks.AMETHYST_CLUSTER);
            }
            case APOTHECARY->{
                for(int z=1;z<counter;z++){f.set(1,1,z,Blocks.BOOKSHELF);f.set(1,2,z,z%2==0?Blocks.POTTED_RED_MUSHROOM:Blocks.POTTED_BROWN_MUSHROOM);
                    f.set(W-2,1,z,z%2==0?Blocks.WATER_CAULDRON.getDefaultState().with(LeveledCauldronBlock.LEVEL,3):Blocks.BREWING_STAND.getDefaultState());}
                f.set(door-1,2,counter,Blocks.BREWING_STAND);f.set(1,1,back,Blocks.BREWING_STAND);f.set(2,1,back,Blocks.CAULDRON);f.set(3,1,back,Blocks.BOOKSHELF);
            }
            case TAVERN->{
                for(int z=1;z+1<counter;z+=3)for(int x:new int[]{2,W-3}){
                    if(x<2||x>W-3)continue;f.set(x,1,z+1,Blocks.OAK_FENCE);f.set(x,2,z+1,Blocks.CANDLE.getDefaultState().with(CandleBlock.CANDLES,2).with(CandleBlock.LIT,true));
                    f.set(x,1,z,Blocks.OAK_STAIRS.getDefaultState().with(StairsBlock.FACING,Direction.SOUTH));if(z+2<counter)f.set(x,1,z+2,Blocks.OAK_STAIRS.getDefaultState().with(StairsBlock.FACING,Direction.NORTH));}
                for(int x=1;x<W-2;x++){f.set(x,1,back,Blocks.BARREL.getDefaultState().with(BarrelBlock.FACING,Direction.NORTH));if(x%2==0)f.set(x,2,back,Blocks.BARREL.getDefaultState().with(BarrelBlock.FACING,Direction.NORTH));}
                f.set(door-1,2,counter,Blocks.DECORATED_POT);
            }
        }
        return f.at(door,1,counter+1);
    }
    /** Uma grande placa pendurada sobre a porta com o nome da loja. */
    private static void bigSign(Frame f,String name,int door){
        f.soft(door,4,-1,Blocks.DARK_OAK_HANGING_SIGN.getDefaultState().with(HangingSignBlock.ROTATION,0).with(HangingSignBlock.ATTACHED,false));
        if(f.w.getBlockEntity(f.at(door,4,-1)) instanceof HangingSignBlockEntity be){
            String[] words=name.split(" ");var lines=new java.util.ArrayList<String>();var cur=new StringBuilder();
            for(var w:words){if(cur.length()>0&&cur.length()+w.length()+1>12){lines.add(cur.toString());cur.setLength(0);}if(cur.length()>0)cur.append(' ');cur.append(w);}
            if(cur.length()>0)lines.add(cur.toString());
            var text=be.getFrontText();for(int i=0;i<Math.min(4,lines.size());i++)text=text.withMessage(i+(lines.size()<=2?1:0),Text.literal(lines.get(i)));
            text=text.withColor(DyeColor.YELLOW).withGlowing(true);
            be.setText(text,true);be.setText(text,false);be.setWaxed(true);be.markDirty();
        }
        // A placa pende de uma viga que sai da parede.
        f.soft(door,5,-1,Blocks.DARK_OAK_FENCE.getDefaultState());
    }
    private static ItemStack gear(com.aetheria.gear.GemGear.Gem g,String piece){return new ItemStack(com.aetheria.gear.GemGear.GEAR.get(g.id+"_"+piece));}

    /** Uma moldura na face do bloco atrás (ou abaixo) da posição local, fixa para que a mercadoria não possa ser tirada. */
    static void frame(Frame f,int x,int y,int z,Direction facing,ItemStack item){
        var pos=f.at(x,y,z);var dir=facing.getAxis()==Direction.Axis.Y?facing:f.dir(facing);
        if(!f.w.getBlockState(pos).isAir())return;
        var e=new ItemFrameEntity(f.w,pos,dir);
        var n=new NbtCompound();e.writeCustomDataToNbt(n);n.putBoolean("Fixed",true);n.putBoolean("Invulnerable",true);e.readCustomDataFromNbt(n);
        e.setHeldItemStack(item,false);e.setInvulnerable(true);e.addCommandTag(TAG);
        if(e.canStayAttached())f.w.spawnEntity(e);
    }
    /** Um suporte de armadura com a armadura completa de uma gema e a espada na mão; não pode ser despido. */
    static void stand(Frame f,int x,int y,int z,String gem,Direction facing){
        var pos=f.at(x,y,z);var e=new ArmorStandEntity(f.w,pos.getX()+.5,pos.getY(),pos.getZ()+.5);
        var n=new NbtCompound();n.putInt("DisabledSlots",4144959);n.putBoolean("ShowArms",true);e.readCustomDataFromNbt(n);
        e.setYaw(f.dir(facing).asRotation());e.setHeadYaw(e.getYaw());e.setBodyYaw(e.getYaw());
        var gear=com.aetheria.gear.GemGear.GEAR;
        e.equipStack(EquipmentSlot.HEAD,new ItemStack(gear.get(gem+"_helmet")));e.equipStack(EquipmentSlot.CHEST,new ItemStack(gear.get(gem+"_chestplate")));
        e.equipStack(EquipmentSlot.LEGS,new ItemStack(gear.get(gem+"_leggings")));e.equipStack(EquipmentSlot.FEET,new ItemStack(gear.get(gem+"_boots")));
        e.equipStack(EquipmentSlot.MAINHAND,new ItemStack(gear.get(gem+"_sword")));
        e.setInvulnerable(true);e.addCommandTag(TAG);f.w.spawnEntity(e);
    }
    /** Os anéis e as máscaras, na ordem das lojas. */
    static final class Accessory {
        static List<ItemStack> rings(){return com.aetheria.accessory.Accessories.ITEMS.entrySet().stream().filter(e->e.getKey().startsWith("ring_")).map(e->new ItemStack(e.getValue())).toList();}
        static List<ItemStack> masks(){return com.aetheria.accessory.Accessories.ITEMS.entrySet().stream().filter(e->e.getKey().startsWith("mask_")).map(e->new ItemStack(e.getValue())).toList();}
    }
    private CapitalBuildings(){}
}

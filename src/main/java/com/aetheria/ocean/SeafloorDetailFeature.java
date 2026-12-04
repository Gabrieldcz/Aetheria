package com.aetheria.ocean;

import net.minecraft.block.*;
import net.minecraft.block.entity.*;
import net.minecraft.registry.*;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.*;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.*;
import net.minecraft.world.gen.feature.*;
import net.minecraft.world.gen.feature.util.FeatureContext;
import java.util.*;

/**
 * Uma vinheta do fundo do mar por posicionamento, escolhida pela profundidade e pela temperatura da água: florestas de kelp, jardins de coral, campos
 * de ervas marinhas, leitos de conchas, jardins profundos brilhantes, arcos de rocha, pilares submersos, fontes de bolhas, ondulações de areia, ossos de baleia,
 * pilhas de tesouro e pedregulhos cobertos de líquen. Tudo fica a até ±12 blocos da origem (dentro da janela de 3x3 chunks).
 */
public final class SeafloorDetailFeature extends Feature<DefaultFeatureConfig> {
    public static final SeafloorDetailFeature INSTANCE=new SeafloorDetailFeature();
    public enum Variant {KELP_FOREST,CORAL_GARDEN,SEAGRASS_MEADOW,CLAM_BED,DEEP_GLOW,ROCK_ARCH,SUNKEN_PILLARS,BUBBLE_VENT,SAND_RIPPLES,WHALE_BONES,TREASURE_PILE,BOULDERS}
    private SeafloorDetailFeature(){super(DefaultFeatureConfig.CODEC);}
    @Override public boolean generate(FeatureContext<DefaultFeatureConfig> c){
        try{return choose(c);}catch(RuntimeException e){com.aetheria.Aetheria.LOGGER.error("[Aetheria] seafloor detail failed at {}",c.getOrigin(),e);return false;}
    }
    private boolean choose(FeatureContext<DefaultFeatureConfig> c){
        var w=c.getWorld();var o=c.getOrigin();var r=c.getRandom();int sea=w.getSeaLevel(),depth=sea-o.getY();
        if(depth<3||!water(w,o))return false;
        String biome=w.getBiome(o).getKey().map(k->k.getValue().getPath()).orElse("ocean");
        boolean warm=biome.contains("warm"),cold=biome.contains("cold")||biome.contains("frozen");boolean sand=w.getBlockState(o.down()).isIn(BlockTags.SAND);
        var options=new EnumMap<Variant,Integer>(Variant.class);
        if(!warm&&depth>=6)options.put(Variant.KELP_FOREST,14);
        if(warm&&depth<=26)options.put(Variant.CORAL_GARDEN,16);
        if(depth<=16&&!biome.contains("frozen"))options.put(Variant.SEAGRASS_MEADOW,12);
        if(!cold&&depth<=30)options.put(Variant.CLAM_BED,6);
        if(depth>=18)options.put(Variant.DEEP_GLOW,depth>=26?20:7);
        if(depth>=9)options.put(Variant.ROCK_ARCH,4);
        if(depth>=6)options.put(Variant.SUNKEN_PILLARS,4);
        if(depth>=5)options.put(Variant.BUBBLE_VENT,4);
        if(sand&&depth<=22)options.put(Variant.SAND_RIPPLES,8);
        if(depth>=10)options.put(Variant.WHALE_BONES,3);
        if(depth>=8)options.put(Variant.TREASURE_PILE,1);
        options.put(Variant.BOULDERS,6);
        int total=options.values().stream().mapToInt(Integer::intValue).sum(),roll=r.nextInt(total);
        for(var e:options.entrySet()){roll-=e.getValue();if(roll<0)return place(w,o,e.getKey(),r,warm,cold);}
        return false;
    }
    /** Também usado pelos comandos de QA para montar uma galeria de todas as vinhetas. */
    public static boolean place(StructureWorldAccess w,BlockPos o,Variant v,Random r,boolean warm,boolean cold){
        int depth=w.getSeaLevel()-o.getY();
        return switch(v){
            case KELP_FOREST->kelpForest(w,o,r,depth);case CORAL_GARDEN->coralGarden(w,o,r);case SEAGRASS_MEADOW->meadow(w,o,r);
            case CLAM_BED->clams(w,o,r);case DEEP_GLOW->deepGlow(w,o,r);case ROCK_ARCH->arch(w,o,r,warm,cold);case SUNKEN_PILLARS->pillars(w,o,r);
            case BUBBLE_VENT->vent(w,o,r);case SAND_RIPPLES->ripples(w,o,r);case WHALE_BONES->bones(w,o,r);case TREASURE_PILE->treasure(w,o,r);case BOULDERS->boulders(w,o,r,cold);
        };
    }
    private static boolean water(StructureWorldAccess w,BlockPos p){var s=w.getBlockState(p);return s.isOf(Blocks.WATER)&&s.getFluidState().isStill();}
    /** Primeiro bloco de água acima do fundo do mar perto de (x,z), ou null quando aquela coluna não está debaixo d'água ou se afasta demais na vertical. */
    private static BlockPos floor(StructureWorldAccess w,BlockPos o,int dx,int dz,int slack){
        int x=o.getX()+dx,z=o.getZ()+dz;int y=w.getTopY(Heightmap.Type.OCEAN_FLOOR_WG,x,z);var p=new BlockPos(x,y,z);
        return Math.abs(y-o.getY())<=slack&&water(w,p)&&w.getBlockState(p.down()).isSolidBlock(w,p.down())?p:null;
    }
    private static void set(StructureWorldAccess w,BlockPos p,BlockState s){
        if(s.contains(Properties.WATERLOGGED))s=s.with(Properties.WATERLOGGED,w.getFluidState(p).isOf(net.minecraft.fluid.Fluids.WATER));
        w.setBlockState(p,s,2);
    }
    private static void setIfWater(StructureWorldAccess w,BlockPos p,BlockState s){if(water(w,p))set(w,p,s);}
    private static void kelp(StructureWorldAccess w,BlockPos p,int tall){
        int sea=w.getSeaLevel(),k=0;while(k<tall&&p.getY()+k<sea-1&&water(w,p.up(k)))k++;
        for(int j=0;j<k;j++)w.setBlockState(p.up(j),j==k-1?Blocks.KELP.getDefaultState().with(Properties.AGE_25,20+j%5):Blocks.KELP_PLANT.getDefaultState(),2);
    }
    private static BlockState pickles(Random r){return Blocks.SEA_PICKLE.getDefaultState().with(Properties.PICKLES,1+r.nextInt(4));}
    private static boolean kelpForest(StructureWorldAccess w,BlockPos o,Random r,int depth){
        int n=12+r.nextInt(16);
        for(int i=0;i<n;i++){var p=floor(w,o,r.nextInt(15)-7,r.nextInt(15)-7,4);if(p==null)continue;
            // Alturas variadas parecem uma floresta: alguns gigantes buscam a luz sobre um sub-bosque baixo.
            int tall=r.nextInt(5)==0?depth:3+r.nextInt(Math.max(2,depth*2/3));kelp(w,p,tall);
            if(r.nextInt(4)==0){var q=floor(w,o,r.nextInt(13)-6,r.nextInt(13)-6,3);if(q!=null)set(w,q,r.nextBoolean()?Blocks.SEAGRASS.getDefaultState():Blocks.MOSSY_COBBLESTONE.getDefaultState());}
        }
        for(int i=0;i<3;i++){var p=floor(w,o,r.nextInt(11)-5,r.nextInt(11)-5,3);if(p!=null)set(w,p,pickles(r));}
        return true;
    }
    private static final Block[] CORAL_BLOCKS={Blocks.TUBE_CORAL_BLOCK,Blocks.BRAIN_CORAL_BLOCK,Blocks.BUBBLE_CORAL_BLOCK,Blocks.FIRE_CORAL_BLOCK,Blocks.HORN_CORAL_BLOCK};
    private static final Block[] CORAL_PLANTS={Blocks.TUBE_CORAL,Blocks.BRAIN_CORAL,Blocks.BUBBLE_CORAL,Blocks.FIRE_CORAL,Blocks.HORN_CORAL,Blocks.TUBE_CORAL_FAN,Blocks.BRAIN_CORAL_FAN,Blocks.BUBBLE_CORAL_FAN,Blocks.FIRE_CORAL_FAN,Blocks.HORN_CORAL_FAN};
    private static final Block[] WALL_FANS={Blocks.TUBE_CORAL_WALL_FAN,Blocks.BRAIN_CORAL_WALL_FAN,Blocks.BUBBLE_CORAL_WALL_FAN,Blocks.FIRE_CORAL_WALL_FAN,Blocks.HORN_CORAL_WALL_FAN};
    private static void blob(StructureWorldAccess w,BlockPos c,double rad,BlockState s,Random r){
        int R=(int)Math.ceil(rad);
        for(int x=-R;x<=R;x++)for(int y=0;y<=R;y++)for(int z=-R;z<=R;z++){if(x*x+y*y*1.6+z*z>rad*rad-r.nextDouble()*.8)continue;var p=c.add(x,y,z);if(water(w,p))w.setBlockState(p,s,2);}
    }
    private static boolean coralGarden(StructureWorldAccess w,BlockPos o,Random r){
        int mounds=2+r.nextInt(3);
        for(int i=0;i<mounds;i++){var p=floor(w,o,r.nextInt(11)-5,r.nextInt(11)-5,3);if(p!=null)blob(w,p,1.3+r.nextDouble()*1.4,CORAL_BLOCKS[r.nextInt(5)].getDefaultState(),r);}
        for(int i=0;i<34;i++){
            var p=floor(w,o,r.nextInt(17)-8,r.nextInt(17)-8,5);if(p==null)continue;int roll=r.nextInt(10);
            set(w,p,roll<6?CORAL_PLANTS[r.nextInt(CORAL_PLANTS.length)].getDefaultState():roll<8?pickles(r):roll<9?OceanLife.SEA_ANEMONE.getDefaultState():Blocks.SEAGRASS.getDefaultState());
            for(var d:Direction.Type.HORIZONTAL){var side=p.offset(d).up();if(r.nextInt(5)==0&&water(w,side)&&w.getBlockState(p.up()).isOf(Blocks.WATER)&&w.getBlockState(side.offset(d.getOpposite())).isOpaque())set(w,side,WALL_FANS[r.nextInt(5)].getDefaultState().with(Properties.HORIZONTAL_FACING,d));}
        }
        return true;
    }
    private static boolean meadow(StructureWorldAccess w,BlockPos o,Random r){
        int R=6+r.nextInt(3);
        for(int x=-R;x<=R;x++)for(int z=-R;z<=R;z++){
            if(x*x+z*z>R*R||r.nextInt(10)<3)continue;var p=floor(w,o,x,z,3);if(p==null)continue;
            if(r.nextInt(7)==0&&water(w,p.up())){set(w,p,Blocks.TALL_SEAGRASS.getDefaultState().with(TallSeagrassBlock.HALF,net.minecraft.block.enums.DoubleBlockHalf.LOWER));set(w,p.up(),Blocks.TALL_SEAGRASS.getDefaultState().with(TallSeagrassBlock.HALF,net.minecraft.block.enums.DoubleBlockHalf.UPPER));}
            else set(w,p,r.nextInt(40)==0?OceanLife.SEA_ANEMONE.getDefaultState():Blocks.SEAGRASS.getDefaultState());
        }
        if(r.nextInt(2)==0){var p=floor(w,o,r.nextInt(5)-2,r.nextInt(5)-2,2);if(p!=null)set(w,p,OceanLife.GIANT_CLAM.getDefaultState().with(GiantClamBlock.OPEN,r.nextBoolean()));}
        return true;
    }
    private static boolean clams(StructureWorldAccess w,BlockPos o,Random r){
        for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++)if(x*x+z*z<=9&&r.nextInt(3)>0){var p=floor(w,o,x,z,2);if(p!=null)w.setBlockState(p.down(),(r.nextInt(3)==0?Blocks.GRAVEL:Blocks.SAND).getDefaultState(),2);}
        int n=1+r.nextInt(3);
        for(int i=0;i<n;i++){var p=floor(w,o,r.nextInt(7)-3,r.nextInt(7)-3,2);if(p!=null)set(w,p,OceanLife.GIANT_CLAM.getDefaultState().with(GiantClamBlock.OPEN,r.nextInt(3)>0));}
        for(int i=0;i<6;i++){var p=floor(w,o,r.nextInt(9)-4,r.nextInt(9)-4,2);if(p!=null)set(w,p,r.nextBoolean()?pickles(r):Blocks.SEAGRASS.getDefaultState());}
        return true;
    }
    private static boolean deepGlow(StructureWorldAccess w,BlockPos o,Random r){
        int spires=1+r.nextInt(3);
        for(int i=0;i<spires;i++){
            var p=floor(w,o,r.nextInt(9)-4,r.nextInt(9)-4,3);if(p==null)continue;int h=3+r.nextInt(5);
            BlockState rock=(r.nextBoolean()?Blocks.TUFF:Blocks.COBBLED_DEEPSLATE).getDefaultState();
            for(int y=0;y<h;y++){var q=p.up(y);if(!water(w,q))break;w.setBlockState(q,y<h/2&&r.nextBoolean()?Blocks.DEEPSLATE.getDefaultState():rock,2);
                for(var d:Direction.Type.HORIZONTAL)if(r.nextInt(3)==0&&water(w,q.offset(d)))w.setBlockState(q.offset(d),Blocks.GLOW_LICHEN.getDefaultState().with(MultifaceGrowthBlock.getProperty(d.getOpposite()),true).with(Properties.WATERLOGGED,true),2);}
            var top=p.up(h);if(water(w,top))set(w,top,r.nextBoolean()?OceanLife.SEA_ANEMONE.getDefaultState():pickles(r));
        }
        for(int i=0;i<22;i++){var p=floor(w,o,r.nextInt(17)-8,r.nextInt(17)-8,4);if(p==null)continue;int roll=r.nextInt(10);set(w,p,roll<5?OceanLife.GLOW_ALGAE.getDefaultState():roll<8?pickles(r):OceanLife.SEA_ANEMONE.getDefaultState());}
        return true;
    }
    private static boolean arch(StructureWorldAccess w,BlockPos o,Random r,boolean warm,boolean cold){
        BlockState a=(warm?Blocks.SANDSTONE:cold?Blocks.DIORITE:Blocks.ANDESITE).getDefaultState(),b=(warm?Blocks.SMOOTH_SANDSTONE:Blocks.STONE).getDefaultState(),c=Blocks.TUFF.getDefaultState();
        boolean alongX=r.nextBoolean();double span=3+r.nextInt(3),rise=4+r.nextInt(4);
        for(int i=-30;i<=30;i++){
            double t=i/30.0*Math.PI/2;int u=(int)Math.round(Math.sin(t)*span),v=(int)Math.round(Math.cos(t)*rise);
            for(int th=-1;th<=1;th++)for(int dv=0;dv<=1;dv++){
                var p=o.add(alongX?u:th,v+dv,alongX?th:u);if(!water(w,p))continue;int k=r.nextInt(6);
                w.setBlockState(p,k<3?a:k<5?b:c,2);
            }
        }
        // As pernas descem até o fundo do mar mesmo numa encosta.
        for(int side=-1;side<=1;side+=2)for(int th=-1;th<=1;th++){var p=o.add(alongX?(int)span*side:th,0,alongX?th:(int)span*side);for(int k=0;k<4&&water(w,p.down(k+1));k++)w.setBlockState(p.down(k+1),a,2);}
        for(int i=0;i<10;i++){int u=r.nextInt(2*(int)span+1)-(int)span,th=r.nextInt(3)-1;var top=w.getTopPosition(Heightmap.Type.OCEAN_FLOOR,o.add(alongX?u:th,0,alongX?th:u));
            if(water(w,top)&&top.getY()>o.getY())set(w,top,warm?CORAL_PLANTS[r.nextInt(CORAL_PLANTS.length)].getDefaultState():r.nextBoolean()?Blocks.SEAGRASS.getDefaultState():pickles(r));}
        return true;
    }
    private static boolean pillars(StructureWorldAccess w,BlockPos o,Random r){
        BlockState[] stone={Blocks.STONE_BRICKS.getDefaultState(),Blocks.CRACKED_STONE_BRICKS.getDefaultState(),Blocks.MOSSY_STONE_BRICKS.getDefaultState(),OceanContent.MASONRY.getDefaultState(),Blocks.PRISMARINE_BRICKS.getDefaultState()};
        for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++)if(r.nextInt(3)>0){var p=floor(w,o,x,z,2);if(p!=null)w.setBlockState(p.down(),(r.nextInt(3)==0?Blocks.SAND:OceanContent.TILES).getDefaultState(),2);}
        int n=2+r.nextInt(4);
        for(int i=0;i<n;i++){
            double a=i*Math.PI*2/n;var p=floor(w,o,(int)Math.round(Math.cos(a)*4),(int)Math.round(Math.sin(a)*4),3);if(p==null)continue;int h=2+r.nextInt(5);
            for(int y=0;y<h;y++)if(water(w,p.up(y)))w.setBlockState(p.up(y),y==h-1&&r.nextBoolean()?Blocks.CHISELED_STONE_BRICKS.getDefaultState():stone[r.nextInt(stone.length)],2);
            if(r.nextBoolean())setIfWater(w,p.up(h),Blocks.SEAGRASS.getDefaultState());
        }
        // Um tambor caído de coluna, deitado onde tombou.
        var dir=Direction.Type.HORIZONTAL.random(r);var base=floor(w,o,r.nextInt(5)-2,r.nextInt(5)-2,2);
        if(base!=null)for(int k=0;k<3+r.nextInt(3);k++){var q=base.offset(dir,k);if(water(w,q))w.setBlockState(q,Blocks.QUARTZ_PILLAR.getDefaultState().with(Properties.AXIS,dir.getAxis()),2);}
        var dig=floor(w,o,r.nextInt(5)-2,r.nextInt(5)-2,2);
        if(dig!=null){w.setBlockState(dig.down(),Blocks.SUSPICIOUS_SAND.getDefaultState(),2);if(w.getBlockEntity(dig.down()) instanceof BrushableBlockEntity b)b.setLootTable(RegistryKey.of(RegistryKeys.LOOT_TABLE,OceanContent.id("archaeology/sunken_ruin")),r.nextLong());}
        return true;
    }
    private static boolean vent(StructureWorldAccess w,BlockPos o,Random r){
        int vents=1+r.nextInt(3);
        for(int i=0;i<vents;i++){
            var p=i==0?o:floor(w,o,r.nextInt(9)-4,r.nextInt(9)-4,2);if(p==null||!water(w,p))continue;
            w.setBlockState(p.down(),Blocks.SOUL_SAND.getDefaultState(),2);
            int h=1+r.nextInt(2);
            for(var d:Direction.Type.HORIZONTAL)for(int y=-1;y<h;y++){var q=p.offset(d).up(y);if(y<0||water(w,q))w.setBlockState(q,(r.nextInt(3)==0?Blocks.BLACKSTONE:Blocks.BASALT).getDefaultState(),2);}
            for(var d:Direction.Type.HORIZONTAL)if(r.nextBoolean()){var q=p.offset(d).offset(d.rotateYClockwise());if(water(w,q))w.setBlockState(q,Blocks.GLOW_LICHEN.getDefaultState().with(MultifaceGrowthBlock.getProperty(Direction.DOWN),true).with(Properties.WATERLOGGED,true),2);}
            // Uma coluna ascendente até a superfície: bolhas, e um elevador para mergulhadores.
            var m=p.mutableCopy();while(m.getY()<w.getSeaLevel()&&water(w,m)){w.setBlockState(m,Blocks.BUBBLE_COLUMN.getDefaultState().with(BubbleColumnBlock.DRAG,false),2);m.move(Direction.UP);}
        }
        return true;
    }
    private static boolean ripples(StructureWorldAccess w,BlockPos o,Random r){
        double a=r.nextDouble()*Math.PI,ca=Math.cos(a),sa=Math.sin(a);int R=8;
        for(int x=-R;x<=R;x++)for(int z=-R;z<=R;z++){
            if(x*x+z*z>R*R)continue;double u=x*ca+z*sa+Math.sin((x*sa-z*ca)*.45)*.8;
            if(((Math.floor(u/3)%2+2)%2)!=0||Math.abs(u%3)>1.2)continue;
            var p=floor(w,o,x,z,1);if(p==null||!w.getBlockState(p.down()).isIn(BlockTags.SAND))continue;
            set(w,p,Blocks.SANDSTONE_SLAB.getDefaultState());
        }
        for(int i=0;i<3;i++){var p=floor(w,o,r.nextInt(13)-6,r.nextInt(13)-6,1);if(p!=null)set(w,p,r.nextBoolean()?pickles(r):Blocks.SEAGRASS.getDefaultState());}
        return true;
    }
    private static boolean bones(StructureWorldAccess w,BlockPos o,Random r){
        var dir=Direction.Type.HORIZONTAL.random(r);var side=dir.rotateYClockwise();int len=11+r.nextInt(6);int sink=r.nextInt(2);
        BlockState spine=Blocks.BONE_BLOCK.getDefaultState().with(Properties.AXIS,dir.getAxis());
        var start=o.offset(dir,-len/2).down(sink);
        for(int i=0;i<len;i++){
            var s=start.offset(dir,i);w.setBlockState(s,spine,2);
            // As costelas se arqueiam sobre a espinha a cada duas vértebras; algumas se quebraram.
            if(i>=2&&i<len-4&&i%2==0)for(int sgn=-1;sgn<=1;sgn+=2){
                if(r.nextInt(4)==0)continue;int R=i<len/2?3:2;
                for(int k=0;k<=8;k++){double t=k/8.0*Math.PI*.85;var q=s.offset(side,(int)Math.round(sgn*Math.sin(t)*R)).up((int)Math.round((1-Math.cos(t))*R*.9));if(water(w,q)||q.getY()<=s.getY())w.setBlockState(q,Blocks.BONE_BLOCK.getDefaultState().with(Properties.AXIS,Direction.Axis.Y),2);}
            }
        }
        // O crânio: um bloco largo de osso na ponta da cabeça, com duas linhas de mandíbula.
        var head=start.offset(dir,len);
        for(int a=0;a<3;a++)for(int b=-1;b<=1;b++)for(int c=0;c<2;c++){var q=head.offset(dir,a).offset(side,b).up(c);if(water(w,q)||c==0)w.setBlockState(q,Blocks.BONE_BLOCK.getDefaultState(),2);}
        for(int b=-1;b<=1;b+=2)for(int a=3;a<6;a++){var q=head.offset(dir,a).offset(side,b);if(water(w,q))w.setBlockState(q,spine,2);}
        for(int i=0;i<5;i++){var p=floor(w,o,r.nextInt(13)-6,r.nextInt(13)-6,3);if(p!=null)set(w,p,r.nextBoolean()?Blocks.SEAGRASS.getDefaultState():pickles(r));}
        return true;
    }
    private static boolean treasure(StructureWorldAccess w,BlockPos o,Random r){
        var chestAt=o.down();
        w.setBlockState(chestAt,Blocks.CHEST.getDefaultState().with(ChestBlock.FACING,Direction.Type.HORIZONTAL.random(r)).with(Properties.WATERLOGGED,false),2);
        if(w.getBlockEntity(chestAt) instanceof ChestBlockEntity chest)chest.setLootTable(RegistryKey.of(RegistryKeys.LOOT_TABLE,OceanContent.id("chests/sunken_treasure")),r.nextLong());
        for(int i=0;i<4;i++){var p=floor(w,o,r.nextInt(7)-3,r.nextInt(7)-3,2);if(p==null||p.down().equals(chestAt))continue;
            w.setBlockState(p.down(),Blocks.SUSPICIOUS_SAND.getDefaultState(),2);if(w.getBlockEntity(p.down()) instanceof BrushableBlockEntity b)b.setLootTable(RegistryKey.of(RegistryKeys.LOOT_TABLE,OceanContent.id("archaeology/sunken_treasure")),r.nextLong());}
        var gold=floor(w,o,r.nextInt(5)-2,r.nextInt(5)-2,1);if(gold!=null&&r.nextInt(3)==0)w.setBlockState(gold,Blocks.RAW_GOLD_BLOCK.getDefaultState(),2);
        var skull=floor(w,o,r.nextInt(5)-2,r.nextInt(5)-2,1);if(skull!=null)w.setBlockState(skull,Blocks.SKELETON_SKULL.getDefaultState().with(Properties.ROTATION,r.nextInt(16)),2);
        for(int i=0;i<3;i++){var p=floor(w,o,r.nextInt(9)-4,r.nextInt(9)-4,2);if(p!=null)set(w,p,r.nextBoolean()?Blocks.SPRUCE_SLAB.getDefaultState():Blocks.SEAGRASS.getDefaultState());}
        return true;
    }
    private static boolean boulders(StructureWorldAccess w,BlockPos o,Random r,boolean cold){
        int n=1+r.nextInt(3);
        for(int i=0;i<n;i++){
            var p=floor(w,o,r.nextInt(9)-4,r.nextInt(9)-4,3);if(p==null)continue;double rad=1.2+r.nextDouble()*1.6;int R=(int)Math.ceil(rad);
            BlockState rock=(cold?Blocks.DIORITE:r.nextBoolean()?Blocks.ANDESITE:Blocks.STONE).getDefaultState();
            for(int x=-R;x<=R;x++)for(int y=-1;y<=R;y++)for(int z=-R;z<=R;z++){if(x*x+y*y*1.3+z*z>rad*rad)continue;var q=p.add(x,y,z);if(y<0||water(w,q))w.setBlockState(q,r.nextInt(4)==0?Blocks.COBBLESTONE.getDefaultState():rock,2);}
            for(int k=0;k<6;k++){var q=p.add(r.nextInt(2*R+3)-R-1,r.nextInt(R+1),r.nextInt(2*R+3)-R-1);if(!water(w,q))continue;
                for(var d:Direction.values())if(d!=Direction.UP&&w.getBlockState(q.offset(d)).isOf(rock.getBlock())){w.setBlockState(q,Blocks.GLOW_LICHEN.getDefaultState().with(MultifaceGrowthBlock.getProperty(d),true).with(Properties.WATERLOGGED,true),2);break;}}
            var top=w.getTopPosition(Heightmap.Type.OCEAN_FLOOR,p);if(water(w,top))set(w,top,r.nextBoolean()?pickles(r):OceanLife.SEA_ANEMONE.getDefaultState());
        }
        return true;
    }
}

package com.aetheria.expansion;

import net.minecraft.block.*;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.util.FeatureContext;

/**
 * F14: the desert's own shapes, in the vanilla desert and the Dunas de Ossos (tag aetheria:land/dune_land):
 * <ul>
 * <li>DUNE: a long mound of sand, gentle on the windward side and steep on the lee, laid before the plants grow;</li>
 * <li>OASIS: a pool with a rim of grass, palms, reeds and lily pads, and now and then a pair of camels;</li>
 * <li>FOSSIL: the half-buried skeleton of something huge, spine, ribs and skull of bone;</li>
 * <li>CACTI: a grove of cacti of every height with dead bushes between them.</li>
 * </ul>
 * Every block stays within 24 blocks of the origin's chunk centre (inside what a feature may write) and rests on what
 * is under it, so nothing floats. Heights come from WORLD_SURFACE, not the _WG maps: those stop being updated once caves
 * and ravines are carved, and sand laid by them ended up over the holes (seen in F14 QA). In isolated QA runs each one placed is logged ("[desert]").
 */
public final class DesertFeature extends Feature<DefaultFeatureConfig> {
    public enum Kind{DUNE,OASIS,FOSSIL,CACTI}
    private final Kind kind;
    public DesertFeature(Kind kind){super(DefaultFeatureConfig.CODEC);this.kind=kind;}
    private static final boolean QA=Boolean.getBoolean("aetheria.isolatedQa");
    private static final org.slf4j.Logger LOG=org.slf4j.LoggerFactory.getLogger("aetheria-desert");

    @Override public boolean generate(FeatureContext<DefaultFeatureConfig> context){
        var w=context.getWorld();var o=context.getOrigin();var r=context.getRandom();
        int top=w.getTopY(Heightmap.Type.WORLD_SURFACE,o.getX(),o.getZ());
        var at=new BlockPos(o.getX(),top,o.getZ());
        if(!w.getBlockState(at.down()).isIn(BlockTags.SAND)||!w.getFluidState(at).isEmpty())return false;
        if(com.aetheria.city.CitySites.reserved(at.getX(),at.getZ()))return false;
        boolean ok=switch(kind){
            case DUNE->dune(w,at,r);
            case OASIS->oasis(w,at,r);
            case FOSSIL->fossil(w,at,r);
            case CACTI->cacti(w,at,r);
        };
        if(ok&&QA)LOG.info("[desert] {} at {} {} {}",kind,at.getX(),at.getY(),at.getZ());
        return ok;
    }

    private static int ground(StructureWorldAccess w,int x,int z){return w.getTopY(Heightmap.Type.WORLD_SURFACE,x,z);}
    private static boolean sand(BlockState s){return s.isIn(BlockTags.SAND)||s.isOf(Blocks.SANDSTONE);}
    /** Ground that will hold: sand on top and no hollow in the three blocks under it (a cave roof of one sand block
     *  drops as soon as anything touches it, and whatever was piled on it is left hanging). */
    static boolean firm(StructureWorldAccess w,int x,int g,int z){
        var m=new BlockPos.Mutable(x,g-1,z);if(!sand(w.getBlockState(m)))return false;
        for(int k=2;k<=4;k++){m.setY(g-k);var s=w.getBlockState(m);if(s.isAir()||!s.getFluidState().isEmpty()&&k<4||s.isReplaceable())return false;}
        return true;
    }

    // ---------------------------------------------------------------- dune

    /** A mound 14 to 24 long and 7 to 11 wide, 3 to 6 high, its crest towards the lee end. Sand only on sand. */
    static boolean dune(StructureWorldAccess w,BlockPos at,Random r){
        int L=7+r.nextInt(6),W=3+r.nextInt(3);double H=3+r.nextInt(4);boolean alongX=r.nextBoolean();
        BlockState fill=w.getBlockState(at.down()).isOf(Blocks.RED_SAND)?Blocks.RED_SAND.getDefaultState():Blocks.SAND.getDefaultState();
        int placed=0;var m=new BlockPos.Mutable();
        for(int u=-L;u<=L;u++)for(int v=-W;v<=W;v++){
            // Windward side (u<crest) rises slowly, the lee drops fast: a crest at about two thirds of the length.
            double crest=L*.35,du=u<crest?(u-crest)/(L+crest):(u-crest)/((L-crest)*.55+1);
            double h=H*(1-du*du-(v/(double)W)*(v/(double)W));
            int n=(int)Math.floor(h+r.nextDouble()*.5);if(n<=0)continue;
            int x=at.getX()+(alongX?u:v),z=at.getZ()+(alongX?v:u);
            int g=ground(w,x,z);m.set(x,g,z);
            if(!firm(w,x,g,z)||!w.getFluidState(m).isEmpty())continue;
            for(int k=0;k<n;k++){m.set(x,g+k,z);var s=w.getBlockState(m);if(!s.isAir()&&!s.isReplaceable())break;w.setBlockState(m,fill,Block.NOTIFY_LISTENERS);placed++;}
        }
        return placed>20;
    }

    // ---------------------------------------------------------------- oasis

    /** A pool on flat sand, rimmed with grass, three to five palms, reeds and lily pads; sometimes two camels resting. */
    static boolean oasis(StructureWorldAccess w,BlockPos at,Random r){
        int R=4+r.nextInt(3),cx=at.getX(),cz=at.getZ(),y0=at.getY();
        // Flat enough: every rim column within three of the centre, all sand, no water already.
        for(int dx=-R-3;dx<=R+3;dx+=2)for(int dz=-R-3;dz<=R+3;dz+=2){
            int g=ground(w,cx+dx,cz+dz);if(Math.abs(g-y0)>3)return false;
            var b=w.getBlockState(new BlockPos(cx+dx,g-1,cz+dz));if(!sand(b))return false;
        }
        var m=new BlockPos.Mutable();double rx=R+r.nextDouble(),rz=R-.5+r.nextDouble();
        // Clear whatever grew there, then the pool (water at y0-1, bowl 1 to 3 deep, sand walls), then the rim.
        for(int dx=-R-4;dx<=R+4;dx++)for(int dz=-R-4;dz<=R+4;dz++)for(int y=y0-1;y<=y0+3;y++){
            m.set(cx+dx,y,cz+dz);var s=w.getBlockState(m);if(s.isOf(Blocks.CACTUS)||s.isOf(Blocks.DEAD_BUSH)||s.isReplaceable()&&!s.isAir()&&s.getFluidState().isEmpty())w.setBlockState(m,Blocks.AIR.getDefaultState(),Block.NOTIFY_LISTENERS);}
        for(int dx=-R-4;dx<=R+4;dx++)for(int dz=-R-4;dz<=R+4;dz++){
            double d=Math.sqrt(dx*dx/(rx*rx)+dz*dz/(rz*rz));int x=cx+dx,z=cz+dz;int g=ground(w,x,z);
            if(d<1){
                int depth=d<.4?3:d<.75?2:1;
                for(int y=y0;y<g+2;y++){m.set(x,y,z);w.setBlockState(m,Blocks.AIR.getDefaultState(),Block.NOTIFY_LISTENERS);}
                for(int k=1;k<=depth;k++){m.set(x,y0-k,z);w.setBlockState(m,Blocks.WATER.getDefaultState(),Block.NOTIFY_LISTENERS);}
                m.set(x,y0-depth-1,z);w.setBlockState(m,(r.nextInt(3)==0?Blocks.CLAY:Blocks.SAND).getDefaultState(),Block.NOTIFY_LISTENERS);
                // Walls: anything open beside the water below the surface becomes sand.
                for(var dir:Direction.Type.HORIZONTAL)for(int k=1;k<=depth;k++){m.set(x+dir.getOffsetX(),y0-k,z+dir.getOffsetZ());if(w.getBlockState(m).isAir())w.setBlockState(m,Blocks.SAND.getDefaultState(),Block.NOTIFY_LISTENERS);}
                if(d>.55&&r.nextInt(7)==0){m.set(x,y0,z);w.setBlockState(m,Blocks.LILY_PAD.getDefaultState(),Block.NOTIFY_LISTENERS);}
            }else if(d<1.9){
                // The rim: level it to the water's edge, grass near the water and sand further out.
                for(int y=y0;y<g;y++){m.set(x,y,z);w.setBlockState(m,Blocks.AIR.getDefaultState(),Block.NOTIFY_LISTENERS);}
                for(int y=g;y<y0;y++){m.set(x,y,z);w.setBlockState(m,Blocks.SAND.getDefaultState(),Block.NOTIFY_LISTENERS);}
                boolean green=d<1.45||r.nextDouble()<1.9-d;
                m.set(x,y0-1,z);w.setBlockState(m,(green?Blocks.GRASS_BLOCK:Blocks.SAND).getDefaultState(),Block.NOTIFY_LISTENERS);
                m.set(x,y0,z);
                if(green&&d<1.25&&r.nextInt(3)==0)cane(w,m.toImmutable(),1+r.nextInt(3));
                else if(green&&r.nextInt(3)==0)w.setBlockState(m,(r.nextInt(5)==0?Blocks.FERN:Blocks.SHORT_GRASS).getDefaultState(),Block.NOTIFY_LISTENERS);
            }
        }
        int palms=3+r.nextInt(3);
        for(int i=0;i<palms;i++){
            double a=i*(2*Math.PI/palms)+r.nextDouble()*.7;double d=1.25+r.nextDouble()*.4;
            int x=cx+(int)Math.round(Math.cos(a)*rx*d),z=cz+(int)Math.round(Math.sin(a)*rz*d);
            palm(w,new BlockPos(x,ground(w,x,z),z),r);
        }
        if(r.nextInt(3)==0){
            int n=1+r.nextInt(2);
            for(int i=0;i<n;i++){
                var camel=EntityType.CAMEL.create(w.toServerWorld());if(camel==null)break;
                int x=cx+R+2,z=cz-1+i*3;camel.refreshPositionAndAngles(x+.5,ground(w,x,z),z+.5,r.nextFloat()*360F,0F);
                camel.initialize(w,w.getLocalDifficulty(camel.getBlockPos()),SpawnReason.CHUNK_GENERATION,null);
                camel.setPersistent();w.spawnEntityAndPassengers(camel);
            }
        }
        return true;
    }
    private static void cane(StructureWorldAccess w,BlockPos p,int h){
        // Sugar cane must touch water: only where the block beside its ground is water.
        boolean wet=false;for(var d:Direction.Type.HORIZONTAL)if(w.getFluidState(p.down().offset(d)).isStill())wet=true;
        if(!wet)return;
        for(int i=0;i<h;i++)if(w.getBlockState(p.up(i)).isAir())w.setBlockState(p.up(i),Blocks.SUGAR_CANE.getDefaultState(),Block.NOTIFY_LISTENERS);
    }
    /** A leaning palm, 6 to 9 high, its fronds hanging from a crown. Azalea leaves: their green is fixed, where jungle
     *  leaves take the desert's dry brown tint. Persistent: they never decay. */
    static void palm(StructureWorldAccess w,BlockPos base,Random r){
        // The surface height counts the grass just planted on the rim: step down through it to the ground.
        for(int i=0;i<3&&w.getBlockState(base.down()).isReplaceable()&&w.getFluidState(base.down()).isEmpty();i++)base=base.down();
        if(!w.getBlockState(base.down()).isSolidBlock(w,base.down()))return;
        int H=6+r.nextInt(4);Direction lean=Direction.fromHorizontal(r.nextInt(4));
        BlockState log=Blocks.JUNGLE_LOG.getDefaultState(),leaf=Blocks.AZALEA_LEAVES.getDefaultState().with(Properties.PERSISTENT,true);
        var p=base.mutableCopy();
        for(int i=0;i<H;i++){
            if(i==H/2||i==H-2)p.move(lean);
            if(!w.getBlockState(p).isAir()&&!w.getBlockState(p).isReplaceable())return;
            w.setBlockState(p,log,Block.NOTIFY_LISTENERS);
            // Where the trunk steps sideways the block under it is the trunk below, offset: add a log so it stays joined.
            if(i==H/2||i==H-2){var under=p.down();if(w.getBlockState(under).isAir())w.setBlockState(under,log,Block.NOTIFY_LISTENERS);}
            p.move(Direction.UP);
        }
        var crown=p.toImmutable();
        w.setBlockState(crown,leaf,Block.NOTIFY_LISTENERS);
        for(var d:Direction.Type.HORIZONTAL){
            var f=crown.mutableCopy();
            for(int k=1;k<=3;k++){f.move(d);if(k==3)f.move(Direction.DOWN);if(w.getBlockState(f).isAir())w.setBlockState(f,leaf,Block.NOTIFY_LISTENERS);}
            var diag=crown.offset(d).offset(d.rotateYClockwise());if(w.getBlockState(diag).isAir())w.setBlockState(diag,leaf,Block.NOTIFY_LISTENERS);
        }
        if(w.getBlockState(crown.up()).isAir())w.setBlockState(crown.up(),leaf,Block.NOTIFY_LISTENERS);
    }

    // ---------------------------------------------------------------- fossil

    /** The bones of something huge, half in the sand: a spine 11 to 19 long, ribs arching from it, and a skull. */
    static boolean fossil(StructureWorldAccess w,BlockPos at,Random r){
        int len=5+r.nextInt(5);boolean alongX=r.nextBoolean();int y=at.getY()-1;
        BlockState spine=Blocks.BONE_BLOCK.getDefaultState().with(Properties.AXIS,alongX?Direction.Axis.X:Direction.Axis.Z);
        BlockState rib=Blocks.BONE_BLOCK.getDefaultState().with(Properties.AXIS,Direction.Axis.Y);
        var m=new BlockPos.Mutable();int placed=0;
        // The whole length, skull included, lies on firm sand and roughly level, or there is no fossil here.
        for(int u=-len;u<=len+5;u++){
            int x=at.getX()+(alongX?u:0),z=at.getZ()+(alongX?0:u);int g=ground(w,x,z);
            if(Math.abs(g-at.getY())>4||!firm(w,x,g,z))return false;
        }
        for(int u=-len;u<=len;u++){
            int x=at.getX()+(alongX?u:0),z=at.getZ()+(alongX?0:u);int g=ground(w,x,z);
            // The spine follows the sand a block under its surface, so it shows only here and there.
            m.set(x,g-1,z);w.setBlockState(m,spine,Block.NOTIFY_LISTENERS);placed++;
            if(Math.floorMod(u,2)!=0||Math.abs(u)>len-2)continue;
            double R=3.2+(1-Math.abs(u)/(double)len)*1.8;
            for(int s:new int[]{-1,1}){
                int lastA=0,lastH=-1;
                for(double t=0;t<=1.65;t+=.12){
                    int a=(int)Math.round(s*R*Math.cos(t)),h=(int)Math.round(R*Math.sin(t)*1.15);
                    if(a==lastA&&h==lastH)continue;lastA=a;lastH=h;
                    int bx=x+(alongX?0:a),bz=z+(alongX?a:0);
                    m.set(bx,g-1+h,bz);var here=w.getBlockState(m);
                    if(here.isAir()||here.isReplaceable()||sand(here)){w.setBlockState(m,rib,Block.NOTIFY_LISTENERS);placed++;}
                    // Keep each step joined to the one under it (a rib never hangs).
                    m.move(Direction.DOWN);if(w.getBlockState(m).isAir())w.setBlockState(m,rib,Block.NOTIFY_LISTENERS);
                }
            }
        }
        // The skull at one end: a 3 x 3 x 4 block of bone, two dark eyes, jaw on the sand.
        int end=len+2;int sx=at.getX()+(alongX?end:0),sz=at.getZ()+(alongX?0:end);int g=ground(w,sx,sz);
        for(int a=-1;a<=1;a++)for(int h=0;h<3;h++)for(int b=0;b<4;b++){
            int x=sx+(alongX?b:a),z=sz+(alongX?a:b);m.set(x,g-1+h,z);
            boolean eye=h==1&&b==2&&a!=0;
            w.setBlockState(m,eye?Blocks.AIR.getDefaultState():Blocks.BONE_BLOCK.getDefaultState(),Block.NOTIFY_LISTENERS);
        }
        // Fill anything open under the skull down to the sand.
        for(int a=-1;a<=1;a++)for(int b=0;b<4;b++){
            int x=sx+(alongX?b:a),z=sz+(alongX?a:b);m.set(x,g-2,z);
            for(int k=0;k<6&&w.getBlockState(m).isAir();k++,m.move(Direction.DOWN))w.setBlockState(m,Blocks.SAND.getDefaultState(),Block.NOTIFY_LISTENERS);
        }
        return placed>10;
    }

    // ---------------------------------------------------------------- cacti

    /** Five to ten cacti, one to five high, with dead bushes; each stands on sand with nothing solid beside it. */
    static boolean cacti(StructureWorldAccess w,BlockPos at,Random r){
        int n=5+r.nextInt(6),placed=0;var m=new BlockPos.Mutable();
        for(int i=0;i<n*3&&placed<n;i++){
            int x=at.getX()+r.nextInt(15)-7,z=at.getZ()+r.nextInt(15)-7,g=ground(w,x,z);
            m.set(x,g-1,z);if(!w.getBlockState(m).isIn(BlockTags.SAND)||!firm(w,x,g,z))continue;
            int h=r.nextInt(10)<6?1+r.nextInt(3):3+r.nextInt(3);
            boolean clear=true;
            for(int k=0;k<h&&clear;k++)for(var d:Direction.Type.HORIZONTAL){m.set(x,g+k,z).move(d);if(!w.getBlockState(m).isAir())clear=false;}
            for(int k=0;k<h&&clear;k++){m.set(x,g+k,z);if(!w.getBlockState(m).isAir())clear=false;}
            if(!clear)continue;
            for(int k=0;k<h;k++){m.set(x,g+k,z);w.setBlockState(m,Blocks.CACTUS.getDefaultState(),Block.NOTIFY_LISTENERS);}
            placed++;
            if(r.nextBoolean()){int bx=x+r.nextInt(5)-2,bz=z+r.nextInt(5)-2,bg=ground(w,bx,bz);m.set(bx,bg,bz);
                if(w.getBlockState(m).isAir()&&w.getBlockState(m.down()).isIn(BlockTags.SAND)&&firm(w,bx,bg,bz)){
                    boolean free=true;for(var d:Direction.Type.HORIZONTAL)if(w.getBlockState(m.offset(d)).isOf(Blocks.CACTUS))free=false;
                    if(free)w.setBlockState(m,Blocks.DEAD_BUSH.getDefaultState(),Block.NOTIFY_LISTENERS);}}
        }
        return placed>=3;
    }
}

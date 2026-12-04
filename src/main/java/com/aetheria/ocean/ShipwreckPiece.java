package com.aetheria.ocean;

import net.minecraft.block.*;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.entity.*;
import net.minecraft.entity.mob.DrownedEntity;
import net.minecraft.item.*;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.*;
import net.minecraft.state.property.Properties;
import net.minecraft.structure.*;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.*;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.*;
import net.minecraft.world.gen.StructureAccessor;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import java.util.*;
import com.aetheria.ocean.ShipwreckLayout.Kind;
import com.aetheria.ocean.ShipwreckLayout.Spec;
import static com.aetheria.ocean.ShipwreckLayout.*;

/**
 * Um naufrágio é construído a partir de formas implícitas de casco: cada voxel do mundo é levado de volta ao referencial do próprio navio e consultado sobre o que
 * contém. Isso mantém sólido um casco adernado, de proa enterrada ou partido em qualquer ângulo, e deixa cada chunk reconstruir sozinho a sua parte.
 * Só a seed do layout e as alturas amostradas do fundo do mar são salvas.
 */
public final class ShipwreckPiece extends StructurePiece {
    private record Debris(int dx,int dz,int type,int dir,int size){}
    public static final int COLD=0,TEMPERATE=1,WARM=2;
    private final Kind kind;private final long seed;private final int cx,cz,climate;private final int[] floors;
    // Os chunks de um local são gerados em várias threads de trabalho: o plano é publicado inteiro, destroços antes dos cascos.
    private volatile List<Hull> hulls;private volatile List<Debris> debris;

    public ShipwreckPiece(Kind kind,long seed,int cx,int cz,int climate,int[] floors){
        super(OceanLife.WRECK_PIECE,0,new BlockBox(cx,floors[0],cz,cx,floors[0],cz));
        this.kind=kind;this.seed=seed;this.cx=cx;this.cz=cz;this.climate=climate;this.floors=floors;
        boundingBox=bounds();
    }
    public ShipwreckPiece(NbtCompound n){
        super(OceanLife.WRECK_PIECE,n);kind=Kind.of(n.getString("Kind"));seed=n.getLong("Seed");cx=n.getInt("CX");cz=n.getInt("CZ");climate=n.getInt("Climate");floors=n.getIntArray("Floors");
    }
    @Override protected void writeNbt(StructureContext c,NbtCompound n){n.putString("Kind",kind.id());n.putLong("Seed",seed);n.putInt("CX",cx);n.putInt("CZ",cz);n.putInt("Climate",climate);n.putIntArray("Floors",floors);}
    public Kind kind(){return kind;}
    public List<Hull> hulls(){if(hulls==null)build();return hulls;}

    private void build(){
        var specs=layout(kind,seed);var list=new ArrayList<Hull>();
        for(int i=0;i<specs.size();i++){var s=specs.get(i);list.add(new Hull(s,cx+s.dx(),cz+s.dz(),floors[Math.min(i,floors.length-1)],i,kind==Kind.BEACHED));}
        var r=new java.util.Random(seed^0x5eaL);var d=new ArrayList<Debris>();
        int radius=kind==Kind.GRAVEYARD?30:list.getFirst().spec.len()/2+7;int n=kind==Kind.GRAVEYARD?26:kind==Kind.COG?16:6+list.getFirst().spec.len()/4;
        for(int i=0;i<n;i++){double a=r.nextDouble()*6.283;int dist=4+r.nextInt(radius);d.add(new Debris((int)(Math.cos(a)*dist),(int)(Math.sin(a)*dist),kind==Kind.COG&&r.nextInt(3)>0?1:r.nextInt(kind==Kind.GRAVEYARD?7:6),r.nextInt(4),3+r.nextInt(6)));}
        for(var h:list)for(int m=0;m<h.mastX.length;m++)if(h.fallen[m]){
            var top=h.parts.getFirst().world(h.mastX[m]+.5,h.spec.depth()+3,0);double a=Math.toRadians(h.spec.yaw()+90+(r.nextBoolean()?0:180));
            d.add(new Debris((int)(top.x-cx+Math.cos(a)*(h.spec.beam()/2+2)),(int)(top.z-cz+Math.sin(a)*(h.spec.beam()/2+2)),9,r.nextInt(4),5+r.nextInt(5)));
        }
        debris=d;hulls=list;
    }
    private BlockBox bounds(){
        build();BlockBox box=null;
        for(var h:hulls)for(var p:h.parts){var b=p.bounds(h,climate);box=box==null?b:box.encompass(b);}
        int r=kind==Kind.GRAVEYARD?32:hulls.getFirst().spec.len()/2+18;int f=floors[0];
        box=box.encompass(new BlockBox(cx-r,f-4,cz-r,cx+r,f+6,cz+r));
        return box;
    }

    // ---------------------------------------------------------------- hull
    /** A paleta e a forma de um navio, amostradas por uma ou duas partes rígidas (proa e popa se afastam quando ele se partiu). */
    public static final class Hull {
        final Spec spec;final List<Part> parts=new ArrayList<>();final int index;final boolean beached;
        final int[] mastX,mastH;final boolean[] fallen;final int castle,castleH,fore,foreH,lower,gunY;final double[][] holes;
        final BlockState plank,alt,stripped,fence,sail,sailAlt,lantern;final Block log;
        Hull(Spec s,int x,int z,int floor,int index,boolean beached){
            spec=s;this.index=index;this.beached=beached;var r=new java.util.Random(s.seed());int len=s.len(),d=s.depth();
            switch(s.kind()){
                case FISHING_BOAT->{plank=Blocks.OAK_PLANKS.getDefaultState();alt=Blocks.BIRCH_PLANKS.getDefaultState();log=Blocks.OAK_LOG;stripped=Blocks.STRIPPED_OAK_WOOD.getDefaultState();fence=Blocks.OAK_FENCE.getDefaultState();sail=Blocks.WHITE_WOOL.getDefaultState();sailAlt=Blocks.LIGHT_GRAY_WOOL.getDefaultState();}
                case GALLEON->{plank=Blocks.DARK_OAK_PLANKS.getDefaultState();alt=Blocks.SPRUCE_PLANKS.getDefaultState();log=Blocks.DARK_OAK_LOG;stripped=Blocks.STRIPPED_DARK_OAK_WOOD.getDefaultState();fence=Blocks.DARK_OAK_FENCE.getDefaultState();sail=Blocks.WHITE_WOOL.getDefaultState();sailAlt=Blocks.RED_WOOL.getDefaultState();}
                case WARSHIP->{plank=Blocks.DARK_OAK_PLANKS.getDefaultState();alt=Blocks.WARPED_PLANKS.getDefaultState();log=Blocks.DARK_OAK_LOG;stripped=Blocks.STRIPPED_MANGROVE_WOOD.getDefaultState();fence=Blocks.DARK_OAK_FENCE.getDefaultState();sail=Blocks.GRAY_WOOL.getDefaultState();sailAlt=Blocks.BLACK_WOOL.getDefaultState();}
                case COG->{plank=Blocks.OAK_PLANKS.getDefaultState();alt=Blocks.SPRUCE_PLANKS.getDefaultState();log=Blocks.SPRUCE_LOG;stripped=Blocks.STRIPPED_SPRUCE_WOOD.getDefaultState();fence=Blocks.SPRUCE_FENCE.getDefaultState();sail=Blocks.WHITE_WOOL.getDefaultState();sailAlt=Blocks.BROWN_WOOL.getDefaultState();}
                default->{plank=Blocks.SPRUCE_PLANKS.getDefaultState();alt=Blocks.OAK_PLANKS.getDefaultState();log=Blocks.SPRUCE_LOG;stripped=Blocks.STRIPPED_SPRUCE_WOOD.getDefaultState();fence=Blocks.SPRUCE_FENCE.getDefaultState();sail=Blocks.WHITE_WOOL.getDefaultState();sailAlt=Blocks.LIGHT_GRAY_WOOL.getDefaultState();}
            }
            lantern=(s.kind()==Kind.WARSHIP?Blocks.SOUL_LANTERN:Blocks.LANTERN).getDefaultState();
            double[] at=switch(s.kind()){case FISHING_BOAT->new double[]{.55};case CARAVEL->new double[]{.36,.64};case GALLEON,WARSHIP->new double[]{.3,.52,.74};default->new double[]{.5};};
            int full=switch(s.kind()){case FISHING_BOAT->5;case CARAVEL->d+10;case COG->d+11;default->d+15;};
            mastX=new int[at.length];mastH=new int[at.length];fallen=new boolean[at.length];
            for(int i=0;i<at.length;i++){mastX[i]=(int)(len*at[i]);boolean snap=r.nextInt(s.kind()==Kind.WARSHIP?4:2)==0;mastH[i]=snap?2+r.nextInt(Math.max(1,full/2)):full-(i==1?0:2);fallen[i]=snap&&!beached&&s.kind()!=Kind.FISHING_BOAT;}
            castle=switch(s.kind()){case GALLEON->(int)(len*.24);case WARSHIP->(int)(len*.26);case CARAVEL->(int)(len*.25);case COG->(int)(len*.2);default->0;};
            castleH=switch(s.kind()){case GALLEON,WARSHIP->4;case CARAVEL->3;default->2;};
            fore=switch(s.kind()){case GALLEON,WARSHIP->(int)(len*.15);case COG->(int)(len*.18);default->0;};foreH=2;
            lower=s.kind()==Kind.GALLEON||s.kind()==Kind.WARSHIP?d-3:-9;gunY=lower+1;
            int nh=s.kind()==Kind.FISHING_BOAT?1:2+r.nextInt(3);holes=new double[nh][];
            for(int i=0;i<nh;i++)holes[i]=new double[]{2+r.nextInt(Math.max(1,len-4)),1+r.nextInt(Math.max(1,d)),(r.nextBoolean()?1:-1)*s.beam()*.45,1.5+r.nextDouble()*(s.kind()==Kind.FISHING_BOAT?.6:1.8)};
            // Assenta o casco de modo que seu ponto mais baixo fique `bury` blocos dentro do fundo do mar, qualquer que seja a inclinação.
            double[] rot=rot(s.yaw(),s.pitch(),s.roll());double ox=x+.5,oz=z+.5;
            double oy=floor+1-s.bury()-lowest(rot,len/2.0,s.broken()>0?s.broken():len);
            parts.add(new Part(0,s.broken()>0?s.broken():len+6,len/2.0,ox,oy,oz,rot,false));
            if(s.broken()>0){
                // A proa se soltou, deslizou adiante e assentou mais fundo, de nariz para baixo e virada.
                double[] rotB=rot(s.yaw()+(r.nextBoolean()?1:-1)*(12+r.nextInt(20)),s.pitch()-6-r.nextInt(10),s.roll()+(r.nextBoolean()?1:-1)*(10+r.nextInt(25)));
                var hinge=parts.getFirst().world(s.broken(),0,0);var ahead=new Vec3d(-Math.sin(Math.toRadians(s.yaw())),0,Math.cos(Math.toRadians(s.yaw())));
                double gap=2+r.nextInt(3);
                double hy=floor+1-s.bury()-1-lowestFrom(rotB,s.broken(),s.broken(),len);
                parts.add(new Part(s.broken(),len+6,s.broken(),hinge.x+ahead.x*gap,hy,hinge.z+ahead.z*gap,rotB,true));
            }
        }
        private double lowest(double[] rot,double pivot,int to){return lowestFrom(rot,pivot,0,to);}
        private double lowestFrom(double[] rot,double pivot,int from,int to){
            double min=Double.MAX_VALUE;int d=spec.depth();double b=spec.beam()*.5;
            for(int i=0;i<=4;i++){double x=from+(to-from)*i/4.0-pivot;
                for(double[] p:new double[][]{{x,0,0},{x,1,b*.6},{x,1,-b*.6},{x,d,b*.9},{x,d,-b*.9}}){double y=rot[3]*p[0]+rot[4]*p[1]+rot[5]*p[2];min=Math.min(min,y);}}
            return min;
        }
        int deckY(int x){return spec.depth()+(x>=spec.len()-2?1:0);}
        int roofY(int x){return x<castle?spec.depth()+castleH:x>=spec.len()-fore&&fore>0?spec.depth()+foreH:deckY(x);}
        double halfWidth(int x,int y){
            double t=(x+.5)/spec.len();
            double plan=t>.66?Math.sqrt(Math.max(0,(1-t)/.34)):t<.12?.74+.26*(t/.12):1;
            double sec=y>=spec.depth()?1:.32+.68*Math.sqrt(Math.max(0,(y+.5)/spec.depth()));
            return spec.beam()*.5*plan*sec;
        }
        boolean gun(int x,int y){return lower>0&&y==gunY&&x>castle&&x<spec.len()-fore-1&&(x-castle)%3==1;}
        int top(){int t=0;for(int i=0;i<mastH.length;i++)t=Math.max(t,deckY(mastX[i])+mastH[i]);return Math.max(t,spec.depth()+castleH+1);}
        /** O que um voxel no referencial do navio contém; null deixa o mundo (fundo do mar, água, ar) intocado. */
        BlockState at(Part part,int x,int y,int z,int climate,boolean deepSite){
            var s=spec;int len=s.len();
            if(x<-1||x>=len+5||y<0||y>top())return null;
            if(s.broken()>0){int cut=s.broken()+(int)(h(s.seed(),0,y,z)%3)-1;if(part.bow?x<cut:x>=cut)return null;}
            int az=Math.abs(z),deck=deckY(Math.max(0,Math.min(len-1,x))),roof=roofY(Math.max(0,Math.min(len-1,x)));long hash=h(s.seed(),x,y,z);int pct=(int)(hash%100);
            for(int i=0;i<mastX.length;i++){
                if(x==mastX[i]&&z==0&&y>=1&&y<=deck+mastH[i])return log(part.axisY);
                if(!fallen[i]&&mastH[i]>=6){
                    int yard=deck+mastH[i]-2,half=Math.min(s.beam()/2+1,mastH[i]/2+1);
                    if(x==mastX[i]&&y==yard&&az<=half)return log(part.axisZ);
                    int sailTop=yard-1,sailLow=yard-Math.max(3,mastH[i]/2);
                    if(x==mastX[i]+1&&y<=sailTop&&y>=sailLow&&az<half&&pct>=(y==sailLow?55:30))return s.kind()==Kind.GALLEON&&((z+40)%3==0)?sailAlt:pct<45?sailAlt:sail;
                }
            }
            if(x>=len){if(x<len+4&&z==0&&y==deck+1+(x-len)/2&&s.kind()!=Kind.FISHING_BOAT)return log(part.axisX);return null;}
            if(x<0)return null;
            double w=halfWidth(x,Math.min(y,s.depth()));
            for(var hole:holes){double dx=x-hole[0],dy=y-hole[1],dz=z-hole[2];if(dx*dx+dy*dy+dz*dz<hole[3]*hole[3])return null;}
            if(y==roof+1){if(az<=w+.01&&az>w-1&&pct<55&&s.kind()!=Kind.FISHING_BOAT)return fence;return null;}
            if(y>roof)return null;
            if(az>w+.01){if(gun(x,y)&&az<=w+1.01)return Blocks.POLISHED_BASALT.getDefaultState().with(Properties.AXIS,part.axisZ);return null;}
            boolean shell=az>w-1||x==0&&y>0||y==0;
            if(shell){
                if(gun(x,y))return Blocks.POLISHED_BASALT.getDefaultState().with(Properties.AXIS,part.axisZ);
                if(y==deck+2&&x<castle&&x%3==1&&x>0)return null;
                if(pct<5)return null;
                if(y==0&&az==0)return log(part.axisX);
                boolean low=y<s.depth()-1&&!beached;
                if(low&&pct<14)return climate==WARM?(pct%3==0?Blocks.BRAIN_CORAL_BLOCK:pct%3==1?Blocks.TUBE_CORAL_BLOCK:Blocks.HORN_CORAL_BLOCK).getDefaultState():(pct%2==0?Blocks.DEAD_BRAIN_CORAL_BLOCK:Blocks.DEAD_TUBE_CORAL_BLOCK).getDefaultState();
                if(pct<26)return stripped;
                if(pct<38)return alt;
                return plank;
            }
            boolean hatch=Math.abs(x-len/2)<=1&&az<=1;
            if(s.kind()==Kind.FISHING_BOAT){if(y==1&&x%3==0&&pct<80)return plank;return null;}
            if((y==deck&&!hatch||y==roof&&roof!=deck||y==lower&&!(x%7==3&&az<=1))&&pct>=18)return pct<30?alt:plank;
            if(x==castle-1&&castle>0&&y>deck&&y<roof&&!(az==0&&y<=deck+2))return plank;
            if(x==len-fore&&fore>0&&y>deck&&y<roof&&!(az<=1&&y<=deck+1))return plank;
            // Carga no porão, areia acumulada sobre o piso.
            if(y==1&&az<w-1){
                if(s.kind()==Kind.COG&&pct<45&&x>castle&&x<len-fore-1)return pct<30?Blocks.BARREL.getDefaultState().with(Properties.FACING,Direction.UP):Blocks.HAY_BLOCK.getDefaultState().with(Properties.AXIS,part.axisY);
                if(pct<12&&!deepSite)return Blocks.BARREL.getDefaultState().with(Properties.FACING,Direction.UP);
                if(Math.abs(s.roll())<25&&pct>=70)return (climate==COLD&&pct>90?Blocks.GRAVEL:Blocks.SAND).getDefaultState();
            }
            if(beached&&y==2&&az<w-1&&pct>=60&&Math.abs(s.roll())<30)return Blocks.SAND.getDefaultState();
            return null;
        }
        private BlockState log(Direction.Axis a){return log.getDefaultState().with(Properties.AXIS,a);}
        /** Acessórios fixos, colocados exatamente uma vez pela transformação direta. */
        List<Fitting> fittings(){
            var out=new ArrayList<Fitting>();var s=spec;int len=s.len(),d=s.depth();String k=s.kind().id();
            switch(s.kind()){
                case FISHING_BOAT->out.add(new Fitting(len/3,1,0,"chests/wreck_fisher"));
                case CARAVEL->{out.add(new Fitting(Math.max(1,castle/2),d+1,0,"chests/wreck_captain"));out.add(new Fitting(len/2+2,1,1,"chests/wreck_cargo"));}
                case GALLEON->{out.add(new Fitting(Math.max(1,castle/2),d+1,0,"chests/wreck_captain"));out.add(new Fitting(len*2/5,gunY,-2,"chests/wreck_armory"));out.add(new Fitting(len*3/5,1,1,"chests/wreck_cargo"));}
                case WARSHIP->{out.add(new Fitting(Math.max(1,castle/2),d+1,0,"chests/wreck_ghost"));out.add(new Fitting(len*2/5,gunY,2,"chests/wreck_armory"));}
                case COG->{out.add(new Fitting(Math.max(1,castle/2),d+1,0,"chests/wreck_captain"));out.add(new Fitting(len/2-2,1,-2,"chests/wreck_cargo"));out.add(new Fitting(len/2+3,1,2,"chests/wreck_cargo"));}
                default->{}
            }
            if(s.kind()!=Kind.FISHING_BOAT){out.add(new Fitting(len/2+3,d+1,s.beam()/2-2,"lantern"));if(castle>0)out.add(new Fitting(castle-2,d+castleH+1,0,"lantern"));if(s.kind()==Kind.WARSHIP)for(int i=1;i<4;i++)out.add(new Fitting(castle+i*(len-castle)/4,d+1,(i%2==0?1:-1)*(s.beam()/2-2),"lantern"));}
            out.add(new Fitting(len/2-3,d+1,-1,"skull"));
            return out;
        }
    }
    record Fitting(int x,int y,int z,String what){}
    /** Uma seção rígida: intervalo [from,to) no referencial do navio e a transformação que a leva ao mundo. */
    public static final class Part {
        final int from,to;final double pivot,ox,oy,oz;final double[] r;final boolean bow;final Direction.Axis axisX,axisY,axisZ;
        Part(int from,int to,double pivot,double ox,double oy,double oz,double[] r,boolean bow){
            this.from=from;this.to=to;this.pivot=pivot;this.ox=ox;this.oy=oy;this.oz=oz;this.r=r;this.bow=bow;
            axisX=axis(r[0],r[3],r[6]);axisY=axis(r[1],r[4],r[7]);axisZ=axis(r[2],r[5],r[8]);
        }
        private static Direction.Axis axis(double x,double y,double z){double ax=Math.abs(x),ay=Math.abs(y),az=Math.abs(z);return ay>=ax&&ay>=az?Direction.Axis.Y:ax>=az?Direction.Axis.X:Direction.Axis.Z;}
        Vec3d world(double x,double y,double z){double lx=x-pivot;return new Vec3d(ox+r[0]*lx+r[1]*y+r[2]*z,oy+r[3]*lx+r[4]*y+r[5]*z,oz+r[6]*lx+r[7]*y+r[8]*z);}
        /** Centro do voxel do mundo para voxel no referencial do navio, pela transposta da rotação. */
        int[] local(int wx,int wy,int wz){
            double dx=wx+.5-ox,dy=wy+.5-oy,dz=wz+.5-oz;
            double lx=r[0]*dx+r[3]*dy+r[6]*dz+pivot,ly=r[1]*dx+r[4]*dy+r[7]*dz,lz=r[2]*dx+r[5]*dy+r[8]*dz;
            return new int[]{MathHelper.floor(lx),MathHelper.floor(ly),(int)Math.round(lz)};
        }
        BlockBox bounds(Hull h,int climate){
            int top=h.top()+1;double b=h.spec.beam()*.5+2;double minX=1e9,minY=1e9,minZ=1e9,maxX=-1e9,maxY=-1e9,maxZ=-1e9;
            for(double x:new double[]{from-1,Math.min(to,h.spec.len()+5)})for(double y:new double[]{-1,top})for(double z:new double[]{-b,b}){
                var p=world(x,y,z);minX=Math.min(minX,p.x);minY=Math.min(minY,p.y);minZ=Math.min(minZ,p.z);maxX=Math.max(maxX,p.x);maxY=Math.max(maxY,p.y);maxZ=Math.max(maxZ,p.z);
            }
            // Folga para a alga (kelp) que cresce do convés.
            return new BlockBox(MathHelper.floor(minX)-1,MathHelper.floor(minY)-1,MathHelper.floor(minZ)-1,MathHelper.ceil(maxX)+1,MathHelper.ceil(maxY)+(h.beached?1:9),MathHelper.ceil(maxZ)+1);
        }
    }

    // ---------------------------------------------------------------- generation
    /** Uma falha aqui nunca pode derrubar a geração de chunks (e com ela a thread do servidor): o naufrágio apenas fica parcial. */
    @Override public void generate(StructureWorldAccess w,StructureAccessor sa,ChunkGenerator gen,Random random,BlockBox box,ChunkPos cp,BlockPos pivot){
        try{place(w,gen,box);}catch(RuntimeException e){com.aetheria.Aetheria.LOGGER.error("[Aetheria] wreck {} at {},{} failed in chunk {}",kind.id(),cx,cz,cp,e);}
    }
    private void place(StructureWorldAccess w,ChunkGenerator gen,BlockBox box){
        var hulls=hulls();
        int sea=gen.getSeaLevel();boolean deepSite=sea-floors[0]>28;
        int x0=Math.max(box.getMinX(),boundingBox.getMinX()),x1=Math.min(box.getMaxX(),boundingBox.getMaxX());
        int y0=Math.max(box.getMinY(),boundingBox.getMinY()),y1=Math.min(box.getMaxY(),boundingBox.getMaxY());
        int z0=Math.max(box.getMinZ(),boundingBox.getMinZ()),z1=Math.min(box.getMaxZ(),boundingBox.getMaxZ());
        if(x0>x1||y0>y1||z0>z1)return;
        // Amostra uma vez com margem de um voxel para que a decoração possa consultar vizinhos do outro lado da borda do chunk.
        int nx=x1-x0+3,ny=y1-y0+3,nz=z1-z0+3;var grid=new BlockState[nx*ny*nz];
        for(var hull:hulls)for(var part:hull.parts){
            var pb=part.bounds(hull,climate);
            int ax=Math.max(x0-1,pb.getMinX()),bx=Math.min(x1+1,pb.getMaxX()),ay=Math.max(y0-1,pb.getMinY()),by=Math.min(y1+1,pb.getMaxY()),az=Math.max(z0-1,pb.getMinZ()),bz=Math.min(z1+1,pb.getMaxZ());
            for(int x=ax;x<=bx;x++)for(int y=ay;y<=by;y++)for(int z=az;z<=bz;z++){
                int i=((x-x0+1)*ny+(y-y0+1))*nz+(z-z0+1);if(grid[i]!=null)continue;
                int[] l=part.local(x,y,z);if(l[0]<part.from-1||l[0]>=part.to)continue;
                grid[i]=hull.at(part,l[0],l[1],l[2],climate,deepSite);
            }
        }
        var m=new BlockPos.Mutable();
        for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++)for(int y=y0;y<=y1;y++){
            var s=grid[((x-x0+1)*ny+(y-y0+1))*nz+(z-z0+1)];if(s==null)continue;
            m.set(x,y,z);put(w,m,s);
        }
        decorate(w,grid,x0,y0,z0,x1,y1,z1,ny,nz,sea,deepSite);
        for(var hull:hulls)for(var f:hull.fittings())for(var part:hull.parts){
            if(f.x()<part.from||f.x()>=part.to)continue;
            var p=part.world(f.x()+.5,f.y()+.5,f.z());var at=BlockPos.ofFloored(p);
            if(!box.contains(at)||!boundingBox.contains(at))continue;
            switch(f.what()){
                case "lantern"->put(w,at,hull.lantern.with(Properties.HANGING,false));
                case "skull"->{if(w.getBlockState(at).isOf(net.minecraft.block.Blocks.WATER)||w.isAir(at))put(w,at,Blocks.SKELETON_SKULL.getDefaultState().with(Properties.ROTATION,(int)(h(seed,at.getX(),0,at.getZ())%16)));}
                default->{
                    var facing=Direction.fromRotation(hull.spec.yaw()+(f.z()>=0?90:-90));
                    put(w,at,Blocks.CHEST.getDefaultState().with(ChestBlock.FACING,facing));
                    if(w.getBlockEntity(at) instanceof ChestBlockEntity chest)chest.setLootTable(RegistryKey.of(RegistryKeys.LOOT_TABLE,OceanContent.id(f.what())),h(seed,at.getX(),at.getY(),at.getZ()));
                }
            }
        }
        scatter(w,box,sea);
        crew(w,box);
    }
    /** Coloca um estado, deixando-o alagado quando o local já contém água. */
    private static void put(StructureWorldAccess w,BlockPos p,BlockState s){
        if(w.getBlockState(p).isOf(Blocks.BEDROCK))return;
        if(s.contains(Properties.WATERLOGGED))s=s.with(Properties.WATERLOGGED,w.getFluidState(p).isIn(net.minecraft.registry.tag.FluidTags.WATER));
        w.setBlockState(p,s,2);
    }
    private static boolean solidShip(BlockState s){return s!=null&&s.isOpaque()&&!s.isOf(Blocks.SAND)&&!s.isOf(Blocks.GRAVEL);}
    /** Vida marinha no naufrágio: alga, coral e pepinos-do-mar em cima, líquen e leques nas laterais. Decidido por voxel a partir de um hash, para que os chunks concordem. */
    private void decorate(StructureWorldAccess w,BlockState[] grid,int x0,int y0,int z0,int x1,int y1,int z1,int ny,int nz,int sea,boolean deep){
        var m=new BlockPos.Mutable();
        for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++)for(int y=y0;y<=y1;y++){
            int i=((x-x0+1)*ny+(y-y0+1))*nz+(z-z0+1);if(grid[i]!=null)continue;
            m.set(x,y,z);var here=w.getBlockState(m);boolean water=here.isOf(Blocks.WATER)&&here.getFluidState().isStill();
            if(!water&&!here.isAir())continue;
            long hash=h(seed^0xdecL,x,y,z);int pct=(int)(hash%1000);
            if(solidShip(grid[i-nz])){
                if(!water){if(pct<70&&kind==Kind.BEACHED)w.setBlockState(m,Blocks.SAND.getDefaultState(),2);continue;}
                BlockState top=topLife(pct,deep);if(top==null)continue;
                if(top.isOf(Blocks.KELP_PLANT)){
                    int tall=2+(int)(hash>>>20)%Math.max(2,Math.min(12,sea-1-y));int k=0;
                    for(;k<tall&&y+k<=y1&&y+k<sea-1;k++){var p=m.up(k);var g=grid[i+k*nz];if(g!=null||!w.getBlockState(p).isOf(Blocks.WATER))break;}
                    for(int j=0;j<k;j++)w.setBlockState(m.up(j),j==k-1?Blocks.KELP.getDefaultState().with(Properties.AGE_25,22+(int)(hash%3)):Blocks.KELP_PLANT.getDefaultState(),2);
                }else w.setBlockState(m,top,2);
                continue;
            }
            if(!water||pct>=(deep?60:climate==WARM?55:25))continue;
            for(var d:Direction.Type.HORIZONTAL){
                int j=i+d.getOffsetX()*ny*nz+d.getOffsetZ();if(!solidShip(grid[j]))continue;
                BlockState wall=climate==WARM&&!deep?wallFan(pct,d.getOpposite()):Blocks.GLOW_LICHEN.getDefaultState().with(net.minecraft.block.MultifaceGrowthBlock.getProperty(d),true).with(Properties.WATERLOGGED,true);
                w.setBlockState(m,wall,2);break;
            }
        }
    }
    private BlockState topLife(int pct,boolean deep){
        if(deep){if(pct<70)return OceanLife.GLOW_ALGAE.getDefaultState();if(pct<110)return Blocks.SEA_PICKLE.getDefaultState().with(Properties.PICKLES,1+pct%4);if(pct<140)return OceanLife.SEA_ANEMONE.getDefaultState();if(pct<175)return Blocks.KELP_PLANT.getDefaultState();return null;}
        return switch(climate){
            case WARM->pct<120?coral(pct):pct<170?Blocks.SEAGRASS.getDefaultState():pct<210?Blocks.SEA_PICKLE.getDefaultState().with(Properties.PICKLES,1+pct%4):pct<235?OceanLife.SEA_ANEMONE.getDefaultState():null;
            case COLD->pct<90?Blocks.KELP_PLANT.getDefaultState():pct<130?Blocks.SEA_PICKLE.getDefaultState().with(Properties.PICKLES,1+pct%3):pct<170?Blocks.DEAD_TUBE_CORAL_FAN.getDefaultState():null;
            default->pct<140?Blocks.SEAGRASS.getDefaultState():pct<220?Blocks.KELP_PLANT.getDefaultState():pct<250?Blocks.SEA_PICKLE.getDefaultState().with(Properties.PICKLES,1+pct%3):pct<265?OceanLife.SEA_ANEMONE.getDefaultState():null;
        };
    }
    private static BlockState coral(int pct){
        Block[] plants={Blocks.TUBE_CORAL,Blocks.BRAIN_CORAL,Blocks.BUBBLE_CORAL,Blocks.FIRE_CORAL,Blocks.HORN_CORAL,Blocks.TUBE_CORAL_FAN,Blocks.BRAIN_CORAL_FAN,Blocks.FIRE_CORAL_FAN};
        return plants[pct%plants.length].getDefaultState();
    }
    private static BlockState wallFan(int pct,Direction facing){
        Block[] fans={Blocks.TUBE_CORAL_WALL_FAN,Blocks.BRAIN_CORAL_WALL_FAN,Blocks.BUBBLE_CORAL_WALL_FAN,Blocks.FIRE_CORAL_WALL_FAN,Blocks.HORN_CORAL_WALL_FAN};
        return fans[pct%fans.length].getDefaultState().with(Properties.HORIZONTAL_FACING,facing);
    }
    /** Destroços no fundo do mar ao redor do casco: barris, tábuas, um mastro caído, uma âncora, caveiras. */
    private void scatter(StructureWorldAccess w,BlockBox box,int sea){
        var hull=hulls.getFirst();
        for(var d:debris){
            int x=cx+d.dx(),z=cz+d.dz();if(x<box.getMinX()||x>box.getMaxX()||z<box.getMinZ()||z>box.getMaxZ())continue;
            int y=w.getTopY(Heightmap.Type.OCEAN_FLOOR_WG,x,z);var p=new BlockPos(x,y,z);
            if(!boundingBox.contains(p))continue;var here=w.getBlockState(p);
            if(!here.isOf(Blocks.WATER)&&!here.isAir()&&!here.isReplaceable())continue;
            var dir=Direction.fromHorizontal(d.dir());
            switch(d.type()){
                case 0->put(w,p,hull.plank.getBlock()==Blocks.DARK_OAK_PLANKS?Blocks.DARK_OAK_SLAB.getDefaultState():Blocks.SPRUCE_SLAB.getDefaultState());
                case 1->{put(w,p,Blocks.BARREL.getDefaultState().with(Properties.FACING,dir));if(d.size()>6&&box.contains(p.offset(dir.rotateYClockwise())))put(w,p.offset(dir.rotateYClockwise()),Blocks.BARREL.getDefaultState().with(Properties.FACING,Direction.UP));}
                case 2->put(w,p,Blocks.SKELETON_SKULL.getDefaultState().with(Properties.ROTATION,(d.size()*2)&15));
                case 3->put(w,p,Blocks.BONE_BLOCK.getDefaultState().with(Properties.AXIS,dir.getAxis()));
                case 4->{put(w,p,Blocks.CHIPPED_ANVIL.getDefaultState().with(Properties.HORIZONTAL_FACING,dir));for(int k=1;k<=Math.min(3,d.size()/2);k++)if(box.contains(p.up(k))&&w.getBlockState(p.up(k)).isOf(Blocks.WATER))put(w,p.up(k),Blocks.CHAIN.getDefaultState());}
                case 5->{for(int k=0;k<3;k++){var q=p.offset(dir,k);if(box.contains(q)&&w.getBlockState(q).isOf(Blocks.WATER))put(w,q,(k==1?Blocks.SPRUCE_TRAPDOOR:Blocks.SPRUCE_SLAB).getDefaultState());}}
                case 6->{if(sea-y>8)put(w,p,OceanLife.GIANT_CLAM.getDefaultState().with(GiantClamBlock.OPEN,d.size()%2==0));}
                case 9->{for(int k=0;k<d.size();k++){var q=p.offset(dir,k);if(!box.contains(q))break;int qy=w.getTopY(Heightmap.Type.OCEAN_FLOOR_WG,q.getX(),q.getZ());q=new BlockPos(q.getX(),qy,q.getZ());if(Math.abs(qy-y)>2)break;put(w,q,hull.log.getDefaultState().with(Properties.AXIS,dir.getAxis()));}}
                default->{}
            }
        }
    }
    /** Guardas dos naufrágios mais ricos: uma tripulação de afogados e, no navio de guerra fantasma, seu capitão com peixes-espada esqueléticos. */
    private void crew(StructureWorldAccess w,BlockBox box){
        if(kind==Kind.FISHING_BOAT||kind==Kind.CARAVEL)return;
        var world=w.toServerWorld();
        for(var hull:hulls){
            var s=hull.spec;if(s.kind()==Kind.FISHING_BOAT)continue;
            var part=hull.parts.getFirst();
            int crew=kind==Kind.BEACHED?0:switch(s.kind()){case GALLEON->3;case WARSHIP->3;case COG->kind==Kind.GRAVEYARD?1:0;default->kind==Kind.GRAVEYARD?1:0;};
            for(int i=0;i<crew;i++){
                var p=BlockPos.ofFloored(part.world(s.len()*(.3+.15*i)+.5,s.depth()+1.2,(i%2==0?1:-1)*1.5));if(!box.contains(p))continue;
                boolean captain=i==0&&(s.kind()==Kind.WARSHIP||s.kind()==Kind.GALLEON);
                var e=EntityType.DROWNED.create(world);if(e==null)continue;
                e.refreshPositionAndAngles(p.getX()+.5,p.getY(),p.getZ()+.5,s.yaw(),0);e.initialize(w,w.getLocalDifficulty(p),SpawnReason.STRUCTURE,null);
                e.setPersistent();
                if(captain){
                    e.setCustomName(Text.translatable(s.kind()==Kind.WARSHIP?"entity.aetheria.ghost_captain":"entity.aetheria.drowned_captain"));
                    e.equipStack(EquipmentSlot.HEAD,new ItemStack(s.kind()==Kind.WARSHIP?Items.CHAINMAIL_HELMET:Items.GOLDEN_HELMET));e.equipStack(EquipmentSlot.MAINHAND,new ItemStack(s.kind()==Kind.WARSHIP?Items.TRIDENT:Items.IRON_SWORD));
                    e.setEquipmentDropChance(EquipmentSlot.HEAD,0F);e.setEquipmentDropChance(EquipmentSlot.MAINHAND,s.kind()==Kind.WARSHIP?.25F:.1F);
                    var hp=e.getAttributeInstance(net.minecraft.entity.attribute.EntityAttributes.GENERIC_MAX_HEALTH);if(hp!=null){hp.setBaseValue(40);e.setHealth(40);}
                }else e.setCustomName(Text.translatable("entity.aetheria.drowned_sailor"));
                w.spawnEntityAndPassengers(e);
            }
            if(s.kind()==Kind.WARSHIP){
                var type=Registries.ENTITY_TYPE.getOrEmpty(Identifier.of("aetheria","skelewag"));
                for(int i=0;i<2&&type.isPresent();i++){
                    var p=BlockPos.ofFloored(part.world(s.len()*(.45+.2*i),s.depth()+4,(i==0?-4:4)));if(!box.contains(p))continue;
                    var e=type.get().create(world);if(!(e instanceof net.minecraft.entity.mob.MobEntity mob))continue;
                    mob.refreshPositionAndAngles(p.getX()+.5,p.getY(),p.getZ()+.5,0,0);mob.initialize(w,w.getLocalDifficulty(p),SpawnReason.STRUCTURE,null);mob.setPersistent();w.spawnEntityAndPassengers(mob);
                }
            }
        }
        if(kind==Kind.BEACHED){
            var p=new BlockPos(cx+3,0,cz+2);if(!box.contains(new BlockPos(p.getX(),box.getMinY(),p.getZ())))return;
            p=p.withY(w.getTopY(Heightmap.Type.WORLD_SURFACE_WG,p.getX(),p.getZ()));
            for(int i=0;i<2;i++){var e=OceanLife.TYPES.get(SeaCreatureEntity.Kind.CRAB).create(world);if(e==null)break;e.refreshPositionAndAngles(p.getX()+.5+i,p.getY(),p.getZ()+.5,i*90,0);e.setPersistent();w.spawnEntityAndPassengers(e);}
        }
    }
}

package com.aetheria.util;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

/**
 * A metade de {@link Tactics} voltada para o mundo: chão seguro, esquivas laterais, cobertura, reunir uma matilha, desentalar. Toda
 * consulta é limitada (uma coluna de poucos blocos, no máximo oito raios, uma caixa pequena de entidades) e quem chama as dosa.
 */
public final class MobSense {
    /** O chão em que um mob ficaria perto de (x,y,z): null sobre lava, fogo, o vazio ou uma queda mais funda que {@code maxDrop}. */
    public static BlockPos footing(World w,double x,double y,double z,int maxDrop){
        BlockPos top=BlockPos.ofFloored(x,y+1,z);
        if(!w.isChunkLoaded(top))return null;
        for(int i=0;i<=maxDrop+2;i++){
            BlockPos at=top.down(i),below=at.down();
            if(w.getFluidState(at).isIn(FluidTags.LAVA))return null;
            if(!w.getBlockState(at).getCollisionShape(w,at).isEmpty())continue;
            var floor=w.getBlockState(below);
            if(floor.getCollisionShape(w,below).isEmpty()&&!w.getFluidState(below).isIn(FluidTags.WATER))continue;
            if(w.getFluidState(below).isIn(FluidTags.LAVA)||floor.isIn(BlockTags.FIRE)||floor.isIn(BlockTags.CAMPFIRES)||floor.isOf(net.minecraft.block.Blocks.MAGMA_BLOCK)||floor.isOf(net.minecraft.block.Blocks.POWDER_SNOW))return null;
            return at;
        }
        return null;
    }
    /** {@link #footing(World,double,double,double,int)} para um corpo que não nada: passar com água rasa tudo bem, uma lagoa de dois blocos
     *  de fundura não é lugar aonde um animal terrestre escolhe ir. */
    public static BlockPos footing(World w,double x,double y,double z,int maxDrop,boolean dry){
        BlockPos at=footing(w,x,y,z,maxDrop);
        if(at==null||!dry)return at;
        BlockPos top=w.getFluidState(at).isIn(FluidTags.WATER)?at:at.down();
        return w.getFluidState(top).isIn(FluidTags.WATER)&&w.getFluidState(top.down()).isIn(FluidTags.WATER)?null:at;
    }
    /** Faz quem anda traçar caminho até (x,z) em chão seguro perto da própria altura; false quando o ponto é um penhasco, lava, água funda (para um
     *  mob que está em terra firme) ou não carregado. */
    public static boolean walkTo(MobEntity m,double x,double z,double speed){return walkTo(m,x,m.getY(),z,speed);}
    /** O mesmo, procurando o chão em torno da altura y: um rebanho lá embaixo no vale é alcançado pelo caminho, não pelo penhasco. */
    public static boolean walkTo(MobEntity m,double x,double y,double z,double speed){
        var at=footing(m.getWorld(),x,y,z,3,!m.isTouchingWater());
        return at!=null&&m.getNavigation().startMovingTo(at.getX()+.5,at.getY(),at.getZ()+.5,speed);
    }
    /** Um lugar seco para ficar logo ao lado de um bloco de água, para que um animal beba da margem em vez de entrar na água. */
    public static BlockPos bank(World w,BlockPos water){
        for(var d:net.minecraft.util.math.Direction.Type.HORIZONTAL){
            BlockPos side=water.offset(d);var at=footing(w,side.getX()+.5,water.getY()+1,side.getZ()+.5,1,true);
            if(at!=null&&!w.getFluidState(at).isIn(FluidTags.WATER)&&!w.getFluidState(at.down()).isIn(FluidTags.WATER))return at;
        }
        return null;
    }
    /** Ar livre (para quem voa) ou água (para quem nada) no ponto, para que um movimento 3D não mire dentro da rocha. */
    public static boolean open(World w,Vec3d at,boolean water){
        BlockPos p=BlockPos.ofFloored(at);
        if(!w.isChunkLoaded(p))return false;
        return water?w.getFluidState(p).isIn(FluidTags.WATER):w.getBlockState(p).getCollisionShape(w,p).isEmpty()&&!w.getFluidState(p).isIn(FluidTags.LAVA);
    }

    /** A spell's shot that lives only in the class code's own simulation (no entity): an id of its own, where it is, its velocity a tick. */
    public record Flying(int id,Vec3d pos,Vec3d velocity){}
    /** The simulated shots of players inside a box; the class code plugs itself in here at start-up. */
    public static java.util.function.BiFunction<World,net.minecraft.util.math.Box,java.util.List<Flying>> shots=(w,box)->java.util.List.of();
    /** Shots a mob has already made up its mind about (mob and shot packed into the key), with the tick the note may be dropped. */
    private static final java.util.Map<Long,Long> JUDGED=new java.util.HashMap<>();
    /** True the first time this mob looks at this shot: the roll for a shot is made once, not once a tick. */
    private static boolean unjudged(MobEntity m,long shot){
        long now=m.getWorld().getTime(),key=((long)m.getId()<<33)^shot;
        if(JUDGED.size()>384)JUDGED.values().removeIf(until->until<now);
        return JUDGED.putIfAbsent(key,now+80)==null;
    }
    /** The one roll a mob makes for a shot that is going to pass within {@code radius} of it. */
    private static boolean evades(MobEntity m,long id,Vec3d at,Vec3d v,Vec3d c,double radius,double base){
        double[] a=Tactics.closestApproach(at.x,at.y,at.z,v.x,v.y,v.z,c.x,c.y,c.z);
        if(!Tactics.incoming(a,radius)||!unjudged(m,id))return false;
        Vec3d to=at.subtract(m.getEyePos());
        boolean facing=to.lengthSquared()<1e-4||m.getRotationVec(1).dotProduct(to.normalize())>-.2&&m.getWorld().raycast(new RaycastContext(m.getEyePos(),at,RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,m)).getType()==HitResult.Type.MISS;
        boolean moved=m.getRandom().nextDouble()<Tactics.dodgeChance(base,v.length(),a[1],facing)&&hop(m,Tactics.sidestep(v.x,v.z,c.x-at.x,c.z-at.z));
        if(moved)QaCounters.bump("mob_dodged");
        return moved;
    }
    /**
     * Sidesteps a player's shot about to strike, or a bow drawn and held on it: true when it moved. Every kind of shot
     * is weighed by the same rule ({@link Tactics#dodgeChance}): a thrown rock, an arrow or trident, and the bolts of
     * spells that have no entity. {@code base} is the mob's readiness (its chance against a slow shot seen from afar).
     * Only shots from players (or from its own target) count, and only those inside a ten-block box.
     */
    public static boolean dodge(MobEntity m,LivingEntity target,double base){
        Vec3d c=m.getBoundingBox().getCenter();
        double radius=Math.max(.9,m.getWidth()*.7+.5);var box=m.getBoundingBox().expand(10);
        for(var shot:m.getWorld().getEntitiesByClass(ProjectileEntity.class,box,s->s.isAlive()&&(s.getOwner() instanceof PlayerEntity||s.getOwner()==target)))
            if(evades(m,shot.getId(),shot.getBoundingBox().getCenter(),shot.getVelocity(),c,radius,base))return true;
        for(var shot:shots.apply(m.getWorld(),box))
            if(evades(m,(1L<<32)|(shot.id()&0xFFFFFFFFL),shot.pos(),shot.velocity(),c,radius,base))return true;
        if(target instanceof PlayerEntity p&&p.isUsingItem()&&(p.getActiveItem().getItem() instanceof net.minecraft.item.RangedWeaponItem||p.getActiveItem().getItem() instanceof net.minecraft.item.TridentItem)){
            Vec3d look=p.getRotationVec(1),to=c.subtract(p.getEyePos());
            if(to.lengthSquared()>4&&Tactics.aimedAt(look.dotProduct(to.normalize()),p.getItemUseTime()))return hop(m,Tactics.sidestep(look.x,look.z,to.x,to.z));
        }
        return false;
    }
    private static boolean hop(MobEntity m,double[] side){
        boolean flyer=m.hasNoGravity();
        if(!flyer&&!m.isOnGround())return false;
        if(!flyer&&footing(m.getWorld(),m.getX()+side[0]*2,m.getY(),m.getZ()+side[1]*2,2)==null){side[0]=-side[0];side[1]=-side[1];
            if(footing(m.getWorld(),m.getX()+side[0]*2,m.getY(),m.getZ()+side[1]*2,2)==null)return false;}
        m.setVelocity(m.getVelocity().add(side[0]*.55,flyer?.05:.28,side[1]*.55));m.velocityModified=true;
        m.getNavigation().stop();
        return true;
    }

    /** Um ponto dentro de r que a ameaça não consegue ver, em chão seguro, procurado primeiro longe dela: um lugar para quebrar a linha. */
    public static Vec3d cover(MobEntity m,Entity threat,int r){
        World w=m.getWorld();Vec3d eye=threat.getEyePos();
        double base=Math.atan2(m.getZ()-threat.getZ(),m.getX()-threat.getX());
        for(int i=0;i<8;i++){
            double a=base+(i%2==0?1:-1)*((i+1)/2)*Math.PI/5;
            var at=footing(w,m.getX()+Math.cos(a)*r,m.getY(),m.getZ()+Math.sin(a)*r,3);if(at==null)continue;
            Vec3d spot=Vec3d.ofBottomCenter(at).add(0,Math.min(1.5,m.getHeight()*.7),0);
            if(w.raycast(new RaycastContext(eye,spot,RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,threat)).getType()!=HitResult.Type.MISS)return Vec3d.ofBottomCenter(at);
        }
        return null;
    }

    /** Chama companheiros de matilha ociosos dentro de r para o mesmo alvo; devolve quantos atenderam. */
    public static <T extends MobEntity> int rally(MobEntity m,Class<T> type,LivingEntity target,double r,java.util.function.Predicate<T> who){
        int n=0;
        for(var e:m.getWorld().getEntitiesByClass(type,m.getBoundingBox().expand(r),e->e!=m&&e.isAlive()&&e.getTarget()==null&&!e.isAiDisabled()&&who.test(e))){e.setTarget(target);n++;}
        return n;
    }

    /**
     * Um mob que não saiu do lugar durante uma perseguição: salta um vão ou uma borda baixa em direção a um alvo até o qual não acha caminho,
     * pula o que o bloqueia, ou dá um passo para o lado para que o próximo caminho comece de outro lugar.
     */
    public static void unstick(PathAwareEntity m,Entity toward){unstick(m,toward,m.getRandom().nextBoolean()?1:-1);}

    // ---------------------------------------------------------------- o que está no caminho, e como contorná-lo
    /** O que está um passo à frente: um bloco para pular, uma cerca ou muro alto demais para pular, uma porta fechada, rocha sólida, um buraco de dois
     *  blocos ou mais, ou uma parede conjurada por uma habilidade. */
    public enum Obstacle { NONE, STEP, TALL, DOOR, WALL, HOLE, CONJURED }
    public static Obstacle ahead(MobEntity m,double dx,double dz){
        World w=m.getWorld();double l=Math.hypot(dx,dz);if(l<1e-6)return Obstacle.NONE;dx/=l;dz/=l;
        double reach=m.getWidth()/2+.7,x=m.getX()+dx*reach,z=m.getZ()+dz*reach;
        BlockPos feet=BlockPos.ofFloored(x,m.getY()+.2,z);
        if(!w.isChunkLoaded(feet))return Obstacle.WALL;
        int tall=Math.max(2,(int)Math.ceil(m.getHeight()));
        if(com.aetheria.worldcontent.ElementalTerrainService.active()>0)for(int i=0;i<tall;i++)if(com.aetheria.worldcontent.ElementalTerrainService.isTemp(w,feet.up(i)))return Obstacle.CONJURED;
        var low=w.getBlockState(feet);
        if(low.getBlock() instanceof net.minecraft.block.DoorBlock&&!low.get(net.minecraft.block.DoorBlock.OPEN))return Obstacle.DOOR;
        if(low.getBlock() instanceof net.minecraft.block.FenceGateBlock&&!low.get(net.minecraft.block.FenceGateBlock.OPEN))return Obstacle.TALL;
        var shape=low.getCollisionShape(w,feet);
        if(shape.isEmpty()){
            for(int i=1;i<tall;i++)if(!w.getBlockState(feet.up(i)).getCollisionShape(w,feet.up(i)).isEmpty())return Obstacle.WALL;
            return footing(w,x,m.getY(),z,0)==null?Obstacle.HOLE:Obstacle.NONE;
        }
        if(shape.getMax(net.minecraft.util.math.Direction.Axis.Y)>1.01)return Obstacle.TALL;
        for(int i=1;i<=tall;i++)if(!w.getBlockState(feet.up(i)).getCollisionShape(w,feet.up(i)).isEmpty())return Obstacle.WALL;
        return Obstacle.STEP;
    }
    /** Espaço sobre a cabeça para subir essa altura: um pulo sob um teto baixo só bate a cabeça. */
    public static boolean headroom(MobEntity m,double rise){return m.getWorld().isSpaceEmpty(m,m.getBoundingBox().stretch(0,rise,0));}
    /** O corpo cabe ao longo de toda uma caminhada reta até (tx,tz); erguido em um degrau, para que uma laje ou escada não seja parede. */
    private static boolean clearWay(MobEntity m,double tx,double tz){
        World w=m.getWorld();var box=m.getBoundingBox().contract(.04,0,.04);double dx=tx-m.getX(),dz=tz-m.getZ();
        int n=Math.max(2,(int)Math.ceil(Math.hypot(dx,dz)/.7));
        for(int i=1;i<=n;i++){double k=i/(double)n;if(!w.isSpaceEmpty(m,box.offset(dx*k,.6,dz*k)))return false;}
        return true;
    }
    /** Contorna o que bloqueia a linha reta até (gx,gz): o primeiro entre ±45°, ±90°, ±135° que tenha chão seguro e
     *  caminho livre até ele, a três blocos e meio e depois mais perto. False quando está encurralado. */
    public static boolean detour(PathAwareEntity m,double gx,double gz,int side,double speed){
        double base=Math.atan2(gz-m.getZ(),gx-m.getX());boolean dry=!m.isTouchingWater();
        for(double reach:new double[]{3.5,2.2})for(double turn:Tactics.detours(side)){
            double a=base+turn;var at=footing(m.getWorld(),m.getX()+Math.cos(a)*reach,m.getY(),m.getZ()+Math.sin(a)*reach,2,dry);
            if(at==null||!clearWay(m,at.getX()+.5,at.getZ()+.5))continue;
            if(m.getNavigation().startMovingTo(at.getX()+.5,at.getY(),at.getZ()+.5,speed))return true;
        }
        return false;
    }
    public enum Unstuck { LEAPT, JUMPED, DETOURED, CONJURED, BOXED }
    /**
     * Um mob que não saiu do lugar por um segundo: salta o vão até um alvo que seu caminho não alcança, pula o bloco da frente
     * quando há espaço sobre a cabeça e, caso contrário, contorna, vendo primeiro o que está no caminho (ele não pula contra
     * uma cerca ou uma porta fechada). CONJURED avisa quem chamou que a parede de uma habilidade é o obstáculo; BOXED, que não há contorno.
     */
    public static Unstuck unstick(PathAwareEntity m,Entity toward,int side){
        if(toward!=null&&m.isOnGround()&&leapGap(m,toward))return Unstuck.LEAPT;
        Vec3d d=toward==null?Vec3d.fromPolar(0,m.getYaw()):toward.getPos().subtract(m.getPos());
        var o=ahead(m,d.x,d.z);
        if(o==Obstacle.CONJURED)return Unstuck.CONJURED;
        if(o==Obstacle.STEP&&m.isOnGround()&&headroom(m,1.25)){
            double l=Math.max(1e-6,Math.hypot(d.x,d.z));m.getJumpControl().setActive();m.addVelocity(d.x/l*.12,0,d.z/l*.12);return Unstuck.JUMPED;
        }
        double gx=toward==null?m.getX()+d.x*4:toward.getX(),gz=toward==null?m.getZ()+d.z*4:toward.getZ();
        return detour(m,gx,gz,side,1.15)?Unstuck.DETOURED:Unstuck.BOXED;
    }
    /** O bloco conjurado entre um mob e seu objetivo dentro de {@code reach} blocos, ou null. */
    public static BlockPos conjuredBetween(MobEntity m,Vec3d goal,double reach){
        if(com.aetheria.worldcontent.ElementalTerrainService.active()==0)return null;
        World w=m.getWorld();Vec3d d=goal.subtract(m.getPos()).multiply(1,0,1);double l=d.length();if(l<1e-3)return null;d=d.multiply(1/l);
        Vec3d from=m.getPos().add(0,.5,0);int n=(int)Math.ceil(Math.min(reach,l)/.5);
        for(int i=1;i<=n;i++){
            BlockPos at=BlockPos.ofFloored(from.add(d.multiply(i*.5)));
            if(com.aetheria.worldcontent.ElementalTerrainService.isTemp(w,at))return at;
            if(com.aetheria.worldcontent.ElementalTerrainService.isTemp(w,at.up()))return at.up();
        }
        return null;
    }
    /** Quantos blocos conjurados há na coluna que passa por {@code pos}. */
    public static int conjuredHeight(World w,BlockPos pos){
        int h=1;
        for(BlockPos p=pos.up();h<8&&com.aetheria.worldcontent.ElementalTerrainService.isTemp(w,p);p=p.up())h++;
        for(BlockPos p=pos.down();h<8&&com.aetheria.worldcontent.ElementalTerrainService.isTemp(w,p);p=p.down())h++;
        return h;
    }
    /** Sai de um círculo de perigo pelo caminho seguro mais curto (direto para fora, depois girado para um dos lados), nunca para dentro da
     *  próxima poça; false quando não há rota livre, e então ele simplesmente luta onde está. */
    public static boolean leave(PathAwareEntity m,HazardZones.Zone zone,Entity awayFrom,double speed){
        World w=m.getWorld();double px=awayFrom==null?m.getX():awayFrom.getX(),pz=awayFrom==null?m.getZ():awayFrom.getZ();
        double margin=m.getWidth()/2+1,r=zone.radius()+margin;boolean dry=!m.isTouchingWater();
        double[] out=Tactics.exitPoint(m.getX(),m.getZ(),zone.x(),zone.z(),zone.radius(),margin,px,pz);
        double base=Math.atan2(out[1]-zone.z(),out[0]-zone.x());
        for(double turn:new double[]{0,.7,-.7,1.4,-1.4}){
            var at=footing(w,zone.x()+Math.cos(base+turn)*r,m.getY(),zone.z()+Math.sin(base+turn)*r,2,dry);
            if(at==null||HazardZones.at(w,at.getX()+.5,at.getY(),at.getZ()+.5,0)!=null)continue;
            if(m.getNavigation().startMovingTo(at.getX()+.5,at.getY(),at.getZ()+.5,speed))return true;
        }
        return false;
    }
    /** Um lugar livre e seguro para ficar dentro de r de alguém, para trazer de volta um companheiro ilhado; null se não houver. */
    public static Vec3d beside(LivingEntity owner,MobEntity m,int r){
        World w=owner.getWorld();var rand=m.getRandom();
        for(int i=0;i<12;i++){
            double a=rand.nextDouble()*Math.PI*2,d=1.5+rand.nextDouble()*Math.max(.5,r-1.5);
            var at=footing(w,owner.getX()+Math.cos(a)*d,owner.getY(),owner.getZ()+Math.sin(a)*d,2,true);if(at==null)continue;
            Vec3d to=Vec3d.ofBottomCenter(at);
            if(w.isSpaceEmpty(m,m.getBoundingBox().offset(to.subtract(m.getPos()))))return to;
        }
        return null;
    }

    // ---------------------------------------------------------------- asas e nadadeiras: desviando das coisas
    /** O corpo cabe no ponto: folhas param uma asa tão bem quanto pedra. */
    public static boolean flightRoom(MobEntity m,Vec3d at){return m.getWorld().isSpaceEmpty(m,m.getBoundingBox().offset(at.subtract(m.getPos())).expand(.12));}
    /** Um ponto de passagem que leva quem voa além de folhagem, de uma encosta ou de um teto baixo a caminho de {@code goal} (por cima quando
     *  há céu, senão pelo lado mais livre), ou null quando o caminho está aberto. Sete pequenas checagens de caixa, feitas algumas vezes por segundo. */
    public static Vec3d flightSteer(MobEntity m,Vec3d goal,int side){
        Vec3d pos=m.getPos(),d=goal.subtract(pos);double l=d.length();if(l<1.5)return null;
        Vec3d dir=d.multiply(1/l);double look=Math.min(l,Math.max(2.5,m.getWidth()*2));
        if(flightRoom(m,pos.add(dir.multiply(look)))&&flightRoom(m,pos.add(dir.multiply(look*.5))))return null;
        Vec3d flat=new Vec3d(dir.x,0,dir.z);flat=flat.lengthSquared()<1e-6?Vec3d.fromPolar(0,m.getYaw()):flat.normalize();
        boolean left=!flightRoom(m,pos.add(flat.rotateY(1.05F).multiply(look))),right=!flightRoom(m,pos.add(flat.rotateY(-1.05F).multiply(look)));
        boolean up=!flightRoom(m,pos.add(0,2.5,0))||!flightRoom(m,pos.add(flat.multiply(look*.6)).add(0,2.5,0)),down=!flightRoom(m,pos.add(0,-2,0));
        double[] s=Tactics.steer(true,left,right,up,down,side);
        return pos.add(flat.rotateY((float)s[0]).multiply(s[1]!=0?look*.6:look)).add(0,s[1],0);
    }
    /** Fluido livre do tipo dado para o corpo no ponto (água para nadadores, lava para as coisas que vivem nela). */
    public static boolean fluidRoom(MobEntity m,Vec3d at,net.minecraft.registry.tag.TagKey<net.minecraft.fluid.Fluid> fluid){
        World w=m.getWorld();BlockPos p=BlockPos.ofFloored(at);
        return w.isChunkLoaded(p)&&w.getFluidState(p).isIn(fluid)&&w.isSpaceEmpty(m,m.getBoundingBox().offset(at.subtract(m.getPos())));
    }
    /**
     * Mantém um nadador longe de praias, naufrágios, pilares e paredes: cinco sondagens curtas (à frente, para cada lado, acima, abaixo) e
     * a correção a fazer, {graus a somar ao rumo, blocos a subir}; null quando a água à frente está aberta.
     * {@code heading} é um yaw em graus, como {@link Vec3d#fromPolar} o lê.
     */
    public static double[] swimSteer(MobEntity m,float heading,double look,int side,net.minecraft.registry.tag.TagKey<net.minecraft.fluid.Fluid> fluid){
        Vec3d pos=m.getBoundingBox().getCenter().add(0,-m.getHeight()/2,0),f=Vec3d.fromPolar(0,heading);
        if(fluidRoom(m,pos.add(f.multiply(look)),fluid)&&fluidRoom(m,pos.add(f.multiply(look*.5)),fluid))return null;
        boolean left=!fluidRoom(m,pos.add(Vec3d.fromPolar(0,heading-60).multiply(look)),fluid),right=!fluidRoom(m,pos.add(Vec3d.fromPolar(0,heading+60).multiply(look)),fluid);
        boolean up=!fluidRoom(m,pos.add(f.multiply(look*.5)).add(0,2,0),fluid),down=!fluidRoom(m,pos.add(f.multiply(look*.5)).add(0,-2,0),fluid);
        // Um nadador contorna antes de passar por cima: as respostas laterais são consultadas primeiro, fingindo que o céu está fechado.
        double[] s=Tactics.steer(true,left,right,left&&right?up:true,down,side);
        return new double[]{-Math.toDegrees(s[0]),s[1]};
    }
    /** Salta até um alvo a poucos blocos quando o caminho não chega lá (uma ravina, um fosso, um degrau alto demais). */
    public static boolean leapGap(MobEntity m,Entity target){
        Vec3d d=target.getPos().subtract(m.getPos());double h=d.horizontalLength();
        if(h<2||h>7||d.y>1.6||d.y<-5)return false;
        var path=m.getNavigation().getCurrentPath();
        if(path!=null&&path.reachesTarget())return false;
        if(footing(m.getWorld(),target.getX(),target.getY(),target.getZ(),2)==null)return false;
        Vec3d dir=d.multiply(1,0,1).normalize();double v=Math.min(.9,h*.15);
        m.setVelocity(dir.x*v,.42+Math.max(0,d.y)*.12,dir.z*v);m.velocityModified=true;
        return true;
    }
    private MobSense(){}
}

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
 * The world-facing half of {@link Tactics}: safe footing, sidesteps, cover, rallying a pack, getting unstuck. Every
 * query is bounded (a column of a few blocks, at most eight rays, one small entity box) and the callers throttle them.
 */
public final class MobSense {
    /** The floor a mob would stand on near (x,y,z): null over lava, fire, the void or a drop deeper than {@code maxDrop}. */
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
    /** {@link #footing(World,double,double,double,int)} for a body that does not swim: wading is fine, a pond two blocks
     *  deep is not somewhere a land animal chooses to go. */
    public static BlockPos footing(World w,double x,double y,double z,int maxDrop,boolean dry){
        BlockPos at=footing(w,x,y,z,maxDrop);
        if(at==null||!dry)return at;
        BlockPos top=w.getFluidState(at).isIn(FluidTags.WATER)?at:at.down();
        return w.getFluidState(top).isIn(FluidTags.WATER)&&w.getFluidState(top.down()).isIn(FluidTags.WATER)?null:at;
    }
    /** Paths a walker to (x,z) on safe ground near its own height; false when the spot is a cliff, lava, deep water (for a
     *  mob that is on dry land) or unloaded. */
    public static boolean walkTo(MobEntity m,double x,double z,double speed){return walkTo(m,x,m.getY(),z,speed);}
    /** The same, looking for the floor around height y: a herd down in the valley is reached by the path, not by the cliff. */
    public static boolean walkTo(MobEntity m,double x,double y,double z,double speed){
        var at=footing(m.getWorld(),x,y,z,3,!m.isTouchingWater());
        return at!=null&&m.getNavigation().startMovingTo(at.getX()+.5,at.getY(),at.getZ()+.5,speed);
    }
    /** A dry place to stand right beside a water block, so an animal drinks from the bank instead of wading in. */
    public static BlockPos bank(World w,BlockPos water){
        for(var d:net.minecraft.util.math.Direction.Type.HORIZONTAL){
            BlockPos side=water.offset(d);var at=footing(w,side.getX()+.5,water.getY()+1,side.getZ()+.5,1,true);
            if(at!=null&&!w.getFluidState(at).isIn(FluidTags.WATER)&&!w.getFluidState(at.down()).isIn(FluidTags.WATER))return at;
        }
        return null;
    }
    /** Open air (for a flyer) or water (for a swimmer) at the point, so a 3D move does not aim into rock. */
    public static boolean open(World w,Vec3d at,boolean water){
        BlockPos p=BlockPos.ofFloored(at);
        if(!w.isChunkLoaded(p))return false;
        return water?w.getFluidState(p).isIn(FluidTags.WATER):w.getBlockState(p).getCollisionShape(w,p).isEmpty()&&!w.getFluidState(p).isIn(FluidTags.LAVA);
    }

    /**
     * Sidesteps a shot about to strike, or a bow drawn and held on it: true when it moved. Only shots from players (or
     * from its own target) count, and only those inside a ten-block box.
     */
    public static boolean dodge(MobEntity m,LivingEntity target){
        Vec3d c=m.getBoundingBox().getCenter();
        double radius=Math.max(.9,m.getWidth()*.7+.5);
        for(var shot:m.getWorld().getEntitiesByClass(ProjectileEntity.class,m.getBoundingBox().expand(10),s->s.isAlive()&&(s.getOwner() instanceof PlayerEntity||s.getOwner()==target))){
            Vec3d v=shot.getVelocity();
            double[] a=Tactics.closestApproach(shot.getX(),shot.getY(),shot.getZ(),v.x,v.y,v.z,c.x,c.y,c.z);
            if(Tactics.incoming(a,radius))return hop(m,Tactics.sidestep(v.x,v.z,c.x-shot.getX(),c.z-shot.getZ()));
        }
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

    /** A spot within r the threat cannot see, on safe ground, searched away from it first: somewhere to break the line. */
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

    /** Calls idle pack mates within r onto the same target; the number answered. */
    public static <T extends MobEntity> int rally(MobEntity m,Class<T> type,LivingEntity target,double r,java.util.function.Predicate<T> who){
        int n=0;
        for(var e:m.getWorld().getEntitiesByClass(type,m.getBoundingBox().expand(r),e->e!=m&&e.isAlive()&&e.getTarget()==null&&!e.isAiDisabled()&&who.test(e))){e.setTarget(target);n++;}
        return n;
    }

    /**
     * A mob that has gone nowhere while chasing: leaps a gap or low ledge toward a target it cannot path to, hops over
     * whatever blocks it, or steps aside so the next path starts from somewhere else.
     */
    public static void unstick(PathAwareEntity m,Entity toward){unstick(m,toward,m.getRandom().nextBoolean()?1:-1);}

    // ---------------------------------------------------------------- what is in the way, and the way round it
    /** What stands one step ahead: a block to hop, a fence or wall too tall to hop, a shut door, solid rock, a pit of two
     *  blocks or more, or a wall an ability conjured. */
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
    /** Room over its head to rise that far: a jump under a low ceiling only bumps the head. */
    public static boolean headroom(MobEntity m,double rise){return m.getWorld().isSpaceEmpty(m,m.getBoundingBox().stretch(0,rise,0));}
    /** The body fits all the way along a straight walk to (tx,tz); lifted by a step, so a slab or a stair is not a wall. */
    private static boolean clearWay(MobEntity m,double tx,double tz){
        World w=m.getWorld();var box=m.getBoundingBox().contract(.04,0,.04);double dx=tx-m.getX(),dz=tz-m.getZ();
        int n=Math.max(2,(int)Math.ceil(Math.hypot(dx,dz)/.7));
        for(int i=1;i<=n;i++){double k=i/(double)n;if(!w.isSpaceEmpty(m,box.offset(dx*k,.6,dz*k)))return false;}
        return true;
    }
    /** Walks round whatever blocks the straight line to (gx,gz): the first of ±45°, ±90°, ±135° that has safe footing and a
     *  clear walk to it, three and a half blocks out and then closer in. False when it is boxed in. */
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
     * A mob that has gone nowhere for a second: leaps the gap to a target its path cannot reach, hops the block in front
     * when there is room over its head, and otherwise walks round, reading what is in the way first (it does not jump at
     * a fence or a shut door). CONJURED tells the caller an ability's wall is the obstacle; BOXED that no way round exists.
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
    /** The conjured block standing between a mob and its goal within {@code reach} blocks, or null. */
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
    /** How many conjured blocks stand in the column through {@code pos}. */
    public static int conjuredHeight(World w,BlockPos pos){
        int h=1;
        for(BlockPos p=pos.up();h<8&&com.aetheria.worldcontent.ElementalTerrainService.isTemp(w,p);p=p.up())h++;
        for(BlockPos p=pos.down();h<8&&com.aetheria.worldcontent.ElementalTerrainService.isTemp(w,p);p=p.down())h++;
        return h;
    }
    /** Walks out of a hazard circle by the shortest safe way (straight out, then swung to either side), never into the
     *  next pool; false when there is no free route, and then it simply fights where it stands. */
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
    /** A free, safe place to stand within r of someone, for bringing a stranded companion back; null if there is none. */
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

    // ---------------------------------------------------------------- wings and fins: steering past things
    /** The body fits at the point: leaves stop a wing as surely as stone. */
    public static boolean flightRoom(MobEntity m,Vec3d at){return m.getWorld().isSpaceEmpty(m,m.getBoundingBox().offset(at.subtract(m.getPos())).expand(.12));}
    /** A waypoint that takes a flyer past foliage, a cliff face or a low ceiling on its way to {@code goal} (over it when
     *  there is sky, else round the freer side), or null when the way is open. Seven small box checks, asked a few times a second. */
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
    /** Free fluid of the given kind for the body at the point (water for swimmers, lava for the things that live in it). */
    public static boolean fluidRoom(MobEntity m,Vec3d at,net.minecraft.registry.tag.TagKey<net.minecraft.fluid.Fluid> fluid){
        World w=m.getWorld();BlockPos p=BlockPos.ofFloored(at);
        return w.isChunkLoaded(p)&&w.getFluidState(p).isIn(fluid)&&w.isSpaceEmpty(m,m.getBoundingBox().offset(at.subtract(m.getPos())));
    }
    /**
     * Keeps a swimmer off beaches, wrecks, pillars and walls: five short probes (ahead, to each side, above, below) and
     * the correction to make, {degrees to add to its heading, blocks to rise}; null when the water ahead is open.
     * {@code heading} is a yaw in degrees, as {@link Vec3d#fromPolar} reads it.
     */
    public static double[] swimSteer(MobEntity m,float heading,double look,int side,net.minecraft.registry.tag.TagKey<net.minecraft.fluid.Fluid> fluid){
        Vec3d pos=m.getBoundingBox().getCenter().add(0,-m.getHeight()/2,0),f=Vec3d.fromPolar(0,heading);
        if(fluidRoom(m,pos.add(f.multiply(look)),fluid)&&fluidRoom(m,pos.add(f.multiply(look*.5)),fluid))return null;
        boolean left=!fluidRoom(m,pos.add(Vec3d.fromPolar(0,heading-60).multiply(look)),fluid),right=!fluidRoom(m,pos.add(Vec3d.fromPolar(0,heading+60).multiply(look)),fluid);
        boolean up=!fluidRoom(m,pos.add(f.multiply(look*.5)).add(0,2,0),fluid),down=!fluidRoom(m,pos.add(f.multiply(look*.5)).add(0,-2,0),fluid);
        // A swimmer goes round before it goes over: the sideways answers are asked first by pretending the sky is shut.
        double[] s=Tactics.steer(true,left,right,left&&right?up:true,down,side);
        return new double[]{-Math.toDegrees(s[0]),s[1]};
    }
    /** Jumps across to a target a few blocks off when the path cannot get there (a ravine, a moat, a step too high). */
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

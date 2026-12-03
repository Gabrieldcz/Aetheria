package com.aetheria.entity;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtHelper;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;
import com.aetheria.util.AimMath;

/**
 * O torrão de terra que um Geomante arremessa: um projétil real que carrega o estado de bloco de onde foi arrancado (sincronizado, para
 * que todo cliente desenhe aquele mesmo bloco girando pelo ar), cai com a gravidade e se quebra no que atinge.
 *
 * <p>It has three lives. <b>Held</b>: it comes up out of the hole it left (slow, quick, slow, in
 * {@link AimMath#ROCK_LIFT} ticks), swings over to a point beside its owner's hand and follows it for the rest of the
 * cast. <b>Thrown</b>: it leaves the hand on an arc worked out to pass through the very point the player is aiming
 * at ({@link #throwAt}); the pull on it is light until it has had the time to reach that mark and heavy afterwards, so
 * a miss comes down instead of sailing on. <b>Lobbed</b> ({@link #release}): a piece of a shattered wall or a split
 * fragment, thrown with a plain velocity and an even pull.</p>
 *
 * <p>What it strikes is found by sweeping its whole body along the step: a foe is struck when the rock's box would
 * touch the foe's box, not when a thin line from its base happens to cross it. Blocks are tested along the line of
 * its middle, so it does not snag on a corner it only grazes. What an impact does (damage, the Trincado state, the
 * wall barrage) belongs to the class code, which registers itself in {@link #impact}; the entity only reports what it
 * struck. It never touches a block of the world.</p>
 */
public final class EarthBoulderEntity extends ProjectileEntity {
    private static final TrackedData<BlockState> STATE=DataTracker.registerData(EarthBoulderEntity.class,TrackedDataHandlerRegistry.BLOCK_STATE);
    private static final TrackedData<Float> SIZE=DataTracker.registerData(EarthBoulderEntity.class,TrackedDataHandlerRegistry.FLOAT);
    private static final TrackedData<Boolean> HELD=DataTracker.registerData(EarthBoulderEntity.class,TrackedDataHandlerRegistry.BOOLEAN);
    /** Ticks of light pull before the heavy one sets in; negative for a lobbed piece, which has one even pull throughout. */
    private static final TrackedData<Integer> MARK=DataTracker.registerData(EarthBoulderEntity.class,TrackedDataHandlerRegistry.INTEGER);
    /** The even pull on a lobbed piece, and how much wider than its own body the rock reaches for a foe. */
    public static final double LOB_GRAVITY=.045,GRACE=.1;
    /** O que o código da classe faz com um acerto; definido uma vez na inicialização (null nos testes e antes de o mod ser inicializado). */
    public interface Impact {
        void entity(ServerPlayerEntity owner,EarthBoulderEntity rock,LivingEntity target);
        void block(ServerPlayerEntity owner,EarthBoulderEntity rock,BlockHitResult hit);
        boolean strikes(ServerPlayerEntity owner,LivingEntity target);
    }
    public static Impact impact;
    private String ability="";private float power=1,full=1;private boolean shard,grows;private int held,flown,lifted;private boolean spent;
    /** Where the lift starts (inside the hole); null for a rock that takes shape at the hand itself. */
    private Vec3d origin;
    public EarthBoulderEntity(EntityType<? extends EarthBoulderEntity> type,World world){super(type,world);}
    @Override protected void initDataTracker(DataTracker.Builder builder){builder.add(STATE,Blocks.STONE.getDefaultState());builder.add(SIZE,1F);builder.add(HELD,false);builder.add(MARK,-1);}
    public BlockState blockState(){return dataTracker.get(STATE);}
    public float size(){return dataTracker.get(SIZE);}
    public boolean isHeld(){return dataTracker.get(HELD);}
    public String ability(){return ability;}
    public float power(){return power;}
    public boolean shard(){return shard;}
    /** Servidor: do que é feito, o tamanho com que é desenhado (1 = o equivalente a um bloco inteiro a 80%), de quem é a habilidade e com que força acerta. */
    public void configure(BlockState state,float size,String ability,float power,boolean shard){
        full=Math.clamp(size,.2F,1.6F);dataTracker.set(STATE,state);dataTracker.set(SIZE,full);this.ability=ability;this.power=power;this.shard=shard;calculateDimensions();
    }
    /**
     * Server: comes up from {@code origin} to the owner's hand and stays beside it for {@code ticks}, then waits to be
     * thrown. With no origin it takes shape at the hand itself, growing from a pebble ({@code grows}).
     */
    public void hold(int ticks,Vec3d origin,boolean grows){
        held=Math.max(1,ticks);this.origin=origin;this.grows=grows;lifted=0;dataTracker.set(HELD,true);setNoGravity(true);setVelocity(Vec3d.ZERO);
        if(grows){dataTracker.set(SIZE,full*.25F);calculateDimensions();}
    }
    private void let(Vec3d velocity,int mark){
        held=0;flown=0;dataTracker.set(HELD,false);dataTracker.set(MARK,mark);
        if(size()!=full){dataTracker.set(SIZE,full);calculateDimensions();}
        setVelocity(velocity);velocityModified=true;velocityDirty=true;
    }
    /** Server: lobbed with this velocity under an even pull (pieces of a wall, split fragments). */
    public void release(Vec3d velocity){let(velocity,-1);}
    /**
     * Server: thrown so that its middle passes through {@code point} after {@code ticks} ticks of flight, however far
     * that is and wherever the hand is beside the line of sight.
     */
    public void throwAt(Vec3d point,int ticks){
        Vec3d d=point.subtract(centre());int n=Math.max(1,ticks);
        double[] v=AimMath.launch(d.x,d.y,d.z,n,AimMath.ROCK_GRAVITY,AimMath.ROCK_DRAG);
        let(new Vec3d(v[0],v[1],v[2]),n);
    }
    public Vec3d centre(){return getPos().add(0,getHeight()*.5,0);}
    /** Ticks it has been coming up and held; counted on both sides, so the client draws the same lift the server makes. */
    public int lifted(){return lifted;}
    /** Whether it came out of the ground (true) or took shape at the hand (false). */
    public boolean fromGround(){return origin!=null;}
    @Override public EntityDimensions getDimensions(EntityPose pose){return super.getDimensions(pose).scaled(size());}
    @Override public void onTrackedDataSet(TrackedData<?> data){super.onTrackedDataSet(data);if(SIZE.equals(data))calculateDimensions();}
    /**
     * Beside the hand that throws: ahead of the eyes, to the right and well below them, so that in first person the rock
     * sits in the lower right of the view like anything else that is held and never covers the crosshair.
     */
    public static Vec3d handPoint(Entity owner){return handPoint(owner,1);}
    public static Vec3d handPoint(Entity owner,float tickDelta){
        Vec3d look=owner.getRotationVec(tickDelta),flat=new Vec3d(look.x,0,look.z);flat=flat.lengthSquared()<1e-6?Vec3d.fromPolar(0,owner.getYaw(tickDelta)):flat.normalize();
        Vec3d right=new Vec3d(-flat.z,0,flat.x);
        return owner.getCameraPosVec(tickDelta).add(look.multiply(1.2)).add(right.multiply(.7)).add(0,-.78,0);
    }
    /**
     * Where the held rock is {@code tickDelta} into the current tick: straight up out of the hole first, then over to
     * the hand, and from then on beside the hand wherever the owner turns. The renderer asks this every frame, so the
     * rock keeps to the hand of a player who is turning without waiting for the server's next position.
     */
    public Vec3d heldPos(Entity owner,float tickDelta){
        Vec3d hand=handPoint(owner,tickDelta);
        if(origin==null)return hand;
        double t=Math.clamp((lifted+tickDelta)/AimMath.ROCK_LIFT,0,1);
        if(t>=1)return hand;
        double up=AimMath.ease(Math.min(1,t*1.45)),over=AimMath.ease(t)*AimMath.ease(t);
        return new Vec3d(origin.x+(hand.x-origin.x)*over,origin.y+(hand.y-origin.y)*up,origin.z+(hand.z-origin.z)*over);
    }
    @Override protected boolean canHit(Entity entity){
        if(!super.canHit(entity)||entity instanceof EarthBoulderEntity)return false;
        if(entity instanceof LivingEntity living&&getOwner() instanceof ServerPlayerEntity owner&&impact!=null)return impact.strikes(owner,living);
        return entity instanceof LivingEntity;
    }
    @Override public void tick(){
        super.tick();
        World w=getWorld();
        if(isHeld()){
            if(w.isClient()){
                // The client keeps its own start of the lift and its own count: the renderer draws the lift from them.
                if(origin==null&&lifted==0)origin=getPos();
                lifted++;return;
            }
            // An owner who left takes it down with them.
            Entity owner=getOwner();
            if(owner==null||!owner.isAlive()||owner.getWorld()!=w||--held<-40){shatter(null);return;}
            if(grows&&lifted<AimMath.ROCK_LIFT){dataTracker.set(SIZE,full*(float)(.25+.75*AimMath.ease((lifted+1.0)/AimMath.ROCK_LIFT)));calculateDimensions();}
            Vec3d at=heldPos(owner,1);lifted++;
            setPosition(at.x,at.y,at.z);setVelocity(Vec3d.ZERO);
            return;
        }
        Vec3d v=getVelocity();
        if(w.isClient()){
            // O rastro: farelos do próprio bloco de que é feito.
            if(v.lengthSquared()>.01&&(age&1)==0)w.addParticle(new BlockStateParticleEffect(ParticleTypes.BLOCK,blockState()),getX(),getY()+getHeight()*.5,getZ(),-v.x*.1,-v.y*.1,-v.z*.1);
        }else{
            if(strike(v))return;
            if(flown>100||getY()<w.getBottomY()-16){shatter(null);return;}
        }
        flown++;int mark=dataTracker.get(MARK);
        setPosition(getX()+v.x,getY()+v.y,getZ()+v.z);
        setVelocity(v.multiply(AimMath.ROCK_DRAG).add(0,-(mark<0?LOB_GRAVITY:flown>mark?AimMath.ROCK_FALL:AimMath.ROCK_GRAVITY),0));
        checkBlockCollision();
    }
    /**
     * Server: what this step of the flight runs into, if anything. The rock's whole body is swept along the step
     * against every foe (their box widened by half the rock and a little grace, which is the same thing as box against
     * box); blocks stop the line of its middle. The nearer of the two is struck.
     */
    private boolean strike(Vec3d v){
        World w=getWorld();Vec3d from=centre(),to=from.add(v);
        BlockHitResult block=w.raycast(new RaycastContext(from,to,RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,this));
        boolean wall=block.getType()!=HitResult.Type.MISS;
        if(wall)to=block.getPos();
        double hx=getWidth()*.5+GRACE,hy=getHeight()*.5+GRACE,best=from.squaredDistanceTo(to)+1e-6;Entity struck=null;Vec3d where=null;
        for(Entity e:w.getOtherEntities(this,new Box(from,to).expand(hx+1.5,hy+1.5,hx+1.5),this::canHit)){
            Box box=e.getBoundingBox().expand(hx,hy,hx);
            Vec3d at=box.contains(from)?from:box.raycast(from,to).orElse(null);
            if(at==null)continue;
            double d=from.squaredDistanceTo(at);
            if(d<best){best=d;struck=e;where=at;}
        }
        if(struck!=null){setPosition(where.x,where.y-getHeight()*.5,where.z);onCollision(new EntityHitResult(struck,where));return true;}
        if(wall){setPosition(to.x,to.y-getHeight()*.5,to.z);onCollision(block);return true;}
        return false;
    }
    @Override protected void onEntityHit(EntityHitResult hit){
        if(spent||!(getWorld() instanceof ServerWorld)||!(hit.getEntity() instanceof LivingEntity target))return;
        spent=true;
        if(getOwner() instanceof ServerPlayerEntity owner&&impact!=null)impact.entity(owner,this,target);
        shatter(null);
    }
    @Override protected void onBlockHit(BlockHitResult hit){
        if(spent||!(getWorld() instanceof ServerWorld))return;
        spent=true;
        if(getOwner() instanceof ServerPlayerEntity owner&&impact!=null)impact.block(owner,this,hit);
        shatter(null);
    }
    /** Explode em fragmentos do próprio bloco; o som e o tremor são do código da classe (ele sabe o peso do golpe). */
    public void shatter(Vec3d at){
        if(getWorld() instanceof ServerWorld w&&!isRemoved()){
            Vec3d c=at==null?getPos().add(0,getHeight()*.5,0):at;float s=size();
            w.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK,blockState()),c.x,c.y,c.z,(int)(26*s)+6,.3*s,.3*s,.3*s,.18);
            w.spawnParticles(ParticleTypes.POOF,c.x,c.y,c.z,(int)(5*s)+1,.25*s,.2*s,.25*s,.03);
            w.playSound(null,c.x,c.y,c.z,blockState().getSoundGroup().getBreakSound(),net.minecraft.sound.SoundCategory.PLAYERS,.9F*Math.max(.5F,s),.75F+random.nextFloat()*.2F);
        }
        discard();
    }
    @Override protected void writeCustomDataToNbt(NbtCompound n){super.writeCustomDataToNbt(n);n.put("Block",NbtHelper.fromBlockState(blockState()));n.putFloat("Size",size());}
    // Uma rocha no ar faz parte de um lançamento, nunca de um save: uma encontrada num chunk carregado é simplesmente descartada.
    @Override protected void readCustomDataFromNbt(NbtCompound n){
        super.readCustomDataFromNbt(n);
        if(n.contains("Block"))dataTracker.set(STATE,NbtHelper.toBlockState(getWorld().createCommandRegistryWrapper(RegistryKeys.BLOCK),n.getCompound("Block")));
        if(!getWorld().isClient())discard();
    }
    @Override public boolean shouldRender(double distance){return distance<96*96;}
    @Override public boolean isAttackable(){return false;}
}

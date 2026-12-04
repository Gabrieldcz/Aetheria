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
import net.minecraft.entity.projectile.ProjectileUtil;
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
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * O torrão de terra que um Geomante arremessa: um projétil real que carrega o estado de bloco de onde foi arrancado (sincronizado, para
 * que todo cliente desenhe aquele mesmo bloco girando pelo ar), cai com a gravidade e se quebra no que atinge.
 *
 * <p>Ele tem três vidas. <b>Segurado</b>: durante o lançamento ele sobe do chão até um ponto ao lado da mão do
 * dono e a acompanha. <b>Arremessado</b>: voa na direção do olhar com gravidade e um pouco de arrasto. <b>Estilhaço</b>: um
 * pedaço menor de uma parede despedaçada, arremessado do mesmo jeito mas sem quebrar mais nada. O que um impacto faz (dano,
 * o estado Trincado, a barragem da parede) pertence ao código da classe, que se registra em {@link #impact}; a
 * entidade só informa o que atingiu. Ela nunca toca num bloco do mundo.</p>
 */
public final class EarthBoulderEntity extends ProjectileEntity {
    private static final TrackedData<BlockState> STATE=DataTracker.registerData(EarthBoulderEntity.class,TrackedDataHandlerRegistry.BLOCK_STATE);
    private static final TrackedData<Float> SIZE=DataTracker.registerData(EarthBoulderEntity.class,TrackedDataHandlerRegistry.FLOAT);
    private static final TrackedData<Boolean> HELD=DataTracker.registerData(EarthBoulderEntity.class,TrackedDataHandlerRegistry.BOOLEAN);
    public static final double GRAVITY=.045,DRAG=.99;
    /** O que o código da classe faz com um acerto; definido uma vez na inicialização (null nos testes e antes de o mod ser inicializado). */
    public interface Impact {
        void entity(ServerPlayerEntity owner,EarthBoulderEntity rock,LivingEntity target);
        void block(ServerPlayerEntity owner,EarthBoulderEntity rock,BlockHitResult hit);
        boolean strikes(ServerPlayerEntity owner,LivingEntity target);
    }
    public static Impact impact;
    private String ability="";private float power=1;private boolean shard;private int held,flown;private boolean spent;
    public EarthBoulderEntity(EntityType<? extends EarthBoulderEntity> type,World world){super(type,world);}
    @Override protected void initDataTracker(DataTracker.Builder builder){builder.add(STATE,Blocks.STONE.getDefaultState());builder.add(SIZE,1F);builder.add(HELD,false);}
    public BlockState blockState(){return dataTracker.get(STATE);}
    public float size(){return dataTracker.get(SIZE);}
    public boolean isHeld(){return dataTracker.get(HELD);}
    public String ability(){return ability;}
    public float power(){return power;}
    public boolean shard(){return shard;}
    /** Servidor: do que é feito, o tamanho com que é desenhado (1 = o equivalente a um bloco inteiro a 80%), de quem é a habilidade e com que força acerta. */
    public void configure(BlockState state,float size,String ability,float power,boolean shard){
        dataTracker.set(STATE,state);dataTracker.set(SIZE,Math.clamp(size,.2F,1.6F));this.ability=ability;this.power=power;this.shard=shard;calculateDimensions();
    }
    /** Servidor: paira ao lado da mão do dono por {@code ticks}, depois espera por {@link #release}. */
    public void hold(int ticks){held=Math.max(1,ticks);dataTracker.set(HELD,true);setNoGravity(true);setVelocity(Vec3d.ZERO);}
    public void release(Vec3d velocity){held=0;dataTracker.set(HELD,false);setVelocity(velocity);velocityModified=true;velocityDirty=true;}
    @Override public EntityDimensions getDimensions(EntityPose pose){return super.getDimensions(pose).scaled(size());}
    @Override public void onTrackedDataSet(TrackedData<?> data){super.onTrackedDataSet(data);if(SIZE.equals(data))calculateDimensions();}
    /** Ao lado da mão que arremessa: um pouco à frente dos olhos, à direita e abaixo deles. */
    public static Vec3d handPoint(Entity owner){
        Vec3d look=owner.getRotationVec(1),flat=new Vec3d(look.x,0,look.z);flat=flat.lengthSquared()<1e-6?Vec3d.fromPolar(0,owner.getYaw()):flat.normalize();
        Vec3d right=new Vec3d(-flat.z,0,flat.x);
        return owner.getEyePos().add(look.multiply(1.15)).add(right.multiply(.55)).add(0,-.45,0);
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
            if(w.isClient())return;
            // A subida: ele sobe suavemente até a mão durante o lançamento e fica lá; um dono que saiu o leva junto.
            Entity owner=getOwner();
            if(owner==null||!owner.isAlive()||owner.getWorld()!=w||--held<-40){shatter(null);return;}
            Vec3d to=handPoint(owner),d=to.subtract(getPos());
            setPosition(getPos().add(d.multiply(d.lengthSquared()>9?1:.45)));setVelocity(Vec3d.ZERO);
            return;
        }
        Vec3d v=getVelocity();
        if(w.isClient()){
            // O rastro: farelos do próprio bloco de que é feito.
            if(v.lengthSquared()>.01&&(age&1)==0)w.addParticle(new BlockStateParticleEffect(ParticleTypes.BLOCK,blockState()),getX(),getY()+getHeight()*.5,getZ(),-v.x*.1,-v.y*.1,-v.z*.1);
        }else{
            HitResult hit=ProjectileUtil.getCollision(this,this::canHit);
            if(hit.getType()!=HitResult.Type.MISS){setPosition(hit.getPos());onCollision(hit);return;}
            if(++flown>100||getY()<w.getBottomY()-16){shatter(null);return;}
        }
        setPosition(getX()+v.x,getY()+v.y,getZ()+v.z);
        setVelocity(v.multiply(DRAG).add(0,-GRAVITY,0));
        checkBlockCollision();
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

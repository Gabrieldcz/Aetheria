package com.aetheria.ocean;

import net.minecraft.entity.*;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.*;
import net.minecraft.entity.mob.WaterCreatureEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.*;
import net.minecraft.util.math.*;
import net.minecraft.world.*;

/**
 * Vida marinha ambiente com direção própria em vez de goals ou pathfinding: um rumo, uma profundidade de cruzeiro e, para grupos, um líder em
 * quem manter posição. Nada aqui varre o mundo a cada tick; o fundo do mar é lido do heightmap algumas vezes por segundo.
 */
public final class SeaCreatureEntity extends WaterCreatureEntity {
    public enum Kind {
        MANTA("manta_ray",1.6F,.45F,16,0x2a3b4f,0xdfe7ee),JELLY("moon_jelly",.6F,.8F,4,0xb9d8ff,0xff9ad5),
        TURTLE("sea_turtle",.9F,.5F,24,0x5e7a3a,0xc9b27a),CRAB("reef_crab",.55F,.35F,6,0xc4472b,0xf0c27a),WHALE("humpback_whale",4.4F,2.3F,90,0x2c3440,0xd7dde2);
        public final String id;public final float width,height;final double health;final int egg,eggSpots;
        Kind(String id,float w,float h,double hp,int egg,int spots){this.id=id;width=w;height=h;health=hp;this.egg=egg;eggSpots=spots;}
    }
    public final Kind kind;
    private SeaCreatureEntity leader;
    private float heading,turn,cruise=Float.NaN;
    private int timer,surfacing,seabedAge=-1,breaches;private double seabed;private boolean breaching,wasWet=true;
    public SeaCreatureEntity(EntityType<? extends SeaCreatureEntity> type,World world){
        super(type,world);kind=OceanLife.kind(type);heading=random.nextFloat()*360;timer=random.nextInt(200);
        experiencePoints=kind==Kind.WHALE?0:1;
    }
    public void follow(SeaCreatureEntity lead){leader=lead;heading=lead.heading;}
    public boolean breaching(){return breaching;}
    /** Compartilhado com o renderizador: as águas-vivas-da-lua brilham à noite e abaixo da zona iluminada pelo sol. */
    public boolean glowing(){return kind==Kind.JELLY&&(getWorld().isNight()||getY()<getWorld().getSeaLevel()-16);}
    @Override protected void tickWaterBreathingAir(int air){if(kind==Kind.JELLY||kind==Kind.MANTA)super.tickWaterBreathingAir(air);else setAir(getMaxAir());}
    @Override public boolean isPushedByFluids(){return kind!=Kind.WHALE;}
    @Override public boolean cannotDespawn(){return super.cannotDespawn()||hasCustomName();}
    @Override public boolean canImmediatelyDespawn(double d){return !hasCustomName();}
    @Override protected SoundEvent getAmbientSound(){
        return switch(kind){case WHALE->{var s=com.aetheria.wildlife.EcologyContent.sound("ecology.cachalot_whale.ambient");yield s!=null?s:SoundEvents.ENTITY_DOLPHIN_AMBIENT_WATER;}case TURTLE->SoundEvents.ENTITY_TURTLE_AMBIENT_LAND;default->null;};
    }
    @Override public int getMinAmbientSoundDelay(){return kind==Kind.WHALE?500:240;}
    @Override protected float getSoundVolume(){return kind==Kind.WHALE?4F:.5F;}
    @Override public float getSoundPitch(){return kind==Kind.WHALE?.55F+random.nextFloat()*.1F:super.getSoundPitch();}
    @Override protected SoundEvent getHurtSound(DamageSource s){return kind==Kind.TURTLE?SoundEvents.ENTITY_TURTLE_HURT:kind==Kind.WHALE?SoundEvents.ENTITY_DOLPHIN_HURT:SoundEvents.ENTITY_COD_HURT;}
    @Override protected SoundEvent getDeathSound(){return kind==Kind.TURTLE?SoundEvents.ENTITY_TURTLE_DEATH:SoundEvents.ENTITY_COD_DEATH;}
    @Override public void travel(Vec3d input){
        if(!isLogicalSideForUpdatingMovement()){super.travel(input);return;}
        boolean wet=isTouchingWater();Vec3d v=getVelocity();
        if(kind==Kind.CRAB){v=new Vec3d(v.x,isOnGround()?-.02:v.y-(wet?.012:.08),v.z);move(MovementType.SELF,v);setVelocity(getVelocity().multiply(wet?.75:.6,.98,wet?.75:.6));return;}
        if(wet){move(MovementType.SELF,v);setVelocity(getVelocity().multiply(kind==Kind.JELLY?.95:.92));}
        else{v=v.add(0,-.08,0);move(MovementType.SELF,v);setVelocity(getVelocity().multiply(.98,.98,.98));}
    }
    @Override public void tick(){
        super.tick();
        if(getWorld().isClient)return;
        boolean wet=isTouchingWater();
        // Uma baleia que salta cai de volta numa explosão de borrifos.
        if(kind==Kind.WHALE&&wet&&!wasWet&&getWorld() instanceof ServerWorld w){
            w.spawnParticles(ParticleTypes.SPLASH,getX(),getY()+1,getZ(),120,2.5,.5,2.5,.4);w.spawnParticles(ParticleTypes.CLOUD,getX(),getY()+1,getZ(),25,2,.4,2,.05);
            playSound(SoundEvents.ENTITY_GENERIC_SPLASH,5F,.5F);breaching=false;
        }
        wasWet=wet;
    }
    @Override protected void mobTick(){
        super.mobTick();
        if(!(getWorld() instanceof ServerWorld w))return;
        timer++;int sea=w.getSeaLevel();
        if(seabedAge<0||age-seabedAge>=15){seabedAge=age;seabed=w.getTopY(Heightmap.Type.OCEAN_FLOOR,getBlockX(),getBlockZ());}
        if(leader!=null&&(!leader.isAlive()||leader.squaredDistanceTo(this)>40*40))leader=null;
        switch(kind){
            case MANTA->glide(w,sea,.11F,1.8F,4,9);
            case TURTLE->{if(surfacing>0)surfacing--;else if(timer%700==0)surfacing=90;glide(w,sea,.07F,1.2F,2,surfacing>0?99:12);}
            case JELLY->drift(w,sea);
            case CRAB->scuttle(w);
            case WHALE->cruise(w,sea);
        }
        if(!isTouchingWater()&&kind!=Kind.CRAB&&kind!=Kind.WHALE&&isOnGround()&&random.nextInt(4)==0)addVelocity((random.nextFloat()-.5F)*.2,.3,(random.nextFloat()-.5F)*.2);
    }
    private void face(Vec3d v,float rate){
        if(v.horizontalLengthSquared()<1e-5)return;
        float target=(float)(MathHelper.atan2(v.z,v.x)*57.2957763671875)-90F;
        setYaw(MathHelper.stepUnwrappedAngleTowards(getYaw(),target,rate));bodyYaw=headYaw=getYaw();
        setPitch((float)(-MathHelper.atan2(v.y,Math.sqrt(v.horizontalLengthSquared()))*57.29577951308232));
    }
    private void steer(Vec3d desired,double gain){setVelocity(getVelocity().add(desired.subtract(getVelocity()).multiply(gain)));}
    /** Arraias e tartarugas: um cruzeiro lento em curvas a uma altura escolhida acima do fundo; os seguidores mantêm posição afastados do líder. */
    private void glide(ServerWorld w,int sea,float speed,float wander,int lowAbove,int highAbove){
        if(!isTouchingWater()){steer(new Vec3d(0,-.1,0),.2);return;}
        if(Float.isNaN(cruise))cruise=lowAbove+random.nextInt(Math.max(1,Math.min(highAbove,8)-lowAbove+1));
        turn=MathHelper.clamp(turn+(random.nextFloat()-.5F)*.5F,-wander,wander);heading+=turn;
        avoid(Math.max(2.5,kind.width*1.8));
        double targetY=Math.min(sea-1.6,Math.max(seabed+lowAbove,highAbove>=99?sea-1.2:seabed+cruise))+rise*2;
        Vec3d dir;
        if(leader!=null&&leader!=this){
            float slot=(getId()%5-2)*1.8F;var back=Vec3d.fromPolar(0,leader.heading).multiply(-2.5);var side=Vec3d.fromPolar(0,leader.heading+90).multiply(slot);
            var to=leader.getPos().add(back).add(side).subtract(getPos());
            // Manter posição não pode arrastar um seguidor através do pilar que o líder contornou: enquanto as próprias sondas
            // dizem que o caminho está fechado, ele se guia por elas, e volta à fila quando a água se abre.
            if(blockedFor>0){var f=Vec3d.fromPolar(0,heading).multiply(speed);dir=new Vec3d(f.x,MathHelper.clamp(rise*.04,-.05,.05),f.z);}
            else{heading=leader.heading;dir=new Vec3d(to.x*.08,(leader.getY()-getY())*.05,to.z*.08);if(dir.length()>speed*1.4)dir=dir.normalize().multiply(speed*1.4);}
        }else{var f=Vec3d.fromPolar(0,heading).multiply(speed);dir=new Vec3d(f.x,MathHelper.clamp((targetY-getY())*.03,-.05,.05),f.z);}
        if(getY()>sea-1.2&&surfacing==0)dir=new Vec3d(dir.x,Math.min(dir.y,-.02),dir.z);
        steer(dir,.08);face(getVelocity(),kind==Kind.MANTA?3:4);
    }
    /** Ticks em que as sondas acharam o caminho fechado, e a subida (+) ou o mergulho (-) que elas pedem. */
    private int blockedFor;private double rise;
    /**
     * Desvia de praias, naufrágios, pilares e das muralhas de Atlântida antes de tocá-los: a cada cinco ticks, cinco sondas curtas
     * da água à frente (reto, para cada lado, acima, abaixo) viram o rumo um pouco de cada vez, para que o nado
     * contorne um obstáculo em vez de quicar nele. Só uma criatura presa por um segundo ainda dá meia-volta brusca.
     */
    private void avoid(double look){
        if((age+getId())%5!=0){if(horizontalCollision&&++blockedFor>20){heading+=150+random.nextInt(60);turn=0;blockedFor=0;}return;}
        double[] s=com.aetheria.util.MobSense.swimSteer(this,heading,look,getId()%2==0?1:-1,FluidTags.WATER);
        if(s==null){if(!horizontalCollision)blockedFor=0;rise*=.5;return;}
        blockedFor=Math.max(blockedFor,1);
        heading+=(float)MathHelper.clamp(s[0],-75,75);turn=0;rise=s[1];
    }
    /** Chão sólido até dois blocos abaixo de um ponto: um caranguejo não sai de uma borda para dentro de um buraco. */
    private boolean floorAhead(double x,double z){
        var p=BlockPos.ofFloored(x,getY()+.2,z);var w=getWorld();
        if(!w.isChunkLoaded(p))return false;
        for(int i=0;i<=2;i++){var at=p.down(i);if(!w.getBlockState(at).getCollisionShape(w,at).isEmpty())return true;}
        return false;
    }
    /** Águas-vivas-da-lua: um pulso as ergue, depois elas afundam e derivam numa corrente lenta compartilhada por todas as águas-vivas próximas. */
    private void drift(ServerWorld w,int sea){
        if(!isTouchingWater()){steer(new Vec3d(0,-.1,0),.2);return;}
        double t=w.getTime()*.0007;Vec3d current=new Vec3d(Math.sin(t+getBlockZ()*.01)*.012,0,Math.cos(t*1.3+getBlockX()*.01)*.012);
        int phase=(age+getId()*7)%56;
        double lift=phase==0?(getY()<seabed+3?.11:getY()>sea-3?0:.07):0;
        Vec3d v=getVelocity().add(current.multiply(.05)).add(0,lift-.0015,0);
        if(getY()>sea-2)v=v.add(0,-.01,0);
        setVelocity(v);
        if(age%10==0)for(var p:w.getEntitiesByClass(PlayerEntity.class,getBoundingBox().expand(.2),p->!p.isCreative()&&!p.isSpectator()&&p.isAlive())){
            p.damage(getDamageSources().mobAttack(this),1);p.addStatusEffect(new StatusEffectInstance(StatusEffects.POISON,50,0));
        }
    }
    /** Caranguejos andam de lado pelo fundo do mar em arrancadas curtas e param para acenar as garras. */
    private void scuttle(ServerWorld w){
        if(timer>=(surfacing>0?40:70)){timer=random.nextInt(20);surfacing=surfacing>0?0:1;heading=getYaw()+90+(random.nextBoolean()?0:180)+random.nextInt(50)-25;if(random.nextInt(4)==0)setYaw(getYaw()+random.nextInt(90)-45);}
        if(surfacing>0){
            var f=Vec3d.fromPolar(0,heading).multiply(isTouchingWater()?.05:.07);
            // Uma borda sobre um buraco de dois blocos de profundidade ou mais: ele volta pela beirada em vez de sair dela.
            if(isOnGround()&&(age+getId())%5==0&&!floorAhead(getX()+f.x*14,getZ()+f.z*14)){heading+=150+random.nextInt(60);f=Vec3d.fromPolar(0,heading).multiply(isTouchingWater()?.05:.07);}
            if(horizontalCollision&&isOnGround())addVelocity(0,.25,0);
            setVelocity(f.x,getVelocity().y,f.z);
        }
        bodyYaw=headYaw=getYaw();
    }
    /**
     * Jubartes viajam longe a poucos blocos de profundidade, desviando de bancos de areia. Mais ou menos a cada meio minuto uma sobe para soprar;
     * de vez em quando ela salta inteira para fora d'água.
     */
    /** Calls left in the song a humpback is singing, ticks to the next one, and the songs sung (QA). */
    private int songLeft,songIn=600+(int)(Math.random()*1800),songs;
    /**
     * F13: now and then, a minute or two apart, a humpback sings: a phrase of three to five long calls, each a little
     * higher or lower than the last, heard far through the water (volume 8: about 128 blocks).
     */
    private void sing(){
        if(--songIn>0)return;
        if(songLeft==0){songLeft=3+random.nextInt(3);songs++;com.aetheria.Aetheria.LOGGER.info("[Sea] whale {} begins a song of {} calls at {}",getId(),songLeft,getBlockPos().toShortString());}
        var s=com.aetheria.registry.ModSounds.get("whale_song");
        if(s!=null)playSound(s,8F,.85F+random.nextFloat()*.3F);
        songLeft--;
        songIn=songLeft>0?70+random.nextInt(30):1200+random.nextInt(1200);
    }
    public int songs(){return songs;}
    private void cruise(ServerWorld w,int sea){
        if(isTouchingWater())sing();
        if(timer%10==0){
            var ahead=getPos().add(Vec3d.fromPolar(0,heading).multiply(10));
            int floor=w.getTopY(Heightmap.Type.OCEAN_FLOOR,(int)Math.floor(ahead.x),(int)Math.floor(ahead.z));
            // Uma baleia lê a água bem à frente: contorna uma ilha ou uma parede, em vez de entrar nela e voltar.
            double[] s=com.aetheria.util.MobSense.swimSteer(this,heading,9,getId()%2==0?1:-1,FluidTags.WATER);
            if(s!=null)heading+=(float)MathHelper.clamp(s[0],-45,45);
            else if(floor>sea-9||horizontalCollision)heading+=25*(getId()%2==0?1:-1);else heading+=(random.nextFloat()-.5F)*4;
        }
        if(surfacing==0&&timer>520+random.nextInt(400)){surfacing=70;timer=0;}
        double target=surfacing>0?sea-1.4:Math.max(seabed+4,sea-8);
        if(surfacing>0){
            surfacing--;
            if(surfacing==45&&getY()>sea-3){
                if(random.nextInt(4)==0&&isTouchingWater()){breaching=true;breaches++;setVelocity(getVelocity().add(Vec3d.fromPolar(0,heading).multiply(.3)).add(0,.85,0));velocityModified=true;playSound(SoundEvents.ENTITY_DOLPHIN_JUMP,4F,.4F);return;}
                var blow=getPos().add(Vec3d.fromPolar(0,heading).multiply(2.4));
                w.spawnParticles(ParticleTypes.CLOUD,blow.x,sea+.6,blow.z,18,.15,.9,.15,.04);w.spawnParticles(ParticleTypes.SPLASH,blow.x,sea+.8,blow.z,40,.25,1.2,.25,.2);
                playSound(SoundEvents.ENTITY_PLAYER_BREATH,4F,.35F);
            }
        }
        if(!isTouchingWater()){face(getVelocity(),2);return;}
        var f=Vec3d.fromPolar(0,heading).multiply(.15);
        steer(new Vec3d(f.x,MathHelper.clamp((target-getY())*.02,-.04,.05),f.z),.03);face(getVelocity(),1.2F);
    }
    public int breaches(){return breaches;}
    @Override public void writeCustomDataToNbt(net.minecraft.nbt.NbtCompound n){super.writeCustomDataToNbt(n);n.putFloat("SeaHeading",heading);}
    @Override public void readCustomDataFromNbt(net.minecraft.nbt.NbtCompound n){super.readCustomDataFromNbt(n);heading=n.getFloat("SeaHeading");}
}

package com.aetheria.entity;

import com.aetheria.worldcontent.WorldContent;
import net.minecraft.entity.*;
import net.minecraft.entity.projectile.thrown.ThrownItemEntity;
import net.minecraft.item.Item;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.hit.*;
import net.minecraft.world.World;

public final class EchoBoltEntity extends ThrownItemEntity {
    private float spellDamage = 6;
    private String school="arcane";
    private java.util.UUID seekerTarget;
    private int seekerAge,seekerPhase=1;
    public void configureSeeker(java.util.UUID target,int phase,int delay){configureSeeker(target,phase);seekerAge=-delay;}
    public void configureSeeker(java.util.UUID target,int phase){seekerTarget=target;seekerPhase=phase;}
    /** Paleta de magias para o cliente (SpellFx: 0 arcano, 1 fogo, 2 maré, 3 seiva, 4 vazio, 5 geada, 6 tempestade, 7 osso). */
    private static final net.minecraft.entity.data.TrackedData<Integer> PALETTE=net.minecraft.entity.data.DataTracker.registerData(EchoBoltEntity.class,net.minecraft.entity.data.TrackedDataHandlerRegistry.INTEGER);
    @Override protected void initDataTracker(net.minecraft.entity.data.DataTracker.Builder builder){super.initDataTracker(builder);builder.add(PALETTE,0);}
    public int palette(){return Math.clamp(dataTracker.get(PALETTE),0,7);}
    public void setPalette(int palette){dataTracker.set(PALETTE,Math.clamp(palette,0,7));}
    public void configureSchool(String value) {
        school=value;setPalette(switch(value){case "fire"->1;case "tide"->2;case "sap","roots"->3;case "void"->4;case "frost"->5;case "storm"->6;case "feathers"->7;default->0;});
        setItem(new net.minecraft.item.ItemStack(value.equals("fire")?net.minecraft.item.Items.FIRE_CHARGE:value.equals("frost")?net.minecraft.item.Items.BLUE_ICE:net.minecraft.item.Items.AMETHYST_SHARD));
    }
    public EchoBoltEntity(EntityType<? extends ThrownItemEntity> type, World world) { super(type, world); setNoGravity(true); }
    public void setSpellDamage(float amount) { spellDamage = Math.clamp(amount, 1, 30); }
    @Override protected Item getDefaultItem() { return WorldContent.AETHERITE_INGOT; }
    @Override protected double getGravity() { return 0; }
    @Override protected boolean canHit(Entity entity) {
        return super.canHit(entity) && !(getOwner() instanceof RootWardenEntity && entity instanceof net.minecraft.entity.mob.HostileEntity);
    }
    @Override public void tick() {
        if(seekerTarget!=null&&getWorld() instanceof ServerWorld world){
            if(!(getOwner() instanceof com.aetheria.expansion.RealmBossEntity boss)||!boss.isAlive()||!boss.engaged()){discard();return;}
            seekerAge++;
            var target=world.getEntity(seekerTarget);
            // Três segundos de perseguição, depois um local fixo com 0,9 s para escapar. Ele vira em vez de mudar de direção de uma vez, e
            // ganha velocidade; a velocidade é enviada junto para que o cliente o mova suavemente entre as atualizações.
            var velocity=net.minecraft.util.math.Vec3d.ZERO;
            if(seekerAge>=0&&seekerAge<60&&target!=null&&target.isAlive()){
                double speed=.30+seekerPhase*.04+Math.min(1,seekerAge/20.0)*.14;
                var want=target.getBoundingBox().getCenter().subtract(getPos()).normalize().multiply(speed);
                velocity=getVelocity().lengthSquared()<1e-6?want:getVelocity().multiply(.8).add(want.multiply(.2));
                if(velocity.lengthSquared()>speed*speed)velocity=velocity.normalize().multiply(speed);
                var to=getPos().add(velocity);
                var wall=world.raycast(new net.minecraft.world.RaycastContext(getPos(),to,net.minecraft.world.RaycastContext.ShapeType.COLLIDER,net.minecraft.world.RaycastContext.FluidHandling.NONE,this));
                setPosition(wall.getPos());
                if(wall.getType()!=HitResult.Type.MISS)velocity=net.minecraft.util.math.Vec3d.ZERO;
            }
            setVelocity(velocity);
            if(seekerAge==60){if(boss.finalBoss())com.aetheria.expansion.BossEffects.ring(world,getPos(),4.2,boss.fire(),18);else{var floor=world.raycast(new net.minecraft.world.RaycastContext(getPos(),getPos().add(0,-6,0),net.minecraft.world.RaycastContext.ShapeType.COLLIDER,net.minecraft.world.RaycastContext.FluidHandling.NONE,this));com.aetheria.expansion.BossEffects.sigil(world,floor.getType()==HitResult.Type.MISS?getPos():floor.getPos(),4.2,palette(),18);}}
            if(com.aetheria.util.BossEncounterRules.expired(seekerAge,78,true)){boss.impact(world,getPos(),4.2,8,4);discard();}
            return;
        }
        super.tick();
        if (getWorld() instanceof ServerWorld world) {
            world.spawnParticles(school.equals("fire")?ParticleTypes.FLAME:school.equals("frost")?ParticleTypes.SNOWFLAKE:palette()==3?ParticleTypes.COMPOSTER:ParticleTypes.END_ROD, getX(), getY(), getZ(), 1, .06, .06, .06, .005);
            if (age > 80) discard();
        }
    }
    @Override protected void onEntityHit(EntityHitResult hit) {
        super.onEntityHit(hit);
        if (!getWorld().isClient && hit.getEntity() instanceof LivingEntity target) {
            if (getOwner() instanceof ServerPlayerEntity owner && target instanceof ServerPlayerEntity other && !owner.shouldDamagePlayer(other)) return;
            float damage = target instanceof ServerPlayerEntity ? com.aetheria.util.CombatRules.cappedDamage(spellDamage, target.getMaxHealth()) : spellDamage;
            target.damage(getDamageSources().indirectMagic(this, getOwner()), damage);
            if(school.equals("fire"))target.setOnFireFor(3);
            if(school.equals("frost"))target.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.SLOWNESS,60,1));
        }
    }
    @Override protected void onCollision(HitResult hit) {
        super.onCollision(hit);
        if (getWorld() instanceof ServerWorld world) {
            com.aetheria.expansion.BossEffects.nova(world, getPos(), 1.4, palette());com.aetheria.registry.ModSounds.play(world, getPos(), com.aetheria.registry.ModSounds.creature(school), net.minecraft.sound.SoundCategory.HOSTILE, .9F, 1.1F);
            discard();
        }
    }
    @Override public void writeCustomDataToNbt(NbtCompound nbt) { super.writeCustomDataToNbt(nbt); nbt.putFloat("spell_damage", spellDamage);nbt.putString("school",school);nbt.putInt("palette",palette());if(seekerTarget!=null)nbt.putUuid("BossSeeker",seekerTarget); }
    @Override public void readCustomDataFromNbt(NbtCompound nbt) { super.readCustomDataFromNbt(nbt); setSpellDamage(nbt.getFloat("spell_damage"));school=nbt.getString("school");setPalette(nbt.getInt("palette"));if(nbt.containsUuid("BossSeeker"))discard(); }
}

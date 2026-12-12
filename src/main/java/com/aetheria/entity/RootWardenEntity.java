package com.aetheria.entity;

import com.aetheria.dungeon.DungeonCoreBlockEntity;
import net.minecraft.entity.*;
import net.minecraft.entity.ai.goal.*;
import net.minecraft.entity.attribute.*;
import net.minecraft.entity.boss.*;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.*;
import net.minecraft.entity.effect.*;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.*;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.*;
import net.minecraft.text.Text;
import net.minecraft.util.math.*;
import net.minecraft.world.*;
import java.util.Comparator;

/** Treant ancestral preso à arena: escudo enraizado, magias miradas e três fases de combate. */
public final class RootWardenEntity extends HostileEntity implements com.aetheria.util.GalleryPose {
    private final com.aetheria.util.PathThrottle chase=new com.aetheria.util.PathThrottle();
    private static final TrackedData<Integer> PHASE = DataTracker.registerData(RootWardenEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Boolean> CASTING = DataTracker.registerData(RootWardenEntity.class, TrackedDataHandlerRegistry.BOOLEAN);
    private static final TrackedData<Boolean> SHIELDED = DataTracker.registerData(RootWardenEntity.class, TrackedDataHandlerRegistry.BOOLEAN);
    private final ServerBossBar bar = new ServerBossBar(Text.translatable("entity.aetheria.root_warden"), BossBar.Color.GREEN, BossBar.Style.NOTCHED_6);
    private BlockPos controller, arena;
    private Vec3d aim = Vec3d.ZERO;
    private static final TrackedData<Integer> VISUAL_ATTACK=DataTracker.registerData(RootWardenEntity.class,TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Long> VISUAL_START=DataTracker.registerData(RootWardenEntity.class,TrackedDataHandlerRegistry.LONG);
    public int visualAttack(){return dataTracker.get(VISUAL_ATTACK);}
    public float animationSeconds(float delta){return (getWorld().getTime()-dataTracker.get(VISUAL_START)+delta)/20F;}
    private boolean galleryPose;
    @Override public void qaPose(int move,int tick){galleryPose=true;dataTracker.set(VISUAL_ATTACK,move);dataTracker.set(VISUAL_START,getWorld().getTime()-tick);}
    private int cooldown = 80, windup, spell, transition, attackCount, repeats;
    private final com.aetheria.util.Tactics.Stillness still = new com.aetheria.util.Tactics.Stillness();
    private final com.aetheria.util.Tactics.Stuck stuck = new com.aetheria.util.Tactics.Stuck();

    public RootWardenEntity(EntityType<? extends HostileEntity> type, World world) { super(type, world); setPersistent(); experiencePoints = 40; }
    public static DefaultAttributeContainer.Builder createAttributes() {
        return HostileEntity.createHostileAttributes().add(EntityAttributes.GENERIC_MAX_HEALTH, 360)
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 6).add(EntityAttributes.GENERIC_MOVEMENT_SPEED, .22)
                .add(EntityAttributes.GENERIC_ARMOR, 8).add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 1)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 48);
    }
    @Override protected void initGoals() { goalSelector.add(0, new SwimGoal(this)); goalSelector.add(6, new LookAtEntityGoal(this, net.minecraft.entity.player.PlayerEntity.class, 32)); }
    @Override protected void initDataTracker(DataTracker.Builder builder) { super.initDataTracker(builder); builder.add(PHASE, 1); builder.add(CASTING, false); builder.add(SHIELDED, true);builder.add(VISUAL_ATTACK,0);builder.add(VISUAL_START,0L); }
    public int phase() { return dataTracker.get(PHASE); }
    public boolean casting() { return dataTracker.get(CASTING); }
    public boolean shielded() { return dataTracker.get(SHIELDED); }
    public void bindArena(BlockPos controller, BlockPos arena) {
        this.controller = controller.toImmutable(); this.arena = arena.toImmutable();
        if (getWorld() instanceof ServerWorld level) {
            int count = Math.clamp(level.getPlayers(p -> p.isAlive() && !p.isCreative() && !p.isSpectator() && p.squaredDistanceTo(Vec3d.ofCenter(arena)) < 30*30).size(), 1, 4);
            var health = getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH);
            if (health != null) { health.setBaseValue(360 * (1 + .5 * (count - 1))); setHealth(getMaxHealth()); }
        }
    }
    public void breakShield() {
        dataTracker.set(SHIELDED, false);
        if (getWorld() instanceof ServerWorld level) {
            com.aetheria.registry.ModSounds.play(level, getPos(), "ward_break", SoundCategory.HOSTILE, 1.8F, .8F);
            level.spawnParticles(ParticleTypes.TOTEM_OF_UNDYING, getX(), getY()+2, getZ(), 80, 2, 2, 2, .1);
            com.aetheria.expansion.BossEffects.nova(level, getPos(), 6, com.aetheria.expansion.BossEffects.SAP);
        }
    }
    @Override public boolean canSpawn(WorldAccess world, SpawnReason reason) { return false; }
    @Override public boolean canImmediatelyDespawn(double distance) { return false; }
    @Override public boolean handleFallDamage(float distance, float multiplier, DamageSource source) { return false; }
    @Override public boolean damage(DamageSource source, float amount) {
        if (source.isOf(net.minecraft.entity.damage.DamageTypes.OUT_OF_WORLD) || source.isOf(net.minecraft.entity.damage.DamageTypes.GENERIC_KILL)) return super.damage(source, amount);
        if (shielded() || transition > 0) return false;
        return super.damage(source, com.aetheria.util.CombatRules.cappedDamage(amount, getMaxHealth()));
    }
    @Override protected SoundEvent getAmbientSound() { return com.aetheria.registry.ModSounds.creature("root_warden","ambient"); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return com.aetheria.registry.ModSounds.creature("root_warden","hurt"); }
    @Override protected SoundEvent getDeathSound() { return com.aetheria.registry.ModSounds.creature("root_warden","death"); }
    @Override public void tick() {
        super.tick();
        if (!(getWorld() instanceof ServerWorld level)) return;
        if(galleryPose)return;
        if(!isAlive()){bar.clearPlayers();return;}
        if(!casting()&&animationSeconds(0)>2.4F)dataTracker.set(VISUAL_ATTACK,0);
        if (controller == null || arena == null) { if (age > 5 && !getCommandTags().contains("bossgallery")) discard(); return; }
        if (age%20==0) music.sync(level,this,!level.getPlayers(p->musicEligible(p)&&p.squaredDistanceTo(Vec3d.ofCenter(arena))<28*28).isEmpty(),this::musicEligible);
        if (age%20==0 && isAlive() && level.isChunkLoaded(controller)
                && level.getBlockEntity(controller) instanceof DungeonCoreBlockEntity core && !core.ownsBoss(getUuid())) { discard(); return; }
        bar.setPercent(Math.clamp(getHealth()/getMaxHealth(), 0, 1));
        for (var p : level.getPlayers()) {
            if (p.isAlive() && p.squaredDistanceTo(Vec3d.ofCenter(arena)) < 30*30) bar.addPlayer(p); else bar.removePlayer(p);
        }
        int desired = com.aetheria.util.CombatRules.phase(getHealth(), getMaxHealth());
        if (desired > phase()) {
            dataTracker.set(PHASE, desired); dataTracker.set(SHIELDED, true); transition = 40;
            dataTracker.set(CASTING, false); windup = 0; dataTracker.set(VISUAL_ATTACK, 0); bar.setColor(desired == 3 ? BossBar.Color.RED : BossBar.Color.PURPLE);
            if (level.getBlockEntity(controller) instanceof DungeonCoreBlockEntity core) core.activateAnchors();
            com.aetheria.registry.ModSounds.play(level, getPos(), "boss_roar", SoundCategory.HOSTILE, 1.5F, .8F);
            com.aetheria.registry.ModSounds.play(level, getPos(), "boss_phase", SoundCategory.HOSTILE, 1.2F, .9F);
            for (var p : bar.getPlayers()) p.sendMessage(Text.translatable("boss.aetheria.phase", desired), true);
            com.aetheria.expansion.BossEffects.nova(level, getPos(), 7, com.aetheria.expansion.BossEffects.SAP);com.aetheria.expansion.BossEffects.shockwave(level, getPos(), 7, 3);
        }
        if (transition > 0) { transition--; getNavigation().stop(); return; }
        if (shielded() && age % 16 == 0) ring(level, getPos(), 2.5, ParticleTypes.HAPPY_VILLAGER);
        ServerPlayerEntity target = level.getPlayers(p -> p.isAlive() && !p.isCreative() && !p.isSpectator()
                && p.squaredDistanceTo(Vec3d.ofCenter(arena)) < 28*28).stream().min(Comparator.comparingDouble(this::squaredDistanceTo)).orElse(null);
        if (target == null) { getNavigation().stop(); return; }
        getLookControl().lookAt(target, 20, 20); still.update(target.getX(), target.getY(), target.getZ(), 1);
        if (squaredDistanceTo(Vec3d.ofCenter(arena)) > 14*14) { refreshPositionAndAngles(arena.getX()+.5, arena.getY(), arena.getZ()+.5, getYaw(), 0); }
        if (windup > 0) {
            getNavigation().stop();
            if (windup % 4 == 0) telegraph(level);
            if (--windup == 0) { release(level, target); dataTracker.set(CASTING, false); cooldown = 105 - phase()*20; }
        } else if (--cooldown <= 0) {
            // Escolhido pelo momento em vez de uma rotação fixa: o esmagamento para quem se aproxima demais, a rajada à distância,
            // raízes sob quem fica parado, esporos quando está furioso (Tactics.wardenSpell).
            int next = com.aetheria.util.Tactics.wardenSpell(phase(), Math.sqrt(squaredDistanceTo(target)), still.ticks(), attackCount == 0 ? -1 : spell, repeats, random.nextDouble());
            repeats = attackCount++ > 0 && next == spell ? repeats + 1 : 0; spell = next; aim = target.getPos(); windup = spell == 2 ? 30 : 22;
            dataTracker.set(CASTING, true);dataTracker.set(VISUAL_ATTACK,spell+1);dataTracker.set(VISUAL_START,level.getTime());telegraph(level);
            com.aetheria.registry.ModSounds.play(level, getPos(), "boss_charge_root", SoundCategory.HOSTILE, 1.2F, 1);
            target.sendMessage(Text.translatable("boss.aetheria.spell." + spell), true);
        } else if (squaredDistanceTo(target) > 5*5 || !getVisibilityCache().canSee(target)) {
            chase.chase(this, target, .8);
            // Sem sair do lugar por um segundo e meio (antes eram dois): lê o que está no caminho e contorna; entalado contra
            // um pilar de raízes ou num canto da arena sem como contornar, alguns passos de volta para o meio da arena.
            if (age % 5 == 0 && stuck.sample(getX(), getZ(), true, com.aetheria.util.GuardTactics.BOSS_STUCK_SAMPLES)) {
                stuck.reset(); chase.reset(); int side = (age / 5 & 1) == 0 ? 1 : -1;
                if (com.aetheria.util.MobSense.unstick(this, target, side) == com.aetheria.util.MobSense.Unstuck.BOXED) {
                    double[] u = com.aetheria.util.GuardTactics.unwedge(getX(), getZ(), arena.getX() + .5, arena.getZ() + .5, target.getX(), target.getZ(), side);
                    com.aetheria.util.MobSense.walkTo(this, getX() + u[0] * 4, getZ() + u[1] * 4, .8);
                }
            }
        } else { getNavigation().stop(); stuck.reset(); }
        // Quem fica acampado recebe resposta mais cedo.
        if (windup == 0 && still.ticks() >= com.aetheria.util.Tactics.CAMPING && cooldown > 20) cooldown--;
    }
    private void release(ServerWorld level, ServerPlayerEntity target) {
        if (spell == 1) {
            int count = 3 + phase();
            for (int i = 0; i < count; i++) {
                EchoBoltEntity bolt = ModEntities.ECHO_BOLT.create(level);
                if (bolt == null) continue;
                Vec3d start = getPos().add(0, 2.8, 0);
                // A rajada voa pelas faixas que foram anunciadas, no alvo fixado, não para onde o jogador foi.
                Vec3d direction = aim.add(0, 1.4, 0).subtract(start).normalize().rotateY((i-(count-1)/2F)*.11F);
                bolt.setOwner(this); bolt.setPalette(com.aetheria.expansion.BossEffects.SAP); bolt.setSpellDamage(6 + phase()); bolt.setPosition(start); bolt.setVelocity(direction.multiply(.6 + phase()*.12)); level.spawnEntity(bolt);
            }
        } else {
            Vec3d center = spell == 2 ? getPos() : aim;
            double radius = spellRadius();
            com.aetheria.expansion.BossEffects.nova(level, center, radius, com.aetheria.expansion.BossEffects.SAP);
            level.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, net.minecraft.block.Blocks.OAK_LOG.getDefaultState()), center.x, center.y+.3, center.z, 70, radius/2, 1, radius/2, .1);
            for (var player : level.getPlayers(p -> p.isAlive() && !p.isCreative() && !p.isSpectator() && p.getPos().squaredDistanceTo(center) < radius*radius && canSee(p))) {
                player.damage(level.getDamageSources().mobAttack(this), com.aetheria.util.CombatRules.cappedDamage(6+phase(), player.getMaxHealth()));
                if (spell == 0) player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 60, 2));
                if (spell == 2) { player.addVelocity(0, .35, 0); player.velocityModified = true; }
                if (spell == 3) player.addStatusEffect(new StatusEffectInstance(StatusEffects.POISON, 60, 0));
            }
            com.aetheria.registry.ModSounds.play(level, center, spell == 3 ? "poison_hiss" : "boss_impact_root", SoundCategory.HOSTILE, 1.3F, 1);
        }
    }
    /** A forma anunciada bate exatamente com a atingida: raízes sob o alvo, as faixas da rajada, o esmagamento, os esporos. */
    private double spellRadius(){return spell == 2 ? 5.5 : spell == 3 ? 4 : 2.8;}
    private void telegraph(ServerWorld level) {
        int left = Math.max(1, windup);
        switch (spell) {
            case 0 -> com.aetheria.expansion.BossEffects.pillar(level, aim, spellRadius(), 4, com.aetheria.expansion.BossEffects.SAP, left);
            case 1 -> {
                Vec3d start = getPos(); int count = 3 + phase();
                for (int i = 0; i < count; i++) {Vec3d dir = aim.subtract(start).multiply(1, 0, 1).normalize().rotateY((i-(count-1)/2F)*.11F);com.aetheria.expansion.BossEffects.lane(level, start.add(dir.multiply(1.5)), start.add(dir.multiply(20)), .45, com.aetheria.expansion.BossEffects.SAP, left);}
            }
            default -> com.aetheria.expansion.BossEffects.sigil(level, spell == 2 ? getPos() : aim, spellRadius(), spell == 3 ? com.aetheria.expansion.BossEffects.VOID : com.aetheria.expansion.BossEffects.SAP, left);
        }
    }
    public static void ring(ServerWorld world, Vec3d center, double radius, net.minecraft.particle.ParticleEffect particle) {
        for (int i = 0; i < 40; i++) { double angle = i*Math.PI*2/40; world.spawnParticles(particle, center.x+Math.cos(angle)*radius, center.y+.15, center.z+Math.sin(angle)*radius, 1, 0, .03, 0, .01); }
    }
    @Override public void onDeath(DamageSource source) {
        super.onDeath(source); bar.clearPlayers();
        if (getWorld() instanceof ServerWorld level) music.stop(level,this,true);
        if (getWorld() instanceof ServerWorld level && controller != null && level.getBlockEntity(controller) instanceof DungeonCoreBlockEntity core) core.victory();
    }
    @Override public void remove(RemovalReason reason) { super.remove(reason); if (getWorld() instanceof ServerWorld level) { bar.clearPlayers(); music.stop(level,this,false); } }
    private final com.aetheria.expansion.BossMusicLink music=new com.aetheria.expansion.BossMusicLink("aetheria:music.warden_battle");
    private boolean musicEligible(net.minecraft.entity.player.PlayerEntity p){return p.isAlive()&&!p.isCreative()&&!p.isSpectator()&&squaredDistanceTo(p)<40*40;}
    @Override public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        if (controller != null) nbt.putLong("echo_core", controller.asLong());
        if (arena != null) nbt.putLong("echo_arena", arena.asLong());
        nbt.putInt("echo_phase", phase()); nbt.putBoolean("echo_shield", shielded());
    }
    @Override public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        if (nbt.contains("echo_core")) controller = BlockPos.fromLong(nbt.getLong("echo_core"));
        if (nbt.contains("echo_arena")) arena = BlockPos.fromLong(nbt.getLong("echo_arena"));
        dataTracker.set(PHASE, Math.clamp(nbt.getInt("echo_phase"), 1, 3)); dataTracker.set(SHIELDED, nbt.getBoolean("echo_shield"));
    }
}

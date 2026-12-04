package com.aetheria.entity;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.ai.goal.*;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.world.World;

/**
 * Um viajante errante encontrado nas estradas: bardo, cavaleiro, estudioso, patrulheiro, peregrino ou mascate. Eles passeiam, param para conversar,
 * oferecem tarefas de viajantes e vão embora depois de um tempo se não houver ninguém por perto. Não podem ser feridos.
 */
public final class TravelerEntity extends PathAwareEntity {
    public static final String[] KINDS={"bard","knight","scholar","ranger","pilgrim","peddler","herbalist","hermit"};
    public static final String[] TITLES={"Bardo","Cavaleira errante","Erudito","Patrulheira","Peregrino","Mascate","Herbalista","Eremita do bosque"};
    private static final TrackedData<Integer> KIND=DataTracker.registerData(TravelerEntity.class,TrackedDataHandlerRegistry.INTEGER);
    private int talkTicks,lonely;
    private boolean settled;

    public TravelerEntity(EntityType<? extends PathAwareEntity> type,World world){
        super(type,world);
    }

    public static DefaultAttributeContainer.Builder createAttributes(){
        return MobEntity.createMobAttributes().add(EntityAttributes.GENERIC_MAX_HEALTH,20).add(EntityAttributes.GENERIC_MOVEMENT_SPEED,.5);
    }

    @Override protected void initDataTracker(DataTracker.Builder builder){super.initDataTracker(builder);builder.add(KIND,0);}

    @Override protected void initGoals(){
        goalSelector.add(0,new SwimGoal(this));
        goalSelector.add(1,new LookAtEntityGoal(this,PlayerEntity.class,8));
        goalSelector.add(2,new WanderAroundFarGoal(this,.45){@Override public boolean canStart(){return talkTicks<=0&&super.canStart();}});
        goalSelector.add(3,new LookAroundGoal(this));
    }

    @Override protected net.minecraft.sound.SoundEvent getAmbientSound(){return null;}
    @Override protected net.minecraft.sound.SoundEvent getHurtSound(net.minecraft.entity.damage.DamageSource s){return com.aetheria.registry.ModSounds.creature("traveler","hurt");}
    @Override protected net.minecraft.sound.SoundEvent getDeathSound(){return com.aetheria.registry.ModSounds.creature("traveler","death");}
    public int kind(){return Math.floorMod(dataTracker.get(KIND),KINDS.length);}
    public String kindId(){return KINDS[kind()];}
    public void setKind(int kind){dataTracker.set(KIND,Math.floorMod(kind,KINDS.length));refreshName();}
    public String personalName(){return com.aetheria.dialogue.TravelerTalk.name(getUuid(),kind());}
    /** O nome aparece quando se olha diretamente (sem plaquinhas flutuantes lotando a estrada); a caixa de diálogo também os nomeia. */
    private void refreshName(){setCustomName(Text.literal(personalName()+" · "+TITLES[kind()]));setCustomNameVisible(false);}

    /** Colocado pelo spawner da estrada; um viajante que alguém encontrou fica um pouco mais. */
    public void settle(){settled=true;}

    /** Jogadores e mobs não podem feri-los; /kill e o vazio ainda podem. */
    @Override public boolean isInvulnerableTo(DamageSource source){return !source.isOf(net.minecraft.entity.damage.DamageTypes.GENERIC_KILL)&&!source.isOf(net.minecraft.entity.damage.DamageTypes.OUT_OF_WORLD);}
    @Override public boolean canImmediatelyDespawn(double distance){return false;}

    @Override public ActionResult interactMob(PlayerEntity player,Hand hand){
        if(hand!=Hand.MAIN_HAND)return ActionResult.PASS;
        if(player instanceof ServerPlayerEntity p){
            com.aetheria.quests.QuestService.talkedTo(p,this);
            talkTicks=200;getNavigation().stop();getLookControl().lookAt(player,30,30);lonely=0;
            com.aetheria.dialogue.TravelerTalk.open(p,this);
        }
        return ActionResult.SUCCESS;
    }

    @Override public void tick(){
        super.tick();
        if(getWorld().isClient)return;
        if(talkTicks>0){
            talkTicks--;getNavigation().stop();
            // Olha para quem estiver falando, sem depender de o goal de olhar ter escolhido um alvo.
            var listener=getWorld().getClosestPlayer(this,6);
            if(listener!=null)getLookControl().lookAt(listener,30,30);
        }
        if(age%20==0){
            boolean near=getWorld().getClosestPlayer(this,48)!=null;
            lonely=near?0:lonely+20;
            // Viajantes seguem viagem: um de quem ninguém se aproxima por dois minutos (ou oito horas do tempo do mundo) sai da estrada.
            if(lonely>2400||!settled&&age>20*60*20)discard();
        }
    }

    @Override public void writeCustomDataToNbt(NbtCompound nbt){super.writeCustomDataToNbt(nbt);nbt.putInt("TravelerKind",kind());nbt.putBoolean("Settled",settled);}
    @Override public void readCustomDataFromNbt(NbtCompound nbt){super.readCustomDataFromNbt(nbt);setKind(nbt.getInt("TravelerKind"));settled=nbt.getBoolean("Settled");}
}

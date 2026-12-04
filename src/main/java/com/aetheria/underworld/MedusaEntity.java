package com.aetheria.underworld;

import com.aetheria.expansion.BossEffects;
import com.aetheria.util.UnderworldRules;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import java.util.*;
import static com.aetheria.util.UnderworldRules.*;

/**
 * Medusa, a górgona das praias. Ela mantém a distância de um arqueiro. Sua marca registrada é o olhar: um silvo e um aviso,
 * e então quem estiver olhando para ela vira pedra por um momento (desvie o olhar ou olhe para o chão). Flechas em faixas avisadas,
 * um golpe de cauda de perto, poças de veneno em quem fica parado e, a partir da fase 2, cobras de pedra (silverfish) saindo das rochas.
 */
public final class MedusaEntity extends UnderworldBoss {
    private static final int VENOM=BossEffects.SAP;
    private static final BlockStateParticleEffect STONE=new BlockStateParticleEffect(ParticleTypes.BLOCK,Blocks.STONE.getDefaultState());
    private Vec3d aim=new Vec3d(0,0,1);
    public MedusaEntity(EntityType<? extends HostileEntity> type,World world){super(type,world,BossBar.Color.GREEN,"aetheria:music.tide_battle");}
    @Override protected int palette(){return VENOM;}
    @Override protected double far(){return 10;}
    @Override protected double near(){return 7;}
    @Override protected double speed(){return 1.05;}
    @Override protected int chooseMove(ServerWorld w,PlayerEntity p,double d){return medusaMove(d,still,minions(),bossPhase(),lastMove,repeats,random.nextDouble());}
    @Override protected void onEngage(ServerWorld w,PlayerEntity p){title(w,"title");say(w,"intro");sound(w,SoundEvents.ENTITY_CAT_HISS,2,.5F);}
    @Override protected void onPhase(ServerWorld w,int phase){say(w,"phase"+phase);sound(w,SoundEvents.ENTITY_CAT_HISS,2,.4F);}
    @Override protected void onDefeat(ServerWorld w){say(w,"defeat");}
    private void sound(ServerWorld w,SoundEvent e,float v,float p){w.playSound(null,getX(),getY(),getZ(),e,SoundCategory.HOSTILE,v,p);}
    @Override protected SoundEvent getAmbientSound(){return SoundEvents.ENTITY_CAT_HISS;}
    @Override public float getSoundPitch(){return .6F;}
    @Override public void tick(){
        super.tick();
        if(getWorld() instanceof ServerWorld w&&isAlive()&&age%6==0)
            w.spawnParticles(ParticleTypes.ITEM_SLIME,getX(),getY()+getHeight()*.95,getZ(),1,.35,.15,.35,.0);
    }
    @Override protected void runMove(ServerWorld w,int move,int t,PlayerEntity target){
        Vec3d feet=ground(w,getPos());
        switch(move){
            case M_GAZE->{
                if(t==0){
                    say(w,"gaze");sound(w,SoundEvents.ENTITY_CAT_HISS,2.5F,.4F);BossEffects.pillar(w,feet,1.2,4,VENOM,30);
                    for(var p:w.getPlayers(this::eligible))p.sendMessage(Text.translatable("boss.aetheria.medusa.gaze_hint").formatted(Formatting.GREEN),true);
                }
                if(t>0&&t<30&&t%3==0)w.spawnParticles(ParticleTypes.GLOW,getX(),getEyeY(),getZ(),2,.25,.1,.25,.0);
                if(t==30){
                    Vec3d eyes=getEyePos();
                    for(var p:w.getPlayers(this::eligible)){
                        if(p.squaredDistanceTo(this)>26*26||!p.canSee(this))continue;
                        Vec3d look=p.getRotationVec(1),to=eyes.subtract(p.getEyePos());
                        if(!UnderworldRules.meetsGaze(look.x,look.y,look.z,to.x,to.y,to.z))continue;
                        strike(p,6,true,0,new StatusEffectInstance(StatusEffects.SLOWNESS,60,3));
                        p.addStatusEffect(new StatusEffectInstance(StatusEffects.MINING_FATIGUE,60,2),this);p.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS,60,0),this);
                        w.spawnParticles(STONE,p.getX(),p.getY()+1,p.getZ(),40,.3,.6,.3,.1);
                        p.sendMessage(Text.translatable("boss.aetheria.medusa.stone").formatted(Formatting.GRAY),true);
                    }
                    sound(w,SoundEvents.BLOCK_STONE_PLACE,2,.5F);
                }
            }
            case M_ARROWS->{
                if(t==0){face(target);aim=toward(target);for(int i=-1;i<=1;i++){Vec3d dir=MiniBosses.rotate(aim,i*.28);BossEffects.lane(w,feet.add(dir),feet.add(dir.multiply(20)),.8,VENOM,14);}sound(w,SoundEvents.ITEM_CROSSBOW_LOADING_MIDDLE.value(),1.5F,.6F);}
                if(t==14){
                    for(int i=-1;i<=1;i++){Vec3d dir=MiniBosses.rotate(aim,i*.28),a=feet.add(dir),b=feet.add(dir.multiply(20));
                        strikeLane(w,a,b,.8,7,false,0,new StatusEffectInstance(StatusEffects.POISON,40,0));BossEffects.laser(w,a.add(0,1.3,0),b.add(0,1.3,0),VENOM,0);}
                    sound(w,SoundEvents.ENTITY_ARROW_SHOOT,1.5F,.7F);
                }
            }
            case M_TAIL->{
                if(t==0){BossEffects.sigil(w,feet,4.2,VENOM,14);sound(w,SoundEvents.ENTITY_CAT_HISS,1.5F,.7F);}
                if(t==14){strikeArea(w,feet,4.2,9,false,0,null);for(var e:victims(w,feet,5))knock(e,getPos(),1.4,.4);BossEffects.nova(w,feet,4.2,VENOM);w.spawnParticles(ParticleTypes.SWEEP_ATTACK,getX(),getY()+.6,getZ(),6,2,.1,2,0);sound(w,SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP,1.4F,.6F);}
            }
            case M_VENOM->{
                if(t==0){var spots=new ArrayList<Vec3d>();for(var p:w.getPlayers(this::eligible))spots.add(ground(w,p.getPos()));spots.add(ground(w,target.getPos().add(random.nextGaussian()*3,0,random.nextGaussian()*3)));
                    for(var s:spots){BossEffects.sigil(w,s,2.5,VENOM,22);later(22,()->{strikeArea(w,s,2.5,5,true,0,new StatusEffectInstance(StatusEffects.POISON,100,1));BossEffects.nova(w,s,2.5,VENOM);});}
                    sound(w,SoundEvents.ENTITY_LLAMA_SPIT,2,.5F);}
            }
            case M_SNAKES->{
                if(t==0)for(int i=0;i<3;i++){Vec3d at=ground(w,getPos().add(random.nextGaussian()*3,0,random.nextGaussian()*3));BossEffects.sigil(w,at,1.1,VENOM,14);later(14,()->{var s=summon(w,EntityType.SILVERFISH,at,420,target);if(s!=null)w.spawnParticles(STONE,at.x,at.y+.3,at.z,16,.3,.2,.3,.05);});}
                if(t==2)sound(w,SoundEvents.ENTITY_SILVERFISH_AMBIENT,2,.5F);
            }
            default->{}
        }
    }
}

package com.aetheria.underworld;

import com.aetheria.expansion.BossEffects;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import java.util.*;
import static com.aetheria.util.UnderworldRules.*;

/**
 * Zeus, senhor do templo do trovão. Ele mantém a distância de um conjurador e lê a luta (UnderworldRules.zeusMove): o
 * raio arremessado ao longo de uma faixa, uma tempestade de descargas avisadas em quem fica parado, uma onda de choque para pular, harpias, um
 * salto que cai onde o círculo foi desenhado, uma rajada que joga longe quem está perto, a partir da fase 2 raios em cadeia entre
 * os que lutam juntos contra ele e, na fase 3, a tempestade: quatro faixas a partir do centro que giram a cada um de três pulsos.
 */
public final class ZeusEntity extends UnderworldBoss {
    private static final int STORM=BossEffects.STORM;
    private Vec3d aim=new Vec3d(0,0,1),spot=Vec3d.ZERO;
    private double tempestStart;
    private final Set<UUID> struck=new HashSet<>();
    private int casts,nextTempest;
    public ZeusEntity(EntityType<? extends HostileEntity> type,World world){super(type,world,BossBar.Color.YELLOW,"aetheria:music.zeus_battle");}
    @Override protected int palette(){return STORM;}
    @Override public boolean isFireImmune(){return true;}
    @Override protected int leash(){return 30;}
    @Override protected double far(){return 10;}
    @Override protected double near(){return 6;}
    @Override protected double speed(){return 1.0;}
    @Override public boolean handleFallDamage(float distance,float multiplier,net.minecraft.entity.damage.DamageSource source){return false;}
    @Override protected int chooseMove(ServerWorld w,PlayerEntity target,double d){
        boolean canTempest=combatTicks>=nextTempest;
        boolean signature=casts++%3==2&&canTempest;
        int players=Math.max(1,w.getPlayers(this::eligible).size());
        int move=zeusMove(d,still,minions(),players,bossPhase(),signature,lastMove,repeats,random.nextDouble());
        if(move==Z_TEMPEST&&!canTempest)move=zeusMove(d,still,minions(),players,Math.min(2,bossPhase()),false,lastMove,repeats,random.nextDouble());
        if(move==Z_TEMPEST)nextTempest=com.aetheria.util.BossEncounterRules.nextArenaTick(combatTicks+length("zeus",Z_TEMPEST));
        return move;
    }
    @Override protected void onEngage(ServerWorld w,PlayerEntity target){title(w,"title");say(w,"intro");bolt(w,getPos());}
    @Override protected void onPhase(ServerWorld w,int phase){say(w,"phase"+phase);bolt(w,getPos());BossEffects.pillar(w,ground(w,getPos()),2.5,10,STORM,0);}
    @Override protected void onDefeat(ServerWorld w){say(w,"defeat");bolt(w,getPos());OlympusTemple.zeusDefeated(w,this);}
    /** Um raio que só parece e soa como um: sem fogo, sem dano próprio. */
    private void bolt(ServerWorld w,Vec3d at){
        var b=EntityType.LIGHTNING_BOLT.create(w);if(b==null)return;
        b.refreshPositionAfterTeleport(at.x,at.y,at.z);b.setCosmetic(true);w.spawnEntity(b);
    }
    private void sound(ServerWorld w,SoundEvent e,float v,float p){w.playSound(null,getX(),getY(),getZ(),e,SoundCategory.HOSTILE,v,p);}
    @Override public void tick(){
        super.tick();
        if(getWorld() instanceof ServerWorld w&&isAlive()&&!isInvisible()&&age%3==0){
            Vec3d side=MiniBosses.rotate(flat(getRotationVec(1)),-Math.PI/2).multiply(.9);
            w.spawnParticles(ParticleTypes.ELECTRIC_SPARK,getX()+side.x,getY()+getHeight()*.55,getZ()+side.z,2,.1,.2,.1,.05);
        }
    }
    @Override protected void runMove(ServerWorld w,int move,int t,PlayerEntity target){
        Vec3d feet=ground(w,getPos());
        switch(move){
            case Z_BOLT->{
                if(t==0){face(target);aim=toward(target);BossEffects.lane(w,feet.add(aim),feet.add(aim.multiply(24)),1.0,STORM,14);sound(w,SoundEvents.ITEM_TRIDENT_RIPTIDE_3.value(),1.2F,1.2F);}
                if(t==14){Vec3d a=feet.add(aim),b=feet.add(aim.multiply(24));strikeLane(w,a,b,1.0,10,true,0,new StatusEffectInstance(StatusEffects.SLOWNESS,20,1));
                    BossEffects.laser(w,a.add(0,1.4,0),b.add(0,1.4,0),STORM,0);bolt(w,ground(w,b));}
            }
            case Z_STORM->{
                if(t==0){say(w,"storm");sound(w,SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER,1,1.4F);}
                int count=3+2*bossPhase();
                if(t%5==0&&t/5<count){
                    var players=w.getPlayers(this::eligible);if(players.isEmpty())break;
                    var p=players.get((t/5)%players.size());
                    Vec3d g=ground(w,t/5<players.size()?p.getPos():p.getPos().add(random.nextGaussian()*5,0,random.nextGaussian()*5));
                    BossEffects.sigil(w,g,2.2,STORM,18);
                    later(18,()->{strikeArea(w,g,2.2,9,true,0,null);bolt(w,g);BossEffects.nova(w,g,2.2,STORM);});
                }
            }
            case Z_SHOCK->{
                if(t==0){BossEffects.sigil(w,feet,3,STORM,14);BossEffects.ripple(w,feet,13,STORM,14,26);struck.clear();sound(w,SoundEvents.BLOCK_BEACON_POWER_SELECT,1.5F,.6F);}
                // Caught in the core it is struck once: the wave rolling out of it passes over the same player (F5).
                if(t==14){for(var e:victims(w,feet,3)){strike(e,10,true,0,null);struck.add(e.getUuid());}for(var e:victims(w,feet,3.5))knock(e,getPos(),1.3,.4);BossEffects.nova(w,feet,3,STORM);}
                if(t>=14){double front=front(t-14,13,26);
                    for(var e:victims(w,feet,14))if(!struck.contains(e.getUuid())&&ripple(Math.sqrt(horizontal(e)),front,e.isOnGround())){struck.add(e.getUuid());strike(e,8,true,0,new StatusEffectInstance(StatusEffects.SLOWNESS,40,1));}}
            }
            case Z_HARPIES->{
                if(t==0){BossEffects.vortex(w,feet,3,STORM,0,30);sound(w,SoundEvents.ENTITY_PHANTOM_SWOOP,1.5F,.6F);}
                if(t==12)for(int i=0;i<2;i++)summon(w,EntityType.PHANTOM,getPos().add(random.nextGaussian()*3,4,random.nextGaussian()*3),500,target);
            }
            case Z_LEAP->{
                if(t==0){spot=ground(w,target.getPos());BossEffects.sigil(w,spot,3.6,STORM,30);sound(w,SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER,.8F,1.6F);}
                if(t==6){setVelocity(0,1.25,0);velocityModified=true;}
                if(t==22&&w.isSpaceEmpty(this,getBoundingBox().offset(spot.add(0,6,0).subtract(getPos()))))requestTeleport(spot.x,spot.y+6,spot.z);
                if(t==30){
                    if(w.isSpaceEmpty(this,getBoundingBox().offset(spot.subtract(getPos()))))requestTeleport(spot.x,spot.y,spot.z);
                    strikeArea(w,spot,3.6,13,true,0,null);for(var e:victims(w,spot,4.5))knock(e,spot,1.3,.5);
                    BossEffects.nova(w,spot,3.6,STORM);BossEffects.quake(w,spot,18,14,.8F);bolt(w,spot);
                }
            }
            case Z_CHAIN->{
                if(t<14&&t%2==0)w.spawnParticles(ParticleTypes.ELECTRIC_SPARK,getX(),getY()+getHeight()*.6,getZ(),8,.6,.6,.6,.2);
                // The chain leaps from him to the nearest within 14 blocks: that reach is drawn on the ground (it had no mark).
                if(t==0){sound(w,SoundEvents.BLOCK_BEACON_ACTIVATE,1.5F,1.6F);BossEffects.sigil(w,feet,14,STORM,14);}
                if(t==14){
                    var hit=new HashSet<UUID>();Vec3d from=getPos().add(0,getHeight()*.6,0);LivingEntity at=null;
                    for(int hop=0;hop<4;hop++){
                        Vec3d origin=from;double reach=hop==0?14:8;
                        LivingEntity next=victims(w,origin,reach).stream().filter(e->!hit.contains(e.getUuid())&&clearLine(w,origin,e)).min(Comparator.comparingDouble(e->e.getPos().squaredDistanceTo(origin))).orElse(null);
                        if(next==null)break;
                        Vec3d to=next.getBoundingBox().getCenter();BossEffects.laser(w,from,to,STORM,0);
                        strike(next,8,true,0,null);hit.add(next.getUuid());from=to;at=next;
                    }
                    sound(w,SoundEvents.ENTITY_LIGHTNING_BOLT_IMPACT,1.5F,1.2F);
                }
            }
            case Z_TEMPEST->{
                Vec3d center=home==null?feet:ground(w,Vec3d.ofBottomCenter(home));
                if(t==0){title(w,"tempest");say(w,"tempest");tempestStart=random.nextDouble()*Math.PI;sound(w,SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER,2,.6F);}
                for(int pulse=0;pulse<3;pulse++){
                    int warnAt=2+pulse*24,hitAt=warnAt+22;
                    if(t==warnAt)for(int k=0;k<4;k++){double a=tempestAngle(pulse,k,tempestStart);Vec3d dir=new Vec3d(Math.cos(a),0,Math.sin(a));BossEffects.lane(w,center.add(dir.multiply(1.5)),center.add(dir.multiply(22)),1.6,STORM,22);}
                    if(t==hitAt){
                        for(int k=0;k<4;k++){double a=tempestAngle(pulse,k,tempestStart);Vec3d dir=new Vec3d(Math.cos(a),0,Math.sin(a));Vec3d s0=center.add(dir.multiply(1.5)),s1=center.add(dir.multiply(22));
                            strikeLane(w,s0,s1,1.6,12,true,0,null);bolt(w,ground(w,center.add(dir.multiply(8))));bolt(w,ground(w,center.add(dir.multiply(16))));}
                        BossEffects.quake(w,center,30,10,.6F);
                    }
                }
            }
            case Z_GUST->{
                if(t==0){face(target);aim=toward(target);BossEffects.wedge(w,feet,feet.add(aim),7,.8,STORM,14);sound(w,SoundEvents.ENTITY_BREEZE_INHALE,1.5F,.6F);}
                if(t==14){strikeCone(w,feet,aim,7,.8,6,true,0,null);for(var e:victims(w,feet,7.5))if(e.getPos().subtract(getPos()).dotProduct(aim)>0)knock(e,getPos(),1.9,.55);
                    sound(w,SoundEvents.ENTITY_BREEZE_WIND_BURST.value(),1.5F,.7F);Vec3d at=getPos().add(aim.multiply(3)).add(0,1,0);w.spawnParticles(ParticleTypes.GUST,at.x,at.y,at.z,6,1.5,.4,1.5,0);}
            }
            default->{}
        }
    }
    @Override protected void reset(ServerWorld w){super.reset(w);casts=0;nextTempest=0;struck.clear();}
}

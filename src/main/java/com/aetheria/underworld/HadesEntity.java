package com.aetheria.underworld;

import com.aetheria.expansion.BossEffects;
import com.aetheria.util.UnderworldRules;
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
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import java.util.*;
import static com.aetheria.util.UnderworldRules.*;

/**
 * Hades, senhor do trono de Asfódelo. Três fases; ele lê a luta (UnderworldRules.hadesMove): o golpe varrido do bidente
 * de perto, as faixas ardentes do Flegetonte e o bidente arremessado à distância, as correntes do Tártaro que arrastam quem está longe para
 * um golpe avisado, uma chuva de almas em quem fica parado, os mortos que se levantam, a partir da fase 2 o elmo das trevas (ele some,
 * suas pegadas de fogo das almas o denunciam, e ele volta atrás do alvo com um golpe avisado) e, na fase 3, o
 * julgamento: só três círculos de luz serena são poupados.
 */
public final class HadesEntity extends UnderworldBoss {
    public static final int FIRE=BossEffects.FIRE,SOUL=BossEffects.TIDE,CALM=BossEffects.FROST;
    private Vec3d aim=new Vec3d(0,0,1);
    private final List<Vec3d[]> lanes=new ArrayList<>();
    private final List<Vec3d> refuges=new ArrayList<>();
    private final Set<UUID> struck=new HashSet<>();
    private int casts,nextJudgement;
    public HadesEntity(EntityType<? extends HostileEntity> type,World world){super(type,world,BossBar.Color.BLUE,"aetheria:music.hades_battle");}
    @Override protected int palette(){return SOUL;}
    @Override public boolean isFireImmune(){return true;}
    @Override protected int leash(){return 34;}
    @Override protected double far(){return 8;}
    @Override protected double near(){return 5;}
    @Override protected double speed(){return 1.05;}
    @Override protected int chooseMove(ServerWorld w,PlayerEntity target,double d){
        boolean canJudgement=combatTicks>=nextJudgement;
        boolean signature=casts++%3==2&&canJudgement;
        int move=hadesMove(d,still,minions(),bossPhase(),signature,lastMove,repeats,random.nextDouble());
        if(move==H_JUDGEMENT&&!canJudgement)move=hadesMove(d,still,minions(),Math.min(2,bossPhase()),false,lastMove,repeats,random.nextDouble());
        // QA only (UnderworldTour): a tag asks for the helm once, so its warning can be photographed in every run.
        if(bossPhase()>=2&&removeCommandTag("aetheria_qa_helm"))move=H_HELM;
        if(move==H_JUDGEMENT)nextJudgement=com.aetheria.util.BossEncounterRules.nextArenaTick(combatTicks+length("hades",H_JUDGEMENT));
        return move;
    }
    @Override protected void onEngage(ServerWorld w,PlayerEntity target){title(w,"title");say(w,"intro");sound(w,SoundEvents.ENTITY_WITHER_SPAWN,.8F,.6F);}
    @Override protected void onPhase(ServerWorld w,int phase){
        say(w,"phase"+phase);sound(w,SoundEvents.ENTITY_WITHER_AMBIENT,1.2F,.5F);
        BossEffects.pillar(w,ground(w,getPos()),2.5,9,SOUL,0);BossEffects.vortex(w,ground(w,getPos()),10,SOUL,0,40);
        var t=getTarget() instanceof PlayerEntity p?p:null;
        for(int i=0;i<phase;i++){double a=random.nextDouble()*Math.PI*2;summon(w,phase>=3?EntityType.WITHER_SKELETON:EntityType.SKELETON,getPos().add(Math.cos(a)*5,0,Math.sin(a)*5),700,t);}
    }
    @Override protected void onDefeat(ServerWorld w){say(w,"defeat");sound(w,SoundEvents.ENTITY_WITHER_DEATH,1,.7F);BossEffects.pillar(w,ground(w,getPos()),3,16,SOUL,0);AsphodelCitadel.hadesDefeated(w,this);}
    @Override public void tick(){
        super.tick();
        if(getWorld() instanceof ServerWorld w&&isAlive()&&!isInvisible()&&age%4==0){
            Vec3d crown=getPos().add(0,getHeight()*.98,0);
            w.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME,crown.x,crown.y,crown.z,1,.18,.05,.18,.005);
            if(bossPhase()>=3)w.spawnParticles(ParticleTypes.FLAME,getX(),getY()+.2,getZ(),2,.5,.1,.5,.01);
        }
    }
    private void sound(ServerWorld w,net.minecraft.sound.SoundEvent e,float volume,float pitch){w.playSound(null,getX(),getY(),getZ(),e,SoundCategory.HOSTILE,volume,pitch);}
    @Override protected void runMove(ServerWorld w,int move,int t,PlayerEntity target){
        Vec3d feet=ground(w,getPos());
        switch(move){
            case H_SWEEP->{
                if(t==0){face(target);aim=toward(target);BossEffects.wedge(w,feet,feet.add(aim),6.5,1.1,FIRE,18);sound(w,SoundEvents.ITEM_TRIDENT_RETURN,1,.6F);}
                if(t==18){
                    strikeCone(w,feet,aim,6.5,1.1,11,false,3,null);
                    for(var e:victims(w,feet,7))if(e.getPos().subtract(getPos()).dotProduct(aim)>0)knock(e,getPos(),1.0,.35);
                    Vec3d at=getPos().add(aim.multiply(2.5)).add(0,1.4,0);
                    w.spawnParticles(ParticleTypes.SWEEP_ATTACK,at.x,at.y,at.z,3,1.2,.2,1.2,0);w.spawnParticles(ParticleTypes.FLAME,at.x,at.y,at.z,30,2,.3,2,.04);
                    BossEffects.quake(w,feet,12,8,.5F);sound(w,SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP,1.4F,.6F);
                }
            }
            case H_PHLEGETHON->{
                if(t==0){
                    face(target);aim=toward(target);lanes.clear();int n=bossPhase()==1?3:5;double spread=.36;
                    for(int i=0;i<n;i++){double off=(i-(n-1)/2.0)*spread;Vec3d dir=rotate(aim,off);Vec3d a=feet.add(dir.multiply(1.5)),b=feet.add(dir.multiply(18));lanes.add(new Vec3d[]{a,b});BossEffects.lane(w,a,b,1.3,FIRE,26);}
                    sound(w,SoundEvents.ENTITY_BLAZE_SHOOT,1.2F,.5F);
                }
                if(t==26){
                    for(var l:lanes){strikeLane(w,l[0],l[1],1.3,9,true,4,null);
                        for(double k=0;k<=1.001;k+=1/3.0){Vec3d at=ground(w,l[0].lerp(l[1],k));BossEffects.pillar(w,at,1.1,4,FIRE,0);}}
                    BossEffects.quake(w,feet,20,10,.5F);sound(w,SoundEvents.ITEM_FIRECHARGE_USE,1.5F,.6F);
                }
                // O rio continua queimando por um momento: saia dele.
                if(t>26&&t<50){
                    if(t%3==0)for(var l:lanes)for(double k=0;k<=1;k+=.08){Vec3d at=l[0].lerp(l[1],k);w.spawnParticles(ParticleTypes.FLAME,at.x,at.y+.2,at.z,1,.4,.05,.4,.01);}
                    if(t%8==0)for(var l:lanes)strikeLane(w,l[0],l[1],1.1,2.5F,true,2,null);
                }
            }
            case H_CHAINS->{
                if(t==0){BossEffects.vortex(w,feet,15,SOUL,8,54);BossEffects.sigil(w,feet,4.6,SOUL,50);say(w,"chains");sound(w,SoundEvents.BLOCK_CHAIN_PLACE,1.5F,.5F);}
                if(t>=8&&t<46)for(var p:w.getPlayers(this::eligible)){
                    Vec3d d=getPos().subtract(p.getPos()).multiply(1,0,1);double pull=chainPull(d.length());
                    if(pull>0){p.addVelocity(d.normalize().multiply(pull));p.velocityModified=true;
                        if(t%4==0)for(double k=.1;k<1;k+=.15){Vec3d at=p.getPos().lerp(getPos(),k).add(0,1,0);w.spawnParticles(ParticleTypes.SOUL,at.x,at.y,at.z,1,0,0,0,0);}}
                }
                if(t==50){
                    strikeArea(w,feet,4.6,12,true,0,new StatusEffectInstance(StatusEffects.SLOWNESS,40,0));
                    for(var e:victims(w,feet,5.5))knock(e,getPos(),1.2,.45);
                    BossEffects.nova(w,feet,4.6,SOUL);BossEffects.quake(w,feet,16,12,.8F);sound(w,SoundEvents.ENTITY_GENERIC_EXPLODE.value(),1.2F,.6F);
                }
            }
            case H_SOUL_RAIN->{
                if(t==0){say(w,"rain");sound(w,SoundEvents.ENTITY_WITHER_SHOOT,1,.5F);}
                int count=2+2*bossPhase();
                if(t%4==0&&t/4<count){
                    var players=w.getPlayers(this::eligible);if(players.isEmpty())break;
                    var p=players.get((t/4)%players.size());
                    Vec3d spot=t/4<players.size()?p.getPos().add(p.getVelocity().multiply(8,0,8)):p.getPos().add(random.nextGaussian()*5,0,random.nextGaussian()*5);
                    Vec3d g=ground(w,spot);BossEffects.comet(w,g.add(random.nextGaussian()*4,20,random.nextGaussian()*4),g,1.4,SOUL,16,12);
                    later(28,()->{strikeArea(w,g,2.7,9,true,2,null);BossEffects.nova(w,g,2.7,SOUL);BossEffects.quake(w,g,10,6,.4F);w.playSound(null,g.x,g.y,g.z,SoundEvents.ENTITY_GENERIC_EXPLODE.value(),SoundCategory.HOSTILE,.8F,1.2F);});
                }
            }
            case H_RAISE->{
                int n=Math.min(4-minions(),1+bossPhase());
                if(t==0){aim=toward(target);for(int i=0;i<Math.max(0,n);i++){Vec3d at=ground(w,getPos().add(rotate(aim,(i-(n-1)/2.0)*.9).multiply(3.5)));BossEffects.pillar(w,at,1.2,3,SOUL,22);}sound(w,SoundEvents.ENTITY_EVOKER_PREPARE_SUMMON,1,.6F);}
                if(t==22)for(int i=0;i<Math.max(0,n);i++){Vec3d at=getPos().add(rotate(aim,(i-(n-1)/2.0)*.9).multiply(3.5));summon(w,bossPhase()>=2&&i%2==0?EntityType.WITHER_SKELETON:EntityType.SKELETON,at,700,target);}
            }
            case H_HELM->{
                if(t==0){
                    say(w,"helm");setInvisible(true);sound(w,SoundEvents.ENTITY_ILLUSIONER_MIRROR_MOVE,1.4F,.5F);
                    w.spawnParticles(ParticleTypes.LARGE_SMOKE,getX(),getY()+1.5,getZ(),40,.6,1.2,.6,.03);
                    // 52 ticks: the darkness fades over its last 22 and is gone before the warned blow's wedge at 56
                    // (F5: at 70 it lasted through the whole warning, and the warning could not be seen).
                    for(var p:w.getPlayers(this::eligible))p.addStatusEffect(new StatusEffectInstance(StatusEffects.DARKNESS,52,0),this);
                }
                if(t>0&&t<56){
                    if(t%5==0)getNavigation().startMovingTo(target,1.25);
                    // Pegadas de fogo das almas: quem olha para o chão vê por onde ele anda.
                    if(t%3==0)w.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME,getX(),getY()+.1,getZ(),2,.2,0,.2,.005);
                }
                if(t==56){
                    Vec3d look=flat(target.getRotationVec(1));Vec3d behind=target.getPos().subtract(look.multiply(2.6));
                    if(w.isSpaceEmpty(this,getBoundingBox().offset(behind.subtract(getPos()))))requestTeleport(behind.x,behind.y,behind.z);
                    setInvisible(false);face(target);aim=toward(target);
                    w.spawnParticles(ParticleTypes.SOUL,getX(),getY()+1.5,getZ(),30,.5,1,.5,.05);
                    BossEffects.wedge(w,ground(w,getPos()),ground(w,getPos()).add(aim),4.8,.9,SOUL,14);sound(w,SoundEvents.ENTITY_WARDEN_SONIC_CHARGE,1,1.2F);
                }
                if(t==70){strikeCone(w,ground(w,getPos()),aim,4.8,.9,13,true,0,new StatusEffectInstance(StatusEffects.WITHER,60,0));BossEffects.nova(w,getPos().add(aim.multiply(2)),2.5,SOUL);sound(w,SoundEvents.ENTITY_PLAYER_ATTACK_CRIT,1.4F,.6F);}
            }
            case H_JUDGEMENT->{
                // The judgement fills the whole floor of the hall around its middle (F5: it was centred on Hades's
                // place by the throne, 14 blocks north, and left the south of the hall safe without a refuge).
                var hall=AsphodelCitadel.center(w.getServer());
                Vec3d center=getCommandTags().contains("aetheria_asphodel")&&hall!=null?ground(w,Vec3d.ofBottomCenter(hall)):home==null?feet:ground(w,Vec3d.ofBottomCenter(home));
                if(t==0){
                    title(w,"judgement");say(w,"judgement");refuges.clear();double start=random.nextDouble()*Math.PI*2;
                    for(int i=0;i<3;i++){double a=start+i*Math.PI*2/3;refuges.add(ground(w,center.add(Math.cos(a)*8.5,0,Math.sin(a)*8.5)));}
                    BossEffects.sigil(w,center,AsphodelCitadel.FLOOR,FIRE,62);sound(w,SoundEvents.BLOCK_BELL_USE,2,.5F);
                }
                if(t%20==0&&t<=60)for(var r:refuges)BossEffects.refuge(w,r,3,CALM,62-t);
                if(t==62){
                    for(var e:victims(w,center,AsphodelCitadel.FLOOR+1))if(refuges.stream().noneMatch(r->r.squaredDistanceTo(e.getX(),r.y,e.getZ())<3.3*3.3))strike(e,16,true,4,null);
                    for(int i=0;i<10;i++){double a=random.nextDouble()*Math.PI*2,r=4+random.nextDouble()*15;BossEffects.pillar(w,ground(w,center.add(Math.cos(a)*r,0,Math.sin(a)*r)),1.6,8,FIRE,0);}
                    BossEffects.nova(w,center,21,FIRE);BossEffects.quake(w,center,30,20,1F);sound(w,SoundEvents.ENTITY_GENERIC_EXPLODE.value(),2,.5F);
                }
            }
            case H_THROW->{
                if(t==0){face(target);aim=toward(target);Vec3d b=feet.add(aim.multiply(22));lanes.clear();lanes.add(new Vec3d[]{feet.add(aim),b});BossEffects.lane(w,feet.add(aim),b,1.0,SOUL,16);sound(w,SoundEvents.ITEM_TRIDENT_RIPTIDE_1.value(),1,.6F);}
                if(t==16){var l=lanes.getFirst();strikeLane(w,l[0],l[1],1.0,10,true,0,new StatusEffectInstance(StatusEffects.SLOWNESS,40,1));BossEffects.laser(w,l[0].add(0,1.2,0),l[1].add(0,1.2,0),SOUL,0);sound(w,SoundEvents.ITEM_TRIDENT_THROW.value(),1.5F,.6F);}
            }
            default->{}
        }
    }
    private static Vec3d rotate(Vec3d v,double angle){double c=Math.cos(angle),s=Math.sin(angle);return new Vec3d(v.x*c-v.z*s,0,v.x*s+v.z*c);}
    @Override protected void reset(ServerWorld w){super.reset(w);casts=0;nextJudgement=0;lanes.clear();refuges.clear();struck.clear();}
}

package com.aetheria.underworld;

import com.aetheria.expansion.BossEffects;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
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
 * Cronos, o Titã do tempo, acorrentado no Tártaro sob a cidadela de Asfódelo. A última luta do arco grego.
 * Ele lê a luta (UnderworldRules.cronosMove): a foice de perto, o puxão devorador para quem está longe, areias do tempo em
 * quem fica parado, um pisão cujas duas ondas precisam ser puladas, as eras que ele devorou se erguendo para lutar, a partir da fase 2 o
 * relógio parado (todos ficam lentos enquanto caem cometas) e o retrocesso (ele desfaz o que perdeu há pouco, a menos que leve um golpe forte
 * o bastante para quebrá-lo) e, na fase 3, o mostrador: dois ponteiros opostos que saltam uma hora de cada vez pela arena.
 */
public final class CronosEntity extends UnderworldBoss {
    public static final int TIME=BossEffects.ARCANE,SAND=BossEffects.BONE;
    private Vec3d aim=new Vec3d(0,0,1);
    private final Set<String> struck=new HashSet<>();
    /** Vida em cada um dos últimos dez segundos (um buffer circular), para o retrocesso. */
    private final float[] past=new float[10];
    private int pastAt,pastFilled,casts,nextDial;
    private float channelTaken,dialStart;
    public CronosEntity(EntityType<? extends HostileEntity> type,World world){super(type,world,BossBar.Color.PURPLE,"aetheria:music.cronos_battle");}
    @Override protected int palette(){return TIME;}
    @Override public boolean isFireImmune(){return true;}
    @Override protected int leash(){return 32;}
    @Override protected double far(){return 8;}
    @Override protected double near(){return 5;}
    @Override protected double speed(){return .95;}
    /** Quanto ele perdeu nos últimos dez segundos, como fração da vida. */
    float lostRecently(){
        if(pastFilled<10)return pastFilled==0?0:Math.max(0,past[0]-getHealth());
        return Math.max(0,past[pastAt%10]-getHealth());
    }
    @Override protected int chooseMove(ServerWorld w,PlayerEntity target,double d){
        boolean canDial=combatTicks>=nextDial;
        boolean signature=casts++%3==2&&canDial;
        double lost=lostRecently()/getMaxHealth();
        int move=cronosMove(d,still,minions(),bossPhase(),signature,lost,lastMove,repeats,random.nextDouble());
        if(move==T_DIAL&&!canDial)move=cronosMove(d,still,minions(),Math.min(2,bossPhase()),false,lost,lastMove,repeats,random.nextDouble());
        if(move==T_DIAL)nextDial=com.aetheria.util.BossEncounterRules.nextArenaTick(combatTicks+length("cronos",T_DIAL));
        return move;
    }
    @Override protected void onEngage(ServerWorld w,PlayerEntity target){title(w,"title");say(w,"intro");sound(w,SoundEvents.BLOCK_BELL_RESONATE,2,.5F);pastAt=pastFilled=0;}
    @Override protected void onPhase(ServerWorld w,int phase){
        say(w,"phase"+phase);sound(w,SoundEvents.BLOCK_BELL_USE,2,.4F);
        BossEffects.vortex(w,ground(w,getPos()),12,TIME,0,40);BossEffects.pillar(w,ground(w,getPos()),2.6,10,TIME,0);
    }
    @Override protected void onDefeat(ServerWorld w){say(w,"defeat");sound(w,SoundEvents.ENTITY_WITHER_DEATH,1,.5F);BossEffects.pillar(w,ground(w,getPos()),3,18,TIME,0);TartarusPit.cronosDefeated(w,this);}
    @Override public boolean damage(DamageSource source,float amount){
        float before=getHealth();boolean took=super.damage(source,amount);
        if(took&&move()==T_REWIND)channelTaken+=Math.max(0,before-getHealth());
        return took;
    }
    private void sound(ServerWorld w,SoundEvent e,float v,float p){w.playSound(null,getX(),getY(),getZ(),e,SoundCategory.HOSTILE,v,p);}
    @Override public void tick(){
        super.tick();
        if(!(getWorld() instanceof ServerWorld w)||!isAlive())return;
        if(engaged&&age%20==0){past[pastAt%10]=getHealth();pastAt++;pastFilled=Math.min(10,pastFilled+1);}
        if(age%4==0){
            // Areia escorre da ampulheta em sua mão; glifos das horas giram ao redor dele.
            Vec3d side=MiniBosses.rotate(flat(getRotationVec(1)),Math.PI/2).multiply(1.1);
            w.spawnParticles(ParticleTypes.WHITE_ASH,getX()+side.x,getY()+getHeight()*.45,getZ()+side.z,2,.08,.2,.08,.0);
            double a=age*.08;w.spawnParticles(ParticleTypes.ENCHANT,getX()+Math.cos(a)*1.6,getY()+getHeight()*.7,getZ()+Math.sin(a)*1.6,1,0,0,0,0);
        }
    }
    @Override protected void runMove(ServerWorld w,int move,int t,PlayerEntity target){
        Vec3d feet=ground(w,getPos());
        switch(move){
            case T_SCYTHE->{
                if(t==0){face(target);aim=toward(target);BossEffects.wedge(w,feet,feet.add(aim),7.5,1.25,TIME,20);sound(w,SoundEvents.ITEM_TRIDENT_RETURN,1.2F,.5F);}
                if(t==20){
                    strikeCone(w,feet,aim,7.5,1.25,12,false,0,new StatusEffectInstance(StatusEffects.SLOWNESS,40,1));
                    for(var e:victims(w,feet,8))if(e.getPos().subtract(getPos()).dotProduct(aim)>0)knock(e,getPos(),1.1,.35);
                    Vec3d at=getPos().add(aim.multiply(3)).add(0,1.4,0);w.spawnParticles(ParticleTypes.SWEEP_ATTACK,at.x,at.y,at.z,4,1.6,.2,1.6,0);
                    BossEffects.quake(w,feet,14,8,.5F);sound(w,SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP,1.5F,.5F);
                }
            }
            case T_SANDS->{
                if(t==0){
                    say(w,"sands");var spots=new ArrayList<Vec3d>();
                    for(var p:w.getPlayers(this::eligible))spots.add(ground(w,p.getPos().add(p.getVelocity().multiply(6,0,6))));
                    spots.add(ground(w,target.getPos().add(random.nextGaussian()*4,0,random.nextGaussian()*4)));
                    for(var s:spots){BossEffects.sigil(w,s,2.8,SAND,26);later(26,()->{strikeArea(w,s,2.8,8,true,0,new StatusEffectInstance(StatusEffects.SLOWNESS,80,2));BossEffects.pillar(w,s,1.6,6,SAND,0);
                        w.spawnParticles(ParticleTypes.WHITE_ASH,s.x,s.y+1,s.z,40,1.2,1,1.2,.02);});}
                    sound(w,SoundEvents.BLOCK_SAND_FALL,2,.5F);
                }
            }
            case T_REWIND->{
                if(t==0){
                    channelTaken=0;say(w,"rewind");BossEffects.vortex(w,feet,4,TIME,0,62);BossEffects.sigil(w,feet,4,TIME,60);sound(w,SoundEvents.BLOCK_BEACON_POWER_SELECT,1.5F,.5F);
                    for(var p:w.getPlayers(this::eligible))p.sendMessage(Text.translatable("boss.aetheria.cronos.rewind_hint").formatted(Formatting.LIGHT_PURPLE),true);
                }
                if(t>0&&t<60&&t%5==0)for(int i=0;i<6;i++){double a=random.nextDouble()*Math.PI*2;w.spawnParticles(ParticleTypes.ENCHANT,getX()+Math.cos(a)*4,getY()+1+random.nextDouble()*2,getZ()+Math.sin(a)*4,0,-Math.cos(a),0,-Math.sin(a),.6);}
                if(t==60){
                    if(rewindBroken(channelTaken,getMaxHealth())){
                        say(w,"rewind_broken");sound(w,SoundEvents.BLOCK_GLASS_BREAK,2,.5F);w.spawnParticles(ParticleTypes.CRIT,getX(),getY()+2,getZ(),40,1,1,1,.3);
                        stagger=40; // ele cambaleia: uma abertura de graça
                    }else{
                        float heal=rewindHeal(lostRecently(),getMaxHealth(),channelTaken);heal(heal);
                        sound(w,SoundEvents.BLOCK_BELL_USE,2,1.4F);BossEffects.nova(w,feet,4,TIME);w.spawnParticles(ParticleTypes.REVERSE_PORTAL,getX(),getY()+2,getZ(),60,.8,1.4,.8,.05);
                    }
                }
            }
            case T_DEVOUR->{
                if(t==0){BossEffects.vortex(w,feet,16,TIME,8,56);BossEffects.sigil(w,feet,4.6,TIME,58);say(w,"devour");sound(w,SoundEvents.ENTITY_RAVAGER_ROAR,1.5F,.4F);}
                if(t>=8&&t<48)for(var p:w.getPlayers(this::eligible)){
                    Vec3d d=getPos().subtract(p.getPos()).multiply(1,0,1);double pull=chainPull(d.length());
                    if(pull>0){p.addVelocity(d.normalize().multiply(pull));p.velocityModified=true;}
                }
                if(t==58){
                    strikeArea(w,feet,4.6,14,true,0,new StatusEffectInstance(StatusEffects.HUNGER,120,1));
                    for(var e:victims(w,feet,5.5))knock(e,getPos(),1.3,.45);
                    BossEffects.nova(w,feet,4.6,TIME);BossEffects.quake(w,feet,16,12,.8F);sound(w,SoundEvents.ENTITY_GENERIC_EAT,2,.4F);
                }
            }
            case T_STOMP->{
                // Duas ondas saindo dos pés dele: pule cada uma quando passar (a segunda só depois que ele estiver ferido).
                if(t==0){struck.clear();BossEffects.sigil(w,feet,3.2,SAND,14);BossEffects.ripple(w,feet,16,SAND,14,28);sound(w,SoundEvents.ENTITY_IRON_GOLEM_ATTACK,2,.4F);}
                // The core strikes once: whoever it caught is not struck again by the first wave leaving it (F5).
                if(t==14){for(var e:victims(w,feet,3.2)){strike(e,11,false,0,null);struck.add("0:"+e.getUuid());}for(var e:victims(w,feet,3.8))knock(e,getPos(),1.3,.45);BossEffects.quake(w,feet,24,12,.9F);sound(w,SoundEvents.ENTITY_GENERIC_EXPLODE.value(),1.2F,.5F);}
                // The second wave is warned for 14 ticks like any other blow (it was 4).
                if(t==16&&bossPhase()>=2){BossEffects.ripple(w,feet,16,SAND,14,28);sound(w,SoundEvents.ENTITY_IRON_GOLEM_ATTACK,2,.35F);}
                wave(w,feet,t,14,0);
                if(bossPhase()>=2)wave(w,feet,t,30,1);
            }
            case T_AGES->{
                int n=Math.min(4-minions(),1+bossPhase());
                if(t==0){aim=toward(target);for(int i=0;i<Math.max(0,n);i++){Vec3d at=ground(w,getPos().add(MiniBosses.rotate(aim,(i-(n-1)/2.0)*1.0).multiply(4)));BossEffects.sigil(w,at,1.3,SAND,20);}say(w,"ages");sound(w,SoundEvents.ENTITY_EVOKER_PREPARE_SUMMON,1,.5F);}
                if(t==20)for(int i=0;i<Math.max(0,n);i++){Vec3d at=getPos().add(MiniBosses.rotate(aim,(i-(n-1)/2.0)*1.0).multiply(4));summon(w,i%2==0?EntityType.HUSK:EntityType.STRAY,at,700,target);}
            }
            case T_STOP->{
                if(t==0){
                    title(w,"stop");sound(w,SoundEvents.BLOCK_BELL_USE,2.5F,.3F);
                    for(var p:w.getPlayers(this::eligible)){p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS,50,2),this);p.addStatusEffect(new StatusEffectInstance(StatusEffects.MINING_FATIGUE,50,1),this);}
                }
                // Cometas de tempo congelado caem onde cada um está e para onde estava indo.
                if(t==6||t==18){
                    for(var p:w.getPlayers(this::eligible)){
                        Vec3d g=ground(w,t==6?p.getPos():p.getPos().add(p.getVelocity().multiply(10,0,10)).add(random.nextGaussian()*2,0,random.nextGaussian()*2));
                        BossEffects.comet(w,g.add(random.nextGaussian()*3,18,random.nextGaussian()*3),g,1.3,TIME,30,10);
                        // The comet's shadow glows 30 ticks and it falls for 10: it strikes as it lands (it struck at 30, mid-fall).
                        later(40,()->{strikeArea(w,g,2.6,10,true,0,null);BossEffects.nova(w,g,2.6,TIME);w.playSound(null,g.x,g.y,g.z,SoundEvents.ENTITY_GENERIC_EXPLODE.value(),SoundCategory.HOSTILE,.8F,1.3F);});
                    }
                }
            }
            case T_DIAL->{
                // The hands turn over the dial on the vault's floor, from one of its hour lines (F5: they were drawn
                // 6.5 blocks off it, at any angle, and reached the wall).
                var vault=TartarusPit.center(w.getServer());
                Vec3d center=getCommandTags().contains("aetheria_tartarus")&&vault!=null?ground(w,Vec3d.ofBottomCenter(vault)):home==null?feet:ground(w,Vec3d.ofBottomCenter(home));
                if(t==0){title(w,"dial");say(w,"dial");dialStart=(float)com.aetheria.util.UnderworldRules.dialStart(random.nextDouble());sound(w,SoundEvents.BLOCK_BELL_RESONATE,2.5F,.5F);}
                for(int step=0;step<DIAL_STEPS;step++){
                    int warnAt=DIAL_START+step*DIAL_STEP,hitAt=warnAt+DIAL_STEP;
                    if(t==warnAt)for(int hand=0;hand<2;hand++){double a=dialAngle(step,hand,dialStart);Vec3d dir=new Vec3d(Math.cos(a),0,Math.sin(a));BossEffects.lane(w,center.add(dir.multiply(2)),center.add(dir.multiply(21)),1.6,TIME,DIAL_STEP);}
                    if(t==hitAt){
                        for(int hand=0;hand<2;hand++){double a=dialAngle(step,hand,dialStart);Vec3d dir=new Vec3d(Math.cos(a),0,Math.sin(a));
                            strikeLane(w,center.add(dir.multiply(2)),center.add(dir.multiply(21)),1.6,11,true,0,null);
                            BossEffects.pillar(w,ground(w,center.add(dir.multiply(12))),1.2,5,TIME,0);}
                        sound(w,SoundEvents.BLOCK_NOTE_BLOCK_BELL.value(),2,step%2==0?.5F:.6F);
                    }
                }
            }
            default->{}
        }
    }
    /** Uma onda do pisão: a frente de uma ondulação de 16 blocos ao longo de 28 ticks a partir de {@code start}; cada criatura é atingida uma vez. */
    private void wave(ServerWorld w,Vec3d feet,int t,int start,int tag){
        if(t<start)return;double front=front(t-start,16,28);
        for(var e:victims(w,feet,17))if(ripple(Math.sqrt(horizontal(e)),front,e.isOnGround())&&struck.add(tag+":"+e.getUuid()))strike(e,8,true,0,new StatusEffectInstance(StatusEffects.SLOWNESS,40,1));
    }
    @Override protected void reset(ServerWorld w){super.reset(w);casts=0;nextDial=0;struck.clear();pastAt=pastFilled=0;channelTaken=0;}
}

package com.aetheria.character;

import com.aetheria.Aetheria;
import com.aetheria.resources.ResourceService;
import com.aetheria.skills.SkillDataAttachment;
import com.aetheria.skills.SkillService;
import com.aetheria.util.AbilityMath;
import com.aetheria.util.ComboRules;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.HuskEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.Vec3d;
import java.util.*;

/**
 * {@code /elementalqa aimsweep <class|all> [stop]}: every aimed ability of the classes ({@link AbilityMath#aimed}) cast
 * at a husk that stands still within its range, the acceptance of front F2 ("≥ 90% on a still target in range"). For
 * each ability the husk stands at half and at nine tenths of the range, straight ahead and 25 degrees to each side, and
 * the view is held on the middle of its body (the way a player aims); mode {@code free} is that, mode {@code lock} also
 * names the husk as the locked foe and tips the view twelve degrees down the way the third-person lock does. A cast
 * counts when it takes health off, leaves a status or an elemental state, or moves the husk. An ability that needs a
 * state on its target first (chain combustion, the glacial prison, absolute zero) finds it there.
 *
 * <p>One line per ability and mode, and a last line with the abilities below 90%. Isolated QA commands only.</p>
 */
final class AimSweep {
    private static final int FLOOR=109,CAST=6;
    private static final float HEALTH=500;
    private static final double[] SIDES={0,-25,25};
    private static final String[] MODES={"free","lock"};
    /** The state an ability needs on its target before it does anything. */
    private static final Map<String,ComboRules.State> PRIMED=Map.of("chaincombust",ComboRules.State.BURN,"glacialprison",ComboRules.State.SOAKED,"absolutezero",ComboRules.State.CHILL);
    private record Trial(double distance,double side,int mode){}
    private static Run run;
    private static final class Run {
        final UUID player;final List<CharacterCatalog.Ability> abilities;final boolean stop;
        int index,trial,t,hits,n,affectedTick=-1,early,heard,abilityHeard;List<Trial> trials;HuskEntity target;final List<String> below=new ArrayList<>(),soundsEarly=new ArrayList<>();final int[] modeHits=new int[2],modeN=new int[2];
        /** Ticks of the trial at which the blow's own sound was played. */
        final List<Integer> blowSounds=new ArrayList<>();
        Run(UUID player,List<CharacterCatalog.Ability> abilities,boolean stop){this.player=player;this.abilities=abilities;this.stop=stop;}
    }

    static LiteralArgumentBuilder<ServerCommandSource> command(){
        return CommandManager.literal("aimsweep").then(CommandManager.argument("classes",StringArgumentType.word())
            .executes(c->start(c.getSource().getPlayerOrThrow(),StringArgumentType.getString(c,"classes"),false))
            .then(CommandManager.literal("stop").executes(c->start(c.getSource().getPlayerOrThrow(),StringArgumentType.getString(c,"classes"),true))));
    }
    private static int start(ServerPlayerEntity p,String which,boolean stop){
        var list=new ArrayList<CharacterCatalog.Ability>();
        for(var v:CharacterCatalog.classes())if(which.equals("all")||Arrays.asList(which.split("\\+")).contains(v.id()))
            for(var a:v.skills())if(AbilityMath.aimed(a.effect()))list.add(a);
        if(list.isEmpty()){Aetheria.LOGGER.error("[ElementalQA] FAIL aimsweep: nothing aimed in {}",which);return 0;}
        run=new Run(p.getUuid(),list,stop);
        // The blow's sound of the ability in hand, heard before the husk takes anything, would be a sound before the impact.
        com.aetheria.registry.ModSounds.qaListener=(name,at)->{var r=run;if(r==null||r.t<=CAST||r.affectedTick>=0&&r.t>r.affectedTick)return;
            var a=r.abilities.get(r.index);if(name.equals(com.aetheria.registry.ModSounds.blow(a.effect())))r.blowSounds.add(r.t);};
        Aetheria.LOGGER.info("[ElementalQA] SWEEPSTART abilities={}",list.size());
        return 1;
    }
    private static List<Trial> trials(ServerPlayerEntity p,CharacterCatalog.Ability a){
        double r=ClassCombat.range(p,a),near=Math.max(1.8,r*.5),far=Math.max(near,r*.9);
        var out=new ArrayList<Trial>();
        for(int m=0;m<MODES.length;m++)for(double d:new double[]{near,far})for(double s:SIDES)out.add(new Trial(d,s,m));
        return out;
    }
    private static HuskEntity spawn(ServerPlayerEntity p){
        var w=p.getServerWorld();var mob=EntityType.HUSK.create(w);if(mob==null)return null;
        mob.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH).setBaseValue(HEALTH);mob.setHealth(HEALTH);
        mob.setAiDisabled(true);mob.setPersistent();mob.setSilent(true);mob.addCommandTag("classqa");mob.addCommandTag("aimqa");
        mob.refreshPositionAndAngles(.5,FLOOR+1,6.5,180,0);
        return w.spawnEntity(mob)?mob:null;
    }
    static void tick(MinecraftServer server){
        var r=run;if(r==null)return;
        var p=server.getPlayerManager().getPlayer(r.player);
        if(p==null||!p.isAlive()){Aetheria.LOGGER.error("[ElementalQA] FAIL aimsweep: the player went away");run=null;return;}
        var w=p.getServerWorld();var a=r.abilities.get(r.index);long now=w.getTime();
        if(r.trial==0&&r.t==0){
            if(!a.owner().equals(CharacterService.get(p).vocation())){ClassCombat.cancelActions(p);ClassTestCommands.become(p,CharacterCatalog.vocation(a.owner()));}
            r.trials=trials(p,a);r.hits=0;r.n=0;Arrays.fill(r.modeHits,0);Arrays.fill(r.modeN,0);
        }
        var trial=r.trials.get(r.trial);double rad=Math.toRadians(trial.side());
        double x=.5+Math.sin(rad)*trial.distance(),z=.5+Math.cos(rad)*trial.distance();
        if(r.t==0){
            if(r.target==null||!r.target.isAlive())r.target=spawn(p);
            if(r.target==null){Aetheria.LOGGER.error("[ElementalQA] FAIL aimsweep: no target");run=null;return;}
            ClassCombat.cancelActions(p);
            r.target.setHealth(HEALTH);r.target.clearStatusEffects();r.target.extinguish();r.target.timeUntilRegen=0;ClassCombat.clearStatesForTest(r.target);
            r.affectedTick=-1;r.blowSounds.clear();
            ResourceService.refill(p);ClassCombat.clearRecoveryForTest(p);SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown(a.id(),0));
        }
        r.target.setPosition(x,FLOOR+1,z);r.target.setVelocity(Vec3d.ZERO);
        Vec3d aim=r.target.getPos().add(0,r.target.getHeight()*.55,0),to=aim.subtract(.5,FLOOR+1+p.getStandingEyeHeight(),.5);
        boolean lock=trial.mode()==1;
        float yaw=(float)Math.toDegrees(Math.atan2(to.z,to.x))-90,pitch=(float)-Math.toDegrees(Math.atan2(to.y,Math.sqrt(to.x*to.x+to.z*to.z)))+(lock?12:0);
        // Aimed until the cast; after it the player is left alone (a dive must be free to fly), the view where it was.
        if(r.t<=CAST)p.networkHandler.requestTeleport(.5,FLOOR+1,.5,yaw,pitch);
        if(r.t==CAST-1){var primed=PRIMED.get(a.effect());if(primed!=null)ClassCombat.state(r.target,primed,now);}
        if(r.t==CAST){
            var result=ClassCombat.cast(p,a,now,lock?r.target.getId():-1,true);
            if(result!=SkillService.CastResult.OK)Aetheria.LOGGER.error("[ElementalQA] FAIL aimsweep: cast {} answered {}",a.id(),result);
        }
        if(r.t>CAST&&r.affectedTick<0&&affected(r.target,x,z,PRIMED.get(a.effect())))r.affectedTick=r.t;
        int limit=CAST+AbilityMath.windupTicks(a.effect())+90;
        boolean over=r.affectedTick>=0&&r.t>=r.affectedTick+3||r.t>=limit;
        if(!over){r.t++;return;}
        boolean hit=r.affectedTick>=0;r.n++;
        // A blow's sound heard at a tick before the one the husk was found struck came before the impact; the sound of
        // a blow that struck nothing is the blow landing on the ground, and a sound on the very tick of the hit is its own.
        for(int at:r.blowSounds){r.heard++;r.abilityHeard++;if(hit&&at<r.affectedTick-1){r.early++;r.soundsEarly.add(a.id()+"@"+at);}}if(hit)r.hits++;r.modeN[trial.mode()]++;if(hit)r.modeHits[trial.mode()]++;
        if(!hit)Aetheria.LOGGER.info("[ElementalQA] SWEEPMISS {} mode={} distance={} side={}",a.id(),MODES[trial.mode()],String.format(Locale.ROOT,"%.1f",trial.distance()),(int)trial.side());
        r.t=0;
        if(++r.trial<r.trials.size())return;
        for(int m=0;m<MODES.length;m++){
            int percent=Math.round(r.modeHits[m]*100F/Math.max(1,r.modeN[m]));
            Aetheria.LOGGER.info("[ElementalQA] SWEEP {} effect={} mode={} hits={}/{} percent={} verdict={} blowSounds={}",a.id(),a.effect(),MODES[m],r.modeHits[m],r.modeN[m],percent,percent>=90?"MEETS":"BELOW",r.abilityHeard);
            if(percent<90)r.below.add(a.id()+"/"+MODES[m]);
        }
        r.trial=0;r.abilityHeard=0;
        if(++r.index<r.abilities.size())return;
        r.target.discard();run=null;ClassCombat.cancelActions(p);com.aetheria.registry.ModSounds.qaListener=null;
        Aetheria.LOGGER.info("[ElementalQA] SWEEPSOUND blowSoundsHeard={} beforeTheBlow={} list={}",r.heard,r.early,r.soundsEarly);
        Aetheria.LOGGER.info("[ElementalQA] SWEEPDONE abilities={} below={} list={}",r.abilities.size(),r.below.size(),r.below);
        if(r.stop)server.stop(false);
    }
    /** Whether the cast did something to the husk; a state put there first for the ability to work on does not count. */
    private static boolean affected(HuskEntity e,double x,double z,ComboRules.State primed){
        var states=EnumSet.noneOf(ComboRules.State.class);states.addAll(ClassCombat.statesFor(e));if(primed!=null)states.remove(primed);
        return e.getHealth()<HEALTH||!e.getStatusEffects().isEmpty()||e.isOnFire()||!states.isEmpty()
            ||Math.abs(e.getX()-x)>.3||Math.abs(e.getZ()-z)>.3||e.getY()>FLOOR+1.3;
    }
    private AimSweep(){}
}

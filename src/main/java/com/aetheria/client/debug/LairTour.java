package com.aetheria.client.debug;

import com.aetheria.Aetheria;
import com.aetheria.lair.BeastBossEntity;
import com.aetheria.ocean.LeviathanEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.HostileEntity;

import java.util.*;

/**
 * QA tour (run directory containing "lairqa-"): the four lair beasts and then the Leviathan, each fought in turn on a
 * flat world by a player with a netherite sword ("-armor-": Protection IV netherite; otherwise Resistance III and
 * regeneration; "-bare-": the sword alone, no armour and no effects, the control for how hard a lair hits). It logs the moves each one used, how often and how hard it landed, the lowest health, and saves one
 * screenshot on the tick each kind of blow lands (F5: the pose on the frame of contact) and one as each move begins.
 * The Leviathan swims in a glass tank; the player stands on its rim.
 */
public final class LairTour {
    public static final LairTour INSTANCE=new LairTour();
    private static final int FIGHT=1800;
    private static final int[] HEALTH={420,360,380,460};
    private int tick,stage,age,deaths,deadTicks,hurts,rescues,lastMove;private boolean failed,respawned;private float minHp=99,lastHp,maxHit;
    private final Set<Integer> moves=new TreeSet<>();private final Set<String> shots=new HashSet<>();private final Map<Integer,Integer> landed=new TreeMap<>();
    private HostileEntity boss;
    private LairTour(){}
    private static void command(MinecraftClient c,String s){c.getNetworkHandler().sendChatCommand(s);}
    private void capture(MinecraftClient c,String name){c.inGameHud.getChatHud().clear(false);c.getToastManager().clear();ScreenshotRecorder.saveScreenshot(c.runDirectory,name,c.getFramebuffer(),m->Aetheria.LOGGER.info("[LairQA] screenshot {}",m.getString()));}
    private void check(boolean ok,String what){if(ok)Aetheria.LOGGER.info("[LairQA] PASS {}",what);else{Aetheria.LOGGER.error("[LairQA] FAIL {}",what);failed=true;}}
    private boolean armored(MinecraftClient c){return c.runDirectory.getName().contains("-armor-");}

    public void tick(MinecraftClient c){
        tick++;age++;
        if(c.player==null||c.world==null)return;
        if(!c.player.isAlive()){if(c.player.deathTime==1){deaths++;Aetheria.LOGGER.warn("[LairQA] player died (stage {} age {})",stage,age);}if(++deadTicks==30){c.player.requestRespawn();c.setScreen(null);respawned=true;}return;}
        deadTicks=0;
        if(respawned){respawned=false;gear(c);}
        if(c.currentScreen!=null&&!(c.currentScreen instanceof net.minecraft.client.gui.screen.ChatScreen))c.setScreen(null);
        if(tick==20)net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.aetheria.network.CharacterActionPayload("create","warrior","human"));
        if(tick==40)for(String s:List.of("gamemode creative","time set noon","gamerule doDaylightCycle false","gamerule doMobSpawning false","gamerule sendCommandFeedback false","weather clear","effect give @s night_vision 100000 0 true"))command(c,s);
        // The tour starts at tick 80: each stage counts its own ticks from 1 (the first beast was skipped when it did not).
        if(tick<80){age=0;return;}
        if(stage<4)beast(c,stage);
        else if(stage==4)leviathan(c);
        else if(age==1){Aetheria.LOGGER.info("[LairQA] COMPLETE failed={} deaths={}",failed,deaths);c.scheduleStop();}
    }
    private void next(){stage++;age=0;boss=null;}
    private void gear(MinecraftClient c){
        command(c,"item replace entity @s weapon.mainhand with minecraft:netherite_sword");
        if(armored(c)){
            for(String[] a:new String[][]{{"head","helmet"},{"chest","chestplate"},{"legs","leggings"},{"feet","boots"}})
                command(c,"item replace entity @s armor."+a[0]+" with minecraft:netherite_"+a[1]+"[enchantments={levels:{\"minecraft:protection\":4}}]");
            command(c,"effect give @s saturation 100000 0 true");
        }else if(c.runDirectory.getName().contains("-bare-")){
            // No regeneration here: each fight (and each return after a death) starts at full health, or the wear of the
            // last beast decides the next (lairqa bare d2: in at 2.0 HP, dead at tick 105 of the Watcher).
            command(c,"effect give @s saturation 100000 0 true");command(c,"effect give @s instant_health 1 4 true");}
        else for(String s:List.of("effect give @s resistance 100000 2 true","effect give @s regeneration 100000 1 true","effect give @s saturation 100000 0 true"))command(c,s);
    }
    private void reset(){moves.clear();landed.clear();hurts=0;rescues=0;minHp=99;maxHit=0;lastMove=0;}

    /** The blow that just landed and the move it came from, once per kind of blow; and each move as it begins. */
    private void watch(MinecraftClient c,String id,int move){
        float hp=c.player.getHealth()+c.player.getAbsorptionAmount();
        if(c.player.hurtTime==9&&hp<lastHp-.01F){hurts++;maxHit=Math.max(maxHit,lastHp-hp);if(move!=0){landed.merge(move,1,Integer::sum);if(shots.add(id+":hit:"+move))capture(c,"lair-"+id+"-contact-"+move+".png");}}
        lastHp=hp;minHp=Math.min(minHp,c.player.getHealth());
        if(move!=0&&move!=lastMove){moves.add(move);if(shots.add(id+":move:"+move))capture(c,"lair-"+id+"-move-"+move+".png");}
        lastMove=move;
        if(c.player.getHealth()<6&&age%20==0){command(c,"effect give @s instant_health 1 1 true");rescues++;}
    }
    private void report(String id,int seconds){
        Aetheria.LOGGER.info("[LairQA] {} moves={} landed={} hurts={} minHp={} maxHit={} rescues={} seconds={}",id,moves,landed,hurts,minHp,maxHit,rescues,seconds);
    }

    private void beast(MinecraftClient c,int kind){
        String id=BeastBossEntity.KINDS[kind];
        if(age==1){reset();command(c,"gamemode creative");command(c,"tp @s 0.5 -60 0.5 0 0");command(c,"kill @e[type=!player]");}
        if(age==20)command(c,"summon aetheria:forest_beast 0.5 -60 12.5 {BeastKind:"+kind+",PersistenceRequired:1b,Health:"+HEALTH[kind]+"f,attributes:[{id:\"minecraft:generic.max_health\",base:"+HEALTH[kind]+"d}]}");
        if(age==30){command(c,"gamemode survival");gear(c);lastHp=c.player.getHealth();}
        if(age==40){boss=c.world.getEntitiesByClass(BeastBossEntity.class,c.player.getBoundingBox().expand(40),b->b.isAlive()).stream().findFirst().orElse(null);check(boss!=null,id+" summoned");}
        if(boss==null){if(age>40){next();}return;}
        if(boss.isAlive()&&age<FIGHT){
            watch(c,id,((BeastBossEntity)boss).attack());
            c.player.lookAt(net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES,boss.getBoundingBox().getCenter());
            if(age%12==0&&c.player.distanceTo(boss)<4.5)c.interactionManager.attackEntity(c.player,boss);
            // Like a player, it closes in: three blocks from the beast, on its own side (a beast that keeps away was never brought to its close moves).
            if(age%40==0&&c.player.distanceTo(boss)>6){var off=c.player.getPos().subtract(boss.getPos()).multiply(1,0,1);var at=boss.getPos().add(off.lengthSquared()<.01?new net.minecraft.util.math.Vec3d(0,0,-3):off.normalize().multiply(3));command(c,"tp @s "+at.x+" "+boss.getY()+" "+at.z);}
        }
        if(age==FIGHT||!boss.isAlive()&&age>40){
            report(id,age/20);
            check(moves.size()>=3,id+" uses at least three moves "+moves);check(hurts>=1,id+" lands blows ("+hurts+")");
            command(c,"gamemode creative");command(c,"kill @e[type=aetheria:forest_beast]");command(c,"kill @e[type=item]");next();
        }
    }

    /** A 31x31 glass tank seven deep, filled with water; the player on its rim, the Leviathan in it. */
    private void leviathan(MinecraftClient c){
        if(age==1){reset();command(c,"gamemode creative");command(c,"kill @e[type=!player]");command(c,"tp @s 0.5 -50 0.5");
            command(c,"fill -16 -63 -16 16 -55 16 minecraft:glass hollow");command(c,"fill -15 -55 -15 15 -55 15 minecraft:air");command(c,"fill -15 -62 -15 15 -56 15 minecraft:water");}
        if(age==30)command(c,"tp @s 0.5 -54 16.5 180 30");
        if(age==40)command(c,"summon aetheria:abyssal_leviathan 0.5 -60 0.5 {PersistenceRequired:1b}");
        if(age==50){command(c,"gamemode survival");gear(c);lastHp=c.player.getHealth();}
        if(age==60){boss=c.world.getEntitiesByClass(LeviathanEntity.class,c.player.getBoundingBox().expand(48),b->b.isAlive()).stream().findFirst().orElse(null);check(boss!=null,"the Leviathan rises");}
        if(boss==null){if(age>60)next();return;}
        if(boss.isAlive()&&age<FIGHT){
            watch(c,"leviathan",((LeviathanEntity)boss).attack());
            c.player.lookAt(net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES,boss.getBoundingBox().getCenter());
            if(age%12==0&&c.player.distanceTo(boss)<5)c.interactionManager.attackEntity(c.player,boss);
            // Its phases come from its health (520): set under two thirds, then under one third, so each phase is seen.
            if(age==600)command(c,"data merge entity @e[type=aetheria:abyssal_leviathan,limit=1] {Health:330f}");
            if(age==1100)command(c,"data merge entity @e[type=aetheria:abyssal_leviathan,limit=1] {Health:160f}");
            // Its charge is for prey in the water: from the second phase on the player swims in the tank.
            if(age==700){command(c,"effect give @s water_breathing 100000 0 true");command(c,"tp @s 0.5 -59 9.5 180 0");}
        }
        if(age==FIGHT||!boss.isAlive()&&age>60){
            report("leviathan",age/20);
            check(moves.size()>=3,"the Leviathan uses all three moves "+moves);
            command(c,"gamemode creative");command(c,"kill @e[type=aetheria:abyssal_leviathan]");next();
        }
    }
}

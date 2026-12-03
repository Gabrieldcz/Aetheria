package com.aetheria.character;

import com.aetheria.Aetheria;
import com.aetheria.entity.ModEntities;
import com.aetheria.entity.RootStalkerEntity;
import com.aetheria.lair.BeastBossEntity;
import com.aetheria.lair.BeastLairs;
import com.aetheria.util.StrikeBeat;
import com.aetheria.wildlife.AetherCreatureEntity;
import com.aetheria.wildlife.CreatureCatalog;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.HuskEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleSupplier;

/**
 * {@code /behaviourqa strikeshow <species> <blow> <gather|hit>}: one creature set in front of a dummy at the edge of
 * its reach, seen from the side, with the game frozen on a chosen frame of a chosen blow: the end of the anticipation
 * or the contact tick. The isolated QA photographs every blow of every species this way and the frames are laid out
 * in contact sheets (tools/renascimento_strike_sheet.py), so that a blow that does not read as a blow, or a mouth
 * that stops short of its prey, is seen by eye. {@code /behaviourqa strikeshow off} thaws the game and clears up.
 *
 * <p>The creatures outside the catalogue are shown the same way: {@code stalker} (the Root Stalker's bite, blow 0)
 * and the den beasts {@code minotaur}, {@code naja}, {@code bellringer} and {@code abyss}, whose blow is the number of
 * one of their attacks that lands on a fixed tick ({@link #BEAST_HITS}).
 */
final class StrikeShow {
    private static final int FLOOR=109;
    /** The tick each den beast's attack lands on, by kind and attack number (lair/BeastBossEntity); 0 for one that is no single blow. */
    private static final int[][] BEAST_HITS={{0,0,14,16},{0,0,12,16},{0,18,14,0},{0,0,14,0}};
    private static UUID viewer;private static MobEntity mob;private static HuskEntity dummy;private static int wait=-1,frame,tries;
    /** Starts the blow (false while it cannot be started yet) and tells how many ticks into it the creature is. */
    private static BooleanSupplier start;private static DoubleSupplier clock;

    static LiteralArgumentBuilder<ServerCommandSource> command(){
        return CommandManager.literal("strikeshow")
            .then(CommandManager.literal("off").executes(c->{clear(c.getSource().getServer());return 1;}))
            .then(CommandManager.argument("species",StringArgumentType.word()).then(CommandManager.argument("blow",IntegerArgumentType.integer(0,9)).then(CommandManager.argument("frame",StringArgumentType.word())
                .executes(c->show(c.getSource().getPlayerOrThrow(),StringArgumentType.getString(c,"species"),IntegerArgumentType.getInteger(c,"blow"),StringArgumentType.getString(c,"frame"))))));
    }
    private static void clear(MinecraftServer server){
        server.getTickManager().setFrozen(false);
        if(mob!=null)mob.discard();if(dummy!=null)dummy.discard();mob=null;dummy=null;wait=-1;
    }
    private static int show(ServerPlayerEntity p,String id,int which,String phase){
        var server=p.getServer();clear(server);
        if(id.equals("stalker")||java.util.Arrays.asList(BeastBossEntity.KINDS).contains(id))return other(p,id,which,phase);
        var type=CreatureCatalog.TYPES.get(id);var spec=CreatureCatalog.BY_ID.get(id);
        if(type==null){Aetheria.LOGGER.error("[ElementalQA] FAIL strikeshow: no species {}",id);return 0;}
        var w=p.getServerWorld();var e=type.create(w);if(e==null)return 0;
        // Wings and fins meet their prey at the height of its chest, as they do in a fight; legs stand on the ground.
        double y=FLOOR+1+(spec.flying()||spec.aquatic()?Math.max(.2,1.1-spec.height()/2):0),z=8.5;
        e.refreshPositionAndAngles(.5,y,z,-90,0);e.initialize(w,w.getLocalDifficulty(e.getBlockPos()),SpawnReason.COMMAND,null);
        e.setAiDisabled(true);e.setPersistent();e.setSilent(true);e.setNoGravity(true);e.addCommandTag("elementalqa");
        e.refreshPositionAndAngles(.5,y,z,-90,0);e.setBodyYaw(-90);e.setHeadYaw(-90);
        var ecology=e.ecology();double reach=ecology.reach()>0?ecology.reach():.83;
        if(!stage(p,e,spec.width(),spec.height(),reach,false))return 0;
        int blows=ecology.blows().size(),blow=Math.floorMod(which,blows);
        // The blow is started on the first tick that gives the one asked for (see AetherCreatureEntity.blow).
        start=()->e.qaStrike(blow);clock=()->e.actionAge(0);
        frame(phase,ecology.windup());
        Aetheria.LOGGER.info("[ElementalQA] STRIKESHOW {} blow={} ({}) frame={} tick={} reach={} lunge={}",id,blow,ecology.blows().get(blow),phase,frame,reach,ecology.lunge());
        return 1;
    }
    /** The Root Stalker and the den beasts: not in the catalogue, each with its own clock for the blow. */
    private static int other(ServerPlayerEntity p,String id,int which,String phase){
        var w=p.getServerWorld();MobEntity e;double reach;int windup;
        if(id.equals("stalker")){
            var stalker=ModEntities.ROOT_STALKER.create(w);if(stalker==null)return 0;
            e=stalker;reach=.6;windup=RootStalkerEntity.BITE_WINDUP;start=()->{stalker.qaBite();return true;};clock=()->stalker.biteTicks(0);
        }else{
            int kind=java.util.Arrays.asList(BeastBossEntity.KINDS).indexOf(id),attack=Math.clamp(which,1,3);
            if(BEAST_HITS[kind][attack]==0){Aetheria.LOGGER.error("[ElementalQA] FAIL strikeshow: {} attack {} is no single blow",id,attack);return 0;}
            var beast=BeastLairs.BEAST.create(w);if(beast==null)return 0;
            beast.setup(kind,BlockPos.ofFloored(.5,FLOOR+1,8.5),0);
            e=beast;reach=2.2;windup=BEAST_HITS[kind][attack];start=()->{beast.qaShow(attack);return true;};clock=()->beast.attackTicks(0);
        }
        e.refreshPositionAndAngles(.5,FLOOR+1,8.5,-90,0);e.setAiDisabled(true);e.setPersistent();e.setSilent(true);e.addCommandTag("elementalqa");e.setBodyYaw(-90);e.setHeadYaw(-90);
        // The den beasts carry their weapon in the right hand: they are seen from that side.
        if(!stage(p,e,e.getWidth(),e.getHeight(),reach,e instanceof BeastBossEntity))return 0;
        frame(phase,windup);
        Aetheria.LOGGER.info("[ElementalQA] STRIKESHOW {} blow={} frame={} tick={} reach={}",id,which,phase,frame,reach);
        return 1;
    }
    /** Puts the creature and a dummy at the edge of its reach into the world, and the viewer to the side of both. */
    private static boolean stage(ServerPlayerEntity p,MobEntity e,double width,double height,double reach,boolean rightSide){
        var w=p.getServerWorld();double z=e.getZ(),edge=width/2+.3+reach-.15;
        var husk=EntityType.HUSK.create(w);if(husk==null)return false;
        husk.refreshPositionAndAngles(.5+edge,FLOOR+1,z,90,0);husk.setAiDisabled(true);husk.setPersistent();husk.setSilent(true);husk.setBodyYaw(90);husk.setHeadYaw(90);husk.addCommandTag("elementalqa");
        w.spawnEntity(e);w.spawnEntity(husk);mob=e;dummy=husk;viewer=p.getUuid();
        // From the side, far enough to hold the creature, its reach and the dummy.
        double span=Math.max(width+reach+2.2,height+.8),back=Math.max(3.4,span*1.25),midX=.5+edge*.5,midY=FLOOR+1+Math.max(1,height*.5);
        double eye=FLOOR+1+p.getStandingEyeHeight();float pitch=(float)Math.toDegrees(Math.atan2(eye-midY,back));
        if(rightSide)p.networkHandler.requestTeleport(midX,FLOOR+1,z+back,180,pitch);else p.networkHandler.requestTeleport(midX,FLOOR+1,z-back,0,pitch);
        return true;
    }
    /** The tick to freeze on: the end of the anticipation, or the tick the damage falls on. */
    private static void frame(String phase,int windup){
        frame=phase.equals("gather")?Math.max(1,(int)Math.floor(windup-StrikeBeat.throwTicks(windup))-1):windup;wait=8;tries=0;
    }
    /** Starts the chosen blow once the clients have the creature, then freezes the game on the chosen tick of it. */
    static void tick(MinecraftServer server){
        if(wait<0||mob==null)return;
        if(wait>0){if(wait>1)wait--;else if(start.getAsBoolean())wait=0;else if(++tries>200){Aetheria.LOGGER.error("[ElementalQA] FAIL strikeshow: the blow could not be started");wait=-1;}return;}
        if(clock.getAsDouble()>=frame){server.getTickManager().setFrozen(true);wait=-1;}
    }
    private StrikeShow(){}
}

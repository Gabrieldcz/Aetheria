package com.aetheria.character;

import com.aetheria.Aetheria;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.registry.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

/**
 * {@code /behaviourqa bossgallery <id> <front|three|side|back> <move> <tick>}: one boss standing still in daylight at
 * the middle of the QA floor, the viewer set at a distance that holds its whole height, and the game frozen on tick
 * {@code tick} of move {@code move} (0 for the idle stance). The isolated QA (AETHERIA_QA_ONLY=gallery) photographs
 * every rig from four sides and in every move this way, for the model review of front F18.
 * {@code /behaviourqa bossgallery off} thaws the game and clears up.
 */
final class BossGallery {
    private static final int FLOOR=109;
    private static MobEntity mob;private static String shown;private static int wait=-1,move,tick;private static boolean fresh;

    static LiteralArgumentBuilder<ServerCommandSource> command(){
        return CommandManager.literal("bossgallery")
            .then(CommandManager.literal("off").executes(c->{clear(c.getSource().getServer());return 1;}))
            .then(CommandManager.argument("id",StringArgumentType.word()).then(CommandManager.argument("view",StringArgumentType.word())
                .then(CommandManager.argument("move",IntegerArgumentType.integer(0,20)).then(CommandManager.argument("tick",IntegerArgumentType.integer(0,400))
                .executes(c->show(c.getSource().getPlayerOrThrow(),StringArgumentType.getString(c,"id"),StringArgumentType.getString(c,"view"),
                    IntegerArgumentType.getInteger(c,"move"),IntegerArgumentType.getInteger(c,"tick")))))));
    }
    private static void clear(MinecraftServer server){
        server.getTickManager().setFrozen(false);
        if(mob!=null)mob.discard();mob=null;shown=null;wait=-1;
    }
    private static int show(ServerPlayerEntity p,String id,String view,int m,int t){
        var server=p.getServer();server.getTickManager().setFrozen(false);
        var w=p.getServerWorld();
        if(mob==null||!mob.isAlive()||!id.equals(shown)){
            if(mob!=null)mob.discard();
            // The lair beasts share one entity: beast_<kind> picks the kind (minotaur, naja, bellringer, abyss).
            int beast=id.startsWith("beast_")?java.util.List.of(com.aetheria.lair.BeastBossEntity.KINDS).indexOf(id.substring(6)):-1;
            var type=beast>=0?com.aetheria.lair.BeastLairs.BEAST:Registries.ENTITY_TYPE.getOrEmpty(Identifier.of("aetheria",id)).orElse(null);
            if(type==null||!(type.create(w) instanceof MobEntity e)){Aetheria.LOGGER.error("[ElementalQA] FAIL bossgallery: no boss {}",id);return 0;}
            if(e instanceof com.aetheria.lair.BeastBossEntity b)b.setup(beast,BlockPos.ORIGIN.up(FLOOR+1),0);
            e.refreshPositionAndAngles(.5,FLOOR+1,.5,180,0);e.initialize(w,w.getLocalDifficulty(e.getBlockPos()),SpawnReason.COMMAND,null);
            e.setAiDisabled(true);e.setPersistent();e.setSilent(true);e.addCommandTag("elementalqa");e.addCommandTag("bossgallery");
            w.spawnEntity(e);mob=e;shown=id;fresh=true;
        }
        // The boss faces north (yaw 180); the viewer walks round it.
        mob.refreshPositionAndAngles(.5,FLOOR+1,.5,180,0);mob.setBodyYaw(180);mob.setHeadYaw(180);mob.setPitch(0);
        // The Leviathan's body runs some 30 blocks past its 8-block box: from 12 the camera was inside it and saw only sky.
        double h=mob.getHeight(),wd=mob.getWidth(),back=Math.min(mob instanceof com.aetheria.ocean.LeviathanEntity?30:12,Math.max(4,Math.max(h*1.55,wd*2.2))),midY=FLOOR+1+h*.5;
        double angle=switch(view){case "three"->Math.toRadians(35);case "side"->Math.toRadians(90);case "back"->Math.PI;default->0;};
        double x=.5-Math.sin(angle)*back,z=.5-Math.cos(angle)*back;
        double eye=FLOOR+1+p.getStandingEyeHeight();float pitch=(float)Math.toDegrees(Math.atan2(eye-midY,back));
        float yaw=(float)Math.toDegrees(Math.atan2(-(.5-x),.5-z));
        // Flying, so that a view farther out than the arena's floor holds still instead of falling into the void.
        if(p.getAbilities().allowFlying&&!p.getAbilities().flying){p.getAbilities().flying=true;p.sendAbilitiesUpdate();}
        p.setVelocity(net.minecraft.util.math.Vec3d.ZERO);
        p.networkHandler.requestTeleport(x,FLOOR+1,z,yaw,pitch);
        // A boss just spawned turns on the client for a while: give the first view of each one more time.
        move=m;tick=t;wait=fresh?40:16;fresh=false;
        Aetheria.LOGGER.info("[ElementalQA] BOSSGALLERY {} view={} move={} tick={} height={} width={}",id,view,m,t,String.format(java.util.Locale.ROOT,"%.2f",h),String.format(java.util.Locale.ROOT,"%.2f",wd));
        return 1;
    }
    /**
     * The renderers crossfade 7 ticks into a new move (client/model/PoseTransitions): the move is set LEAD ticks before
     * the freeze, that many ticks short, so the blend is over and the frame is the one asked for. Set the tick before
     * the freeze, the first frame of every move still showed the stance it came from.
     */
    private static final int LEAD=9;
    /** Waits for the clients to have the boss, sets the pose, then freezes the game once it has played out to the frame. */
    static void tick(MinecraftServer server){
        if(wait<0||mob==null)return;
        // The body turns toward the head a few degrees a tick: hold all three on the north until the freeze.
        mob.setYaw(180);mob.setBodyYaw(180);mob.setHeadYaw(180);mob.prevBodyYaw=180;mob.prevHeadYaw=180;mob.prevYaw=180;
        if(--wait==LEAD+1&&mob instanceof com.aetheria.util.GalleryPose b)b.qaPose(move,move==0?0:tick-LEAD);
        if(wait==0){server.getTickManager().setFrozen(true);wait=-1;}
    }
    private BossGallery(){}
}

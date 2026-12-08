package com.aetheria.ocean;

import com.aetheria.Aetheria;
import com.aetheria.puzzle.PressureBalance;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.block.Blocks;
import net.minecraft.block.SeaPickleBlock;
import net.minecraft.command.argument.BlockPosArgumentType;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

/**
 * F10 server QA, no client needed: `/aetheria puzzleqa pressure <pos>` and `/aetheria puzzleqa tide <pos>` find the
 * Pressure Gate or the tide altar near pos and solve it the way a player would, from what the world shows (the lantern
 * marks and the water in the tanks; the sea pickles on the seals), pressing the blocks with a stand-in player.
 * Each logs `[PuzzleQA] ... =PASS` or a FAIL with the reason.
 */
public final class PuzzleQa {
    static void init(){
        CommandRegistrationCallback.EVENT.register((d,r,e)->d.register(literal("aetheria").requires(s->s.hasPermissionLevel(2)).then(literal("puzzleqa")
            .then(literal("pressure").then(argument("pos",BlockPosArgumentType.blockPos()).executes(c->pressure(c.getSource().getWorld(),BlockPosArgumentType.getLoadedBlockPos(c,"pos")))))
            .then(literal("tide").then(argument("pos",BlockPosArgumentType.blockPos()).executes(c->tide(c.getSource().getWorld(),BlockPosArgumentType.getLoadedBlockPos(c,"pos")))))
            .then(literal("tidefight").then(argument("pos",BlockPosArgumentType.blockPos()).executes(c->tideFight(c.getSource().getWorld(),BlockPosArgumentType.getLoadedBlockPos(c,"pos")))))
            .then(literal("tiderematch").then(argument("pos",BlockPosArgumentType.blockPos()).executes(c->tideRematch(c.getSource().getWorld(),BlockPosArgumentType.getLoadedBlockPos(c,"pos"))))))));
    }
    private static void use(ServerWorld w,BlockPos at){
        var p=FakePlayer.get(w);p.refreshPositionAndAngles(at.getX()+.5,at.getY()+1,at.getZ()-1.5,0,0);
        w.getBlockState(at).onUse(w,p,new BlockHitResult(Vec3d.ofCenter(at),Direction.UP,at,false));
    }
    private static int fail(String what){Aetheria.LOGGER.info("[PuzzleQA] FAIL {}",what);return 0;}
    /** The level a tank shows: how many water blocks stand in its middle column. */
    private static int water(ServerWorld w,PressureGateBlockEntity g,int side){int n=0;for(int y=1;y<=PressureBalance.TOP;y++)if(w.getBlockState(g.at(side==0?-6:6,y,0)).isOf(Blocks.WATER))n++;return n;}
    /** The height a side is marked at, read from both pillars beside its tank (they must agree). */
    private static int mark(ServerWorld w,PressureGateBlockEntity g,int side){
        int found=-1;
        for(int y=1;y<=PressureBalance.TOP;y++){boolean a=w.getBlockState(g.markAt(side,0,y)).isOf(Blocks.SEA_LANTERN),b=w.getBlockState(g.markAt(side,1,y)).isOf(Blocks.SEA_LANTERN);
            if(a!=b)return -2;if(a)found=y;}
        return found;
    }
    private static int pressure(ServerWorld w,BlockPos near){
        var g=PressureGateBlockEntity.near(w,near);if(g==null)return fail("pressure: no gate core near "+near.toShortString());
        PressureGateBlockEntity.tick(w,g.getPos(),g.getCachedState(),g);
        
        int[] seen={mark(w,g,0),mark(w,g,1)};
        if(seen[0]<1||seen[1]<1)return fail("pressure: lantern marks missing "+seen[0]+","+seen[1]);
        if(!w.getBlockState(g.at(0,2,4)).isOf(Blocks.WAXED_OXIDIZED_COPPER_GRATE))return fail("pressure: grate missing before the stairway");
        for(int side=0;side<2;side++)for(int dz=-1;dz<=1;dz++)for(int y=1;y<=3;y++)if(!w.getBlockState(g.at(side==0?-7:7,y,dz)).isOf(Blocks.GLASS))return fail("pressure: side doorway not glazed at "+g.at(side==0?-7:7,y,dz).toShortString());
        BlockPos left=g.at(-3,1,0),right=g.at(3,1,0),drain=g.at(0,1,2);
        // Wander first: a few turns, then the drain must empty both tanks and nothing may be locked.
        use(w,left);use(w,left);use(w,right);
        int[] wandered={water(w,g,0),water(w,g,1)};
        use(w,drain);
        if(water(w,g,0)!=0||water(w,g,1)!=0)return fail("pressure: drain left water "+water(w,g,0)+","+water(w,g,1));
        int[] plan=PressureBalance.solve(new int[]{0,0},seen);
        for(int i=0;i<plan[0];i++)use(w,left);
        for(int i=0;i<plan[1];i++)use(w,right);
        boolean grate=false;for(int dx=-1;dx<=1;dx++)for(int y=1;y<=3;y++)grate|=w.getBlockState(g.at(dx,y,4)).isOf(Blocks.WAXED_OXIDIZED_COPPER_GRATE);
        if(!g.isOpen()||grate)return fail("pressure: gate still shut, levels "+water(w,g,0)+","+water(w,g,1)+" marks "+seen[0]+","+seen[1]);
        use(w,drain);
        if(!g.isOpen())return fail("pressure: drain closed an open gate");
        Aetheria.LOGGER.info("[PuzzleQA] pressure=PASS marks={},{} wandered={},{} plan={}+{} core={}",seen[0],seen[1],wandered[0],wandered[1],plan[0],plan[1],g.getPos().toShortString());
        return 1;
    }
    private static int tide(ServerWorld w,BlockPos near){
        var altar=TideAltarBlockEntity.near(w,near);if(altar==null)return fail("tide: no altar near "+near.toShortString());
        altar.ensureMarks();
        BlockPos[] byMarks=new BlockPos[4];
        for(var off:new int[][]{{-22,1,9},{22,1,9},{0,1,49}}){var s=altar.at(off[0],off[1],off[2]);var top=w.getBlockState(s.up());
            if(!top.isOf(Blocks.SEA_PICKLE))return fail("tide: no lights on seal "+s.toShortString());byMarks[top.get(SeaPickleBlock.PICKLES)]=s;}
        if(byMarks[1]==null||byMarks[2]==null||byMarks[3]==null)return fail("tide: lights are not one, two and three");
        use(w,byMarks[3]);if(altar.seals()!=0)return fail("tide: the three-light seal was accepted first");
        use(w,byMarks[1]);if(Integer.bitCount(altar.seals())!=1)return fail("tide: the one-light seal was refused");
        use(w,byMarks[3]);if(altar.seals()!=0)return fail("tide: a skipped seal was accepted (a wrong seal must put all out)");
        use(w,byMarks[1]);use(w,byMarks[2]);use(w,byMarks[3]);
        if(altar.seals()!=7)return fail("tide: seals "+altar.seals()+" after the right order");
        Aetheria.LOGGER.info("[PuzzleQA] tide=PASS failures={} altar={}",altar.failures(),altar.getPos().toShortString());
        return 1;
    }
    /** QA, after `tide`: wakes the Leviathan with the seals lit, fells it, and checks the altar rests (the quest's once). */
    private static int tideFight(ServerWorld w,BlockPos near){
        var altar=TideAltarBlockEntity.near(w,near);if(altar==null)return fail("tidefight: no altar");
        if(altar.seals()!=7)return fail("tidefight: seals "+altar.seals()+" (run tide first)");
        altar.awaken(net.fabricmc.fabric.api.entity.FakePlayer.get(w));
        var id=altar.boss();if(id==null||!(w.getEntity(id) instanceof LeviathanEntity boss))return fail("tidefight: no Leviathan woke");
        // It takes at most 12% of its health a blow, so it is struck blow after blow as players would.
        var fake=net.fabricmc.fabric.api.entity.FakePlayer.get(w);int blows=0;
        while(boss.isAlive()&&blows<40){boss.timeUntilRegen=0;boss.damage(w.getDamageSources().playerAttack(fake),Float.MAX_VALUE);blows++;}
        if(boss.isAlive())return fail("tidefight: still alive after "+blows+" blows");
        if(!altar.completed()||altar.boss()!=null)return fail("tidefight: altar did not rest after the Leviathan fell");
        long wait=altar.rematchAt()-w.getTime();
        if(wait<23000||wait>24000)return fail("tidefight: rematch in "+wait+" ticks, not a day");
        Aetheria.LOGGER.info("[PuzzleQA] tidefight=PASS blows={} resting={} ticks",blows,wait);
        return 1;
    }
    /** QA, a day after `tidefight`: the seals are out, the order lights again and the Leviathan wakes again. */
    private static int tideRematch(ServerWorld w,BlockPos near){
        var altar=TideAltarBlockEntity.near(w,near);if(altar==null)return fail("tiderematch: no altar");
        if(altar.completed())return fail("tiderematch: still resting, "+(altar.rematchAt()-w.getTime())+" ticks left");
        if(altar.seals()!=0)return fail("tiderematch: seals did not go out ("+altar.seals()+")");
        if(tide(w,near)!=1)return fail("tiderematch: the order did not light again");
        altar.awaken(net.fabricmc.fabric.api.entity.FakePlayer.get(w));
        if(altar.boss()==null||!(w.getEntity(altar.boss()) instanceof LeviathanEntity))return fail("tiderematch: no Leviathan for the rematch");
        Aetheria.LOGGER.info("[PuzzleQA] tiderematch=PASS boss={}",altar.boss());
        return 1;
    }
    private PuzzleQa(){}
}

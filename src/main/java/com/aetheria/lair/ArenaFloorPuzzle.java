package com.aetheria.lair;

import com.aetheria.Aetheria;
import com.aetheria.puzzle.GridLights;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.BulbBlock;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import java.util.UUID;

/** F10: registration of the Minotaur arena's Bull's Floor (hidden core) and its server QA. */
public final class ArenaFloorPuzzle {
    public static final Block CORE=Registry.register(Registries.BLOCK,Identifier.of("aetheria","arena_floor_core"),new ArenaFloorCoreBlock(AbstractBlock.Settings.copy(Blocks.STONE_BRICKS).strength(-1F,3600000F)));
    public static final BlockEntityType<ArenaFloorBlockEntity> CORE_BE=Registry.register(Registries.BLOCK_ENTITY_TYPE,Identifier.of("aetheria","arena_floor_core"),BlockEntityType.Builder.create(ArenaFloorBlockEntity::new,CORE).build(null));

    static void init(){
        Registry.register(Registries.ITEM,Identifier.of("aetheria","arena_floor_core"),new BlockItem(CORE,new Item.Settings()));
        net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT.register((d,r,e)->d.register(net.minecraft.server.command.CommandManager.literal("aetheria").requires(s->s.hasPermissionLevel(2))
            .then(net.minecraft.server.command.CommandManager.literal("puzzleqa").then(net.minecraft.server.command.CommandManager.literal("arena")
                .then(net.minecraft.server.command.CommandManager.argument("pos",net.minecraft.command.argument.BlockPosArgumentType.blockPos())
                    .executes(c->qa(c.getSource(),net.minecraft.command.argument.BlockPosArgumentType.getLoadedBlockPos(c,"pos"))))))));
    }
    private static int say(ServerCommandSource src,String out){Aetheria.LOGGER.info("[PuzzleQA] {}",out);src.sendFeedback(()->Text.literal(out),false);return out.contains("FAIL")?0:1;}
    private static int read(net.minecraft.server.world.ServerWorld w,ArenaFloorBlockEntity c){
        int lit=0;for(int i=0;i<GridLights.STONES;i++){var st=w.getBlockState(c.stone(i));if(!st.isOf(Blocks.WAXED_COPPER_BULB))return -1;if(st.get(BulbBlock.LIT))lit|=1<<i;}return lit;
    }
    /** QA: reads the bulbs like a player, steps on one and checks it turned with its neighbours, then steps the way home. */
    private static int qa(ServerCommandSource src,BlockPos near){
        var w=src.getWorld();var c=ArenaFloorBlockEntity.near(w,near);if(c==null)return say(src,"arena=FAIL no core");
        c.showNow(w);int start=read(w,c);
        if(start<0)return say(src,"arena=FAIL a stone is not a copper bulb");
        if(GridLights.solved(start))return say(src,"arena=FAIL floor starts lit");
        var who=UUID.randomUUID();
        c.stepOn(who,4);int after=read(w,c);
        if((after^start)!=GridLights.pattern(4))return say(src,"arena=FAIL the middle stone turned "+Integer.toBinaryString(after^start));
        int plan=GridLights.solve(after);
        for(int i=0;i<GridLights.STONES;i++)if((plan>>i&1)!=0)c.stepOn(who,i);
        int end=read(w,c);
        if(!GridLights.solved(end)||!c.solved())return say(src,"arena=FAIL not lit after the plan "+Integer.toBinaryString(plan));
        return say(src,"arena=PASS start="+Integer.toBinaryString(start)+" plan="+Integer.toBinaryString(plan)+" core="+c.getPos().toShortString());
    }
    private ArenaFloorPuzzle(){}
}

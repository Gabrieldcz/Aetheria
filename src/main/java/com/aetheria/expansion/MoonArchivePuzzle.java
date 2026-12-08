package com.aetheria.expansion;

import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

/** F10: registration of the Lunar Archive's ring of moons (tiles, hidden core) and its server QA command. */
public final class MoonArchivePuzzle {
    public static final Block TILE=block("moon_tile",new MoonTileBlock(AbstractBlock.Settings.copy(Blocks.CALCITE).luminance(s->2+s.get(MoonTileBlock.PHASE)*3)));
    public static final Block CORE=block("moon_core",new MoonCoreBlock(AbstractBlock.Settings.copy(Blocks.REINFORCED_DEEPSLATE)));
    public static final BlockEntityType<MoonRingBlockEntity> RING=Registry.register(Registries.BLOCK_ENTITY_TYPE,Identifier.of("aetheria","moon_core"),BlockEntityType.Builder.create(MoonRingBlockEntity::new,CORE).build(null));
    private static Block block(String id,Block b){Registry.register(Registries.BLOCK,Identifier.of("aetheria",id),b);Registry.register(Registries.ITEM,Identifier.of("aetheria",id),new BlockItem(b,new Item.Settings()));return b;}
    public static void init(){
        // Server QA (tools/f10_puzzle_qa.py): read the phases from the tiles like a player and fill the ring with a stand-in.
        net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT.register((d,r,e)->d.register(net.minecraft.server.command.CommandManager.literal("aetheria").requires(x->x.hasPermissionLevel(2))
            .then(net.minecraft.server.command.CommandManager.literal("puzzleqa").then(net.minecraft.server.command.CommandManager.literal("moon")
                .then(net.minecraft.server.command.CommandManager.argument("pos",net.minecraft.command.argument.BlockPosArgumentType.blockPos())
                    .executes(x->qa(x.getSource().getWorld(),net.minecraft.command.argument.BlockPosArgumentType.getLoadedBlockPos(x,"pos"))))))));
    }
    private static int qa(net.minecraft.server.world.ServerWorld w,net.minecraft.util.math.BlockPos near){
        var r=MoonRingBlockEntity.near(w,near);if(r==null){com.aetheria.Aetheria.LOGGER.info("[PuzzleQA] FAIL moon: no ring near {}",near.toShortString());return 0;}
        MoonRingBlockEntity.tick(w,r.getPos(),r.getCachedState(),r);
        int[] seen=new int[com.aetheria.puzzle.MoonRing.TILES];
        for(int i=0;i<seen.length;i++){var st=w.getBlockState(r.tile(i));if(!st.isOf(TILE)){com.aetheria.Aetheria.LOGGER.info("[PuzzleQA] FAIL moon: tile {} missing at {}",i,r.tile(i).toShortString());return 0;}seen[i]=st.get(MoonTileBlock.PHASE);}
        if(com.aetheria.puzzle.MoonRing.solved(seen)){com.aetheria.Aetheria.LOGGER.info("[PuzzleQA] FAIL moon: ring starts full");return 0;}
        var fake=net.fabricmc.fabric.api.entity.FakePlayer.get(w);
        java.util.function.IntConsumer use=i->{var b=r.tile(i);w.getBlockState(b).onUse(w,fake,new net.minecraft.util.hit.BlockHitResult(net.minecraft.util.math.Vec3d.ofCenter(b),net.minecraft.util.math.Direction.UP,b,false));};
        // A few wrong touches first, then the fewest touches from what the tiles show now.
        use.accept(0);use.accept(2);
        int[] now=new int[seen.length];for(int i=0;i<now.length;i++)now[i]=w.getBlockState(r.tile(i)).get(MoonTileBlock.PHASE);
        int[] plan=com.aetheria.puzzle.MoonRing.solve(now);
        for(int i=0;i<plan.length;i++)for(int k=0;k<plan[i];k++)use.accept(i);
        boolean full=true;for(int i=0;i<seen.length;i++)full&=w.getBlockState(r.tile(i)).get(MoonTileBlock.PHASE)==com.aetheria.puzzle.MoonRing.FULL;
        if(!full||!r.solved()){com.aetheria.Aetheria.LOGGER.info("[PuzzleQA] FAIL moon: not full after the plan {}",java.util.Arrays.toString(plan));return 0;}
        com.aetheria.Aetheria.LOGGER.info("[PuzzleQA] moon=PASS start={} plan={} core={}",java.util.Arrays.toString(seen),java.util.Arrays.toString(plan),r.getPos().toShortString());
        return 1;
    }
    private MoonArchivePuzzle(){}
}

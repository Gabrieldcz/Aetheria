package com.aetheria.lair;

import com.aetheria.Aetheria;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.CandleBlock;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import java.util.ArrayList;
import java.util.Arrays;

/** F10: registration of the Bell Hall's puzzles (hidden core, the candles and small bells it answers) and their server QA. */
public final class CryptBellsPuzzle {
    public static final Block CORE=Registry.register(Registries.BLOCK,Identifier.of("aetheria","crypt_bell_core"),new CryptBellCoreBlock(AbstractBlock.Settings.copy(Blocks.POLISHED_BLACKSTONE).strength(-1F,3600000F)));
    public static final BlockEntityType<CryptBellsBlockEntity> CORE_BE=Registry.register(Registries.BLOCK_ENTITY_TYPE,Identifier.of("aetheria","crypt_bell_core"),BlockEntityType.Builder.create(CryptBellsBlockEntity::new,CORE).build(null));

    static void init(){
        Registry.register(Registries.ITEM,Identifier.of("aetheria","crypt_bell_core"),new BlockItem(CORE,new Item.Settings()));
        UseBlockCallback.EVENT.register((player,world,hand,hit)->{
            if(world.isClient||!(world instanceof ServerWorld w)||!(player instanceof ServerPlayerEntity p)||player.isSpectator())return ActionResult.PASS;
            var st=w.getBlockState(hit.getBlockPos());boolean bell=st.isOf(Blocks.BELL),candle=st.isOf(Blocks.CANDLE);
            if(!bell&&!candle)return ActionResult.PASS;
            var core=CryptBellsBlockEntity.near(w,hit.getBlockPos());if(core==null)return ActionResult.PASS;
            if(bell){int i=core.bellOf(hit.getBlockPos());if(i<0)return ActionResult.PASS;if(hand==Hand.MAIN_HAND)core.ring(p,i,p.isSneaking());return ActionResult.SUCCESS;}
            int i=core.tombOf(hit.getBlockPos());if(i<0)return ActionResult.PASS;if(hand==Hand.MAIN_HAND)core.light(p,i);return ActionResult.SUCCESS;
        });
        net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT.register((d,r,e)->d.register(net.minecraft.server.command.CommandManager.literal("aetheria").requires(s->s.hasPermissionLevel(2))
            .then(net.minecraft.server.command.CommandManager.literal("puzzleqa").then(net.minecraft.server.command.CommandManager.literal("crypt")
                .then(net.minecraft.server.command.CommandManager.literal("listen").then(net.minecraft.server.command.CommandManager.argument("pos",net.minecraft.command.argument.BlockPosArgumentType.blockPos())
                    .executes(c->listen(c.getSource(),net.minecraft.command.argument.BlockPosArgumentType.getLoadedBlockPos(c,"pos")))))
                .then(net.minecraft.server.command.CommandManager.literal("count").then(net.minecraft.server.command.CommandManager.argument("pos",net.minecraft.command.argument.BlockPosArgumentType.blockPos())
                    .executes(c->count(c.getSource(),net.minecraft.command.argument.BlockPosArgumentType.getLoadedBlockPos(c,"pos")))))
                .then(net.minecraft.server.command.CommandManager.literal("scale").then(net.minecraft.server.command.CommandManager.argument("pos",net.minecraft.command.argument.BlockPosArgumentType.blockPos())
                    .executes(c->scale(c.getSource(),net.minecraft.command.argument.BlockPosArgumentType.getLoadedBlockPos(c,"pos")))))))));
    }
    private static int say(ServerCommandSource src,String out){Aetheria.LOGGER.info("[PuzzleQA] {}",out);src.sendFeedback(()->Text.literal(out),false);return out.contains("FAIL")?0:1;}
    /** QA, step 1: the core deals its candles, then the great bell starts tolling (counted by the core as it sounds). */
    private static int listen(ServerCommandSource src,BlockPos near){
        var w=src.getWorld();var c=CryptBellsBlockEntity.near(w,near);if(c==null)return say(src,"crypt=FAIL no core");
        c.dealNow(w);
        c.toll(w);return say(src,"crypt listen core="+c.getPos().toShortString()+" facing="+c.getCachedState().get(net.minecraft.state.property.Properties.HORIZONTAL_FACING));
    }
    /** QA, step 2: with the tolls counted, read the candles on the tombs, light a wrong tomb, then the right one. */
    private static int count(ServerCommandSource src,BlockPos near){
        var w=src.getWorld();var c=CryptBellsBlockEntity.near(w,near);if(c==null)return say(src,"crypt=FAIL no core");
        int heard=c.heard();int[] seen=new int[4];
        for(int i=0;i<4;i++){var st=w.getBlockState(c.tomb(i));if(!st.isOf(Blocks.CANDLE))return say(src,"count=FAIL no candle at tomb "+i+" "+c.tomb(i).toShortString());
            if(st.get(CandleBlock.LIT))return say(src,"count=FAIL tomb "+i+" starts lit");seen[i]=st.get(CandleBlock.CANDLES);}
        int right=-1,wrong=-1;for(int i=0;i<4;i++){if(seen[i]==heard)right=i;else if(wrong<0)wrong=i;}
        if(heard<1||right<0)return say(src,"count=FAIL heard "+heard+" candles "+Arrays.toString(seen));
        var fake=net.fabricmc.fabric.api.entity.FakePlayer.get(w);
        c.light(fake,wrong);
        boolean snuffed=true;for(int i=0;i<4;i++)snuffed&=!w.getBlockState(c.tomb(i)).get(CandleBlock.LIT);
        if(!snuffed||c.tollFailures()!=1||c.tollSolved())return say(src,"count=FAIL wrong tomb "+wrong+" not refused (snuffed="+snuffed+" slips="+c.tollFailures()+")");
        c.light(fake,right);
        if(!c.tollSolved())return say(src,"count=FAIL right tomb "+right+" not accepted");
        return say(src,"count=PASS heard="+heard+" candles="+Arrays.toString(seen)+" right="+right+" core="+c.getPos().toShortString());
    }
    /** QA, step 3: crouch-ring every bell to hear it, ring a wrong one, then ring them from the deepest to the highest. */
    private static int scale(ServerCommandSource src,BlockPos near){
        var w=src.getWorld();var c=CryptBellsBlockEntity.near(w,near);if(c==null)return say(src,"crypt=FAIL no core");
        var fake=net.fabricmc.fabric.api.entity.FakePlayer.get(w);int[] heard=new int[4];
        for(int i=0;i<4;i++){if(!w.getBlockState(c.bell(i)).isOf(Blocks.BELL))return say(src,"scale=FAIL no bell "+i+" at "+c.bell(i).toShortString());c.ring(fake,i,true);heard[i]=c.lastSung();}
        if(c.scaleFailures()!=0||c.scaleSolved())return say(src,"scale=FAIL listening counted as ringing");
        var order=new ArrayList<Integer>(java.util.List.of(0,1,2,3));order.sort((a,b)->Integer.compare(heard[a],heard[b]));
        c.ring(fake,order.get(3),false);
        if(c.scaleFailures()!=1)return say(src,"scale=FAIL the highest bell first was not refused");
        for(int b:order)c.ring(fake,b,false);
        if(!c.scaleSolved())return say(src,"scale=FAIL not solved after "+order);
        return say(src,"scale=PASS heard="+Arrays.toString(heard)+" order="+order+" core="+c.getPos().toShortString());
    }
    private CryptBellsPuzzle(){}
}

package com.aetheria.city;

import com.aetheria.Aetheria;
import com.aetheria.puzzle.FoundersRiddle;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.CandleBlock;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.block.entity.SignBlockEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.text.TranslatableTextContent;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import java.util.Arrays;

/** F10: registration of the Founders' Riddle (hidden core, the candles it answers) and its server QA. */
public final class FoundersPuzzle {
    public static final Block CORE=Registry.register(Registries.BLOCK,Identifier.of("aetheria","founders_core"),new FoundersCoreBlock(AbstractBlock.Settings.copy(Blocks.CHISELED_STONE_BRICKS).strength(-1F,3600000F)));
    public static final BlockEntityType<FoundersBlockEntity> CORE_BE=Registry.register(Registries.BLOCK_ENTITY_TYPE,Identifier.of("aetheria","founders_core"),BlockEntityType.Builder.create(FoundersBlockEntity::new,CORE).build(null));

    public static void init(){
        Registry.register(Registries.ITEM,Identifier.of("aetheria","founders_core"),new BlockItem(CORE,new Item.Settings()));
        UseBlockCallback.EVENT.register((player,world,hand,hit)->{
            if(world.isClient||!(world instanceof ServerWorld w)||!(player instanceof ServerPlayerEntity p)||player.isSpectator())return ActionResult.PASS;
            if(!w.getBlockState(hit.getBlockPos()).isOf(Blocks.CANDLE))return ActionResult.PASS;
            var core=FoundersBlockEntity.near(w,hit.getBlockPos());if(core==null)return ActionResult.PASS;
            int i=core.candleOf(hit.getBlockPos());if(i<0)return ActionResult.PASS;
            if(hand==Hand.MAIN_HAND)core.light(p,i);return ActionResult.SUCCESS;
        });
        net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT.register((d,r,e)->d.register(net.minecraft.server.command.CommandManager.literal("aetheria").requires(s->s.hasPermissionLevel(2))
            .then(net.minecraft.server.command.CommandManager.literal("puzzleqa").then(net.minecraft.server.command.CommandManager.literal("founders")
                .then(net.minecraft.server.command.CommandManager.argument("pos",net.minecraft.command.argument.BlockPosArgumentType.blockPos())
                    .executes(c->qa(c.getSource(),net.minecraft.command.argument.BlockPosArgumentType.getLoadedBlockPos(c,"pos"))))))));
    }
    private static int say(ServerCommandSource src,String out){Aetheria.LOGGER.info("[PuzzleQA] {}",out);src.sendFeedback(()->Text.literal(out),false);return out.contains("FAIL")?0:1;}
    /**
     * QA: reads the crafts at the tombs' heads and the order on the sign like a player, lights one candle out of order
     * (all must go out), then lights them in the order read.
     */
    private static int qa(ServerCommandSource src,BlockPos near){
        var w=src.getWorld();var c=FoundersBlockEntity.near(w,near);if(c==null)return say(src,"founders=FAIL no core");
        if(FoundersBlockEntity.craftOf(w.getBlockState(c.head(0)))<0)c.deal(w);
        int[] craftAt=new int[4];
        for(int i=0;i<4;i++){craftAt[i]=FoundersBlockEntity.craftOf(w.getBlockState(c.head(i)));if(craftAt[i]<0)return say(src,"founders=FAIL no craft at tomb "+i+" "+c.head(i).toShortString());
            var st=w.getBlockState(c.candle(i));if(!st.isOf(Blocks.CANDLE)||st.get(CandleBlock.LIT))return say(src,"founders=FAIL candle "+i+" missing or lit");}
        if(!(w.getBlockEntity(c.orderSign()) instanceof SignBlockEntity sign))return say(src,"founders=FAIL no order sign at "+c.orderSign().toShortString());
        int[] read=new int[4];
        for(int k=0;k<4;k++){read[k]=-1;var line=sign.getFrontText().getMessage(k,false);
            if(line.getContent() instanceof TranslatableTextContent t&&t.getArgs().length==2&&t.getArgs()[1] instanceof Text craft&&craft.getContent() instanceof TranslatableTextContent ct)
                for(int x=0;x<4;x++)if(ct.getKey().equals("sign.aetheria.founders.craft."+FoundersBlockEntity.CRAFT_KEYS[x]))read[k]=x;
            if(read[k]<0)return say(src,"founders=FAIL sign line "+k+" unreadable: "+line.getString());}
        int[] plan=new int[4];for(int k=0;k<4;k++)for(int i=0;i<4;i++)if(craftAt[i]==read[k])plan[k]=i;
        var fake=net.fabricmc.fabric.api.entity.FakePlayer.get(w);
        c.light(fake,plan[2]);
        boolean out=true;for(int i=0;i<4;i++)out&=!w.getBlockState(c.candle(i)).get(CandleBlock.LIT);
        if(!out||c.failures()!=1)return say(src,"founders=FAIL a candle out of order was not refused");
        for(int i:plan)c.light(fake,i);
        if(!c.solved())return say(src,"founders=FAIL not solved after "+Arrays.toString(plan));
        return say(src,"founders=PASS crafts="+Arrays.toString(craftAt)+" sign="+Arrays.toString(read)+" plan="+Arrays.toString(plan)+" core="+c.getPos().toShortString());
    }
    private FoundersPuzzle(){}
}

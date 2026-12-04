package com.aetheria.comfort;

import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.CropBlock;
import net.minecraft.block.NetherWartBlock;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.stat.Stats;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.world.World;
import net.minecraft.world.WorldEvents;
import net.minecraft.world.event.GameEvent;

import java.util.ArrayList;

/**
 * Right-clicking a fully grown crop (wheat, carrots, potatoes, beetroot, nether wart, and any crop built on CropBlock)
 * with an empty hand or anything but bone meal harvests it and plants it again at age 0, one seed taken from its own
 * drops (no seed among them: the crop is just harvested). Sneaking keeps the vanilla click. The block's break sound
 * and particles play and the hand swings; protected spots (spawn, claims through the block-break event) are respected.
 */
public final class QuickHarvest {
    public static void init(){UseBlockCallback.EVENT.register(QuickHarvest::use);}

    /** The crop replanted at age 0, or null when this is no fully grown crop. */
    public static BlockState replanted(BlockState s){
        if(s.getBlock() instanceof CropBlock c)return c.isMature(s)?c.withAge(0):null;
        if(s.getBlock() instanceof NetherWartBlock)return s.get(NetherWartBlock.AGE)>=NetherWartBlock.MAX_AGE?s.with(NetherWartBlock.AGE,0):null;
        return null;
    }

    private static ActionResult use(PlayerEntity p,World w,Hand hand,BlockHitResult hit){
        if(hand!=Hand.MAIN_HAND||p.isSneaking()||p.isSpectator()||!p.canModifyBlocks())return ActionResult.PASS;
        var held=p.getStackInHand(hand);if(held.isOf(Items.BONE_MEAL))return ActionResult.PASS;
        var pos=hit.getBlockPos();var s=w.getBlockState(pos);var again=replanted(s);
        if(again==null)return ActionResult.PASS;
        if(!(w instanceof ServerWorld sw)||!(p instanceof ServerPlayerEntity sp))return ActionResult.SUCCESS;
        if(!sp.canModifyAt(sw,pos)||!PlayerBlockBreakEvents.BEFORE.invoker().beforeBlockBreak(sw,sp,pos,s,null))return ActionResult.FAIL;
        var drops=new ArrayList<>(Block.getDroppedStacks(s,sw,pos,null,sp,held));
        var seed=s.getBlock().getPickStack(sw,pos,s);boolean planted=false;
        if(!seed.isEmpty())for(var d:drops)if(d.isOf(seed.getItem())){d.decrement(1);planted=true;break;}
        sw.syncWorldEvent(WorldEvents.BLOCK_BROKEN,pos,Block.getRawIdFromState(s));
        sw.setBlockState(pos,planted?again:Blocks.AIR.getDefaultState(),Block.NOTIFY_ALL);
        sw.emitGameEvent(sp,GameEvent.BLOCK_CHANGE,pos);
        for(ItemStack d:drops)if(!d.isEmpty())Block.dropStack(sw,pos,d);
        sp.incrementStat(Stats.MINED.getOrCreateStat(s.getBlock()));sp.addExhaustion(.005F);
        sp.swingHand(hand,true);
        return ActionResult.SUCCESS;
    }
    private QuickHarvest(){}
}

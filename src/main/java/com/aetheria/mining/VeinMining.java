package com.aetheria.mining;

import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleFactory;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleRegistry;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.PickaxeItem;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.stat.Stats;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameMode;
import net.minecraft.world.GameRules;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;

/**
 * Breaking an ore with a pickaxe that can harvest it, without sneaking, breaks the rest of its vein at once (stone and
 * deepslate variants alike, at most 64 blocks: see {@link VeinRules}). Survival only. The drops of the whole vein
 * (Fortune and Silk Touch apply, through the normal loot of each block with that tool) and its experience land on the
 * first block; each extra block costs the pickaxe 1 durability and 0.005 exhaustion, and the vein stops before the
 * pickaxe would break. Gamerule {@code aetheriaVeinMining} (default on).
 */
public final class VeinMining {
    public static final GameRules.Key<GameRules.BooleanRule> ENABLED=GameRuleRegistry.register("aetheriaVeinMining",GameRules.Category.PLAYER,GameRuleFactory.createBooleanRule(true));
    private static boolean busy;

    public static void init(){PlayerBlockBreakEvents.AFTER.register(VeinMining::broken);}

    public static boolean pickaxe(ItemStack s){return !s.isEmpty()&&(s.getItem() instanceof PickaxeItem||s.isIn(ItemTags.PICKAXES));}
    /** The vein kind of this block, or null when it is no ore. */
    public static String kindOf(BlockState s){
        if(s.isAir())return null;
        var id=Registries.BLOCK.getId(s.getBlock());
        return VeinRules.ore(id.getPath(),s.isIn(ConventionalBlockTags.ORES))?VeinRules.kind(id.toString()):null;
    }

    // AFTER fires once the broken ore is gone and before the pickaxe takes its own wear and drops its loot.
    private static void broken(World world,PlayerEntity player,BlockPos pos,BlockState state,BlockEntity be){
        if(busy||!(world instanceof ServerWorld w)||!(player instanceof ServerPlayerEntity p)||p.isSneaking()
                ||p.interactionManager.getGameMode()!=GameMode.SURVIVAL||!w.getGameRules().getBoolean(ENABLED))return;
        var tool=p.getMainHandStack();
        if(!pickaxe(tool)||!tool.isSuitableFor(state))return;
        String kind=kindOf(state);if(kind==null)return;
        var m=new BlockPos.Mutable();
        var plan=VeinRules.plan((x,y,z)->{if(!w.getChunkManager().isChunkLoaded(x>>4,z>>4))return null;m.set(x,y,z);return kindOf(w.getBlockState(m));},
            pos.getX(),pos.getY(),pos.getZ(),kind,VeinRules.MAX_BLOCKS);
        int n=VeinRules.affordable(plan.size(),tool.isDamageable(),tool.getDamage(),tool.getMaxDamage());
        if(n<=0)return;
        busy=true;
        try{
            var drops=new ArrayList<ItemStack>();
            for(var at:plan.subList(0,n)){
                if(tool.isEmpty()||tool.isDamageable()&&tool.getDamage()>=tool.getMaxDamage()-2)break;
                var bp=new BlockPos(at.x(),at.y(),at.z());
                var s=w.getBlockState(bp);
                if(!kind.equals(kindOf(s))||!tool.isSuitableFor(s)||!p.canModifyAt(w,bp))continue;
                var other=w.getBlockEntity(bp);
                if(!PlayerBlockBreakEvents.BEFORE.invoker().beforeBlockBreak(w,p,bp,s,other))continue;
                drops.addAll(Block.getDroppedStacks(s,w,bp,other,p,tool));
                // Experience (and any other "on dropped" effect) at the first block, with the drops.
                s.onStacksDropped(w,pos,tool,true);
                w.breakBlock(bp,false,p);
                p.incrementStat(Stats.MINED.getOrCreateStat(s.getBlock()));p.addExhaustion(.005F);
                if(tool.isDamageable())tool.damage(1,w,p,item->p.sendEquipmentBreakStatus(item,EquipmentSlot.MAINHAND));
            }
            for(var stack:merge(drops))Block.dropStack(w,pos,stack);
        }finally{busy=false;}
    }

    private static List<ItemStack> merge(List<ItemStack> drops){
        var out=new ArrayList<ItemStack>();
        outer:for(var d:drops){if(d.isEmpty())continue;
            for(var o:out)if(ItemStack.areItemsAndComponentsEqual(o,d)&&o.getCount()<o.getMaxCount()){int move=Math.min(d.getCount(),o.getMaxCount()-o.getCount());o.increment(move);d.decrement(move);if(d.isEmpty())continue outer;}
            out.add(d.copy());}
        return out;
    }
    private VeinMining(){}
}

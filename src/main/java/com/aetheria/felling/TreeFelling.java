package com.aetheria.felling;

import com.aetheria.Aetheria;
import com.aetheria.felling.FellingRules.Cell;
import com.aetheria.felling.FellingRules.Pos;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleFactory;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleRegistry;
import net.minecraft.block.*;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.stat.Stats;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.GameMode;
import net.minecraft.world.GameRules;
import net.minecraft.world.World;

import java.util.*;

/**
 * Quebrar o tronco de baixo de uma árvore crescida sem estar agachado derruba a árvore inteira, uma camada por tick do
 * toco para cima, com a madeira caindo no toco; agachado, quebra só aquele tronco. Só no sobrevivência (construtores no criativo editam
 * livremente, mapas de aventura mantêm suas árvores). Cada tronco custa 1 de durabilidade da ferramenta e 0,005 de exaustão, e a queda
 * para antes de a ferramenta quebrar. Construções nunca caem: veja {@link FellingRules}. Depois disso a copa solta suas
 * folhas órfãs ao longo de alguns segundos. Gamerule {@code aetheriaTreeFelling} (ligada por padrão).
 */
public final class TreeFelling {
    public static final GameRules.Key<GameRules.BooleanRule> ENABLED=GameRuleRegistry.register("aetheriaTreeFelling",GameRules.Category.PLAYER,GameRuleFactory.createBooleanRule(true));
    private static final int SHED_DELAY=10,SHED_PER_TICK=4;
    private static final List<Fall> FALLS=new ArrayList<>();
    private static final List<Shed> SHEDS=new ArrayList<>();
    private static final Map<Block,Block> SPECIES=new HashMap<>();
    private static boolean busy;

    public static void init(){
        PlayerBlockBreakEvents.AFTER.register(TreeFelling::broken);
        ServerTickEvents.END_SERVER_TICK.register(s->tick());
        ServerLifecycleEvents.SERVER_STOPPED.register(s->{FALLS.clear();SHEDS.clear();});
    }
    /** Verdadeiro enquanto uma árvore ainda está caindo ou soltando a copa. */
    public static boolean active(){return !FALLS.isEmpty()||!SHEDS.isEmpty();}

    // AFTER dispara quando o tronco já sumiu e antes de a ferramenta sofrer o próprio desgaste, então a queda começa no próximo tick.
    private static void broken(World world,PlayerEntity player,BlockPos pos,BlockState state,BlockEntity be){
        if(busy||!(world instanceof ServerWorld w)||!(player instanceof ServerPlayerEntity p)||!state.isIn(BlockTags.LOGS)||p.isSneaking()
                ||p.interactionManager.getGameMode()!=GameMode.SURVIVAL||!w.getGameRules().getBoolean(ENABLED))return;
        boolean upright=!state.contains(PillarBlock.AXIS)||state.get(PillarBlock.AXIS)==Direction.Axis.Y;
        var plan=FellingRules.plan(grid(w,state.getBlock()),pos.getX(),pos.getY(),pos.getZ(),upright);
        if(plan.fells())FALLS.add(new Fall(w,p,p.getMainHandStack(),state.getBlock(),pos.toImmutable(),plan));
    }

    private static void tick(){
        if(FALLS.isEmpty()&&SHEDS.isEmpty())return;
        busy=true;
        try{
            for(var it=FALLS.iterator();it.hasNext();){var f=it.next();boolean more;
                try{more=f.step();}catch(RuntimeException e){Aetheria.LOGGER.error("[Aetheria] Tree felling stopped at {}",f.stump,e);more=false;}
                if(!more){it.remove();if(!f.felled.isEmpty())SHEDS.add(new Shed(f.w,f.log,FellingRules.orphanLeaves(grid(f.w,f.log),f.felled,f.grown),f.grown));}}
            for(var it=SHEDS.iterator();it.hasNext();)if(!it.next().step())it.remove();
        }finally{busy=false;}
    }

    /** Uma árvore caindo, uma camada por tick. */
    private static final class Fall{
        final ServerWorld w;final ServerPlayerEntity p;final ItemStack tool;final boolean wears;final Block log;final BlockPos stump;final boolean grown;
        final ArrayDeque<List<BlockPos>> layers=new ArrayDeque<>();final List<Pos> felled=new ArrayList<>();
        Fall(ServerWorld w,ServerPlayerEntity p,ItemStack tool,Block log,BlockPos stump,FellingRules.Plan plan){
            this.w=w;this.p=p;this.tool=tool;this.wears=tool.isDamageable();this.log=log;this.stump=stump;this.grown=plan.verdict()==FellingRules.Verdict.GROWN;
            int y=Integer.MIN_VALUE;for(var at:plan.logs()){if(at.y()!=y){layers.add(new ArrayList<>());y=at.y();}layers.getLast().add(new BlockPos(at.x(),at.y(),at.z()));}
        }
        boolean step(){
            if(p.isRemoved()||p.getServerWorld()!=w||layers.isEmpty())return false;
            var drops=new ArrayList<ItemStack>();
            for(var at:layers.poll()){
                // A ferramenta que começou o corte continua cortando; ela para um uso antes de quebrar.
                if(wears&&(tool.isEmpty()||tool.getDamage()>=tool.getMaxDamage()-1)){layers.clear();break;}
                if(!w.getChunkManager().isChunkLoaded(at.getX()>>4,at.getZ()>>4))continue;
                var s=w.getBlockState(at);if(!s.isOf(log)||!p.canModifyAt(w,at))continue;
                var be=w.getBlockEntity(at);
                if(!PlayerBlockBreakEvents.BEFORE.invoker().beforeBlockBreak(w,p,at,s,be))continue;
                drops.addAll(Block.getDroppedStacks(s,w,at,be,p,tool));
                s.onStacksDropped(w,at,tool,true);
                w.breakBlock(at,false,p);
                p.incrementStat(Stats.MINED.getOrCreateStat(log));p.addExhaustion(.005F);
                if(wears)tool.damage(1,w,p,item->p.sendEquipmentBreakStatus(item,EquipmentSlot.MAINHAND));
                felled.add(new Pos(at.getX(),at.getY(),at.getZ()));
            }
            for(var stack:merge(drops))Block.dropStack(w,stump,stack);
            return !layers.isEmpty();
        }
    }

    /** A copa de uma árvore derrubada soltando as folhas, algumas por tick, com os drops de costume. */
    private static final class Shed{
        final ServerWorld w;final Block leaves;final boolean grown;final ArrayDeque<BlockPos> queue=new ArrayDeque<>();int wait=SHED_DELAY;
        Shed(ServerWorld w,Block log,List<Pos> orphans,boolean grown){
            this.w=w;this.leaves=species(log);this.grown=grown;
            var list=new ArrayList<BlockPos>();for(var o:orphans)list.add(new BlockPos(o.x(),o.y(),o.z()));
            Collections.shuffle(list,new Random(w.random.nextLong()));queue.addAll(list);
        }
        boolean step(){
            if(wait-->0)return true;
            for(int n=0;n<SHED_PER_TICK&&!queue.isEmpty();){var at=queue.poll();
                if(!w.getChunkManager().isChunkLoaded(at.getX()>>4,at.getZ()>>4))continue;
                var s=w.getBlockState(at);
                if(!(s.getBlock() instanceof LeavesBlock)||s.get(LeavesBlock.PERSISTENT)&&!(grown&&s.isOf(leaves)))continue;
                Block.dropStacks(s,w,at);w.removeBlock(at,false);
                w.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK,s),at.getX()+.5,at.getY()+.5,at.getZ()+.5,5,.3,.3,.3,0);n++;}
            return !queue.isEmpty();
        }
    }

    private static List<ItemStack> merge(List<ItemStack> drops){
        var out=new ArrayList<ItemStack>();
        outer:for(var d:drops){if(d.isEmpty())continue;
            for(var o:out)if(ItemStack.areItemsAndComponentsEqual(o,d)&&o.getCount()<o.getMaxCount()){int move=Math.min(d.getCount(),o.getMaxCount()-o.getCount());o.increment(move);d.decrement(move);if(d.isEmpty())continue outer;}
            out.add(d.copy());}
        return out;
    }

    /** As folhas que crescem neste tronco (oak_log → oak_leaves, prism_log → prism_leaves), ou ar. */
    static Block species(Block log){
        return SPECIES.computeIfAbsent(log,l->{var id=Registries.BLOCK.getId(l);
            return id.getPath().endsWith("_log")?Registries.BLOCK.getOrEmpty(Identifier.of(id.getNamespace(),id.getPath().replace("_log","_leaves"))).orElse(Blocks.AIR):Blocks.AIR;});
    }

    static FellingRules.Grid grid(ServerWorld w,Block log){
        Block leaves=species(log);var m=new BlockPos.Mutable();
        return (x,y,z)->{if(!w.getChunkManager().isChunkLoaded(x>>4,z>>4))return Cell.BUILT;m.set(x,y,z);return cell(w,m,w.getBlockState(m),log,leaves);};
    }
    static Cell cell(World w,BlockPos p,BlockState s,Block log,Block leaves){
        if(s.isOf(log))return s.contains(PillarBlock.AXIS)&&s.get(PillarBlock.AXIS)!=Direction.Axis.Y?Cell.LOG_LYING:Cell.LOG;
        if(s.isIn(BlockTags.LOGS))return Cell.OTHER_LOG;
        if(s.getBlock() instanceof LeavesBlock)return !s.get(LeavesBlock.PERSISTENT)?Cell.NATURAL_LEAF:s.isOf(leaves)?Cell.GROWN_LEAF:Cell.LEAF;
        if(s.isIn(BlockTags.LEAVES))return Cell.LEAF;
        if(s.isIn(BlockTags.DIRT)||s.isIn(BlockTags.BASE_STONE_OVERWORLD)||s.isIn(BlockTags.BASE_STONE_NETHER)||s.isIn(BlockTags.SAND)||s.isIn(BlockTags.TERRACOTTA)
                ||s.isIn(BlockTags.ICE)||s.isIn(BlockTags.SNOW)||s.isIn(BlockTags.NYLIUM)||s.isOf(Blocks.GRAVEL)||s.isOf(Blocks.CLAY)||s.isOf(Blocks.MUD)||s.isOf(Blocks.DIRT_PATH)||s.isOf(Blocks.CALCITE))return Cell.SOIL;
        // O que cresce sobre ou em volta de um tronco selvagem (incluindo o baú escondido dos gigantes de Wildwood e seu shroomlight).
        if(s.isAir()||s.isReplaceable()||!s.getFluidState().isEmpty()||s.getCollisionShape(w,p).isEmpty()||s.isIn(BlockTags.WART_BLOCKS)
                ||s.isOf(Blocks.COCOA)||s.isOf(Blocks.BEE_NEST)||s.isOf(Blocks.SHROOMLIGHT)||s.isOf(Blocks.CHEST)||s.isOf(Blocks.MOSS_CARPET)||s.isOf(Blocks.MANGROVE_ROOTS)
                ||s.isOf(Blocks.MUDDY_MANGROVE_ROOTS)||s.isOf(Blocks.MANGROVE_PROPAGULE)||s.isOf(Blocks.BAMBOO)||s.isOf(Blocks.SWEET_BERRY_BUSH)||s.isOf(Blocks.POINTED_DRIPSTONE)
                ||s.isOf(Blocks.BROWN_MUSHROOM_BLOCK)||s.isOf(Blocks.RED_MUSHROOM_BLOCK)||s.isOf(Blocks.MUSHROOM_STEM)||s.isOf(Blocks.PUMPKIN)||s.isOf(Blocks.MELON)||s.isOf(Blocks.CACTUS))return Cell.OPEN;
        return Cell.BUILT;
    }
    private TreeFelling(){}
}

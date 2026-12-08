package com.aetheria.lair;

import com.aetheria.puzzle.GridLights;
import com.aetheria.stats.StatsAttachment;
import com.aetheria.stats.StatsService;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.BulbBlock;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.loot.context.LootContextParameterSet;
import net.minecraft.loot.context.LootContextParameters;
import net.minecraft.loot.context.LootContextTypes;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtString;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.property.Properties;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * F10: the Bull's Floor in the Minotaur's arena (puzzle/GridLights; bible in docs/renascimento/PUZZLES.md). Nine waxed
 * copper bulbs lie in the sand in a 3x3 grid, four blocks apart; stepping onto one turns it and its four neighbours.
 * Every bulb lit pays each player in the arena once; ten minutes later the floor scrambles itself again. After many
 * steps without success, a stone worth stepping on breathes sparks. Offsets from this core under the middle of the
 * arena, facing north (the throne).
 */
public final class ArenaFloorBlockEntity extends BlockEntity {
    static final int GAP=4,AGAIN=12000,ARENA=18;
    private int lit=GridLights.ALL,turn,steps;private boolean shown,solved;private long againAt;
    private final Set<UUID> paid=new HashSet<>();
    /** The stone each player last stood on, so standing still does not count as stepping again. */
    private final Map<UUID,Integer> standing=new HashMap<>();
    public ArenaFloorBlockEntity(BlockPos p,BlockState s){super(ArenaFloorPuzzle.CORE_BE,p,s);}
    public BlockPos at(int x,int y,int z){return switch(getCachedState().get(Properties.HORIZONTAL_FACING)){case EAST->pos.add(-z,y,x);case SOUTH->pos.add(-x,y,-z);case WEST->pos.add(z,y,-x);default->pos.add(x,y,z);};}
    public BlockPos stone(int i){return at((i%GridLights.SIDE-1)*GAP,1,(i/GridLights.SIDE-1)*GAP);}
    public int stoneOf(BlockPos p){for(int i=0;i<GridLights.STONES;i++)if(stone(i).equals(p))return i;return -1;}
    public boolean solved(){return solved;}
    private long seed(){return (world instanceof ServerWorld sw?sw.getSeed():0)^pos.asLong()*0x7FB5D329728EA185L;}
    public static ArenaFloorBlockEntity near(ServerWorld w,BlockPos p){
        ArenaFloorBlockEntity best=null;double d=24*24;
        for(int x=(p.getX()>>4)-2;x<=(p.getX()>>4)+2;x++)for(int z=(p.getZ()>>4)-2;z<=(p.getZ()>>4)+2;z++){
            var chunk=w.getChunkManager().getWorldChunk(x,z);if(chunk==null)continue;
            for(var be:chunk.getBlockEntities().values())if(be instanceof ArenaFloorBlockEntity r&&r.pos.getSquaredDistance(p)<d){best=r;d=r.pos.getSquaredDistance(p);}
        }return best;
    }
    private boolean loaded(ServerWorld w){for(int i=0;i<GridLights.STONES;i++)if(!w.isChunkLoaded(stone(i)))return false;return true;}
    private void show(ServerWorld w){
        for(int i=0;i<GridLights.STONES;i++){boolean on=(lit>>i&1)!=0;var b=stone(i);var st=w.getBlockState(b);
            if(!st.isOf(Blocks.WAXED_COPPER_BULB))st=Blocks.WAXED_COPPER_BULB.getDefaultState();
            if(st.get(BulbBlock.LIT)!=on||!w.getBlockState(b).isOf(Blocks.WAXED_COPPER_BULB))w.setBlockState(b,st.with(BulbBlock.LIT,on).with(BulbBlock.POWERED,false),3);}
    }
    /** QA: scrambles now if the floor has not yet been shown (it does so on its own on the first loaded tick). */
    public void showNow(ServerWorld w){if(!shown){shown=true;scramble(w);}}
    private void scramble(ServerWorld w){lit=GridLights.scramble(seed(),turn);solved=false;steps=0;show(w);markDirty();}
    /** Someone stepped onto a stone. */
    public void stepOn(UUID who,int i){
        if(!(world instanceof ServerWorld w)||solved||i<0)return;
        lit=GridLights.step(lit,i);steps++;show(w);
        com.aetheria.Aetheria.LOGGER.info("[BullFloor] step on {} -> {} at {}",i,Integer.toBinaryString(lit),pos.toShortString());
        var b=stone(i);w.playSound(null,b,SoundEvents.BLOCK_COPPER_BULB_TURN_ON,SoundCategory.BLOCKS,1.2F,.8F+.05F*Integer.bitCount(lit));
        if(GridLights.solved(lit)){solved=true;againAt=w.getTime()+AGAIN;pay(w);}
        markDirty();
    }
    private void pay(ServerWorld w){
        var c=Vec3d.ofCenter(pos);
        w.playSound(null,pos.up(2),SoundEvents.ENTITY_RAVAGER_ROAR,SoundCategory.BLOCKS,1.5F,1.3F);
        for(int i=0;i<GridLights.STONES;i++){var b=stone(i);w.spawnParticles(ParticleTypes.WAX_ON,b.getX()+.5,b.getY()+1.2,b.getZ()+.5,10,.3,.4,.3,.05);}
        var table=w.getServer().getReloadableRegistries().getLootTable(RegistryKey.of(RegistryKeys.LOOT_TABLE,Identifier.of("aetheria","chests/hidden_cache")));
        for(var p:w.getPlayers(q->q.isAlive()&&!q.isSpectator()&&q.squaredDistanceTo(c)<ARENA*ARENA)){
            if(!paid.add(p.getUuid())){p.sendMessage(Text.translatable("message.aetheria.bull_floor.again"),true);continue;}
            var ctx=new LootContextParameterSet.Builder(w).add(LootContextParameters.ORIGIN,p.getPos()).add(LootContextParameters.THIS_ENTITY,p).build(LootContextTypes.CHEST);
            for(ItemStack stack:table.generateLoot(ctx))if(!p.giveItemStack(stack))p.dropItem(stack,false);
            StatsService.set(p,StatsAttachment.get(p).gainXp(150));
            p.sendMessage(Text.translatable("message.aetheria.bull_floor.solved").formatted(Formatting.GOLD),false);
        }
        com.aetheria.Aetheria.LOGGER.info("[BullFloor] lit at {} after {} steps",pos.toShortString(),steps);
    }
    public static void tick(World world,BlockPos pos,BlockState state,ArenaFloorBlockEntity r){
        if(world.getTime()%2!=0||!(world instanceof ServerWorld w))return;
        if(world.getTime()%20==0){
            if(!r.loaded(w))return;
            if(!r.shown){r.shown=true;r.scramble(w);return;}
            if(r.solved&&w.getTime()>=r.againAt){r.turn++;r.scramble(w);return;}
            if(!r.solved&&r.steps>=GridLights.HINT_AFTER&&w.getTime()%40==0){int h=GridLights.hint(r.lit);if(h>=0){var b=r.stone(h);w.spawnParticles(ParticleTypes.ELECTRIC_SPARK,b.getX()+.5,b.getY()+1.1,b.getZ()+.5,10,.3,.1,.3,.02);}}
        }
        if(!r.shown||r.solved)return;
        var c=Vec3d.ofCenter(pos);
        for(var p:w.getPlayers(q->q.isAlive()&&!q.isSpectator()&&q.squaredDistanceTo(c)<ARENA*ARENA)){
            // Standing on a stone: feet on its top (a hop or a flight off it is leaving it).
            int i=r.stoneOf(p.getBlockPos().down());if(i>=0&&p.getY()-(r.stone(i).getY()+1)>.3)i=-1;
            Integer was=r.standing.put(p.getUuid(),i);
            if(i>=0&&(was==null||was!=i))r.stepOn(p.getUuid(),i);
        }
    }
    @Override protected void writeNbt(NbtCompound n,RegistryWrapper.WrapperLookup l){
        super.writeNbt(n,l);n.putInt("Lit",lit);n.putInt("Turn",turn);n.putInt("Steps",steps);n.putBoolean("Shown",shown);n.putBoolean("Solved",solved);n.putLong("AgainAt",againAt);
        var a=new NbtList();for(var id:paid)a.add(NbtString.of(id.toString()));n.put("Paid",a);
    }
    @Override protected void readNbt(NbtCompound n,RegistryWrapper.WrapperLookup l){
        super.readNbt(n,l);lit=n.contains("Lit")?n.getInt("Lit")&GridLights.ALL:GridLights.ALL;turn=n.getInt("Turn");steps=n.getInt("Steps");shown=n.getBoolean("Shown");solved=n.getBoolean("Solved");againAt=n.getLong("AgainAt");
        paid.clear();for(var v:n.getList("Paid",8))try{paid.add(UUID.fromString(v.asString()));}catch(IllegalArgumentException ignored){}
    }
}

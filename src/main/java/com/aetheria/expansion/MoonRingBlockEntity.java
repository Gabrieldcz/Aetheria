package com.aetheria.expansion;

import com.aetheria.puzzle.MoonRing;
import com.aetheria.stats.StatsAttachment;
import com.aetheria.stats.StatsService;
import net.minecraft.block.BlockState;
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
import net.minecraft.server.network.ServerPlayerEntity;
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
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * F10: the Lunar Archive's ring of five moons (puzzle/MoonRing; bible in docs/renascimento/PUZZLES.md). The phases
 * live here and are shown by the tiles' block states, so every player sees the same ring. The first load scrambles it;
 * filling every moon pays each player in the hall once (a roll of the archive's chest and experience); five minutes
 * later the ring scrambles itself again for whoever comes next. The tiles stand in a pentagon of radius 6 around the
 * reading table, offsets from this core under the floor at the centre, facing north (the entrance).
 */
public final class MoonRingBlockEntity extends BlockEntity {
    static final int[][] TILES={{0,2,-6},{6,2,-2},{4,2,5},{-4,2,5},{-6,2,-2}};
    static final int AGAIN=6000;
    private int[] ring={3,3,3,3,3};private int turn,touches;private boolean shown,solved;private long againAt;
    private final Set<UUID> rewarded=new HashSet<>();
    public MoonRingBlockEntity(BlockPos p,BlockState s){super(MoonArchivePuzzle.RING,p,s);}
    public BlockPos at(int x,int y,int z){return switch(getCachedState().get(Properties.HORIZONTAL_FACING)){case EAST->pos.add(-z,y,x);case SOUTH->pos.add(-x,y,-z);case WEST->pos.add(z,y,-x);default->pos.add(x,y,z);};}
    public BlockPos tile(int i){return at(TILES[i][0],TILES[i][1],TILES[i][2]);}
    public boolean solved(){return solved;}
    private long seed(){return (world instanceof ServerWorld sw?sw.getSeed():0)^pos.asLong()*0x9E3779B97F4A7C15L;}
    public static MoonRingBlockEntity near(ServerWorld w,BlockPos p){
        MoonRingBlockEntity best=null;double d=12*12;
        for(int x=(p.getX()>>4)-1;x<=(p.getX()>>4)+1;x++)for(int z=(p.getZ()>>4)-1;z<=(p.getZ()>>4)+1;z++){
            var chunk=w.getChunkManager().getWorldChunk(x,z);if(chunk==null)continue;
            for(var be:chunk.getBlockEntities().values())if(be instanceof MoonRingBlockEntity r&&r.pos.getSquaredDistance(p)<d){best=r;d=r.pos.getSquaredDistance(p);}
        }return best;
    }
    private boolean loaded(ServerWorld w){for(int i=0;i<MoonRing.TILES;i++)if(!w.isChunkLoaded(tile(i)))return false;return true;}
    private void show(ServerWorld w){
        for(int i=0;i<MoonRing.TILES;i++){var b=tile(i);var st=w.getBlockState(b);
            if(st.isOf(MoonArchivePuzzle.TILE)&&st.get(MoonTileBlock.PHASE)!=ring[i])w.setBlockState(b,st.with(MoonTileBlock.PHASE,ring[i]),3);}
    }
    private void scramble(ServerWorld w){ring=MoonRing.scramble(seed(),turn);solved=false;touches=0;show(w);markDirty();}
    public void touch(ServerPlayerEntity p,BlockPos clicked){
        if(!(world instanceof ServerWorld w)||solved)return;
        int i=-1;for(int k=0;k<MoonRing.TILES;k++)if(tile(k).equals(clicked))i=k;if(i<0)return;
        ring=MoonRing.touch(ring,i);touches++;show(w);
        w.playSound(null,clicked,SoundEvents.BLOCK_AMETHYST_CLUSTER_STEP,SoundCategory.BLOCKS,1.2F,.6F+ring[i]*.25F);
        if(MoonRing.solved(ring)){solved=true;againAt=w.getTime()+AGAIN;reward(w);}
        markDirty();
    }
    private void reward(ServerWorld w){
        var c=Vec3d.ofCenter(pos);
        w.playSound(null,pos.up(2),SoundEvents.BLOCK_BEACON_ACTIVATE,SoundCategory.BLOCKS,1.5F,1.4F);
        for(int i=0;i<MoonRing.TILES;i++){var b=tile(i);w.spawnParticles(ParticleTypes.END_ROD,b.getX()+.5,b.getY()+1.2,b.getZ()+.5,20,.3,.6,.3,.03);}
        var table=w.getServer().getReloadableRegistries().getLootTable(RegistryKey.of(RegistryKeys.LOOT_TABLE,Identifier.of("aetheria","chests/moon_archive")));
        for(var p:w.getPlayers(q->q.isAlive()&&!q.isSpectator()&&q.squaredDistanceTo(c)<20*20)){
            if(!rewarded.add(p.getUuid())){p.sendMessage(Text.translatable("message.aetheria.moon_ring.again"),true);continue;}
            var ctx=new LootContextParameterSet.Builder(w).add(LootContextParameters.ORIGIN,p.getPos()).add(LootContextParameters.THIS_ENTITY,p).build(LootContextTypes.CHEST);
            for(ItemStack stack:table.generateLoot(ctx))if(!p.giveItemStack(stack))p.dropItem(stack,false);
            StatsService.set(p,StatsAttachment.get(p).gainXp(150));
            p.sendMessage(Text.translatable("message.aetheria.moon_ring.solved").formatted(Formatting.AQUA),false);
        }
        com.aetheria.Aetheria.LOGGER.info("[MoonRing] filled at {} after {} touches",pos.toShortString(),touches);
    }
    public static void tick(World world,BlockPos pos,BlockState state,MoonRingBlockEntity r){
        if(world.getTime()%20!=0||!(world instanceof ServerWorld w)||!r.loaded(w))return;
        if(!r.shown){r.shown=true;r.scramble(w);return;}
        if(r.solved&&w.getTime()>=r.againAt){r.turn++;r.scramble(w);w.playSound(null,pos.up(2),SoundEvents.BLOCK_BEACON_DEACTIVATE,SoundCategory.BLOCKS,1F,.8F);return;}
        if(!r.solved&&r.touches>=MoonRing.HINT_AFTER){int h=MoonRing.hint(r.ring);if(h>=0){var b=r.tile(h);w.spawnParticles(ParticleTypes.GLOW,b.getX()+.5,b.getY()+1.2,b.getZ()+.5,8,.25,.3,.25,0);}}
    }
    @Override protected void writeNbt(NbtCompound n,RegistryWrapper.WrapperLookup l){
        super.writeNbt(n,l);n.putIntArray("Ring",ring);n.putInt("Turn",turn);n.putInt("Touches",touches);n.putBoolean("Shown",shown);n.putBoolean("Solved",solved);n.putLong("AgainAt",againAt);
        var a=new NbtList();for(var id:rewarded)a.add(NbtString.of(id.toString()));n.put("Rewarded",a);
    }
    @Override protected void readNbt(NbtCompound n,RegistryWrapper.WrapperLookup l){
        super.readNbt(n,l);int[] r=n.getIntArray("Ring");if(r.length==MoonRing.TILES){for(int i=0;i<r.length;i++)r[i]=Math.floorMod(r[i],MoonRing.PHASES);ring=r;}
        turn=n.getInt("Turn");touches=n.getInt("Touches");shown=n.getBoolean("Shown");solved=n.getBoolean("Solved");againAt=n.getLong("AgainAt");
        rewarded.clear();for(var v:n.getList("Rewarded",8))try{rewarded.add(UUID.fromString(v.asString()));}catch(IllegalArgumentException ignored){}
    }
}

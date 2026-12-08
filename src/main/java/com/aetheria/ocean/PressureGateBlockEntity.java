package com.aetheria.ocean;

import com.aetheria.puzzle.PressureBalance;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.property.Properties;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * F10: the Pressure Gate (tools/generate_abyss.py, the entrance piece). Holds the two tank levels, shows them as
 * water behind the glass, marks each target with lanterns in the pillars beside its tank, and opens the copper grate
 * at the stairway once both match. Everything is saved here, so a restart or an unloaded chunk changes nothing;
 * once open it stays open. Offsets are from this core, set in the floor at the middle of the hall, facing north.
 */
public final class PressureGateBlockEntity extends BlockEntity {
    private int left,right,turns;private boolean open,shown;
    public PressureGateBlockEntity(BlockPos p,BlockState s){super(OceanContent.PRESSURE,p,s);}
    public BlockPos at(int x,int y,int z){return switch(getCachedState().get(Properties.HORIZONTAL_FACING)){case EAST->pos.add(-z,y,x);case SOUTH->pos.add(-x,y,-z);case WEST->pos.add(z,y,-x);default->pos.add(x,y,z);};}
    public int[] levels(){return new int[]{left,right};}
    public int[] target(){return PressureBalance.target((world instanceof ServerWorld sw?sw.getSeed():0)^pos.asLong());}
    public boolean isOpen(){return open;}
    public static PressureGateBlockEntity near(ServerWorld w,BlockPos p){
        PressureGateBlockEntity best=null;double d=16*16;
        for(int x=(p.getX()>>4)-1;x<=(p.getX()>>4)+1;x++)for(int z=(p.getZ()>>4)-1;z<=(p.getZ()>>4)+1;z++){
            var chunk=w.getChunkManager().getWorldChunk(x,z);if(chunk==null)continue;
            for(var be:chunk.getBlockEntities().values())if(be instanceof PressureGateBlockEntity g&&g.pos.getSquaredDistance(p)<d){best=g;d=g.pos.getSquaredDistance(p);}
        }return best;
    }
    private boolean loaded(ServerWorld w){for(int x:new int[]{-7,7})for(int z:new int[]{-3,3,4})if(!w.isChunkLoaded(at(x,0,z)))return false;return true;}
    /** Water up to each level behind the glass (tank cells 6 blocks either side, 7 long, 4 high), air above. */
    private void show(ServerWorld w){
        int[] lv={left,right};
        for(int side=0;side<2;side++)for(int dz=-3;dz<=3;dz++)for(int y=1;y<=PressureBalance.TOP;y++){
            var b=at(side==0?-6:6,y,dz);var st=w.getBlockState(b);
            boolean wet=y<=lv[side];
            if(!(st.isAir()||st.isOf(Blocks.WATER)||st.isOf(Blocks.KELP)||st.isOf(Blocks.KELP_PLANT)))continue;
            var want=wet?Blocks.WATER.getDefaultState():Blocks.AIR.getDefaultState();
            if(!st.equals(want))w.setBlockState(b,want,3);
        }
    }
    /** Where a side's target is marked: the two pillars beside its tank (4 blocks out, 3 either way along it). */
    public BlockPos markAt(int side,int end,int y){return at(side==0?-4:4,y,end==0?-3:3);}
    /**
     * The target lines: a sea lantern set into both pillars beside each tank at the wanted height, the rest of the
     * pillars prismarine as built. The side doorways behind the tanks are glazed, so the water never runs into the
     * halls beyond and those halls look into the tank.
     */
    private void mark(ServerWorld w){
        int[] t=target();
        for(int side=0;side<2;side++){
            for(int end=0;end<2;end++)for(int y=1;y<=PressureBalance.TOP;y++){var b=markAt(side,end,y);
                w.setBlockState(b,(y==t[side]?Blocks.SEA_LANTERN:y==1?Blocks.PRISMARINE_BRICKS:Blocks.PRISMARINE).getDefaultState(),3);}
            for(int dz=-1;dz<=1;dz++)for(int y=1;y<=3;y++){var b=at(side==0?-7:7,y,dz);var st=w.getBlockState(b);
                if(st.isAir()||st.isOf(Blocks.WATER)||st.isOf(Blocks.JIGSAW))w.setBlockState(b,Blocks.GLASS.getDefaultState(),3);}
        }
    }
    private void openGate(ServerWorld w){
        for(int dx=-1;dx<=1;dx++)for(int y=1;y<=3;y++){var b=at(dx,y,4);if(w.getBlockState(b).isOf(Blocks.WAXED_OXIDIZED_COPPER_GRATE))w.setBlockState(b,Blocks.AIR.getDefaultState(),3);}
        var g=at(0,2,4);
        w.playSound(null,g,SoundEvents.BLOCK_IRON_DOOR_OPEN,SoundCategory.BLOCKS,1.5F,.6F);
        w.playSound(null,g,SoundEvents.BLOCK_BUBBLE_COLUMN_UPWARDS_INSIDE,SoundCategory.BLOCKS,1.5F,1F);
        w.spawnParticles(ParticleTypes.BUBBLE_COLUMN_UP,g.getX()+.5,g.getY(),g.getZ()+.5,60,1.2,1.2,.3,.1);
    }
    public void turn(ServerPlayerEntity p,int valve,BlockPos clicked){
        if(!(world instanceof ServerWorld w)||open||valve<0||valve>2)return;
        int[] next=PressureBalance.turn(levels(),valve);left=next[0];right=next[1];turns=valve==2?turns:turns+1;
        show(w);
        w.playSound(null,clicked,valve==2?SoundEvents.ITEM_BUCKET_EMPTY:SoundEvents.ITEM_BUCKET_FILL,SoundCategory.BLOCKS,1F,valve==2?.6F:.8F+.1F*valve);
        w.playSound(null,clicked,SoundEvents.BLOCK_IRON_TRAPDOOR_CLOSE,SoundCategory.BLOCKS,.7F,.5F);
        int[] t=target();
        for(int side=0;side<2;side++)if(next[side]==t[side]){var m=at(side==0?-7:7,t[side],0);w.playSound(null,m,SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME,SoundCategory.BLOCKS,1F,1.2F+side*.2F);}
        if(PressureBalance.open(next,t)){
            open=true;openGate(w);
            for(var near:w.getPlayers(q->q.squaredDistanceTo(net.minecraft.util.math.Vec3d.ofCenter(pos))<24*24))near.sendMessage(Text.translatable("message.aetheria.pressure.open"),true);
            com.aetheria.Aetheria.LOGGER.info("[Pressure] gate at {} opened after {} turns",pos.toShortString(),turns);
        }
        markDirty();
    }
    public static void tick(World world,BlockPos pos,BlockState state,PressureGateBlockEntity g){
        if(!(world instanceof ServerWorld w)||!g.loaded(w))return;
        if(world.getTime()%20!=0&&g.shown)return;
        if(!g.shown){g.show(w);g.mark(w);if(g.open)g.openGate(w);g.shown=true;g.markDirty();}
        // Escalating help: after many turns, bubbles rise from the valve worth turning next.
        if(!g.open&&g.turns>=PressureBalance.HINT_AFTER){
            int v=PressureBalance.hint(g.levels(),g.target());
            if(v>=0){var b=g.at(v==0?-3:3,1,0);w.spawnParticles(ParticleTypes.BUBBLE_COLUMN_UP,b.getX()+.5,b.getY()+1.2,b.getZ()+.5,8,.2,.6,.2,.05);}
        }
    }
    @Override protected void writeNbt(NbtCompound n,RegistryWrapper.WrapperLookup l){super.writeNbt(n,l);n.putInt("Left",left);n.putInt("Right",right);n.putInt("Turns",turns);n.putBoolean("Open",open);n.putBoolean("Shown",shown);}
    @Override protected void readNbt(NbtCompound n,RegistryWrapper.WrapperLookup l){super.readNbt(n,l);left=Math.floorMod(n.getInt("Left"),PressureBalance.LEVELS);right=Math.floorMod(n.getInt("Right"),PressureBalance.LEVELS);turns=n.getInt("Turns");open=n.getBoolean("Open");shown=n.getBoolean("Shown");}
}

package com.aetheria.vault;

import com.aetheria.Aetheria;
import com.aetheria.puzzle.VaultCombination;
import com.aetheria.stats.StatsAttachment;
import com.aetheria.stats.StatsService;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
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
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * F10: the Vault Lock of a regional vault (puzzle/VaultCombination; bible in docs/renascimento/PUZZLES.md). Iron bars
 * seal the side cellar; four bronze dials sit in the wall above its door. Each corner of the hall has a stone mark with
 * a symbol and one to four candles (which dial it answers). When every dial shows its corner's symbol the bars give way
 * and each player in the vault is paid once; ten minutes later (with nobody in the doorway) the lock is dealt again.
 * Offsets from this core, hidden under the stair foot, facing north; the cellar door's offset comes from the template.
 */
public final class VaultLockBlockEntity extends BlockEntity {
    static final int AGAIN=12000,NEAR=14;
    static final int[][] GLYPH={{-5,1,-5},{5,1,-5},{4,1,4},{-4,1,4}};
    private int cellar=Integer.MIN_VALUE,turn,turns;private boolean shown,solved;private long againAt;private int[] last;
    private final Set<UUID> paid=new HashSet<>();
    public VaultLockBlockEntity(BlockPos p,BlockState s){super(VaultLockPuzzle.CORE_BE,p,s);}
    public BlockPos at(int x,int y,int z){return switch(getCachedState().get(Properties.HORIZONTAL_FACING)){case EAST->pos.add(-z,y,x);case SOUTH->pos.add(-x,y,-z);case WEST->pos.add(z,y,-x);default->pos.add(x,y,z);};}
    public BlockPos glyph(int k){return at(GLYPH[k][0],GLYPH[k][1],GLYPH[k][2]);}
    public BlockPos dial(int k){return at(8,3,cellar-2+k);}
    public BlockPos door(int y){return at(8,y,cellar);}
    public boolean solved(){return solved;}
    private long seed(){return (world instanceof ServerWorld sw?sw.getSeed():0)^pos.asLong()*0x6A09E667F3BCC909L;}
    private boolean wet(ServerWorld w){return w.getFluidState(at(7,1,cellar)).isStill();}
    public static VaultLockBlockEntity near(ServerWorld w,BlockPos p){
        VaultLockBlockEntity best=null;double d=32*32;
        for(int x=(p.getX()>>4)-2;x<=(p.getX()>>4)+2;x++)for(int z=(p.getZ()>>4)-2;z<=(p.getZ()>>4)+2;z++){
            var chunk=w.getChunkManager().getWorldChunk(x,z);if(chunk==null)continue;
            for(var be:chunk.getBlockEntities().values())if(be instanceof VaultLockBlockEntity r&&r.pos.getSquaredDistance(p)<d){best=r;d=r.pos.getSquaredDistance(p);}
        }return best;
    }
    private boolean loaded(ServerWorld w){for(int k=0;k<4;k++)if(!w.isChunkLoaded(glyph(k))||!w.isChunkLoaded(dial(k)))return false;return w.isChunkLoaded(door(1));}
    private int[] read(ServerWorld w){int[] d=new int[4];for(int k=0;k<4;k++){var s=w.getBlockState(dial(k));if(!s.isOf(VaultLockPuzzle.DIAL))return null;d[k]=s.get(VaultDialBlock.SYMBOL);}return d;}
    /** QA: deals now if the lock has not yet been dealt (it does so on its own on the first loaded tick). */
    public void showNow(ServerWorld w){if(!shown&&cellar!=Integer.MIN_VALUE){shown=true;deal(w);}}
    private void deal(ServerWorld w){
        var d=VaultCombination.deal(seed(),turn);
        for(int k=0;k<4;k++){w.setBlockState(glyph(k),VaultLockPuzzle.GLYPH.getDefaultState().with(VaultGlyphBlock.SYMBOL,d.answer()[k]),3);
            w.setBlockState(dial(k),VaultLockPuzzle.DIAL.getDefaultState().with(VaultDialBlock.SYMBOL,d.start()[k]),3);}
        boolean wet=wet(w);
        // Candles on each mark name its dial (sea pickles under water, where candles go out).
        for(int k=0;k<4;k++)w.setBlockState(glyph(k).up(),wet?Blocks.SEA_PICKLE.getDefaultState().with(net.minecraft.block.SeaPickleBlock.PICKLES,k+1).with(net.minecraft.block.SeaPickleBlock.WATERLOGGED,true)
            :Blocks.CANDLE.getDefaultState().with(net.minecraft.block.CandleBlock.CANDLES,k+1).with(net.minecraft.block.CandleBlock.LIT,true),3);
        for(int y=1;y<=2;y++)w.setBlockState(door(y),Blocks.IRON_BARS.getDefaultState().with(net.minecraft.block.PaneBlock.WATERLOGGED,wet),3);
        sign(w,wet);
        solved=false;turns=0;last=d.start().clone();markDirty();
    }
    /** Which dial a corner mark answers: its candles (or sea pickles) counted from one; -1 if none. */
    public static int dialOf(BlockState above){
        if(above.getBlock() instanceof net.minecraft.block.CandleBlock)return above.get(net.minecraft.block.CandleBlock.CANDLES)-1;
        if(above.getBlock() instanceof net.minecraft.block.SeaPickleBlock)return above.get(net.minecraft.block.SeaPickleBlock.PICKLES)-1;
        return -1;
    }
    private net.minecraft.util.math.Direction turn(net.minecraft.util.math.Direction local){
        var d=local;int n=(getCachedState().get(Properties.HORIZONTAL_FACING).getHorizontal()+2)&3;for(int i=0;i<n;i++)d=d.rotateYClockwise();return d;
    }
    /** The lock's sign on the wall beside the dials. */
    private void sign(ServerWorld w,boolean wet){
        var at=at(7,2,cellar-2);
        w.setBlockState(at,Blocks.SPRUCE_WALL_SIGN.getDefaultState().with(net.minecraft.block.WallSignBlock.FACING,turn(net.minecraft.util.math.Direction.WEST)).with(net.minecraft.block.WallSignBlock.WATERLOGGED,wet),3);
        if(w.getBlockEntity(at) instanceof net.minecraft.block.entity.SignBlockEntity s){
            var text=new net.minecraft.block.entity.SignText();
            for(int i=0;i<4;i++)text=text.withMessage(i,Text.translatable("sign.aetheria.vault_lock."+(i+1)));
            s.setText(text.withColor(net.minecraft.util.DyeColor.WHITE).withGlowing(true),true);w.updateListeners(at,s.getCachedState(),s.getCachedState(),3);}
    }
    /** Reads the dials; counts turns, opens when they all match. */
    public void check(ServerWorld w){
        if(solved||!shown)return;int[] d=read(w);if(d==null)return;
        if(last!=null)for(int k=0;k<4;k++)turns+=VaultCombination.turns(last[k],d[k]);last=d;markDirty();
        if(VaultCombination.wrong(d,VaultCombination.deal(seed(),turn).answer())==0)open(w);
    }
    private void open(ServerWorld w){
        solved=true;againAt=w.getTime()+AGAIN;markDirty();boolean wet=wet(w);
        for(int y=1;y<=2;y++){w.setBlockState(door(y),wet?Blocks.WATER.getDefaultState():Blocks.AIR.getDefaultState(),3);
            var b=door(y);w.spawnParticles(ParticleTypes.WAX_OFF,b.getX()+.5,b.getY()+.5,b.getZ()+.5,10,.3,.4,.3,.05);}
        w.playSound(null,door(1),SoundEvents.BLOCK_VAULT_OPEN_SHUTTER,SoundCategory.BLOCKS,1.2F,.9F);
        var c=Vec3d.ofCenter(pos);
        var table=w.getServer().getReloadableRegistries().getLootTable(RegistryKey.of(RegistryKeys.LOOT_TABLE,Identifier.of("aetheria","chests/hidden_cache")));
        for(var p:w.getPlayers(q->q.isAlive()&&!q.isSpectator()&&q.squaredDistanceTo(c)<NEAR*NEAR)){
            if(!paid.add(p.getUuid())){p.sendMessage(Text.translatable("message.aetheria.vault_lock.again"),true);continue;}
            var ctx=new LootContextParameterSet.Builder(w).add(LootContextParameters.ORIGIN,p.getPos()).add(LootContextParameters.THIS_ENTITY,p).build(LootContextTypes.CHEST);
            for(ItemStack stack:table.generateLoot(ctx))if(!p.giveItemStack(stack))p.dropItem(stack,false);
            StatsService.set(p,StatsAttachment.get(p).gainXp(150));
            p.sendMessage(Text.translatable("message.aetheria.vault_lock.solved").formatted(Formatting.GOLD),false);
        }
        Aetheria.LOGGER.info("[VaultLock] opened at {} after {} turns",pos.toShortString(),turns);
    }
    public static void tick(World world,BlockPos pos,BlockState state,VaultLockBlockEntity r){
        if(world.getTime()%10!=3||!(world instanceof ServerWorld w)||r.cellar==Integer.MIN_VALUE||!r.loaded(w))return;
        if(!r.shown){r.shown=true;r.deal(w);return;}
        if(r.solved){
            // Dealt again only with nobody in the doorway, so the bars never shut someone in the cellar.
            if(w.getTime()>=r.againAt&&w.getPlayers(q->q.squaredDistanceTo(Vec3d.ofCenter(r.door(1)))<6*6).isEmpty()){r.turn++;r.deal(w);}
            return;}
        r.check(w);
        if(!r.solved&&r.turns>=VaultCombination.HINT_AFTER&&w.getTime()%40==3){int[] d=r.read(w);if(d!=null){int h=VaultCombination.hint(d,VaultCombination.deal(r.seed(),r.turn).answer());
            if(h>=0){var b=r.glyph(h);w.spawnParticles(ParticleTypes.GLOW,b.getX()+.5,b.getY()+1.4,b.getZ()+.5,8,.25,.2,.25,0);}}}
    }
    @Override protected void writeNbt(NbtCompound n,RegistryWrapper.WrapperLookup l){
        super.writeNbt(n,l);if(cellar!=Integer.MIN_VALUE)n.putInt("Cellar",cellar);n.putInt("Turn",turn);n.putInt("Turns",turns);n.putBoolean("Shown",shown);n.putBoolean("Solved",solved);n.putLong("AgainAt",againAt);
        if(last!=null)n.putIntArray("Last",last);
        var a=new NbtList();for(var id:paid)a.add(NbtString.of(id.toString()));n.put("Paid",a);
    }
    @Override protected void readNbt(NbtCompound n,RegistryWrapper.WrapperLookup l){
        super.readNbt(n,l);if(n.contains("Cellar"))cellar=Math.max(-7,Math.min(7,n.getInt("Cellar")));turn=n.getInt("Turn");turns=n.getInt("Turns");shown=n.getBoolean("Shown");solved=n.getBoolean("Solved");againAt=n.getLong("AgainAt");
        int[] a=n.getIntArray("Last");last=a.length==4?a:null;
        paid.clear();for(var v:n.getList("Paid",8))try{paid.add(UUID.fromString(v.asString()));}catch(IllegalArgumentException ignored){}
    }
    @Override public String toString(){return "VaultLock "+pos.toShortString()+" cellar="+cellar+" last="+Arrays.toString(last);}
}

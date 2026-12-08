package com.aetheria.city;

import com.aetheria.puzzle.FoundersRiddle;
import com.aetheria.stats.StatsAttachment;
import com.aetheria.stats.StatsService;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.CandleBlock;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.SignBlockEntity;
import net.minecraft.block.entity.SignText;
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
import net.minecraft.util.DyeColor;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * F10: the Founders' Riddle in each city's Founders' Crypt (puzzle/FoundersRiddle; bible in docs/renascimento/PUZZLES.md).
 * The core sets the sign of a craft at the head of each tomb (hay for who ploughed, an anvil for who forged, books for
 * who wrote, a cartography table for who charted), writes on the sign by the door the order the crafts came, and puts
 * out the candles at the tombs' feet. Lighting them in that order pays every player in the crypt once; a candle out of
 * order snuffs them all; after three slips the next right candle breathes soul flames. Ten minutes after it is solved
 * the crypt deals itself again. Offsets from this core in the nave floor, facing north (the crypt's door).
 */
public final class FoundersBlockEntity extends BlockEntity {
    static final int[][] HEADS={{-4,1,-5},{4,1,-5},{-4,1,1},{4,1,1}};
    static final int[][] CANDLES={{-4,1,0},{4,1,0},{-4,1,6},{4,1,6}};
    static final int[] ORDER_SIGN={2,1,-8};
    static final String[] CRAFT_KEYS={"ploughed","forged","wrote","charted"};
    static final int AGAIN=12000,CRYPT=14;
    private int turn,done,failures;private boolean drawn,solved;private long againAt;
    private final Set<UUID> paid=new HashSet<>();
    public FoundersBlockEntity(BlockPos p,BlockState s){super(FoundersPuzzle.CORE_BE,p,s);}
    public BlockPos at(int x,int y,int z){return switch(getCachedState().get(Properties.HORIZONTAL_FACING)){case EAST->pos.add(-z,y,x);case SOUTH->pos.add(-x,y,-z);case WEST->pos.add(z,y,-x);default->pos.add(x,y,z);};}
    public BlockPos head(int i){return at(HEADS[i][0],HEADS[i][1],HEADS[i][2]);}
    public BlockPos candle(int i){return at(CANDLES[i][0],CANDLES[i][1],CANDLES[i][2]);}
    public BlockPos orderSign(){return at(ORDER_SIGN[0],ORDER_SIGN[1],ORDER_SIGN[2]);}
    public boolean solved(){return solved;}
    public int failures(){return failures;}
    public int candleOf(BlockPos p){for(int i=0;i<CANDLES.length;i++)if(candle(i).equals(p))return i;return -1;}
    private long seed(){return (world instanceof ServerWorld sw?sw.getSeed():0)^pos.asLong()*0x5DEECE66DL;}
    static Block craftBlock(int craft){return switch(craft){case FoundersRiddle.PLOUGH->Blocks.HAY_BLOCK;case FoundersRiddle.FORGE->Blocks.ANVIL;case FoundersRiddle.WRITE->Blocks.BOOKSHELF;default->Blocks.CARTOGRAPHY_TABLE;};}
    /** What a craft's block at a tomb's head reads as (QA reads the tombs like a player). */
    static int craftOf(BlockState s){for(int c=0;c<4;c++)if(s.isOf(craftBlock(c)))return c;return -1;}

    public static FoundersBlockEntity near(ServerWorld w,BlockPos p){
        FoundersBlockEntity best=null;double d=16*16;
        for(int x=(p.getX()>>4)-1;x<=(p.getX()>>4)+1;x++)for(int z=(p.getZ()>>4)-1;z<=(p.getZ()>>4)+1;z++){
            var chunk=w.getChunkManager().getWorldChunk(x,z);if(chunk==null)continue;
            for(var be:chunk.getBlockEntities().values())if(be instanceof FoundersBlockEntity r&&r.pos.getSquaredDistance(p)<d){best=r;d=r.pos.getSquaredDistance(p);}
        }return best;
    }
    private boolean loaded(ServerWorld w){for(int i=0;i<4;i++)if(!w.isChunkLoaded(head(i))||!w.isChunkLoaded(candle(i)))return false;return w.isChunkLoaded(orderSign());}

    /** Sets the crafts at the heads, writes the order on the sign and puts out every candle. */
    void deal(ServerWorld w){
        int[] crafts=FoundersRiddle.crafts(seed(),turn),arrival=FoundersRiddle.arrival(seed(),turn);
        for(int i=0;i<4;i++){
            w.setBlockState(head(i),craftBlock(crafts[i]).getDefaultState(),3);
            var st=w.getBlockState(candle(i));int n=st.isOf(Blocks.CANDLE)?st.get(CandleBlock.CANDLES):3;
            w.setBlockState(candle(i),Blocks.CANDLE.getDefaultState().with(CandleBlock.CANDLES,n).with(CandleBlock.LIT,false),3);
        }
        if(w.getBlockEntity(orderSign()) instanceof SignBlockEntity sign){
            var text=new SignText();
            for(int k=0;k<4;k++)text=text.withMessage(k,Text.translatable("sign.aetheria.founders.rank",k+1,Text.translatable("sign.aetheria.founders.craft."+CRAFT_KEYS[arrival[k]])));
            sign.setText(text.withColor(DyeColor.YELLOW).withGlowing(true),true);
            w.updateListeners(orderSign(),sign.getCachedState(),sign.getCachedState(),3);
        }
        done=0;failures=0;solved=false;drawn=true;markDirty();
    }
    private void snuff(ServerWorld w){for(int i=0;i<4;i++){var st=w.getBlockState(candle(i));if(st.isOf(Blocks.CANDLE)&&st.get(CandleBlock.LIT))w.setBlockState(candle(i),st.with(CandleBlock.LIT,false),3);}}
    /** A player lit (or tried to light) a founder's candles. */
    public void light(ServerPlayerEntity p,int i){
        if(!(world instanceof ServerWorld w)||solved||i<0)return;
        var st=w.getBlockState(candle(i));if(!st.isOf(Blocks.CANDLE)||st.get(CandleBlock.LIT))return;
        w.setBlockState(candle(i),st.with(CandleBlock.LIT,true),3);
        w.playSound(null,candle(i),SoundEvents.ITEM_FLINTANDSTEEL_USE,SoundCategory.BLOCKS,1F,1F);
        check(w);
    }
    /** Reads the candles as they stand (an arrow or a flint can light them too): one new right candle counts, any other snuffs all. */
    private void check(ServerWorld w){
        int[] order=FoundersRiddle.tombs(seed(),turn);
        for(int i=0;i<4;i++){var st=w.getBlockState(candle(i));if(!st.isOf(Blocks.CANDLE)||!st.get(CandleBlock.LIT))continue;
            boolean already=false;for(int k=0;k<done;k++)already|=order[k]==i;if(already)continue;
            int next=FoundersRiddle.light(seed(),turn,done,i);
            if(next==FoundersRiddle.WRONG){done=0;failures++;snuff(w);
                w.playSound(null,candle(i),SoundEvents.ENTITY_SKELETON_AMBIENT,SoundCategory.BLOCKS,1.2F,.6F);
                w.spawnParticles(ParticleTypes.SMOKE,candle(i).getX()+.5,candle(i).getY()+.6,candle(i).getZ()+.5,20,.2,.2,.2,.02);
                com.aetheria.Aetheria.LOGGER.info("[Founders] candle {} out of order at {} ({} slips)",i,pos.toShortString(),failures);markDirty();return;}
            done=next;w.playSound(null,candle(i),SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME,SoundCategory.BLOCKS,1.2F,.7F+done*.15F);
            if(done==FoundersRiddle.FOUNDERS){solved=true;againAt=w.getTime()+AGAIN;pay(w);}
            markDirty();}
    }
    private void pay(ServerWorld w){
        var c=Vec3d.ofCenter(pos);
        w.playSound(null,pos.up(2),SoundEvents.BLOCK_BEACON_ACTIVATE,SoundCategory.BLOCKS,1.5F,1.2F);
        for(int i=0;i<4;i++){var b=head(i);w.spawnParticles(ParticleTypes.SOUL,b.getX()+.5,b.getY()+1.2,b.getZ()+.5,12,.3,.5,.3,.02);}
        var table=w.getServer().getReloadableRegistries().getLootTable(RegistryKey.of(RegistryKeys.LOOT_TABLE,Identifier.of("aetheria","chests/founders")));
        for(var p:w.getPlayers(q->q.isAlive()&&!q.isSpectator()&&q.squaredDistanceTo(c)<CRYPT*CRYPT)){
            if(!paid.add(p.getUuid())){p.sendMessage(Text.translatable("message.aetheria.founders.again"),true);continue;}
            var ctx=new LootContextParameterSet.Builder(w).add(LootContextParameters.ORIGIN,p.getPos()).add(LootContextParameters.THIS_ENTITY,p).build(LootContextTypes.CHEST);
            for(ItemStack stack:table.generateLoot(ctx))if(!p.giveItemStack(stack))p.dropItem(stack,false);
            StatsService.set(p,StatsAttachment.get(p).gainXp(150));
            p.sendMessage(Text.translatable("message.aetheria.founders.solved").formatted(Formatting.GOLD),false);
        }
        com.aetheria.Aetheria.LOGGER.info("[Founders] riddle solved at {}",pos.toShortString());
    }
    public static void tick(World world,BlockPos pos,BlockState state,FoundersBlockEntity r){
        if(world.getTime()%10!=0||!(world instanceof ServerWorld w)||!r.loaded(w))return;
        if(!r.drawn){r.deal(w);return;}
        if(r.solved){if(w.getTime()>=r.againAt){r.turn++;r.deal(w);}return;}
        r.check(w);
        if(r.failures>=FoundersRiddle.HINT_AFTER&&w.getTime()%40==0){var b=r.candle(FoundersRiddle.tombs(r.seed(),r.turn)[r.done]);
            w.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME,b.getX()+.5,b.getY()+.7,b.getZ()+.5,6,.15,.2,.15,.01);}
    }
    @Override protected void writeNbt(NbtCompound n,RegistryWrapper.WrapperLookup l){
        super.writeNbt(n,l);n.putInt("Turn",turn);n.putInt("Done",done);n.putInt("Failures",failures);n.putBoolean("Drawn",drawn);n.putBoolean("Solved",solved);n.putLong("AgainAt",againAt);
        var a=new NbtList();for(var id:paid)a.add(NbtString.of(id.toString()));n.put("Paid",a);
    }
    @Override protected void readNbt(NbtCompound n,RegistryWrapper.WrapperLookup l){
        super.readNbt(n,l);turn=n.getInt("Turn");done=Math.max(0,Math.min(4,n.getInt("Done")));failures=n.getInt("Failures");drawn=n.getBoolean("Drawn");solved=n.getBoolean("Solved");againAt=n.getLong("AgainAt");
        paid.clear();for(var v:n.getList("Paid",8))try{paid.add(UUID.fromString(v.asString()));}catch(IllegalArgumentException ignored){}
    }
}

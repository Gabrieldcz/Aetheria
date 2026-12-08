package com.aetheria.lair;

import com.aetheria.puzzle.CryptBells;
import com.aetheria.stats.StatsAttachment;
import com.aetheria.stats.StatsService;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.CandleBlock;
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
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * F10: the Bell Hall's two puzzles (puzzle/CryptBells; bible in docs/renascimento/PUZZLES.md).
 *
 * The Bellringer's Count: when someone comes into the hall the great bell tolls, again every 45 seconds; four tombs
 * along the nave carry 1 to 4 unlit candles; lighting the one with as many candles as tolls pays the hall. Lighting a
 * wrong tomb snuffs every candle; after three slips the right tomb breathes soul flames. The Tuned Bells: four small
 * bells on the nave sing four notes; ringing them from the deepest to the highest pays the hall; a wrong bell makes the
 * great bell groan and the scale starts over; crouching, a bell only sings, so it can be listened to freely; after
 * three slips the next right bell gives off notes. Each pays every player in the hall once; ten minutes later it
 * deals itself again. Offsets from this core under the great bell, facing north (the hall's entrance).
 */
public final class CryptBellsBlockEntity extends BlockEntity {
    static final int[] GREAT={0,7,0};
    static final int[][] TOMBS={{-8,2,-3},{-8,2,3},{8,2,-3},{8,2,3}};
    static final int[][] BELLS={{-3,1,-8},{3,1,-8},{-3,1,6},{3,1,6}};
    static final int AGAIN=12000,TOLL_EVERY=900,BEAT=30,HALL=14;
    private int tollTurn,scaleTurn,tollFailures,scaleFailures,scaleDone,beatsLeft,heard,lastSung=-1;
    private boolean drawn,tollSolved,scaleSolved;
    private long tollAgainAt,scaleAgainAt,nextToll,nextBeat;
    private final Set<UUID> tollPaid=new HashSet<>(),scalePaid=new HashSet<>();
    public CryptBellsBlockEntity(BlockPos p,BlockState s){super(CryptBellsPuzzle.CORE_BE,p,s);}
    public BlockPos at(int x,int y,int z){return switch(getCachedState().get(Properties.HORIZONTAL_FACING)){case EAST->pos.add(-z,y,x);case SOUTH->pos.add(-x,y,-z);case WEST->pos.add(z,y,-x);default->pos.add(x,y,z);};}
    public BlockPos great(){return at(GREAT[0],GREAT[1],GREAT[2]);}
    public BlockPos tomb(int i){return at(TOMBS[i][0],TOMBS[i][1],TOMBS[i][2]);}
    public BlockPos bell(int i){return at(BELLS[i][0],BELLS[i][1],BELLS[i][2]);}
    private long seed(){return (world instanceof ServerWorld sw?sw.getSeed():0)^pos.asLong()*0x2545F4914F6CDD1DL;}
    int[] notes(){return CryptBells.notes(seed(),scaleTurn);}
    int tolls(){return CryptBells.tolls(seed(),tollTurn);}
    /** QA: how many tolls the hall has sounded since the last toll began (what a player would have counted). */
    public int heard(){return heard;}
    /** QA: the note the last bell sang, in semitones (what a player would have heard). */
    public int lastSung(){return lastSung;}
    public boolean tollSolved(){return tollSolved;}
    public boolean scaleSolved(){return scaleSolved;}
    public int tollFailures(){return tollFailures;}
    public int scaleFailures(){return scaleFailures;}
    public int tombOf(BlockPos p){for(int i=0;i<TOMBS.length;i++)if(tomb(i).equals(p))return i;return -1;}
    public int bellOf(BlockPos p){for(int i=0;i<BELLS.length;i++)if(bell(i).equals(p))return i;return -1;}

    public static CryptBellsBlockEntity near(ServerWorld w,BlockPos p){
        CryptBellsBlockEntity best=null;double d=16*16;
        for(int x=(p.getX()>>4)-1;x<=(p.getX()>>4)+1;x++)for(int z=(p.getZ()>>4)-1;z<=(p.getZ()>>4)+1;z++){
            var chunk=w.getChunkManager().getWorldChunk(x,z);if(chunk==null)continue;
            for(var be:chunk.getBlockEntities().values())if(be instanceof CryptBellsBlockEntity r&&r.pos.getSquaredDistance(p)<d){best=r;d=r.pos.getSquaredDistance(p);}
        }return best;
    }
    private boolean loaded(ServerWorld w){for(int i=0;i<4;i++)if(!w.isChunkLoaded(tomb(i))||!w.isChunkLoaded(bell(i)))return false;return w.isChunkLoaded(great());}

    /** Deals the count: each tomb gets its candles, all unlit. */
    private void deal(ServerWorld w){
        int[] c=CryptBells.candles(seed(),tollTurn);
        for(int i=0;i<TOMBS.length;i++)w.setBlockState(tomb(i),Blocks.CANDLE.getDefaultState().with(CandleBlock.CANDLES,c[i]).with(CandleBlock.LIT,false),3);
        tollFailures=0;tollSolved=false;nextToll=0;markDirty();
    }
    private void snuff(ServerWorld w){for(int i=0;i<TOMBS.length;i++){var st=w.getBlockState(tomb(i));if(st.isOf(Blocks.CANDLE)&&st.get(CandleBlock.LIT))w.setBlockState(tomb(i),st.with(CandleBlock.LIT,false),3);}}
    /** QA: deals the candles now if the core has not yet (it does so on its own on the first loaded tick). */
    public void dealNow(ServerWorld w){if(!drawn){drawn=true;deal(w);}}
    /** The great bell begins to toll the count (also used by QA to listen). */
    public void toll(ServerWorld w){beatsLeft=tolls();heard=0;nextBeat=w.getTime();nextToll=w.getTime()+TOLL_EVERY;markDirty();}

    /** A player lit (or tried to light) a tomb's candles. */
    public void light(ServerPlayerEntity p,int i){
        if(!(world instanceof ServerWorld w)||tollSolved||i<0)return;
        var b=tomb(i);var st=w.getBlockState(b);if(!st.isOf(Blocks.CANDLE))return;
        w.setBlockState(b,st.with(CandleBlock.LIT,true),3);
        w.playSound(null,b,SoundEvents.ITEM_FLINTANDSTEEL_USE,SoundCategory.BLOCKS,1F,1F);
        check(w);
    }
    /** Reads the candles as they stand (a player may also light them with flint and steel). */
    private void check(ServerWorld w){
        int right=CryptBells.rightTomb(seed(),tollTurn);
        for(int i=0;i<TOMBS.length;i++){var st=w.getBlockState(tomb(i));if(!st.isOf(Blocks.CANDLE)||!st.get(CandleBlock.LIT))continue;
            if(i==right){tollSolved=true;tollAgainAt=w.getTime()+AGAIN;pay(w,true);markDirty();return;}
            tollFailures++;snuff(w);
            w.playSound(null,great(),SoundEvents.BLOCK_BELL_USE,SoundCategory.BLOCKS,2F,.5F);
            w.spawnParticles(ParticleTypes.SMOKE,tomb(i).getX()+.5,tomb(i).getY()+.6,tomb(i).getZ()+.5,20,.2,.2,.2,.02);
            com.aetheria.Aetheria.LOGGER.info("[CryptBells] wrong tomb {} at {} ({} slips)",i,pos.toShortString(),tollFailures);
            markDirty();return;}
    }
    /** A player rang one of the small bells; crouching, it only sings. */
    public void ring(ServerPlayerEntity p,int i,boolean listen){
        if(!(world instanceof ServerWorld w)||i<0)return;
        int[] n=notes();var b=bell(i);
        w.playSound(null,b,SoundEvents.BLOCK_NOTE_BLOCK_BELL.value(),SoundCategory.BLOCKS,2F,CryptBells.pitch(n[i]));
        w.addSyncedBlockEvent(b,Blocks.BELL,1,Direction.UP.getId());lastSung=n[i];
        com.aetheria.Aetheria.LOGGER.info("[CryptBells] bell {} sings {} at {}",i,n[i],pos.toShortString());
        if(listen||scaleSolved)return;
        int next=CryptBells.ring(n,scaleDone,i);
        if(next==CryptBells.WRONG){scaleDone=0;scaleFailures++;w.playSound(null,great(),SoundEvents.BLOCK_BELL_USE,SoundCategory.BLOCKS,2F,.5F);markDirty();return;}
        scaleDone=next;
        if(scaleDone==CryptBells.BELLS){scaleSolved=true;scaleAgainAt=w.getTime()+AGAIN;pay(w,false);}
        markDirty();
    }
    private void pay(ServerWorld w,boolean count){
        var c=Vec3d.ofCenter(pos);var paid=count?tollPaid:scalePaid;
        w.playSound(null,great(),SoundEvents.BLOCK_BELL_RESONATE,SoundCategory.BLOCKS,2F,1F);
        w.spawnParticles(ParticleTypes.SOUL,great().getX()+.5,great().getY()-1,great().getZ()+.5,40,1.5,1,1.5,.03);
        var table=w.getServer().getReloadableRegistries().getLootTable(RegistryKey.of(RegistryKeys.LOOT_TABLE,Identifier.of("aetheria","chests/crypt")));
        for(var p:w.getPlayers(q->q.isAlive()&&!q.isSpectator()&&q.squaredDistanceTo(c)<HALL*HALL)){
            if(!paid.add(p.getUuid())){p.sendMessage(Text.translatable("message.aetheria.crypt_bells.again"),true);continue;}
            var ctx=new LootContextParameterSet.Builder(w).add(LootContextParameters.ORIGIN,p.getPos()).add(LootContextParameters.THIS_ENTITY,p).build(LootContextTypes.CHEST);
            for(ItemStack stack:table.generateLoot(ctx))if(!p.giveItemStack(stack))p.dropItem(stack,false);
            StatsService.set(p,StatsAttachment.get(p).gainXp(150));
            p.sendMessage(Text.translatable(count?"message.aetheria.crypt_bells.count_solved":"message.aetheria.crypt_bells.scale_solved").formatted(Formatting.GOLD),false);
        }
        com.aetheria.Aetheria.LOGGER.info("[CryptBells] {} solved at {}",count?"count":"scale",pos.toShortString());
    }
    public static void tick(World world,BlockPos pos,BlockState state,CryptBellsBlockEntity r){
        if(!(world instanceof ServerWorld w))return;long t=w.getTime();
        if(r.beatsLeft>0&&t>=r.nextBeat){var g=r.great();
            w.playSound(null,g,SoundEvents.BLOCK_BELL_USE,SoundCategory.BLOCKS,3F,.8F);w.addSyncedBlockEvent(g,Blocks.BELL,1,Direction.NORTH.getId());
            r.beatsLeft--;r.heard++;r.nextBeat=t+BEAT;r.markDirty();}
        if(t%10!=0||!r.loaded(w))return;
        if(!r.drawn){r.drawn=true;r.deal(w);return;}
        if(r.tollSolved&&t>=r.tollAgainAt){r.tollTurn++;r.deal(w);}
        if(r.scaleSolved&&t>=r.scaleAgainAt){r.scaleTurn++;r.scaleSolved=false;r.scaleDone=0;r.scaleFailures=0;r.markDirty();}
        if(!r.tollSolved){
            r.check(w);
            if(r.beatsLeft==0&&t>=r.nextToll&&!w.getPlayers(q->q.isAlive()&&!q.isSpectator()&&q.squaredDistanceTo(Vec3d.ofCenter(pos))<HALL*HALL).isEmpty())r.toll(w);
            if(r.tollFailures>=CryptBells.HINT_AFTER&&t%40==0){var b=r.tomb(CryptBells.rightTomb(r.seed(),r.tollTurn));w.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME,b.getX()+.5,b.getY()+.7,b.getZ()+.5,6,.15,.2,.15,.01);}
        }
        if(!r.scaleSolved&&r.scaleFailures>=CryptBells.HINT_AFTER&&t%40==0){var b=r.bell(CryptBells.order(r.notes())[r.scaleDone]);w.spawnParticles(ParticleTypes.NOTE,b.getX()+.5,b.getY()+1.2,b.getZ()+.5,3,.2,.1,.2,0);}
    }
    @Override protected void writeNbt(NbtCompound n,RegistryWrapper.WrapperLookup l){
        super.writeNbt(n,l);
        n.putInt("TollTurn",tollTurn);n.putInt("ScaleTurn",scaleTurn);n.putInt("TollFailures",tollFailures);n.putInt("ScaleFailures",scaleFailures);n.putInt("ScaleDone",scaleDone);
        n.putBoolean("Drawn",drawn);n.putBoolean("TollSolved",tollSolved);n.putBoolean("ScaleSolved",scaleSolved);
        n.putLong("TollAgainAt",tollAgainAt);n.putLong("ScaleAgainAt",scaleAgainAt);
        n.put("TollPaid",ids(tollPaid));n.put("ScalePaid",ids(scalePaid));
    }
    private static NbtList ids(Set<UUID> s){var a=new NbtList();for(var id:s)a.add(NbtString.of(id.toString()));return a;}
    private static void ids(NbtList a,Set<UUID> s){s.clear();for(var v:a)try{s.add(UUID.fromString(v.asString()));}catch(IllegalArgumentException ignored){}}
    @Override protected void readNbt(NbtCompound n,RegistryWrapper.WrapperLookup l){
        super.readNbt(n,l);
        tollTurn=n.getInt("TollTurn");scaleTurn=n.getInt("ScaleTurn");tollFailures=n.getInt("TollFailures");scaleFailures=n.getInt("ScaleFailures");scaleDone=Math.max(0,Math.min(CryptBells.BELLS,n.getInt("ScaleDone")));
        drawn=n.getBoolean("Drawn");tollSolved=n.getBoolean("TollSolved");scaleSolved=n.getBoolean("ScaleSolved");
        tollAgainAt=n.getLong("TollAgainAt");scaleAgainAt=n.getLong("ScaleAgainAt");
        ids(n.getList("TollPaid",8),tollPaid);ids(n.getList("ScalePaid",8),scalePaid);
    }
}

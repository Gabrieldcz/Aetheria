package com.aetheria.ocean;
import net.minecraft.block.*;
import net.minecraft.block.entity.*;
import net.minecraft.entity.effect.*;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.Properties;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.text.Text;
import net.minecraft.util.math.*;
import net.minecraft.world.World;
import java.util.*;

/** Selos e UUID do chefe persistentes; descarregar um chunk nunca pode duplicar o encontro. */
public final class TideAltarBlockEntity extends BlockEntity {
    private int seals;private UUID boss;private boolean completed;private final Set<UUID> members=new HashSet<>();
    /** F10: seals lit in a hidden order shown by sea-pickle lights on each seal; a rematch after a day of rest. */
    private static final int[][] SEALS={{-22,1,9},{22,1,9},{0,1,49}};
    private int failures;private boolean marked;private long rematchAt;private final Set<UUID> rewarded=new HashSet<>();
    private int[] order(){return com.aetheria.puzzle.RisingOrder.order(3,(world instanceof ServerWorld sw?sw.getSeed():0)^pos.asLong()*0x9E3779B97F4A7C15L);}
    private BlockPos seal(int i){return at(SEALS[i][0],SEALS[i][1],SEALS[i][2]);}
    /** Puts every seal out (a wrong seal, a saved mask out of order, or a rematch). */
    private void putOut(){
        for(int i=0;i<3;i++){var b=seal(i);var st=world.getBlockState(b);if(st.contains(Properties.LIT)&&st.get(Properties.LIT))world.setBlockState(b,st.with(Properties.LIT,false),3);}
        seals=0;markDirty();
    }
    public void ensureMarks(){if(!marked&&world instanceof ServerWorld sw)mark(sw);}
    public int failures(){return failures;}
    /** The marks: on top of each seal, as many sea pickles as its place in the order. Idempotent. */
    private void mark(ServerWorld sw){
        for(int i=0;i<3;i++)if(!sw.isChunkLoaded(seal(i)))return;
        int[] o=order();
        for(int i=0;i<3;i++){
            var top=seal(i).up();var here=sw.getBlockState(top);
            if(!here.isAir()&&!here.isOf(net.minecraft.block.Blocks.WATER)&&!here.isOf(net.minecraft.block.Blocks.SEA_PICKLE))continue;
            boolean wet=here.isOf(net.minecraft.block.Blocks.WATER)||here.getFluidState().isStill();
            sw.setBlockState(top,net.minecraft.block.Blocks.SEA_PICKLE.getDefaultState().with(net.minecraft.block.SeaPickleBlock.PICKLES,com.aetheria.puzzle.RisingOrder.marks(o,i)).with(Properties.WATERLOGGED,wet),3);
        }
        if(!com.aetheria.puzzle.RisingOrder.valid(o,seals))putOut();
        marked=true;markDirty();
    }
    public TideAltarBlockEntity(BlockPos p,BlockState s){super(OceanContent.CORE,p,s);}
    public int seals(){return seals;}public boolean completed(){return completed;}public UUID boss(){return boss;}public long rematchAt(){return rematchAt;}
    public BlockPos at(int x,int y,int z){return switch(getCachedState().get(Properties.HORIZONTAL_FACING)){case EAST->pos.add(-z,y,x);case SOUTH->pos.add(-x,y,-z);case WEST->pos.add(z,y,-x);default->pos.add(x,y,z);};}
    public static TideAltarBlockEntity near(ServerWorld w,BlockPos p){
        TideAltarBlockEntity closest=null;double d=60*60;
        for(int x=(p.getX()>>4)-4;x<=(p.getX()>>4)+4;x++)for(int z=(p.getZ()>>4)-4;z<=(p.getZ()>>4)+4;z++){
            var chunk=w.getChunkManager().getWorldChunk(x,z);if(chunk==null)continue;
            for(var be:chunk.getBlockEntities().values())if(be instanceof TideAltarBlockEntity c&&c.pos.getSquaredDistance(p)<d){closest=c;d=c.pos.getSquaredDistance(p);}
        }return closest;
    }
    public void activate(ServerPlayerEntity p,int index,BlockPos clicked){
        if(completed||index<0||index>2||(seals&(1<<index))!=0)return;
        var sw=(ServerWorld)world;
        if(!com.aetheria.puzzle.RisingOrder.accepts(order(),seals,index)){
            putOut();failures++;markDirty();
            sw.playSound(null,clicked,net.minecraft.sound.SoundEvents.BLOCK_CONDUIT_DEACTIVATE,net.minecraft.sound.SoundCategory.BLOCKS,1.2F,.7F);
            sw.spawnParticles(ParticleTypes.BUBBLE_POP,clicked.getX()+.5,clicked.getY()+1,clicked.getZ()+.5,40,.8,.8,.8,.05);
            p.sendMessage(Text.translatable(failures>=com.aetheria.puzzle.RisingOrder.HINT_AFTER?"message.aetheria.tide.order_wrong_hint":"message.aetheria.tide.order_wrong"),true);
            return;
        }
        members.add(p.getUuid());seals|=1<<index;
        sw.playSound(null,clicked,net.minecraft.sound.SoundEvents.BLOCK_CONDUIT_ACTIVATE,net.minecraft.sound.SoundCategory.BLOCKS,1.2F,.8F+Integer.bitCount(seals)*.2F);
        world.setBlockState(clicked,world.getBlockState(clicked).with(Properties.LIT,true),3);markDirty();
        ((ServerWorld)world).spawnParticles(ParticleTypes.NAUTILUS,clicked.getX()+.5,clicked.getY()+1,clicked.getZ()+.5,30,.7,.7,.7,.01);
        p.sendMessage(Text.translatable(seals==7?"message.aetheria.tide.seals_ready":"message.aetheria.tide.seals_more",Integer.bitCount(seals)),true);
    }
    public void awaken(ServerPlayerEntity p){
        if(completed){p.sendMessage(Text.translatable("message.aetheria.tide.resting",Math.max(1,(rematchAt-world.getTime()+1199)/1200)),false);return;}
        if(seals!=7){p.sendMessage(Text.translatable("message.aetheria.tide.need_seals"),false);return;}
        // A Leviathan gone without dying (discarded, lost to a command) no longer holds the altar: once the place where
        // it swims is loaded and it is not there, the altar can call it again.
        if(boss!=null&&world instanceof ServerWorld sw){var there=sw.getEntity(boss);if((there==null||!there.isAlive())&&sw.shouldTickEntity(at(0,5,23))&&sw.shouldTickEntity(pos)){boss=null;markDirty();}}
        if(boss!=null){p.sendMessage(Text.translatable("message.aetheria.tide.awake"),false);return;}
        var e=OceanContent.LEVIATHAN.create(world);if(e==null)return;var spawn=at(0,5,23);e.refreshPositionAndAngles(spawn.getX()+.5,spawn.getY(),spawn.getZ()+.5,180,0);e.bind(pos,spawn);
        if(world.spawnEntity(e)){boss=e.getUuid();members.add(p.getUuid());markDirty();p.sendMessage(Text.translatable("message.aetheria.tide.awakened"),false);}
    }
    public void defeated(UUID id,net.minecraft.entity.damage.DamageSource source){
        if(completed||boss==null||!boss.equals(id))return;completed=true;boss=null;rematchAt=world.getTime()+24000;markDirty();
        if(source.getAttacker() instanceof ServerPlayerEntity p)members.add(p.getUuid());
        // The quest counts once per player; a rematch gives the Leviathan's own drops again, not the quest.
        for(var p:((ServerWorld)world).getPlayers())if(members.contains(p.getUuid())&&p.squaredDistanceTo(Vec3d.ofCenter(pos))<90*90){
            if(rewarded.add(p.getUuid()))com.aetheria.quests.QuestService.onTrialComplete(p,"abyssal_leviathan");
            p.sendMessage(Text.translatable("message.aetheria.tide.freed"),false);}
    }
    public static void tick(World w,BlockPos pos,BlockState state,TideAltarBlockEntity c){
        if(w.getTime()%40!=0)return;
        if(w instanceof ServerWorld sw){
            if(!c.marked)c.mark(sw);
            // A day after the Leviathan falls the seals go out and the order can be lit again for a rematch.
            if(c.completed&&c.boss==null&&w.getTime()>=c.rematchAt&&sw.isChunkLoaded(c.seal(0))&&sw.isChunkLoaded(c.seal(1))&&sw.isChunkLoaded(c.seal(2))){
                c.completed=false;c.members.clear();c.failures=0;c.putOut();
                sw.playSound(null,pos,net.minecraft.sound.SoundEvents.BLOCK_CONDUIT_AMBIENT,net.minecraft.sound.SoundCategory.BLOCKS,1.5F,.6F);
            }
            if(!c.completed&&c.failures>=com.aetheria.puzzle.RisingOrder.HINT_AFTER){
                int next=com.aetheria.puzzle.RisingOrder.next(c.order(),c.seals);
                if(next>=0){var b=c.seal(next);sw.spawnParticles(ParticleTypes.BUBBLE_COLUMN_UP,b.getX()+.5,b.getY()+1.5,b.getZ()+.5,12,.3,1.2,.3,.05);}
            }
        }
        for(var p:((ServerWorld)w).getPlayers())if(p.isAlive()&&p.squaredDistanceTo(Vec3d.ofCenter(pos))<62*62){
            p.addStatusEffect(new StatusEffectInstance(StatusEffects.WATER_BREATHING,160,0,true,false));
            if(c.boss!=null&&!c.completed&&!p.isCreative()&&!p.isSpectator()&&c.members.add(p.getUuid()))c.markDirty();
        }
    }
    @Override protected void writeNbt(NbtCompound n,RegistryWrapper.WrapperLookup l){super.writeNbt(n,l);n.putInt("Seals",seals);n.putBoolean("Completed",completed);if(boss!=null)n.putUuid("Boss",boss);var a=new net.minecraft.nbt.NbtList();for(var id:members)a.add(net.minecraft.nbt.NbtString.of(id.toString()));n.put("Members",a);
        n.putInt("OrderFailures",failures);n.putBoolean("OrderMarked",marked);n.putLong("RematchAt",rematchAt);var r=new net.minecraft.nbt.NbtList();for(var id:rewarded)r.add(net.minecraft.nbt.NbtString.of(id.toString()));n.put("Rewarded",r);}
    @Override protected void readNbt(NbtCompound n,RegistryWrapper.WrapperLookup l){super.readNbt(n,l);seals=n.getInt("Seals")&7;completed=n.getBoolean("Completed");boss=n.containsUuid("Boss")?n.getUuid("Boss"):null;members.clear();for(var v:n.getList("Members",8))try{members.add(UUID.fromString(v.asString()));}catch(IllegalArgumentException ignored){}
        failures=n.getInt("OrderFailures");marked=n.getBoolean("OrderMarked");rematchAt=n.getLong("RematchAt");rewarded.clear();
        // Worlds from before F10: whoever already freed the sanctum has had the quest.
        for(var v:n.getList(n.contains("Rewarded")?"Rewarded":completed?"Members":"Rewarded",8))try{rewarded.add(UUID.fromString(v.asString()));}catch(IllegalArgumentException ignored){}}
}

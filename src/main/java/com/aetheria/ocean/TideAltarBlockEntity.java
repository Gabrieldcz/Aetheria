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
    public TideAltarBlockEntity(BlockPos p,BlockState s){super(OceanContent.CORE,p,s);}
    public int seals(){return seals;}public boolean completed(){return completed;}
    public BlockPos at(int x,int y,int z){return switch(getCachedState().get(Properties.HORIZONTAL_FACING)){case EAST->pos.add(-z,y,x);case SOUTH->pos.add(-x,y,-z);case WEST->pos.add(z,y,-x);default->pos.add(x,y,z);};}
    public static TideAltarBlockEntity near(ServerWorld w,BlockPos p){
        TideAltarBlockEntity closest=null;double d=60*60;
        for(int x=(p.getX()>>4)-4;x<=(p.getX()>>4)+4;x++)for(int z=(p.getZ()>>4)-4;z<=(p.getZ()>>4)+4;z++){
            var chunk=w.getChunkManager().getWorldChunk(x,z);if(chunk==null)continue;
            for(var be:chunk.getBlockEntities().values())if(be instanceof TideAltarBlockEntity c&&c.pos.getSquaredDistance(p)<d){closest=c;d=c.pos.getSquaredDistance(p);}
        }return closest;
    }
    public void activate(ServerPlayerEntity p,int index,BlockPos clicked){
        if(completed||index<0||index>2||(seals&(1<<index))!=0)return;members.add(p.getUuid());seals|=1<<index;
        world.setBlockState(clicked,world.getBlockState(clicked).with(Properties.LIT,true),3);markDirty();
        ((ServerWorld)world).spawnParticles(ParticleTypes.NAUTILUS,clicked.getX()+.5,clicked.getY()+1,clicked.getZ()+.5,30,.7,.7,.7,.01);
        p.sendMessage(Text.translatable(seals==7?"message.aetheria.tide.seals_ready":"message.aetheria.tide.seals_more",Integer.bitCount(seals)),true);
    }
    public void awaken(ServerPlayerEntity p){
        if(completed){p.sendMessage(Text.translatable("message.aetheria.tide.resting"),false);return;}
        if(seals!=7){p.sendMessage(Text.translatable("message.aetheria.tide.need_seals"),false);return;}
        // A Leviathan gone without dying (discarded, lost to a command) no longer holds the altar: once the place where
        // it swims is loaded and it is not there, the altar can call it again.
        if(boss!=null&&world instanceof ServerWorld sw){var there=sw.getEntity(boss);if((there==null||!there.isAlive())&&sw.shouldTickEntity(at(0,5,23))&&sw.shouldTickEntity(pos)){boss=null;markDirty();}}
        if(boss!=null){p.sendMessage(Text.translatable("message.aetheria.tide.awake"),false);return;}
        var e=OceanContent.LEVIATHAN.create(world);if(e==null)return;var spawn=at(0,5,23);e.refreshPositionAndAngles(spawn.getX()+.5,spawn.getY(),spawn.getZ()+.5,180,0);e.bind(pos,spawn);
        if(world.spawnEntity(e)){boss=e.getUuid();members.add(p.getUuid());markDirty();p.sendMessage(Text.translatable("message.aetheria.tide.awakened"),false);}
    }
    public void defeated(UUID id,net.minecraft.entity.damage.DamageSource source){
        if(completed||boss==null||!boss.equals(id))return;completed=true;markDirty();
        if(source.getAttacker() instanceof ServerPlayerEntity p)members.add(p.getUuid());
        for(var p:((ServerWorld)world).getPlayers())if(members.contains(p.getUuid())&&p.squaredDistanceTo(Vec3d.ofCenter(pos))<90*90){com.aetheria.quests.QuestService.onTrialComplete(p,"abyssal_leviathan");p.sendMessage(Text.translatable("message.aetheria.tide.freed"),false);}
    }
    public static void tick(World w,BlockPos pos,BlockState state,TideAltarBlockEntity c){
        if(w.getTime()%40!=0)return;
        for(var p:((ServerWorld)w).getPlayers())if(p.isAlive()&&p.squaredDistanceTo(Vec3d.ofCenter(pos))<62*62){
            p.addStatusEffect(new StatusEffectInstance(StatusEffects.WATER_BREATHING,160,0,true,false));
            if(c.boss!=null&&!c.completed&&!p.isCreative()&&!p.isSpectator()&&c.members.add(p.getUuid()))c.markDirty();
        }
    }
    @Override protected void writeNbt(NbtCompound n,RegistryWrapper.WrapperLookup l){super.writeNbt(n,l);n.putInt("Seals",seals);n.putBoolean("Completed",completed);if(boss!=null)n.putUuid("Boss",boss);var a=new net.minecraft.nbt.NbtList();for(var id:members)a.add(net.minecraft.nbt.NbtString.of(id.toString()));n.put("Members",a);}
    @Override protected void readNbt(NbtCompound n,RegistryWrapper.WrapperLookup l){super.readNbt(n,l);seals=n.getInt("Seals")&7;completed=n.getBoolean("Completed");boss=n.containsUuid("Boss")?n.getUuid("Boss"):null;members.clear();for(var v:n.getList("Members",8))try{members.add(UUID.fromString(v.asString()));}catch(IllegalArgumentException ignored){}}
}

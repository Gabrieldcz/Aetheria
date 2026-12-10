package com.aetheria.lair;

import com.aetheria.Aetheria;
import com.aetheria.underworld.MiniBosses;
import com.aetheria.underworld.UnderworldContent;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;

/**
 * F14: the Scorpion King's lair in the Dunas de Ossos (tools/generate_scorpion_lair.py). As with the forest lairs
 * ({@link BeastLairs}), the treasure chest carries the lair's name; when someone comes within 24 blocks of the chest of
 * a lair whose King was never beaten, he rises in the middle of the court, and once he falls there the lair stays quiet
 * for good (kept with the other lairs, in aetheria_lairs). He is the same King who wanders the sands, but the one of
 * the lair is bound to it: tagged with its key, never sent away by the wanderers' rules.
 */
public final class ScorpionLair {
    public static final String TREASURE="Tesouro do Rei Escorpi\u00e3o";
    private static final String TAG="aetheria_lair_scorpion";
    private ScorpionLair(){}

    public static void init(){
        ServerTickEvents.END_SERVER_TICK.register(ScorpionLair::tick);
        // QA (op): stand three blocks in front of the nearest lair treasure (within 6 chunks), facing the court.
        net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT.register((d,r,env)->d.register(net.minecraft.server.command.CommandManager.literal("scorpionlair")
            .requires(s->s.hasPermissionLevel(2)).then(net.minecraft.server.command.CommandManager.literal("tp").executes(ctx->{
                var p=ctx.getSource().getPlayerOrThrow();var w=p.getServerWorld();int cx=p.getBlockX()>>4,cz=p.getBlockZ()>>4;
                for(int x=cx-6;x<=cx+6;x++)for(int z=cz-6;z<=cz+6;z++){var chunk=w.getChunkManager().getWorldChunk(x,z);if(chunk==null)continue;
                    for(var be:chunk.getBlockEntities().values())if(be instanceof ChestBlockEntity chest&&chest.getCustomName()!=null&&TREASURE.equals(chest.getCustomName().getString())){
                        var facing=chest.getCachedState().get(ChestBlock.FACING);BlockPos at=chest.getPos().offset(facing,3);
                        p.teleport(w,at.getX()+.5,at.getY(),at.getZ()+.5,java.util.Set.of(),facing.asRotation(),15);
                        Aetheria.LOGGER.info("[Lair] scorpion treasure at {} facing {}",chest.getPos(),facing);return 1;}}
                Aetheria.LOGGER.info("[Lair] no scorpion treasure near {}",p.getBlockPos());return 0;}))));
        ServerLivingEntityEvents.AFTER_DEATH.register((e,src)->{
            if(!(e instanceof MiniBosses.ScorpionKing k)||!(e.getWorld() instanceof ServerWorld w))return;
            for(String t:k.getCommandTags())if(t.startsWith(TAG+":"))BeastLairs.defeated(w,Long.parseLong(t.substring(TAG.length()+1)));
        });
    }

    private static void tick(MinecraftServer server){
        if(server.getTicks()%40!=17)return;
        ServerWorld w=server.getOverworld();
        for(var p:w.getPlayers()){
            if(p.isSpectator()||p.isCreative())continue;
            int cx=p.getBlockX()>>4,cz=p.getBlockZ()>>4;
            for(int x=cx-2;x<=cx+2;x++)for(int z=cz-2;z<=cz+2;z++){
                var chunk=w.getChunkManager().getWorldChunk(x,z);
                if(chunk==null)continue;
                for(var be:chunk.getBlockEntities().values()){
                    if(!(be instanceof ChestBlockEntity chest)||chest.getCustomName()==null||!TREASURE.equals(chest.getCustomName().getString()))continue;
                    if(!DRY.contains(chest.getPos().asLong())&&drain(w,chest))DRY.add(chest.getPos().asLong());
                    if(chest.getPos().getSquaredDistance(p.getPos())>24*24)continue;
                    long key=chest.getPos().asLong();
                    if(BeastLairs.State.get(w).beaten.contains(key))continue;
                    String tag=TAG+":"+key;
                    if(!w.getEntitiesByClass(MiniBosses.ScorpionKing.class,new Box(chest.getPos()).expand(48),b->b.getCommandTags().contains(tag)).isEmpty())continue;
                    // The middle of the court: eight blocks out from the chest, the way it faces.
                    BlockPos heart=chest.getPos().offset(chest.getCachedState().get(ChestBlock.FACING),8).withY(chest.getPos().getY()-1);
                    if(wake(w,heart,tag))p.sendMessage(Text.translatable("message.aetheria.lair.wake_scorpion").formatted(Formatting.GOLD),false);
                }
            }
        }
    }

    /** Lairs whose court was found dry this run (no water in or on its ring). */
    private static final java.util.Set<Long> DRY=new java.util.HashSet<>();
    private static final int R=12;

    /**
     * The court is sunk two blocks into the dune with a low, broken wall, so a river or an oasis beside it floods it. The
     * first time a player comes near, water in the court is taken away and water on the wall's ring (out to three blocks
     * past it) becomes a bank of sand. Water still running in from further out is caught the next pass, forty ticks
     * later; returns true once a pass finds none. The court's middle lies eight blocks out from the chest, the way it
     * faces, and two blocks to the chest's left (the generator puts the chest right of the throne).
     */
    static boolean drain(ServerWorld w,ChestBlockEntity chest){
        var facing=chest.getCachedState().get(ChestBlock.FACING);
        BlockPos c=chest.getPos().offset(facing,8).offset(facing.rotateYCounterclockwise(),-2);
        int y0=chest.getPos().getY()-1,y1=chest.getPos().getY()+6,court=0,bank=0;
        var m=new BlockPos.Mutable();
        for(int dx=-R-3;dx<=R+3;dx++)for(int dz=-R-3;dz<=R+3;dz++){
            double d=Math.hypot(dx,dz);if(d>R+3)continue;
            for(int y=y0;y<=y1;y++){
                m.set(c.getX()+dx,y,c.getZ()+dz);
                if(!w.getFluidState(m).isIn(net.minecraft.registry.tag.FluidTags.WATER))continue;
                var st=w.getBlockState(m);
                if(d<R-.5){
                    if(st.contains(net.minecraft.state.property.Properties.WATERLOGGED))w.setBlockState(m,st.with(net.minecraft.state.property.Properties.WATERLOGGED,false),2);
                    else if(st.isOf(net.minecraft.block.Blocks.WATER))w.setBlockState(m,net.minecraft.block.Blocks.AIR.getDefaultState(),2);
                    else continue;
                    court++;
                }else if(st.isOf(net.minecraft.block.Blocks.WATER)){w.setBlockState(m,net.minecraft.block.Blocks.SAND.getDefaultState(),2);bank++;}
            }
        }
        if(court+bank>0)Aetheria.LOGGER.info("[Lair] scorpion court at {} drained: {} water taken, {} sand banked",c,court,bank);
        return court+bank==0;
    }

    private static boolean wake(ServerWorld w,BlockPos heart,String tag){
        var king=UnderworldContent.SCORPION_KING.create(w);if(king==null)return false;
        king.refreshPositionAndAngles(heart.getX()+.5,heart.getY(),heart.getZ()+.5,0,0);
        king.addCommandTag(tag);
        if(!w.spawnEntity(king))return false;
        w.spawnParticles(new net.minecraft.particle.BlockStateParticleEffect(net.minecraft.particle.ParticleTypes.BLOCK,net.minecraft.block.Blocks.SAND.getDefaultState()),
            king.getX(),king.getY()+.8,king.getZ(),120,1.2,.8,1.2,.1);
        w.playSound(null,heart,net.minecraft.sound.SoundEvents.BLOCK_SAND_BREAK,net.minecraft.sound.SoundCategory.HOSTILE,2F,.5F);
        Aetheria.LOGGER.info("[Lair] scorpion_king awakens at {}",heart);
        return true;
    }
}

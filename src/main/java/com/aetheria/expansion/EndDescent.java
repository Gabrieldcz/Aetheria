package com.aetheria.expansion;

import com.aetheria.city.CityWorldState;
import com.aetheria.quests.FinalCampaign;
import com.aetheria.quests.QuestDataAttachment;
import com.aetheria.quests.QuestService;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;
import static net.minecraft.server.command.CommandManager.literal;

/**
 * O verdadeiro final: quando o Ender Dragon cai e o portal de saída se abre, o céu do End se rasga e Herobrine
 * desce até a ilha principal. Acontece na primeira vez que um dragão morre num mundo, e de novo sempre que alguém no
 * End ainda tem o último capítulo por terminar. A luta em si é o encontro final de quatro fases que já existe.
 */
public final class EndDescent {
    /** Ticks entre o corpo do dragão sumir (portal aberto) e o primeiro sinal no céu. */
    private static final int DELAY=100;
    private static int due=-1;

    public static void init(){
        ServerEntityEvents.ENTITY_UNLOAD.register((entity,world)->{
            if(entity instanceof EnderDragonEntity&&entity.getRemovalReason()==Entity.RemovalReason.KILLED&&world.getRegistryKey()==World.END)dragonFell(world);
        });
        ServerTickEvents.END_SERVER_TICK.register(EndDescent::tick);
        ServerTickEvents.END_SERVER_TICK.register(EndFinale::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(s->{due=-1;EndFinale.stop();});
        CommandRegistrationCallback.EVENT.register((d,r,e)->d.register(literal("aetheria").requires(s->s.hasPermissionLevel(2))
            .then(literal("final").then(literal("descend").executes(c->{
                var w=c.getSource().getWorld();var at=c.getSource().getPosition();
                var b=summon(w,new Vec3d(at.x,w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,(int)Math.floor(at.x),(int)Math.floor(at.z)),at.z+12));
                return b==null?0:1;}))
            // O final completo onde o comando roda: o santuário, o pilar subindo, Herobrine no topo.
            .then(literal("pillar").executes(c->{
                var w=c.getSource().getWorld();var at=BlockPos.ofFloored(c.getSource().getPosition());
                EndFinale.start(w,new BlockPos(at.getX(),w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,at.getX(),at.getZ())-1,at.getZ()+20));return 1;})))));
    }

    private static void dragonFell(ServerWorld w){
        for(var p:w.getPlayers(p->p.squaredDistanceTo(0,64,0)<256*256))QuestService.onKill(p,"minecraft:ender_dragon");
        if(!wanted(w))return;
        due=w.getServer().getTicks()+DELAY;
        com.aetheria.Aetheria.LOGGER.info("[EndDescent] dragon fell; descent in {} ticks",DELAY);
    }

    /** Primeiro dragão do mundo, ou um jogador no End que não terminou o último capítulo. */
    private static boolean wanted(ServerWorld w){
        var state=CityWorldState.get(w.getServer().getOverworld());
        if(!state.endDefeated)return true;
        return w.getPlayers().stream().anyMatch(p->{var d=QuestDataAttachment.get(p);return d.isActive(FinalCampaign.QUEST)&&!FinalCampaign.complete(d);});
    }

    private static void tick(MinecraftServer s){
        if(due<0||s.getTicks()<due)return;
        due=-1;
        var w=s.getWorld(World.END);if(w==null)return;
        var state=CityWorldState.get(s.getOverworld());
        var old=state.guardians.get("end");
        if(old!=null&&w.getEntity(old) instanceof RealmBossEntity b&&b.isAlive())return;
        // Ao sul do portal de saída, para que os anéis do refúgio nunca fiquem sobre o próprio portal: o Santuário do End se ergue
        // ali, o pilar sai do chão e Herobrine aparece no topo (EndFinale, depois summonOnPillar).
        if(EndFinale.active())return;
        for(int cx=-1;cx<=2;cx++)for(int cz=0;cz<=3;cz++)w.getChunk(cx,cz);
        int y=w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,0,24);
        if(y<=w.getBottomY()+1)y=64;
        EndFinale.start(w,new BlockPos(0,y-1,24));
    }

    /** O último passo do final: Herobrine fica no cume do pilar erguido e depois desce até {@code landing}. */
    static RealmBossEntity summonOnPillar(ServerWorld w,Vec3d top,Vec3d landing){return summon(w,top,landing);}
    private static RealmBossEntity summon(ServerWorld w,Vec3d landing){return summon(w,null,landing);}
    private static RealmBossEntity summon(ServerWorld w,Vec3d perch,Vec3d landing){
        var b=RealmBosses.HEROBRINE.create(w);if(b==null)return null;
        b.addCommandTag("aetheria_final");b.addCommandTag("aetheria_end");
        if(perch!=null)b.beginDescent(perch,landing);else b.beginDescent(landing);
        if(!w.spawnEntity(b))return null;
        var state=CityWorldState.get(w.getServer().getOverworld());state.guardians.put("end",b.getUuid());state.markDirty();
        com.aetheria.Aetheria.LOGGER.info("[EndDescent] Herobrine descends uuid={} landing={}",b.getUuid(),BlockPos.ofFloored(landing));
        return b;
    }

    /** Chamado na morte do boss: o mundo se lembra do final, e todos por perto recebem o epílogo. */
    public static void defeated(RealmBossEntity b){
        if(!b.getCommandTags().contains("aetheria_end"))return;
        var s=b.getServer();if(s==null)return;
        var state=CityWorldState.get(s.getOverworld());state.endDefeated=true;state.finalDefeated=true;state.guardians.remove("end");state.markDirty();
        s.getOverworld().getPersistentStateManager().save();
        for(var p:s.getPlayerManager().getPlayerList())if(p.getWorld()==b.getWorld()&&p.squaredDistanceTo(b)<64*64)p.sendMessage(Text.translatable("message.aetheria.end.silence").formatted(net.minecraft.util.Formatting.DARK_PURPLE));
        com.aetheria.Aetheria.LOGGER.info("[EndDescent] Herobrine defeated uuid={}",b.getUuid());
        FinalCampaign.victory(b);
    }

    private EndDescent(){}
}

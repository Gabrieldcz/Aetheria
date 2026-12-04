package com.aetheria.city;
import com.aetheria.quests.*;
import com.aetheria.util.FinalEncounterRules;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.*;
import java.util.*;
import static net.minecraft.server.command.CommandManager.*;
/** O local final fixo usa o gerador de arena delimitada já existente. */
public final class FinalConvergence {
 private static int missing;
 public static void init(){
  net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT.register((d,r,e)->{
   var root=literal("final");
   root.then(literal("build").executes(c->{boolean started=SealSanctuaries.start(c.getSource().getServer(),6,true);c.getSource().sendFeedback(()->Text.translatable(started?"command.aetheria.convergence.building":"command.aetheria.generator_busy"),false);return started?1:0;}));
   root.then(literal("tp").executes(c->{var p=c.getSource().getPlayerOrThrow();if(!access(p))return 0;var site=SealSanctuaries.region(p.getServer(),6);if(site==null||!site.built()){SealSanctuaries.start(p.getServer(),6);p.sendMessage(Text.translatable("message.aetheria.convergence.forming"));return 0;}p.teleport(p.getServer().getOverworld(),site.x()+.5,site.y()+1,site.z()+16.5,Set.of(),180,0);return 1;}));
   d.register(literal("aetheria").requires(s->s.hasPermissionLevel(2)).then(root));
  });
  net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(s->missing=0);
  net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(FinalConvergence::tick);
 }
 public static boolean access(ServerPlayerEntity p){
  var data=QuestDataAttachment.get(p);var absent=FinalEncounterRules.CHAPTERS.stream().filter(q->!data.isClaimed(q)).toList();
  if(!absent.isEmpty()){p.sendMessage(Text.translatable("message.aetheria.convergence.closed",String.join(", ",absent.stream().map(q->Quests.byId(q).map(QuestDefinition::title).orElse(q)).toList())));return false;}return true;
 }
 private static void tick(MinecraftServer s){
  SealSanctuaries.tickFinal(s);if(s.getTicks()%20!=0)return;var state=CityWorldState.get(s.getOverworld());if(state.finalDefeated)return;
  var site=SealSanctuaries.region(s,6);
  if(site==null||!site.built()){if(s.getPlayerManager().getPlayerList().stream().anyMatch(p->FinalEncounterRules.access(QuestDataAttachment.get(p).claimed())))SealSanctuaries.start(s,6);return;}
  boolean needed=s.getOverworld().getPlayers().stream().anyMatch(p->p.isAlive()&&!p.isSpectator()&&p.squaredDistanceTo(Vec3d.ofCenter(new BlockPos(site.x(),site.y(),site.z())))<22*22);
  if(!needed){missing=0;return;}
  // Carrega só os chunks fixos da arena antes de procurar o UUID persistido do guardião.
  // O guardião sem mundo não espera mais aqui: a Convergência só aponta para além do portal do End.
  if(++missing%10==1)for(var p:s.getOverworld().getPlayers(p->p.squaredDistanceTo(Vec3d.ofCenter(new BlockPos(site.x(),site.y(),site.z())))<22*22))
   p.sendMessage(Text.translatable("message.aetheria.convergence.empty_throne",Text.translatable("message.aetheria.convergence.voice").formatted(net.minecraft.util.Formatting.DARK_PURPLE)).formatted(net.minecraft.util.Formatting.GRAY),true);
 }
 public static void defeated(com.aetheria.expansion.RealmBossEntity b){if(!b.getCommandTags().contains("aetheria_final"))return;var s=b.getServer();if(s==null)return;var state=CityWorldState.get(s.getOverworld());state.finalDefeated=true;state.markDirty();s.getOverworld().getPersistentStateManager().save();com.aetheria.Aetheria.LOGGER.info("[Final] world victory persisted uuid={}",b.getUuid());FinalCampaign.victory(b);}
 private FinalConvergence(){}
}

package com.aetheria.quests;
import com.aetheria.expansion.RealmBossEntity;
import com.aetheria.util.FinalEncounterRules;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.network.packet.s2c.play.*;
import net.minecraft.text.Text;
import java.util.*;
/** O marcador persistente de vitória usa o attachment de quest existente, copiado na morte. */
public final class FinalCampaign {
 public static final String QUEST="hist_08_herobrine",MARKER="__campaign_complete";
 public static final List<String> EPILOGUE=List.of(
  "Os cinco selos permanecem acesos.",
  "O guardião sem mundo abandona o silêncio.",
  "O Éter volta a correr entre as cidades.",
  "Maré devolve nomes; Cinza guarda o que aprendemos.",
  "Raiz sustenta os vivos. Memória acolhe os ausentes.",
  "Até o Vazio conserva um caminho de volta.",
  "Iara abre uma página que ninguém escreveu.",
  "O amanhã ainda nos pertence.");
 private static final Map<UUID,Integer> endings=new HashMap<>();
 public static boolean complete(PlayerQuestData d){return d.progress(MARKER,0)==1;}
 private static final java.util.Set<UUID> WON=new java.util.HashSet<>();
 /** Both the convergence and the descent report his death; the victory is counted once (F5). */
 public static void victory(RealmBossEntity boss){
  var server=boss.getServer();if(server==null||!WON.add(boss.getUuid()))return;
  for(var p:server.getPlayerManager().getPlayerList()){
   var d=QuestDataAttachment.get(p);if(p.getWorld()!=boss.getWorld()||p.squaredDistanceTo(boss)>64*64||complete(d))continue;
   endings.put(p.getUuid(),server.getTicks());
   if(!FinalEncounterRules.access(d.claimed())||!d.isActive(QUEST))continue;
   d=d.withProgress(MARKER,0,1).withProgress(QUEST,1,1);QuestDataAttachment.set(p,d);QuestService.syncToClient(p);
   com.aetheria.Aetheria.LOGGER.info("[Final] campaignComplete player={} marker={} boss={}",p.getUuid(),complete(d),boss.getUuid());
  }
  server.getPlayerManager().saveAllPlayerData();
 }
 public static void init(){
  net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(s->{endings.clear();WON.clear();});
  net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(FinalCampaign::tick);
 }
 private static void tick(MinecraftServer s){
  for(var it=endings.entrySet().iterator();it.hasNext();){var e=it.next();var p=s.getPlayerManager().getPlayer(e.getKey());int age=s.getTicks()-e.getValue();if(p==null||age>=EPILOGUE.size()*80){it.remove();continue;}if(age%80==1){int line=age/80;p.networkHandler.sendPacket(new TitleFadeS2CPacket(10,50,20));p.networkHandler.sendPacket(new TitleS2CPacket(Text.translatable("category.aetheria")));p.networkHandler.sendPacket(new SubtitleS2CPacket(Text.translatableWithFallback("campaign.aetheria.epilogue."+line,EPILOGUE.get(line))));p.sendMessage(Text.translatableWithFallback("campaign.aetheria.epilogue."+line,EPILOGUE.get(line)));com.aetheria.Aetheria.LOGGER.info("[Final] epilogue player={} line={} text={}",p.getUuid(),line+1,EPILOGUE.get(line));}}
 }
 private FinalCampaign(){}
}

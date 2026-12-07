package com.aetheria.client;

import com.aetheria.client.config.ClientPreferences;
import com.aetheria.client.hud.HudAtlas;
import com.aetheria.client.hud.HudBatch;
import com.aetheria.quests.*;
import net.fabricmc.api.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.text.Text;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Um único objetivo atual, longe dos painéis de recurso/habilidade existentes: a quest fixada no diário enquanto ela
 * está em andamento, senão o primeiro capítulo em progresso, senão a primeira quest em progresso. Toda linha quebra; a
 * caixa cresce com o texto em vez de cortá-lo.
 */
@Environment(EnvType.CLIENT)
public final class QuestTracker {
    private static final int WIDTH=208;
    private static final HudAtlas.Sprite PANEL=HudAtlas.get("panel"),GEM=HudAtlas.get("gem"),ARROW=HudAtlas.get("arrow"),BAR_TRACK=HudAtlas.get("bar_track"),BAR_FILL=HudAtlas.get("bar_fill");
    // ---- a quest fixada: um id, lembrado entre sessões no seu próprio arquivinho
    private static String pinned;
    private static Path pinFile(){return net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("aetheria-quest-pin.txt");}
    /** O id da quest que o jogador fixou, ou uma string vazia. */
    public static String pinned(){
        if(pinned==null){
            pinned="";
            try{var file=pinFile();if(Files.exists(file)){String id=Files.readString(file,StandardCharsets.UTF_8).trim();if(id.matches("[a-z0-9_]{1,96}"))pinned=id;}}
            catch(Exception error){com.aetheria.Aetheria.LOGGER.warn("[Aetheria] Could not read the pinned quest: {}",error.getMessage());}
        }
        return pinned;
    }
    /** Fixa uma quest no rastreador (um id vazio desafixa). O rastreador volta à própria escolha enquanto a quest não estiver em andamento. */
    public static void pin(String id){
        pinned=id==null||!id.matches("[a-z0-9_]{1,96}")?"":id;view=null;
        try{var file=pinFile();Files.createDirectories(file.getParent());Files.writeString(file,pinned,StandardCharsets.UTF_8);}
        catch(Exception error){com.aetheria.Aetheria.LOGGER.warn("[Aetheria] Could not save the pinned quest: {}",error.getMessage());}
    }

    public static void render(DrawContext c, RenderTickCounter ticks) {
        var mc = MinecraftClient.getInstance();
        if (!ClientPreferences.get().questTracker || mc.player == null || mc.player.isSpectator() || mc.options.hudHidden || mc.currentScreen != null) return;
        var p = ClientQuests.get();
        int screenWidth=c.getScaledWindowWidth();
        if (screenWidth < 400) return;
        // Tudo menos a linha da bússola só muda com uma sincronização de quest, a janela ou a atribuição de tecla: em cache.
        String key=AetheriaClient.questKeyLabel().getString();
        var v=view;
        if (v==null || v.sync!=p || v.locations!=ClientQuests.locations() || v.key.equals(key)==false || v.world!=(mc.world==null?null:mc.world.getRegistryKey())) view=v=build(mc,p,key);
        if (v==null || v.quest==null) return;
        // A linha da bússola segue o jogador: refeita quando a posição de bloco, a dimensão ou o alvo mudam.
        long at=mc.player.getBlockPos().asLong();var dimension=mc.world.getRegistryKey();
        if (v.navigation==null || v.navAt!=at || v.navDimension!=dimension) {
            String text=v.destination==null?Text.translatable("ui.aetheria.quest.follow_clue").getString():navigation(v.destination,dimension.getValue().toString(),mc.player.getX(),mc.player.getZ());
            v.navigation=mc.textRenderer.wrapLines(Text.literal(text),WIDTH-30);v.navAt=at;v.navDimension=dimension;
        }
        // under the row of states and effects (the mod's, or the game's own when the mod's HUD is off)
        int x=screenWidth-WIDTH-6,y=com.aetheria.client.ResourceHud.active()?Math.max(6,com.aetheria.client.hud.EffectRow.bottom()):mc.player.getStatusEffects().stream().anyMatch(net.minecraft.entity.effect.StatusEffectInstance::shouldShowIcon)?58:6;
        boolean bar=v.count>1&&!v.done;
        int height=v.textHeight+20+(bar?7:0)+v.statusLines.size()*10+v.navigation.size()*10;
        float alpha=Math.clamp(ClientPreferences.get().opacity,.4F,1);int tone=HudBatch.alpha(0xffffffff,alpha);
        var b=HudBatch.shared();var font=mc.textRenderer;b.begin(c);
        b.panel(PANEL,x,y,x+WIDTH,y+height,8,tone);
        // A gem in the colour of the quest's group, as in the journal; gold when the quest is the pinned one.
        b.draw(GEM,x+11,y+11,1,HudBatch.alpha(v.pinned?0xffe8c46a:0xff000000|QuestGroups.of(v.quest.id()).color,alpha));
        float lineY=y+7;
        for(var line:v.titleLines){b.text(font,line,x+18,lineY,1,0,HudBatch.alpha(0xffe8c46a,alpha),true);lineY+=10;}
        for(var line:v.objectiveLines){b.text(font,line,x+9,lineY,1,0,HudBatch.alpha(0xffe9e0cc,alpha),false);lineY+=10;}
        if(bar){b.bar(BAR_TRACK,BAR_FILL,x+WIDTH/2F,lineY+3,WIDTH-18,1,v.progress/(float)v.count,0,HudBatch.alpha(0xffe8c46a,alpha),0,tone);lineY+=7;}
        lineY+=2;
        for(var line:v.statusLines){b.text(font,line,x+9,lineY,1,0,HudBatch.alpha(0xffb9ad9c,alpha),false);lineY+=10;}
        lineY+=2;
        // The arrow turns toward the place while the player is in its dimension.
        if(v.destination!=null&&v.destination.dimension().equals(dimension.getValue().toString())&&!v.navigation.isEmpty())
            b.turned(ARROW,x+13,lineY+4,.8F,com.aetheria.comfort.ComfortRules.arrow(v.destination.x()-mc.player.getX(),v.destination.z()-mc.player.getZ(),mc.player.getYaw(ticks.getTickDelta(true))),tone);
        else if(!v.navigation.isEmpty())b.draw(GEM,x+13,lineY+4,.7F,HudBatch.alpha(0xffe8c46a,alpha));
        for(var line:v.navigation){b.text(font,line,x+21,lineY,1,0,HudBatch.alpha(0xffe8c46a,alpha),false);lineY+=10;}
        b.finish();
    }
    private static String tr(String key,Object... args){return Text.translatable(key,args).getString();}
    /** A linha da bússola de {@link StoryLocations#navigation} no idioma do próprio jogador: mesmas regras, mesmos limites. */
    private static String navigation(StoryLocations.Anchor a,String dimension,double x,double z){
        if(!a.dimension().equals(dimension))return tr("ui.aetheria.quest.nav.dimension",tr("ui.aetheria.quest.nav.dim."+(a.dimension().equals("minecraft:the_end")?"end":a.dimension().equals("minecraft:the_nether")?"nether":a.dimension().equals("aetheria:olympus")?"olympus":"overworld")));
        double dx=a.x()-x,dz=a.z()-z;
        String direction=(dz< -3?tr("ui.aetheria.quest.nav.north"):dz>3?tr("ui.aetheria.quest.nav.south"):"")+(dx>3?tr("ui.aetheria.quest.nav.east"):dx< -3?tr("ui.aetheria.quest.nav.west"):"");
        return tr("ui.aetheria.quest.nav.distance",direction.isEmpty()?tr("ui.aetheria.quest.nav.here"):direction,Math.round(Math.hypot(dx,dz)));
    }
    private static final class View {
        Object sync,locations;String key;QuestDefinition quest;boolean pinned,done;int progress,count;
        java.util.List<net.minecraft.text.OrderedText> titleLines,objectiveLines,statusLines,navigation;int textHeight;StoryLocations.Anchor destination;
        long navAt;Object navDimension;Object world;
    }
    private static View view;
    private static View build(MinecraftClient mc,com.aetheria.network.QuestSyncPayload p,String key){
        var v=new View();v.sync=p;v.locations=ClientQuests.locations();v.key=key;v.world=mc.world==null?null:mc.world.getRegistryKey();
        String chosen=QuestGroups.tracked(p.active(),pinned());
        var q = chosen==null?null:Quests.byId(chosen).orElse(null);
        // Um id de quest que o catálogo não conhece mais (um data pack foi removido): voltar para o primeiro que ele conhece.
        if(q==null)q=p.active().stream().sorted(java.util.Comparator.comparing((String id)->!id.startsWith("hist_")).thenComparing(id->id)).map(Quests::byId).flatMap(java.util.Optional::stream).findFirst().orElse(null);
        v.quest=q;if(q==null)return v;
        v.pinned=q.id().equals(pinned());
        int i=0; while(i<q.objectives().size()-1 && p.progress().getOrDefault(PlayerQuestData.key(q.id(),i),0)>=q.objectives().get(i).count())i++;
        var step=q.objectives().get(i); int progress=Math.min(step.count(),p.progress().getOrDefault(PlayerQuestData.key(q.id(),i),0));
        v.titleLines=mc.textRenderer.wrapLines(QuestScreen.questTitle(q),WIDTH-27);
        v.objectiveLines=mc.textRenderer.wrapLines(QuestScreen.objectiveText(step),WIDTH-18);
        v.progress=progress;v.count=step.count();
        v.textHeight=(v.titleLines.size()+v.objectiveLines.size())*10;
        var data = new PlayerQuestData(p.active(), p.claimed(), p.progress());
        String status=(QuestRules.isComplete(q,data) ? QuestScreen.claimWhere(q).getString() : progress+" / "+step.count())+" ["+key+"]"
            +(q.objectives().size()>1?"  ·  "+Text.translatable("ui.aetheria.quest.step",i+1,q.objectives().size()).getString():"");
        v.done=QuestRules.isComplete(q,data);
        v.statusLines=mc.textRenderer.wrapLines(Text.literal(status),WIDTH-18);
        StoryLocations.Anchor destination=null;
        if(step.type()==QuestObjectiveType.REACH_LOCATION||step.type()==QuestObjectiveType.INTERACT_RITUAL||step.type()==QuestObjectiveType.DEFEND_POINT)destination=StoryLocations.resolve(step.target(),ClientQuests.locations());
        else if(step.type()==QuestObjectiveType.TALK_NPC||step.type()==QuestObjectiveType.DELIVER_ITEM)destination=ClientQuests.locations().get("npc:"+(step.type()==QuestObjectiveType.TALK_NPC?step.target():step.npc()));
        else if(step.type()==QuestObjectiveType.DEFEAT_BOSS&&q.id().startsWith("sky_")){
            // No topo, apontar para o templo de Zeus; em qualquer outro lugar, para o altar-portal que leva até lá.
            var summit=ClientQuests.locations().get("aetheria:olympus_summit");
            destination=summit!=null&&mc.world!=null&&mc.world.getRegistryKey().getValue().toString().equals(summit.dimension())?summit:ClientQuests.locations().get("aetheria:olympus");}
        else if(q.id().equals(FinalCampaign.QUEST)&&step.type()==QuestObjectiveType.KILL_MOB)destination=ClientQuests.locations().get("aetheria:end_sanctuary");
        else if(step.type()==QuestObjectiveType.DEFEAT_BOSS&&q.id().equals("sub_05_cronos"))destination=ClientQuests.locations().get("aetheria:tartarus");
        else if(step.type()==QuestObjectiveType.DEFEAT_BOSS&&q.id().startsWith("sub_"))destination=ClientQuests.locations().get("aetheria:asphodel");
        else if(step.type()==QuestObjectiveType.DEFEAT_BOSS&&q.id().startsWith("hist_"))destination=ClientQuests.locations().get(switch(q.id()){case "hist_03_selo_memoria"->"aetheria:seal_1";case "hist_05_selo_mare"->"aetheria:seal_3";case "hist_06_selo_raiz"->"aetheria:seal_4";case "hist_07_selo_vazio"->"aetheria:seal_5";case "hist_08_herobrine"->"aetheria:end_sanctuary";default->"aetheria:seal_2";});
        v.destination=destination;
        return v;
    }
    private QuestTracker() {}
}

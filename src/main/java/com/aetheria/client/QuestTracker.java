package com.aetheria.client;

import com.aetheria.client.config.ClientPreferences;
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
 * A single current objective, away from the existing resource/skill panels: the quest pinned in the journal while it
 * is under way, otherwise the first chapter in progress, otherwise the first quest in progress. Every line wraps; the
 * box grows with its text instead of cutting it.
 */
@Environment(EnvType.CLIENT)
public final class QuestTracker {
    private static final int WIDTH=208;
    // ---- the pinned quest: one id, remembered between sessions in its own small file
    private static String pinned;
    private static Path pinFile(){return net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("aetheria-quest-pin.txt");}
    /** The id of the quest the player pinned, or an empty string. */
    public static String pinned(){
        if(pinned==null){
            pinned="";
            try{var file=pinFile();if(Files.exists(file)){String id=Files.readString(file,StandardCharsets.UTF_8).trim();if(id.matches("[a-z0-9_]{1,96}"))pinned=id;}}
            catch(Exception error){com.aetheria.Aetheria.LOGGER.warn("[Aetheria] Could not read the pinned quest: {}",error.getMessage());}
        }
        return pinned;
    }
    /** Pins a quest to the tracker (an empty id unpins). The tracker falls back to its own choice while the quest is not under way. */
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
        // Everything but the compass line only changes with a quest sync, the window or the key binding: cached.
        String key=AetheriaClient.questKeyLabel().getString();
        var v=view;
        if (v==null || v.sync!=p || v.locations!=ClientQuests.locations() || v.key.equals(key)==false || v.world!=(mc.world==null?null:mc.world.getRegistryKey())) view=v=build(mc,p,key);
        if (v==null || v.quest==null) return;
        // The compass line follows the player: rebuilt when the block position, the dimension or the target changes.
        long at=mc.player.getBlockPos().asLong();var dimension=mc.world.getRegistryKey();
        if (v.navigation==null || v.navAt!=at || v.navDimension!=dimension) {
            String text=v.destination==null?Text.translatable("ui.aetheria.quest.follow_clue").getString():navigation(v.destination,dimension.getValue().toString(),mc.player.getX(),mc.player.getZ());
            v.navigation=mc.textRenderer.wrapLines(Text.literal(text),WIDTH-12);v.navAt=at;v.navDimension=dimension;
        }
        int x=screenWidth-WIDTH-6,y=Math.max(82,Math.round(6+ResourceHud.HEIGHT*ClientPreferences.get().hudScale)+8);
        int height=v.textHeight+16+v.statusLines.size()*10+v.navigation.size()*10;
        c.fill(x,y,x+WIDTH,y+height,0x99201c18);
        // A stripe in the colour of the quest's group, as in the journal; gold when the quest is the pinned one.
        c.fill(x,y,x+2,y+height,v.pinned?0xffe8c46a:QuestGroups.of(v.quest.id()).color);
        int lineY=y+5;
        for(var line:v.titleLines){c.drawText(mc.textRenderer,line,x+6,lineY,0xffe8c46a,false);lineY+=10;}
        for(var line:v.objectiveLines){c.drawText(mc.textRenderer,line,x+6,lineY,0xffe2d8c3,false);lineY+=10;}
        lineY+=2;
        for(var line:v.statusLines){c.drawText(mc.textRenderer,line,x+6,lineY,0xffb1a596,false);lineY+=10;}
        lineY+=2;
        for(var line:v.navigation){c.drawText(mc.textRenderer,line,x+6,lineY,0xffe8c46a,false);lineY+=10;}
    }
    private static String tr(String key,Object... args){return Text.translatable(key,args).getString();}
    /** The compass line of {@link StoryLocations#navigation} in the player's own language: same rules, same thresholds. */
    private static String navigation(StoryLocations.Anchor a,String dimension,double x,double z){
        if(!a.dimension().equals(dimension))return tr("ui.aetheria.quest.nav.dimension",tr("ui.aetheria.quest.nav.dim."+(a.dimension().equals("minecraft:the_end")?"end":a.dimension().equals("minecraft:the_nether")?"nether":a.dimension().equals("aetheria:olympus")?"olympus":"overworld")));
        double dx=a.x()-x,dz=a.z()-z;
        String direction=(dz< -3?tr("ui.aetheria.quest.nav.north"):dz>3?tr("ui.aetheria.quest.nav.south"):"")+(dx>3?tr("ui.aetheria.quest.nav.east"):dx< -3?tr("ui.aetheria.quest.nav.west"):"");
        return tr("ui.aetheria.quest.nav.distance",direction.isEmpty()?tr("ui.aetheria.quest.nav.here"):direction,Math.round(Math.hypot(dx,dz)));
    }
    private static final class View {
        Object sync,locations;String key;QuestDefinition quest;boolean pinned;
        java.util.List<net.minecraft.text.OrderedText> titleLines,objectiveLines,statusLines,navigation;int textHeight;StoryLocations.Anchor destination;
        long navAt;Object navDimension;Object world;
    }
    private static View view;
    private static View build(MinecraftClient mc,com.aetheria.network.QuestSyncPayload p,String key){
        var v=new View();v.sync=p;v.locations=ClientQuests.locations();v.key=key;v.world=mc.world==null?null:mc.world.getRegistryKey();
        String chosen=QuestGroups.tracked(p.active(),pinned());
        var q = chosen==null?null:Quests.byId(chosen).orElse(null);
        // A quest id the catalogue no longer knows (a data pack was removed): fall back to the first one it does know.
        if(q==null)q=p.active().stream().sorted(java.util.Comparator.comparing((String id)->!id.startsWith("hist_")).thenComparing(id->id)).map(Quests::byId).flatMap(java.util.Optional::stream).findFirst().orElse(null);
        v.quest=q;if(q==null)return v;
        v.pinned=q.id().equals(pinned());
        int i=0; while(i<q.objectives().size()-1 && p.progress().getOrDefault(PlayerQuestData.key(q.id(),i),0)>=q.objectives().get(i).count())i++;
        var step=q.objectives().get(i); int progress=Math.min(step.count(),p.progress().getOrDefault(PlayerQuestData.key(q.id(),i),0));
        v.titleLines=mc.textRenderer.wrapLines(QuestScreen.questTitle(q),WIDTH-12);
        v.objectiveLines=mc.textRenderer.wrapLines(QuestScreen.objectiveText(step),WIDTH-12);
        v.textHeight=(v.titleLines.size()+v.objectiveLines.size())*10;
        var data = new PlayerQuestData(p.active(), p.claimed(), p.progress());
        String status=(QuestRules.isComplete(q,data) ? Text.translatable("ui.aetheria.quest.claim_in_journal").getString() : progress+" / "+step.count())+" ["+key+"]"
            +(q.objectives().size()>1?"  ·  "+Text.translatable("ui.aetheria.quest.step",i+1,q.objectives().size()).getString():"");
        v.statusLines=mc.textRenderer.wrapLines(Text.literal(status),WIDTH-12);
        StoryLocations.Anchor destination=null;
        if(step.type()==QuestObjectiveType.REACH_LOCATION||step.type()==QuestObjectiveType.INTERACT_RITUAL||step.type()==QuestObjectiveType.DEFEND_POINT)destination=StoryLocations.resolve(step.target(),ClientQuests.locations());
        else if(step.type()==QuestObjectiveType.TALK_NPC||step.type()==QuestObjectiveType.DELIVER_ITEM)destination=ClientQuests.locations().get("npc:"+(step.type()==QuestObjectiveType.TALK_NPC?step.target():step.npc()));
        else if(step.type()==QuestObjectiveType.DEFEAT_BOSS&&q.id().startsWith("sky_")){
            // On the summit, point at Zeus's temple; anywhere else, at the gate altar that lifts you there.
            var summit=ClientQuests.locations().get("aetheria:olympus_summit");
            destination=summit!=null&&mc.world!=null&&mc.world.getRegistryKey().getValue().toString().equals(summit.dimension())?summit:ClientQuests.locations().get("aetheria:olympus");}
        else if(step.type()==QuestObjectiveType.DEFEAT_BOSS&&q.id().equals("sub_05_cronos"))destination=ClientQuests.locations().get("aetheria:tartarus");
        else if(step.type()==QuestObjectiveType.DEFEAT_BOSS&&q.id().startsWith("sub_"))destination=ClientQuests.locations().get("aetheria:asphodel");
        else if(step.type()==QuestObjectiveType.DEFEAT_BOSS&&q.id().startsWith("hist_"))destination=ClientQuests.locations().get(switch(q.id()){case "hist_03_selo_memoria"->"aetheria:seal_1";case "hist_05_selo_mare"->"aetheria:seal_3";case "hist_06_selo_raiz"->"aetheria:seal_4";case "hist_07_selo_vazio"->"aetheria:seal_5";case "hist_08_herobrine"->"aetheria:seal_6";default->"aetheria:seal_2";});
        v.destination=destination;
        return v;
    }
    private QuestTracker() {}
}

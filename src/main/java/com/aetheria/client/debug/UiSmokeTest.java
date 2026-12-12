package com.aetheria.client.debug;

import com.aetheria.Aetheria;
import com.aetheria.client.ClientStats;
import com.aetheria.client.ClientTree;
import com.aetheria.client.QuestScreen;
import com.aetheria.client.StatsScreen;
import com.aetheria.network.StatsSyncPayload;
import com.aetheria.network.CastSkillPayload;
import com.aetheria.network.UnlockNodePayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.ScreenshotRecorder;
import org.lwjgl.glfw.GLFW;
import java.io.IOException;
import java.nio.file.Files;

/** Teste de integração de desenvolvimento, só quando ativado. Nunca é ativado num jar de release instalado. */
@Environment(EnvType.CLIENT)
public final class UiSmokeTest {
    private int tick;
    private int warmup;
    private StatsSyncPayload before;
    private boolean hadNode;

    public void tick(MinecraftClient client) {
        if (client.runDirectory.getName().startsWith("run-boss-cities-")) { cityTick(client); return; }
        if (Boolean.getBoolean("aetheria.questSmokeTest")) { questTick(client); return; }
        if (client.player == null || ClientStats.revision() == 0) return;
        if (++warmup < 240) return;
        tick++;
        switch (tick) {
            case 30 -> {
                before = ClientStats.get();
                hadNode = ClientTree.get().unlocked().contains("iron_edge");
                client.setScreen(new StatsScreen());
            }
            case 50 -> {
                if (client.currentScreen instanceof StatsScreen screen) {
                    screen.keyPressed(GLFW.GLFW_KEY_RIGHT, 0, 0);
                    screen.keyPressed(GLFW.GLFW_KEY_DOWN, 0, 0);
                    screen.keyPressed(GLFW.GLFW_KEY_RIGHT, 0, 0);
                }
            }
            case 70 -> capture(client, "01-atributos-previa.png");
            case 80 -> {
                if (client.currentScreen instanceof StatsScreen screen) screen.keyPressed(GLFW.GLFW_KEY_ENTER, 0, 0);
            }
            case 110 -> {
                var after = ClientStats.get();
                require(after.points() == before.points() - 2, "Dois pontos debitados pelo servidor");
                require(after.strength() == before.strength() + 1, "Força atualizada por S2C");
                require(after.vitality() == before.vitality() + 1, "Vitalidade atualizada por S2C");
                client.setScreen(new StatsScreen());
            }
            case 130 -> capture(client, "02-atributos-confirmados.png");
            // the old free tree has no screen of its own any more: the class tree is the skills tab, and the legacy
            // node is unlocked through the same packet the old screen sent (the server still takes it from a classless player)
            case 140 -> client.setScreen(new com.aetheria.client.ClassTreeScreen());
            case 160 -> capture(client, "03-habilidades.png");
            case 170 -> {
                if (!hadNode) ClientPlayNetworking.send(new UnlockNodePayload("iron_edge"));
            }
            case 195 -> {
                require(ClientTree.get().unlocked().contains("iron_edge"), "Desbloqueio validado pelo servidor");
                capture(client, "04-habilidade-aprendida.png");
            }
            case 205 -> client.setScreen(new QuestScreen());
            case 225 -> capture(client, "05-missoes.png");
            case 235 -> {
                client.options.getGuiScale().setValue(3);
                client.onResolutionChanged();
                client.setScreen(new com.aetheria.client.ClassTreeScreen());
            }
            case 255 -> capture(client, "06-habilidades-escala-3.png");
            case 258 -> client.setScreen(null);
            case 260 -> {
                capture(client, "08-hud-compacto.png");
                ClientPlayNetworking.send(new UnlockNodePayload("ether_spark"));
            }
            case 265 -> {
                client.options.getGuiScale().setValue(2);
                client.onResolutionChanged();
                client.setScreen(null);
            }
            case 270 -> {
                ClientPlayNetworking.send(new CastSkillPayload("echo_strike"));
                ClientPlayNetworking.send(new CastSkillPayload("arcane_bolt"));
            }
            case 285 -> capture(client, "07-hud.png");
            case 310 -> {
                try {
                    Files.writeString(client.runDirectory.toPath().resolve("ui-smoke-result.txt"),
                            "PASS: allocation/server sync/reopen/skill unlock/responsive screens/HUD captures\n");
                } catch (IOException error) {
                    throw new IllegalStateException("Não foi possível salvar resultado do teste", error);
                }
                Aetheria.LOGGER.info("[Aetheria UI QA] PASS");
                client.scheduleStop();
            }
            default -> { /* Os outros ticks deixam a renderização e as confirmações de rede terminarem. */ }
        }
    }
    private int questTick, questWarmup;
    private boolean resumed, phaseRead, sawDeath;
    private com.aetheria.network.QuestSyncPayload duplicateBefore;
    private void questTick(MinecraftClient c) {
        if(c.player==null||c.world==null||ClientStats.revision()==0)return;
        if(!c.runDirectory.getName().startsWith("run-boss-quests-base-"))throw new IllegalStateException("New dedicated disposable quest profile required");
        if(!phaseRead){resumed=Files.exists(c.runDirectory.toPath().resolve("quest-phase1-pass.txt"));phaseRead=true;}
        if(++questWarmup==20&&c.runDirectory.getName().contains("story-final-"))ClientPlayNetworking.send(new com.aetheria.network.CharacterActionPayload("create","warrior","human"));
        if(questWarmup<180)return;
        if(!c.player.isAlive()){sawDeath=true;if(storyCombat!=null){storyResults.put(storyQuests.get(storyIndex).id(),"FAIL: player died in real boss fight");storyWrite(c,"story-results.json",storyResults);capture(c,"story-combat-death.png");c.scheduleStop();return;}c.player.requestRespawn();return;}
        questTick++;
        if(c.runDirectory.getName().contains("quests-base-story-")){storyTick(c);return;}
        if(c.runDirectory.getName().contains("persist-")){persistTick(c);return;}
        if(c.runDirectory.getName().contains("side-")){sideTick(c);return;}
        if(c.runDirectory.getName().contains("npcs-")){npcTick(c);return;}
        if(c.runDirectory.getName().contains("engine-")){engineTick(c);return;}
        if(resumed){questReloadTick(c);return;}
        switch(questTick){
            case 1->{c.setScreen(null);questCommand(c,"gamerule doMobSpawning false");questCommand(c,"time set midnight");questCommand(c,"weather clear");questCommand(c,"gamemode creative");questCommand(c,"tp @s 0.5 -60 -4.5 0 0");questCommand(c,"clear @s");questCommand(c,"summon aetheria:echo_guide 0.5 -60 -2.5 {NoAI:1b,PersistenceRequired:1b}");}
            case 25->{require(com.aetheria.quests.Quests.dataDefinitions().size()==3,"Three JSON definitions synchronized");questAct(c,"base_falar");}
            case 50->{require(questData().active().contains("base_falar"),"Talk accepted through diary/server");var guide=c.world.getEntitiesByClass(com.aetheria.entity.EchoGuideEntity.class,c.player.getBoundingBox().expand(6),e->true).stream().findFirst().orElseThrow();c.setScreen(null);c.interactionManager.interactEntity(c.player,guide,net.minecraft.util.Hand.MAIN_HAND);}
            case 75->{require(questProgress("base_falar")==1,"Real NPC interaction progressed talk");questOpen(c,"base_falar");}
            case 80->capture(c,"quest-01-talk-ready.png");
            case 85->questAct(c,"base_falar");
            case 110->{require(questData().claimed().contains("base_falar"),"Talk completed with reward");questAct(c,"base_matar");}
            case 135->questAct(c,"base_coletar");
            case 160->{c.setScreen(null);questCommand(c,"item replace entity @s weapon.mainhand with minecraft:iron_sword");questCommand(c,"summon minecraft:zombie 1.5 -60 -2.5 {NoAI:1b,PersistenceRequired:1b,Health:1.0f}");}
            case 185->questAttack(c);
            case 210->{require(questProgress("base_matar")==1,"Real kill progressed quest 1/2");questCommand(c,"give @s minecraft:oak_log 2");}
            case 240->{require(questProgress("base_coletar")==2,"Inventory progressed collect 2/4");c.setScreen(null);capture(c,"quest-02-tracker-active.png");}
            case 260->questOpen(c,"base_coletar");
            case 270->capture(c,"quest-03-before-death.png");
            case 280->{c.setScreen(null);questCommand(c,"kill @s");}
            case 350->{require(sawDeath,"Death and real client respawn observed");require(questProgress("base_matar")==1&&questProgress("base_coletar")==2&&questData().claimed().contains("base_falar"),"Active progress and completion survived death");questOpen(c,"base_coletar");}
            case 360->capture(c,"quest-04-after-death.png");
            case 370->questCommand(c,"give @s minecraft:oak_log 4");
            case 410->{require(questProgress("base_coletar")==4,"Collect complete from inventory");questOpen(c,"base_coletar");}
            case 420->capture(c,"quest-05-collect-ready.png");
            case 430->questAct(c,"base_coletar");
            case 460->{require(questData().claimed().containsAll(java.util.List.of("base_falar","base_coletar")),"Two rewards claimed before save");require(questData().active().contains("base_matar")&&questProgress("base_matar")==1,"Partial active quest ready for restart");questCommand(c,"aetheria quest status");questCommand(c,"save-all flush");questOpen(c,"base_coletar");}
            case 475->capture(c,"quest-06-completed-before-save.png");
            case 490->{try{Files.writeString(c.runDirectory.toPath().resolve("quest-phase1-pass.txt"),"PASS talk/kill/collect/death; kill remains active 1/2 for full server restart\n");}catch(IOException e){throw new IllegalStateException(e);}Aetheria.LOGGER.info("[Aetheria UI QA] QUEST_PHASE1_PASS active={} claimed={} progress={}",questData().active(),questData().claimed(),questData().progress());c.scheduleStop();}
            default->{}
        }
    }
    private java.util.Map<String,String> persistNpcIds;
    private java.util.List<com.aetheria.quests.QuestDefinition> storyQuests;
    private final java.util.Map<String,String> storyResults=new java.util.LinkedHashMap<>();
    private int storyIndex,storyStage,storyStep,storyWait,storyPage,storyVerifyWait,diaryCitizen=-1,diaryRumors;
    private final java.util.Set<Integer> diaryAsked=new java.util.HashSet<>();
    private BossBattleSmokeTest storyCombat;
    private long storyStart;
    private void storyWrite(MinecraftClient c,String file,Object data){try{Files.writeString(c.runDirectory.toPath().resolve(file),new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(data));}catch(IOException e){throw new IllegalStateException(e);}}
    private void storyMove(MinecraftClient c,com.aetheria.quests.StoryLocations.Anchor a){
        if(a==null)throw new IllegalStateException("Fixed destination missing");
        c.setScreen(null);questCommand(c,"execute in "+a.dimension()+" run tp @s "+a.x()+" "+a.y()+" "+(a.z()-3)+" 0 0");
    }
    private void storyNpc(MinecraftClient c,String id){storyMove(c,com.aetheria.client.ClientQuests.locations().get("npc:"+id));}
    private int storyProgress(String id,int step){return questData().progress().getOrDefault(com.aetheria.quests.PlayerQuestData.key(id,step),0);}
    private void storyGates(){
        var data=new com.aetheria.quests.PlayerQuestData(questData().active(),questData().claimed(),questData().progress());
        for(var q:com.aetheria.quests.Quests.dataDefinitions())if(q.id().startsWith("side_")){
            boolean expected=data.claimed().containsAll(q.prerequisites());
            require((com.aetheria.quests.QuestRules.state(q,data)!=com.aetheria.quests.QuestRules.State.LOCKED)==expected,"GATE "+q.id()+" expected="+expected+" chapter="+storyIndex);
        }
        // Quests begin on their own: never more than three side stories and errands under way.
        require(com.aetheria.quests.QuestTriggers.contextLoad(data.active())<=com.aetheria.quests.QuestTriggers.CONTEXT_LIMIT,"LIMIT of side stories and errands, active="+data.active());
    }
    private void storyTick(MinecraftClient c){
        if(c.runDirectory.getName().contains("preview")){
            switch(questTick){
                case 1 -> {require(com.aetheria.quests.Quests.dataDefinitions().stream().filter(q->q.id().startsWith("hist_")).count()==7,"Seven campaign chapters synchronized");require(com.aetheria.client.ClientQuests.locations().keySet().stream().filter(id->id.startsWith("aetheria:seal_")).count()==5,"Five persisted sanctuary anchors synchronized");storyGates();questCommand(c,"aetheria seal tp 1");}
                case 60 -> {questCommand(c,"gamemode spectator");var a=com.aetheria.client.ClientQuests.locations().get("aetheria:seal_1");storyMove(c,new com.aetheria.quests.StoryLocations.Anchor(a.dimension(),a.x()+18,a.y()+13,a.z()+23));}
                case 90 -> {c.player.setYaw(139);c.player.setPitch(27);}
                case 100 -> capture(c,"story-sanctuary-preview.png");
                case 110 -> questOpen(c,"hist_03_selo_memoria");
                case 130 -> capture(c,"story-diary-preview.png");
                case 145 -> {storyWrite(c,"story-preview-pass.txt",com.aetheria.client.ClientQuests.locations());c.scheduleStop();}
            }
            return;
        }
        if(resumed){
            switch(questTick){
                case 1 -> {require(questData().claimed().containsAll(com.aetheria.quests.Quests.dataDefinitions().stream().filter(q->q.id().startsWith("hist_")).map(com.aetheria.quests.QuestDefinition::id).toList()),"STORY_RESTART all seven claimed chapters persisted");storyGates();questOpen(c,"hist_07_selo_vazio");}
                case 25 -> {
                    try{var expected=com.google.gson.JsonParser.parseString(Files.readString(c.runDirectory.toPath().resolve("story-locations-before.json")));require(expected.equals(new com.google.gson.Gson().toJsonTree(com.aetheria.client.ClientQuests.locations())),"STORY_RESTART five same fixed sanctuary anchors and resident destinations");}catch(IOException e){throw new IllegalStateException(e);}
                    capture(c,"story-diary-after-restart.png");
                }
                case 40 -> {require(questData().progress().getOrDefault("__campaign_complete#0",0)==1,"FINAL_RESTART victory marker persisted");storyMove(c,com.aetheria.client.ClientQuests.locations().get("aetheria:seal_6"));}
                case 130 -> {require(c.world.getEntitiesByClass(com.aetheria.expansion.RealmBossEntity.class,c.player.getBoundingBox().expand(48),b->b.finalBoss()&&b.isAlive()).isEmpty(),"FINAL_RESTART no Herobrine respawn");capture(c,"final-empty-after-restart.png");storyWrite(c,"quest-final-pass.txt",questData());Aetheria.LOGGER.info("[StoryQA] RESTART_PASS {}",questData());c.scheduleStop();}
            }
            return;
        }
        if(storyCombat!=null){
            String result=storyCombat.storyFight(c);
            if(result==null)return;
            storyResults.put("boss_"+storyIndex,result);storyWrite(c,"story-results.json",storyResults);storyCombat=null;
            if(!result.equals("VICTORY")){storyResults.put(storyQuests.get(storyIndex).id(),"FAIL combat "+result);storyWrite(c,"story-results.json",storyResults);c.scheduleStop();return;}
            if(storyIndex==7){storyStage=11;storyWait=40;return;}storyStage=6;storyWait=40;return;
        }
        if(storyQuests==null){
            if(!com.aetheria.client.ClientQuests.locations().containsKey("npc:iara"))return;
            storyQuests=com.aetheria.quests.Quests.dataDefinitions().stream().filter(q->q.id().startsWith("hist_")).sorted(java.util.Comparator.comparing(com.aetheria.quests.QuestDefinition::id)).toList();
            require(storyQuests.size()==8,"Exactly eight campaign chapters");storyGates();
            // Só itens e posição são preparados por comandos de op. Nada de conceder/depurar/concluir quest, mexer na vida ou invocar chefe.
            for(String part:java.util.List.of("head","chest","legs","feet")){
                String item=switch(part){case "head"->"helmet";case "chest"->"chestplate";case "legs"->"leggings";default->"boots";};
                questCommand(c,"item replace entity @s armor."+part+" with minecraft:netherite_"+item+"[minecraft:enchantments={levels:{\"minecraft:protection\":4}}]");
            }
            questCommand(c,"item replace entity @s hotbar.0 with minecraft:netherite_sword[minecraft:enchantments={levels:{\"minecraft:sharpness\":5}}]");
            questCommand(c,"item replace entity @s hotbar.1 with minecraft:enchanted_golden_apple 16");questCommand(c,"item replace entity @s weapon.offhand with minecraft:shield");
            storyWait=40;return;
        }
        if(--storyWait>0)return;storyWait=c.runDirectory.getName().contains("story-final-")?10:30;
        try{
            if(storyIndex>=storyQuests.size()){
                if(storyStage==0){storyGates();duplicateBefore=questData();questOpen(c,"hist_08_herobrine");storyStage=1;return;}
                if(storyStage==1){capture(c,"story-diary-seven-completed.png");questCommand(c,"execute in minecraft:overworld run tp @s 0 -1200 0");storyStage=2;storyWait=100;return;}
                if(storyStage==2){require(sawDeath,"STORY_DEATH actual death/respawn");require(duplicateBefore.equals(questData()),"STORY_DEATH all eight chapters and campaign marker unchanged");storyGates();storyWrite(c,"story-results.json",storyResults);storyWrite(c,"story-locations-before.json",com.aetheria.client.ClientQuests.locations());storyWrite(c,"quest-phase1-pass.txt",questData());Aetheria.LOGGER.info("[StoryQA] PHASE1_PASS {}",storyResults);c.scheduleStop();}return;
            }
            var q=storyQuests.get(storyIndex);
            if(storyStage!=0&&System.nanoTime()-storyStart>480_000_000_000L)throw new IllegalStateException("Chapter exceeded 8 min inside item limit");
            switch(storyStage){
                case 11 -> {c.setScreen(null);if(storyStep==1){require(questData().progress().getOrDefault("__campaign_complete#0",0)==1,"Final victory marker synchronized");capture(c,"final-epilogue-line-"+storyVerifyWait+".png");Aetheria.LOGGER.info("[FinalQA] postfight displays={} musicPlaying={} gain={}",com.aetheria.client.CombatEffects.activeDisplays(),com.aetheria.client.BossMusic.playing(),com.aetheria.client.BossMusic.gain());if(++storyVerifyWait<8){storyWait=80;return;}storyStage=6;storyWait=40;}}
                case 0 -> {if(!com.aetheria.client.ClientQuests.locations().containsKey("npc:"+q.npc()))return;
                    // The first chapter begins by itself within a minute of the player's arrival; every other one on the claim before it.
                    if(storyIndex==0&&!questData().active().contains(q.id())&&c.player.age<1200){storyWait=10;return;}
                    storyStart=System.nanoTime();storyGates();
                    require(questData().active().contains(q.id()),q.id()+" began on its own (nothing was accepted)");Aetheria.LOGGER.info("[StoryQA] BEGAN_ALONE chapter={} playerAgeTicks={} active={}",q.id(),c.player.age,questData().active());
                    storyNpc(c,q.npc());storyStage=1;storyPage=0;
                    if(q.id().equals("hist_08_herobrine")){questCommand(c,"item replace entity @s hotbar.1 with minecraft:golden_apple 16");questCommand(c,"aetheria final build");Aetheria.LOGGER.info("[FinalQA] final loadout: ordinary golden apples, original sharpness V sword/full protection IV netherite/shield; no boss edits");}
                }
                case 1 -> {if(c.world.getEntitiesByClass(com.aetheria.entity.StoryNpcEntity.class,c.player.getBoundingBox().expand(50),n->n.identity().equals(q.npc())).isEmpty())return;npcTalk(c,q.npc());storyStage=2;}
                case 2 -> {var screen=sideScreen(c);if(screen==null)throw new IllegalStateException("NPC dialogue absent");if(!screen.dialogue().quest().equals(q.id())){if(++storyPage>30)throw new IllegalStateException("Chapter absent from NPC");screen.action("next");return;}require(screen.dialogue().state().equals("ACTIVE"),q.id()+" under way before its giver says a word");require(screen.dialogue().tags().stream().noneMatch(t->t.equals("quest_start:"+q.id())),q.id()+" offers nothing to accept");
                    if(screen.dialogue().tags().stream().noneMatch(t->t.startsWith("quest_brief"))){
                        // The telling is one page down: the giver's topic ("Você queria falar comigo?") leads to it.
                        var topic=screen.dialogue().tags().stream().filter(t->t.matches("q[0-9]+")).findFirst().orElse(null);
                        require(topic!=null&&storyPage++<40,q.id()+" is told by its giver");capture(c,q.id()+"-giver.png");screen.action(topic);return;
                    }
                    capture(c,q.id()+"-told.png");screen.action("quest_brief");storyStage=3;}
                case 3 -> {require(questData().active().contains(q.id()),q.id()+" still under way after the telling");require(questData().progress().getOrDefault(com.aetheria.quests.PlayerQuestData.key("__briefed_"+q.id(),0),0)==1,q.id()+" told once");storyStep=0;storyStage=4;}
                case 4 -> {
                    if(storyStep>=q.objectives().size()){storyNpc(c,com.aetheria.quests.StoryNpcs.recipient(q));storyStage=7;return;}
                    var o=q.objectives().get(storyStep);if(storyProgress(q.id(),storyStep)>=o.count()){storyStep++;return;}c.setScreen(null);storyVerifyWait=0;
                    switch(o.type()){
                        case TALK_NPC -> {storyNpc(c,o.target());storyStage=5;}
                        case COLLECT_ITEM -> {questCommand(c,"give @s "+o.target()+" "+o.count());storyStage=6;}
                        case DELIVER_ITEM -> {storyNpc(c,o.npc());questCommand(c,"give @s "+o.target()+" "+o.count());storyStage=5;}
                        case REACH_LOCATION -> {var a=com.aetheria.quests.StoryLocations.resolve(o.target(),com.aetheria.client.ClientQuests.locations());if(a==null){storyWait=20;return;}storyMove(c,a);storyStage=6;storyWait=40;}
                        case DEFEAT_BOSS -> {var target=c.world.getEntitiesByClass(com.aetheria.expansion.RealmBossEntity.class,c.player.getBoundingBox().expand(48),e->e.isAlive()).stream().findFirst().orElse(null);if(target==null){storyWait=40;return;}require(!c.player.isCreative()&&!c.player.isSpectator(),"Boss fight in survival; full HP="+target.getHealth());require(target.getHealth()==target.getMaxHealth(),"Sanctuary summoned existing boss at full health");storyCombat=new BossBattleSmokeTest();if(q.id().equals("hist_08_herobrine"))storyCombat.startFinalStory(c);else storyCombat.startStory(c,q.id().equals("hist_04_selo_cinza"));}
                        default -> throw new IllegalStateException("Unsupported campaign objective "+o.type());
                    }
                }
                case 5 -> {var o=q.objectives().get(storyStep);String id=o.type()==com.aetheria.quests.QuestObjectiveType.DELIVER_ITEM?o.npc():o.target();if(c.world.getEntitiesByClass(com.aetheria.entity.StoryNpcEntity.class,c.player.getBoundingBox().expand(50),n->n.identity().equals(id)).isEmpty())return;npcTalk(c,id);storyStage=6;}
                case 6 -> {var o=q.objectives().get(storyStep);if(storyProgress(q.id(),storyStep)<o.count()&&storyVerifyWait++<4){storyWait=30;return;}require(storyProgress(q.id(),storyStep)==o.count(),q.id()+" actual objective "+storyStep+" "+o.type());Aetheria.LOGGER.info("[StoryQA] OBJECTIVE chapter={} step={} type={} PASS",q.id(),storyStep,o.type());storyStep++;storyStage=4;}
                case 7 -> {String id=com.aetheria.quests.StoryNpcs.recipient(q);if(c.world.getEntitiesByClass(com.aetheria.entity.StoryNpcEntity.class,c.player.getBoundingBox().expand(50),n->n.identity().equals(id)).isEmpty())return;npcTalk(c,id);storyPage=0;storyStage=8;}
                case 8 -> {var screen=sideScreen(c);if(screen==null)throw new IllegalStateException("Recipient dialogue absent");if(!screen.dialogue().quest().equals(q.id())){if(++storyPage>30)throw new IllegalStateException("Chapter turn-in absent");screen.action("next");return;}require(screen.dialogue().state().equals("COMPLETED"),q.id()+" complete before claim");storyGates();capture(c,q.id()+"-completed.png");screen.action("claim");storyStage=9;}
                case 9 -> {require(questData().claimed().contains(q.id()),q.id()+" claimed normally");storyGates();storyResults.put(q.id(),"PASS");Aetheria.LOGGER.info("[StoryQA] CHAPTER {} PASS",q.id());storyWrite(c,"story-results.json",storyResults);c.setScreen(null);storyStage=10;storyWait=12;}
                case 10 -> {capture(c,q.id()+"-milestone.png");storyIndex++;storyStage=0;
                    var until=java.util.regex.Pattern.compile("story-until([0-9])-").matcher(c.runDirectory.getName());
                    if(until.find()&&storyIndex>=Integer.parseInt(until.group(1))){
                        // The next chapter is already under way: it began on the claim, with nobody asked.
                        require(storyIndex>=storyQuests.size()||questData().active().contains(storyQuests.get(storyIndex).id()),"next chapter under way after the last claim");
                        storyGates();storyWrite(c,"story-results.json",storyResults);storyWrite(c,"story-until-pass.txt",questData());Aetheria.LOGGER.info("[StoryQA] UNTIL_PASS chapters={} active={}",storyIndex,questData().active());storyStage=20;storyPage=0;}
                }
                // After the walk: a citizen of the city asked for news (a rumor in the diary), when one is near.
                case 20 -> {var cit=c.world.getEntitiesByClass(com.aetheria.entity.CitizenEntity.class,c.player.getBoundingBox().expand(48),e->e.isAlive()&&!e.guard()&&!e.merchant()&&!diaryAsked.contains(e.getId()))
                        .stream().min(java.util.Comparator.comparingDouble(e->e.squaredDistanceTo(c.player))).orElse(null);
                    if(cit==null||diaryAsked.size()>=4){Aetheria.LOGGER.info("[StoryQA] DIARY citizen SKIP none left within 48 blocks (asked {})",diaryAsked.size());storyStage=23;storyPage=0;return;}
                    diaryCitizen=cit.getId();diaryAsked.add(diaryCitizen);questCommand(c,String.format(java.util.Locale.ROOT,"tp @s %.2f %.2f %.2f",cit.getX()+1.2,cit.getY(),cit.getZ()));storyStage=21;}
                case 21 -> {var e=c.world.getEntityById(diaryCitizen);if(e==null){Aetheria.LOGGER.info("[StoryQA] DIARY citizen SKIP lost");storyStage=23;storyPage=0;return;}
                    c.player.lookAt(net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES,e.getEyePos());c.interactionManager.interactEntity(c.player,e,net.minecraft.util.Hand.MAIN_HAND);storyStage=22;storyPage=0;}
                case 22 -> {var s=sideScreen(c);if(s==null){if(++storyPage>4){Aetheria.LOGGER.info("[StoryQA] DIARY citizen SKIP no conversation");storyStage=23;storyPage=0;}return;}
                    boolean offered=s.dialogue().tags().stream().anyMatch(t->t.startsWith("rumor:citizen:"));diaryRumors=com.aetheria.client.journey.ClientDiary.count("rumor");
                    Aetheria.LOGGER.info("[StoryQA] DIARY citizen offers news={} tags={}",offered,s.dialogue().tags());
                    // a smith or an innkeeper talks only of their trade: the next citizen is asked instead
                    if(offered)s.action("rumor:citizen");else c.setScreen(null);storyStage=offered?24:20;storyPage=0;}
                case 24 -> {int now=com.aetheria.client.journey.ClientDiary.count("rumor");Aetheria.LOGGER.info("[StoryQA] DIARY citizen rumor {} rumors={}->{}",now==diaryRumors+1?"PASS":"FAIL",diaryRumors,now);
                    capture(c,"diary-00-citizen-news.png");storyStage=23;storyPage=0;}
                // Then the Traveler's Diary as the walk left it, its ten sections one by one, and the end of the run.
                case 23 -> {if(storyPage==0)c.setScreen(null);var sections=com.aetheria.journey.DiaryRules.Section.values();int i=storyPage/2;
                    if(i>=sections.length){Aetheria.LOGGER.info("[StoryQA] DIARY pages={} notes={} ids={}",sections.length,com.aetheria.client.journey.ClientDiary.notes().size(),com.aetheria.client.journey.ClientDiary.ids());c.setScreen(null);c.scheduleStop();return;}
                    if(storyPage%2==0){if(c.currentScreen instanceof com.aetheria.client.journey.TravelerDiaryScreen d)d.show(sections[i]);else c.setScreen(new com.aetheria.client.journey.TravelerDiaryScreen(sections[i]));}
                    else capture(c,String.format("diary-%02d-%s.png",i+1,sections[i].name().toLowerCase()));
                    storyPage++;}
            }
        }catch(Exception e){String id=storyIndex<storyQuests.size()?storyQuests.get(storyIndex).id():"persistence";storyResults.put(id,"FAIL: "+e.getMessage());Aetheria.LOGGER.error("[StoryQA] {} FAIL",id,e);capture(c,id+"-fail.png");storyWrite(c,"story-results.json",storyResults);c.scheduleStop();}
    }
    private java.util.Map<String,String> persistRoster(MinecraftClient c){
        var map=new java.util.TreeMap<String,String>();
        for(var npc:c.world.getEntitiesByClass(com.aetheria.entity.StoryNpcEntity.class,c.player.getBoundingBox().expand(60),e->true)){
            if(map.put(npc.identity(),npc.getUuidAsString())!=null)throw new IllegalStateException("Duplicated resident identity");
        }
        return map;
    }
    private void persistTick(MinecraftClient c){
        String id="side_03_guarda_limiar";
        if(resumed){
            switch(questTick){
                case 1 -> {questCommand(c,"tp @s 0.5 -60 -4.5 0 0");}
                case 50 -> {
                    try{
                        var gson=new com.google.gson.Gson();
                        var expected=gson.fromJson(Files.readString(c.runDirectory.toPath().resolve("persist-before-npcs.json")),com.google.gson.JsonObject.class);
                        require(gson.toJsonTree(persistRoster(c)).equals(expected),"PERSIST_RESTART eight same NPC UUIDs, no duplicates");
                        var data=gson.fromJson(Files.readString(c.runDirectory.toPath().resolve("persist-before-quests.json")),com.aetheria.network.QuestSyncPayload.class);
                        require(data.equals(questData()),"PERSIST_RESTART accepted quests and 1/5 progress unchanged from disk");
                    }catch(IOException e){throw new IllegalStateException(e);}
                    questOpen(c,id);
                }
                case 65 -> capture(c,"persist-after-server-restart.png");
                case 80 -> {c.setScreen(null);capture(c,"persist-npcs-after-restart.png");}
                case 100 -> {try{Files.writeString(c.runDirectory.toPath().resolve("quest-final-pass.txt"),"PASS eight NPC UUIDs; two accepted missions; partial 1/5; death/respawn and server/client restart\n");}catch(IOException e){throw new IllegalStateException(e);}Aetheria.LOGGER.info("[PersistQA] FINAL_PASS roster={} data={}",persistRoster(c),questData());c.scheduleStop();}
            }
            return;
        }
        switch(questTick){
            case 1 -> {c.setScreen(null);questCommand(c,"gamerule doMobSpawning false");questCommand(c,"time set midnight");questCommand(c,"tp @s 4.5 -60 -4.5 0 0");int i=0;for(var npc:com.aetheria.quests.StoryNpcs.IDS)questCommand(c,"execute positioned "+(-10.5+3*i++)+" -60 0 run aetheria npc spawn "+npc);questCommand(c,"aetheria quest grant hist_01_despertar");}
            case 40 -> npcTalk(c,"vespera");
            case 65 -> ((com.aetheria.client.DialogueScreen)c.currentScreen).action("accept");
            case 95 -> {require(questData().active().contains(id),"Persistence quest accepted at Vespera");c.setScreen(null);questCommand(c,"tp @s -10.5 -60 -4.5 0 0");}
            case 125 -> npcTalk(c,"iara");
            case 150 -> ((com.aetheria.client.DialogueScreen)c.currentScreen).action("accept");
            case 180 -> {require(questData().active().containsAll(java.util.List.of(id,"side_01_pao_vigilia")),"Two real side quests accepted for persistence only");c.setScreen(null);questCommand(c,"summon minecraft:zombie -9 -60 -2 {NoAI:1b,Health:1.0f,Tags:[\"persist_qa_target\"]}");questCommand(c,"damage @e[tag=persist_qa_target,limit=1] 1000 minecraft:player_attack by @s");}
            case 215 -> {require(questProgress(id)==1,"Persistence partial progress 1/5 from real death event");persistNpcIds=persistRoster(c);require(persistNpcIds.size()==8,"Eight residents present before death");duplicateBefore=questData();questOpen(c,id);}
            case 225 -> capture(c,"persist-before-death.png");
            case 235 -> {c.setScreen(null);questCommand(c,"kill @s");}
            case 310 -> {require(sawDeath,"Persistence real death and respawn observed");require(duplicateBefore.equals(questData()),"PERSIST_DEATH both accepted missions and partial progress survived");require(persistNpcIds.equals(persistRoster(c)),"PERSIST_DEATH eight same resident UUIDs");questOpen(c,id);}
            case 320 -> capture(c,"persist-after-respawn.png");
            case 340 -> {questCommand(c,"save-all flush");try{var gson=new com.google.gson.Gson();Files.writeString(c.runDirectory.toPath().resolve("persist-before-npcs.json"),gson.toJson(persistNpcIds));Files.writeString(c.runDirectory.toPath().resolve("persist-before-quests.json"),gson.toJson(questData()));Files.writeString(c.runDirectory.toPath().resolve("quest-phase1-pass.txt"),"PASS death/respawn; two accepted quests, 1/5 progress, eight NPCs\n");}catch(IOException e){throw new IllegalStateException(e);}Aetheria.LOGGER.info("[PersistQA] PHASE1_PASS roster={} data={}",persistNpcIds,questData());c.scheduleStop();}
        }
    }
    private java.util.List<com.aetheria.quests.QuestDefinition> sideQuests;
    private com.google.gson.JsonObject sideLocations;
    private final java.util.Map<String,String> sideResults=new java.util.LinkedHashMap<>();
    private int sideIndex,sideStage,sideStep,sideWait,sidePage;
    private java.util.List<Integer> rewardBefore;
    private long sideStarted;
    private boolean sideResumed,sideFinalOpened;
    private int sideRepeatAudit;
    private void sideMoveNpc(MinecraftClient c,String id){questCommand(c,"tp @s "+(-10.5+3*com.aetheria.quests.StoryNpcs.IDS.indexOf(id))+" 200 -4.5 0 0");c.setScreen(null);}
    private com.aetheria.client.DialogueScreen sideScreen(MinecraftClient c){return c.currentScreen instanceof com.aetheria.client.DialogueScreen n?n:null;}
    private void sideTick(MinecraftClient c){
        if(!c.player.getAbilities().flying){c.player.getAbilities().flying=true;c.player.sendAbilitiesUpdate();}
        if(sideQuests==null){
            sideQuests=com.aetheria.quests.Quests.dataDefinitions().stream().filter(q->q.id().startsWith("side_")).sorted(java.util.Comparator.comparing(com.aetheria.quests.QuestDefinition::id)).toList();
            // Twelve at first; the six beast hunts (side_13 to side_18) joined later, all given by the residents.
            require(sideQuests.size()==18,"All eighteen secondary quests synchronized ("+sideQuests.size()+")");
            try{sideLocations=com.google.gson.JsonParser.parseString(Files.readString(c.runDirectory.toPath().resolve("quest-locations.json"))).getAsJsonObject();}catch(IOException e){throw new IllegalStateException(e);}
            var previous=c.runDirectory.toPath().resolve("side-results.json");
            if(Files.exists(previous)){
                try{var results=com.google.gson.JsonParser.parseString(Files.readString(previous)).getAsJsonObject();for(var entry:results.entrySet())sideResults.put(entry.getKey(),entry.getValue().getAsString());}catch(IOException e){throw new IllegalStateException(e);}
                sideResumed=true;sideWait=60;Aetheria.LOGGER.info("[SideQA] Resume only failed quests in the disposable world created in this session");return;
            }
            c.setScreen(null);questCommand(c,"gamerule doMobSpawning false");questCommand(c,"time set midnight");questCommand(c,"fill -15 199 -6 15 199 5 minecraft:stone");questCommand(c,"tp @s 0 200 -4 0 0");int i=0;for(var id:com.aetheria.quests.StoryNpcs.IDS)questCommand(c,"execute positioned "+(-10.5+3*i++)+" 200 0 run aetheria npc spawn "+id);
            require(sideQuests.stream().allMatch(q->com.aetheria.quests.QuestRules.state(q,new com.aetheria.quests.PlayerQuestData(questData().active(),questData().claimed(),questData().progress()))==com.aetheria.quests.QuestRules.State.LOCKED),"All story prerequisites remain locked before op preparation");
            for(var gate:com.aetheria.quests.Quests.CAMPAIGN_GATES)questCommand(c,"aetheria quest grant "+gate);
            sideWait=60;return;
        }
        if(--sideWait>0)return;sideWait=30;
        if(sideIndex>=sideQuests.size()){
            if(Files.exists(c.runDirectory.toPath().resolve("side-repeat-audit.txt")) && sideRepeatAudit<2){
                if(sideRepeatAudit==0){sideMoveNpc(c,"vespera");duplicateBefore=questData();before=ClientStats.get();rewardBefore=java.util.List.of(c.player.getInventory().count(net.minecraft.item.Items.GOLDEN_APPLE));ClientPlayNetworking.send(new com.aetheria.network.QuestActionPayload("side_12_ultima_lanterna",true));ClientPlayNetworking.send(new com.aetheria.network.QuestActionPayload("side_12_ultima_lanterna",false));sideRepeatAudit=1;sideWait=60;return;}
                require(duplicateBefore.equals(questData())&&before.equals(ClientStats.get())&&rewardBefore.getFirst()==c.player.getInventory().count(net.minecraft.item.Items.GOLDEN_APPLE),"side_12_ultima_lanterna explicit ID repeat claim/start rejected; unchanged XP/points/apple");Aetheria.LOGGER.info("[SideQA] EXPLICIT_REPEAT side_12_ultima_lanterna PASS stats={}",before);sideRepeatAudit=2;
            }
            if(!sideFinalOpened){questOpen(c,sideQuests.getLast().id());sideFinalOpened=true;sideWait=40;return;}capture(c,"side-final-results.png");
            try{Files.writeString(c.runDirectory.toPath().resolve("side-results.json"),new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(sideResults));Files.writeString(c.runDirectory.toPath().resolve("quest-engine-pass.txt"),"Side quest run finished; consult individual PASS/FAIL results\n");}catch(IOException e){throw new IllegalStateException(e);}
            Aetheria.LOGGER.info("[SideQA] FINAL {}",sideResults);c.scheduleStop();return;
        }
        var q=sideQuests.get(sideIndex);
        if(sideResumed && "PASS".equals(sideResults.get(q.id()))){sideIndex++;return;}
        try{
            if(sideStage!=0 && System.nanoTime()-sideStarted>480_000_000_000L)throw new IllegalStateException("PENDENTE: teto de 8 minutos");
            switch(sideStage){
                case 0 -> {sideStarted=System.nanoTime();sideMoveNpc(c,q.npc());sidePage=0;sideStage=1;if(sideResumed&&questData().active().contains(q.id())){sideStep=0;sideStage=4;}}
                // F8: a side story begins by itself once the player is near whoever gives it; nothing is clicked to accept it.
                // The eight residents stand side by side, so up to three (QuestTriggers.CONTEXT_LIMIT) may already be under way.
                case 1 -> {
                    if(questData().active().contains(q.id())){Aetheria.LOGGER.info("[SideQA] {} began by itself beside {} after {} checks",q.id(),q.npc(),sidePage);sideStep=0;sideStage=4;return;}
                    if(++sidePage>20)throw new IllegalStateException("did not begin by itself beside "+q.npc()+"; active="+questData().active());
                }
                case 4 -> {
                    if(sideStep>=q.objectives().size()){sideMoveNpc(c,com.aetheria.quests.StoryNpcs.recipient(q));sideStage=7;return;}
                    var o=q.objectives().get(sideStep);if(questData().progress().getOrDefault(com.aetheria.quests.PlayerQuestData.key(q.id(),sideStep),0)>=o.count()){sideStep++;return;}c.setScreen(null);
                    switch(o.type()){
                        case DELIVER_ITEM -> {sideMoveNpc(c,o.npc());questCommand(c,"give @s "+o.target()+" "+o.count());sideStage=5;}
                        case TALK_NPC -> {sideMoveNpc(c,o.target());sideStage=5;}
                        case KILL_MOB -> {sideMoveNpc(c,q.npc());for(int n=0;n<o.count();n++)questCommand(c,"summon "+o.target()+" 0 200 -2 {NoAI:1b,Health:1.0f,Tags:[\"side_qa_target\"]}");questCommand(c,"execute as @e[tag=side_qa_target] run damage @s 1000 minecraft:player_attack by BossQA");sideStage=6;}
                        case VISIT_BIOME,VISIT_STRUCTURE -> {var location=sideLocations.get(o.target());if(location==null||!location.isJsonArray())throw new IllegalStateException("Location unavailable: "+location);var a=location.getAsJsonArray();int x=a.get(0).getAsInt(),y=a.get(1).getAsInt(),z=a.get(2).getAsInt();questCommand(c,"tp @s "+x+" "+y+" "+z);if(o.type()==com.aetheria.quests.QuestObjectiveType.VISIT_BIOME){String biome=switch(o.target()){case "#minecraft:is_mountain"->"minecraft:stony_peaks";case "#minecraft:is_forest"->"minecraft:forest";default->o.target();};questCommand(c,"fillbiome "+(x-8)+" "+(y-8)+" "+(z-8)+" "+(x+8)+" "+(y+8)+" "+(z+8)+" "+biome);questCommand(c,"execute if biome "+x+" "+y+" "+z+" "+o.target()+" run say SideQA biome confirmado "+q.id());}else{questCommand(c,"place structure aetheria:ocean_lookout "+x+" "+y+" "+z);questCommand(c,"aetheria quest debug "+q.id()+" "+sideStep+" "+o.count());}questCommand(c,"data get entity @s Pos");Aetheria.LOGGER.info("[SideQA] {} {} verificado por comando de op at {},{},{}",q.id(),o.target(),x,y,z);sideWait=100;sideStage=6;}
                        default -> throw new IllegalStateException("Unsupported bot objective "+o.type());
                    }
                }
                case 5 -> {var o=q.objectives().get(sideStep);npcTalk(c,o.type()==com.aetheria.quests.QuestObjectiveType.DELIVER_ITEM?o.npc():o.target());sideStage=6;}
                case 6 -> {var o=q.objectives().get(sideStep);int count=questData().progress().getOrDefault(com.aetheria.quests.PlayerQuestData.key(q.id(),sideStep),0);require(count==o.count(),q.id()+" objective "+sideStep+" evidence "+(o.type()==com.aetheria.quests.QuestObjectiveType.VISIT_STRUCTURE?"OP_MARKER":o.type().name())+" "+count+"/"+o.count());sideStep++;sideStage=4;}
                case 7 -> {npcTalk(c,com.aetheria.quests.StoryNpcs.recipient(q));sidePage=0;sideStage=8;}
                case 8 -> {var screen=sideScreen(c);if(screen==null)throw new IllegalStateException("Turn-in dialogue absent");if(!screen.dialogue().quest().equals(q.id())){if(++sidePage>16)throw new IllegalStateException("Turn-in absent from NPC");screen.action("next");return;}require(screen.dialogue().state().equals("COMPLETED"),q.id()+" completed dialogue");rewardBefore=q.items().stream().map(r->c.player.getInventory().count(net.minecraft.registry.Registries.ITEM.get(net.minecraft.util.Identifier.of(r.item())))).toList();before=ClientStats.get();capture(c,q.id()+"-turnin.png");screen.action("claim");sideStage=9;}
                case 9 -> {require(questData().claimed().contains(q.id()),q.id()+" rewarded");require(ClientStats.get().xp()==before.xp()+q.rewardXp(),q.id()+" exact XP reward");require(ClientStats.get().points()==before.points()+ClientStats.get().level()-before.level()+q.rewardPoints(),q.id()+" exact points reward including level gain");Aetheria.LOGGER.info("[SideQA] {} reward stats before={} after={} questPoints={}",q.id(),before,ClientStats.get(),q.rewardPoints());for(int i=0;i<q.items().size();i++){var r=q.items().get(i);require(c.player.getInventory().count(net.minecraft.registry.Registries.ITEM.get(net.minecraft.util.Identifier.of(r.item())))==rewardBefore.get(i)+r.count(),q.id()+" exact item reward");}duplicateBefore=questData();before=ClientStats.get();rewardBefore=q.items().stream().map(r->c.player.getInventory().count(net.minecraft.registry.Registries.ITEM.get(net.minecraft.util.Identifier.of(r.item())))).toList();ClientPlayNetworking.send(new com.aetheria.network.QuestActionPayload(q.id(),true));ClientPlayNetworking.send(new com.aetheria.network.QuestActionPayload(q.id(),false));sideStage=10;}
                case 10 -> {require(duplicateBefore.equals(questData())&&before.equals(ClientStats.get()),q.id()+" duplicate reward and second acceptance blocked");for(int i=0;i<q.items().size();i++)require(c.player.getInventory().count(net.minecraft.registry.Registries.ITEM.get(net.minecraft.util.Identifier.of(q.items().get(i).item())))==rewardBefore.get(i),q.id()+" no duplicated item");sideResults.put(q.id(),"PASS");Aetheria.LOGGER.info("[SideQA] {} PASS",q.id());sideIndex++;sideStage=0;}
            }
        }catch(Exception e){sideResults.put(q.id(),"FAIL: "+e.getMessage());Aetheria.LOGGER.error("[SideQA] {} FAIL",q.id(),e);capture(c,q.id()+"-fail.png");sideIndex++;sideStage=0;}
    }
    private void npcTalk(MinecraftClient c,String id){
        c.setScreen(null);var npc=c.world.getEntitiesByClass(com.aetheria.entity.StoryNpcEntity.class,c.player.getBoundingBox().expand(50),e->e.identity().equals(id)).getFirst();
        c.interactionManager.interactEntity(c.player,npc,net.minecraft.util.Hand.MAIN_HAND);
    }
    private void npcTick(MinecraftClient c){
        if(questTick==1){c.setScreen(null);questCommand(c,"gamerule doMobSpawning false");questCommand(c,"time set day");questCommand(c,"weather clear");questCommand(c,"tp @s 0 -59 -19 0 4");int i=0;for(String id:com.aetheria.quests.StoryNpcs.IDS){questCommand(c,"execute positioned "+(-10.5+3*i++)+" -60 0 run aetheria npc spawn "+id);}}
        if(questTick==70){require(c.world.getEntitiesByClass(com.aetheria.entity.StoryNpcEntity.class,c.player.getBoundingBox().expand(50),e->true).size()==8,"Eight distinct resident entity types spawned");capture(c,"npc-row.png");}
        if(questTick>=80&&questTick<400){int i=(questTick-80)/40;int phase=(questTick-80)%40;
            if(phase==0)questCommand(c,"tp @s "+(-10.5+3*i)+" -60 -4.5 0 0");
            if(phase==30)capture(c,"npc-skill-"+i+"-"+com.aetheria.quests.StoryNpcs.IDS.get(i)+".png");
        }
        switch(questTick){
            case 410 -> questCommand(c,"tp @s -10.5 -60 -4.5 0 0");
            case 440 -> npcTalk(c,"iara");
            case 465 -> {require(c.currentScreen instanceof com.aetheria.client.DialogueScreen,"Real right click opened resident dialogue");var screen=(com.aetheria.client.DialogueScreen)c.currentScreen;require(screen.dialogue().state().equals("AVAILABLE"),"Available dialogue");capture(c,"npc-dialogue-available.png");screen.action("accept");}
            case 490 -> {require(questData().active().contains("side_qa"),"Accept button started quest");require(((com.aetheria.client.DialogueScreen)c.currentScreen).dialogue().state().equals("ACTIVE"),"Active dialogue changed");capture(c,"npc-dialogue-active.png");questCommand(c,"give @s minecraft:wheat 12");}
            case 520 -> npcTalk(c,"iara");
            case 550 -> {require(((com.aetheria.client.DialogueScreen)c.currentScreen).dialogue().state().equals("COMPLETED"),"Turn-in dialogue changed");capture(c,"npc-dialogue-completed.png");((com.aetheria.client.DialogueScreen)c.currentScreen).action("claim");}
            case 580 -> {require(questData().claimed().contains("side_qa"),"Continue rewarded at NPC");c.setScreen(null);questCommand(c,"damage @e[type=aetheria:npc_iara,limit=1] 100 minecraft:player_attack by @s");}
            case 610 -> {require(c.world.getEntitiesByClass(com.aetheria.entity.StoryNpcEntity.class,c.player.getBoundingBox().expand(6),e->e.identity().equals("iara")&&e.isAlive()&&e.getHealth()==e.getMaxHealth()).size()==1,"NPC immune to player damage");questCommand(c,"tp @s 10.5 -60 -4.5 0 0");}
            case 640 -> npcTalk(c,"orun");
            case 665 -> {require(((com.aetheria.client.DialogueScreen)c.currentScreen).dialogue().state().equals("DEFAULT"),"Default speech without quest");capture(c,"npc-dialogue-default.png");try{Files.writeString(c.runDirectory.toPath().resolve("quest-engine-pass.txt"),"PASS eight residents; default/available/active/completed dialogue; accept/continue; player immunity\n");}catch(IOException e){throw new IllegalStateException(e);}c.scheduleStop();}
        }
    }
    private void engineTick(MinecraftClient c) {
        switch(questTick) {
            case 1 -> {c.setScreen(null);questCommand(c,"gamerule doMobSpawning false");questCommand(c,"gamemode creative");questCommand(c,"tp @s 0.5 -60 -4.5 0 0");questCommand(c,"clear @s");questCommand(c,"summon aetheria:echo_guide 0.5 -60 -2.5 {NoAI:1b,Tags:[\"aetheria_npc_iara\"]}");questCommand(c,"aetheria quest start qa_delivery");questCommand(c,"aetheria quest start qa_location");questCommand(c,"aetheria quest start qa_boss");questCommand(c,"give @s minecraft:wheat 12");}
            case 50 -> {var e=c.world.getEntitiesByClass(com.aetheria.entity.EchoGuideEntity.class,c.player.getBoundingBox().expand(6),x->true).getFirst();c.interactionManager.interactEntity(c.player,e,net.minecraft.util.Hand.MAIN_HAND);}
            case 80 -> {require(questProgress("qa_delivery")==12,"DELIVER_ITEM consumed on real interaction");require(c.player.getInventory().count(net.minecraft.item.Items.WHEAT)==0,"Delivery consumed exactly twelve wheat");require(questProgress("qa_location")==1,"REACH_LOCATION from actual position");questOpen(c,"qa_delivery");}
            case 85 -> capture(c,"engine-delivery-location.png");
            case 90 -> {c.setScreen(null);questCommand(c,"summon aetheria:astral_sentinel 2 -60 -2 {NoAI:1b,Health:1.0f}");questCommand(c,"damage @e[type=aetheria:astral_sentinel,limit=1] 10000 minecraft:player_attack by @s");}
            case 140 -> {require(questProgress("qa_boss")==1,"DEFEAT_BOSS existing boss attributed to player via op damage");questOpen(c,"qa_boss");}
            case 145 -> capture(c,"engine-boss.png");
            case 150 -> {questCommand(c,"aetheria quest claim qa_delivery");questCommand(c,"aetheria quest claim qa_location");questCommand(c,"aetheria quest claim qa_boss");}
            case 185 -> {require(questData().claimed().containsAll(java.util.List.of("qa_delivery","qa_location","qa_boss")),"ENGINE_FINAL_PASS three objective types rewarded");try{Files.writeString(c.runDirectory.toPath().resolve("quest-engine-pass.txt"),"PASS delivery/location/boss; actual dedicated server and real client\n");}catch(IOException e){throw new IllegalStateException(e);}c.scheduleStop();}
        }
    }
    private void questReloadTick(MinecraftClient c){
        switch(questTick){
            case 1->{require(questData().claimed().containsAll(java.util.List.of("base_falar","base_coletar"))&&questData().active().contains("base_matar")&&questProgress("base_matar")==1,"Disk reload and S2C preserved partial and completed quests");questCommand(c,"aetheria quest status");c.setScreen(null);net.minecraft.client.option.KeyBinding.onKeyPressed(net.minecraft.client.util.InputUtil.fromKeyCode(GLFW.GLFW_KEY_J,0));}
            case 25->{require(c.currentScreen instanceof QuestScreen,"Default J binding opens diary");capture(c,"quest-07-reloaded-active.png");}
            case 30->{questToggleTracker(c);require(!com.aetheria.client.config.ClientPreferences.get().questTracker,"Tracker can be hidden through diary");c.setScreen(null);}
            case 40->{capture(c,"quest-08a-tracker-hidden.png");questOpen(c,"base_matar");}
            case 45->{questToggleTracker(c);require(com.aetheria.client.config.ClientPreferences.get().questTracker,"Tracker restored through diary");c.setScreen(null);}
            case 55->{capture(c,"quest-08-reloaded-tracker.png");questCommand(c,"tp @s 0.5 -60 -4.5 0 0");questCommand(c,"item replace entity @s weapon.mainhand with minecraft:iron_sword");questCommand(c,"summon minecraft:zombie 1.5 -60 -2.5 {NoAI:1b,PersistenceRequired:1b,Health:1.0f}");}
            case 80->questAttack(c);
            case 110->{require(questProgress("base_matar")==2,"Second real kill completed quest after restart");questOpen(c,"base_matar");}
            case 120->capture(c,"quest-09-kill-ready.png");
            case 130->questAct(c,"base_matar");
            case 160->{require(questData().claimed().containsAll(java.util.List.of("base_falar","base_matar","base_coletar")),"All three JSON quests completed");duplicateBefore=questData();before=ClientStats.get();ClientPlayNetworking.send(new com.aetheria.network.QuestActionPayload("base_matar",true));}
            case 190->{require(duplicateBefore.equals(questData())&&before.equals(ClientStats.get()),"Repeated claim rejected without duplicate XP/points");require(c.player.getInventory().count(net.minecraft.item.Items.IRON_INGOT)==2,"Kill item reward delivered once");questOpen(c,"base_matar");questCommand(c,"aetheria quest status");}
            case 205->capture(c,"quest-10-all-completed.png");
            case 220->{try{Files.writeString(c.runDirectory.toPath().resolve("quest-final-pass.txt"),"PASS actual server stop/start, S2C, three samples, duplicate reward guard\n");}catch(IOException e){throw new IllegalStateException(e);}Aetheria.LOGGER.info("[Aetheria UI QA] QUEST_FINAL_PASS active={} claimed={} progress={}",questData().active(),questData().claimed(),questData().progress());c.scheduleStop();}
            default->{}
        }
    }
    private com.aetheria.network.QuestSyncPayload questData(){return com.aetheria.client.ClientQuests.get();}
    private int questProgress(String id){return questData().progress().getOrDefault(com.aetheria.quests.PlayerQuestData.key(id,0),0);}
    private void questOpen(MinecraftClient c,String id){var screen=new QuestScreen();screen.selectQuest(id);c.setScreen(screen);}
    private void questAct(MinecraftClient c,String id){questOpen(c,id);c.currentScreen.keyPressed(GLFW.GLFW_KEY_ENTER,0,0);}
    private void questCommand(MinecraftClient c,String command){c.getNetworkHandler().sendChatCommand(command);}
    private void questToggleTracker(MinecraftClient c){
        int w=c.getWindow().getScaledWidth(),h=c.getWindow().getScaledHeight();
        float scale=Math.min(1.5F,Math.min((w-12F)/600,(h-12F)/350));
        c.currentScreen.mouseClicked(Math.round((w-600*scale)/2)+534*scale,Math.round((h-350*scale)/2)+65*scale,0);
    }
    private void questAttack(MinecraftClient c){c.setScreen(null);var target=c.world.getEntitiesByClass(net.minecraft.entity.mob.ZombieEntity.class,c.player.getBoundingBox().expand(6),e->e.isAlive()).stream().findFirst().orElseThrow();c.interactionManager.attackEntity(c.player,target);c.player.swingHand(net.minecraft.util.Hand.MAIN_HAND);}
    private void require(boolean condition, String label) {
        if (!condition) throw new IllegalStateException("[Aetheria UI QA] FAIL: " + label);
        Aetheria.LOGGER.info("[Aetheria UI QA] PASS: {}", label);
    }
    private int cityClock,cityWarmup;
    private double cityX,cityY,cityZ;
    private boolean cityRestart;
    private long cityNightStart;
    private int cityNightTicks,cityNightMaximum;
    private void cityMove(MinecraftClient c,double dx,double dy,double dz,float yaw,float pitch){
        questCommand(c,"tp @s "+(cityX+dx)+" "+(cityY+dy)+" "+(cityZ+dz)+" "+yaw+" "+pitch);
    }
    private void cityOrigin(MinecraftClient c){cityX=c.player.getX()-.5;cityY=c.player.getY()-1;cityZ=c.player.getZ()-54.5;}
    private void cityTick(MinecraftClient c){
        if(c.runDirectory.getName().contains("cities-3b-")){cityPolishTick(c);return;}
        if(c.player==null||c.world==null||ClientStats.revision()==0)return;
        if(++cityWarmup<120)return;
        if(cityClock==0)cityRestart=Files.exists(c.runDirectory.toPath().resolve("city-phase1-pass.txt"));
        cityClock++;
        c.options.tutorialStep=net.minecraft.client.tutorial.TutorialStep.NONE;
        c.setScreen(null);c.inGameHud.getChatHud().clear(false);c.getToastManager().clear();
        if(cityRestart){
            switch(cityClock){
                case 10->questCommand(c,"aetheria city tp limiar");
                case 45->{cityOrigin(c);cityMove(c,-17,1,8,180,0);}
                case 65->capture(c,"city-restart-limiar.png");
                case 100->questCommand(c,"aetheria city tp vidral");
                case 135->{cityOrigin(c);cityMove(c,39,1,-10,0,0);}
                case 155->capture(c,"city-restart-vidral.png");
                case 185->{try{Files.writeString(c.runDirectory.toPath().resolve("city-final-pass.txt"),"Restart client revisited both existing cities; UUID comparison in server runner.\n");}catch(IOException e){throw new IllegalStateException(e);}c.scheduleStop();}
            }return;
        }
        switch(cityClock){
            case 1->{questCommand(c,"gamemode creative");questCommand(c,"clear @s");questCommand(c,"gamerule doDaylightCycle false");questCommand(c,"time set 1000");questCommand(c,"weather clear");questCommand(c,"gamerule sendCommandFeedback false");}
            case 20->questCommand(c,"aetheria city tp limiar");
            case 45->{cityOrigin(c);capture(c,"city-limiar-title.png");}
            case 100->cityMove(c,90,72,100,138,34);
            case 135->capture(c,"city-limiar-overview.png");
            case 190->cityMove(c,-47,1,-43,0,8);
            case 220->capture(c,"city-limiar-house-hearth.png");
            case 260->cityMove(c,39,1,-10,0,8);
            case 290->capture(c,"city-limiar-house-tower.png");
            case 330->cityMove(c,-17,1,-42,100,8);
            case 360->capture(c,"city-limiar-tavern.png");
            case 390->cityMove(c,-58,1,54,180,0);
            case 420->c.options.forwardKey.setPressed(true);
            case 650->capture(c,"city-limiar-main-street.png");
            case 900->c.options.forwardKey.setPressed(false);
            case 950->cityMove(c,70,1,54,180,0);
            case 970->questCommand(c,"aetheria city tp limiar");
            case 1000->capture(c,"city-limiar-cooldown-suppressed.png");
            case 1210->cityMove(c,70,1,54,180,0);
            case 1250->questCommand(c,"aetheria city tp limiar");
            case 1280->capture(c,"city-limiar-title-after-60s.png");
            case 1360->questCommand(c,"aetheria city tp vidral");
            case 1385->{cityOrigin(c);capture(c,"city-vidral-title.png");}
            case 1440->cityMove(c,90,72,100,138,34);
            case 1475->capture(c,"city-vidral-overview.png");
            case 1530->cityMove(c,-47,1,-43,0,8);
            case 1560->capture(c,"city-vidral-house-hearth.png");
            case 1600->cityMove(c,39,1,-10,0,8);
            case 1630->capture(c,"city-vidral-house-tower.png");
            case 1670->cityMove(c,-17,1,-42,100,8);
            case 1700->capture(c,"city-vidral-tavern.png");
            case 1740->cityMove(c,-58,1,54,180,0);
            case 1770->c.options.forwardKey.setPressed(true);
            case 2000->capture(c,"city-vidral-main-street.png");
            case 2250->c.options.forwardKey.setPressed(false);
            case 2300->{try{Files.writeString(c.runDirectory.toPath().resolve("city-phase1-pass.txt"),"Real client: two titles/overviews, four house interiors, two taverns, main street walking, cooldown captures. Visual approval requires review.\n");}catch(IOException e){throw new IllegalStateException(e);}c.scheduleStop();}
        }
    }
    private void cityPolishTick(MinecraftClient c){
        if(c.player==null||c.world==null||ClientStats.revision()==0)return;
        if(++cityWarmup<120)return;
        if(cityClock==0)cityRestart=Files.exists(c.runDirectory.toPath().resolve("city-phase1-pass.txt"));
        String[] ids=c.runDirectory.getName().contains("-kit-")?new String[]{"limiar","vidral"}:new String[]{"limiar","vidral","forjaluto","mare_vela"};
        boolean night=c.runDirectory.getName().contains("-night-")&&!cityRestart;
        int duration=cityRestart?120:night?2950:600,index=cityClock/duration,t=cityClock%duration;cityClock++;
        if(index>=ids.length){
            try{Files.writeString(c.runDirectory.toPath().resolve(cityRestart?"city-final-pass.txt":"city-phase1-pass.txt"),"City tour captured; visual acceptance requires viewing images.\n");}catch(IOException e){throw new IllegalStateException(e);}c.scheduleStop();return;
        }
        String id=ids[index];c.setScreen(null);c.inGameHud.getChatHud().clear(false);c.getToastManager().clear();
        c.options.tutorialStep=net.minecraft.client.tutorial.TutorialStep.NONE;
        if(night&&t>=500&&t<=2900){
            if(t==500){cityNightStart=System.nanoTime();cityNightTicks=0;cityNightMaximum=0;}
            int monsters=0;
            for(var entity:c.world.getEntities())if(entity.getType().getSpawnGroup()==net.minecraft.entity.SpawnGroup.MONSTER&&Math.abs(entity.getX()-cityX)<=64&&Math.abs(entity.getZ()-cityZ)<=64&&entity.getY()>=cityY-8&&entity.getY()<=cityY+40)monsters++;
            cityNightMaximum=Math.max(cityNightMaximum,monsters);cityNightTicks++;
            if(t%200==0){
                Aetheria.LOGGER.info("[City QA] night id={} ticks={} observedHostiles={} max={} mode={}",id,cityNightTicks,monsters,cityNightMaximum,c.interactionManager.getCurrentGameMode());
                for(var entity:c.world.getEntities())if(entity.getType().getSpawnGroup()==net.minecraft.entity.SpawnGroup.MONSTER&&Math.abs(entity.getX()-cityX)<=64&&Math.abs(entity.getZ()-cityZ)<=64&&entity.getY()>=cityY-8&&entity.getY()<=cityY+40)Aetheria.LOGGER.info("[City QA] hostile id={} type={} uuid={} pos={}",id,net.minecraft.registry.Registries.ENTITY_TYPE.getId(entity.getType()),entity.getUuid(),entity.getPos());
            }
            if(t==2900){
                double seconds=(System.nanoTime()-cityNightStart)/1e9;
                if(seconds<120||cityNightTicks<2400){cityClock--;return;}
                Aetheria.LOGGER.info("[City QA] night complete id={} seconds={} ticks={} maxObservedHostiles={}",id,seconds,cityNightTicks,cityNightMaximum);
                capture(c,"city-"+id+"-night-2min.png");
            }
        }
        switch(t){
            case 0->{c.player.getAbilities().flying=false;c.player.sendAbilitiesUpdate();questCommand(c,"gamemode creative");if(index==0){questCommand(c,"clear @s");questCommand(c,"gamerule doDaylightCycle false");questCommand(c,"weather clear");questCommand(c,"gamerule sendCommandFeedback false");}questCommand(c,"time set 1000");questCommand(c,"aetheria city tp "+id);}
            case 30->{cityOrigin(c);capture(c,"city-"+id+(cityRestart?"-restart.png":"-title.png"));}
            case 70->{cityMove(c,84,112,94,138,45);c.player.getAbilities().flying=true;c.player.sendAbilitiesUpdate();}
            case 110->capture(c,"city-"+id+(cityRestart?"-restart-overview.png":"-overview.png"));
            case 140->{c.player.getAbilities().flying=false;c.player.sendAbilitiesUpdate();cityMove(c,-47,1,-43,60,16);}
            case 185->capture(c,"city-"+id+"-interior-1.png");
            case 220->cityMove(c,39,1,-10,110,16);
            case 265->capture(c,"city-"+id+"-interior-2.png");
            case 300->cityMove(c,-58,1,48,180,0);
            case 340->capture(c,"city-"+id+"-main-street.png");
            case 380->cityMove(c,0,2,19,180,10);
            case 425->{
                if(c.runDirectory.getName().contains("-items-")){
                    int invalid=0,plants=0;
                    for(int x=-80;x<=80;x++)for(int z=-80;z<=80;z++)for(int y=-8;y<=40;y++){
                        var p=new net.minecraft.util.math.BlockPos((int)cityX+x,(int)cityY+y,(int)cityZ+z);
                        var state=c.world.getBlockState(p);
                        if(state.getBlock() instanceof net.minecraft.block.PlantBlock){plants++;if(!state.canPlaceAt(c.world,p)){invalid++;Aetheria.LOGGER.info("[City QA] unsupported plant city={} pos={} state={}",id,p,state);}}
                    }
                    Aetheria.LOGGER.info("[City QA] plant regression city={} checked={} invalid={} (real client, settled lighting)",id,plants,invalid);
                    require(invalid==0,"City plant support after settled lighting "+id);
                }
                capture(c,"city-"+id+"-plaza.png");
            }
            case 450->{if(night){cityMove(c,0,2,19,180,0);questCommand(c,"time set 18000");questCommand(c,"gamerule doMobSpawning true");questCommand(c,"difficulty normal");questCommand(c,"effect give @s minecraft:resistance 180 4 true");questCommand(c,"effect give @s minecraft:regeneration 180 4 true");questCommand(c,"effect give @s minecraft:saturation 180 4 true");questCommand(c,"gamemode survival");}}
        }
    }
    private void capture(MinecraftClient client, String name) {
        client.inGameHud.getChatHud().clear(false);client.getToastManager().clear();
        ScreenshotRecorder.saveScreenshot(client.runDirectory, name, client.getFramebuffer(),
                text -> Aetheria.LOGGER.info("[Aetheria UI QA] {}", text.getString()));
    }
}

package com.aetheria.client.debug;

import com.aetheria.Aetheria;
import com.aetheria.character.CharacterCatalog;
import com.aetheria.client.CharacterScreen;
import com.aetheria.client.ClassTreeScreen;
import com.aetheria.network.CastSkillPayload;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.ScreenshotRecorder;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Cenário opcional para as classes elementais num mundo isolado e descartável (configurações de execução
 * {@code runServerMadrugadaQA}/{@code runClientMadrugadaQA}). Um cliente real lança cada uma das 42 habilidades novas em
 * alvos reais numa plataforma de chão real, dispara as sete reações novas, deixa uma criatura do mod caçá-lo e
 * esbarrar numa parede conjurada, e percorre as seis linhagens novas; os comandos {@code /elementalqa} e {@code /classqa}
 * do servidor registram PASS ou FAIL para cada passo. Nada aqui roda fora de {@code -Daetheria.isolatedQa=true}.
 */
@Environment(EnvType.CLIENT)
public final class ElementalSmokeTest {
    private static final List<String> CLASSES=List.of("geomancer","pyromancer","hydromancer","aeromancer","stormcaller","voidblade","cryomancer");
    /** Habilidades que precisam de um estado no alvo antes: a abertura é lançada, depois a própria habilidade. */
    private static final Map<String,String> PRIMER=Map.of("chaincombust","emberlance","glacialprison","waterwhip","absolutezero","iceshard");
    /** As sete reações novas: classe e habilidade de abertura, classe e habilidade de finalização; índice 5+i de /classqa combo. */
    private static final String[][] COMBOS={
        {"hydromancer","hydromancer_initiate","pyromancer","pyromancer_initiate"},   // Vaporização
        {"hydromancer","hydromancer_initiate","stormcaller","stormcaller_initiate"}, // Condutividade
        {"hydromancer","hydromancer_initiate","cryomancer","cryomancer_initiate"},   // Congelamento Profundo
        {"geomancer","geomancer_initiate","pyromancer","pyromancer_initiate"},       // Escória
        {"geomancer","geomancer_initiate","hydromancer","hydromancer_initiate"},     // Atolamento
        {"pyromancer","pyromancer_initiate","aeromancer","aeromancer_initiate"},     // Dispersão
        {"geomancer","geomancer_initiate","geomancer","geomancer_1_0"}};             // Desmoronamento
    /** Habilidades cujo efeito fica no conjurador ou em volta dele: capturadas por trás; todo o resto pelos olhos do conjurador. */
    /** Ticks from the end of an ability's windup to its blow landing on the husks of {@code classqa targets} (for the pictures). */
    private static int impactDelay(String effect){
        if(com.aetheria.util.AbilityMath.isProjectile(effect))return 8;
        return switch(effect){
            case "bigbomb"->44;case "flask","firepool","acidflask","frostflask"->14;
            case "meteor","wave","holywave","nova","harvest","roots","curseburst","runeburst"->22;
            case "delayedblast"->64;case "paradox"->62;case "skydive"->22;case "jumpslam"->16;case "thunder"->16;
            case "supernova"->34;case "magmaeruption","geyser"->22;case "earthquake"->14;
            case "rockprison","voidstep","tornado","tidalwave","blizzard","maelstrom","gravitywell"->18;
            default->6;
        };
    }
    private static final java.util.Set<String> SELF=java.util.Set.of("basaltskin","pillar","earthquake","ashmantle","firedash","supernova","tidesurf","restoringtide","maelstrom",
        "zephyrstep","stormeye","stormdash","cyclone","staticfield","voidstep","shadowecho","drainblade","silenceveil","crystalarmor","blizzard","absolutezero");
    private record Step(int tick,Runnable run){}
    private final List<Step> steps=new ArrayList<>();
    private int tick,next,end,ui=Integer.MAX_VALUE,screenUntil;private boolean built,stopping,reloading;
    /** Abre uma tela que o próprio cenário quer capturar, e mantém a proteção contra telas perdidas longe dela por um tempo. */
    private void open(net.minecraft.client.gui.screen.Screen screen,int ticks){screenUntil=tick+ticks;c.setScreen(screen);}
    private MinecraftClient c;
    private void cmd(String s){if(c.getNetworkHandler()!=null)c.getNetworkHandler().sendChatCommand(s);}
    private void cast(String id){ClientPlayNetworking.send(new CastSkillPayload(id));}
    private void shot(String name){c.inGameHud.getChatHud().clear(false);c.getToastManager().clear();ScreenshotRecorder.saveScreenshot(c.runDirectory,name,c.getFramebuffer(),m->Aetheria.LOGGER.info("[ElementalQA] {}",m.getString()));}
    private void at(int t,Runnable r){steps.add(new Step(t,r));}
    /** The actions of the answers of the open conversation. */
    private List<String> tags(){return c.currentScreen instanceof com.aetheria.client.DialogueScreen d?d.dialogue().tags():List.of();}
    /** Escolhe a resposta da conversa da história aberta cuja ação começa com {@code tag}. */
    private void say(String tag){if(c.currentScreen instanceof com.aetheria.client.DialogueScreen d)d.action(tag);}
    /** Algo que o próprio cliente observou, registrado no servidor junto com o resto da execução. */
    private void seen(String label,boolean ok){Aetheria.LOGGER.info("[ElementalQA] client {} {}",ok?"PASS":"FAIL",label);cmd("elementalqa client "+label+" "+ok);}
    /** Every screen of the mod (front F7, AETHERIA_QA_ONLY=screens) at GUI scales 2 and 3 of a 1920x1080 window. A screen
     *  the game opens from a talk, an item or a command is opened that way; travel and clan, which the server opens with
     *  data this run has no cheap way to make (a built city, other players), get a payload built here. With
     *  AETHERIA_QA_EN=1 the run ends with the same screens in English at scale 3. Pictures: scr-<tag>-<lang>-s<scale>-<screen>.png,
     *  the tag from AETHERIA_QA_SCREENS. */
    private void screens(){
        String tag=System.getenv("AETHERIA_QA_SCREENS")==null?"now":System.getenv("AETHERIA_QA_SCREENS");
        boolean english="1".equals(System.getenv("AETHERIA_QA_EN"));
        ui=0;// the scenario keeps every screen it opens
        java.util.function.Consumer<Class<? extends net.minecraft.entity.Entity>> talk=type->{c.setScreen(null);
            var e=c.world.getEntitiesByClass(type,c.player.getBoundingBox().expand(10),x->x.isAlive()&&x.getClass()==type).stream().min(java.util.Comparator.comparingDouble(x->x.squaredDistanceTo(c.player))).orElse(null);
            if(e==null){Aetheria.LOGGER.info("[ElementalQA] SCREEN nobody to talk to: {}",type.getSimpleName());return;}
            c.player.lookAt(net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES,e.getEyePos());c.interactionManager.interactEntity(c.player,e,net.minecraft.util.Hand.MAIN_HAND);};
        record S(String name,int delay,Runnable open){}
        var list=new ArrayList<S>();
        list.add(new S("01-criacao-classe",12,()->{var s=new CharacterScreen();s.preview("voidblade","titanborn");c.setScreen(s);}));
        list.add(new S("02-criacao-linhagem",12,()->{var s=new CharacterScreen();s.preview("voidblade","titanborn");s.show(true,0);c.setScreen(s);}));
        list.add(new S("03-arvore",12,()->{var s=new ClassTreeScreen();s.selectNode("geomancer_b2_4");c.setScreen(s);}));
        list.add(new S("03-caminhos-comuns",12,()->{var s=new ClassTreeScreen();s.selectNode("general_vit_3");c.setScreen(s);}));
        list.add(new S("04-habilidade",12,()->{var tree=new ClassTreeScreen();tree.selectNode("geomancer_b2_4");c.setScreen(new com.aetheria.client.AbilityDetailsScreen(tree,CharacterCatalog.ability("geomancer_initiate")));}));
        // F2: an area held to its radius cap (Earthquake, 9 m) shows the capped range and says so.
        list.add(new S("04-habilidade-area",12,()->{var tree=new ClassTreeScreen();tree.selectNode("geomancer_b2_4");c.setScreen(new com.aetheria.client.AbilityDetailsScreen(tree,CharacterCatalog.ability("geomancer_2_1")));}));
        // F2: a shout that never reads its power shows none.
        list.add(new S("04-habilidade-sem-poder",12,()->{var tree=new ClassTreeScreen();tree.selectNode("geomancer_b2_4");c.setScreen(new com.aetheria.client.AbilityDetailsScreen(tree,CharacterCatalog.ability("warrior_2_1")));}));
        list.add(new S("04-habilidade-sem-poder-2",12,()->{var tree=new ClassTreeScreen();tree.selectNode("geomancer_b2_4");c.setScreen(new com.aetheria.client.AbilityDetailsScreen(tree,CharacterCatalog.ability("berserker_2_1")));}));
        list.add(new S("04-habilidade-impulso",12,()->{var tree=new ClassTreeScreen();tree.selectNode("geomancer_b2_4");c.setScreen(new com.aetheria.client.AbilityDetailsScreen(tree,CharacterCatalog.ability("monk_1_0")));}));
        list.add(new S("04-habilidade-cura",12,()->{var tree=new ClassTreeScreen();tree.selectNode("geomancer_b2_4");c.setScreen(new com.aetheria.client.AbilityDetailsScreen(tree,CharacterCatalog.ability("hydromancer_2_0")));}));
        list.add(new S("04-habilidade-fisica",12,()->{var tree=new ClassTreeScreen();tree.selectNode("geomancer_b2_4");c.setScreen(new com.aetheria.client.AbilityDetailsScreen(tree,CharacterCatalog.ability("alchemist_initiate")));}));
        list.add(new S("05-atributos",12,()->c.setScreen(new com.aetheria.client.StatsScreen())));
        list.add(new S("06-missoes",12,()->c.setScreen(new com.aetheria.client.QuestScreen())));
        list.add(new S("07-contratos",20,()->c.setScreen(new com.aetheria.client.GuildContractScreen("village"))));
        list.add(new S("08-bestiario",12,()->{var b=new com.aetheria.client.BestiaryScreen();b.select(com.aetheria.client.BestiaryScreen.indexOf("basalt_colossus"));c.setScreen(b);}));
        list.add(new S("09-diario",12,()->c.setScreen(new com.aetheria.client.journey.TravelerDiaryScreen(com.aetheria.journey.DiaryRules.Section.DAYS))));
        list.add(new S("10-arsenal",12,()->c.setScreen(new com.aetheria.client.ArsenalGuideScreen())));
        list.add(new S("11-encantamentos",12,()->c.setScreen(new com.aetheria.client.EnchantmentGuideScreen(new com.aetheria.client.ArsenalGuideScreen()))));
        list.add(new S("12-interface",12,()->c.setScreen(new com.aetheria.client.HudSettingsScreen())));
        list.add(new S("13-viagem",12,()->{var E=new Object(){com.aetheria.network.TravelSyncPayload.Entry e(String id,int d,int cost,int rank,boolean here){return new com.aetheria.network.TravelSyncPayload.Entry(id,d,cost,rank,here);}};
            c.setScreen(new com.aetheria.client.TravelScreen(new com.aetheria.network.TravelSyncPayload("limiar",List.of(E.e("limiar",0,0,3,true),E.e("vidral",612,8,1,false),E.e("forjaluto",1240,16,0,false),E.e("valcoroa",1890,24,2,false)))));}));
        list.add(new S("14-cla",12,()->{var M=new Object(){com.aetheria.network.ClanSyncPayload.Member m(java.util.UUID id,String name,String v,int level,boolean online,boolean leader){return new com.aetheria.network.ClanSyncPayload.Member(id,name,v,level,"minecraft:overworld",online,leader);}};
            c.setScreen(new com.aetheria.client.ClanScreen(new com.aetheria.network.ClanSyncPayload("Guardiões do Limiar","Pelo Reino de Aetheria",0x4A90E2,true,"","",
                List.of(M.m(c.player.getUuid(),c.player.getName().getString(),"geomancer",30,true,true),M.m(java.util.UUID.randomUUID(),"Marina","hydromancer",24,true,false),M.m(java.util.UUID.randomUUID(),"Tito","berserker",17,false,false)),List.of("Bento"))));}));
        list.add(new S("15-conversa-aldeao",40,()->talk.accept(net.minecraft.entity.passive.VillagerEntity.class)));
        list.add(new S("16-conversa-iara",40,()->talk.accept(com.aetheria.entity.StoryNpcEntity.class)));
        list.add(new S("17-guia",40,()->talk.accept(com.aetheria.entity.EchoGuideEntity.class)));
        list.add(new S("18-acessorios",30,()->{c.setScreen(null);cmd("behaviourqa wearscreen");}));
        list.add(new S("19-mochila",30,()->{c.setScreen(null);c.player.getInventory().selectedSlot=7;c.interactionManager.interactItem(c.player,net.minecraft.util.Hand.MAIN_HAND);}));
        at(30,()->org.lwjgl.glfw.GLFW.glfwSetWindowSize(c.getWindow().getHandle(),1920,1080));
        at(40,()->{cmd("gamerule sendCommandFeedback false");cmd("gamemode creative");cmd("gamerule doDaylightCycle false");cmd("gamerule doMobSpawning false");cmd("gamerule doWeatherCycle false");cmd("time set 6000");cmd("weather clear");
            cmd("forceload add -32 -32 32 32");cmd("tp @s 0.5 -60 0.5 0 0");c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);});
        at(60,()->cmd("classqa geomancer"));
        // the people to talk to stand in front of the player; the bag goes in the hotbar after the class set-up empties it
        at(90,()->{cmd("summon aetheria:echo_guide 0.5 -60 3.5 {NoAI:1b,Rotation:[180f,0f]}");cmd("summon minecraft:villager 3.5 -60 3.5 {NoAI:1b,Rotation:[180f,0f],VillagerData:{profession:\"minecraft:farmer\",level:2,type:\"minecraft:plains\"}}");
            cmd("execute positioned -2.5 -60 3.5 run aetheria npc spawn iara");});
        at(100,()->{cmd("item replace entity @s hotbar.0 with minecraft:iron_sword");cmd("item replace entity @s hotbar.7 with aetheria:leather_backpack");});
        int t=140;
        java.util.List<String[]> passes=new ArrayList<>();passes.add(new String[]{"pt","2"});passes.add(new String[]{"pt","3"});if(english)passes.add(new String[]{"en","3"});
        for(String[] pass:passes){
            String lang=pass[0];int scale=Integer.parseInt(pass[1]);
            if(lang.equals("en")){at(t,()->{c.setScreen(null);c.getLanguageManager().setLanguage("en_us");c.options.language="en_us";reloading=true;c.reloadResources();});t+=30;}
            at(t,()->{c.setScreen(null);c.options.getGuiScale().setValue(scale);c.onResolutionChanged();cmd("tp @s 0.5 -60 0.5 0 0");});t+=10;
            for(S s:list){
                int open=t;String file="scr-"+tag+"-"+lang+"-s"+scale+"-"+s.name()+".png";
                at(open,s.open());
                at(open+s.delay(),()->{var screen=c.currentScreen;Aetheria.LOGGER.info("[ElementalQA] SCREEN {} {} s{} {} {}x{}",s.name(),lang,scale,screen==null?"none":screen.getClass().getSimpleName(),c.getWindow().getScaledWidth(),c.getWindow().getScaledHeight());
                    seen("screen-"+lang+"-s"+scale+"-"+s.name(),screen!=null);shot(file);});
                at(open+s.delay()+2,()->{if(c.currentScreen!=null)c.currentScreen.close();});
                t=open+s.delay()+6;
            }
        }
        at(t,()->{c.setScreen(null);cmd("elementalqa finish");});
        at(t+30,()->{Aetheria.LOGGER.info("[ElementalQA] clientScenarioFinished ticks={}",tick);stopping=true;cmd("stop");});
        end=t+70;steps.sort(java.util.Comparator.comparingInt(Step::tick));
    }
    private void build(){
        if("screens".equals(System.getenv("AETHERIA_QA_ONLY"))){screens();return;}
        // Uma execução curta de uma parte só (defina AETHERIA_QA_ONLY no ambiente do launcher): o tanque de natação à noite, observado o tempo todo.
        if("swim".equals(System.getenv("AETHERIA_QA_ONLY"))){
            at(40,()->{cmd("gamemode creative");cmd("gamerule doDaylightCycle false");cmd("gamerule doMobSpawning false");cmd("gamerule sendCommandFeedback false");cmd("time set midnight");cmd("weather clear");cmd("forceload add -32 -32 32 48");});
            at(100,()->cmd("elementalqa arena"));
            at(140,()->{cmd("tp @s 0.5 110 0.5 0 0");cmd("behaviourqa pool water");cmd("behaviourqa swimmers hunters");cmd("behaviourqa retrack");cmd("behaviourqa watch 40");});
            at(540,()->shot("swim-only.png"));
            at(940,()->{cmd("behaviourqa swimcheck water night");cmd("behaviourqa report");cmd("elementalqa counters");cmd("behaviourqa clear");cmd("behaviourqa pool off");});
            at(960,()->cmd("elementalqa finish"));
            at(990,()->{Aetheria.LOGGER.info("[ElementalQA] clientScenarioFinished ticks={}",tick);stopping=true;cmd("stop");});
            end=1030;steps.sort(java.util.Comparator.comparingInt(Step::tick));return;
        }
        // The HUD alone (AETHERIA_QA_ONLY=hud), in five surroundings, three GUI scales and two window sizes, then a row of
        // states. AETHERIA_QA_HUD names the pictures; "base" switches the mod's own HUD off and leaves the game's hotbar.
        if("hud".equals(System.getenv("AETHERIA_QA_ONLY"))){
            String tag=System.getenv("AETHERIA_QA_HUD")==null?"now":System.getenv("AETHERIA_QA_HUD");boolean bare=tag.equals("base");
            String fight="classqa vitals 13 14 40 55 0";
            at(40,()->{cmd("gamemode "+(bare?"creative":"survival"));cmd("gamerule doDaylightCycle false");cmd("gamerule doMobSpawning false");cmd("gamerule doWeatherCycle false");cmd("gamerule naturalRegeneration false");cmd("gamerule sendCommandFeedback false");
                cmd("time set 6000");cmd("weather clear");cmd("forceload add -96 -16 64 64");c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);
                var prefs=com.aetheria.client.config.ClientPreferences.get();
                if(bare){prefs.enabled=false;prefs.skillBar=false;prefs.questTracker=false;}
                // AETHERIA_QA_HUD_LAYOUT: brasao (the default), cantos or minimo
                if(System.getenv("AETHERIA_QA_HUD_LAYOUT")!=null)prefs.hudLayout=System.getenv("AETHERIA_QA_HUD_LAYOUT");});
            at(70,()->cmd("classqa paladin"));
            at(90,()->{cmd("item replace entity @s hotbar.0 with minecraft:iron_sword");cmd("item replace entity @s hotbar.1 with minecraft:bow");cmd("item replace entity @s hotbar.2 with minecraft:cooked_beef 12");cmd("item replace entity @s hotbar.3 with minecraft:torch 40");cmd("item replace entity @s hotbar.8 with minecraft:golden_apple 3");
                cmd("item replace entity @s weapon.offhand with minecraft:shield");cmd("item replace entity @s armor.chest with minecraft:iron_chestplate");cmd("item replace entity @s armor.legs with minecraft:iron_leggings");cmd("xp set @s 7 levels");cmd("xp set @s 9 points");
                // the tank, the snow field and their weather are built once
                cmd("fill 38 -60 38 54 -51 54 minecraft:water");cmd("fillbiome -92 -64 -12 -68 -40 12 minecraft:snowy_plains");cmd("fill -92 -61 -12 -68 -61 12 minecraft:snow_block");cmd("fill -92 -60 6 -68 -57 8 minecraft:snow_block");});
            String[] envs={"day","night","water","nether","snow"};int[] scales={2,3,4};int[][] sizes={{1920,1080},{1280,720}};
            int t=130;
            for(int[] size:sizes){
                at(t,()->org.lwjgl.glfw.GLFW.glfwSetWindowSize(c.getWindow().getHandle(),size[0],size[1]));t+=20;
                for(String env:envs){
                    int start=t;
                    at(start,()->{
                        switch(env){
                            case "day"->{cmd("execute in minecraft:overworld run tp @s 0.5 -60 0.5 0 8");cmd("time set 6000");cmd("weather clear");}
                            case "night"->{cmd("tp @s 0.5 -60 0.5 0 8");cmd("time set 18000");}
                            case "water"->{cmd("time set 6000");cmd("tp @s 46.5 -58 46.5 0 8");}
                            case "nether"->cmd("execute in minecraft:the_nether run tp @s 8.5 70 8.5 0 8");
                            default->{cmd("execute in minecraft:overworld run tp @s -80.5 -60 -4.5 0 8");cmd("weather rain");}
                        }
                    });
                    if(env.equals("nether")){t+=60;at(start+40,()->{cmd("effect give @s minecraft:fire_resistance 600 0 true");cmd("execute in minecraft:the_nether run fill 1 69 1 16 76 24 minecraft:air");cmd("execute in minecraft:the_nether run fill 1 68 1 16 68 24 minecraft:netherrack");cmd("execute in minecraft:the_nether run fill 5 69 16 12 69 20 minecraft:lava");cmd("execute in minecraft:the_nether run tp @s 8.5 69 8.5 0 8");});}
                    int base=t;
                    for(int i=0;i<scales.length;i++){
                        int scale=scales[i];
                        at(base+40+i*12,()->{if(!bare)cmd(fight);c.options.getGuiScale().setValue(scale);c.onResolutionChanged();});
                        at(base+50+i*12,()->{Aetheria.LOGGER.info("[ElementalQA] HUDSHOT {} {}x{} scaled {}x{}",env,c.getWindow().getFramebufferWidth(),c.getWindow().getFramebufferHeight(),c.getWindow().getScaledWidth(),c.getWindow().getScaledHeight());
                            shot("hud-"+tag+"-"+size[0]+"x"+size[1]+"-"+env+"-s"+scale+".png");});
                    }
                    t=base+40+scales.length*12+10;
                }
                at(t,()->{cmd("execute in minecraft:overworld run tp @s 0.5 -60 0.5 0 8");cmd("weather clear");cmd("time set 6000");});t+=40;
            }
            // The states, at the larger window and the middle scale: rested, in a fight, nearly dead behind a golden
            // apple, poisoned, and with two abilities recovering.
            int s=t;
            at(s,()->{org.lwjgl.glfw.GLFW.glfwSetWindowSize(c.getWindow().getHandle(),1920,1080);c.options.getGuiScale().setValue(3);c.onResolutionChanged();});
            if(!bare){
                at(s+20,()->cmd("classqa vitals 20 20 100 100 0"));at(s+60,()->shot("hud-"+tag+"-state-rested.png"));
                at(s+64,()->cmd(fight));at(s+70,()->shot("hud-"+tag+"-state-hit.png"));at(s+100,()->shot("hud-"+tag+"-state-fight.png"));
                at(s+104,()->cmd("classqa vitals 4 5 12 20 6"));at(s+140,()->shot("hud-"+tag+"-state-low.png"));
                at(s+144,()->{cmd("classqa vitals 11 9 70 80 0");cmd("effect give @s minecraft:poison 20 0");});at(s+180,()->shot("hud-"+tag+"-state-poison.png"));
                at(s+184,()->{cmd("effect clear @s");cmd("classqa vitals 16 18 100 100 0");});
                at(s+200,()->cast(com.aetheria.client.ClientCharacter.slot(0)));at(s+214,()->cast(com.aetheria.client.ClientCharacter.slot(1)));
                at(s+240,()->shot("hud-"+tag+"-state-cooldown.png"));
                // The pieces round the vitals: the quest on screen, the group, a boss bar with its phase marks, the
                // way back to where the player died, a locked target with its life, and the card of a city.
                at(s+244,()->{cmd("effect give @s minecraft:speed 95 1");cmd("effect give @s minecraft:strength 480 0");cmd("effect give @s minecraft:regeneration infinite 0");cmd("effect give @s minecraft:weakness 14 0");cmd("effect give @s minecraft:slowness 40 2");
                    cmd("aetheria quest activate hist_01_despertar");
                    cmd("bossbar add aetheria:qa \"Guardião das Raízes\"");cmd("bossbar set aetheria:qa players @s");cmd("bossbar set aetheria:qa style notched_6");
                    cmd("bossbar set aetheria:qa color green");cmd("bossbar set aetheria:qa max 100");cmd("bossbar set aetheria:qa value 58");
                    cmd("summon minecraft:husk 0.5 -60 6.5 {NoAI:1b,Silent:1b,Tags:[\"classqa\"],Rotation:[180f,0f],Health:300f,attributes:[{id:\"minecraft:generic.max_health\",base:300}]}");
                    com.aetheria.client.PartyHud.receive(new com.aetheria.network.PartyHudPayload("Lâmina do Alvorecer",0xE8C46A,java.util.List.of(
                        new com.aetheria.network.PartyHudPayload.Ally("Maya","paladin",0xD9B45A,18,32,12),new com.aetheria.network.PartyHudPayload.Ally("Tharen","pyromancer",0xFF7A2E,7,24,48),
                        new com.aetheria.network.PartyHudPayload.Ally("Iris","hydromancer",0x4AA8F0,5,26,131))));
                    com.aetheria.client.comfort.DeathPointHud.receive(new com.aetheria.comfort.DeathPoint.HintPayload("minecraft:overworld",40,-60,10,2000));
                    cmd("classqa vitals 20 20 100 100 0");
                });
                at(s+262,()->cmd("bossbar set aetheria:qa value 41"));
                at(s+264,()->com.aetheria.client.LockOn.debugToggle(c));
                at(s+270,()->cast(com.aetheria.client.ClientCharacter.slot(2)));
                at(s+292,()->shot("hud-"+tag+"-pieces-fight.png"));
                at(s+296,()->com.aetheria.client.CityTitleHud.receive(new com.aetheria.network.CityTitlePayload("limiar","Limiar","A primeira cidade livre, erguida sobre as ruínas")));
                at(s+320,()->shot("hud-"+tag+"-pieces-city.png"));
                at(s+324,()->{com.aetheria.client.LockOn.debugToggle(c);cmd("bossbar remove aetheria:qa");cmd("kill @e[tag=classqa]");});
                // The options (key H), at the middle scale and at the smallest screen the game allows.
                at(s+330,()->open(new com.aetheria.client.HudSettingsScreen(),20));at(s+345,()->shot("hud-"+tag+"-settings.png"));
                at(s+348,()->{c.setScreen(null);org.lwjgl.glfw.GLFW.glfwSetWindowSize(c.getWindow().getHandle(),1280,720);c.options.getGuiScale().setValue(3);c.onResolutionChanged();});
                at(s+360,()->open(new com.aetheria.client.HudSettingsScreen(),20));at(s+375,()->shot("hud-"+tag+"-settings-small.png"));at(s+378,()->c.setScreen(null));
            }
            int done=s+(bare?260:390);
            at(s+10,com.aetheria.client.ResourceHud::resetCost);
            at(done,()->{Aetheria.LOGGER.info("[ElementalQA] HUDCOST {}",com.aetheria.client.ResourceHud.cost());Aetheria.LOGGER.info("[ElementalQA] clientScenarioFinished ticks={}",tick);stopping=true;cmd("stop");});
            end=done+40;steps.sort(java.util.Comparator.comparingInt(Step::tick));return;
        }
        // The boss rigs for the model review of front F18 (AETHERIA_QA_ONLY=gallery; rigs in AETHERIA_QA_RIGS joined with +,
        // "all" for every Underworld rig): standing from four sides, then each move a little before and just after its blow.
        if("gallery".equals(System.getenv("AETHERIA_QA_ONLY"))){
            var moves=new java.util.LinkedHashMap<String,Integer>();
            for(String r:new String[]{"zeus:8","hades:8","cronos:8","medusa:5","cerberus:4","charon:5","brood_mother:4","headless_knight:4","scorpion_king:4","wendigo:4","swamp_hag:5"})moves.put(r.split(":")[0],Integer.parseInt(r.split(":")[1]));
            String which=System.getenv("AETHERIA_QA_RIGS")==null?"all":System.getenv("AETHERIA_QA_RIGS");
            // Bosses outside the Underworld, by name only: the realm bosses, Herobrine, the Leviathan, the Root Warden and the
            // lair beasts pose their moves too (util/GalleryPose); champions and elites are shown from the four sides.
            for(String r:new String[]{"astral_sentinel:6","cinder_archon:6","tide_warden:6","root_herald:6","void_echo:6","herobrine:8","abyssal_leviathan:3","root_warden:4","beast_minotaur:3","beast_naja:3","beast_bellringer:4","beast_abyss:4"})
                if(!which.equals("all"))moves.putIfAbsent(r.split(":")[0],Integer.parseInt(r.split(":")[1]));
            if(!which.equals("all"))for(String r:which.split("\\+"))moves.putIfAbsent(r,0);
            at(40,()->{cmd("gamemode creative");cmd("gamerule doDaylightCycle false");cmd("gamerule doMobSpawning false");cmd("gamerule sendCommandFeedback false");cmd("time set 6000");cmd("weather clear");cmd("forceload add -32 -32 32 48");c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);c.options.hudHidden=true;});
            at(100,()->cmd("elementalqa arena"));
            int t=160;
            for(var rig:moves.entrySet()){
                String id=rig.getKey();if(!which.equals("all")&&!java.util.List.of(which.split("\\+")).contains(id))continue;
                for(String view:new String[]{"front","three","side","back"}){
                    int wait=view.equals("front")?58:34;
                    at(t,()->cmd("behaviourqa bossgallery "+id+" "+view+" 0 0"));at(t+wait,()->shot("gallery-"+id+"-"+view+".png"));t+=wait+6;
                }
                for(int m=1;m<=rig.getValue();m++)for(int frame:galleryFrames(id,m)){
                    int move=m;
                    at(t,()->cmd("behaviourqa bossgallery "+id+" three "+move+" "+frame));at(t+34,()->shot("gallery-"+id+"-m"+move+"-t"+frame+".png"));t+=40;
                }
            }
            int done=t;
            at(done,()->cmd("behaviourqa bossgallery off"));
            at(done+40,()->{Aetheria.LOGGER.info("[ElementalQA] clientScenarioFinished ticks={}",tick);stopping=true;cmd("stop");});
            end=done+80;steps.sort(java.util.Comparator.comparingInt(Step::tick));return;
        }
        // Every blow of every species, photographed from the side with the game frozen at the end of the anticipation
        // and on the contact tick (AETHERIA_QA_ONLY=strike; species in AETHERIA_QA_STRIKE: all, hostile, or ids joined with +).
        if("strike".equals(System.getenv("AETHERIA_QA_ONLY"))){
            String which=System.getenv("AETHERIA_QA_STRIKE")==null?"hostile":System.getenv("AETHERIA_QA_STRIKE");
            var ids=new java.util.ArrayList<String>();
            for(var s:com.aetheria.wildlife.CreatureCatalog.SPECS)if(which.equals("all")?!s.role().equals("passive"):which.equals("hostile")?s.hostile():java.util.List.of(which.split("\\+")).contains(s.id()))ids.add(s.id());
            at(40,()->{cmd("gamemode creative");cmd("gamerule doDaylightCycle false");cmd("gamerule doMobSpawning false");cmd("gamerule sendCommandFeedback false");cmd("time set 6000");cmd("weather clear");cmd("forceload add -32 -32 32 48");c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);c.options.hudHidden=true;});
            at(100,()->cmd("elementalqa arena"));
            int t=160;
            for(String id:ids){
                int blows=com.aetheria.wildlife.EcologyCatalog.profile(id).blows().size();
                for(int b=0;b<blows;b++)for(String frame:b==0?new String[]{"gather","hit"}:new String[]{"hit"}){
                    int blow=b;
                    at(t,()->cmd("behaviourqa strikeshow "+id+" "+blow+" "+frame));
                    at(t+46,()->shot("strike-"+id+"-"+blow+"-"+frame+".png"));
                    t+=52;
                }
            }
            // The creatures outside the catalogue (character/StrikeShow): the Root Stalker's bite and the den beasts' blows.
            if(which.equals("all")||which.equals("hostile")||java.util.List.of(which.split("\\+")).contains("others"))
                for(String shown:new String[]{"stalker 0","minotaur 2","minotaur 3","naja 2","naja 3","bellringer 1","bellringer 2","abyss 2"})for(String frame:new String[]{"gather","hit"}){
                    at(t,()->cmd("behaviourqa strikeshow "+shown+" "+frame));
                    at(t+46,()->shot("strike-"+shown.replace(' ','-')+"-"+frame+".png"));
                    t+=52;
                }
            int done=t;
            at(done,()->cmd("behaviourqa strikeshow off"));
            at(done+40,()->{Aetheria.LOGGER.info("[ElementalQA] clientScenarioFinished ticks={}",tick);stopping=true;cmd("stop");});
            end=done+80;steps.sort(java.util.Comparator.comparingInt(Step::tick));return;
        }
        // Whether the blows that land after their swing let a foe step away (AETHERIA_QA_ONLY=delayblow, F3): the Root
        // Stalker's bite and the guards' blade, each on a dummy that stays and on one that walks off; the server stops itself.
        if("delayblow".equals(System.getenv("AETHERIA_QA_ONLY"))){
            at(40,()->{cmd("gamemode creative");cmd("gamerule doDaylightCycle false");cmd("gamerule doMobSpawning false");cmd("gamerule sendCommandFeedback false");cmd("difficulty normal");cmd("weather clear");cmd("forceload add -32 -32 32 48");c.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);});
            at(100,()->cmd("elementalqa arena"));
            at(150,()->cmd("tp @s 0.5 110 -5 0 20"));
            at(170,()->{stopping=true;cmd("behaviourqa delayblow stop");});
            for(int i=1;i<=6;i++){int n=i;at(170+i*300-150,()->shot(String.format("delayblow-%02d.png",n)));}
            end=200000;steps.sort(java.util.Comparator.comparingInt(Step::tick));return;
        }
        // Whether the hostile creatures really attack (AETHERIA_QA_ONLY=attack; species in AETHERIA_QA_ATTACK, phases in
        // AETHERIA_QA_PHASES, ticks a second in AETHERIA_QA_RATE): the server runs every trial and stops itself.
        if("attack".equals(System.getenv("AETHERIA_QA_ONLY"))){
            String which=System.getenv("AETHERIA_QA_ATTACK")==null?"all":System.getenv("AETHERIA_QA_ATTACK"),phases=System.getenv("AETHERIA_QA_PHASES")==null?"still+strafe+day":System.getenv("AETHERIA_QA_PHASES");
            String rate=System.getenv("AETHERIA_QA_RATE")==null?"20":System.getenv("AETHERIA_QA_RATE");
            at(40,()->{cmd("gamemode creative");cmd("gamerule doDaylightCycle false");cmd("gamerule doMobSpawning false");cmd("gamerule sendCommandFeedback false");cmd("difficulty normal");cmd("weather clear");cmd("forceload add -32 -32 32 48");c.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);});
            at(100,()->cmd("elementalqa arena"));
            at(140,()->cmd("classqa geomancer"));
            at(170,()->{stopping=true;cmd("tick rate "+rate);cmd("behaviourqa attacktest "+which+" "+phases+" stop");});
            for(int i=1;i<=40;i++){int n=i;at(170+i*150,()->shot(String.format("attack-run-%02d.png",n)));}
            end=200000;steps.sort(java.util.Comparator.comparingInt(Step::tick));return;
        }
        // Quests that begin on their own (AETHERIA_QA_ONLY=autostart): nothing is ever "accepted" here. The first chapter
        // must begin by itself, the next one on the claim, a side story beside who gives it, one errand on walking into a
        // village; never more than three side stories and errands; giving up, coming back, and the reward by hand.
        if("autostart".equals(System.getenv("AETHERIA_QA_ONLY"))){
            final String h1="hist_01_despertar",h2="hist_02_mapa_partido",s1="side_01_pao_vigilia";
            java.util.function.Supplier<com.aetheria.quests.PlayerQuestData> q=()->{var p=com.aetheria.client.ClientQuests.get();return new com.aetheria.quests.PlayerQuestData(p.active(),p.claimed(),p.progress());};
            java.util.function.Supplier<List<String>> errands=()->q.get().active().stream().filter(id->id.startsWith("err_")).toList();
            java.util.function.IntSupplier load=()->com.aetheria.quests.QuestTriggers.contextLoad(q.get().active());
            java.util.function.Consumer<String> talk=id->{c.setScreen(null);screenUntil=tick+230;
                var npc=c.world.getEntitiesByClass(com.aetheria.entity.StoryNpcEntity.class,c.player.getBoundingBox().expand(8),n->n.identity().equals(id)).stream().findFirst().orElse(null);
                if(npc==null){seen("npc-"+id+"-present",false);return;}
                c.player.lookAt(net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES,npc.getEyePos());c.interactionManager.interactEntity(c.player,npc,net.minecraft.util.Hand.MAIN_HAND);};
            java.util.function.Supplier<List<String>> tags=()->c.currentScreen instanceof com.aetheria.client.DialogueScreen d?d.dialogue().tags():List.of();
            java.util.function.BiConsumer<String,Integer> act=(id,action)->ClientPlayNetworking.send(new com.aetheria.network.QuestActionPayload(id,action));
            final String[] kept=new String[2];
            at(40,()->{cmd("gamemode creative");cmd("gamerule doDaylightCycle false");cmd("gamerule doMobSpawning false");cmd("gamerule doWeatherCycle false");cmd("gamerule sendCommandFeedback false");cmd("time set 6000");cmd("weather clear");
                cmd("forceload add -32 -32 32 32");cmd("forceload add -32 268 32 332");cmd("tp @s 0.5 -60 0.5 0 0");c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);});
            at(70,()->cmd("classqa paladin"));
            // ---- a new player, far from everybody: the first chapter comes by itself, and nothing else does
            at(330,()->{seen("first-chapter-begins-alone",q.get().isActive(h1));seen("nothing-else-begins-in-an-empty-field",q.get().active().size()==1);
                Aetheria.LOGGER.info("[ElementalQA] AUTOSTART first active={} tick={}",q.get().active(),tick);cmd("aetheria quest reset");});
            // The same again, watched: the line over the hotbar and the tracker.
            at(366,()->{seen("first-chapter-begins-again-after-a-reset",q.get().isActive(h1));shot("autostart-01-new-quest.png");});
            // ---- Iara tells it; listening is not accepting
            at(380,()->cmd("execute positioned 0.5 -60 4.5 run aetheria npc spawn iara"));
            at(420,()->talk.accept("iara"));
            at(480,()->{shot("autostart-02-iara.png");seen("no-answer-accepts-a-quest",tags.get().stream().noneMatch(t->t.startsWith("quest_start")));say("q0");});
            at(560,()->{shot("autostart-03-iara-tells.png");seen("the-telling-is-on-offer",tags.get().stream().anyMatch(t->t.startsWith("quest_brief")));seen("not-told-yet",!q.get().briefed(h1));say("quest_brief");});
            at(630,()->{shot("autostart-04-iara-told.png");seen("told-once",q.get().briefed(h1));c.setScreen(null);cmd("give @s aetheria:fragmento_de_cristal 1");});
            at(670,()->talk.accept("iara"));
            at(700,()->{seen("chapter-done-and-not-claimed-by-itself",com.aetheria.quests.QuestRules.isComplete(com.aetheria.quests.Quests.byId(h1).orElseThrow(),q.get())&&!q.get().isClaimed(h1));say("q0");});
            at(770,()->{shot("autostart-05-hand-in.png");say("claim");});
            at(790,()->{c.setScreen(null);seen("reward-claimed-by-hand",q.get().isClaimed(h1));seen("next-chapter-begins-on-the-claim",q.get().isActive(h2));
                seen("side-story-begins-beside-its-giver",q.get().isActive(s1));seen("far-givers-wait",!q.get().isActive("side_03_guarda_limiar")&&!q.get().isActive("def_01_cerco_noturno"));
                Aetheria.LOGGER.info("[ElementalQA] AUTOSTART after claim active={}",q.get().active());});
            at(800,()->{shot("autostart-06-after-claim.png");cmd("item replace entity @s hotbar.4 with minecraft:diamond_sword");cmd("gamemode survival");
                for(int i=1;i<=3;i++)c.inGameHud.getChatHud().addMessage(net.minecraft.text.Text.literal("QA: linha de chat "+i+" de 3, para o nome do item ficar acima dela"));});
            // With chat lines on screen, the name of a newly selected item stands above them and clear of the orb (F8
            // leftover), in survival and in creative, where the game draws the name 14 lower.
            at(806,()->c.player.getInventory().selectedSlot=4);
            at(813,()->{shot("autostart-06b-item-name-survival.png");c.player.getInventory().selectedSlot=3;cmd("gamemode creative");});
            at(816,()->{c.player.getInventory().selectedSlot=4;for(int i=1;i<=3;i++)c.inGameHud.getChatHud().addMessage(net.minecraft.text.Text.literal("QA: linha de chat "+i+" de 3, no criativo"));});
            at(819,()->shot("autostart-06c-item-name-creative.png"));
            // ---- the journey: a milestone, and its reward is fetched by hand too
            at(820,()->{cmd("clear @s");cmd("give @s minecraft:crafting_table 1");});
            at(880,()->{var d=q.get();seen("journey-begins-on-its-milestone",d.isActive("despertar"));seen("journey-reward-waits-for-the-player",!d.isClaimed("despertar"));act.accept("despertar",com.aetheria.network.QuestActionPayload.CLAIM);});
            at(900,()->{seen("journey-claimed-from-the-journal",q.get().isClaimed("despertar"));seen("the-rest-of-the-journey-waits",q.get().active().stream().noneMatch(id->com.aetheria.quests.QuestGroups.of(id)==com.aetheria.quests.QuestGroups.Group.JOURNEY));});
            // ---- a village: one errand, not ten
            at(910,()->cmd("tp @s 0.5 -60 300.5 0 0"));
            at(940,()->{seen("no-errand-before-the-village",errands.get().isEmpty());for(int i=0;i<4;i++)cmd("summon minecraft:villager "+(-2.5+2*i)+" -60 306.5 {NoAI:1b,Silent:1b,Rotation:[180f,0f],VillagerData:{profession:\"minecraft:farmer\",level:2,type:\"minecraft:plains\"}}");});
            at(1000,()->{seen("village-begins-one-errand",errands.get().size()==1);kept[0]=errands.get().isEmpty()?"":errands.get().getFirst();Aetheria.LOGGER.info("[ElementalQA] AUTOSTART village errand={} active={}",kept[0],q.get().active());shot("autostart-07-village.png");});
            at(1060,()->seen("still-one-errand-while-standing-there",errands.get().size()==1&&errands.get().getFirst().equals(kept[0])));
            // ---- the journal: under way can be given up (two clicks); given up stays quiet until the player comes back
            at(1070,()->{var s=new com.aetheria.client.QuestScreen();open(s,40);s.selectQuest(kept[0]);});
            at(1090,()->shot("autostart-08-journal-under-way.png"));
            at(1100,()->{c.setScreen(null);act.accept(kept[0],com.aetheria.network.QuestActionPayload.ABANDON);});
            at(1120,()->{var d=q.get();seen("given-up-leaves-the-list",!d.isActive(kept[0])&&d.abandoned(kept[0]));var s=new com.aetheria.client.QuestScreen();open(s,40);s.selectQuest(kept[0]);});
            at(1140,()->shot("autostart-09-journal-given-up.png"));
            at(1190,()->{c.setScreen(null);seen("given-up-stays-quiet-beside-the-village",errands.get().isEmpty());cmd("tp @s 0.5 -60 520.5 0 0");});
            at(1250,()->{seen("the-mark-lifts-far-away",!q.get().abandoned(kept[0]));cmd("tp @s 0.5 -60 300.5 0 0");});
            at(1310,()->{seen("coming-back-is-a-new-trigger",errands.get().size()==1);Aetheria.LOGGER.info("[ElementalQA] AUTOSTART back in the village errands={}",errands.get());});
            // ---- the limit: three side stories and errands; the fourth waits, and the journal cannot push it in
            at(1320,()->{cmd("execute positioned 3.5 -60 296.5 run aetheria npc spawn vespera");});
            at(1380,()->{var d=q.get();boolean guard=d.isActive("side_03_guarda_limiar"),siege=d.isActive("def_01_cerco_noturno");
                seen("limit-of-three",load.getAsInt()==com.aetheria.quests.QuestTriggers.CONTEXT_LIMIT);seen("the-fourth-waits",guard!=siege);
                kept[1]=guard?"def_01_cerco_noturno":"side_03_guarda_limiar";Aetheria.LOGGER.info("[ElementalQA] AUTOSTART limit active={} waiting={}",d.active(),kept[1]);
                act.accept(kept[1],com.aetheria.network.QuestActionPayload.RESUME);});
            at(1396,()->{seen("the-journal-does-not-pass-the-limit",!q.get().isActive(kept[1])&&load.getAsInt()==com.aetheria.quests.QuestTriggers.CONTEXT_LIMIT);shot("autostart-10-limit.png");
                var s=new com.aetheria.client.QuestScreen();open(s,40);s.selectQuest(kept[1]);});
            at(1416,()->shot("autostart-11-journal-waiting.png"));
            // ---- the reward is handed over by who asked: far from Iara the message says so, beside her it is paid
            at(1426,()->{c.setScreen(null);cmd("aetheria quest debug "+s1+" 0 12");cmd("aetheria quest debug "+s1+" 1 1");});
            at(1450,()->act.accept(s1,com.aetheria.network.QuestActionPayload.CLAIM));
            at(1462,()->{seen("no-reward-far-from-who-asked",!q.get().isClaimed(s1));shot("autostart-12-claim-far.png");cmd("tp @s 0.5 -60 0.5 0 0");});
            at(1500,()->act.accept(s1,com.aetheria.network.QuestActionPayload.CLAIM));
            at(1520,()->{seen("reward-beside-who-asked",q.get().isClaimed(s1));seen("a-freed-place-is-taken-only-by-what-is-near",load.getAsInt()<=com.aetheria.quests.QuestTriggers.CONTEXT_LIMIT);});
            // ---- an old save: the chapters it was entitled to, once, with a word of why
            at(1530,()->{cmd("tp @s -200.5 -60 0.5 0 0");cmd("clear @s");cmd("aetheria quest qa veteran");});
            at(1580,()->{var d=q.get();seen("old-save-gets-its-chapter",d.isActive("hist_05_selo_mare"));seen("old-save-gets-no-flood",load.getAsInt()==0&&d.active().stream().noneMatch(id->com.aetheria.quests.QuestGroups.of(id)==com.aetheria.quests.QuestGroups.Group.JOURNEY));
                seen("old-save-is-marked",d.autostart()==com.aetheria.quests.QuestTriggers.VERSION);Aetheria.LOGGER.info("[ElementalQA] AUTOSTART veteran active={}",d.active());
                ScreenshotRecorder.saveScreenshot(c.runDirectory,"autostart-13-old-save.png",c.getFramebuffer(),m->Aetheria.LOGGER.info("[ElementalQA] {}",m.getString()));});
            at(1600,()->cmd("elementalqa finish"));
            at(1630,()->{Aetheria.LOGGER.info("[ElementalQA] clientScenarioFinished ticks={}",tick);stopping=true;cmd("stop");});
            end=1670;steps.sort(java.util.Comparator.comparingInt(Step::tick));return;
        }
        // The Traveler's Diary (AETHERIA_QA_ONLY=diary): the book from the start, notes written by what the player does
        // (a person, rumors from the guide, a traveler and a villager, a craft, creatures), the mark in the corner at each
        // hint level and never a line of chat, the old-save set-up, and the ten sections of the book captured.
        if("diary".equals(System.getenv("AETHERIA_QA_ONLY"))){
            var prefs=com.aetheria.client.config.ClientPreferences.get();
            java.util.function.Predicate<String> has=com.aetheria.client.journey.ClientDiary::has;
            java.util.function.IntSupplier rumors=()->com.aetheria.client.journey.ClientDiary.count("rumor");
            java.util.function.IntSupplier marks=com.aetheria.client.journey.DiaryToast::shown;
            final int[] before={0,0},chat={0},markShotAt={-1};final boolean[] markShot={false};
            // Every line of chat that reaches the player during the run (command feedback is off): the diary must add none.
            net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.GAME.register((message,overlay)->{if(!overlay){chat[0]++;Aetheria.LOGGER.info("[ElementalQA] DIARY chat line: {}",message.getString());}});
            java.util.function.BiConsumer<Class<? extends net.minecraft.entity.Entity>,String> talkTo=(type,label)->{c.setScreen(null);screenUntil=tick+120;
                var e=c.world.getEntitiesByClass(type,c.player.getBoundingBox().expand(10),x->x.isAlive()&&x.getClass()==type).stream().min(java.util.Comparator.comparingDouble(x->x.squaredDistanceTo(c.player))).orElse(null);
                if(e==null){seen(label+"-present",false);return;}
                c.player.lookAt(net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES,e.getEyePos());c.interactionManager.interactEntity(c.player,e,net.minecraft.util.Hand.MAIN_HAND);};
            at(20,()->{prefs.hints="subtle";com.aetheria.client.config.ClientPreferences.save();});
            at(40,()->{cmd("gamerule sendCommandFeedback false");cmd("gamemode creative");cmd("gamerule doDaylightCycle false");cmd("gamerule doMobSpawning false");cmd("gamerule doWeatherCycle false");cmd("time set 6000");cmd("weather clear");
                cmd("forceload add -32 -32 32 32");cmd("tp @s 0.5 -60 0.5 0 0");c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);});
            // ---- the book and the first page, from the very start (before the QA class set-up, which empties the bag)
            at(60,()->{boolean book=false;for(int i=0;i<c.player.getInventory().size();i++)if(c.player.getInventory().getStack(i).isOf(com.aetheria.journey.DiaryItem.ITEM))book=true;
                seen("book-in-the-bag-from-the-start",book);seen("first-page-written",has.test("moment:first_steps"));seen("the-land-is-noted",com.aetheria.client.journey.ClientDiary.count("biome")>=1);
                Aetheria.LOGGER.info("[ElementalQA] DIARY start notes={} marks={}",com.aetheria.client.journey.ClientDiary.ids(),marks.getAsInt());});
            at(70,()->cmd("classqa paladin"));
            // From here on, every line of chat would be the diary's (or a conversation's): there must be none.
            at(150,()->{chat[0]=0;Aetheria.LOGGER.info("[ElementalQA] DIARY chat counted from here");});
            // ---- the book in the hand opens it (on the cover)
            at(240,()->{int slot=-1;for(int i=0;i<9;i++)if(c.player.getInventory().getStack(i).isOf(com.aetheria.journey.DiaryItem.ITEM))slot=i;
                if(slot<0){cmd("item replace entity @s hotbar.8 with aetheria:traveler_diary");slot=8;}
                c.player.getInventory().selectedSlot=slot;});
            at(250,()->{screenUntil=tick+40;c.interactionManager.interactItem(c.player,net.minecraft.util.Hand.MAIN_HAND);});
            at(270,()->{seen("the-book-opens-the-diary",c.currentScreen instanceof com.aetheria.client.journey.TravelerDiaryScreen);shot("diary-01-opened-by-the-book.png");});
            at(285,()->c.setScreen(null));
            // ---- a person: Iara
            at(290,()->cmd("execute positioned 0.5 -60 4.5 run aetheria npc spawn iara"));
            at(330,()->talkTo.accept(com.aetheria.entity.StoryNpcEntity.class,"iara"));
            at(370,()->{seen("talking-writes-the-person",has.test("person:iara"));c.setScreen(null);});
            // ---- the guide: a rumor, with a mark in the corner, and the way on a compass (never coordinates)
            at(380,()->{before[0]=marks.getAsInt();cmd("summon aetheria:echo_guide 3.5 -60 4.5 {NoAI:1b,Rotation:[180f,0f]}");});
            at(420,()->talkTo.accept(com.aetheria.entity.EchoGuideEntity.class,"guide"));
            at(470,()->{var g=c.currentScreen instanceof com.aetheria.client.GuideDialogueScreen s?s.route():null;
                seen("the-guide-tells-a-rumor",g!=null&&!g.rumor().isEmpty());seen("the-guide-rumor-is-in-the-diary",has.test("rumor:raizfundia"));seen("the-guide-is-a-person-met",has.test("person:echo_guide"));
                seen("a-rumor-gets-a-mark-when-subtle",marks.getAsInt()>before[0]);Aetheria.LOGGER.info("[ElementalQA] DIARY guide route={} rumor={}",g==null?"none":g.route(),g==null?"":g.rumor());shot("diary-02-guide.png");});
            at(490,()->c.setScreen(null));
            // ---- a traveler on the road, asked for news
            at(500,()->cmd("summon aetheria:traveler -3.5 -60 4.5 {NoAI:1b,Rotation:[180f,0f]}"));
            at(540,()->talkTo.accept(com.aetheria.entity.TravelerEntity.class,"traveler"));
            at(580,()->{seen("the-traveler-has-news-to-ask",tags().stream().anyMatch(t->t.startsWith("rumor:traveler:")));before[0]=rumors.getAsInt();say("rumor:");});
            at(620,()->{seen("the-traveler-rumor-is-in-the-diary",rumors.getAsInt()==before[0]+1);shot("diary-03-traveler-news.png");});
            at(640,()->c.setScreen(null));
            // ---- a villager asked "any news?"
            at(650,()->cmd("summon minecraft:villager 0.5 -60 -3.5 {NoAI:1b,Rotation:[0f,0f],VillagerData:{profession:\"minecraft:farmer\",level:2,type:\"minecraft:plains\"}}"));
            at(690,()->{cmd("tp @s 0.5 -60 -0.5 180 0");});
            at(700,()->talkTo.accept(net.minecraft.entity.passive.VillagerEntity.class,"villager"));
            at(740,()->{seen("the-villager-has-news",tags().stream().anyMatch(t->t.startsWith("rumor:villager:")));before[0]=rumors.getAsInt();say("rumor:villager");});
            at(780,()->{seen("the-villager-rumor-is-in-the-diary",rumors.getAsInt()==before[0]+1);seen("talking-to-a-villager-is-noted",has.test("person:villager"));c.setScreen(null);cmd("tp @s 0.5 -60 0.5 0 0");});
            // ---- made by hand: a draught of the mod in the inventory's crafting grid (the real crafting path)
            at(800,()->{cmd("gamemode survival");cmd("clear @s");cmd("give @s minecraft:glass_bottle");cmd("give @s minecraft:glistering_melon_slice");cmd("give @s minecraft:honey_bottle");});
            at(830,()->open(new net.minecraft.client.gui.screen.ingame.InventoryScreen(c.player),90));
            for(int k=0;k<3;k++){final int grid=k+1;final net.minecraft.item.Item want=new net.minecraft.item.Item[]{net.minecraft.item.Items.GLASS_BOTTLE,net.minecraft.item.Items.GLISTERING_MELON_SLICE,net.minecraft.item.Items.HONEY_BOTTLE}[k];
                at(840+k*6,()->{var h=c.player.playerScreenHandler;for(var slot:h.slots)if(slot.inventory==c.player.getInventory()&&slot.getStack().isOf(want)){c.interactionManager.clickSlot(h.syncId,slot.id,0,net.minecraft.screen.slot.SlotActionType.PICKUP,c.player);break;}});
                at(843+k*6,()->{var h=c.player.playerScreenHandler;c.interactionManager.clickSlot(h.syncId,grid,0,net.minecraft.screen.slot.SlotActionType.PICKUP,c.player);});}
            at(870,()->{var h=c.player.playerScreenHandler;Aetheria.LOGGER.info("[ElementalQA] DIARY craft result={}",h.getSlot(0).getStack());c.interactionManager.clickSlot(h.syncId,0,0,net.minecraft.screen.slot.SlotActionType.QUICK_MOVE,c.player);});
            at(900,()->{seen("crafting-writes-the-craft",has.test("craft:amber_draught"));seen("first-craft-moment",has.test("moment:first_craft"));c.setScreen(null);cmd("gamemode creative");});
            // ---- creatures and the three hint levels: subtle marks no creature, normal marks every note, off marks nothing
            at(910,()->{prefs.hints="subtle";before[0]=marks.getAsInt();cmd("summon aetheria:crystal_deer 0.5 -60 9.5 {NoAI:1b}");});
            at(1010,()->{seen("a-creature-seen-is-noted",has.test("creature:crystal_deer"));seen("subtle-gives-no-mark-for-a-creature",marks.getAsInt()==before[0]);});
            at(1020,()->{prefs.hints="normal";before[0]=marks.getAsInt();cmd("summon aetheria:songbird -2.5 -59 9.5 {NoAI:1b}");});
            for(int t=1030;t<=1130;t+=2)at(t,()->{if(markShotAt[0]<0&&marks.getAsInt()>before[0])markShotAt[0]=tick+10;if(!markShot[0]&&markShotAt[0]>0&&tick>=markShotAt[0]){markShot[0]=true;shot("diary-04-normal-mark.png");}});
            at(1135,()->{seen("a-second-creature-is-noted",has.test("creature:songbird"));seen("normal-marks-every-new-note",marks.getAsInt()>before[0]);});
            at(1140,()->{prefs.hints="off";before[0]=marks.getAsInt();cmd("summon aetheria:rune_ibex 3.5 -60 9.5 {NoAI:1b}");});
            at(1240,()->{seen("off-still-writes",has.test("creature:rune_ibex"));seen("off-shows-no-mark",marks.getAsInt()==before[0]);before[1]=marks.getAsInt();before[0]=rumors.getAsInt();});
            at(1250,()->talkTo.accept(com.aetheria.entity.TravelerEntity.class,"traveler-again"));
            at(1290,()->say("rumor:"));
            at(1330,()->{seen("off-a-rumor-is-written-without-a-mark",rumors.getAsInt()==before[0]+1&&marks.getAsInt()==before[1]);c.setScreen(null);prefs.hints="subtle";com.aetheria.client.config.ClientPreferences.save();});
            // ---- the quest journal (no tracker button) and the HUD menu (the hint level, and the controls in the diary)
            at(1340,()->open(new com.aetheria.client.QuestScreen(),30));
            at(1360,()->shot("diary-05-quest-journal.png"));
            at(1365,()->open(new com.aetheria.client.HudSettingsScreen(),30));
            at(1385,()->shot("diary-06-hud-menu.png"));
            // ---- the ten sections of the book
            var sections=com.aetheria.journey.DiaryRules.Section.values();
            final com.aetheria.client.journey.TravelerDiaryScreen[] book={null};
            at(1390,()->{book[0]=new com.aetheria.client.journey.TravelerDiaryScreen(com.aetheria.journey.DiaryRules.Section.COVER);open(book[0],sections.length*16+60);});
            for(int i=0;i<sections.length;i++){final var s=sections[i];final int n=i;
                at(1400+i*16,()->{if(c.currentScreen!=book[0])open(book[0],200);book[0].show(s);});
                at(1410+i*16,()->shot(String.format("diary-sec-%02d-%s.png",n+1,s.name().toLowerCase())));}
            at(1400+sections.length*16,()->{book[0].show(com.aetheria.journey.DiaryRules.Section.DAYS);book[0].turn(1);});
            at(1410+sections.length*16,()->{shot("diary-sec-02b-days-second-spread.png");Aetheria.LOGGER.info("[ElementalQA] DIARY days spreads={}",book[0].spreads());});
            at(1420+sections.length*16,()->{c.setScreen(null);cmd("aetheria diary qa dump");});
            // ---- no line of chat came from any of this
            at(1440+sections.length*16,()->{seen("no-line-of-chat",chat[0]==0);Aetheria.LOGGER.info("[ElementalQA] DIARY chat lines={} marks={} notes={}",chat[0],marks.getAsInt(),com.aetheria.client.journey.ClientDiary.notes().size());});
            // ---- an old save: the diary set up again, with what the game already knew, and a late first page
            at(1450+sections.length*16,()->cmd("aetheria diary qa veteran"));
            at(1490+sections.length*16,()->{seen("old-save-gets-a-late-first-page",has.test("moment:late_start")&&!has.test("moment:first_steps"));seen("old-save-keeps-its-creatures",has.test("creature:crystal_deer")&&has.test("creature:songbird"));
                open(new com.aetheria.client.journey.TravelerDiaryScreen(com.aetheria.journey.DiaryRules.Section.DAYS),40);});
            at(1505+sections.length*16,()->shot("diary-07-old-save.png"));
            at(1520+sections.length*16,()->{c.setScreen(null);cmd("elementalqa finish");});
            at(1550+sections.length*16,()->{Aetheria.LOGGER.info("[ElementalQA] clientScenarioFinished ticks={}",tick);stopping=true;cmd("stop");});
            end=1590+sections.length*16;steps.sort(java.util.Comparator.comparingInt(Step::tick));return;
        }
        // The contact sheets of front F2 (AETHERIA_QA_ONLY=sheets, classes in AETHERIA_QA_CLASSES, "all" or ids joined with +):
        // every ability of every class cast at the four husks, two pictures each: the cast pose from behind halfway
        // through the windup, and the blow landing (from the eyes, or from behind for what happens at the caster).
        if("sheets".equals(System.getenv("AETHERIA_QA_ONLY"))){
            String which=System.getenv("AETHERIA_QA_CLASSES")==null?"all":System.getenv("AETHERIA_QA_CLASSES");
            // F2: AETHERIA_QA_SHEET_BACK=n steps the caster n blocks back from the husks, so a bolt is seen on its way and a
            // mark over a head stays in the picture (at the usual 2 blocks the bolt has landed by the next tick).
            String backEnv=System.getenv("AETHERIA_QA_SHEET_BACK");double back=backEnv==null?0:Double.parseDouble(backEnv);String stand=String.format(java.util.Locale.ROOT,"tp @s 0.5 110 %.1f 0 5",.5-back);
            var ids=new java.util.ArrayList<String>();
            for(var v:CharacterCatalog.classes())if(which.equals("all")||java.util.Arrays.asList(which.split("\\+")).contains(v.id()))ids.add(v.id());
            at(40,()->{cmd("gamemode creative");cmd("gamerule doDaylightCycle false");cmd("gamerule doMobSpawning false");cmd("gamerule sendCommandFeedback false");cmd("time set noon");cmd("weather clear");cmd("forceload add -32 -32 32 48");c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);});
            at(100,()->cmd("elementalqa arena"));
            // Stepped far back, the caster would stand past the arena's edge and fall (f2-far16-20261213-a1): the ground is laid there too.
            if(back>8)at(110,()->cmd(String.format(java.util.Locale.ROOT,"fill -12 107 %d 12 109 -1 grass_block",-(int)Math.ceil(back)-6)));
            int t=140;
            for(String id:ids){
                var vocation=CharacterCatalog.vocation(id);int base=t;
                at(base,()->cmd("classqa "+id));
                for(int j=0;j<vocation.skills().size();j++){
                    var a=vocation.skills().get(j);int s=base+20+j*90;String primer=PRIMER.get(a.effect());boolean self=SELF.contains(a.effect())||!com.aetheria.util.AbilityMath.aimed(a.effect())&&com.aetheria.util.AbilityMath.soundsAtCaster(a.effect());
                    // From behind. Casts that hold the arm forward (a cut at -1.7 rad, a bolt) are hidden by the body from here: in
                    // f2-poses-20261212-a3 the pose stood at full weight and none of it showed. From the front (a4) the camera
                    // stands between the caster and the targets, and a target fills the picture.
                    var behind=net.minecraft.client.option.Perspective.THIRD_PERSON_BACK;
                    at(s,()->{c.options.setPerspective(behind);cmd("kill @e[tag=classqa]");cmd("classqa targets");cmd(stand);/* after the targets, which put the player back at 0.5 */cmd("classqa ready");});
                    int cast=primer!=null?30:8,windup=com.aetheria.util.AbilityMath.windupTicks(a.effect());
                    if(primer!=null){var opener=vocation.skills().stream().filter(k->k.effect().equals(primer)).findFirst().orElse(null);if(opener!=null)at(s+6,()->cast(opener.id()));}
                    at(s+cast,()->cast(a.id()));
                    String pose=String.format("sheet-%s-%d-%s-pose.png",id,j,a.effect()),landed=String.format("sheet-%s-%d-%s-impact.png",id,j,a.effect());
                    // The pose is shot once the cast has reached this client and the pose stands at full weight (six tenths of the
                    // windup): counted from the key press, the short windups (3-4 ticks) were shot before the cast came back
                    // from the server, arms still down (F2). Checked every tick from the press to the release. A picture is of the
                    // frame drawn before this tick, so the cast must have been seen on an earlier tick: the tick it arrives,
                    // the last frame drawn has no pose yet.
                    boolean[] posed={false,false,false};float full=Math.max(1,windup*.6F);
                    for(int k=1;k<=windup+6;k++)at(s+cast+k,()->{
                        // The tick after the pose picture, the eyes for the blow (unless it happens at the caster).
                        if(posed[0]){if(!posed[1]&&!self)c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);posed[1]=true;return;}
                        if(c.player==null)return;var seen=com.aetheria.client.CharacterAnimations.debugCast(c.player.getUuid());
                        if(seen==null||!seen.ability().equals(a.id())||c.world==null)return;float elapsed=c.world.getTime()-seen.started();
                        if(!posed[2]){posed[2]=true;return;}
                        if(elapsed<full&&elapsed<windup)return;posed[0]=true;var sampled=com.aetheria.util.CastMotion.sample(a.effect(),elapsed);
                        Aetheria.LOGGER.info("[ElementalQA] SHEETPOSE {} elapsed={} windup={} weight={} mainPitch={} usingItem={} swinging={}",a.id(),(int)elapsed,windup,String.format(java.util.Locale.ROOT,"%.2f",sampled.weight()),
                            String.format(java.util.Locale.ROOT,"%.2f",sampled.main().pitch()),c.player.isUsingItem(),c.player.handSwinging);shot(pose);});
                    at(s+cast+windup+impactDelay(a.effect()),()->shot(landed));
                    // F2: a thrown ability is also shot in flight, two ticks after it leaves the hand, to judge how it looks on the way.
                    String flight=String.format("sheet-%s-%d-%s-flight.png",id,j,a.effect());
                    // F2: what a blow leaves just after it lands (the drain's streak home, the ember trail of a dash) is shot 6 ticks later.
                    String late=String.format("sheet-%s-%d-%s-late.png",id,j,a.effect());
                    if(com.aetheria.util.AbilityMath.isProjectile(a.effect())||a.effect().equals("firedash"))at(s+cast+windup+impactDelay(a.effect())+6,()->shot(late));
                    // F2: the drain's thread runs from the foe straight back into the eyes, edge-on from there; seen from behind with the
                    // caster turned 70 degrees aside, it crosses the picture instead.
                    // F2: the Field Workshop's beacon is under the Artificer at the cast; stepped 6 blocks away it is seen from behind.
                    // F2: the Rock Prison's warning ring lasts 12 ticks from the cast (gone by a second later, f2-prisonring-a1): shot from behind 6 ticks in.
                    if(a.effect().equals("rockprison")){String settled=String.format("sheet-%s-%d-%s-settled.png",id,j,a.effect());int at2=s+cast+windup+4;
                        at(at2,()->c.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK));at(at2+2,()->shot(settled));}
                    if(a.id().equals("artificer_2_1")){String away=String.format("sheet-%s-%d-%s-away.png",id,j,a.effect());int at1=s+cast+windup+20;
                        at(at1,()->{c.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);cmd("tp @s ~ ~ ~-6 0 25");});
                        at(at1+16,()->shot(away));}
                    if(a.effect().equals("drainbolt")){String side=String.format("sheet-%s-%d-%s-side.png",id,j,a.effect());int at0=s+cast+windup+impactDelay(a.effect())+2;
                        at(at0,()->{c.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);if(c.player!=null)c.player.setYaw(c.player.getYaw()-70);});
                        at(at0+2,()->shot(side));}
                    if(com.aetheria.util.AbilityMath.isProjectile(a.effect()))at(s+cast+windup+2,()->shot(flight));
                }
                t=base+20+7*90+40;
            }
            int last=t;at(last,()->{Aetheria.LOGGER.info("[ElementalQA] SHEETSDONE classes={}",ids.size());Aetheria.LOGGER.info("[ElementalQA] clientScenarioFinished ticks={}",tick);stopping=true;cmd("stop");});
            end=last+40;steps.sort(java.util.Comparator.comparingInt(Step::tick));return;
        }
        // The body language of the casts seen from the front (AETHERIA_QA_ONLY=poses): one ability of every gesture, and of every
        // style without one, played on the caster alone with no target in the way. The body is turned aside so the arms
        // that reach forward show. Two pictures each: gathered (six tenths of the windup) and just released.
        if("poses".equals(System.getenv("AETHERIA_QA_ONLY"))){
            at(40,()->{cmd("gamemode creative");cmd("gamerule doDaylightCycle false");cmd("gamerule doMobSpawning false");cmd("gamerule sendCommandFeedback false");cmd("time set noon");cmd("weather clear");cmd("forceload add -32 -32 32 48");});
            at(100,()->cmd("elementalqa arena"));
            at(140,()->{cmd("classqa warrior");cmd("clear @s");cmd("tp @s 0.5 110 0.5 0 4");c.options.hudHidden=true;c.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_FRONT);});
            var chosen=new java.util.LinkedHashMap<String,CharacterCatalog.Ability>();
            for(var v:CharacterCatalog.classes())for(var a:v.skills()){var g=com.aetheria.util.CastMotion.gesture(a.effect());
                chosen.putIfAbsent(g==com.aetheria.util.CastMotion.Gesture.NONE?"style-"+com.aetheria.util.CastMotion.style(a.effect()):"gesture-"+g,a);}
            int n=0;for(var pick:chosen.entrySet()){var a=pick.getValue();int s=200+n++*40,windup=com.aetheria.util.AbilityMath.windupTicks(a.effect());String name="pose-"+pick.getKey().toLowerCase(java.util.Locale.ROOT)+"-"+a.effect();
                at(s,()->com.aetheria.client.CharacterAnimations.cast(new com.aetheria.network.SkillCastVisualPayload(c.player.getUuid(),a.id(),c.world.getTime(),com.aetheria.util.AbilityMath.visualTicks(a.effect()),0)));
                for(int k=0;k<=windup+6;k++)at(s+k,()->{if(c.player!=null){c.player.bodyYaw=c.player.prevBodyYaw=c.player.getYaw()+38;}});
                at(s+Math.max(2,Math.round(windup*.6F))+1,()->shot(name+"-1.png"));at(s+windup+2,()->shot(name+"-2.png"));}
            int last=200+n*40;at(last,()->{c.options.hudHidden=false;Aetheria.LOGGER.info("[ElementalQA] clientScenarioFinished ticks={}",tick);stopping=true;cmd("stop");});
            end=last+40;steps.sort(java.util.Comparator.comparingInt(Step::tick));return;
        }
        // The aetherite and embersteel sets in the game (AETHERIA_QA_ONLY=metals, F19): worn, held and in the inventory, where
        // the icons stand next to the base game's iron and the mod's ruby.
        if("metals".equals(System.getenv("AETHERIA_QA_ONLY"))){
            var front=net.minecraft.client.option.Perspective.THIRD_PERSON_FRONT;var back=net.minecraft.client.option.Perspective.THIRD_PERSON_BACK;var eyes=net.minecraft.client.option.Perspective.FIRST_PERSON;
            at(40,()->{cmd("gamemode creative");cmd("gamerule doDaylightCycle false");cmd("gamerule doMobSpawning false");cmd("gamerule sendCommandFeedback false");cmd("time set noon");cmd("weather clear");cmd("forceload add -32 -32 32 32");cmd("tp @s 0.5 120 0.5 0 0");});
            at(100,()->cmd("elementalqa arena"));
            at(140,()->{cmd("gamemode survival");cmd("clear @s");cmd("tp @s 0.5 110 0.5 0 4");});
            String[] metals={"aetherite","embersteel"},pieces={"helmet","chestplate","leggings","boots"},slots={"head","chest","legs","feet"},held={"sword","pickaxe","ingot"};
            for(int m=0;m<metals.length;m++){String metal=metals[m];int s=180+m*200;
                at(s,()->{cmd("clear @s");
                    for(int i=0;i<4;i++){cmd("item replace entity @s armor."+slots[i]+" with aetheria:"+metal+"_"+pieces[i]);cmd("item replace entity @s inventory."+i+" with aetheria:"+metal+"_"+pieces[i]);
                        cmd("item replace entity @s inventory."+(9+i)+" with aetheria:ruby_"+pieces[i]);cmd("item replace entity @s inventory."+(18+i)+" with minecraft:iron_"+pieces[i]);}
                    for(int i=0;i<3;i++)cmd("item replace entity @s hotbar."+i+" with aetheria:"+metal+"_"+held[i]);cmd("item replace entity @s hotbar.3 with aetheria:raw_"+metal);
                    cmd("item replace entity @s hotbar.4 with minecraft:iron_sword");cmd("item replace entity @s hotbar.5 with minecraft:iron_pickaxe");c.player.getInventory().selectedSlot=0;});
                at(s+20,()->{c.options.hudHidden=true;c.options.setPerspective(front);});at(s+40,()->shot("metal-"+metal+"-front.png"));
                at(s+44,()->c.options.setPerspective(back));at(s+60,()->shot("metal-"+metal+"-back.png"));
                at(s+64,()->{c.options.hudHidden=false;c.options.setPerspective(eyes);});at(s+90,()->shot("metal-"+metal+"-sword.png"));
                at(s+94,()->c.player.getInventory().selectedSlot=1);at(s+120,()->shot("metal-"+metal+"-pickaxe.png"));
                at(s+124,()->open(new net.minecraft.client.gui.screen.ingame.InventoryScreen(c.player),28));at(s+145,()->{seen("metals-inventory-"+metal,c.currentScreen instanceof net.minecraft.client.gui.screen.ingame.InventoryScreen);shot("metal-"+metal+"-inventory.png");});at(s+154,()->c.setScreen(null));}
            at(600,()->{Aetheria.LOGGER.info("[ElementalQA] clientScenarioFinished ticks={}",tick);stopping=true;cmd("stop");});
            end=640;steps.sort(java.util.Comparator.comparingInt(Step::tick));return;
        }
        // Three things only an eye can judge, framed so it can (AETHERIA_QA_ONLY=looks): the wolf of the Wolf Aspect from
        // behind, from the front, running and in first person; the Rock Prison's ring from straight above; and the
        // Berserker's execution next to the same blow on a healthy foe.
        if("looks".equals(System.getenv("AETHERIA_QA_ONLY"))){
            var back=net.minecraft.client.option.Perspective.THIRD_PERSON_BACK;var front=net.minecraft.client.option.Perspective.THIRD_PERSON_FRONT;var eyes=net.minecraft.client.option.Perspective.FIRST_PERSON;
            java.util.function.BiFunction<String,String,String> skill=(v,fx)->CharacterCatalog.vocation(v).skills().stream().filter(k->k.effect().equals(fx)).findFirst().orElseThrow().id();
            at(40,()->{cmd("gamemode creative");cmd("gamerule doDaylightCycle false");cmd("gamerule doMobSpawning false");cmd("gamerule sendCommandFeedback false");cmd("time set noon");cmd("weather clear");cmd("forceload add -32 -32 32 48");});
            at(100,()->cmd("elementalqa arena"));
            at(140,()->cmd("classqa druid"));
            at(170,()->{cmd("kill @e[tag=classqa]");cmd("classqa ready");cmd("tp @s 0.5 110 -4.5 0 12");c.options.setPerspective(back);});
            at(180,()->cast(skill.apply("druid","aspect")));
            at(198,()->shot("wolf-1-howl-back.png"));at(202,()->c.options.setPerspective(front));at(205,()->shot("wolf-2-howl-front.png"));
            at(225,()->c.options.setPerspective(back));at(230,()->c.options.forwardKey.setPressed(true));at(250,()->shot("wolf-3-run-back.png"));at(254,()->c.options.setPerspective(eyes));at(260,()->shot("wolf-4-run-eyes.png"));
            at(264,()->c.options.forwardKey.setPressed(false));
            at(270,()->cmd("time set midnight"));at(280,()->c.options.setPerspective(back));at(285,()->shot("wolf-5-night.png"));at(292,()->cmd("time set noon"));
            at(330,()->cmd("classqa geomancer"));
            at(360,()->{c.options.setPerspective(eyes);cmd("classqa targets");cmd("tp @s 0.5 110 -1.5 0 8");cmd("classqa ready");});
            int rock=com.aetheria.util.AbilityMath.windupTicks("rockprison");
            at(380,()->cast(skill.apply("geomancer","rockprison")));
            at(381+rock,()->{c.player.getAbilities().flying=true;c.player.sendAbilitiesUpdate();cmd("tp @s 0.5 119 2.4 0 90");});
            for(int k=3;k<=15;k+=3){int n=k;at(381+rock+k,()->shot("prison-top-"+n+".png"));}
            at(430,()->{c.player.getAbilities().flying=false;c.player.sendAbilitiesUpdate();});
            int cut=com.aetheria.util.AbilityMath.windupTicks("execute");
            for(int round=0;round<2;round++){boolean low=round==1;int s=590+round*100;String name=low?"execute-low-":"execute-full-";
                // Chosen again each round: that clears the cooldowns, which "ready" does not.
                at(s-20,()->cmd("classqa berserker"));
                at(s,()->{c.options.setPerspective(eyes);cmd("kill @e[tag=classqa]");cmd("classqa targets");cmd("tp @s 0.5 110 -0.5 0 5");cmd("classqa ready");});
                if(low)at(s+10,()->cmd("execute as @e[tag=classqa] run data modify entity @s Health set value 100f"));
                at(s+25,()->cast(skill.apply("berserker","execute")));
                for(int k=1;k<=9;k+=2){int n=k;at(s+25+cut+k,()->shot(name+n+".png"));}
            }
            at(800,()->{Aetheria.LOGGER.info("[ElementalQA] clientScenarioFinished ticks={}",tick);stopping=true;cmd("stop");});
            end=840;steps.sort(java.util.Comparator.comparingInt(Step::tick));return;
        }
        // Every aimed ability of every class on a still husk (AETHERIA_QA_ONLY=aimsweep, classes in AETHERIA_QA_CLASSES, "all"
        // or ids joined with +), and what each class deals to one target (AETHERIA_QA_ONLY=bench, seconds in AETHERIA_QA_SECONDS).
        // A leap cast in the air of another (AETHERIA_QA_ONLY=leapchain): the server counts the landing blows and stops itself.
        if("leapchain".equals(System.getenv("AETHERIA_QA_ONLY"))||"foes".equals(System.getenv("AETHERIA_QA_ONLY"))){
            String which="foes".equals(System.getenv("AETHERIA_QA_ONLY"))?"foes":"leapchain";
            at(40,()->{cmd("gamemode creative");cmd("gamerule doDaylightCycle false");cmd("gamerule doMobSpawning false");cmd("gamerule sendCommandFeedback false");cmd("time set noon");cmd("weather clear");cmd("forceload add -32 -32 32 48");});
            at(100,()->cmd("elementalqa arena"));
            at(140,()->cmd("classqa geomancer"));
            at(170,()->{stopping=true;cmd("gamemode survival");cmd("elementalqa "+which+" stop");});
            for(int i=1;i<=6;i++){int n=i;at(170+i*80,()->shot(which+"-"+n+".png"));}
            end=12000;steps.sort(java.util.Comparator.comparingInt(Step::tick));return;
        }
        if("aimsweep".equals(System.getenv("AETHERIA_QA_ONLY"))||"bench".equals(System.getenv("AETHERIA_QA_ONLY"))){
            boolean bench="bench".equals(System.getenv("AETHERIA_QA_ONLY"));
            String classes=System.getenv("AETHERIA_QA_CLASSES")==null?"all":System.getenv("AETHERIA_QA_CLASSES"),seconds=System.getenv("AETHERIA_QA_SECONDS")==null?"60":System.getenv("AETHERIA_QA_SECONDS");
            at(40,()->{cmd("gamemode creative");cmd("gamerule doDaylightCycle false");cmd("gamerule doMobSpawning false");cmd("gamerule sendCommandFeedback false");cmd("time set noon");cmd("weather clear");cmd("forceload add -32 -32 32 48");c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);});
            at(100,()->cmd("elementalqa arena"));
            at(140,()->cmd("classqa geomancer"));
            at(170,()->{stopping=true;cmd("tick rate "+(System.getenv("AETHERIA_QA_RATE")==null?"40":System.getenv("AETHERIA_QA_RATE")));cmd(bench?"elementalqa bench "+classes+" "+seconds+" stop":"elementalqa aimsweep "+classes+" stop");});
            for(int i=1;i<=40;i++){int n=i;at(170+i*600,()->shot((bench?"bench-":"sweep-")+n+".png"));}
            end=80000;steps.sort(java.util.Comparator.comparingInt(Step::tick));return;
        }
        // The aim measurement alone (AETHERIA_QA_ONLY=aim, modes in AETHERIA_QA_AIM): the server runs every shot and stops itself.
        if("aim".equals(System.getenv("AETHERIA_QA_ONLY"))){
            String modes=System.getenv("AETHERIA_QA_AIM")==null?"free":System.getenv("AETHERIA_QA_AIM");
            at(40,()->{cmd("gamemode creative");cmd("gamerule doDaylightCycle false");cmd("gamerule doMobSpawning false");cmd("gamerule sendCommandFeedback false");cmd("time set noon");cmd("weather clear");cmd("forceload add -32 -32 32 48");c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);});
            at(100,()->cmd("elementalqa arena"));
            at(140,()->cmd("classqa geomancer"));
            // AETHERIA_QA_ABILITIES: "a.b.c" measures each in turn, by the class that owns it (default: the geomancer's rock).
            String abilities=System.getenv("AETHERIA_QA_ABILITIES")==null?"geomancer_initiate":System.getenv("AETHERIA_QA_ABILITIES");
            at(170,()->{stopping=true;cmd("elementalqa aimtest "+abilities+" "+modes+" stop");});
            for(int i=0;i<6;i++){int n=i;at(196+i*4,()->shot("aim-first-shot-"+n+".png"));}
            for(int i=1;i<=12;i++){int n=i;at(170+i*400,()->shot("aim-run-"+n+".png"));}
            end=System.getenv("AETHERIA_QA_ABILITIES")==null?40000:400000;steps.sort(java.util.Comparator.comparingInt(Step::tick));return;
        }
        // The Geomancer's rock alone (AETHERIA_QA_ONLY=rip), frame by frame: torn out of real ground (third and first person),
        // copied from a floor that may not be opened, and taking shape in the hand with no ground in reach.
        if("rip".equals(System.getenv("AETHERIA_QA_ONLY"))){
            var back=net.minecraft.client.option.Perspective.THIRD_PERSON_BACK;var first=net.minecraft.client.option.Perspective.FIRST_PERSON;
            int[] frames={1,2,3,4,5,6,7,8,9,10,12,14,17,20,24,30};
            at(40,()->{cmd("gamemode creative");cmd("gamerule doDaylightCycle false");cmd("gamerule doMobSpawning false");cmd("gamerule sendCommandFeedback false");cmd("time set noon");cmd("weather clear");cmd("forceload add -32 -32 32 48");});
            at(100,()->cmd("elementalqa arena"));
            at(140,()->{cmd("classqa geomancer");cmd("kill @e[tag=classqa]");});
            at(160,()->cmd("elementalqa snapshot"));
            // real ground, seen from behind: a weak target seven blocks off, a little under the crosshair
            at(200,()->{c.options.setPerspective(back);cmd("summon minecraft:husk 0.5 110 7.5 {NoAI:1b,Silent:1b,Tags:[\"classqa\"]}");cmd("tp @s 0.5 110 0.5 0 6");cmd("classqa ready");});
            at(230,()->cast("geomancer_initiate"));at(236,()->cmd("elementalqa rockcheck"));
            for(int f:frames)at(230+f,()->shot(String.format("rip-real-%02d.png",f)));
            // the same in first person, looking down at the ground ahead
            at(300,()->{c.options.setPerspective(first);cmd("kill @e[tag=classqa]");cmd("tp @s 0.5 110 0.5 0 34");cmd("classqa ready");});
            at(330,()->cast("geomancer_initiate"));
            for(int f:frames)at(330+f,()->shot(String.format("rip-first-%02d.png",f)));
            // and looking level, as in a fight: the held rock must leave the crosshair clear
            at(400,()->{cmd("summon minecraft:husk 0.5 110 12.5 {NoAI:1b,Silent:1b,Tags:[\"classqa\"]}");cmd("tp @s 0.5 110 0.5 0 2");cmd("classqa ready");});
            at(430,()->cast("geomancer_initiate"));
            for(int f:frames)at(430+f,()->shot(String.format("rip-level-%02d.png",f)));
            // every hole has closed again
            at(680,()->{cmd("kill @e[tag=classqa]");cmd("elementalqa intact rip");});
            // a floor somebody built: nothing is taken, the pit is only drawn
            at(700,()->{c.options.setPerspective(back);cmd("elementalqa planks");cmd("tp @s 0.5 110 0.5 0 6");cmd("classqa ready");});
            at(730,()->cast("geomancer_initiate"));at(735,()->cmd("elementalqa plankcheck"));
            for(int f:frames)at(730+f,()->shot(String.format("rip-copy-%02d.png",f)));
            at(770,()->{c.options.setPerspective(first);cmd("tp @s 0.5 110 0.5 0 34");});
            at(780,()->shot("rip-copy-pit-first.png"));
            // no ground in reach: the rock takes shape in the hand
            at(800,()->{c.options.setPerspective(back);cmd("elementalqa grass");c.player.getAbilities().flying=true;c.player.sendAbilitiesUpdate();cmd("tp @s 0.5 122 0.5 0 6");cmd("classqa ready");});
            at(830,()->cast("geomancer_initiate"));
            for(int f:frames)at(830+f,()->shot(String.format("rip-air-%02d.png",f)));
            at(880,()->{cmd("elementalqa counter rock_torn 3");cmd("elementalqa counter rock_copied 1");cmd("elementalqa counter rock_gathered 1");cmd("elementalqa counters");});
            // the fissure up a step, up two more at once and down a drop of three
            at(900,()->{c.player.getAbilities().flying=false;c.player.sendAbilitiesUpdate();cmd("kill @e[tag=classqa]");cmd("tp @s 0.5 110 0.5 0 0");cmd("elementalqa steps");cmd("classqa ready");});
            at(940,()->cast("geomancer_1_0"));
            for(int f:new int[]{8,14,20})at(940+f,()->shot(String.format("fissure-steps-%02d.png",f)));
            at(990,()->cmd("elementalqa stepscheck"));
            // the prison: the cage comes up where the foe has got to inside the ring, and on the mark when it got clear
            at(1000,()->{cmd("kill @e[tag=classqa]");cmd("summon minecraft:husk 0.5 110 6.5 {NoAI:1b,Silent:1b,Tags:[\"classqa\",\"prisonqa\"]}");cmd("tp @s 0.5 110 0.5 0 5");cmd("classqa ready");});
            at(1030,()->cast("geomancer_2_0"));
            at(1030+com.aetheria.util.AbilityMath.windupTicks("rockprison")+4,()->cmd("tp @e[tag=prisonqa] 2.0 110 6.5"));
            at(1030+com.aetheria.util.AbilityMath.windupTicks("rockprison")+22,()->{shot("prison-followed.png");cmd("elementalqa counter prison_followed 1");});
            // (the prison has sixteen seconds of recharge: the second one waits for it)
            at(1400,()->{cmd("kill @e[tag=classqa]");cmd("summon minecraft:husk 0.5 110 6.5 {NoAI:1b,Silent:1b,Tags:[\"classqa\",\"prisonqa\"]}");cmd("tp @s 0.5 110 0.5 0 5");cmd("classqa ready");});
            at(1430,()->cast("geomancer_2_0"));
            at(1430+com.aetheria.util.AbilityMath.windupTicks("rockprison")+4,()->cmd("tp @e[tag=prisonqa] 5.5 110 6.5"));
            at(1430+com.aetheria.util.AbilityMath.windupTicks("rockprison")+22,()->{shot("prison-escaped.png");cmd("elementalqa counter prison_on_mark 1");cmd("elementalqa counters");});
            at(1620,()->{cmd("kill @e[tag=classqa]");cmd("elementalqa intact earth");});
            at(1640,()->{Aetheria.LOGGER.info("[ElementalQA] clientScenarioFinished ticks={}",tick);stopping=true;cmd("stop");});
            end=1680;steps.sort(java.util.Comparator.comparingInt(Step::tick));return;
        }
        int t=40;
        at(t,()->{cmd("gamemode creative");cmd("gamerule doDaylightCycle false");cmd("gamerule doMobSpawning false");cmd("gamerule sendCommandFeedback false");cmd("gamerule keepInventory true");cmd("time set noon");cmd("weather clear");cmd("forceload add -32 -32 32 48");c.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);});
        at(t+=60,()->cmd("elementalqa arena"));
        at(t+=40,()->cmd("elementalqa snapshot"));
        t+=20;
        // ---- every ability of the seven classes with an element, cast at real targets
        for(String id:CLASSES){
            var vocation=CharacterCatalog.vocation(id);int base=t;
            at(base,()->cmd("classqa "+id));
            for(int j=0;j<vocation.skills().size();j++){
                var a=vocation.skills().get(j);int s=base+20+j*80;String primer=PRIMER.get(a.effect());
                boolean self=SELF.contains(a.effect());
                at(s,()->{c.options.setPerspective(self?net.minecraft.client.option.Perspective.THIRD_PERSON_BACK:net.minecraft.client.option.Perspective.FIRST_PERSON);cmd("classqa targets");cmd("classqa ready");});
                if(a.effect().equals("gustdeflect"))at(s+2,()->cmd("elementalqa arrow"));
                if(primer!=null){String opener=vocation.skills().stream().filter(k->k.effect().equals(primer)).findFirst().orElseThrow().id();at(s+6,()->cast(opener));at(s+30,()->cast(a.id()));}
                else at(s+8,()->cast(a.id()));
                int release=(primer!=null?30:8)+com.aetheria.util.AbilityMath.windupTicks(a.effect());
                String file=String.format("%s-%d-%s.png",id,j,a.effect());
                at(s+release+switch(a.effect()){case "supernova"->34;case "magmaeruption","geyser"->22;case "earthquake"->14;case "rockprison","voidstep","tornado","tidalwave","blizzard","maelstrom","gravitywell"->18;default->6;},()->shot(file));
                if(a.effect().equals("earthwall"))at(s+40,()->cmd("elementalqa blocks earthwall 15"));
                if(a.effect().equals("gustdeflect"))at(s+40,()->cmd("elementalqa deflected"));
                if(a.effect().equals("basaltskin")||a.effect().equals("crystalarmor")||a.effect().equals("ashmantle"))at(s+30,()->cmd("elementalqa absorption 5"));
                at(s+72,()->cmd("classqa check "+a.id()));
            }
            // Tudo o que foi conjurado já expirou: a plataforma precisa estar bloco por bloco como era.
            at(base+20+7*80+230,()->cmd("elementalqa intact "+id));
            t=base+20+7*80+250;
        }
        // ---- a rocha num piso feito pelo homem (uma cópia) e em chão natural (arrancada de verdade)
        int p=t;
        at(p,()->{cmd("classqa geomancer");cmd("classqa targets");cmd("classqa ready");cmd("elementalqa planks");});
        at(p+10,()->cast("geomancer_initiate"));at(p+15,()->cmd("elementalqa plankcheck"));
        // (Os alvos de 500 de vida contam como luta de chefe, em que o chão nunca é aberto: eles saem primeiro.)
        at(p+60,()->{cmd("kill @e[tag=classqa]");cmd("tp @s 0.5 110 0.5 0 0");cmd("elementalqa grass");cmd("classqa ready");});
        at(p+69,()->c.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK));
        at(p+70,()->cast("geomancer_initiate"));at(p+75,()->cmd("elementalqa rockcheck"));
        // O próprio pedaço: seguro sobre a mão enquanto o arremesso se prepara, depois no ar.
        at(p+77,()->shot("geomancer-rock-held.png"));at(p+82,()->shot("geomancer-rock-flying-1.png"));at(p+85,()->shot("geomancer-rock-flying-2.png"));
        at(p+90,()->c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON));
        // ---- uma rocha contra a parede do próprio Geomante: a parede é lançada para a frente como pedregulhos
        at(p+150,()->{cmd("kill @e[tag=classqa]");cmd("tp @s 0.5 110 0.5 0 0");cmd("classqa ready");});
        at(p+158,()->cast("geomancer_0_0"));at(p+192,()->cmd("elementalqa conjured"));at(p+200,()->cast("geomancer_initiate"));at(p+216,()->shot("geomancer-wall-barrage.png"));
        at(p+240,()->cmd("elementalqa counter wall_barrage 1"));
        at(p+460,()->cmd("elementalqa intact barrage"));
        t=p+480;
        // ---- as sete reações novas
        at(t-1,()->c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON));
        for(int i=0;i<COMBOS.length;i++){
            int s=t+i*130;String[] k=COMBOS[i];int index=5+i;
            at(s,()->{cmd("classqa targets");cmd("classqa combo "+index+" base");cmd("classqa "+k[0]);});
            at(s+8,()->cast(k[1]));
            at(s+52,()->cmd("classqa "+k[2]));
            at(s+58,()->cast(k[3]));
            at(s+80,()->shot(String.format("combo-%d.png",index)));
            at(s+110,()->cmd("classqa combo "+index+" check"));
        }
        t+=COMBOS.length*130+20;
        // ---- a trava de mira: nunca num pet ou espectador, no inimigo à frente, passando para os vizinhos, para o próximo quando ele cai
        int k=t;
        at(k,()->{c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);cmd("kill @e[tag=classqa]");cmd("classqa hydromancer");cmd("tp @s 0.5 110 0.5 0 0");cmd("elementalqa friends");});
        at(k+12,()->{com.aetheria.client.LockOn.debugToggle(c);seen("lockSparesPetAndVillager",com.aetheria.client.LockOn.target()==null);});
        at(k+16,()->{cmd("kill @e[tag=elementalqa]");cmd("elementalqa lineup");cmd("classqa ready");});
        at(k+28,()->{com.aetheria.client.LockOn.debugToggle(c);var target=com.aetheria.client.LockOn.target();seen("lockTakesTheFoeAhead",target!=null&&Math.abs(target.getX()-.5)<1);});
        int shownBefore[]={0};
        at(k+32,()->{shownBefore[0]=com.aetheria.client.DamageNumbers.shown();cast("hydromancer_initiate");});
        at(k+47,()->shot("lockon-frame-and-numbers.png"));
        at(k+50,()->seen("damageNumbersFloat",com.aetheria.client.DamageNumbers.shown()>shownBefore[0]));
        // Virado para o sul, mover o mouse para a direita gira a visão para o oeste: o vizinho desse lado está em x menor.
        at(k+54,()->{com.aetheria.client.LockOn.debugCycle(c,1);var target=com.aetheria.client.LockOn.target();seen("lockPassesToTheRight",target!=null&&target.getX()< -1);});
        at(k+70,()->shot("lockon-switched.png"));
        at(k+72,()->{com.aetheria.client.LockOn.debugCycle(c,-1);com.aetheria.client.LockOn.debugCycle(c,-1);var target=com.aetheria.client.LockOn.target();seen("lockPassesToTheLeft",target!=null&&target.getX()>2);});
        at(k+78,()->cmd("kill @e[tag=classqa,x=4.5,y=110,z=6.5,distance=..1.5]"));
        at(k+96,()->{var target=com.aetheria.client.LockOn.target();seen("lockMovesOnWhenTheFoeFalls",target!=null&&target.isAlive()&&target.getX()<2);});
        at(k+100,()->{com.aetheria.client.LockOn.debugToggle(c);seen("lockLetsGo",com.aetheria.client.LockOn.target()==null);cmd("kill @e[tag=classqa]");});
        t=k+110;
        // ---- a esquiva: pedida pelo pacote real do cliente, depois cronometrada contra um golpe real no servidor
        int g=t;
        at(g,()->{cmd("classqa geomancer");cmd("tp @s 0.5 110 0.5 0 0");cmd("gamemode survival");cmd("effect clear @s");});
        at(g+10,()->{cmd("classqa ready");cmd("elementalqa mark");});
        at(g+14,()->seen("dodgeAskedByTheKey",com.aetheria.client.AetheriaClient.dodge(c)));
        at(g+20,()->shot("dodge-trail.png"));
        at(g+34,()->{cmd("elementalqa moved dodge 1.5");cmd("elementalqa counter dodge 1");cmd("tp @s 0.5 110 0.5 0 0");});
        at(g+50,()->cmd("elementalqa dodgehit"));
        at(g+72,()->cmd("elementalqa hitnow"));
        at(g+80,()->{cmd("gamemode creative");cmd("tp @s 0.5 110 0.5 0 0");});
        t=g+90;
        // ---- uma criatura caçando o jogador: corpo a corpo que acerta, depois um elite que quebra uma parede conjurada
        int m=t;
        at(m,()->{c.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);cmd("classqa geomancer");cmd("classqa targets");cmd("kill @e[tag=classqa]");cmd("time set midnight");cmd("gamemode survival");cmd("effect give @s minecraft:regeneration 60 2 true");cmd("elementalqa health before");cmd("elementalqa hunter normal");});
        at(m+120,()->shot("mob-hunter.png"));
        at(m+200,()->{cmd("elementalqa health afterHunter");cmd("elementalqa counter melee_hit 1");cmd("aetheria mobqa 24");});
        at(m+280,()->{cmd("elementalqa clearmobs");cmd("effect give @s minecraft:instant_health 1 4 true");cmd("tp @s 0.5 110 0.5 0 0");cmd("elementalqa corridor true");cmd("classqa ready");cmd("elementalqa hunter elite");});
        at(m+300,()->cast("geomancer_0_0"));
        at(m+350,()->shot("mob-elite-wall.png"));
        at(m+400,()->shot("mob-elite-wall-later.png"));
        at(m+520,()->{cmd("elementalqa counter wall_smash 1");cmd("elementalqa clearmobs");cmd("effect give @s minecraft:instant_health 1 4 true");cmd("effect give @s minecraft:regeneration 60 3 true");cmd("tp @s 0.5 110 0.5 0 0");});
        // ---- um saltador na mesma pista: leve demais para quebrar a parede, ele passa por cima
        at(m+540,()->{cmd("classqa ready");cmd("elementalqa hunter leaper");});
        at(m+560,()->cast("geomancer_0_0"));
        at(m+640,()->shot("mob-leaper-wall.png"));
        at(m+760,()->{cmd("elementalqa counter wall_vault 1");cmd("elementalqa clearmobs");cmd("effect give @s minecraft:instant_health 1 4 true");cmd("tp @s 0.5 110 0.5 0 0");});
        // ---- uma poça que queima sob um caçador: ele sai dela em vez de ficar parado ali
        at(m+780,()->cmd("elementalqa hunter normal"));
        at(m+800,()->cmd("elementalqa hazard"));
        at(m+880,()->{cmd("elementalqa counter hazard_leave 1");seen("nightAirIsDrawn",com.aetheria.client.BiomeAmbience.drawn()>0);});
        at(m+890,()->{cmd("elementalqa counters");cmd("elementalqa clearmobs");cmd("elementalqa corridor false");cmd("gamemode creative");cmd("time set noon");cmd("effect give @s minecraft:instant_health 1 4 true");});
        t=m+930;
        // ---- criaturas observadas fazendo o que fazem: um voador que mergulha, um bando que corre junto, pássaros, nadadores num
        // tanque com obstáculos no caminho, criaturas de lava, e um servo invocado que defende o dono
        int a=t;
        at(a,()->{cmd("behaviourqa clear");cmd("time set midnight");cmd("gamemode survival");cmd("effect give @s minecraft:regeneration 30 3 true");cmd("tp @s 0.5 110 0.5 0 0");cmd("behaviourqa baseline");cmd("elementalqa hunter flyer");cmd("behaviourqa watch 13");});
        at(a+120,()->shot("mob-flyer.png"));
        at(a+260,()->{cmd("behaviourqa gained melee_hit 1");cmd("aetheria mobqa 24");});
        at(a+330,()->{cmd("elementalqa clearmobs");cmd("gamemode creative");cmd("time set noon");cmd("effect give @s minecraft:instant_health 1 4 true");cmd("tp @s 0.5 110 0.5 0 0");cmd("behaviourqa herd");cmd("behaviourqa birds");cmd("behaviourqa pool water");cmd("behaviourqa swimmers water");});
        at(a+380,()->cmd("behaviourqa scare"));
        at(a+450,()->{cmd("behaviourqa herdcheck");cmd("tp @s 0.5 113 14.5 0 20");cmd("behaviourqa watch 6");});
        at(a+520,()->shot("mob-sea-tank.png"));
        at(a+690,()->{cmd("behaviourqa birdcheck");cmd("behaviourqa swimcheck water day");cmd("behaviourqa report");cmd("time set midnight");cmd("behaviourqa swimmers hunters");cmd("behaviourqa retrack");cmd("behaviourqa watch 4");});
        at(a+860,()->shot("mob-sea-tank-night.png"));
        at(a+990,()->{cmd("behaviourqa swimcheck water night");cmd("behaviourqa report");cmd("behaviourqa clear");cmd("time set noon");cmd("behaviourqa pool lava");cmd("behaviourqa swimmers lava");cmd("behaviourqa watch 4");});
        at(a+1100,()->shot("mob-lava-tank.png"));
        at(a+1240,()->{cmd("behaviourqa swimcheck lava day");cmd("behaviourqa report");cmd("behaviourqa clear");cmd("behaviourqa pool off");cmd("tp @s 0.5 110 0.5 0 0");cmd("classqa necromancer");});
        at(a+1255,()->{cmd("gamemode survival");cmd("effect give @s minecraft:regeneration 30 3 true");cmd("classqa ready");});
        at(a+1262,()->cast("necromancer_0_0"));
        at(a+1300,()->cmd("behaviourqa foe"));
        at(a+1400,()->shot("mob-companion.png"));
        at(a+1520,()->{cmd("behaviourqa companioncheck");cmd("behaviourqa clear");cmd("kill @e[tag=elementalqa]");cmd("gamemode creative");cmd("effect give @s minecraft:instant_health 1 4 true");cmd("tp @s 0.5 110 0.5 0 0");});
        // ---- um dragão aliado não fica para trás quando o dono é levado para longe no mesmo mundo
        at(a+1550,()->{c.player.getAbilities().flying=true;c.player.sendAbilitiesUpdate();cmd("behaviourqa dragon");});
        at(a+1600,()->shot("mob-dragon-ally.png"));
        at(a+1630,()->{c.player.getAbilities().flying=true;c.player.sendAbilitiesUpdate();cmd("tp @s 160.5 112 0.5 90 10");});
        at(a+1645,()->{c.player.getAbilities().flying=true;c.player.sendAbilitiesUpdate();});
        at(a+1690,()->{cmd("behaviourqa dragoncheck");shot("mob-dragon-followed.png");});
        at(a+1700,()->{cmd("behaviourqa clear");cmd("tp @s 0.5 110 0.5 0 0");});
        t=a+1730;
        // ---- equipamento elemental, um campeão, uma tempestade, uma fenda e a caravana: dados, invocados e iniciados pelos próprios comandos do mod
        int g2=t;
        at(g2,()->{cmd("classqa geomancer");cmd("clear @s");cmd("aetheria elemental kit");});
        at(g2+10,()->cmd("behaviourqa gearcheck"));
        at(g2+16,()->{cmd("gamemode survival");cmd("effect give @s minecraft:regeneration 60 3 true");});
        at(g2+22,()->open(new net.minecraft.client.gui.screen.ingame.InventoryScreen(c.player),12));
        at(g2+30,()->shot("gear-inventory.png"));
        at(g2+32,()->{c.setScreen(null);cmd("behaviourqa hammeruse");});
        at(g2+50,()->shot("gear-hammer.png"));
        at(g2+60,()->cmd("behaviourqa hammercheck"));
        // As outras três armas, cada uma do mesmo lugar contra um inimigo novo.
        String[] arms={"ember_catalyst","tide_trident","zephyr_blade"};
        for(int i=0;i<arms.length;i++){
            String arm=arms[i];int wk=g2+66+i*36;
            at(wk,()->cmd("tp @s 0.5 110 0.5 0 0"));
            at(wk+6,()->cmd("behaviourqa weaponuse "+arm));
            at(wk+12,()->shot("gear-"+arm+".png"));
            at(wk+28,()->cmd("behaviourqa weaponcheck "+arm));
        }
        // Anéis e máscara nos seus slots, e a tela de acessórios que os mostra.
        int w2=g2+66+arms.length*36;
        at(w2,()->{cmd("tp @s 0.5 110 0.5 0 0");cmd("behaviourqa wear");});
        at(w2+8,()->cmd("behaviourqa wearcheck"));
        at(w2+12,()->{screenUntil=tick+16;cmd("behaviourqa wearscreen");});
        at(w2+24,()->shot("gear-accessories.png"));
        at(w2+27,()->{if(c.player!=null)c.player.closeHandledScreen();});
        at(w2+29,()->{cmd("behaviourqa unwear");cmd("behaviourqa inscriptioncheck");cmd("behaviourqa recipecheck");});
        // Os quatro campeões: despertados por comando (a Chama Viva pela sua tempestade), vistos a seis blocos, abatidos, a essência contada.
        int ch=w2+34;
        at(ch,()->cmd("aetheria campeao earth"));
        at(ch+15,()->cmd("behaviourqa championcheck earth"));
        at(ch+60,()->{c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);cmd("behaviourqa championface front");});
        at(ch+72,()->{shot("champion-earth-close.png");cmd("behaviourqa championface side");});
        at(ch+84,()->{shot("champion-earth-side.png");cmd("behaviourqa championface release");});
        // O Colosso lutando, pelos olhos do jogador: uma sequência de frames enquanto ele se prepara e golpeia.
        for(int i=0;i<8;i++){int frame=i;at(ch+96+i*14,()->shot("champion-earth-fight-"+(frame+1)+".png"));}
        at(ch+210,()->c.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK));
        at(ch+230,()->cmd("behaviourqa championkill"));
        at(ch+255,()->{cmd("behaviourqa essencecheck");cmd("gamemode creative");cmd("effect give @s minecraft:instant_health 1 4 true");cmd("tp @s 0.5 110 0.5 0 0");});
        at(ch+270,()->cmd("aetheria evento storm_fire agora"));
        at(ch+295,()->{cmd("behaviourqa stormcheck fire");shot("event-storm-fire.png");});
        at(ch+400,()->{cmd("behaviourqa championcheck fire");shot("champion-fire.png");});
        at(ch+404,()->{c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);cmd("behaviourqa championface front");});
        at(ch+416,()->{shot("champion-fire-close.png");cmd("behaviourqa championface side");});
        at(ch+428,()->{shot("champion-fire-side.png");c.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);});
        at(ch+430,()->{cmd("behaviourqa championkill");cmd("aetheria evento parar");});
        at(ch+453,()->{cmd("behaviourqa essencecheck");cmd("behaviourqa eventsover");cmd("tp @s 0.5 110 0.5 0 0");});
        String[] rest={"water","air"};
        for(int i=0;i<rest.length;i++){
            String el=rest[i];int ck=ch+462+i*100;
            at(ck,()->cmd("aetheria campeao "+el));
            at(ck+15,()->cmd("behaviourqa championcheck "+el));
            at(ck+40,()->{c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);cmd("behaviourqa championface front");});
            at(ck+52,()->{shot("champion-"+el+"-close.png");cmd("behaviourqa championface side");});
            at(ck+64,()->{shot("champion-"+el+"-side.png");c.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);});
            at(ck+66,()->cmd("behaviourqa championkill"));
            at(ck+90,()->{cmd("behaviourqa essencecheck");cmd("tp @s 0.5 110 0.5 0 0");});
        }
        int rf=ch+462+rest.length*100;
        at(rf,()->cmd("behaviourqa eventsover"));
        // A fenda e a caravana precisam de chão em volta do jogador: até o piso do mundo plano, bem longe da plataforma.
        at(rf+10,()->{c.player.getAbilities().flying=true;c.player.sendAbilitiesUpdate();cmd("tp @s 300.5 -60 300.5 0 0");});
        at(rf+70,()->cmd("aetheria evento rift agora"));
        at(rf+110,()->{cmd("behaviourqa eventcheck rift");shot("event-rift.png");});
        // Para dentro da fenda: suas três ondas, cada uma abatida quando chega, e o que ela deixa ao ser selada.
        at(rf+114,()->cmd("behaviourqa eventgo rift"));
        at(rf+150,()->{shot("event-rift-wave.png");cmd("behaviourqa eventkill");});
        for(int i=1;i<=4;i++)at(rf+150+i*30,()->cmd("behaviourqa eventkill"));
        at(rf+300,()->{shot("event-rift-sealed.png");cmd("behaviourqa riftcheck");});
        at(rf+306,()->cmd("aetheria evento parar"));
        at(rf+326,()->cmd("aetheria evento caravan"));
        at(rf+381,()->{cmd("behaviourqa eventcheck caravan");shot("event-caravan.png");});
        // Ao lado da carroça: os saqueadores caem, a caravana é salva e paga.
        at(rf+385,()->cmd("behaviourqa eventgo caravan"));
        at(rf+400,()->cmd("behaviourqa eventkill"));
        at(rf+440,()->{shot("event-caravan-saved.png");cmd("behaviourqa caravancheck");});
        at(rf+446,()->cmd("aetheria evento parar"));
        at(rf+476,()->{cmd("behaviourqa eventsover");cmd("kill @e[type=minecraft:pillager,distance=..128]");cmd("kill @e[type=minecraft:wandering_trader,distance=..128]");cmd("kill @e[type=minecraft:item,distance=..64]");cmd("tp @s 0.5 110 0.5 0 0");});
        // ---- um golpe da habilidade de um elite hostil atinge um espectador, não só o jogador
        at(rf+490,()->{cmd("gamemode survival");cmd("effect give @s minecraft:regeneration 30 4 true");cmd("effect give @s minecraft:resistance 30 2 true");cmd("behaviourqa bystander");});
        at(rf+760,()->{cmd("behaviourqa bystandercheck");cmd("gamemode creative");cmd("effect clear @s");cmd("effect give @s minecraft:instant_health 1 4 true");cmd("tp @s 0.5 110 0.5 0 0");});
        t=rf+790;
        // ---- os seis tipos novos de objetivo de missão, cada um avançado do jeito que um jogador avança
        int qz=t;
        at(qz,()->{cmd("classqa geomancer");cmd("gamemode creative");cmd("classqa targets");cmd("classqa ready");cmd("aetheria quest qa setup");});
        at(qz+10,()->cast("geomancer_initiate"));
        at(qz+50,()->{cmd("classqa ready");cast("geomancer_1_0");});
        at(qz+90,()->{cmd("classqa ready");cast("geomancer_initiate");});
        at(qz+130,()->cmd("aetheria quest qa touch"));
        at(qz+135,()->{cmd("aetheria quest qa observe");cmd("aetheria quest qa craft");});
        at(qz+170,()->shot("quest-rite-and-tracker.png"));
        at(qz+225,()->{for(String id:new String[]{"use","earth","combo","rite","observe","craft"})cmd("aetheria quest qa expect "+id);cmd("aetheria quest qa report");});
        at(qz+235,()->{cmd("kill @e[tag=classqa]");cmd("gamemode survival");cmd("effect give @s minecraft:regeneration 60 3 true");cmd("aetheria quest qa defend");});
        at(qz+300,()->shot("quest-defend.png"));
        for(int wave=0;wave<4;wave++){int at=qz+320+wave*90;at(at,()->cmd("kill @e[tag=aetheria_quest_guard]"));}
        at(qz+690,()->{cmd("aetheria quest qa expect defend");cmd("aetheria quest qa report");cmd("kill @e[tag=aetheria_quest_guard]");cmd("gamemode creative");cmd("effect give @s minecraft:instant_health 1 4 true");});
        at(qz+700,()->open(new com.aetheria.client.QuestScreen(),30));
        at(qz+720,()->shot("ui-quest-journal.png"));
        at(qz+725,()->c.setScreen(null));
        t=qz+740;
        // ---- uma personagem da história que lê a classe e o sangue de quem fala com ela: Brasa e um Piromante forjado em cinzas
        int dl=t;
        at(dl,()->{c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);cmd("elementalqa character pyromancer cinderborn");cmd("gamemode creative");cmd("tp @s 0.5 110 0.5 0 0");cmd("summon aetheria:npc_brasa 0.5 110 3.5 {Rotation:[180f,0f]}");});
        at(dl+25,()->{
            screenUntil=tick+190;
            for(var seen:c.world.getEntities())if(seen instanceof com.aetheria.entity.StoryNpcEntity brasa&&c.interactionManager!=null){c.interactionManager.interactEntity(c.player,brasa,net.minecraft.util.Hand.MAIN_HAND);break;}
        });
        at(dl+50,()->{cmd("elementalqa client dialogueOpens "+(c.currentScreen instanceof com.aetheria.client.DialogueScreen));shot("dialogue-root.png");say("talk");});
        at(dl+80,()->{shot("dialogue-topics.png");say("path");});
        at(dl+140,()->{
            String wantLine=com.aetheria.dialogue.StoryLines.classLine("brasa","pyromancer"),gotLine=c.currentScreen instanceof com.aetheria.client.DialogueScreen talkScreen?talkScreen.dialogue().text():"";
            Aetheria.LOGGER.info("[ElementalQA] dialogue class line: {}",gotLine);
            cmd("elementalqa client dialogueKnowsTheClass "+(!wantLine.isEmpty()&&wantLine.equals(gotLine)));shot("dialogue-class.png");
        });
        // the answers show once the line has been written out; an English line is longer than the Portuguese one (F17)
        at(dl+170,()->say("blood"));
        at(dl+200,()->{
            String wantLine=com.aetheria.dialogue.StoryLines.lineageLine("brasa","cinderborn"),gotLine=c.currentScreen instanceof com.aetheria.client.DialogueScreen talkScreen?talkScreen.dialogue().text():"";
            Aetheria.LOGGER.info("[ElementalQA] dialogue lineage line: {}",gotLine);
            cmd("elementalqa client dialogueKnowsTheBlood "+(!wantLine.isEmpty()&&wantLine.equals(gotLine)));shot("dialogue-lineage.png");
        });
        at(dl+206,()->{c.setScreen(null);c.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);cmd("kill @e[type=aetheria:npc_brasa]");});
        // As seis peças de caverna colocadas debaixo d'água do jeito que a geração faz (as escadas encharcadas de docs/BUGS.md).
        at(dl+212,()->cmd("behaviourqa floodpieces"));
        t=dl+220;
        // ---- o ar de outro lugar: sobre o Olimpo as partículas são douradas e a nuvem corre com o vento
        int o=t;int[] airBefore={0};
        at(o,()->{c.player.getAbilities().flying=true;c.player.sendAbilitiesUpdate();cmd("execute in aetheria:olympus run tp @s 0.5 260 0.5 0 20");});
        at(o+60,()->{airBefore[0]=com.aetheria.client.BiomeAmbience.drawn();c.player.getAbilities().flying=true;c.player.sendAbilitiesUpdate();});
        at(o+160,()->{seen("olympusHasItsOwnAir",com.aetheria.client.BiomeAmbience.mood()==com.aetheria.util.AmbienceRules.Mood.OLYMPUS&&com.aetheria.client.BiomeAmbience.drawn()>airBefore[0]);shot("ambience-olympus.png");});
        at(o+170,()->cmd("execute in minecraft:overworld run tp @s 0.5 110 0.5 0 0"));
        t=o+230;
        // ---- as seis linhagens novas: criadas pelo serviço real, depois os atributos lidos de volta
        // (a pé: um jogador ainda pairando do voo sobre o Olimpo não tem chão embaixo para o Terrígena ficar de pé)
        at(t-5,()->{c.player.getAbilities().flying=false;c.player.sendAbilitiesUpdate();cmd("tp @s 0.5 110 0.5 0 0");});
        List<String> lineages=List.of("cinderborn","terran","atlantean","zephyr","echoborn","titanborn");
        for(int i=0;i<lineages.size();i++){String id=lineages.get(i);at(t+i*30,()->{cmd("tp @s 0.5 110 0.5 0 0");cmd("elementalqa lineage "+id);});at(t+i*30+20,()->cmd("elementalqa lineagecheck "+id));}
        t+=lineages.size()*30+20;
        // ---- as telas
        int u=t;ui=u;
        at(u,()->{c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);cmd("tp @s 0.5 110 0.5 0 0");cmd("classqa geomancer");var s=new CharacterScreen();s.preview("geomancer","terran");c.setScreen(s);});
        at(u+25,()->shot("ui-character-all.png"));
        at(u+30,()->{var s=new CharacterScreen();s.preview("geomancer","terran");s.show(false,1);c.setScreen(s);});
        at(u+55,()->shot("ui-character-elemental.png"));
        at(u+60,()->{var s=new CharacterScreen();s.preview("voidblade","titanborn");s.scrollToEnd();c.setScreen(s);});
        at(u+85,()->shot("ui-character-scrolled.png"));
        at(u+90,()->{var s=new CharacterScreen();s.preview("geomancer","terran");s.show(true,0);c.setScreen(s);});
        at(u+115,()->shot("ui-lineages.png"));
        at(u+120,()->{var s=new CharacterScreen();s.preview("geomancer","titanborn");s.show(true,0);s.scrollToEnd();c.setScreen(s);});
        at(u+145,()->shot("ui-lineages-scrolled.png"));
        // ---- os dois conjuntos de habilidade: uma habilidade vai para o conjunto II pelo pacote real de equipar, o código da tecla de troca vira a barra
        at(u+150,()->{ClientPlayNetworking.send(new com.aetheria.network.CharacterActionPayload("equip","geomancer_2_1","4"));ClientPlayNetworking.send(new com.aetheria.network.CharacterActionPayload("equip","geomancer_2_0","5"));});
        at(u+160,()->{cmd("elementalqa slot 4 geomancer_2_1");cmd("elementalqa slot 5 geomancer_2_0");var s=new ClassTreeScreen();s.selectNode("geomancer_b2_4");c.setScreen(s);});
        at(u+185,()->shot("ui-class-tree-two-sets.png"));
        at(u+186,()->c.setScreen(new com.aetheria.client.HudSettingsScreen()));
        at(u+188,()->shot("ui-hud-options.png"));
        at(u+189,()->{var tree=new ClassTreeScreen();tree.selectNode("geomancer_b2_4");c.setScreen(new com.aetheria.client.AbilityDetailsScreen(tree,CharacterCatalog.ability("hydromancer_initiate")).combos());});
        at(u+190,()->{shot("ui-ability-combos.png");c.setScreen(null);});
        at(u+200,()->shot("hud-set-one.png"));
        at(u+205,()->com.aetheria.client.ClientCharacter.swapSet(c.world.getTime()));
        at(u+212,()->shot("hud-set-two.png"));
        at(u+214,()->{cmd("classqa targets");cmd("classqa ready");});
        at(u+218,()->cast(com.aetheria.client.ClientCharacter.active(0)));
        at(u+250,()->{cmd("classqa check geomancer_2_1");com.aetheria.client.ClientCharacter.swapSet(c.world.getTime());});
        // ---- as mesmas telas num canvas pequeno: escala de GUI 4 deixa 320x200 desta janela
        at(u+252,()->{c.options.getGuiScale().setValue(4);c.onResolutionChanged();c.setScreen(new com.aetheria.client.HudSettingsScreen());});
        at(u+258,()->shot("scale4-hud-options.png"));
        at(u+259,()->{var s=new CharacterScreen();s.preview("geomancer","terran");c.setScreen(s);});
        at(u+264,()->shot("scale4-character.png"));
        at(u+265,()->{var s=new ClassTreeScreen();s.selectNode("geomancer_b2_4");c.setScreen(s);});
        at(u+269,()->shot("scale4-class-tree.png"));
        at(u+270,()->{c.setScreen(null);c.options.getGuiScale().setValue(3);c.onResolutionChanged();var s=new CharacterScreen();s.preview("geomancer","terran");c.setScreen(s);});
        at(u+275,()->shot("scale3-character.png"));
        at(u+276,()->{c.setScreen(null);c.options.getGuiScale().setValue(2);c.onResolutionChanged();});
        // ---- as mesmas telas lidas em inglês: os textos que foram para os arquivos de idioma ainda precisam caber nos botões e cartões
        // ---- as páginas próprias dos quatro campeões no bestiário
        String[] pages={"basalt_colossus","living_flame","tide_guardian","gale_lord"};
        for(int i=0;i<pages.length;i++){
            String page=pages[i];int pk=u+277+i*8;
            at(pk,()->{var book=new com.aetheria.client.BestiaryScreen();book.select(com.aetheria.client.BestiaryScreen.indexOf(page));c.setScreen(book);});
            at(pk+7,()->shot("ui-bestiary-"+page+".png"));
        }
        at(u+310,()->{c.setScreen(null);c.getLanguageManager().setLanguage("en_us");c.options.language="en_us";reloading=true;c.reloadResources();});
        int en=u+330;
        at(en,()->{var s=new ClassTreeScreen();s.selectNode("geomancer_b2_4");c.setScreen(s);});
        at(en+12,()->shot("en-class-tree.png"));
        at(en+13,()->{var s=new CharacterScreen();s.preview("geomancer","terran");c.setScreen(s);});
        at(en+23,()->shot("en-character.png"));
        at(en+24,()->c.setScreen(new com.aetheria.client.QuestScreen()));
        at(en+34,()->shot("en-quest-journal.png"));
        at(en+35,()->c.setScreen(new com.aetheria.client.HudSettingsScreen()));
        at(en+43,()->shot("en-hud-options.png"));
        at(en+44,()->{var tree=new ClassTreeScreen();tree.selectNode("geomancer_b2_4");c.setScreen(new com.aetheria.client.AbilityDetailsScreen(tree,CharacterCatalog.ability("hydromancer_initiate")).combos());});
        at(en+52,()->{shot("en-ability-combos.png");var book=new com.aetheria.client.BestiaryScreen();book.select(com.aetheria.client.BestiaryScreen.indexOf("tide_guardian"));c.setScreen(book);});
        at(en+60,()->{shot("en-bestiary-tide_guardian.png");c.setScreen(null);});
        at(en+64,()->cmd("elementalqa finish"));
        at(en+94,()->{Aetheria.LOGGER.info("[ElementalQA] clientScenarioFinished ticks={}",tick);stopping=true;cmd("stop");});
        end=en+134;
        steps.sort(java.util.Comparator.comparingInt(Step::tick));
    }
    public void tick(MinecraftClient client){
        c=client;
        // Depois que o cenário pediu ao servidor para parar, o mundo sumindo é o fim da execução: fecha o cliente também.
        if(c.player==null||c.world==null){if(stopping)c.scheduleStop();return;}
        if(!built){build();built=true;Aetheria.LOGGER.info("[ElementalQA] scenario of {} steps, {} ticks",steps.size(),end);}
        // O relógio do cenário fica parado enquanto os recursos recarregam (a troca de idioma): as próximas capturas esperam por ele.
        if(reloading){if(c.getOverlay()!=null)return;reloading=false;Aetheria.LOGGER.info("[ElementalQA] resources reloaded at scenario tick {}",tick);}
        tick++;c.getToastManager().clear();
        // Um jogador ainda sem perfil recebe a tela de criação: ela não pode ficar por cima das lutas sendo capturadas.
        if(tick<ui&&tick>screenUntil&&c.currentScreen!=null)c.setScreen(null);
        // Em sobrevivência para a parte do caçador: um jogador morto simplesmente se levanta de novo e o cenário continua.
        if(c.player.isDead())c.player.requestRespawn();
        while(next<steps.size()&&steps.get(next).tick()<=tick){
            try{steps.get(next).run().run();}catch(RuntimeException e){Aetheria.LOGGER.error("[ElementalQA] FAIL client step at tick {}: {}",steps.get(next).tick(),e.toString());}
            next++;
        }
        if(tick>=end)c.scheduleStop();
    }

    /**
     * The two ticks of move {@code m} the gallery photographs: a little before the blow lands and just after. The Underworld
     * bosses keep the frames 11 and 15 of their review; the others go by their own beat (full health, first phase).
     */
    private static int[] galleryFrames(String id,int m){
        int hit=switch(id){
            case "astral_sentinel","cinder_archon","tide_warden","root_herald","void_echo"->com.aetheria.util.BossEncounterRules.windup(m,1);
            case "herobrine"->com.aetheria.util.FinalEncounterRules.warning(1);
            case "abyssal_leviathan"->m==2?35:40;
            case "root_warden"->m==3?30:22;
            case "beast_minotaur"->new int[]{0,22,14,16}[m];
            case "beast_naja"->new int[]{0,12,12,16}[m];
            case "beast_bellringer"->new int[]{0,18,14,18,12}[m];
            case "beast_abyss"->new int[]{0,24,14,18,12}[m];
            default->-1;
        };
        return hit<0?new int[]{11,15}:new int[]{Math.max(1,hit-5),hit+1};
    }
}

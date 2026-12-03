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
    private static final List<String> CLASSES=List.of("geomancer","pyromancer","hydromancer","aeromancer","voidblade","cryomancer");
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
    private static final java.util.Set<String> SELF=java.util.Set.of("basaltskin","pillar","earthquake","ashmantle","firedash","supernova","tidesurf","restoringtide","maelstrom",
        "zephyrstep","stormeye","voidstep","shadowecho","drainblade","silenceveil","crystalarmor","blizzard","absolutezero");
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
    /** Escolhe a resposta da conversa da história aberta cuja ação começa com {@code tag}. */
    private void say(String tag){if(c.currentScreen instanceof com.aetheria.client.DialogueScreen d)d.action(tag);}
    /** Algo que o próprio cliente observou, registrado no servidor junto com o resto da execução. */
    private void seen(String label,boolean ok){Aetheria.LOGGER.info("[ElementalQA] client {} {}",ok?"PASS":"FAIL",label);cmd("elementalqa client "+label+" "+ok);}
    private void build(){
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
        // The aim measurement alone (AETHERIA_QA_ONLY=aim, modes in AETHERIA_QA_AIM): the server runs every shot and stops itself.
        if("aim".equals(System.getenv("AETHERIA_QA_ONLY"))){
            String modes=System.getenv("AETHERIA_QA_AIM")==null?"free":System.getenv("AETHERIA_QA_AIM");
            at(40,()->{cmd("gamemode creative");cmd("gamerule doDaylightCycle false");cmd("gamerule doMobSpawning false");cmd("gamerule sendCommandFeedback false");cmd("time set noon");cmd("weather clear");cmd("forceload add -32 -32 32 48");c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);});
            at(100,()->cmd("elementalqa arena"));
            at(140,()->cmd("classqa geomancer"));
            at(170,()->{stopping=true;cmd("elementalqa aimtest geomancer_initiate "+modes+" stop");});
            for(int i=0;i<6;i++){int n=i;at(196+i*4,()->shot("aim-first-shot-"+n+".png"));}
            for(int i=1;i<=12;i++){int n=i;at(170+i*400,()->shot("aim-run-"+n+".png"));}
            end=40000;steps.sort(java.util.Comparator.comparingInt(Step::tick));return;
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
        // ---- todas as habilidades das seis classes, lançadas em alvos reais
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
            cmd("elementalqa client dialogueKnowsTheClass "+(!wantLine.isEmpty()&&wantLine.equals(gotLine)));shot("dialogue-class.png");say("blood");
        });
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
}

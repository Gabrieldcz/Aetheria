package com.aetheria.client.debug;

import com.aetheria.Aetheria;
import com.aetheria.client.ocean.AmbientSea;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.ScreenshotRecorder;
import java.util.*;
import java.util.function.Consumer;

/**
 * O tour de QA "ocean-" (rodado com uma tag que também contém "world-", para o mundo ser normal e ter estruturas):
 * mar aberto, cada criatura marinha, todo tipo de naufrágio encontrado naturalmente (com uma varredura dos baús e guardas), toda
 * cena do fundo do mar, um recife com cardumes, a superfície com gaivotas e destroços, e águas-vivas-da-lua brilhando à noite.
 *
 * <p>Os passos rodam um depois do outro. Um passo que pergunta algo ao servidor passa um token e espera o nível de XP
 * mostrar token+resultado, para que respostas antigas nunca contem; cada passo tem um timeout que registra FAIL e segue, e um
 * servidor travado (tempo do mundo congelado) ou o limite geral encerra o tour. Ele sempre termina com COMPLETE e uma parada.</p>
 */
public final class OceanTour {
    private static final String[] WRECKS={"fishing_boat","caravel","cog","galleon","warship","graveyard","beached"};
    private static final String[] FLOOR={"kelp_forest","coral_garden","seagrass_meadow","clam_bed","deep_glow","rock_arch","sunken_pillars","bubble_vent","sand_ripples","whale_bones","treasure_pile","boulders"};
    private static final int STALL_TICKS=400,TOTAL_CAP=30000;
    // Montado depois das tabelas acima: campos estáticos são inicializados em ordem, e o construtor os lê.
    public static final OceanTour INSTANCE=new OceanTour();
    /** `ask`: comando enviado com um token (null para nenhum). Espera no mínimo `min` ticks (e pela resposta), no máximo `max`. */
    private record Step(String name,String ask,Consumer<MinecraftClient> before,int min,int max,Consumer<MinecraftClient> after,boolean needsWreck){}
    private final List<Step> steps=new ArrayList<>();
    private int tick,index=-1,elapsed,nextToken=1000,token,reply,stall;private long lastWorldTime=-1;private boolean failed,done,wreckFound;
    private OceanTour(){
        add("open sea","oceanqa sea deep_lukewarm_ocean",null,140,1200,c->capture(c,"ocean-open-sea.png"),false);
        add("sea life","oceanqa sealife",null,40,200,c->capture(c,"ocean-sealife.png"),false);
        add("sea life turn",null,c->c.player.setYaw(c.player.getYaw()+25),40,40,c->capture(c,"ocean-sealife-2.png"),false);
        for(String k:WRECKS){
            // A busca roda algumas regiões por tick do servidor; o servidor desiste depois de 45 s; o tour depois de 60 s, e então dá seis segundos para os chunks chegarem.
            add("wreck "+k,"oceanqa wreck "+k,null,1,1200,c->{wreckFound=reply==1;check(wreckFound,"wreck "+k+" found naturally");},false);
            add("settle "+k,null,null,120,120,c->capture(c,"ocean-wreck-"+k+".png"),true);
            add("scan "+k,"oceanqa wreckscan",null,10,300,c->{int chests=reply>0?(reply-1)/10:0;check(chests>0,"wreck "+k+" holds loot (chests="+chests+" guards="+(reply>0?(reply-1)%10:0)+")");},true);
            add("turn "+k,null,c->{c.player.setYaw(c.player.getYaw()+40);c.player.setPitch(c.player.getPitch()+10);},30,30,c->capture(c,"ocean-wreck-"+k+"-2.png"),true);
        }
        add("gallery sea","oceanqa sea deep_lukewarm_ocean",null,80,1200,null,false);
        for(String f:FLOOR)add("seafloor "+f,"oceanqa seafloor "+f,null,70,400,c->{check(reply==1,"seafloor "+f+" placed");capture(c,"ocean-seafloor-"+f+".png");},false);
        add("reef","oceanqa sea warm_ocean",null,240,1200,c->{capture(c,"ocean-reef-shoals.png");check(AmbientSea.schools()>0,"client shoals around a submerged camera (schools="+AmbientSea.schools()+" fish="+AmbientSea.fish()+")");},false);
        add("reef turn",null,c->c.player.setYaw(c.player.getYaw()+120),40,40,c->capture(c,"ocean-reef-shoals-2.png"),false);
        add("surface",null,c->command(c,"tp @s ~ 72 ~ ~ 5"),200,200,c->{capture(c,"ocean-surface.png");Aetheria.LOGGER.info("[OceanQA] surface gulls={}",AmbientSea.gulls());},false);
        add("night",null,c->command(c,"time set midnight"),20,20,null,false);
        add("deep night","oceanqa sea deep_ocean",null,100,1200,null,false);
        add("night life","oceanqa sealife",null,60,200,c->capture(c,"ocean-night-jellies.png"),false);
        add("stats","oceanqa sealifestats",null,10,200,c->Aetheria.LOGGER.info("[OceanQA] client fps={} schools={} fish={} gulls={}",c.getCurrentFps(),AmbientSea.schools(),AmbientSea.fish(),AmbientSea.gulls()),false);
    }
    private void add(String name,String ask,Consumer<MinecraftClient> before,int min,int max,Consumer<MinecraftClient> after,boolean needsWreck){steps.add(new Step(name,ask,before,min,max,after,needsWreck));}
    private void command(MinecraftClient c,String s){c.getNetworkHandler().sendChatCommand(s);}
    private void capture(MinecraftClient c,String name){c.inGameHud.getChatHud().clear(false);c.getToastManager().clear();ScreenshotRecorder.saveScreenshot(c.runDirectory,name,c.getFramebuffer(),m->Aetheria.LOGGER.info("[OceanQA] screenshot {}",m.getString()));}
    private void check(boolean ok,String what){if(!ok)failed=true;Aetheria.LOGGER.info("[OceanQA] {} {}",ok?"PASS":"FAIL",what);}
    private void finish(MinecraftClient c,String why){
        if(done)return;done=true;c.options.hudHidden=false;
        Aetheria.LOGGER.info("[OceanQA] COMPLETE failed={} reason={} steps={}/{}",failed,why,Math.max(0,index),steps.size());c.scheduleStop();
    }
    public void tick(MinecraftClient c){
        if(done)return;
        tick++;
        if(tick>TOTAL_CAP){failed=true;finish(c,"overall cap");return;}
        if(c.player==null||c.world==null||c.getNetworkHandler()==null){if(tick>2400){failed=true;finish(c,"never joined");}return;}
        try{run(c);}catch(RuntimeException e){Aetheria.LOGGER.error("[OceanQA] FAIL tour step threw",e);failed=true;finish(c,"exception");}
    }
    private void run(MinecraftClient c){
        c.inGameHud.getChatHud().clear(false);
        if(c.currentScreen instanceof net.minecraft.client.gui.screen.GameMenuScreen||c.currentScreen instanceof com.aetheria.client.CharacterScreen)c.setScreen(null);
        if(tick==20)net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.aetheria.network.CharacterActionPayload("create","warrior","human"));
        if(tick==40){c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);command(c,"gamemode spectator");command(c,"time set noon");command(c,"gamerule doDaylightCycle false");command(c,"gamerule sendCommandFeedback false");command(c,"effect give @s minecraft:night_vision infinite 0 true");}
        if(tick<80)return;
        c.options.hudHidden=true;
        // Watchdog: o relógio do mundo do servidor precisa continuar andando (ele anda mesmo com o ciclo do dia desligado).
        long now=c.world.getTime();if(now==lastWorldTime){if(++stall>=STALL_TICKS){check(false,"server responsive (world time frozen for "+STALL_TICKS+" ticks during "+(index>=0&&index<steps.size()?steps.get(index).name():"start")+")");finish(c,"server stalled");return;}}else{stall=0;lastWorldTime=now;}
        if(index<0||advance(c)){
            index++;
            while(index<steps.size()&&steps.get(index).needsWreck()&&!wreckFound){Aetheria.LOGGER.info("[OceanQA] SKIP {} (no wreck)",steps.get(index).name());index++;}
            if(index>=steps.size()){finish(c,"all steps");return;}
            var s=steps.get(index);elapsed=0;reply=0;
            if(s.before()!=null)s.before().accept(c);
            if(s.ask()!=null){token=nextToken;nextToken+=1000;command(c,s.ask()+" "+token);}else token=0;
        }
    }
    /** Verdadeiro quando o passo atual acabou (a ação posterior dele já rodou). */
    private boolean advance(MinecraftClient c){
        var s=steps.get(index);elapsed++;
        int level=c.player.experienceLevel;boolean answered=token>0&&level>token&&level<token+1000;
        if(answered)reply=level-token;
        boolean ready=elapsed>=s.min()&&(token==0||answered);
        if(!ready&&elapsed<s.max())return false;
        if(!ready)check(false,"step '"+s.name()+"' answered within "+s.max()+" ticks");
        if(s.after()!=null)s.after().accept(c);
        return true;
    }
}

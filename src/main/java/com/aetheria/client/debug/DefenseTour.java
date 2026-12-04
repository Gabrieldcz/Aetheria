package com.aetheria.client.debug;

import com.aetheria.Aetheria;
import com.aetheria.client.ClientQuests;
import com.aetheria.client.ClientStats;
import com.aetheria.client.DialogueScreen;
import com.aetheria.entity.CitizenEntity;
import com.aetheria.entity.StoryNpcEntity;
import com.aetheria.network.ContractActionPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.entity.mob.HuskEntity;
import net.minecraft.entity.projectile.ArrowEntity;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import java.util.*;

/**
 * O tour de QA "defense-" (com "world-" na tag, para um mundo normal): Limiar é construída e faz crescer seus distritos externos;
 * os arqueiros ficam nas plataformas das torres (capturas de tela), atiram num husk solto do lado de fora do muro até ele cair;
 * Véspera dá sua missão "Cerco noturno" e um contrato de defesa é aceito; com a missão ativa a horda vem
 * sozinha ao anoitecer, onda por onda (barra de chefe lida de volta, capturas no portão atacado); os contratos da guilda são
 * entregues, a missão é reportada a Véspera e resgatada; a gamerule desliga os ataques. Registra [DefenseQA] PASS/FAIL
 * e COMPLETE; o log do servidor tem linhas [Defense] e [Raid] (abates dos guardas, recompensas, pior tick).
 */
public final class DefenseTour {
    public static final DefenseTour INSTANCE=new DefenseTour();
    private static final String QUEST="def_01_cerco_noturno";
    private int tick,age,phase,since;private boolean failed,expanded;
    private double cx,cy,cz;private CitizenEntity sentinel;private Vec3d out=new Vec3d(0,0,1);
    private int arrows,huskSeen;private boolean huskDead;
    private int lastWave,waveSince,raidSeen,struck;private boolean raidOn,archersDone;private int barChecks;
    private int emeralds0,rubies0,topaz0,level0,xp0,rubiesWin;private Vec3d vespera;
    private DefenseTour(){}

    private static void command(MinecraftClient c,String s){c.getNetworkHandler().sendChatCommand(s);}
    private static void capture(MinecraftClient c,String name){c.inGameHud.getChatHud().clear(false);c.getToastManager().clear();ScreenshotRecorder.saveScreenshot(c.runDirectory,name,c.getFramebuffer(),m->Aetheria.LOGGER.info("[DefenseQA] screenshot {}",m.getString()));}
    private void check(boolean ok,String what){if(ok)Aetheria.LOGGER.info("[DefenseQA] PASS {}",what);else{Aetheria.LOGGER.error("[DefenseQA] FAIL {}",what);failed=true;}}
    private void next(int to){phase=to;since=age;}
    private List<CitizenEntity> citizens(MinecraftClient c,double r){return c.world.getEntitiesByClass(CitizenEntity.class,c.player.getBoundingBox().expand(r,60,r),e->e.isAlive());}
    private List<CitizenEntity> sentinels(MinecraftClient c,double r){return citizens(c,r).stream().filter(e->e.getCustomName()!=null&&e.getCustomName().getString().contains("Torre")).toList();}
    private int count(MinecraftClient c,net.minecraft.item.Item item){return c.player.getInventory().count(item);}
    private net.minecraft.item.Item item(String id){return Registries.ITEM.get(Identifier.of(id));}
    private List<String> bars(MinecraftClient c){var out=new ArrayList<String>();for(var b:((com.aetheria.mixin.BossBarHudAccessor)c.inGameHud.getBossBarHud()).aetheria$bossBars().values())out.add(b.getName().getString()+" @"+Math.round(b.getPercent()*100));return out;}
    private StoryNpcEntity vesperaNpc(MinecraftClient c){return c.world.getEntitiesByClass(StoryNpcEntity.class,c.player.getBoundingBox().expand(12),e->e.isAlive()).stream().min(Comparator.comparingDouble(e->e.squaredDistanceTo(c.player))).orElse(null);}
    private void look(MinecraftClient c,Vec3d from,Vec3d at){command(c,String.format(Locale.ROOT,"tp @s %.2f %.2f %.2f facing %.2f %.2f %.2f",from.x,from.y,from.z,at.x,at.y,at.z));}
    private void finish(MinecraftClient c){c.options.hudHidden=false;Aetheria.LOGGER.info("[DefenseQA] COMPLETE failed={}",failed);Aetheria.LOGGER.info("[RpgQA] COMPLETE failed={}",failed);c.scheduleStop();phase=99;}

    public void tick(MinecraftClient c){
        if(c.player==null||c.world==null)return;
        tick++;c.inGameHud.getChatHud().clear(false);
        if(c.currentScreen instanceof net.minecraft.client.gui.screen.GameMenuScreen||c.currentScreen instanceof com.aetheria.client.CharacterScreen)c.setScreen(null);
        if(tick==20)ClientPlayNetworking.send(new com.aetheria.network.CharacterActionPayload("create","ranger","human"));
        if(tick==40){c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);command(c,"gamemode creative");command(c,"time set noon");command(c,"gamerule doDaylightCycle false");command(c,"gamerule doMobSpawning false");command(c,"gamerule sendCommandFeedback false");command(c,"weather clear");}
        if(tick<80||phase==99)return;
        if(c.player.getAbilities().allowFlying)c.player.getAbilities().flying=true;
        age++;int b=age-since;int lv=c.player.experienceLevel;
        if(age>60000){check(false,"the tour finished in time (stopped in phase "+phase+")");finish(c);return;}
        switch(phase){
            case 0->{ // Limiar construída e povoada; o tp cai do lado de dentro do portão sul
                if(b%200==0)command(c,"aetheria city tp limiar");
                if(b%200==150&&citizens(c,110).size()>=12&&c.world.getBlockState(c.player.getBlockPos().down()).isSolidBlock(c.world,c.player.getBlockPos().down())){
                    cx=c.player.getX();cy=c.player.getY();cz=c.player.getZ()-54.5;Aetheria.LOGGER.info("[DefenseQA] Limiar peopled after {} ticks, centre {} {} {}",age,cx,cy,cz);next(1);}
                if(b>20000){check(false,"Limiar is built and peopled");finish(c);}
            }
            case 1->{ // seus distritos externos (começam com um jogador perto), para que as torres não mudem mais durante o teste
                if(b%100==10)command(c,"aetheria city status limiar");
                if(b%100==60&&lv>=200000){expanded=true;Aetheria.LOGGER.info("[DefenseQA] outer districts after {} ticks",b);next(2);}
                if(b>14000){Aetheria.LOGGER.warn("[DefenseQA] no outer districts after {} ticks; going on with the first wall",b);next(2);}
            }
            case 2->{ // as plataformas são erguidas e os arqueiros sobem
                if(b==1)command(c,"aetheria city tp limiar");
                if(b>=40&&b%100==40)command(c,"aetheria defense report limiar");
                if(b>=40&&b%100==90){boolean done=lv>=1000;int on=lv%1000/100;
                    // ...e o cliente vê os arqueiros no muro externo junto ao portão sul (alguns por passada).
                    int seen=sentinels(c,140).size();
                    if(done&&on>=2&&seen>=2&&b>=600){check(true,"watch platforms raised and "+on+" sentinels on their posts (report "+lv+", "+seen+" in sight)");next(3);}}
                if(b>4000){check(false,"watch platforms and sentinels within 200 s (report "+lv+")");next(3);}
            }
            case 3->archers(c,b);
            case 4->questAndContracts(c,b);
            case 5->{ // anoitecer com a missão ativa: a horda precisa vir sozinha
                if(b%40==0)command(c,"aetheria raid status");
                if(b%40==20&&lv>=1000){check(true,"with Véspera's quest active the horde comes at nightfall by itself (after "+b+" ticks)");raidSeen=age;next(6);}
                if(b>1400){check(false,"the horde comes at nightfall for the quest");command(c,"aetheria raid start limiar");next(6);}
            }
            case 6->raid(c,b,lv);
            case 7->handIn(c,b);
            case 8->{ // a gamerule desliga os ataques
                if(b==1){command(c,"gamerule aetheriaCityRaids false");command(c,"aetheria raid start limiar");}
                if(b==80)command(c,"aetheria raid status");
                if(b==100){check(lv==0,"with aetheriaCityRaids false an attack stops at once (status "+lv+")");command(c,"gamerule aetheriaCityRaids true");command(c,"aetheria perf tick");}
                if(b==140)finish(c);
            }
            default->{}
        }
    }

    /** Os arqueiros nas torres: lá, armados, no alto; capturas de tela; depois um husk do lado de fora do muro é abatido. */
    private void archers(MinecraftClient c,int b){
        if(b==1){
            var all=sentinels(c,140);
            // O que está no muro mais externo, mais perto do jogador: o terreno à frente dele é aberto.
            sentinel=all.stream().filter(e->e.squaredDistanceTo(c.player)<80*80).max(Comparator.comparingDouble(e->Math.max(Math.abs(e.getX()-cx),Math.abs(e.getZ()-cz))-e.distanceTo(c.player)*.01)).orElse(null);
            long high=all.stream().filter(e->e.getY()>cy+7).count(),bows=all.stream().filter(e->e.getMainHandStack().isOf(Items.BOW)).count();
            check(all.size()>=2,"archers on the towers near the south gate ("+all.size()+")");
            check(high==all.size()&&!all.isEmpty(),"every sentinel stands high on a tower platform ("+high+" of "+all.size()+" above "+(int)(cy+7)+")");
            check(bows==all.size()&&!all.isEmpty(),"every sentinel holds a bow ("+bows+")");
            for(var e:all)Aetheria.LOGGER.info("[DefenseQA] sentinel {} at {} {} {}",e.getCustomName().getString(),Math.round(e.getX()),Math.round(e.getY()),Math.round(e.getZ()));
            if(sentinel==null){next(4);return;}
            var d=new Vec3d(sentinel.getX()-cx,0,sentinel.getZ()-cz);out=d.lengthSquared()<1?new Vec3d(0,0,1):d.normalize();
            command(c,"time set noon");
        }
        if(sentinel==null)return;
        var s=sentinel.getPos();var side=new Vec3d(-out.z,0,out.x);
        if(b==10){c.options.hudHidden=true;look(c,s.add(out.multiply(9)).add(side.multiply(6)).add(0,1.5,0),s.add(0,1.4,0));}
        if(b==70)capture(c,"defense-archer-tower.png");
        if(b==80)look(c,s.add(out.multiply(3.6)).add(side.multiply(2)).add(0,1.2,0),sentinel.getEyePos());
        if(b==130)capture(c,"defense-archer-close.png");
        if(b==140){ // um husk (não queima de dia) solto no terreno do lado de fora do muro, em frente a esta torre
            // na estrada que sai do portão sul, longe das árvores
            var at=new Vec3d(cx,0,cz+(expanded?104:64)+16);int y=c.world.getTopY(Heightmap.Type.MOTION_BLOCKING,(int)Math.floor(at.x),(int)Math.floor(at.z)); // o cliente só guarda este heightmap
            command(c,String.format(Locale.ROOT,"summon minecraft:husk %.1f %d %.1f {Tags:[\"defense_qa\"],PersistenceRequired:1b}",at.x,y,at.z));
            look(c,s.subtract(out.multiply(1.5)).add(side.multiply(3)).add(0,3.5,0),at.add(0,1,0));}
        if(b>145&&b<=900&&b%4==0){
            var husks=c.world.getEntitiesByClass(HuskEntity.class,c.player.getBoundingBox().expand(70,60,70),e->e.isAlive());
            if(!husks.isEmpty())huskSeen++;
            int n=c.world.getEntitiesByClass(ArrowEntity.class,c.player.getBoundingBox().expand(70,60,70),a->a.getOwner() instanceof CitizenEntity).size();
            if(n>arrows){arrows=n;if(n>=1&&!huskDead)capture(c,"defense-archer-shooting.png");}
            if(huskSeen>0&&husks.isEmpty()&&!huskDead){huskDead=true;Aetheria.LOGGER.info("[DefenseQA] husk down {} ticks after it was let loose",b-140);}
        }
        if(b==905){c.options.hudHidden=false;
            check(arrows>0,"the sentinels shoot real arrows (up to "+arrows+" in the air at once)");
            check(huskSeen>0&&huskDead,"the husk outside the wall is shot down from the towers (seen "+huskSeen+")");
            command(c,"kill @e[type=minecraft:husk]");next(4);}
    }

    /** Véspera oferece "Cerco noturno"; um contrato de defesa é aceito na guilda; a noite cai. */
    private void questAndContracts(MinecraftClient c,int b){
        if(b==1){command(c,"aetheria quest complete hist_01_despertar");command(c,"aetheria city tp limiar");}
        if(b==40)command(c,"execute at @s positioned ^ ^ ^2.5 run aetheria npc spawn vespera");
        if(b==70){var n=vesperaNpc(c);check(n!=null,"Véspera stands by the gate");if(n!=null){vespera=n.getPos();c.player.lookAt(net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES,n.getEyePos());c.interactionManager.interactEntity(c.player,n,Hand.MAIN_HAND);}}
        if(b==110){var screen=c.currentScreen instanceof DialogueScreen d?d:null;int at=-1;
            if(screen!=null){var choices=screen.dialogue().choices();for(int i=0;i<choices.size();i++)if(choices.get(i).contains("Cerco noturno")||i==0&&choices.get(i).startsWith("Posso ajudar"))at=i;
                Aetheria.LOGGER.info("[DefenseQA] Véspera's choices {}",choices);}
            check(at>=0,"Véspera offers \"Cerco noturno\"");
            if(at>=0)screen.action(screen.dialogue().tags().get(at));}
        if(b==140){var screen=c.currentScreen instanceof DialogueScreen d?d:null;
            check(screen!=null&&screen.dialogue().tags().contains("quest_start:"+QUEST),"the quest page offers to take it on");capture(c,"defense-vespera-quest.png");
            if(screen!=null&&screen.dialogue().tags().contains("quest_start:"+QUEST))screen.action("quest_start:"+QUEST);}
        if(b==180){check(ClientQuests.get().active().contains(QUEST),"\"Cerco noturno\" accepted from Véspera");c.setScreen(null);
            command(c,"aetheria raid contract wall_archers");}
        if(b==200){emeralds0=count(c,Items.EMERALD);rubies0=count(c,item("aetheria:ruby"));topaz0=count(c,item("aetheria:topaz"));level0=ClientStats.get().level();xp0=ClientStats.get().xp();
            command(c,"aetheria perf tick reset");command(c,"time set 13500");next(5);}
    }

    /** O ataque: cada onda vista do seu portão, a barra de chefe lida de volta, os guardas e arqueiros deixados lutando, depois apressados. */
    private void raid(MinecraftClient c,int b,int lv){
        if(b%20==0)command(c,"aetheria raid status");
        if(b%20!=10)return;
        // Nível de status: 100000 entre ondas + 10000 * portão + 1000 + 100 * onda + atacantes restantes; 0 quando não há ataque.
        boolean on=lv>=1000,pause=lv>=100000;int gate=lv/10000%10,core=lv%10000,wave=(core-1000)/100,left=core%100;
        if(!on){
            if(raidOn){Aetheria.LOGGER.info("[DefenseQA] the attack is over after {} ticks",b);
                check(lastWave==3,"three waves came before the end (last "+lastWave+")");
                check(archersDone,"\"Flechas na muralha\": six raiders slain by the player, handed in for a topaz");
                look(c,new Vec3d(cx,cy+34,cz+46),new Vec3d(cx,cy+4,cz));next(7);}
            else if(b>1200){check(false,"the attack is under way");next(7);}
            return;
        }
        if(b>12000){check(false,"the attack ends in time");command(c,"aetheria raid stop");next(7);return;}
        raidOn=true;
        if(wave!=lastWave&&!pause){lastWave=wave;waveSince=age;
            int G=expanded?104:64;int[][] off={{0,-G},{G,0},{0,G},{-G,0}};var gp=new Vec3d(cx+off[gate][0],cy,cz+off[gate][1]);var dir=new Vec3d(off[gate][0],0,off[gate][1]).normalize();
            look(c,gp.subtract(dir.multiply(9)).add(0,13,0),gp.add(dir.multiply(26)).add(0,1,0));
            Aetheria.LOGGER.info("[DefenseQA] wave {} at gate {} ({} marchers left) bars={}",wave,gate,left,bars(c));}
        int w=age-waveSince;
        if(w>=40&&w<60&&barChecks<wave){barChecks=wave;var list=bars(c);
            check(list.stream().anyMatch(s->s.contains("Ataque a Limiar")&&s.contains("onda "+wave+"/3")),"the boss bar shows the attack and wave "+wave+" "+list);}
        if(w>=200&&w<220)capture(c,"defense-raid-wave-"+wave+".png");
        // Seis dos atacantes caem pela mão do jogador (o contrato de invasão, entregue na hora); o resto fica para a guarda.
        if(w>=60&&w<180&&!archersDone&&!pause&&struck++<8)command(c,"damage @e[tag=aetheria_raider,limit=1,sort=nearest] 1000 minecraft:player_attack by @s"); // /damage pega um alvo só: um por segundo
        if(w>=320&&w<340&&!archersDone)ClientPlayNetworking.send(new ContractActionPayload("claim","wall_archers"));
        if(w>=380&&w<400&&!archersDone&&count(c,item("aetheria:topaz"))>topaz0){archersDone=true;Aetheria.LOGGER.info("[DefenseQA] raid contract handed in during wave {}",wave);command(c,"aetheria raid contract hold_the_gate");}
        if(wave==3&&w>=400&&w<420){var captain=c.world.getEntitiesByClass(net.minecraft.entity.mob.ZombieEntity.class,c.player.getBoundingBox().expand(90,40,90),e->e.hasCustomName()&&e.getCustomName().getString().contains("Capitão"));
            check(!captain.isEmpty(),"the last wave brings the Horde Captain");if(!captain.isEmpty())look(c,captain.get(0).getPos().add(5,4,5),captain.get(0).getEyePos());}
        if(wave==3&&w>=460&&w<480)capture(c,"defense-raid-captain.png");
        // Deixa eles lutarem um pouco, depois apressa a onda.
        if(w>=900&&w<920&&!pause)command(c,"kill @e[tag=aetheria_raider]");
        if(w>=1300&&w<1320&&!pause)command(c,"kill @e[tag=aetheria_raider]");
    }

    /** As recompensas, o contrato de defesa entregue, e a missão reportada a Véspera e resgatada. */
    private void handIn(MinecraftClient c,int b){
        if(b==30)capture(c,"defense-victory.png");
        if(b==40){var s=ClientStats.get();
            check(s.level()>level0||s.xp()>xp0,"the defenders earn XP (level "+level0+"->"+s.level()+", xp "+xp0+"->"+s.xp()+")");
            check(count(c,Items.EMERALD)>emeralds0,"and emeralds ("+emeralds0+"->"+count(c,Items.EMERALD)+")");
            int gems=count(c,item("aetheria:ruby"))+count(c,item("aetheria:sapphire"))+count(c,item("aetheria:topaz"));
            check(gems>rubies0+topaz0,"and gems ("+gems+")");
            check(ClientQuests.get().progress().getOrDefault(QUEST+"#0",0)>=1,"the victory counts for \"Cerco noturno\" "+ClientQuests.get().progress().getOrDefault(QUEST+"#0",-1));
            rubiesWin=count(c,item("aetheria:ruby"));
            ClientPlayNetworking.send(new ContractActionPayload("claim","hold_the_gate"));}
        if(b==80){check(count(c,item("aetheria:ruby"))>rubiesWin,"\"Segurar o portão\" handed in for a ruby ("+rubiesWin+"->"+count(c,item("aetheria:ruby"))+")");
            if(vespera!=null)command(c,String.format(Locale.ROOT,"tp @s %.2f %.2f %.2f",vespera.x,vespera.y,vespera.z+2.5));}
        if(b==120){var n=vesperaNpc(c);if(n!=null){c.player.lookAt(net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES,n.getEyePos());c.interactionManager.interactEntity(c.player,n,Hand.MAIN_HAND);}else check(false,"Véspera is still there");}
        if(b==160){var screen=c.currentScreen instanceof DialogueScreen d?d:null;int at=-1;
            if(screen!=null){var choices=screen.dialogue().choices();for(int i=0;i<choices.size();i++)if(choices.get(i).contains("Terminei")&&choices.get(i).contains("Cerco"))at=i;Aetheria.LOGGER.info("[DefenseQA] Véspera's choices {}",choices);}
            check(at>=0,"Véspera hears the report of the night");if(at>=0)screen.action(screen.dialogue().tags().get(at));}
        if(b==190){var screen=c.currentScreen instanceof DialogueScreen d?d:null;rubiesWin=count(c,item("aetheria:ruby"));
            if(screen!=null&&screen.dialogue().tags().contains("quest_claim:"+QUEST)){capture(c,"defense-vespera-report.png");screen.action("quest_claim:"+QUEST);}}
        if(b==230){check(ClientQuests.get().claimed().contains(QUEST),"\"Cerco noturno\" claimed from Véspera");check(count(c,item("aetheria:ruby"))>=rubiesWin+2,"her reward: two rubies and more");c.setScreen(null);next(8);}
    }
}

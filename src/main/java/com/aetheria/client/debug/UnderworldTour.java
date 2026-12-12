package com.aetheria.client.debug;

import com.aetheria.Aetheria;
import com.aetheria.client.ClientQuests;
import com.aetheria.underworld.UnderworldBoss;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;
import java.util.*;

/**
 * Tour de QA (pasta de execução contendo "netherqa-"): habilidades num animal pacífico, o salão de Asfódelo construído no
 * Nether, Perséfone, os três capítulos que despertam Cérbero, Caronte e Hades um a um (golpes vistos, fases, crédito, loot),
 * e depois os dois andarilhos na superfície.
 */
public final class UnderworldTour {
    public static final UnderworldTour INSTANCE=new UnderworldTour();
    private int tick,stage,age,shots;private boolean failed;
    private final Set<Integer> moves=new TreeSet<>();private final Set<String> contacts=new HashSet<>();private int lastMove,maxPhase,hurts;private UnderworldBoss boss;
    private static final String[] BOSSES={"cerberus","charon","hades"};
    private static final String[] QUESTS={"sub_02_cerbero","sub_03_caronte","sub_04_hades"};
    private UnderworldTour(){}
    private static void command(MinecraftClient c,String s){c.getNetworkHandler().sendChatCommand(s);}
    private void capture(MinecraftClient c,String name){c.inGameHud.getChatHud().clear(false);c.getToastManager().clear();ScreenshotRecorder.saveScreenshot(c.runDirectory,name,c.getFramebuffer(),m->Aetheria.LOGGER.info("[UnderworldQA] screenshot {}",m.getString()));}
    private void check(boolean ok,String what){if(ok)Aetheria.LOGGER.info("[UnderworldQA] PASS {}",what);else{Aetheria.LOGGER.error("[UnderworldQA] FAIL {}",what);failed=true;}}
    private void next(){stage++;age=0;}
    private int progress(String quest,int step){return ClientQuests.get().progress().getOrDefault(quest+"#"+step,0);}

    public void tick(MinecraftClient c){
        tick++;age++;
        if(c.player==null||c.world==null)return;
        if(!c.player.isAlive()){if(c.player.deathTime==1){deaths++;Aetheria.LOGGER.warn("[UnderworldQA] player died (stage {} age {})",stage,age);}if(++deadTicks==30){c.player.requestRespawn();c.setScreen(null);respawned=true;}return;}
        deadTicks=0;
        // De volta à luta após uma morte (execuções de balanceamento): a mesma arena, o mesmo equipamento.
        float hp=c.player.getHealth()+c.player.getAbsorptionAmount();if(hp<lastHp-.01F&&c.player.hurtTime>0){float loss=lastHp-hp;maxHit=Math.max(maxHit,loss);lossSum+=loss;lossCount++;
            // F5: once per boss and move, the frame the blow lands on.
            if(boss!=null&&boss.isAlive()&&boss.move()!=0&&contacts.add(boss.bossId()+":"+boss.move()))capture(c,"uw-"+boss.bossId()+"-contact-"+boss.move()+".png");}lastHp=hp;
        // F5: the helm's warned blow (tick 60: the wedge is drawn at 56, the blow at 70); the darkness must be gone by then.
        // The helm is drawn at random (weight 1.3 from phase 2) and can miss a whole fight: once in phase 2, ask for it once.
        if(boss instanceof com.aetheria.underworld.HadesEntity&&boss.isAlive()&&boss.bossPhase()>=2&&contacts.add("helm-asked"))command(c,"tag @e[type=aetheria:hades] add aetheria_qa_helm");
        if(boss instanceof com.aetheria.underworld.HadesEntity&&boss.isAlive()&&boss.move()==com.aetheria.util.UnderworldRules.H_HELM&&boss.moveSeconds(0)>=3F&&contacts.add("helm-warning")){
            var dark=c.player.getStatusEffect(net.minecraft.entity.effect.StatusEffects.DARKNESS);
            Aetheria.LOGGER.info("[UnderworldQA] helm warning darkness={} fade={}",dark!=null,dark==null?0:dark.getFadeFactor(c.player,0));
            capture(c,"uw-hades-helm-warning.png");}
        if(respawned&&c.player.isAlive()){respawned=false;if(stage>=3&&stage<=5)command(c,"aetheria underworld tp");if(stage==6)command(c,"aetheria olympus tp");if(stage==8)command(c,"aetheria tartarus tp");gear(c);}
        if(c.currentScreen instanceof net.minecraft.client.gui.screen.GameMenuScreen||c.currentScreen instanceof com.aetheria.client.CharacterScreen)c.setScreen(null);
        if(tick==20)net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.aetheria.network.CharacterActionPayload("create","warrior","human"));
        if(tick==40){for(String s:List.of("gamemode creative","time set midnight","gamerule doDaylightCycle false","gamerule doMobSpawning false","gamerule sendCommandFeedback false","weather clear","effect give @s night_vision 100000 0 true"))command(c,s);c.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);}
        if(tick<80)return;
        if(tick==80){age=1;if(c.runDirectory.getName().contains("-gallery-"))stage=10;if(c.runDirectory.getName().contains("-cronos-"))stage=8;if(c.runDirectory.getName().contains("-zeus-"))stage=6;}
        switch(stage){
            case 0->abilities(c);
            case 1->hall(c);
            case 2->persefone(c);
            case 3,4,5->fight(c,stage-3);
            case 6->zeus(c);
            case 7->wanderers(c);
            case 8->cronos(c);
            case 9->medusa(c);
            case 10->gallery(c);
            default->{if(age==1){Aetheria.LOGGER.info("[UnderworldQA] COMPLETE failed={} deaths={}",failed,deaths);c.scheduleStop();}}
        }
    }
    /** A regra compartilhada das habilidades: a faixa de fogo do bidente atinge uma vaca (um animal pacífico) por padrão. */
    private void abilities(MinecraftClient c){
        if(age==1){command(c,"tp @s 0.5 -60 0.5 0 0");command(c,"kill @e[type=!player]");}
        if(age==20){command(c,"summon cow 0.5 -60 5.5 {NoAI:1b}");command(c,"item replace entity @s weapon.mainhand with aetheria:hades_bident");command(c,"gamemode survival");command(c,"effect give @s resistance 100000 4 true");}
        if(age==40){c.player.setYaw(0);c.player.setPitch(10);}
        if(age==45)c.interactionManager.interactItem(c.player,Hand.MAIN_HAND);
        if(age==50)capture(c,"uw-bident-cow.png");
        if(age==70){
            var cow=c.world.getEntitiesByClass(net.minecraft.entity.passive.CowEntity.class,c.player.getBoundingBox().expand(12),e->true).stream().findFirst().orElse(null);
            check(cow==null||cow.getHealth()<cow.getMaxHealth(),"ability (bident lane) strikes a peaceful cow: "+(cow==null?"dead":cow.getHealth()+"/"+cow.getMaxHealth()));
            command(c,"gamemode creative");command(c,"kill @e[type=cow]");
            for(String q:List.of("hist_01_despertar","hist_02_mapa_partido","hist_03_selo_memoria","hist_04_selo_cinza"))command(c,"aetheria quest grant "+q);
            // Os capítulos são recebidos pessoalmente de quem os dá: Brasa vem até o local do teste.
            command(c,"aetheria npc spawn brasa");
        }
        if(age==80)command(c,"aetheria quest start sub_01_brasas");
        if(age==95){check(ClientQuests.get().active().contains("sub_01_brasas"),"Brasa's Underworld chapter starts after Cinza");command(c,"execute in minecraft:the_nether run tp @s 0.5 120 0.5");next();}
    }
    /** O salão surge assim que alguém está no Nether; ele é percorrido, medido e fotografado. */
    private void hall(MinecraftClient c){
        if(age%40==0&&age<2400)command(c,"aetheria underworld status");
        if(age%40==20&&age<2400)command(c,"aetheria underworld tp");
        if(age>60&&c.world.getRegistryKey()==net.minecraft.world.World.NETHER&&c.player.getY()>60&&c.player.getY()<70&&c.player.isOnGround()&&!c.world.getBlockState(c.player.getBlockPos().down()).isAir()){
            if(stageHold++==0){command(c,"effect give @s fire_resistance 100000 0 true");}
            if(stageHold==40){c.player.setYaw(180);c.player.setPitch(5);c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);}
            if(stageHold==60)capture(c,"uw-hall-gate.png");
            if(stageHold==61)command(c,"tp @s ~ ~ ~-26");
            if(stageHold==100){c.player.setYaw(180);c.player.setPitch(8);capture(c,"uw-hall-throne.png");}
            if(stageHold==110){
                var hall=com.aetheria.client.ClientQuests.locations().get("aetheria:asphodel");int x=hall==null?c.player.getBlockX():net.minecraft.util.math.MathHelper.floor(hall.x()),y=hall==null?c.player.getBlockY():net.minecraft.util.math.MathHelper.floor(hall.y()),z=hall==null?c.player.getBlockZ():net.minecraft.util.math.MathHelper.floor(hall.z());int air=0;
                for(int dy=1;dy<=6;dy++)if(c.world.getBlockState(new net.minecraft.util.math.BlockPos(x,y+dy-1,z)).isAir())air++;
                check(air>=6,"hall carved: open air above the centre ("+air+"/6)");
                check(c.world.getBlockState(new net.minecraft.util.math.BlockPos(x,y+3,z-21)).isOf(net.minecraft.block.Blocks.POLISHED_BLACKSTONE_STAIRS),"throne seat in place");
                check(progress("sub_01_brasas",0)==1,"REACH_LOCATION at the citadel completes");
                c.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);next();stageHold=0;
            }
        }
        if(age==2400){check(false,"hall built and reached");next();}
    }
    private int stageHold;
    private void persefone(MinecraftClient c){
        var npc=c.world.getEntitiesByClass(com.aetheria.entity.StoryNpcEntity.class,c.player.getBoundingBox().expand(48),n->n.identity().equals("persefone")).stream().findFirst().orElse(null);
        if(age==10&&npc!=null)command(c,"tp @s "+npc.getX()+" "+npc.getY()+" "+(npc.getZ()+2.5));
        if(age==60){check(npc!=null,"Perséfone waits by her garden");if(npc!=null){c.player.lookAt(net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES,npc.getEyePos());}}
        if(age==70&&npc!=null){capture(c,"uw-persefone.png");c.interactionManager.interactEntity(c.player,npc,Hand.MAIN_HAND);}
        if(age==90){c.setScreen(null);check(progress("sub_01_brasas",1)==1,"talking to Perséfone completes the chapter");
            net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.aetheria.network.QuestActionPayload("sub_01_brasas",true));}
        if(age==120){check(ClientQuests.get().claimed().contains("sub_01_brasas"),"chapter 1 claimed at Perséfone ("+c.player.getInventory().count(com.aetheria.underworld.UnderworldContent.OBOL)+" obols)");next();}
    }
    /** Um dos três: iniciado pelo seu capítulo, precisa despertar sozinho, usar seus golpes, passar pelas fases e dar crédito. */
    private void fight(MinecraftClient c,int index){
        String id=BOSSES[index],quest=QUESTS[index];
        if(age==1){command(c,"gamemode creative");command(c,"aetheria underworld tp");moves.clear();lastMove=0;maxPhase=1;hurts=0;boss=null;shots=0;}
        // Cada capítulo é recebido pessoalmente de Perséfone, e então a luta acontece no meio do salão.
        if(age==15){var npc=c.world.getEntitiesByClass(com.aetheria.entity.StoryNpcEntity.class,c.player.getBoundingBox().expand(64),n->n.identity().equals("persefone")).stream().findFirst().orElse(null);
            if(npc!=null)command(c,"tp @s "+npc.getX()+" "+npc.getY()+" "+(npc.getZ()+2));else check(false,"Perséfone near the hall for "+quest);}
        if(age==30)command(c,"aetheria quest start "+quest);
        if(age==40){check(ClientQuests.get().active().contains(quest),quest+" taken from Perséfone");command(c,"aetheria underworld tp");}
        if(age==55){command(c,"tp @s ~ ~ ~-8");command(c,"gamemode survival");gear(c);command(c,"item replace entity @s weapon.mainhand with minecraft:netherite_sword");}
        if(age<60)return;
        if(boss==null||!boss.isAlive()){
            var found=c.world.getEntitiesByClass(UnderworldBoss.class,c.player.getBoundingBox().expand(48),b->b.isAlive()&&b.bossId().equals(id)).stream().findFirst().orElse(null);
            if(found!=null&&boss==null){boss=found;check(true,id+" wakes at its chapter step (after "+age+" ticks)");}
            if(boss==null&&age==400){check(false,id+" wakes at its chapter step");next();return;}
        }
        if(boss==null)return;
        if(boss.isAlive()){
            int m=boss.move();
            if(m!=0&&m!=lastMove){moves.add(m);if(shots<5&&age>60){shots++;capture(c,"uw-"+id+"-move-"+m+"-"+age+".png");}}
            lastMove=m;maxPhase=Math.max(maxPhase,boss.bossPhase());
            if(c.player.hurtTime==9)hurts++;
            // F5: the basalt columns are cover from the thrown bident (UnderworldBoss#exposed). One throw with the first
            // column between Hades and the player, one on the clear line beside it; the health each costs is logged.
            if(index==2&&(age==1000||age==1080)){command(c,"aetheria underworld cover"+(age==1080?" open":""));coverHp=c.player.getHealth();coverHurt=false;}
            if(index==2&&age>1000&&age<1150){
                if(c.player.hurtTime==9)coverHurt=true;
                if(age==1022||age==1102)capture(c,"uw-hades-cover-"+(age==1102?"open":"column")+".png");
                if(age==1050||age==1130)Aetheria.LOGGER.info("[UnderworldQA] cover throw open={} loss={} hurt={} move={}",age==1130,coverHp-c.player.getHealth(),coverHurt,boss.move());
                return;
            }
            c.player.lookAt(net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES,boss.getBoundingBox().getCenter());
            if(age%14==0&&c.player.distanceTo(boss)<4.2)c.interactionManager.attackEntity(c.player,boss);
            if(age%30==0&&c.player.distanceTo(boss)>9)command(c,"tp @s "+boss.getX()+" "+boss.getY()+" "+(boss.getZ()+5));
            if(c.player.getHealth()<8&&age%20==0){command(c,"effect give @s instant_health 1 1 true");rescues++;}
            minHp=Math.min(minHp,c.player.getHealth());
        }
        int fightFor=index==2?1500:900;
        if(age==fightFor){check(moves.size()>=(index==2?4:3),id+" varies its moves "+moves);command(c,"data merge entity @e[type=aetheria:"+id+",limit=1] {Health:"+(index==2?"500":index==0?"260":"220")+".0f}");}
        if(age==fightFor+400)command(c,"data merge entity @e[type=aetheria:"+id+",limit=1] {Health:"+(index==2?"240":index==0?"120":"100")+".0f}");
        if(age>=fightFor+800&&age<fightFor+1200&&boss.isAlive()&&age%12==0)command(c,"damage @e[type=aetheria:"+id+",limit=1] 200 minecraft:player_attack by @s");
        if(age==fightFor+1200||!boss.isAlive()&&age>fightFor+800&&stageHold++==40){
            stageHold=0;
            check(maxPhase>=3,id+" reaches phase 3 ("+maxPhase+")");check(hurts>=1,id+" lands warned blows ("+hurts+")");
            check(!boss.isAlive(),id+" falls");
            check(progress(quest,index==1?1:0)==1,"defeat credited to "+quest);
            var drops=c.world.getEntitiesByClass(ItemEntity.class,c.player.getBoundingBox().expand(24),e->true).stream().map(e->net.minecraft.registry.Registries.ITEM.getId(e.getStack().getItem()).getPath()).toList();
            String loot=switch(id){case "cerberus"->"cerberus_fang";case "charon"->"charon_oar";default->"hades_bident";};
            check(drops.contains(loot),id+" drops "+loot+" "+drops);
            Aetheria.LOGGER.info("[UnderworldQA] {} moves={} phase={} hurts={} minHp={} rescues={} seconds={} maxHit={} meanHit={}",id,moves,maxPhase,hurts,minHp,rescues,age/20,maxHit,lossCount==0?0:lossSum/lossCount);minHp=99;rescues=0;maxHit=0;lossSum=0;lossCount=0;
            capture(c,"uw-"+id+"-defeated.png");
            command(c,"kill @e[type=item]");command(c,"aetheria quest grant "+quest);
            next();
        }
    }
    /** O Templo do Trovão: construído no seu lugar fixo, o capítulo de Nilo recebido pessoalmente, Zeus enfrentado em todas as fases. */
    private void zeus(MinecraftClient c){
        if(age==1){command(c,"gamemode creative");command(c,"execute in minecraft:overworld run tp @s 0.5 -60 0.5");command(c,"aetheria quest grant hist_05_selo_mare");command(c,"aetheria quest grant hist_06_selo_raiz");command(c,"time set noon");}
        if(age==30)command(c,"aetheria npc spawn nilo");
        if(age==45)command(c,"aetheria quest start sky_01_trovao");
        if(age==60){check(ClientQuests.get().active().contains("sky_01_trovao"),"Nilo's Thunder Temple chapter starts after Raiz");moves.clear();lastMove=0;maxPhase=1;hurts=0;boss=null;shots=0;stageHold=0;skyAt=0;fallAt=0;}
        if(age<70)return;
        if(stageHold==0){
            if(age%40==0)command(c,"aetheria olympus gate");
            var temple=ClientQuests.locations().get("aetheria:olympus");
            if(temple!=null&&c.player.squaredDistanceTo(temple.x(),temple.y(),temple.z())<30*30&&c.player.isOnGround()){
                stageHold=age;c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);c.player.setYaw(180);c.player.setPitch(4);
            }
            if(age==2400){check(false,"Thunder Temple built and reached");next();}
            return;
        }
        int a=age-stageHold;
        if(a==30)capture(c,"uw-temple.png");
        if(a==40){check(progress("sky_01_trovao",0)==1,"REACH_LOCATION at the temple completes");c.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);
            command(c,"gamemode survival");gear(c);command(c,"item replace entity @s weapon.mainhand with minecraft:netherite_sword");}
        if(a<60)return;
        // O templo é só a porta: o ouro do altar leva quem o percorre ao topo do Olimpo, na dimensão do céu.
        if(skyAt==0){
            var gate=ClientQuests.locations().get("aetheria:olympus");
            if(!inSky(c)&&gate!=null){
                if(a%60==0)command(c,"tp @s "+gate.x()+" "+gate.y()+" "+(gate.z()-11)+" 180 25");
                if(a%60==15){var gold=net.minecraft.util.math.BlockPos.ofFloored(gate.x(),gate.y()+2,gate.z()-14);
                    c.interactionManager.interactBlock(c.player,Hand.MAIN_HAND,new net.minecraft.util.hit.BlockHitResult(Vec3d.ofCenter(gold),net.minecraft.util.math.Direction.SOUTH,gold,false));}
            }
            if(inSky(c)&&c.player.isOnGround()){skyAt=a;check(c.player.getY()>240,"the gate altar lifts the walker to the summit of Olympus (y="+Math.round(c.player.getY())+", after "+a+" ticks)");
                c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);c.player.setYaw(180);c.player.setPitch(4);}
            if(a==5000){check(false,"the gate altar lifts the walker to Olympus");next();}
            return;
        }
        if(fallAt>0){
            int f=a-fallAt;
            if(f==5)command(c,"execute in aetheria:olympus run tp @s 0.5 -40 0.5");
            if(f==45){check(c.world.getRegistryKey()==net.minecraft.world.World.OVERWORLD&&c.player.hasStatusEffect(net.minecraft.entity.effect.StatusEffects.SLOW_FALLING),"falling off Olympus drops you over the gate with slow falling");command(c,"effect clear @s");command(c,"gamemode creative");next();}
            return;
        }
        if(a-skyAt==20)capture(c,"uw-olympus-temple.png");
        if(a-skyAt==25){c.player.setYaw(0);c.player.setPitch(28);}
        if(a-skyAt==40)capture(c,"uw-olympus-clouds.png");
        // A montanha inteira vista de longe no céu, e depois de volta ao topo para a luta.
        if(a-skyAt==44){command(c,"gamemode spectator");command(c,"tp @s 0.5 180 92.5 180 -14");}
        if(a-skyAt==70)capture(c,"uw-olympus-mountain.png");
        if(a-skyAt==72)command(c,"tp @s 92.5 150 0.5 90 -4");
        if(a-skyAt==96)capture(c,"uw-olympus-flank.png");
        if(a-skyAt==98){command(c,"tp @s 0.5 251 15.5 180 4");command(c,"gamemode survival");}
        if(a-skyAt==104){c.player.setYaw(180);c.player.setPitch(4);c.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);}
        if(a-skyAt<106)return;
        a=a-skyAt;
        if(boss==null){boss=c.world.getEntitiesByClass(UnderworldBoss.class,c.player.getBoundingBox().expand(48),b->b.isAlive()&&b.bossId().equals("zeus")).stream().findFirst().orElse(null);
            if(boss!=null)check(true,"zeus comes down at his chapter step (after "+a+" ticks)");
            if(boss==null&&a==400){check(false,"zeus comes down at his chapter step");next();}
            return;}
        if(boss.isAlive()){
            int m=boss.move();
            if(m!=0&&m!=lastMove){moves.add(m);if(shots<5&&a>100){shots++;capture(c,"uw-zeus-move-"+m+"-"+a+".png");}}
            lastMove=m;maxPhase=Math.max(maxPhase,boss.bossPhase());
            if(c.player.hurtTime==9)hurts++;
            c.player.lookAt(net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES,boss.getBoundingBox().getCenter());
            if(a%14==0&&c.player.distanceTo(boss)<4.2)c.interactionManager.attackEntity(c.player,boss);
            if(a%30==0&&c.player.distanceTo(boss)>12)command(c,"tp @s "+boss.getX()+" "+boss.getY()+" "+(boss.getZ()+6));
            if(c.player.getHealth()<8&&a%20==0){command(c,"effect give @s instant_health 1 1 true");rescues++;}
            minHp=Math.min(minHp,c.player.getHealth());
        }
        if(a==1560){check(moves.size()>=4,"zeus varies his moves "+moves);command(c,"data merge entity @e[type=aetheria:zeus,limit=1] {Health:560.0f}");}
        if(a==1960)command(c,"data merge entity @e[type=aetheria:zeus,limit=1] {Health:260.0f}");
        if(a>=2360&&a<2760&&boss.isAlive()&&a%12==0)command(c,"damage @e[type=aetheria:zeus,limit=1] 300 minecraft:player_attack by @s");
        if(a==2760||!boss.isAlive()&&a>2360&&holdEnd++==40){
            holdEnd=0;
            check(maxPhase>=3,"zeus reaches phase 3 ("+maxPhase+")");check(hurts>=1,"zeus lands warned blows ("+hurts+")");check(!boss.isAlive(),"zeus falls");
            check(progress("sky_01_trovao",1)==1,"defeat credited to sky_01_trovao");
            // Em volta de onde ele caiu (o templo de QA flutua num mundo plano, então os drops podem cair abaixo da plataforma).
            var drops=c.world.getEntitiesByClass(ItemEntity.class,boss.getBoundingBox().expand(20,80,20),e->true).stream().map(e->net.minecraft.registry.Registries.ITEM.getId(e.getStack().getItem()).getPath()).toList();
            check(drops.contains("thunderbolt")&&drops.contains("hermes_sandals"),"zeus drops the thunderbolt and the sandals "+drops);
            Aetheria.LOGGER.info("[UnderworldQA] zeus moves={} phase={} hurts={} minHp={} rescues={} seconds={} maxHit={} meanHit={}",moves,maxPhase,hurts,minHp,rescues,a/20,maxHit,lossCount==0?0:lossSum/lossCount);minHp=99;rescues=0;maxHit=0;lossSum=0;lossCount=0;
            capture(c,"uw-zeus-defeated.png");command(c,"kill @e[type=item]");fallAt=age-stageHold;
        }
    }
    /**
     * O último capítulo: com Hades e Zeus para trás, Perséfone abre o Tártaro; a câmara surge ao sul da cidadela,
     * alcançá-la conclui o primeiro passo, Cronos desperta, usa seus golpes (rebobinar incluído), passa pelas fases, cai,
     * dá crédito e deixa cair a foice e a ampulheta.
     */
    private void cronos(MinecraftClient c){
        if(age==1){command(c,"gamemode creative");for(String q:List.of("hist_04_selo_cinza","hist_05_selo_mare","hist_06_selo_raiz","sub_01_brasas","sub_02_cerbero","sub_03_caronte","sub_04_hades","sky_01_trovao"))command(c,"aetheria quest grant "+q);
            command(c,"execute in minecraft:the_nether run tp @s 0.5 120 0.5");moves.clear();lastMove=0;maxPhase=1;hurts=0;boss=null;shots=0;stageHold=0;holdEnd=0;dropWait=0;}
        // Primeiro a cidadela (uma execução nova "-cronos-" a constrói agora), depois Perséfone, depois o último capítulo dela em pessoa.
        if(stageHold==0){
            if(age%40==0)command(c,"aetheria underworld tp");
            var npc=c.world.getEntitiesByClass(com.aetheria.entity.StoryNpcEntity.class,c.player.getBoundingBox().expand(64),n->n.identity().equals("persefone")).stream().findFirst().orElse(null);
            if(npc!=null&&age>60){command(c,"tp @s "+npc.getX()+" "+npc.getY()+" "+(npc.getZ()+2));stageHold=age;}
            if(age==3000){check(false,"Perséfone waits for the last chapter");next();}
            return;
        }
        int a=age-stageHold;
        if(a==15)command(c,"aetheria quest start sub_05_cronos");
        if(a==30)check(ClientQuests.get().active().contains("sub_05_cronos"),"Perséfone opens the last chapter after Hades and Zeus");
        if(a<40)return;
        // A câmara surge assim que o capítulo é aberto; depois, descer o corredor.
        if(holdEnd==0){
            if(a%40==0)command(c,"aetheria tartarus tp");
            var vault=ClientQuests.locations().get("aetheria:tartarus");
            if(vault!=null&&c.player.squaredDistanceTo(vault.x(),vault.y(),vault.z())<26*26&&c.player.isOnGround()){holdEnd=a;c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);c.player.setYaw(0);c.player.setPitch(6);}
            if(a==3000){check(false,"Tártaro built and reached");next();}
            return;
        }
        int b=a-holdEnd;
        if(b==30)capture(c,"uw-tartarus.png");
        if(b==35)c.player.setYaw(180);
        if(b==45)capture(c,"uw-tartarus-hourglass.png");
        if(b==60){check(progress("sub_05_cronos",0)==1,"reaching the Tártaro completes its first step");c.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);
            command(c,"gamemode survival");gear(c);command(c,"item replace entity @s weapon.mainhand with minecraft:netherite_sword");}
        if(b<80)return;
        if(boss==null){boss=c.world.getEntitiesByClass(UnderworldBoss.class,c.player.getBoundingBox().expand(48),x->x.isAlive()&&x.bossId().equals("cronos")).stream().findFirst().orElse(null);
            if(boss!=null)check(true,"cronos wakes at his chapter step (after "+b+" ticks)");
            if(boss==null&&b==500){check(false,"cronos wakes at his chapter step");next();}
            return;}
        if(boss.isAlive()){
            int m=boss.move();
            if(m!=0&&m!=lastMove){moves.add(m);if(shots<6&&b>100){shots++;capture(c,"uw-cronos-move-"+m+"-"+b+".png");}}
            lastMove=m;maxPhase=Math.max(maxPhase,boss.bossPhase());
            if(c.player.hurtTime==9)hurts++;
            c.player.lookAt(net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES,boss.getBoundingBox().getCenter());
            if(b%14==0&&c.player.distanceTo(boss)<4.6)c.interactionManager.attackEntity(c.player,boss);
            if(b%30==0&&c.player.distanceTo(boss)>10)command(c,"tp @s "+boss.getX()+" "+boss.getY()+" "+(boss.getZ()-5));
            if(c.player.getHealth()<8&&b%20==0){command(c,"effect give @s instant_health 1 1 true");rescues++;}
            minHp=Math.min(minHp,c.player.getHealth());
        }
        // Fase 2 cedo, para o rebobinar e o relógio parado terem sua vez; fase 3 mais tarde, para o mostrador.
        if(b==700)command(c,"data merge entity @e[type=aetheria:cronos,limit=1] {Health:800.0f}");
        if(b==1500){check(moves.size()>=5,"cronos varies his moves "+moves);command(c,"data merge entity @e[type=aetheria:cronos,limit=1] {Health:380.0f}");}
        if(b>=2300&&b<2700&&boss.isAlive()&&b%12==0)command(c,"damage @e[type=aetheria:cronos,limit=1] 300 minecraft:player_attack by @s");
        if(b==2700||!boss.isAlive()&&b>2300&&dropWait++==40){
            check(maxPhase>=3,"cronos reaches phase 3 ("+maxPhase+")");check(hurts>=1,"cronos lands warned blows ("+hurts+")");check(!boss.isAlive(),"cronos falls");
            check(progress("sub_05_cronos",1)==1,"defeat credited to sub_05_cronos");
            var drops=c.world.getEntitiesByClass(ItemEntity.class,boss.getBoundingBox().expand(24),e->true).stream().map(e->net.minecraft.registry.Registries.ITEM.getId(e.getStack().getItem()).getPath()).toList();
            check(drops.contains("cronos_scythe")&&drops.contains("cronos_hourglass"),"cronos drops the scythe and the hourglass "+drops);
            Aetheria.LOGGER.info("[UnderworldQA] cronos moves={} phase={} hurts={} minHp={} rescues={} seconds={} maxHit={} meanHit={}",moves,maxPhase,hurts,minHp,rescues,b/20,maxHit,lossCount==0?0:lossSum/lossCount);minHp=99;rescues=0;maxHit=0;lossSum=0;lossCount=0;
            capture(c,"uw-cronos-defeated.png");command(c,"kill @e[type=item]");next();
        }
    }
    private int dropWait;
    /** Medusa na superfície (o olhar dela precisa transformar em pedra um jogador que a encara), e depois os três itens novos. */
    private void medusa(MinecraftClient c){
        if(age==1){command(c,"gamemode creative");command(c,"execute in minecraft:overworld run tp @s 0.5 -60 0.5");command(c,"time set noon");boss=null;moves.clear();lastMove=0;stoned=false;}
        if(age==60){command(c,"gamemode survival");command(c,"effect clear @s");command(c,"effect give @s resistance 100000 3 true");command(c,"effect give @s regeneration 100000 2 true");command(c,"aetheria wanderer medusa");}
        if(age>=100&&age<300&&boss==null){boss=c.world.getEntitiesByClass(UnderworldBoss.class,c.player.getBoundingBox().expand(64),x->x.bossId().equals("medusa")).stream().findFirst().orElse(null);if(boss!=null)check(true,"medusa comes to the shore");}
        if(age==300&&boss==null)check(false,"medusa comes to the shore");
        if(age>100&&age<1100&&boss!=null&&boss.isAlive()){
            int m=boss.move();if(m!=0&&m!=lastMove){moves.add(m);if(moves.size()<=3)capture(c,"uw-medusa-move-"+m+".png");}lastMove=m;
            // O bot a encara o tempo todo: o olhar precisa pegá-lo.
            c.player.lookAt(net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES,boss.getEyePos());
            var slow=c.player.getStatusEffect(net.minecraft.entity.effect.StatusEffects.SLOWNESS);if(slow!=null&&slow.getAmplifier()>=3)stoned=true;
            if(age%30==0&&c.player.distanceTo(boss)>14)command(c,"tp @s "+boss.getX()+" "+boss.getY()+" "+(boss.getZ()+8));
        }
        if(age==1100){check(moves.size()>=3,"medusa varies her moves "+moves);check(stoned||!moves.contains(com.aetheria.util.UnderworldRules.M_GAZE),"her gaze turns a staring player to stone");
            command(c,"kill @e[type=aetheria:medusa]");command(c,"kill @e[type=!player]");command(c,"effect clear @s");command(c,"gamemode creative");}
        // A ampulheta: esperar cinco segundos aqui, pular para longe, virar a ampulheta: de volta ao ponto de partida.
        if(age==1120){command(c,"tp @s 0.5 -60 0.5 0 0");command(c,"item replace entity @s weapon.mainhand with aetheria:cronos_hourglass");command(c,"gamemode survival");}
        if(age==1240)command(c,"tp @s 30.5 -60 0.5");
        if(age==1260)c.interactionManager.interactItem(c.player,Hand.MAIN_HAND);
        if(age==1275){check(Math.abs(c.player.getX()-.5)<3,"the hourglass takes you back five seconds (x="+Math.round(c.player.getX())+")");
            command(c,"summon cow 0.5 -60 6.5 {NoAI:1b}");command(c,"item replace entity @s weapon.mainhand with aetheria:medusa_head");}
        if(age==1295){c.player.setYaw(0);c.player.setPitch(15);}
        if(age==1300)c.interactionManager.interactItem(c.player,Hand.MAIN_HAND);
        if(age==1320){var cow=c.world.getEntitiesByClass(net.minecraft.entity.passive.CowEntity.class,c.player.getBoundingBox().expand(12),x->true).stream().findFirst().orElse(null);
            check(cow!=null&&cow.getHealth()<cow.getMaxHealth(),"the head of Medusa strikes a cow in front ("+(cow==null?"none":cow.getHealth())+")");
            command(c,"kill @e[type=!player]");command(c,"item replace entity @s weapon.mainhand with aetheria:cronos_scythe");}
        if(age==1330)command(c,"summon cow 0.5 -60 4.5 {NoAI:1b}");
        if(age==1345)c.interactionManager.interactItem(c.player,Hand.MAIN_HAND);
        if(age==1365){var cow=c.world.getEntitiesByClass(net.minecraft.entity.passive.CowEntity.class,c.player.getBoundingBox().expand(12),x->true).stream().findFirst().orElse(null);
            check(cow!=null&&cow.getHealth()<cow.getMaxHealth(),"the rift of the scythe strikes a cow nearby");command(c,"kill @e[type=!player]");command(c,"gamemode creative");next();}
    }
    private boolean stoned;
    private int skyAt,fallAt;
    private static boolean inSky(MinecraftClient c){return c.world!=null&&c.world.getRegistryKey().getValue().toString().equals("aetheria:olympus");}
    private float coverHp;private boolean coverHurt;
    private int holdEnd,rescues,deaths,lossCount;private boolean respawned;private int deadTicks;private float lastHp,maxHit,lossSum;private float minHp=99;
    /** As execuções padrão lutam com Resistência III; as "-armor-" usam netherite com Proteção IV e mantêm só a saturação. */
    private void gear(MinecraftClient c){
        if(c.runDirectory.getName().contains("-armor-")){
            for(String[] a:new String[][]{{"head","helmet"},{"chest","chestplate"},{"legs","leggings"},{"feet","boots"}})
                command(c,"item replace entity @s armor."+a[0]+" with minecraft:netherite_"+a[1]+"[enchantments={levels:{\"minecraft:protection\":4}}]");
            command(c,"effect clear @s");command(c,"effect give @s fire_resistance 100000 0 true");command(c,"give @s minecraft:cooked_beef 32");
        }else{command(c,"effect give @s resistance 100000 3 true");command(c,"effect give @s regeneration 100000 2 true");command(c,"effect give @s saturation 100000 0 true");}
    }
    /** Retratos: cada rig parado à luz do dia, visto de frente na altura dos olhos, para a revisão dos modelos. */
    private static final String[] RIGS={"cronos","medusa","hades","zeus","wendigo","swamp_hag","cerberus","charon","brood_mother","headless_knight","scorpion_king"};
    private void gallery(MinecraftClient c){
        int i=(age-1)/70,a=(age-1)%70;
        if(i==RIGS.length){
            // As páginas do bestiário dos novos chefes, com retrato e dica de luta.
            if(a==5||a==35){var screen=new com.aetheria.client.BestiaryScreen();screen.select(com.aetheria.client.BestiaryScreen.indexOf(a==5?"cronos":"medusa"));c.setScreen(screen);}
            if(a==25)capture(c,"uw-bestiary-cronos.png");
            if(a==55){capture(c,"uw-bestiary-medusa.png");check(com.aetheria.client.BestiaryScreen.indexOf("medusa")>=0&&com.aetheria.client.BestiaryScreen.indexOf("swamp_hag")>=0,"bestiary lists the new bosses");}
            if(a==65)c.setScreen(null);
            return;
        }
        if(i>RIGS.length){next();return;}
        if(age==1){command(c,"gamemode creative");command(c,"time set noon");command(c,"tp @s 0.5 -60 -40.5 0 0");c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);}
        if(a==5){command(c,"kill @e[type=!player]");command(c,"summon aetheria:"+RIGS[i]+" 0.5 -60 -32.5 {NoAI:1b,Rotation:[180f,0f],PersistenceRequired:1b}");}
        boolean tall=RIGS[i].equals("cronos")||RIGS[i].equals("hades")||RIGS[i].equals("zeus")||RIGS[i].equals("wendigo");
        if(a==10)command(c,"tp @s 0.5 -60 "+(tall?-41.5:-38.5)+" 0 "+(tall?"-8":"5"));
        if(a==50)capture(c,"uw-gallery-"+RIGS[i]+".png");
        if(a==60)command(c,"kill @e[type=aetheria:"+RIGS[i]+"]");
    }
    private void wanderers(MinecraftClient c){
        if(age==1){command(c,"gamemode creative");command(c,"execute in minecraft:overworld run tp @s 0.5 -60 0.5");}
        if(age==60){command(c,"gamemode survival");command(c,"aetheria wanderer knight");}
        // Each wanderer is met fresh, as in the world: the bot stands and takes every blow for 28 s, and with armour
        // only (no regeneration) the wear of five fights in a row killed it (netherqa 07/12: 0.7 HP left by the scorpion).
        if(age==60||age==700||age==1300||age==1900||age==2500){command(c,"effect clear @s poison");command(c,"effect clear @s wither");command(c,"effect give @s instant_health 1 4 true");}
        if(age>60&&c.player.getHealth()<8&&age%20==0){command(c,"effect give @s instant_health 1 1 true");rescues++;}
        // Depois do longo teleporte de volta do templo o cliente precisa de um tempo para carregar o cavaleiro: procurá-lo por 10 s.
        if(age==99){boss=null;moves.clear();lastMove=0;}
        if(age>=100&&age<300&&boss==null){boss=c.world.getEntitiesByClass(UnderworldBoss.class,c.player.getBoundingBox().expand(64),b->b.bossId().equals("headless_knight")).stream().findFirst().orElse(null);if(boss!=null)check(true,"the headless knight rides the night");}
        if(age==300&&boss==null)check(false,"the headless knight rides the night");
        if(age>100&&age<700&&boss!=null&&boss.isAlive()){int m=boss.move();if(m!=0&&m!=lastMove){moves.add(m);if(moves.size()<=3)capture(c,"uw-knight-move-"+m+".png");}lastMove=m;c.player.lookAt(net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES,boss.getBoundingBox().getCenter());}
        if(age==700){check(moves.size()>=2,"knight varies its moves "+moves);command(c,"kill @e[type=aetheria:headless_knight]");command(c,"aetheria wanderer brood");}
        if(age==740){var b=c.world.getEntitiesByClass(UnderworldBoss.class,c.player.getBoundingBox().expand(64),x->x.bossId().equals("brood_mother")).stream().findFirst().orElse(null);check(b!=null,"the brood matriarch comes");boss=b;moves.clear();lastMove=0;}
        if(age>740&&age<1300&&boss!=null&&boss.isAlive()){int m=boss.move();if(m!=0&&m!=lastMove){moves.add(m);if(moves.size()<=3)capture(c,"uw-brood-move-"+m+".png");}lastMove=m;c.player.lookAt(net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES,boss.getBoundingBox().getCenter());}
        if(age==1300){check(moves.size()>=2,"matriarch varies its moves "+moves);command(c,"kill @e[type=aetheria:brood_mother]");command(c,"aetheria wanderer scorpion");}
        if(age==1340){var b=c.world.getEntitiesByClass(UnderworldBoss.class,c.player.getBoundingBox().expand(64),x->x.bossId().equals("scorpion_king")).stream().findFirst().orElse(null);check(b!=null,"the scorpion king digs out");boss=b;moves.clear();lastMove=0;}
        if(age>1340&&age<1900&&boss!=null&&boss.isAlive()){int m=boss.move();if(m!=0&&m!=lastMove){moves.add(m);if(moves.size()<=3)capture(c,"uw-scorpion-move-"+m+".png");}lastMove=m;c.player.lookAt(net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES,boss.getBoundingBox().getCenter());}
        if(age==1900){check(moves.size()>=2,"scorpion varies its moves "+moves);command(c,"kill @e[type=aetheria:scorpion_king]");command(c,"aetheria wanderer wendigo");}
        if(age==1940){var b=c.world.getEntitiesByClass(UnderworldBoss.class,c.player.getBoundingBox().expand(64),x->x.bossId().equals("wendigo")).stream().findFirst().orElse(null);check(b!=null,"the wendigo stalks");boss=b;moves.clear();lastMove=0;}
        if(age>1940&&age<2500&&boss!=null&&boss.isAlive()){int m=boss.move();if(m!=0&&m!=lastMove){moves.add(m);if(moves.size()<=3)capture(c,"uw-wendigo-move-"+m+".png");}lastMove=m;c.player.lookAt(net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES,boss.getBoundingBox().getCenter());}
        if(age==2500){check(moves.size()>=2,"wendigo varies its moves "+moves);command(c,"kill @e[type=aetheria:wendigo]");command(c,"aetheria wanderer hag");}
        if(age==2540){var b=c.world.getEntitiesByClass(UnderworldBoss.class,c.player.getBoundingBox().expand(64),x->x.bossId().equals("swamp_hag")).stream().findFirst().orElse(null);check(b!=null,"the swamp hag cackles");boss=b;moves.clear();lastMove=0;}
        if(age>2540&&age<3100&&boss!=null&&boss.isAlive()){int m=boss.move();if(m!=0&&m!=lastMove){moves.add(m);if(moves.size()<=3)capture(c,"uw-hag-move-"+m+".png");}lastMove=m;c.player.lookAt(net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES,boss.getBoundingBox().getCenter());}
        if(age==3100){check(moves.size()>=2,"hag varies its moves "+moves);command(c,"kill @e[type=aetheria:swamp_hag]");next();}
    }
}

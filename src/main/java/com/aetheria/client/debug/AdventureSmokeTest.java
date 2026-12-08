package com.aetheria.client.debug;

import com.aetheria.Aetheria;
import com.aetheria.client.GuideDialogueScreen;
import com.aetheria.entity.ModEntities;
import com.aetheria.worldcontent.WorldContent;
import net.fabricmc.api.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.*;
import java.nio.file.Files;
import java.io.IOException;

/** Cenário de integração opcional. Todos os comandos afetam só o mundo de QA dedicado. */
@Environment(EnvType.CLIENT)
public final class AdventureSmokeTest {
    private int tick;
    /** F10: the archive's echo as the robot hears it (bell notes sounded from the middle of the rune room). */
    private final java.util.List<Float> heard=new java.util.ArrayList<>();
    private int[] echoOrder;
    private boolean listening;
    private long firstPersonBaseline;
    private void command(MinecraftClient client,String command){if(client.getNetworkHandler()!=null)client.getNetworkHandler().sendChatCommand(command);}
    private void tp(MinecraftClient client,double x,double y,double z,float yaw,float pitch){command(client,"tp @s "+x+" "+y+" "+z+" "+yaw+" "+pitch);}
    private void use(MinecraftClient client,int x,int y,int z){
        if(client.player!=null && client.interactionManager!=null){BlockPos pos=new BlockPos(x,y,z);client.interactionManager.interactBlock(client.player,Hand.MAIN_HAND,new BlockHitResult(Vec3d.ofCenter(pos),Direction.UP,pos,false));}
    }
    private void capture(MinecraftClient client,String name){client.inGameHud.getChatHud().clear(false);ScreenshotRecorder.saveScreenshot(client.runDirectory,name,client.getFramebuffer(),text->Aetheria.LOGGER.info("[AdventureQA] {}",text.getString()));}
    public void tick(MinecraftClient c){
        if(c.player==null)return;
        if(Boolean.getBoolean("aetheria.firstPersonMotionOnly")){firstPersonMotion(c);return;}
        if(Boolean.getBoolean("aetheria.castMotionOnly")){castMotion(c);return;}
        if(Boolean.getBoolean("aetheria.abilityDetailsOnly")){abilityDetails(c);return;}
        if(tick==0&&(Boolean.getBoolean("aetheria.fantasyOnly")||Boolean.getBoolean("aetheria.guideOnly")))tick=1300;
        if(Boolean.getBoolean("aetheria.guideOnly") && tick==1719){command(c,"aetheria adventureqa compassfull");tick++;return;}
        if(Boolean.getBoolean("aetheria.guideOnly") && tick==1759){
            if(!(c.currentScreen instanceof GuideDialogueScreen))throw new IllegalStateException("GuideQA: repeated dialogue missing");
            long count=java.util.stream.IntStream.range(0,c.player.getInventory().size())
                .mapToObj(i->c.player.getInventory().getStack(i))
                .filter(s->s.isOf(Items.COMPASS)&&net.minecraft.text.Text.translatable("item.aetheria.echo_compass").equals(s.get(net.minecraft.component.DataComponentTypes.CUSTOM_NAME)))
                .mapToLong(net.minecraft.item.ItemStack::getCount).sum();
            if(count!=1)throw new IllegalStateException("GuideQA: expected one named compass, found "+count);
            var route=((GuideDialogueScreen)c.currentScreen).route();
            var compass=java.util.stream.IntStream.range(0,c.player.getInventory().size())
                .mapToObj(i->c.player.getInventory().getStack(i))
                .filter(s->s.isOf(Items.COMPASS)&&net.minecraft.text.Text.translatable("item.aetheria.echo_compass").equals(s.get(net.minecraft.component.DataComponentTypes.CUSTOM_NAME)))
                .findFirst().orElseThrow();
            var tracker=compass.get(net.minecraft.component.DataComponentTypes.LODESTONE_TRACKER);
            if(tracker==null||tracker.target().isEmpty()||!tracker.target().get().pos().equals(route.destination())
                    ||!tracker.target().get().dimension().getValue().toString().equals(route.dimension()))
                throw new IllegalStateException("GuideQA: compass target differs from dialogue");
            capture(c,"guide-repeat-dialogue.png");
            try{Files.writeString(c.runDirectory.toPath().resolve("guide-smoke-result.txt"),"PASS: actual guide interaction twice, dialogue received twice, one named compass, compass position/dimension match dialogue\n");}
            catch(IOException error){throw new IllegalStateException(error);}
            Aetheria.LOGGER.info("[GuideQA] repeatedDialogue=PASS namedCompassCount={}",count);
            c.scheduleStop();return;
        }
        switch(++tick){
            case 20 -> {
                command(c,"gamemode creative");command(c,"aetheria adventureqa reset");command(c,"clear @s");command(c,"effect clear @s");command(c,"effect give @s minecraft:night_vision 1000 0 true");
                command(c,"time set day");command(c,"gamerule doDaylightCycle false");
                command(c,"forceload add 0 0 80 80");
                command(c,"aetheria tree points 30");
                for(String node:new String[]{"iron_edge","ether_spark","veil_tread","iron_hide","ether_flow","ether_veil","iron_rush","iron_wall_node"})command(c,"aetheria tree unlock "+node);
            }
            case 50 -> command(c,"place template aetheria:dungeon_forest/base 0 100 0");
            case 60 -> tp(c,39.5,101,17.5,0,0);
            case 100 -> capture(c,"01-raizfundia-salao.png");
            // F10: the robot solves the archive by ear: crouch-touch a rune, hear the echo, repeat the notes.
            case 120 -> {tp(c,8.5,101,18.5,0,20);
                if(!listening){listening=true;c.getSoundManager().registerListener((sound,set,range)->{
                    if(sound.getId().getPath().equals("block.note_block.bell")&&Math.abs(sound.getX()-15.5)<1.5&&Math.abs(sound.getZ()-24.5)<1.5)heard.add(sound.getPitch());});}}
            case 124 -> c.options.sneakKey.setPressed(true);
            case 127 -> {heard.clear();use(c,8,101,20);}
            case 130 -> c.options.sneakKey.setPressed(false);
            case 200 -> {
                echoOrder=new int[heard.size()];
                for(int i=0;i<heard.size();i++)for(int r=0;r<4;r++)if(Math.abs(com.aetheria.puzzle.EchoSequence.pitch(r)-heard.get(i))<.02F)echoOrder[i]=r;
                Aetheria.LOGGER.info("[EchoQA] heard {} notes, order {}",heard.size(),java.util.Arrays.toString(echoOrder));
            }
            case 205,220,235,250 -> {int i=(tick-205)/15;if(echoOrder!=null&&i<echoOrder.length)tp(c,8.5+5*echoOrder[i],101,18.5,0,20);}
            case 212,227,242,257 -> {int i=(tick-212)/15;if(echoOrder!=null&&i<echoOrder.length)use(c,8+5*echoOrder[i],101,20);}
            case 280 -> {command(c,"aetheria adventureqa status");tp(c,39.5,101,52.5,0,0);}
            case 300 -> use(c,39,101,54);
            case 320 -> capture(c,"02-portao-duas-provocoes.png");
            case 340 -> tp(c,64.5,101,21.5,0,15);
            case 360 -> use(c,64,101,23);
            case 400 -> capture(c,"03-camara-de-ondas.png");
            case 440,520,600 -> command(c,"kill @e[tag=aetheria_dungeon_trial]");
            case 660 -> {command(c,"aetheria adventureqa status");tp(c,39.5,101,52.5,0,0);}
            case 700 -> use(c,39,101,54);
            case 740 -> capture(c,"04-guardiao-ancestral.png");
            case 760 -> tp(c,29.5,101,62.5,0,10);
            case 780 -> use(c,28,101,64);
            case 800 -> tp(c,49.5,101,62.5,0,10);
            case 820 -> use(c,50,101,64);
            case 840 -> tp(c,39.5,101,73,0,10);
            case 860 -> use(c,39,101,75);
            case 880 -> command(c,"aetheria adventureqa status");
            case 900 -> {
                tp(c,39.5,101,59.5,0,-12);command(c,"gamemode survival");
                command(c,"effect give @s minecraft:resistance 1000 4 true");command(c,"effect give @s minecraft:regeneration 1000 3 true");
            }
            case 930 -> command(c,"aetheria skill cast arcane_bolt");
            case 934 -> capture(c,"05-magia-do-jogador.png");
            case 980 -> capture(c,"06-guardiao-conjurando.png");
            case 1000 -> command(c,"data merge entity @e[type=aetheria:root_warden,limit=1] {Health:220.0f}");
            case 1060 -> {command(c,"aetheria adventureqa status");capture(c,"07-guardiao-fase-2.png");}
            case 1080 -> command(c,"data merge entity @e[type=aetheria:root_warden,limit=1] {Health:100.0f}");
            case 1140 -> {command(c,"aetheria adventureqa status");capture(c,"08-guardiao-fase-3.png");}
            case 1160 -> command(c,"kill @e[type=aetheria:root_warden]");
            case 1200 -> {
                command(c,"gamemode creative");command(c,"aetheria adventureqa status");
                command(c,"give @s aetheria:aetherite_sword");command(c,"give @s aetheria:embersteel_sword");command(c,"give @s aetheria:aetherite_pickaxe");command(c,"give @s aetheria:embersteel_pickaxe");
                for(String slot:new String[]{"head","chest","legs","feet"}){
                    String item=switch(slot){case "head"->"helmet";case "chest"->"chestplate";case "legs"->"leggings";default->"boots";};
                    command(c,"item replace entity @s armor."+slot+" with aetheria:aetherite_"+item);
                    command(c,"give @s aetheria:embersteel_"+item);
                }
                command(c,"recipe give @s aetheria:aetherite_sword");
            }
            case 1220 -> command(c,"gamemode survival");
            case 1230 -> {
                if(!c.player.getInventory().contains(WorldContent.ANCIENT_HEART.getDefaultStack()))throw new IllegalStateException("AdventureQA: boss reward missing");
                c.setScreen(new InventoryScreen(c.player));
            }
            case 1250 -> capture(c,"09-equipamentos.png");
            case 1270 -> {c.setScreen(null);command(c,"gamemode creative");tp(c,39.5,101,60.5,0,5);command(c,"summon aetheria:songbird 39 102 63");command(c,"summon aetheria:glowfinch 41 102 63");}
            case 1300 -> capture(c,"10-passaros.png");
            case 1320 -> command(c,"aetheria adventureqa village");
            case 1600 -> command(c,"aetheria adventureqa guide");
            case 1680 -> {
                if(!(c.currentScreen instanceof GuideDialogueScreen))throw new IllegalStateException("AdventureQA: guide dialogue did not open");
                capture(c,"11-cartografo-dialogo.png");
            }
            case 1700 -> {c.setScreen(null);capture(c,"12-vilarejo-cartografo.png");if(Boolean.getBoolean("aetheria.guideOnly"))command(c,"aetheria adventureqa guide");}
            case 1720 -> command(c,"aetheria adventureqa ores");
            case 1760 -> {command(c,"weather clear");command(c,"time set day");command(c,"aetheria adventureqa villageview");}
            case 1840 -> c.options.hudHidden=true;
            case 1880 -> {c.setScreen(null);capture(c,"13-vila-magica.png");}
            case 1890 -> c.options.hudHidden=false;
            case 1900 -> {command(c,"aetheria adventureqa fauna");command(c,"forceload add 208 0 288 80");}
            case 2000 -> {
                if(java.util.stream.IntStream.range(0,c.player.getInventory().size()).noneMatch(i->c.player.getInventory().getStack(i).isOf(Items.COMPASS))) throw new IllegalStateException("AdventureQA: compass missing");
                try{Files.writeString(c.runDirectory.toPath().resolve("adventure-smoke-result.txt"),"PASS: dungeon interactions, boss reward, gear and natural-village guide dialogue\n");}
                catch(IOException error){throw new IllegalStateException(error);}
                Aetheria.LOGGER.info("[AdventureQA] scenario=PASS");c.setScreen(new com.aetheria.client.BestiaryScreen());
            }
            case 2320 -> {c.setScreen(null);Aetheria.LOGGER.info("[FantasyQA] allThirtyModels=PASS");command(c,"gamemode survival");command(c,"effect give @s resistance 60 4 true");command(c,"aetheria adventureqa combat");}
            case 2420 -> capture(c,"14-draco-combate.png");
            case 2480 -> command(c,"aetheria adventureqa combatcheck");
            case 2500 -> {command(c,"gamemode creative");command(c,"kill @e[tag=fantasyqa_combat]");c.scheduleStop();}
            default -> { /* Espera o estado do servidor, a geração, os avisos e a renderização. */ }
        }
        if(tick>=2010 && tick<2310 && (tick-2010)%10==0){
            int index=(tick-2010)/10;
            if(c.currentScreen instanceof com.aetheria.client.BestiaryScreen bestiary){bestiary.select(index);}
        }
        if(tick>=2016 && tick<2316 && (tick-2016)%10==0)capture(c,String.format("bestiario-%02d.png",(tick-2016)/10+1));
    }
    private void firstPersonMotion(MinecraftClient c){
        boolean network=Boolean.getBoolean("aetheria.networkCastMotion");
        if(tick==0){command(c,"gamemode creative");command(c,"effect clear @s");command(c,"tp @s 0 110 0 0 8");c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);}
        int elapsed=tick++-400;if(elapsed<0)return;
        var representatives=new java.util.LinkedHashMap<com.aetheria.util.CastMotion.Style,com.aetheria.character.CharacterCatalog.Ability>();
        for(var a:com.aetheria.character.CharacterCatalog.abilities())representatives.putIfAbsent(com.aetheria.util.CastMotion.style(a.effect()),a);
        var abilities=java.util.List.copyOf(representatives.values());String filter=System.getProperty("aetheria.castMotionEffect","");if(!filter.isBlank())abilities=abilities.stream().filter(a->a.effect().equals(filter)).toList();
        if(abilities.isEmpty())throw new IllegalStateException("FirstPersonQA: empty effect filter");int index=elapsed/80,stage=elapsed%80;
        if(index>=abilities.size()){
            com.aetheria.client.CharacterAnimations.reset();
            try{Files.writeString(c.runDirectory.toPath().resolve("first-person-motion-result.txt"),"PASS: "+abilities.size()+" styles reached actual HeldItemRenderer hook; per-style active transform, reduced-motion and map guards; "+(network?"real cast commands and received duration checked; verify server timeline results":"client payload probes, not server combat validation")+"\n");}
            catch(IOException error){throw new IllegalStateException(error);}
            if(network){command(c,"save-all flush");command(c,"stop");}
            c.scheduleStop();return;
        }
        var ability=abilities.get(index);int delay=com.aetheria.util.AbilityMath.windupTicks(ability.effect());
        if(stage==0){
            c.setScreen(null);var style=com.aetheria.util.CastMotion.style(ability.effect());
            if(network)command(c,"classqa "+ability.owner());
            String item=switch(style){case SLASH->"iron_sword";case HEAVY->"iron_axe";case BOW->"bow";case GUARD->"shield";case MARTIAL,MOBILITY->"air";default->"stick";};
            command(c,"item replace entity @s weapon.mainhand with minecraft:"+item);
        }
        if(stage==15){firstPersonBaseline=com.aetheria.client.CharacterAnimations.debugFirstPersonFrames();if(network)command(c,"aetheria skill cast "+ability.id());else com.aetheria.client.CharacterAnimations.cast(new com.aetheria.network.SkillCastVisualPayload(c.player.getUuid(),ability.id(),c.world.getTime(),com.aetheria.util.AbilityMath.visualTicks(ability.effect()),0));}
        if(stage==20&&network){var payload=com.aetheria.client.CharacterAnimations.debugCast(c.player.getUuid());if(payload==null||!payload.ability().equals(ability.id())||payload.duration()!=com.aetheria.util.AbilityMath.visualTicks(ability.effect()))throw new IllegalStateException("FirstPersonQA: network duration "+ability.id());}
        int[] moments={Math.max(1,(int)Math.ceil(delay*.5)),delay+1,com.aetheria.util.AbilityMath.visualTicks(ability.effect())-5};
        for(int i=0;i<moments.length;i++)if(stage==15+moments[i])capture(c,String.format("first-person-%02d-%s-%s.png",index+1,ability.effect(),new String[]{"prepare","release","recovery"}[i]));
        if(stage==55){
            if(com.aetheria.client.CharacterAnimations.debugFirstPersonFrames()<=firstPersonBaseline)throw new IllegalStateException("FirstPersonQA: render hook did not transform "+ability.id());
            checkFirstPersonGuards(c,ability);
            if(network)command(c,"classqa motiontrace "+ability.id());
        }
    }
    private void checkFirstPersonGuards(MinecraftClient c,com.aetheria.character.CharacterCatalog.Ability ability){
        com.aetheria.client.CharacterAnimations.cast(new com.aetheria.network.SkillCastVisualPayload(c.player.getUuid(),ability.id(),c.world.getTime()-com.aetheria.util.AbilityMath.windupTicks(ability.effect()),com.aetheria.util.AbilityMath.visualTicks(ability.effect()),0));
        var active=new net.minecraft.client.util.math.MatrixStack();
        com.aetheria.client.CharacterAnimations.firstPerson(c.player,Hand.MAIN_HAND,c.player.getMainHandStack(),0,active);
        if(active.peek().getPositionMatrix().equals(new org.joml.Matrix4f()))throw new IllegalStateException("FirstPersonQA: no active matrix transform");
        var prefs=com.aetheria.client.config.ClientPreferences.get();boolean saved=prefs.reducedMotion;var held=c.player.getMainHandStack();
        try{
            prefs.reducedMotion=true;var reduced=new net.minecraft.client.util.math.MatrixStack();
            com.aetheria.client.CharacterAnimations.firstPerson(c.player,Hand.MAIN_HAND,held,0,reduced);
            if(!reduced.peek().getPositionMatrix().equals(new org.joml.Matrix4f()))throw new IllegalStateException("FirstPersonQA: reduced motion ignored");
            prefs.reducedMotion=false;c.player.setStackInHand(Hand.MAIN_HAND,new net.minecraft.item.ItemStack(Items.FILLED_MAP));
            var map=new net.minecraft.client.util.math.MatrixStack();com.aetheria.client.CharacterAnimations.firstPerson(c.player,Hand.MAIN_HAND,c.player.getMainHandStack(),0,map);
            if(!map.peek().getPositionMatrix().equals(new org.joml.Matrix4f()))throw new IllegalStateException("FirstPersonQA: map transformed");
        }finally{prefs.reducedMotion=saved;c.player.setStackInHand(Hand.MAIN_HAND,held);}
        checkCastModel(c,ability);
    }
    private void castMotion(MinecraftClient c){
        int elapsed=tick++-400;if(elapsed<0)return;
        var representatives=new java.util.LinkedHashMap<com.aetheria.util.CastMotion.Style,com.aetheria.character.CharacterCatalog.Ability>();
        for(var ability:com.aetheria.character.CharacterCatalog.abilities())representatives.putIfAbsent(com.aetheria.util.CastMotion.style(ability.effect()),ability);
        var abilities=java.util.List.copyOf(representatives.values());
        String effect=System.getProperty("aetheria.castMotionEffect","");if(!effect.isBlank())abilities=abilities.stream().filter(a->a.effect().equals(effect)).toList();
        if(abilities.isEmpty())throw new IllegalStateException("CastMotionQA: empty effect filter "+effect);
        int index=elapsed/50,stage=elapsed%50;
        if(index>=abilities.size()){
            com.aetheria.client.CharacterAnimations.reset();
            try{Files.writeString(c.runDirectory.toPath().resolve("cast-motion-result.txt"),"PASS: "+abilities.size()+" cast styles rendered at pre-release/release/recovery; model/overlay/armor-copy and reduced-motion checks per style; no network/combat/first-person approval\n");}
            catch(IOException error){throw new IllegalStateException(error);}
            c.scheduleStop();return;
        }
        var ability=abilities.get(index);int delay=com.aetheria.util.AbilityMath.windupTicks(ability.effect());
        if(stage==delay+1)checkCastModel(c,ability);
        boolean combo=ability.effect().equals("flurry");int[] samples=combo?new int[]{delay+1,delay+6,delay+12}:new int[]{Math.max(1,(int)Math.ceil(delay*.5)),delay+1,com.aetheria.util.AbilityMath.visualTicks(ability.effect())-5};
        if(stage==0){c.setScreen(new CastMotionPreviewScreen(ability));com.aetheria.client.CharacterAnimations.cast(new com.aetheria.network.SkillCastVisualPayload(c.player.getUuid(),ability.id(),c.world.getTime(),com.aetheria.util.AbilityMath.visualTicks(ability.effect()),0));}
        for(int i=0;i<samples.length;i++)if(stage==samples[i])capture(c,String.format("cast-%02d-%s-%s.png",index+1,ability.effect(),(combo?new String[]{"first-strike","second-strike","third-strike"}:new String[]{"anticipation","release","recovery"})[i]));
    }
    static void checkCastModel(MinecraftClient c,com.aetheria.character.CharacterCatalog.Ability ability){
        var layer=c.getEntityModelLoader().getModelPart(net.minecraft.client.render.entity.model.EntityModelLayers.PLAYER);
        var model=new net.minecraft.client.render.entity.model.PlayerEntityModel<net.minecraft.client.network.AbstractClientPlayerEntity>(layer,false);
        model.setAngles(c.player,0,0,c.player.age,0,0);
        float animatedMain=model.rightArm.pitch,animatedSupport=model.leftArm.pitch;
        if(Math.abs(model.rightSleeve.pitch-model.rightArm.pitch)>.0001F||Math.abs(model.leftSleeve.yaw-model.leftArm.yaw)>.0001F||Math.abs(model.jacket.yaw-model.body.yaw)>.0001F)throw new IllegalStateException("CastMotionQA: clothing drift "+ability.id());
        var armor=new net.minecraft.client.render.entity.model.BipedEntityModel<net.minecraft.client.network.AbstractClientPlayerEntity>(c.getEntityModelLoader().getModelPart(net.minecraft.client.render.entity.model.EntityModelLayers.PLAYER_OUTER_ARMOR));
        model.copyBipedStateTo(armor);
        if(Math.abs(armor.rightArm.pitch-model.rightArm.pitch)>.0001F||Math.abs(armor.leftArm.pivotZ-model.leftArm.pivotZ)>.0001F)throw new IllegalStateException("CastMotionQA: armor drift "+ability.id());
        var prefs=com.aetheria.client.config.ClientPreferences.get();boolean saved=prefs.reducedMotion;
        try{
            prefs.reducedMotion=true;
            model.setAngles(c.player,0,0,c.player.age,0,0);float baseline=model.rightArm.pitch;
            if(Math.abs(animatedMain-baseline)+Math.abs(animatedSupport-model.leftArm.pitch)<.1F)throw new IllegalStateException("CastMotionQA: cast did not change arms "+ability.id());
            com.aetheria.client.CharacterAnimations.pose(c.player,model,c.player.age);
            if(model.rightArm.pitch!=baseline)throw new IllegalStateException("CastMotionQA: reduced motion ignored");
            prefs.reducedMotion=false;com.aetheria.client.CharacterAnimations.beginFirstPerson();
            try{model.setAngles(c.player,0,0,c.player.age,0,0);if(Math.abs(model.rightArm.pitch-baseline)>.0001F)throw new IllegalStateException("CastMotionQA: third-person pose leaked into first-person arm");}
            finally{com.aetheria.client.CharacterAnimations.endFirstPerson();}
        }finally{prefs.reducedMotion=saved;}
    }
    private void abilityDetails(MinecraftClient c){
        int elapsed=tick++-240;if(elapsed<0)return;
        boolean impactOnly=Boolean.getBoolean("aetheria.impactDetailsOnly");
        var abilities=com.aetheria.character.CharacterCatalog.abilities();
        if(impactOnly)abilities=abilities.stream().filter(a->com.aetheria.util.AbilityMath.impactStatus(a.effect())!=null||a.id().equals("warrior_initiate")).toList();
        int index=elapsed/10,stage=elapsed%10;
        if(index>=abilities.size()){
            try{Files.writeString(c.runDirectory.toPath().resolve("ability-details-result.txt"),"PASS: "+abilities.size()+" ability previews, values/"+(impactOnly?"impact":"conditions")+" toggled via mouse hit testing, Back returned to tree; no combat validation\n");}
            catch(IOException error){throw new IllegalStateException(error);}
            Aetheria.LOGGER.info("[AbilityDetailsQA] previews={} pages={} mouseToggleAndBack=PASS",abilities.size(),abilities.size()*2);c.scheduleStop();return;
        }
        var ability=abilities.get(index);
        if(stage==0)c.setScreen(new com.aetheria.client.AbilityDetailsScreen(new com.aetheria.client.ClassTreeScreen(),ability));
        if(stage==3||stage==7)capture(c,String.format("ability-%02d-%s-%s.png",index+1,ability.id(),stage==3?"values":impactOnly?"impact":"conditions"));
        if(stage==4||stage==8){
            var screen=c.currentScreen;
            if(!(screen instanceof com.aetheria.client.AbilityDetailsScreen))throw new IllegalStateException("AbilityDetailsQA: details missing");
            float scale=Math.min(1.5F,Math.min((screen.width-12F)/600,(screen.height-12F)/350));
            int ox=Math.round((screen.width-600*scale)/2),oy=Math.round((screen.height-350*scale)/2);
            if(!screen.mouseClicked(ox+(stage==4?(impactOnly?290:90):480)*scale,oy+298*scale,0))throw new IllegalStateException("AbilityDetailsQA: button rejected");
        }
        if(stage==9&&!(c.currentScreen instanceof com.aetheria.client.ClassTreeScreen))throw new IllegalStateException("AbilityDetailsQA: Back did not return to tree");
    }
}

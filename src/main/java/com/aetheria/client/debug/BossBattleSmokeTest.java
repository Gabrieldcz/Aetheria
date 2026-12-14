package com.aetheria.client.debug;

import com.aetheria.Aetheria;
import com.aetheria.client.*;
import com.aetheria.expansion.RealmBossEntity;
import com.aetheria.util.BossEncounterRules;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.util.Hand;
import net.minecraft.util.math.*;
import java.util.*;

/** Combate opcional num cliente real de sobrevivência. Sem editar vida nem usar /damage durante a luta. */
public final class BossBattleSmokeTest {
    private final boolean skillsOnly=Boolean.getBoolean("aetheria.bossQaSkillsOnly");
    private int lostWait;
    private final boolean controls=Boolean.getBoolean("aetheria.bossQaControls");
    private int tick,stage,fightTick,wait,lastAttack,round=1;
    private float minimumHp; private long fightStart;
    private boolean eating; private int appleCount,eatRecovery,stalled; private float lastBossHp; private String rotationSample="";
    private float lastHealth,damage;
    private long musicStart;
    private final Set<Integer> phases=new TreeSet<>(),attacks=new TreeSet<>(),pictures=new HashSet<>();
    private RealmBossEntity boss;
    private final AtlantisSmokeTest atlantis=new AtlantisSmokeTest();
    private boolean storyMode,finalStory;
    private int capturedPhase,phaseCaptureDelay;
    public void startFinalStory(MinecraftClient c){finalStory=true;startStory(c,false);}
    private int observedPhase(){return finalStory?com.aetheria.util.FinalEncounterRules.phase(boss.getHealth(),boss.getMaxHealth()):BossEncounterRules.phase(boss.getHealth(),boss.getMaxHealth());}
    private String storyResult;
    private boolean hasApple(net.minecraft.item.ItemStack stack){return stack.isOf(net.minecraft.item.Items.GOLDEN_APPLE)||storyMode&&stack.isOf(net.minecraft.item.Items.ENCHANTED_GOLDEN_APPLE);}
    public void startStory(MinecraftClient c,boolean fire){storyMode=true;stage=fire?2:1;start(c);}
    public String storyFight(MinecraftClient c){if(storyResult==null)fight(c);return storyResult;}
    private void command(MinecraftClient c,String s){c.getNetworkHandler().sendChatCommand(s);}
    private void capture(MinecraftClient c,String name){c.inGameHud.getChatHud().clear(false);c.getToastManager().clear();ScreenshotRecorder.saveScreenshot(c.runDirectory,"round-"+round+"-"+name,c.getFramebuffer(),m->Aetheria.LOGGER.info("[BossQA] screenshot {}",m.getString()));}
    private void releaseKeys(MinecraftClient c){c.options.forwardKey.setPressed(false);c.options.backKey.setPressed(false);c.options.leftKey.setPressed(false);c.options.rightKey.setPressed(false);c.options.jumpKey.setPressed(false);c.options.useKey.setPressed(false);c.options.sprintKey.setPressed(false);}
    public void tick(MinecraftClient c){
        if(c.player==null||c.world==null||c.getNetworkHandler()==null)return;
        if(!c.runDirectory.getName().startsWith("run-boss-"))throw new IllegalStateException("Boss QA requires fresh dedicated profile");
        tick++;if(c.runDirectory.getName().contains("netherqa-")){UnderworldTour.INSTANCE.tick(c);return;}if(c.runDirectory.getName().contains("lairqa-")){LairTour.INSTANCE.tick(c);return;}if(c.runDirectory.getName().contains("defense-")){DefenseTour.INSTANCE.tick(c);return;}if(c.runDirectory.getName().contains("terrain-")){terrain(c);return;}if(c.runDirectory.getName().contains("flyers-")){flyers(c);return;}if(c.runDirectory.getName().contains("audit-")){audit(c);return;}if(c.runDirectory.getName().contains("qol-")){qol(c);return;}if(c.runDirectory.getName().contains("packs-")){packs(c);return;}if(c.runDirectory.getName().contains("trees-")){trees(c);return;}if(c.runDirectory.getName().contains("bigfoes-")){bigFoes(c);return;}if(c.runDirectory.getName().contains("classes-")){classes(c);return;}if(c.runDirectory.getName().contains("atlantis-")){atlantis.tick(c);return;}if(c.runDirectory.getName().contains("ocean-")){OceanTour.INSTANCE.tick(c);return;}if(c.runDirectory.getName().contains("perf-")){perf(c);return;}if(c.runDirectory.getName().contains("capital-")){capital(c);return;}if(c.runDirectory.getName().contains("gear-")){gear(c);return;}if(c.runDirectory.getName().contains("abyss-")){abyss(c);return;}if(c.runDirectory.getName().contains("quarters-")){quarters(c);return;}if(c.runDirectory.getName().contains("streets-")){streets(c);return;}if(c.runDirectory.getName().contains("cryptsurvey-")){cryptSurvey(c);return;}if(c.runDirectory.getName().contains("dragonlands-")){dragonLands(c);return;}if(c.runDirectory.getName().contains("citybell-")){cityBell(c);return;}if(c.runDirectory.getName().contains("allcities-")){allCities(c);return;}if(c.runDirectory.getName().contains("citylife-")){cityLife(c);return;}if(c.runDirectory.getName().contains("citycrypts-")){cityCrypts(c);return;}if(c.runDirectory.getName().contains("crypts-")){crypts(c);return;}if(c.runDirectory.getName().contains("polish-")){polishTour(c);return;}if(c.runDirectory.getName().contains("seal-guardians-")){sealGuardians(c);return;}if(c.runDirectory.getName().contains("lockon-")){lockOn(c);return;}if(c.runDirectory.getName().contains("rpg-")){rpg(c);return;}if(c.runDirectory.getName().contains("endfinal-")){endFinal(c);return;}if(c.runDirectory.getName().contains("uitheme-")){uiTheme(c);return;}if(c.runDirectory.getName().contains("worldtour-")){worldTour(c);return;}if(c.runDirectory.getName().contains("compounds-")){compounds(c);return;}if(c.runDirectory.getName().contains("natural-")){natural(c);return;}if(c.runDirectory.getName().contains("behavior-")){behavior(c);return;}if(c.runDirectory.getName().contains("mounts-")){mounts(c);return;}if(c.runDirectory.getName().contains("wild-")){wild(c);return;}if(c.runDirectory.getName().contains("dragons-")){dragons(c);return;}if(c.runDirectory.getName().contains("labyrinth-")){labyrinth(c);return;}if(c.runDirectory.getName().contains("lairs-")){lairs(c);return;}if(c.runDirectory.getName().contains("biomes-")){biomes(c);return;}if(c.runDirectory.getName().contains("final-direct-")){directFinal(c);return;}if(c.runDirectory.getName().contains("final-preview-")){finalPreview(c);return;}c.inGameHud.getChatHud().clear(false);c.getToastManager().clear();
        if(c.currentScreen instanceof net.minecraft.client.gui.screen.GameMenuScreen||c.currentScreen instanceof com.aetheria.client.CharacterScreen||c.currentScreen instanceof com.aetheria.client.ClassTreeScreen)c.setScreen(null);
        if(stage==0){
            if(tick==20){net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.aetheria.network.CharacterActionPayload("create","warrior","human"));}
            if(tick==40){com.aetheria.client.config.ClientPreferences.get().reducedMotion=false;c.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);command(c,"gamemode creative");command(c,"classqa persistence");command(c,"gamerule announceAdvancements false");command(c,"gamerule sendCommandFeedback false");c.options.tutorialStep=net.minecraft.client.tutorial.TutorialStep.NONE;command(c,"difficulty normal");command(c,"gamerule doMobSpawning false");command(c,"gamerule doDaylightCycle false");command(c,"gamerule keepInventory true");command(c,"time set day");command(c,"weather clear");command(c,"playsound minecraft:music.game music @s ~ ~ ~ 0.4 1");command(c,"fill -22 99 -22 22 99 22 minecraft:stone");command(c,"fill -8 100 -2 -8 103 2 minecraft:stone");command(c,"fill 8 100 -2 8 103 2 minecraft:stone");command(c,"tp @s 0.5 100 -10.5 0 0");}
            if(tick==80&&skillsOnly){stage=5;wait=130;return;}
            if(tick==80){
                if(!controls)for(String part:List.of("head","chest","legs","feet")){
                    String item=switch(part){case "head"->"helmet";case "chest"->"chestplate";case "legs"->"leggings";default->"boots";};
                    command(c,"item replace entity @s armor."+part+" with minecraft:netherite_"+item+"[minecraft:enchantments={levels:{\"minecraft:protection\":4}}]");
                }
                command(c,"item replace entity @s hotbar.0 with minecraft:"+(controls?"iron_sword":"netherite_sword"));if(!controls){command(c,"item replace entity @s weapon.offhand with minecraft:shield");command(c,"item replace entity @s hotbar.1 with minecraft:golden_apple 16");}
                command(c,"effect give @s instant_health 1 5 true");command(c,"effect give @s saturation 1 5 true");
                command(c,"summon aetheria:"+(guardianQa(c)!=null?guardianQa(c):"astral_sentinel")+" 0.5 100 0.5");command(c,"gamemode survival");
            }
            if(tick>100){stage=1;start(c);}return;
        }
        if(stage==1||stage==3){fight(c);return;}
        if(stage==2||stage==4){
            releaseKeys(c);wait++;
            if(wait==65){Aetheria.LOGGER.info("[BossQA] afterFight stage={} displays={} musicGain={} musicPlaying={} starts={} stops={} ambientGain={} duckedSamples={}",stage,CombatEffects.activeDisplays(),BossMusic.gain(),BossMusic.playing(),BossMusic.starts(),BossMusic.stops(),BossMusic.ambientGain(),BossMusic.duckedSamples());}
            if(wait==80&&stage==2&&guardianQa(c)!=null){capture(c,"boss-qa-complete.png");Aetheria.LOGGER.info("[BossQA] scenario complete guardian={}",guardianQa(c));c.scheduleStop();return;}
            if(wait==80&&stage==2){
                command(c,"gamemode creative");command(c,"classqa persistence");/* Between fights the floor and the two pillars are laid again, so nothing an earlier fight changed is under the next one (one bot fell 5 s after being placed, cause not measured). */command(c,"fill -22 99 -22 22 99 22 minecraft:stone");command(c,"fill -22 100 -22 22 110 22 minecraft:air");command(c,"fill -8 100 -2 -8 103 2 minecraft:stone");command(c,"fill 8 100 -2 8 103 2 minecraft:stone");command(c,"tp @s 0.5 100 -10.5 0 0");command(c,"effect clear @s");command(c,"effect give @s instant_health 1 5 true");command(c,"effect give @s saturation 1 5 true");if(!controls){for(String part:List.of("head","chest","legs","feet")){String item=switch(part){case "head"->"helmet";case "chest"->"chestplate";case "legs"->"leggings";default->"boots";};command(c,"item replace entity @s armor."+part+" with minecraft:netherite_"+item+"[minecraft:enchantments={levels:{\"minecraft:protection\":4}}]");}command(c,"item replace entity @s hotbar.0 with minecraft:netherite_sword");command(c,"item replace entity @s weapon.offhand with minecraft:shield");command(c,"item replace entity @s hotbar.1 with minecraft:golden_apple 16");}
                command(c,"summon aetheria:cinder_archon 0.5 100 0.5");command(c,"gamemode survival");
            }
            if(wait==110&&stage==2){stage=3;start(c);}
            if(wait==100&&stage==4){
                // Isola a limpeza das exibições finitas e o comportamento de movimento reduzido no mesmo cliente real.
                var prefs=com.aetheria.client.config.ClientPreferences.get();prefs.reducedMotion=true;
                CombatEffects.receive(new com.aetheria.network.CombatEffectPayload(2,c.player.getPos(),c.player.getPos(),3,0,0,12));
                Aetheria.LOGGER.info("[BossQA] reducedMotion cameraOffset={} displays={}",CombatEffects.cameraOffset(),CombatEffects.activeDisplays());
            }
            if(wait==130&&stage==4&&round<3){round++;tick=39;stage=0;wait=0;command(c,"gamemode creative");command(c,"effect clear @s");command(c,"clear @s");return;}
            if(wait==130&&stage==4){Aetheria.LOGGER.info("[BossQA] finiteCleanup displays={} created={} removed={} PASS={}",CombatEffects.activeDisplays(),CombatEffects.created(),CombatEffects.removed(),CombatEffects.activeDisplays()==0&&CombatEffects.created()==CombatEffects.removed());stage=5;command(c,"gamemode creative");}
            return;
        }
        if(stage==5){
            if(skillsOnly&&c.runDirectory.getName().contains("-equipment-")){
                wait++;
                var reps=new LinkedHashMap<com.aetheria.util.CastMotion.Style,com.aetheria.character.CharacterCatalog.Ability>();
                for(var a:com.aetheria.character.CharacterCatalog.abilities())reps.putIfAbsent(com.aetheria.util.CastMotion.style(a.effect()),a);
                var abilities=List.copyOf(reps.values());int elapsed=wait-150,index=elapsed/120,local=elapsed%120;
                if(wait==150){command(c,"fill -16 109 -16 16 109 32 minecraft:stone");command(c,"time set day");}
                if(elapsed>=0&&index<abilities.size()){
                    var ability=abilities.get(index);var style=com.aetheria.util.CastMotion.style(ability.effect());
                    String item=switch(style){case SLASH->"aetheria:ember_blade";case HEAVY->"minecraft:iron_axe";case BOW->"aetheria:ember_bow";case BOLT->"aetheria:ember_staff";case RITUAL->"minecraft:trident";case GUARD->"minecraft:shield";case RESTORE->"aetheria:ivy_talisman";case SUMMON->"minecraft:crossbow";case MOBILITY->"minecraft:mace";case MARTIAL->"minecraft:iron_sword";};
                    if(local==0){command(c,"classqa "+ability.owner());command(c,"tp @s 0.5 110 0.5 0 0");c.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_FRONT);}
                    if(local==15)command(c,"item replace entity @s weapon.mainhand with "+item);
                    if(local==30)command(c,"aetheria skill cast "+ability.id());
                    if(local==31+com.aetheria.util.AbilityMath.windupTicks(ability.effect())){AdventureSmokeTest.checkCastModel(c,ability);capture(c,"skill-equipment-"+style+".png");Aetheria.LOGGER.info("[CastMotionQA] family={} item={} modelOverlayArmor=PASS cast={}",style,c.player.getMainHandStack(),CharacterAnimations.debugCast(c.player.getUuid()));}
                    if(local==110)command(c,"classqa motiontrace "+ability.id());
                }
                if(elapsed==abilities.size()*120+20){capture(c,"boss-qa-complete.png");Aetheria.LOGGER.info("[BossQA] scenario complete controls={}",controls);c.scheduleStop();}
                return;
            }
            if(skillsOnly&&c.runDirectory.getName().contains("-allskills-")){
                wait++;
                var abilities=com.aetheria.character.CharacterCatalog.abilities();
                boolean review=c.runDirectory.getName().contains("-review-");
                if(review)abilities=abilities.stream().filter(a->Set.of("BOLT","BOW").contains(com.aetheria.util.CastMotion.style(a.effect()).name())||Set.of("mage_0_1","ranger_1_0","assassin_0_0","berserker_0_0","berserker_2_0","monk_2_0","artificer_2_0").contains(a.id())).toList();
                boolean finalReview=c.runDirectory.getName().contains("-final-");
                if(finalReview)abilities=com.aetheria.character.CharacterCatalog.abilities().stream().filter(a->Set.of("druid_1_0","berserker_0_0","berserker_2_0","monk_2_0","artificer_2_0","assassin_0_0","druid_1_1","monk_1_1").contains(a.id())).toList();
                int elapsed=wait-150,index=elapsed/200,local=elapsed%200;
                if(wait==150){command(c,"fill -16 109 -16 16 109 32 minecraft:stone");command(c,"time set midnight");}
                if(elapsed>=0&&index<abilities.size()){
                    var ability=abilities.get(index);
                    var style=com.aetheria.util.CastMotion.style(ability.effect());
                    if(local==0){command(c,"classqa "+ability.owner());command(c,"classqa targets");command(c,"effect clear @s");c.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);c.player.setYaw(0);c.player.setPitch(0);}
                    if((review||finalReview)&&local==15){c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);int pitch=Set.of(com.aetheria.util.CastMotion.Style.HEAVY,com.aetheria.util.CastMotion.Style.RESTORE).contains(style)?55:style==com.aetheria.util.CastMotion.Style.RITUAL?25:0;command(c,"tp @s 0.5 110 0.5 0 "+pitch);c.player.setYaw(0);c.player.setPitch(pitch);}
                    if(local==20)command(c,"aetheria skill cast "+ability.id());
                    int release=20+com.aetheria.util.AbilityMath.windupTicks(ability.effect());
                    if(finalReview&&ability.id().equals("assassin_0_0")&&local==release+1){c.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_FRONT);c.player.setPitch(25);}
                    if(local==release+4)capture(c,"skill-"+String.format("%02d",index+1)+"-"+ability.id()+"-peak.png");
                    if(local==release+8)Aetheria.LOGGER.info("[BossQA] status ability={} family={} cooldown={} resources={} displays={} cast={}",ability.id(),style,ClientCharacter.cooldown(ability.id(),c.world.getTime()),ClientResources.get(),CombatEffects.activeDisplays(),CharacterAnimations.debugCast(c.player.getUuid()));
                    if(local==190){command(c,"classqa motiontrace "+ability.id());Aetheria.LOGGER.info("[BossQA] skillsCleanup ability={} displays={} created={} removed={}",ability.id(),CombatEffects.activeDisplays(),CombatEffects.created(),CombatEffects.removed());}
                }
                if(elapsed==abilities.size()*200+20){if(!review&&!finalReview)command(c,"classqa casts");capture(c,"boss-qa-complete.png");}
                if(elapsed==abilities.size()*200+60){Aetheria.LOGGER.info("[BossQA] scenario complete controls={}",controls);c.scheduleStop();}
                return;
            }
            if(skillsOnly){
                var family=Arrays.stream(new String[]{"slash","heavy","mobility","summon","guard","bow","martial"}).filter(f->c.runDirectory.getName().contains("-"+f+"-")).findFirst().orElse("");
                if(!family.isEmpty()){
                    String[] samples=switch(family){
                        case "slash"->new String[]{"warrior_0_0","assassin_initiate"};
                        case "heavy"->new String[]{"warrior_2_1","berserker_1_0"};
                        case "mobility"->new String[]{"monk_1_1","warrior_1_0"};
                        case "summon"->new String[]{"necromancer_0_1","artificer_1_0"};
                        case "guard"->new String[]{"warrior_1_1","warrior_2_0"};
                        case "bow"->new String[]{"ranger_0_1","ranger_initiate"};
                        default->new String[]{"assassin_2_1","monk_initiate"};
                    };
                    wait++;
                    int local=(wait-150)%160,index=Math.clamp((wait-150)/160,0,1);
                    var ability=com.aetheria.character.CharacterCatalog.ability(samples[index]);
                    if(wait==150){c.options.setPerspective(family.equals("bow")?net.minecraft.client.option.Perspective.FIRST_PERSON:net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);command(c,"fill -16 109 -16 16 109 32 minecraft:stone");}
                    if(wait>=150&&wait<470){
                        if(local==0){command(c,"classqa "+ability.owner());if(family.equals("bow"))command(c,"summon minecraft:husk 0.5 110 9.5 {NoAI:1b,Silent:1b,PersistenceRequired:1b,Attributes:[{Name:'minecraft:generic.max_health',Base:500d}],Health:500f}");else command(c,"classqa targets");command(c,"tp @s 0.5 110 0.5 0 0");c.player.setYaw(0);c.player.setPitch(0);}
                        if(local==20)command(c,"aetheria skill cast "+ability.id());
                        int release=20+com.aetheria.util.AbilityMath.windupTicks(ability.effect());
                        if(local==release-2)capture(c,"skill-"+ability.id()+"-start.png");
                        if(local==release+4)capture(c,"skill-"+ability.id()+"-peak.png");
                        if(local==release+14)capture(c,"skill-"+ability.id()+"-fade.png");
                        if(local==130){command(c,"classqa motiontrace "+ability.id());capture(c,"skill-"+ability.id()+"-ended.png");}
                    }
                    if(wait%20==0)Aetheria.LOGGER.info("[BossQA] status stage={} tick={} playerHp={} bossHp={} displays={} musicPlaying={} gain={} fps={} apples={}",stage,wait,c.player.getHealth(),0,CombatEffects.activeDisplays(),BossMusic.playing(),BossMusic.gain(),c.getCurrentFps(),0);
                    int shape=switch(family){case "slash"->6;case "heavy"->7;case "mobility"->8;case "summon"->9;case "guard"->10;case "bow"->11;default->12;};
                    if(wait==480){c.options.getParticles().setValue(net.minecraft.client.option.ParticlesMode.MINIMAL);com.aetheria.client.config.ClientPreferences.get().reducedMotion=true;CombatEffects.receive(new com.aetheria.network.CombatEffectPayload(shape,c.player.getPos(),c.player.getPos().add(0,0,3),2,2,0,18));}
                    if(wait==482)rotationSample=CombatEffects.rotationFingerprint();
                    if(wait==486)Aetheria.LOGGER.info("[BossLoop] accessibility minimal displays={} camera={} staticRotation={}",CombatEffects.activeDisplays(),CombatEffects.cameraOffset(),rotationSample.equals(CombatEffects.rotationFingerprint()));
                    if(wait==510){c.options.getParticles().setValue(net.minecraft.client.option.ParticlesMode.ALL);com.aetheria.client.config.ClientPreferences.get().reducedMotion=false;CombatEffects.receive(new com.aetheria.network.CombatEffectPayload(shape,c.player.getPos(),c.player.getPos().add(0,0,3),2,2,0,18));}
                    if(wait==516)Aetheria.LOGGER.info("[BossLoop] accessibility all displays={}",CombatEffects.activeDisplays());
                    if(wait==540){c.options.getParticles().setValue(net.minecraft.client.option.ParticlesMode.DECREASED);CombatEffects.receive(new com.aetheria.network.CombatEffectPayload(shape,c.player.getPos(),c.player.getPos().add(0,0,3),2,2,0,18));}
                    if(wait==546)Aetheria.LOGGER.info("[BossLoop] accessibility decreased displays={}",CombatEffects.activeDisplays());
                    if(wait==570){Aetheria.LOGGER.info("[BossQA] skillsCleanup displays={} created={} removed={} executed={}",CombatEffects.activeDisplays(),CombatEffects.created(),CombatEffects.removed(),com.aetheria.character.ClassCombat.debugExecuted());capture(c,"boss-qa-complete.png");Aetheria.LOGGER.info("[BossQA] scenario complete controls={}",controls);c.scheduleStop();}
                    return;
                }
            }
            c.inGameHud.getChatHud().clear(false);
            wait++;
            c.player.setYaw(0);c.player.setPitch(wait>=340?55:wait>=250&&wait<290?30:0);
            switch(wait){
                case 150->{c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);com.aetheria.client.config.ClientPreferences.get().reducedMotion=false;command(c,"classqa mage");command(c,"fill -16 109 -16 16 109 32 minecraft:stone");command(c,"tp @s 0.5 110 0.5 0 0");command(c,"summon minecraft:husk 0.5 110 9.5 {NoAI:1b,Silent:1b,PersistenceRequired:1b,Attributes:[{Name:\"minecraft:generic.max_health\",Base:500d}],Health:500f}");}
                case 170->command(c,"aetheria skill cast mage_0_0");
                case 178->capture(c,"skill-BOLT-firebolt-early.png");
                case 181->capture(c,"skill-BOLT-firebolt-mid.png");
                case 184->capture(c,"skill-BOLT-firebolt-late.png");
                case 179->{command(c,"classqa motiontrace mage_0_0");capture(c,"skill-BOLT-firebolt.png");}
                case 210->command(c,"aetheria skill cast mage_2_0");
                case 216->{command(c,"classqa motiontrace mage_2_0");capture(c,"skill-BOLT-chain.png");}
                case 250->{c.player.setPitch(30);command(c,"tp @s 0.5 110 0.5 0 30");command(c,"aetheria skill cast mage_0_1");}
                case 270->capture(c,"skill-RITUAL-warning.png");
                case 294->capture(c,"skill-RITUAL-fade.png");
                case 300->capture(c,"skill-RITUAL-ended.png");
                case 289->{command(c,"classqa motiontrace mage_0_1");capture(c,"skill-RITUAL-impact.png");}
                case 320->{command(c,"classqa paladin");c.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);}
                case 340->command(c,"aetheria skill cast paladin_2_0");
                case 342->capture(c,"skill-RESTORE-heal-windup.png");
                case 350->capture(c,"skill-RESTORE-heal-peak.png");
                case 356->capture(c,"skill-RESTORE-heal-fade.png");
                case 364->capture(c,"skill-RESTORE-heal-ended.png");
                case 346->{command(c,"classqa motiontrace paladin_2_0");c.player.setPitch(55);capture(c,"skill-RESTORE-heal.png");}
                case 380->command(c,"aetheria skill cast paladin_0_1");
                case 416->capture(c,"skill-RESTORE-ward-peak.png");
                case 424->capture(c,"skill-RESTORE-ward-fade.png");
                case 406->{command(c,"classqa motiontrace paladin_0_1");c.player.setPitch(55);capture(c,"skill-RESTORE-ward.png");}
                case 520->{c.options.getParticles().setValue(net.minecraft.client.option.ParticlesMode.MINIMAL);com.aetheria.client.config.ClientPreferences.get().reducedMotion=true;CombatEffects.receive(new com.aetheria.network.CombatEffectPayload(2,c.player.getPos(),c.player.getPos(),3,3,0,12));}
                case 522->rotationSample=CombatEffects.rotationFingerprint();
                case 526->{capture(c,"accessibility-minimal-reduced.png");Aetheria.LOGGER.info("[BossLoop] accessibility minimal displays={} camera={} staticRotation={}",CombatEffects.activeDisplays(),CombatEffects.cameraOffset(),rotationSample.equals(CombatEffects.rotationFingerprint()));}
                case 538->{c.options.getParticles().setValue(net.minecraft.client.option.ParticlesMode.ALL);com.aetheria.client.config.ClientPreferences.get().reducedMotion=false;CombatEffects.receive(new com.aetheria.network.CombatEffectPayload(2,c.player.getPos(),c.player.getPos(),3,3,0,12));}
                case 542->{capture(c,"accessibility-all.png");Aetheria.LOGGER.info("[BossLoop] accessibility all displays={}",CombatEffects.activeDisplays());}
                case 553->{c.options.getParticles().setValue(net.minecraft.client.option.ParticlesMode.DECREASED);CombatEffects.receive(new com.aetheria.network.CombatEffectPayload(2,c.player.getPos(),c.player.getPos(),3,3,0,12));}
                case 558->{capture(c,"accessibility-decreased.png");Aetheria.LOGGER.info("[BossLoop] accessibility decreased displays={}",CombatEffects.activeDisplays());}
                case 569->c.options.getParticles().setValue(net.minecraft.client.option.ParticlesMode.ALL);
                case 570->{Aetheria.LOGGER.info("[BossQA] skillsCleanup displays={} created={} removed={} executed={}",CombatEffects.activeDisplays(),CombatEffects.created(),CombatEffects.removed(),com.aetheria.character.ClassCombat.debugExecuted());capture(c,"boss-qa-complete.png");Aetheria.LOGGER.info("[BossQA] scenario complete controls={}",controls);c.scheduleStop();}
            }
        }
    }
    private int directStage,directAge,directLanded=-1,sidestep; private boolean directRestart,directSeen; private Vec3d stuckAt;
    private com.aetheria.network.StatsSyncPayload finalStats;
    private com.aetheria.network.QuestSyncPayload finalData;
    private int finalApples;
    private void directRequire(boolean ok,String message){if(!ok)throw new IllegalStateException(message);Aetheria.LOGGER.info("[FinalDirect] PASS {}",message);}
    private void directWrite(MinecraftClient c,String name){try{java.nio.file.Files.writeString(c.runDirectory.toPath().resolve(name),ClientQuests.get().toString());}catch(java.io.IOException e){throw new IllegalStateException(e);}}
    private String directRewardState(MinecraftClient c){return ClientStats.get().xp()+":"+ClientStats.get().points()+":"+c.player.getInventory().count(net.minecraft.item.Items.ENCHANTED_GOLDEN_APPLE);}
    private void directClean(MinecraftClient c,String when){directRequire(CombatEffects.activeDisplays()==0&&!BossMusic.playing()&&BossMusic.gain()==0,when+" displays and music clean");directRequire(c.world.getEntitiesByClass(com.aetheria.entity.EchoBoltEntity.class,c.player.getBoundingBox().expand(64),e->e.isAlive()).isEmpty()&&c.world.getEntitiesByClass(net.minecraft.entity.mob.VexEntity.class,c.player.getBoundingBox().expand(64),e->e.isAlive()).isEmpty(),when+" no encounter projectiles or minions");}
    private void directTalk(MinecraftClient c){c.setScreen(null);var npc=c.world.getEntitiesByClass(com.aetheria.entity.StoryNpcEntity.class,c.player.getBoundingBox().expand(40),n->n.identity().equals("iara")).stream().findFirst().orElse(null);if(npc!=null)c.interactionManager.interactEntity(c.player,npc,Hand.MAIN_HAND);}
    private void directFinal(MinecraftClient c){
      try{
        if(tick==1)directRestart=java.nio.file.Files.exists(c.runDirectory.toPath().resolve("final-direct-victory.txt"));
        if(directRestart){if(tick==80){directRequire(ClientQuests.get().progress().getOrDefault("__campaign_complete#0",0)==1,"restart campaign marker");directRequire(ClientQuests.get().claimed().contains("hist_08_herobrine"),"restart chapter reward");directRequire(java.nio.file.Files.readString(c.runDirectory.toPath().resolve("final-direct-reward-state.txt")).equals(directRewardState(c)),"restart exact XP points and reward item");command(c,"aetheria final tp");}if(tick==200){directRequire(c.world.getEntitiesByClass(RealmBossEntity.class,c.player.getBoundingBox().expand(48),b->b.finalBoss()&&b.isAlive()).isEmpty(),"restart no Herobrine");directClean(c,"restart");capture(c,"final-restart.png");directWrite(c,"final-direct-restart.txt");c.scheduleStop();}return;}
        if(directStage==0){
          if(tick==20)net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.aetheria.network.CharacterActionPayload("create","warrior","human"));
          if(tick==40){c.setScreen(null);command(c,"gamemode creative");command(c,"gamerule doMobSpawning false");command(c,"gamerule keepInventory true");command(c,"gamerule doDaylightCycle false");command(c,"time set day");command(c,"weather clear");command(c,"gamerule sendCommandFeedback false");for(String id:com.aetheria.util.FinalEncounterRules.CHAPTERS)command(c,"aetheria quest complete "+id);}
          if(tick==100){directRequire(ClientQuests.get().claimed().containsAll(com.aetheria.util.FinalEncounterRules.CHAPTERS),"seven prerequisites and five stabilized seals");command(c,"classqa persistence");command(c,"clear @s");command(c,"aetheria final tp");}
          if(tick>140&&tick%40==0&&ClientQuests.locations().containsKey("aetheria:seal_6")){command(c,"aetheria final tp");directStage=1;directAge=0;}return;
        }
        directAge++;
        // Since F8 a chapter whose prerequisites are met starts by itself, so Iara may show it already under way.
        if(directStage==1){
          if(directAge==40){command(c,"aetheria npc spawn iara");if(!controls)for(String part:List.of("head","chest","legs","feet")){String item=switch(part){case "head"->"helmet";case "chest"->"chestplate";case "legs"->"leggings";default->"boots";};command(c,"item replace entity @s armor."+part+" with minecraft:netherite_"+item+"[minecraft:enchantments={levels:{\"minecraft:protection\":4}}]");}command(c,"item replace entity @s hotbar.0 with minecraft:netherite_sword[minecraft:enchantments={levels:{\"minecraft:sharpness\":5}}]");command(c,"item replace entity @s weapon.offhand with minecraft:shield");command(c,"item replace entity @s hotbar.1 with minecraft:golden_apple 16");command(c,"effect give @s instant_health 1 5 true");command(c,"effect give @s saturation 1 5 true");c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);}
          if(directAge%30==0&&directAge>=90){if(c.currentScreen instanceof DialogueScreen screen){if(!screen.dialogue().quest().equals("hist_08_herobrine"))screen.action("next");else{String st=screen.dialogue().state();directRequire(st.equals("AVAILABLE")||st.equals("ACTIVE"),"chapter eight offered by Iara ("+st+")");if(st.equals("AVAILABLE"))screen.action("accept");directStage=2;directAge=0;}}else directTalk(c);}return;
        }
        // The real way (since 10/11): to the End, the Ender Dragon falls, the Sanctuary of the End rises south of the exit
        // portal and Herobrine comes down its pillar. The bot fights him there from his landing, in survival, with no help.
        if(directStage==2){
          var end=net.minecraft.world.World.END;
          if(directAge==30){c.setScreen(null);directRequire(ClientQuests.get().active().contains("hist_08_herobrine"),"chapter eight accepted");command(c,"execute in minecraft:the_end run tp @s 0.5 75 44 180 -12");}
          var hb=c.world.getEntitiesByClass(RealmBossEntity.class,c.player.getBoundingBox().expand(160),x->x.finalBoss()&&x.isAlive()).stream().findFirst().orElse(null);
          if(hb==null&&directAge>=110&&directAge%80==30&&c.world.getRegistryKey()==end&&ClientQuests.get().progress().getOrDefault("hist_08_herobrine#0",0)<1){command(c,"tp @s 9.5 ~ 4 24 -8");command(c,"kill @e[type=minecraft:ender_dragon]");}
          if(hb!=null&&!directSeen){directSeen=true;capture(c,"final-end-pillar.png");}
          if(hb!=null&&hb.attack()!=10&&directLanded<0){directLanded=directAge;directRequire(c.world.getRegistryKey()==end,"the fight is in the End");directRequire(ClientQuests.get().progress().getOrDefault("hist_08_herobrine#0",0)==1,"the Ender Dragon counted for chapter eight");
            // On the sanctuary, ten blocks east of his landing, facing him with the risen pillar out of the way.
            command(c,"tp @s 10.5 "+(int)Math.floor(hb.getY())+" 17.5 90 0");command(c,"gamemode survival");}
          if(directLanded>0&&directAge==directLanded+20){directRequire(hb!=null&&c.player.distanceTo(hb)<48,"Herobrine landed near the player");startFinalStory(c);directStage=3;directAge=0;capture(c,"final-fight-start.png");}
          if(directAge>4000)directRequire(false,"Herobrine came down in the End within 200 s");
          return;
        }
        if(directStage==3){String result=storyFight(c);if(result!=null){if(!result.equals("VICTORY")){directWrite(c,"final-direct-defeat.txt");directStage=9;directAge=0;}else{directStage=4;directAge=0;}}return;}
        if(directStage==4){releaseKeys(c);if(directAge==100&&!c.runDirectory.getName().contains("-e1-")){directWrite(c,"final-direct-combat.txt");c.scheduleStop();return;}if(directAge%80==20&&directAge<650)capture(c,"final-epilogue-"+(directAge/80+1)+".png");if(directAge==670){directRequire(ClientQuests.get().progress().getOrDefault("__campaign_complete#0",0)==1,"victory marker");directRequire(ClientQuests.get().progress().getOrDefault("hist_08_herobrine#1",0)==1,"boss objective");directClean(c,"postfight");Aetheria.LOGGER.info("[FinalDirect] cleanup displays={} music={} gain={}",CombatEffects.activeDisplays(),BossMusic.playing(),BossMusic.gain());command(c,"aetheria final tp");}if(directAge==710){directStage=5;directAge=0;}return;}
        if(directStage==5&&directAge%30==0){if(c.currentScreen instanceof DialogueScreen screen){if(!screen.dialogue().quest().equals("hist_08_herobrine"))screen.action("next");else{directRequire(screen.dialogue().state().equals("COMPLETED"),"return to Iara");finalStats=ClientStats.get();finalApples=c.player.getInventory().count(net.minecraft.item.Items.ENCHANTED_GOLDEN_APPLE);capture(c,"final-iara-return.png");screen.action("claim");directStage=6;directAge=0;}}else directTalk(c);return;}
        if(directStage==6){if(directAge==40){directRequire(ClientQuests.get().claimed().contains("hist_08_herobrine"),"reward claimed");directRequire(ClientStats.get().xp()==finalStats.xp()+1000,"1000 XP reward");directRequire(ClientStats.get().points()==finalStats.points()+ClientStats.get().level()-finalStats.level()+3,"three points plus level gains");Aetheria.LOGGER.info("[FinalDirect] reward before={} after={}",finalStats,ClientStats.get());directRequire(c.player.getInventory().count(net.minecraft.item.Items.ENCHANTED_GOLDEN_APPLE)==finalApples+1,"one enchanted apple reward");finalStats=ClientStats.get();finalData=ClientQuests.get();net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.aetheria.network.QuestActionPayload("hist_08_herobrine",true));}if(directAge==80){directRequire(finalStats.equals(ClientStats.get())&&finalData.equals(ClientQuests.get())&&c.player.getInventory().count(net.minecraft.item.Items.ENCHANTED_GOLDEN_APPLE)==finalApples+1,"duplicate reward refused");command(c,"tp @s ~ -180 ~");}if(!c.player.isAlive())c.player.requestRespawn();if(directAge==200){directRequire(finalStats.equals(ClientStats.get())&&c.player.getInventory().count(net.minecraft.item.Items.ENCHANTED_GOLDEN_APPLE)==finalApples+1,"death exact XP points and reward item");directRequire(c.player.isAlive()&&ClientQuests.get().claimed().contains("hist_08_herobrine")&&ClientQuests.get().progress().getOrDefault("__campaign_complete#0",0)==1,"death respawn campaign persists");command(c,"aetheria final tp");}if(directAge==300){directRequire(c.world.getEntitiesByClass(RealmBossEntity.class,c.player.getBoundingBox().expand(48),b->b.finalBoss()&&b.isAlive()).isEmpty(),"no Herobrine after death");directClean(c,"after death");capture(c,"final-after-death.png");directWrite(c,"final-direct-victory.txt");java.nio.file.Files.writeString(c.runDirectory.toPath().resolve("final-direct-reward-state.txt"),directRewardState(c));c.scheduleStop();}return;}
        if(directStage==9&&directAge==80)c.scheduleStop();
      }catch(Exception e){Aetheria.LOGGER.error("[FinalDirect] FAIL stage="+directStage,e);capture(c,"final-direct-fail.png");c.scheduleStop();}
    }
    private int polishAge;
    private double polishX,polishY,polishZ;private String polishDimension="minecraft:overworld";private int polishWait;
    private void polishTour(MinecraftClient c){
        c.setScreen(null);c.inGameHud.getChatHud().clear(false);c.getToastManager().clear();
        boolean finale=c.runDirectory.getName().contains("polish-final-");
        boolean restarting=finale&&java.nio.file.Files.exists(c.runDirectory.toPath().resolve("polish-first-pass.json"));
        if(tick==20&&!restarting)net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.aetheria.network.CharacterActionPayload("create","warrior","human"));
        if(tick==40){command(c,"gamemode creative");command(c,"gamerule doMobSpawning false");command(c,"time set day");command(c,"weather clear");}
        boolean cities=c.runDirectory.getName().contains("item2-");
        boolean regional=c.runDirectory.getName().contains("item3-");
        if(tick==60&&!cities&&!regional&&!restarting)command(c,"aetheria final build");
        if(cities||regional?!ClientQuests.locations().containsKey("aetheria:city_mare_vela"):!ClientQuests.locations().containsKey("aetheria:seal_5")||!ClientQuests.locations().containsKey("aetheria:seal_6")){if(tick>9000)c.scheduleStop();return;}
        int duration=cities?300:200;
        polishAge++;int index=(polishAge-1)/duration+(cities?6:regional?10:0),age=(polishAge-1)%duration;
        String[] ids={"seal_6","seal_1","seal_2","seal_3","seal_4","seal_5","limiar","vidral","forjaluto","mare_vela","forest_lookout","forest_ruin","forest_sanctuary","forest_vault","forest_waystation","forest_workshop","ocean_lookout","ocean_ruin"};
        if(finale){int[] order=restarting?new int[]{6,1,0,7}:new int[]{6,1,0,2,7,10,11};int slot=(polishAge-1)/duration;index=slot<order.length?order[slot]:ids.length;}
        if(index>=ids.length||index>=6&&c.runDirectory.getName().contains("item1-")||cities&&index>=10){
            if(finale)try{var anchors=new java.util.TreeMap<String,com.aetheria.quests.StoryLocations.Anchor>();ClientQuests.locations().forEach((key,value)->{if(key.startsWith("aetheria:city_")||key.startsWith("aetheria:seal_"))anchors.put(key,value);});java.nio.file.Files.writeString(c.runDirectory.toPath().resolve(restarting?"polish-restart-pass.json":"polish-first-pass.json"),new com.google.gson.Gson().toJson(anchors));}catch(java.io.IOException e){throw new IllegalStateException(e);}
            Aetheria.LOGGER.info("[PolishQA] tour complete new disposable profile restart={}",restarting);c.scheduleStop();return;}
        String id=ids[index];
        if(age==0){
            c.options.hudHidden=false;
            if(index<6){var a=ClientQuests.locations().get("aetheria:"+id);polishX=a.x()+27;polishY=a.y()+23;polishZ=a.z()+32;polishDimension=a.dimension();command(c,"execute in "+a.dimension()+" run tp @s "+polishX+" "+polishY+" "+polishZ+" 140 30");command(c,"gamemode spectator");}
            else if(index<10){var a=ClientQuests.locations().get("aetheria:city_"+id);polishX=a.x()+.5;polishY=a.y()+1;polishZ=a.z()+54.5;polishDimension=a.dimension();command(c,"gamemode creative");command(c,"aetheria city tp "+id);}
            else {int x=8000+(index-10)*80;polishX=x+31;polishY=index>=16?64:125;polishZ=42;polishDimension="minecraft:overworld";command(c,"execute in minecraft:overworld run tp @s "+polishX+" "+polishY+" "+polishZ+" 140 25");command(c,"gamemode spectator");command(c,"forceload add "+x+" 0 "+(x+40)+" 40");if(index>=16)command(c,"effect give @s night_vision 120 0 true");}
        }
        if(age==1||age==61&&index>=6&&index<10){boolean arrived=c.world.getRegistryKey().getValue().toString().equals(polishDimension)&&c.player.squaredDistanceTo(polishX,polishY,polishZ)<16;if(!arrived){polishAge--;if(++polishWait>600){Aetheria.LOGGER.error("[PolishQA] teleport timeout {}",id);c.scheduleStop();}return;}polishWait=0;}
        if(index>=10&&age==60){int x=8000+(index-10)*80;command(c,index>=16?"execute positioned "+x+" 0 0 positioned over ocean_floor run place template aetheria:regional/"+id+" ~ ~ ~":"place template aetheria:regional/"+id+" "+x+" 100 0");}
        if(index>=6&&index<10&&age==45)capture(c,"polish-title-"+id+".png");
        if(index==0&&age==5&&!restarting){var a=ClientQuests.locations().get("aetheria:"+id);command(c,"gamemode creative");command(c,"execute positioned "+a.x()+" "+(a.y()+1)+" "+a.z()+" run summon aetheria:herobrine");command(c,"tp @s "+a.x()+" "+(a.y()+1)+" "+(a.z()+8)+" 180 0");if(finale){command(c,"effect give @s resistance 30 4 true");command(c,"gamemode survival");}}
        if(index==0&&age==45&&!restarting)capture(c,"polish-herobrine-classic.png");
        if(index==0&&finale&&!restarting&&age==115){var a=ClientQuests.locations().get("aetheria:"+id);command(c,"tp @s "+a.x()+" "+(a.y()+1)+" "+(a.z()+12)+" 180 0");}
        if(index==0&&finale&&!restarting&&age==145)capture(c,"polish-herobrine-casting.png");
        if(index==0&&age==(finale&&!restarting?155:55)){var a=ClientQuests.locations().get("aetheria:"+id);command(c,"gamemode spectator");command(c,"tp @s "+(a.x()+27)+" "+(a.y()+23)+" "+(a.z()+32)+" 140 30");}
        if(index>=6&&index<10&&age==60){var a=ClientQuests.locations().get("aetheria:city_"+id);if(a!=null){polishX=a.x()+75;polishY=a.y()+64;polishZ=a.z()+88;command(c,"gamemode spectator");command(c,"tp @s "+polishX+" "+polishY+" "+polishZ+" 140 32");}}
        if(age==duration-15){c.options.hudHidden=true;capture(c,"polish-"+id+".png");Aetheria.LOGGER.info("[PolishQA] captured {}",id);}
    }
    private int previewAge,productionSealAge;
    private void finalPreview(MinecraftClient c){
        if(tick==20)net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.aetheria.network.CharacterActionPayload("create","warrior","human"));
        if(tick==40){command(c,"gamemode creative");command(c,"aetheria final tp");command(c,"gamerule doMobSpawning false");command(c,"time set night");command(c,"weather clear");}
        if(tick==50||tick==250||tick==450)command(c,"aetheria final build");
        var a=ClientQuests.locations().get("aetheria:seal_6");
        if(a==null){if(tick>2000){Aetheria.LOGGER.error("[FinalQA] preview site timeout");c.scheduleStop();}return;}
        previewAge++;
        if(previewAge==1){command(c,"tp @s "+a.x()+" "+(a.y()+1)+" "+(a.z()+8)+" 180 0");command(c,"execute positioned "+a.x()+" "+(a.y()+1)+" "+a.z()+" run summon aetheria:herobrine");c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);}
        if(previewAge==60){c.player.setYaw(180);c.player.setPitch(0);capture(c,"final-herobrine-original.png");Aetheria.LOGGER.info("[FinalQA] preview fixedSite={} count={}",a,c.world.getEntitiesByClass(RealmBossEntity.class,c.player.getBoundingBox().expand(45),e->e.finalBoss()).size());}
        if(previewAge==80){command(c,"gamemode spectator");command(c,"tp @s "+(a.x()+18)+" "+(a.y()+15)+" "+(a.z()+24)+" 140 30");}
        if(previewAge==110){c.player.setYaw(140);c.player.setPitch(30);capture(c,"final-arena-fixed.png");}
        if(previewAge==125){if(c.runDirectory.getName().contains("prod-"))net.minecraft.client.option.KeyBinding.onKeyPressed(net.minecraft.client.util.InputUtil.Type.KEYSYM.createFromCode(org.lwjgl.glfw.GLFW.GLFW_KEY_J));else {var screen=new QuestScreen();screen.selectQuest("hist_08_herobrine");c.setScreen(screen);}}
        if(previewAge==140&&c.runDirectory.getName().contains("prod-"))Aetheria.LOGGER.info("[FinalQA] production J openedJournal={}",c.currentScreen instanceof QuestScreen);
        if(previewAge==142&&c.runDirectory.getName().contains("texts-")){if(c.currentScreen instanceof QuestScreen screen)screen.selectQuest("hist_08_herobrine");}
        if(previewAge==145)capture(c,"final-chapter-eight-journal.png");
        if(previewAge==150&&c.runDirectory.getName().contains("texts-")&&c.currentScreen instanceof QuestScreen screen){screen.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_PAGE_DOWN,0,0);screen.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_PAGE_DOWN,0,0);}
        if(previewAge==160&&c.runDirectory.getName().contains("texts-"))capture(c,"text-description-scrolled.png");
        if(c.runDirectory.getName().contains("prod-")){
            if(previewAge==165){c.setScreen(null);command(c,"gamemode creative");command(c,"aetheria city tp limiar");}
            if(previewAge==205)capture(c,"production-city-title.png");
            if(previewAge==215)command(c,"aetheria seal build 1");
            if(previewAge>225&&ClientQuests.locations().containsKey("aetheria:seal_1")){
                productionSealAge++;if(productionSealAge==1)command(c,c.runDirectory.getName().contains("texts-")?"aetheria city tp mare_vela":"aetheria seal tp 1");
                if(productionSealAge==25&&c.runDirectory.getName().contains("texts-"))capture(c,"text-mare-vela-title.png");
                if(productionSealAge==50)capture(c,"production-sanctuary.png");
                if(productionSealAge==70){Aetheria.LOGGER.info("[FinalQA] production smoke complete; no final combat tested");c.scheduleStop();}
            }
            // The seal waits in line behind the five towns a new world raises one by one (about 8 min since F11).
            if(previewAge>24000){Aetheria.LOGGER.error("[FinalQA] production sanctuary timeout");c.scheduleStop();}
        }else if(previewAge==165){Aetheria.LOGGER.info("[FinalQA] preview complete; combat not verified");c.scheduleStop();}
    }
    private int sealIndex,sealAge,sealSeen;
    /** Integração da campanha: cada um dos capítulos 5-7, ao chegar no passo DEFEAT_BOSS, precisa despertar seu guardião no santuário real. */
    private int lockAge;
    private void lockPress(){net.minecraft.client.option.KeyBinding.onKeyPressed(net.minecraft.client.util.InputUtil.Type.KEYSYM.createFromCode(org.lwjgl.glfw.GLFW.GLFW_KEY_Z));}
    private double lockError(MinecraftClient c,net.minecraft.entity.LivingEntity e){var to=e.getPos().add(0,e.getHeight()*.55,0).subtract(c.player.getEyePos()).normalize();return Math.toDegrees(Math.acos(Math.min(1,to.dotProduct(c.player.getRotationVec(1)))));}
    private void lockCheck(boolean ok,String what){if(ok)Aetheria.LOGGER.info("[LockOnQA] PASS {}",what);else{Aetheria.LOGGER.error("[LockOnQA] FAIL {}",what);lockFailed=true;}}
    private boolean lockFailed;
    private void lockOn(MinecraftClient c){
        c.inGameHud.getChatHud().clear(false);if(c.currentScreen!=null)c.setScreen(null);
        if(tick==20)net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.aetheria.network.CharacterActionPayload("create","warrior","human"));
        if(tick==40){c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);command(c,"gamemode creative");command(c,"time set day");command(c,"gamerule doDaylightCycle false");command(c,"gamerule doMobSpawning false");command(c,"gamerule sendCommandFeedback false");command(c,"tp @s 0.5 -60 0.5 0 0");}
        if(tick<80)return;
        int a=++lockAge;var lt=com.aetheria.client.LockOn.target();
        if(a==1)lockPress();
        if(a==10)lockCheck(lt==null,"no target in an empty field stays unlocked");
        if(a==20)command(c,"summon minecraft:zombie 5.5 -60 7.5 {NoAI:1b,PersistenceRequired:1b,Silent:1b,ArmorItems:[{},{},{},{id:\"minecraft:leather_helmet\",count:1}]}");
        if(a==40){Aetheria.LOGGER.info("[LockOnQA] before yaw={} pitch={}",c.player.getYaw(),c.player.getPitch());lockPress();}
        if(a==70){lockCheck(lt instanceof net.minecraft.entity.mob.ZombieEntity,"locked on the zombie");if(lt!=null)lockCheck(lockError(c,lt)<3,"camera centred on zombie error="+lockError(c,lt));capture(c,"lockon-zombie.png");}
        if(a==75)command(c,"tp @e[type=minecraft:zombie] -6.5 -60 4.5");
        if(a==105){if(lt!=null)lockCheck(lockError(c,lt)<3,"camera follows a moved zombie error="+lockError(c,lt));capture(c,"lockon-zombie-moved.png");lockPress();}
        if(a==110){lockCheck(lt==null,"second press releases");Aetheria.LOGGER.info("[LockOnQA] released yaw={}",c.player.getYaw());}
        if(a==112)command(c,"tp @e[type=minecraft:zombie] 6.5 -60 -3.5");
        if(a==140){var z=c.world.getEntitiesByClass(net.minecraft.entity.mob.ZombieEntity.class,c.player.getBoundingBox().expand(20),e->true).stream().findFirst().orElse(null);lockCheck(z!=null&&lockError(c,z)>20,"camera free after release error="+(z==null?-1:lockError(c,z)));}
        if(a==150){command(c,"kill @e[type=minecraft:zombie]");command(c,"tp @s 0.5 -60 0.5 0 0");command(c,"summon aetheria:tide_warden 3.5 -60 12.5 {NoAI:1b}");command(c,"summon minecraft:zombie -2.5 -60 4.5 {NoAI:1b,PersistenceRequired:1b,Silent:1b}");}
        if(a==190){c.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);lockPress();}
        if(a==230){lockCheck(lt instanceof RealmBossEntity,"boss preferred over a nearer zombie");if(lt!=null)lockCheck(lockError(c,lt)>8&&lockError(c,lt)<16,"third person looks over the shoulder at the boss error="+lockError(c,lt));capture(c,"lockon-boss-third-person.png");}
        if(a==240)command(c,"kill @e[type=aetheria:tide_warden]");
        if(a==280)lockCheck(lt==null,"dead target releases the lock");
        if(a==300){Aetheria.LOGGER.info("[LockOnQA] COMPLETE failed={}",lockFailed);c.scheduleStop();}
    }
    private int bioAge;
    private void biomes(MinecraftClient c){
        if(c.currentScreen instanceof net.minecraft.client.gui.screen.GameMenuScreen||c.currentScreen instanceof com.aetheria.client.CharacterScreen)c.setScreen(null);
        if(tick==20)net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.aetheria.network.CharacterActionPayload("create","warrior","human"));
        if(tick==40){command(c,"gamemode spectator");}
        if(tick<80)return;
        int a=++bioAge;
        String[] ids={"cume_glacial","dunas_de_ossos","charco_profundo","pico_das_tempestades","mata_fechada","bosque_da_serpente"};
        for(int i=0;i<ids.length;i++)if(a==20+i*200)command(c,"locate biome aetheria:"+ids[i]);
        if(a==20+ids.length*200+100){Aetheria.LOGGER.info("[RpgQA] COMPLETE failed={}",lockFailed);c.scheduleStop();}
    }
    private int labAge,labStep,labFrom;
    /** A partir do tick `from`, pede o estado do labirinto a cada 40 ticks; passa quando bate, falha depois de 600 ticks. Verdadeiro quando o passo termina. */
    private boolean labWait(MinecraftClient c,int a,int from,int lv,java.util.function.IntPredicate ok,String what){
        if(a<from)return false;
        if(a>from&&(a-from)%40==20&&ok.test(lv)){rpgCheck(true,what);labStep++;labFrom=a;return true;}
        if(a-from>=600){rpgCheck(false,what+" (level "+lv+")");labStep++;labFrom=a;return true;}
        if((a-from)%40==0)command(c,"aetheria labyrinth info");
        return false;
    }
    /** O labirinto da Naja: 80 blocos de largura com paredes altas; entrar prende o jogador (raízes sobre a entrada, puxado de volta quando sai) até ela cair. */
    private void labyrinth(MinecraftClient c){
        c.inGameHud.getChatHud().clear(false);
        if(c.currentScreen instanceof net.minecraft.client.gui.screen.GameMenuScreen||c.currentScreen instanceof com.aetheria.client.CharacterScreen)c.setScreen(null);
        if(tick==20)net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.aetheria.network.CharacterActionPayload("create","warrior","human"));
        if(tick==40){c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);command(c,"gamemode creative");command(c,"time set noon");command(c,"gamerule doDaylightCycle false");command(c,"gamerule doMobSpawning false");command(c,"gamerule sendCommandFeedback false");}
        if(tick<80)return;
        int a=++labAge,lv=c.player.experienceLevel;
        if(c.runDirectory.getName().contains("world-")){
            // Um labirinto natural: encontrado pelo localizador de estruturas do próprio jogo, em tamanho real sobre terreno real, e ele segura.
            if(a==10)command(c,"gamemode spectator");
            if(a==20)command(c,"aetheria goto aetheria:labirinto_naja");
            if(a==320)command(c,"aetheria labyrinth info");
            if(a==340){rpgCheck((lv&1)!=0&&(lv&2)!=0,"a natural labyrinth stands at full size");rpgCheck((lv&32)!=0,"its entrance is open");}
            if(a==350)command(c,"aetheria labyrinth go -12");
            if(a==360)command(c,"tp @s ~ ~10 ~ ~ 30");
            if(a==420)capture(c,"labyrinth-natural-entrance.png");
            if(a==430){command(c,"gamemode survival");command(c,"effect give @s minecraft:resistance 999 4 true");command(c,"aetheria labyrinth go 5");}
            // O servidor pode atrasar enquanto o terreno é gerado: pergunta de novo a cada dois segundos até o estado aparecer ou o tempo acabar.
            if(labStep==0&&labWait(c,a,480,lv,v->(v&4)!=0&&(v&8)!=0&&(v&16)!=0,"walking in holds the player, roots close the entrance and the Naja wakes")){command(c,"xp set @s 0 levels");command(c,"aetheria labyrinth go -10");}
            if(labStep==1&&labWait(c,a,labFrom+60,lv,v->(v&4)!=0&&(v&64)!=0,"leaving is not possible while she lives")){command(c,"xp set @s 0 levels");command(c,"damage @e[type=aetheria:forest_beast,limit=1] 2000 minecraft:player_attack by @s");}
            if(labStep==2&&labWait(c,a,labFrom+60,lv,v->(v&4)==0&&(v&32)!=0&&(v&16)==0,"after she falls the roots part and the player is free")){}
            if(labStep==3){Aetheria.LOGGER.info("[RpgQA] COMPLETE failed={}",lockFailed);c.scheduleStop();labStep=4;}
            return;
        }
        if(a==20)command(c,"tp @s 540 -40 40 0 90");
        if(a==90)command(c,"place structure aetheria:labirinto_naja 500 -61 0");
        if(a==130)command(c,"aetheria labyrinth info");
        if(a==150){rpgCheck((lv&1)!=0,"the labyrinth is 80 blocks wide");rpgCheck((lv&2)!=0,"its walls stand at least nine blocks high");rpgCheck((lv&32)!=0,"the entrance is open before anyone walks in");}
        if(a==165)command(c,"gamemode spectator");
        if(a==170)command(c,"tp @s 536 -22 112 180 38");
        if(a==230)capture(c,"labyrinth-overview.png");
        if(a==235)command(c,"gamemode creative");
        if(a==240)command(c,"tp @s 516 -48 62 210 32");
        if(a==280)capture(c,"labyrinth-corridor.png");
        if(a==290){command(c,"aetheria labyrinth go -6");}
        if(a==300){command(c,"gamemode survival");command(c,"effect give @s minecraft:resistance 999 4 true");command(c,"effect give @s minecraft:regeneration 999 3 true");}
        if(a==320)command(c,"aetheria labyrinth go 5");
        if(a==420)command(c,"aetheria labyrinth info");
        if(a==440){rpgCheck((lv&4)!=0,"walking in holds the player");rpgCheck((lv&8)!=0,"roots close the entrance");rpgCheck((lv&16)!=0,"the Naja wakes at the heart");}
        if(a==445)command(c,"tp @s ~ ~ ~ ~180 5");
        if(a==470)capture(c,"labyrinth-roots.png");
        // Sai pelas raízes (teleporte para além delas), por cima do muro (direto para cima) e para longe.
        if(a==480)command(c,"aetheria labyrinth go -10");
        if(a==520)command(c,"aetheria labyrinth info");
        if(a==540)rpgCheck((lv&4)!=0&&(lv&64)!=0,"stepping past the roots pulls the player back inside");
        if(a==545)Aetheria.LOGGER.info("[LabyrinthQA] client at {}",c.player.getBlockPos());
        if(a==550)command(c,"tp @s ~ ~25 ~");
        if(a==580)command(c,"aetheria labyrinth info");
        if(a==590){rpgCheck((lv&64)!=0,"climbing over the walls pulls the player back");Aetheria.LOGGER.info("[LabyrinthQA] client at {}",c.player.getBlockPos());}
        if(a==600)command(c,"tp @s ~120 ~ ~120");
        if(a==640){command(c,"aetheria labyrinth info");}
        if(a==660){rpgCheck((lv&4)!=0&&(lv&64)!=0,"a far teleport cannot leave the labyrinth either");Aetheria.LOGGER.info("[LabyrinthQA] client at {}",c.player.getBlockPos());}
        if(a==680)command(c,"damage @e[type=aetheria:forest_beast,limit=1] 2000 minecraft:player_attack by @s");
        if(a==760)command(c,"aetheria labyrinth info");
        if(a==780){rpgCheck((lv&4)==0&&(lv&16)==0,"once the Naja falls the player is free");rpgCheck((lv&32)!=0&&(lv&8)==0,"the roots part from the entrance");}
        if(a==790)command(c,"aetheria labyrinth go -12");
        if(a==850){command(c,"aetheria labyrinth info");}
        if(a==870){rpgCheck((lv&4)==0&&(lv&16)==0&&(lv&64)==0,"walking out of a beaten labyrinth is allowed and it stays quiet");Aetheria.LOGGER.info("[LabyrinthQA] client at {}",c.player.getBlockPos());}
        if(a==880)command(c,"tp @s ~ ~4 ~ ~180 20");
        if(a==920)capture(c,"labyrinth-open.png");
        if(a==940){Aetheria.LOGGER.info("[RpgQA] COMPLETE failed={}",lockFailed);c.scheduleStop();}
    }
    private int lairAge;
    private void lairs(MinecraftClient c){
        c.inGameHud.getChatHud().clear(false);
        if(c.currentScreen instanceof net.minecraft.client.gui.screen.GameMenuScreen||c.currentScreen instanceof com.aetheria.client.CharacterScreen)c.setScreen(null);
        if(tick==20)net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.aetheria.network.CharacterActionPayload("create","warrior","human"));
        if(tick==40){c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);command(c,"gamemode creative");command(c,"time set noon");command(c,"gamerule doDaylightCycle false");command(c,"gamerule doMobSpawning false");command(c,"gamerule sendCommandFeedback false");}
        if(tick<80)return;
        int a=++lairAge;
        String[] ids={"arena_minotauro","labirinto_naja"};
        for(int i=0;i<2;i++){int base=20+i*600,x=300+i*200;
            if(a==base){command(c,"tp @s "+x+" -40 -40 0 30");}
            if(a==base+70)command(c,"place structure aetheria:"+ids[i]+" "+x+" -61 0");
            if(a==base+90){command(c,"tp @s "+(x+16)+" -30 -10 0 45");}
            if(a==base+110)capture(c,"lair-"+ids[i]+".png");
            if(a==base+120){command(c,"gamemode survival");command(c,"effect give @s minecraft:resistance 999 3 true");command(c,"effect give @s minecraft:regeneration 999 3 true");
                command(c,"aetheria treasure");}
            if(a==base+260){var b=c.world.getEntitiesByClass(com.aetheria.lair.BeastBossEntity.class,c.player.getBoundingBox().expand(48),e->e.isAlive()).stream().findFirst().orElse(null);
                rpgCheck(b!=null&&b.kind()==i,(i==0?"the Minotaur":"the Naja")+" awakens when a player enters the lair");if(b!=null)c.player.lookAt(net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES,b.getEyePos());capture(c,"lair-"+ids[i]+"-boss.png");}
            if(a==base+380)capture(c,"lair-"+ids[i]+"-fight.png");
            if(a==base+400){command(c,"damage @e[type=aetheria:forest_beast,limit=1] 2000 minecraft:player_attack by @s");}
            if(a==base+460){command(c,"gamemode creative");command(c,"tp @s ~ ~ ~-30");}
            if(a==base+500){command(c,"gamemode survival");command(c,"tp @s ~ ~ ~30");}
            if(a==base+580){rpgCheck(c.world.getEntitiesByClass(com.aetheria.lair.BeastBossEntity.class,c.player.getBoundingBox().expand(48),e->e.isAlive()).isEmpty(),"a beaten lair stays quiet");command(c,"gamemode creative");}}
        if(a==1240){Aetheria.LOGGER.info("[RpgQA] COMPLETE failed={}",lockFailed);c.scheduleStop();}
    }
    private int cryAge;
    /** Uma Cripta Esquecida natural num mundo novo: relatório do layout, capturas das salas, depois o Sineiro desperta e cai. */
    private void crypts(MinecraftClient c){
        c.inGameHud.getChatHud().clear(false);
        if(c.currentScreen instanceof net.minecraft.client.gui.screen.GameMenuScreen||c.currentScreen instanceof com.aetheria.client.CharacterScreen)c.setScreen(null);
        if(tick==20)net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.aetheria.network.CharacterActionPayload("create","warrior","human"));
        if(tick==40){c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);command(c,"gamemode spectator");command(c,"time set noon");command(c,"gamerule doDaylightCycle false");command(c,"gamerule doMobSpawning false");command(c,"gamerule sendCommandFeedback false");}
        if(tick<80)return;
        int a=++cryAge;
        if(a==20)command(c,"aetheria lairscan aetheria:cripta_esquecida");
        if(a==340)command(c,"aetheria lairhere aetheria:cripta_esquecida");
        if(a==440)command(c,"aetheria crypt tp outside");
        if(a==460)capture(c,"crypt-surface.png");
        if(a==470)command(c,"aetheria crypt report");
        if(a==500){int lv=c.player.experienceLevel; // definido por /aetheria crypt report: peças, +1000 com a escadaria e o Salão do Sino
            rpgCheck(lv%1000>=10,"a natural crypt is laid out in many pieces ("+lv%1000+")");
            rpgCheck(lv>=1000,"the stairway down and the Bell Hall are always placed");
            command(c,"effect give @s minecraft:night_vision 9999 0 true");command(c,"aetheria crypt tp stairs");}
        if(a==530)capture(c,"crypt-stairwell.png");
        if(a==540)command(c,"aetheria crypt tp ante");
        if(a==580)capture(c,"crypt-antechamber.png");
        for(int i=0;i<6;i++){if(a==590+i*50)command(c,"aetheria crypt tp room "+i);if(a==630+i*50)capture(c,"crypt-room-"+i+".png");}
        if(a==900)command(c,"aetheria crypt tp hall");
        if(a==940)capture(c,"crypt-bell-hall.png");
        if(a==950){command(c,"gamemode survival");command(c,"effect give @s minecraft:resistance 999 3 true");command(c,"effect give @s minecraft:regeneration 999 3 true");command(c,"aetheria treasure");}
        if(a==1090){var b=c.world.getEntitiesByClass(com.aetheria.lair.BeastBossEntity.class,c.player.getBoundingBox().expand(48),e->e.isAlive()).stream().findFirst().orElse(null);
            rpgCheck(b!=null&&b.kind()==2,"the Crypt Bellringer awakens beside its treasure");if(b!=null)c.player.lookAt(net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES,b.getEyePos());capture(c,"crypt-bellringer.png");}
        if(a==1200){var b=c.world.getEntitiesByClass(com.aetheria.lair.BeastBossEntity.class,c.player.getBoundingBox().expand(48),e->e.isAlive()).stream().findFirst().orElse(null);
            if(b!=null)c.player.lookAt(net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES,b.getEyePos());capture(c,"crypt-bellringer-fight.png");}
        if(a==1300){var b=c.world.getEntitiesByClass(com.aetheria.lair.BeastBossEntity.class,c.player.getBoundingBox().expand(48),e->e.isAlive()).stream().findFirst().orElse(null);
            if(b!=null)c.player.lookAt(net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES,b.getEyePos());capture(c,"crypt-bellringer-fight-2.png");}
        if(a==1320)command(c,"damage @e[type=aetheria:forest_beast,limit=1] 2000 minecraft:player_attack by @s");
        if(a==1380){command(c,"gamemode creative");command(c,"tp @s ~ ~ ~-30");}
        if(a==1420){command(c,"gamemode survival");command(c,"tp @s ~ ~ ~30");}
        if(a==1520){rpgCheck(c.world.getEntitiesByClass(com.aetheria.lair.BeastBossEntity.class,c.player.getBoundingBox().expand(48),e->e.isAlive()).isEmpty(),"a beaten crypt stays quiet");command(c,"gamemode creative");}
        if(a==1540){Aetheria.LOGGER.info("[RpgQA] COMPLETE failed={}",lockFailed);c.scheduleStop();}
    }
    private int gtAge,gx,gz,gOre=-1,gStone;
    private void key(net.minecraft.client.option.KeyBinding k,boolean down){var bound=net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper.getBoundKeyOf(k);net.minecraft.client.option.KeyBinding.setKeyPressed(bound,down);if(down)net.minecraft.client.option.KeyBinding.onKeyPressed(bound);}
    private void give(MinecraftClient c,String... ids){command(c,"clear @s");for(var id:ids)command(c,"give @s aetheria:"+id);}
    /** Anéis e máscaras: Alt+E abre a tela de acessórios, E sozinho o inventário; dez anéis e uma máscara equipados, seus poderes aplicados; equipamento de gema, minérios. */
    private void gear(MinecraftClient c){
        c.inGameHud.getChatHud().clear(false);
        if(c.currentScreen instanceof net.minecraft.client.gui.screen.GameMenuScreen||c.currentScreen instanceof com.aetheria.client.CharacterScreen)c.setScreen(null);
        if(tick==20)net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.aetheria.network.CharacterActionPayload("create","warrior","human"));
        if(tick==40){c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);command(c,"gamemode survival");command(c,"time set noon");command(c,"gamerule doDaylightCycle false");command(c,"gamerule doMobSpawning false");command(c,"gamerule sendCommandFeedback false");command(c,"effect give @s minecraft:resistance 9999 4 true");}
        if(tick<80)return;
        int a=++gtAge;var acc=com.aetheria.accessory.Accessories.ITEMS.keySet().toArray(new String[0]);
        if(a==10)give(c,acc);
        if(a==50){key(com.aetheria.client.accessory.AccessoryClient.modifier,true);key(c.options.inventoryKey,true);}
        if(a==52){key(c.options.inventoryKey,false);}
        if(a==70){key(com.aetheria.client.accessory.AccessoryClient.modifier,false);
            rpgCheck(c.currentScreen instanceof com.aetheria.client.accessory.AccessoryScreen,"holding the accessory key and pressing E opens the rings and mask screen");capture(c,"gear-accessories-empty.png");}
        if(a==80&&c.currentScreen instanceof com.aetheria.client.accessory.AccessoryScreen s){var h=s.getScreenHandler();int moved=0;boolean mask=false;
            for(var slot:h.slots){if(slot.inventory!=c.player.getInventory()||!slot.hasStack())continue;var st=slot.getStack();boolean m=com.aetheria.accessory.Accessories.mask(st);
                if(m&&mask||!m&&moved>=10)continue;c.interactionManager.clickSlot(h.syncId,slot.id,0,net.minecraft.screen.slot.SlotActionType.QUICK_MOVE,c.player);if(m)mask=true;else moved++;}}
        if(a==110)capture(c,"gear-accessories-worn.png");
        if(a==120){c.player.closeHandledScreen();command(c,"aetheria accessories");}
        if(a==140){int lv=c.player.experienceLevel;rpgCheck(lv/100==11,"ten rings and a mask stay in their slots ("+lv/100+" worn)");rpgCheck(lv%100==11,"each worn ring and the mask grant their power ("+lv%100+" powers)");}
        if(a==150)key(c.options.inventoryKey,true);
        if(a==152)key(c.options.inventoryKey,false);
        if(a==170){rpgCheck(c.currentScreen instanceof net.minecraft.client.gui.screen.ingame.InventoryScreen,"E alone still opens the normal inventory");capture(c,"gear-inventory-button.png");}
        if(a==180){c.setScreen(null);for(String slot:new String[]{"head","chest","legs","feet"}){String piece=switch(slot){case "head"->"helmet";case "chest"->"chestplate";case "legs"->"leggings";default->"boots";};command(c,"item replace entity @s armor."+slot+" with aetheria:ruby_"+piece);}
            command(c,"item replace entity @s weapon.mainhand with aetheria:ruby_sword");c.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_FRONT);c.player.setPitch(0);}
        if(a==200)command(c,"aetheria accessories");
        if(a==220){rpgCheck(c.player.experienceLevel%100==12,"a full ruby suit adds its set bonus ("+c.player.experienceLevel%100+")");
            rpgCheck(com.aetheria.client.accessory.AccessoryClient.mask(c.player.getId())!=null,"the worn mask reaches the client to be drawn");c.options.hudHidden=true;}
        if(a==240)capture(c,"gear-mask-ruby-front.png");
        if(a==250){c.player.setYaw(c.player.getYaw()+40);}
        if(a==270)capture(c,"gear-mask-ruby-side.png");
        String[] mats={"copper","amethyst","emerald","topaz","sapphire","ruby","obsidian"};
        // Cada máscara usada, uma depois da outra, no rosto.
        for(int m=0;m<6;m++){int t=290+m*40;String[] masks={"wolf","bear","owl","fox","dragon","kraken"};
            if(a==t){c.player.setYaw(c.player.getYaw()-40);for(int i=0;i<4;i++)command(c,"item replace entity @s armor."+new String[]{"head","chest","legs","feet"}[i]+" with aetheria:"+mats[m]+"_"+new String[]{"helmet","chestplate","leggings","boots"}[i]);
                command(c,"aetheria accessories");}
            if(a==t+5){command(c,"give @s aetheria:mask_"+masks[m]);}
            if(a==t+8)com.aetheria.client.accessory.AccessoryClient.open();
            if(a==t+14&&c.currentScreen instanceof com.aetheria.client.accessory.AccessoryScreen s){var h=s.getScreenHandler();
                c.interactionManager.clickSlot(h.syncId,com.aetheria.accessory.Accessories.MASK,0,net.minecraft.screen.slot.SlotActionType.QUICK_MOVE,c.player);
                var want=com.aetheria.accessory.Accessories.ITEMS.get("mask_"+masks[m]);
                for(var slot:h.slots)if(slot.inventory==c.player.getInventory()&&slot.getStack().isOf(want)){c.interactionManager.clickSlot(h.syncId,slot.id,0,net.minecraft.screen.slot.SlotActionType.QUICK_MOVE,c.player);break;}}
            if(a==t+18)c.player.closeHandledScreen();
            if(a==t+30){c.options.hudHidden=true;capture(c,"gear-armour-"+mats[m]+".png");}}
        if(a==540){c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);c.options.hudHidden=false;
            var list=new java.util.ArrayList<String>();for(var m:mats)for(var p:new String[]{"sword","pickaxe","axe","shovel","bow"})list.add(m+"_"+p);give(c,list.toArray(new String[0]));}
        if(a==570)c.setScreen(new net.minecraft.client.gui.screen.ingame.InventoryScreen(c.player));
        if(a==590)capture(c,"gear-tools.png");
        if(a==600){c.setScreen(null);var list=new java.util.ArrayList<String>();for(var m:mats)for(var p:new String[]{"helmet","chestplate","leggings","boots"})list.add(m+"_"+p);
            for(var g:new String[]{"ruby","sapphire","topaz","ruby_ore","sapphire_ore","topaz_ore","deepslate_ruby_ore"})list.add(g);give(c,list.toArray(new String[0]));}
        if(a==630)c.setScreen(new net.minecraft.client.gui.screen.ingame.InventoryScreen(c.player));
        if(a==650)capture(c,"gear-armour-gems.png");
        if(a==660){c.setScreen(null);give(c,acc);}
        if(a==690)c.setScreen(new net.minecraft.client.gui.screen.ingame.InventoryScreen(c.player));
        if(a==700&&c.currentScreen instanceof net.minecraft.client.gui.screen.ingame.InventoryScreen inv){var h=inv.getScreenHandler();var slot=h.slots.stream().filter(s->s.hasStack()&&com.aetheria.accessory.Accessories.ring(s.getStack())).findFirst().orElse(null);
            // passa o mouse sobre um anel para ver o tooltip
            if(slot!=null){var acc2=(com.aetheria.mixin.HandledScreenAccessor)inv;double sc=c.getWindow().getScaleFactor();
                org.lwjgl.glfw.GLFW.glfwSetCursorPos(c.getWindow().getHandle(),(acc2.aetheria$x()+slot.x+8)*sc,(acc2.aetheria$y()+slot.y+8)*sc);}}
        if(a==720)capture(c,"gear-rings-tooltip.png");
        // Minérios: coloca um piso de pedra e faz crescer nele um veio de cada gema nova.
        if(a==730){c.setScreen(null);command(c,"gamemode creative");gx=c.player.getBlockX();gz=c.player.getBlockZ();
            command(c,"fill "+(gx-6)+" 2 "+(gz-6)+" "+(gx+6)+" 10 "+(gz+6)+" minecraft:stone");command(c,"fill "+(gx-6)+" -8 "+(gz-6)+" "+(gx+6)+" 1 "+(gz+6)+" minecraft:deepslate");}
        if(a==750){command(c,"place feature aetheria:ruby_ore "+gx+" 6 "+gz);command(c,"place feature aetheria:sapphire_ore "+(gx+3)+" 6 "+(gz+3));command(c,"place feature aetheria:topaz_ore "+(gx-3)+" 6 "+(gz-3));command(c,"place feature aetheria:ruby_ore "+gx+" -3 "+gz);command(c,"place feature aetheria:topaz_ore "+(gx+3)+" -3 "+(gz-3));}
        // Os veios de minério são gravados no chunk sem atualizações de bloco, como na geração do mundo: afaste-se e volte para o cliente recarregá-lo.
        if(a>=790&&a<2400&&gOre<0&&a%200==50)command(c,"tp @s "+(gx+400)+" -55 "+gz);
        if(a>=790&&a<2400&&gOre<0&&a%200==130)command(c,"tp @s "+gx+" -55 "+(gz-12));
        if(a>=790&&a<2400&&gOre<0&&a%200==190){int[] n=new int[4];String[] ids={"ruby_ore","sapphire_ore","topaz_ore","deepslate_ruby_ore"};
            for(var at:net.minecraft.util.math.BlockPos.iterate(gx-7,-9,gz-7,gx+7,11,gz+7)){var id=net.minecraft.registry.Registries.BLOCK.getId(c.world.getBlockState(at).getBlock()).getPath();
                if(id.endsWith("topaz_ore"))n[2]++;else for(int i=0;i<4;i++)if(id.equals(ids[i]))n[i]++;if(id.equals("stone"))gStone++;}
            if(a%200==10)Aetheria.LOGGER.info("[GearQA] scan at {} {} player={} stone={} ores={}",gx,gz,c.player.getBlockPos(),gStone,java.util.Arrays.toString(n));gStone=0;
            if(!(n[0]>0&&n[1]>0&&n[2]>0&&n[3]>0)&&a<2380)return; // o servidor pode ainda estar ocupado construindo as cidades
            gOre=a;rpgCheck(n[0]>0&&n[1]>0&&n[2]>0&&n[3]>0,"ruby, sapphire and topaz ore veins grow in stone and deepslate ("+java.util.Arrays.toString(n)+")");
            // Corta o bloco ao meio para ver os veios.
            command(c,"fill "+(gx-6)+" -8 "+(gz-6)+" "+(gx+6)+" 10 "+(gz-1)+" minecraft:air");command(c,"tp @s "+(gx+.5)+" 2 "+(gz-9.5)+" 0 15");}
        if(gOre>0&&a==gOre+80)capture(c,"gear-ores.png");
        if(gOre>0&&a==gOre+90){command(c,"item replace entity @s hotbar.0 with aetheria:ruby_bow");command(c,"item replace entity @s hotbar.1 with aetheria:dawn_bow");command(c,"give @s minecraft:arrow 16");c.player.getInventory().selectedSlot=0;c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);}
        if(gOre>0&&a>=gOre+100&&a<gOre+300){int k=(a-gOre-100)%50;c.options.useKey.setPressed(k<30);
            if(a==gOre+150||a==gOre+200)c.player.getInventory().selectedSlot=a==gOre+150?0:1;
            if(a==gOre+200||a==gOre+250)c.options.setPerspective(a==gOre+200?net.minecraft.client.option.Perspective.FIRST_PERSON:net.minecraft.client.option.Perspective.THIRD_PERSON_FRONT);
            if(a==gOre+150)c.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_FRONT);
            if(k%10==6)Aetheria.LOGGER.info("[GearQA] bow t={} slot={} held={} using={} active={} useTicks={}",a-gOre,c.player.getInventory().selectedSlot,c.player.getMainHandStack().getItem(),c.player.isUsingItem(),c.player.getActiveItem().getItem(),c.player.getItemUseTime());
            if(k==6)capture(c,"gear-bow-draw-early-"+(a-gOre)+".png");if(k==26)capture(c,"gear-bow-draw-full-"+(a-gOre)+".png");}
        if(gOre>0&&a==gOre+300){c.options.useKey.setPressed(false);c.options.hudHidden=false;Aetheria.LOGGER.info("[RpgQA] COMPLETE failed={}",lockFailed);c.scheduleStop();}
    }

    // ---------------------------------------------------------------- QA de otimização (perf-)
    private int pfAge,pfBuilt=-1,pfStage=-1,pfStageAt,pfFrames,pfCityFrames;private long pfFpsSum,pfCityFps;
    /** Roda uma checagem por um comando perf do servidor e lê a resposta no nível de XP alguns segundos depois. */
    private void perfAsk(MinecraftClient c,String what){command(c,"aetheria perf "+what);}
    private void perfStage(int stage,int at){pfStage=stage;pfStageAt=at;}
    private void perf(MinecraftClient c){
        c.inGameHud.getChatHud().clear(false);
        if(c.currentScreen instanceof net.minecraft.client.gui.screen.GameMenuScreen||c.currentScreen instanceof com.aetheria.client.CharacterScreen)c.setScreen(null);
        if(tick==20)net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.aetheria.network.CharacterActionPayload("create","warrior","human"));
        if(tick==40){c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);command(c,"gamemode creative");command(c,"time set noon");command(c,"gamerule doDaylightCycle false");command(c,"gamerule doMobSpawning false");command(c,"gamerule sendCommandFeedback false");
            // Frames sem limite: um limite de 60 fps esconde todo custo de renderização.
            c.options.getEnableVsync().setValue(false);c.options.getMaxFps().setValue(260);}
        if(tick<80)return;
        int a=++pfAge,lv=c.player.experienceLevel;
        if(a==20)perfAsk(c,"noise");
        if(a==80){rpgCheck(lv==1,"climate noise at vanilla scale and TerraBlender regions at "+com.aetheria.AetheriaPreLaunch.REGION_SIZE);perfAsk(c,"biomes");}
        // A amostragem offline (clima vanilla, regiões em 2) deixa isto perto de 100-120; o clima dobrado dava 155-176.
        if(a==200){rpgCheck(lv>=48&&lv<150,"biome runs along four 6 km lines average "+lv+" blocks (vanilla scale)");perfAsk(c,"tick reset");}
        // As quatro cidades, e depois a capital, se constroem sozinhas num mundo novo: espera pela capital.
        if(pfBuilt<0){
            if(a<240)return;
            if(c.player.getAbilities().allowFlying)c.player.getAbilities().flying=true;
            if(a>60000){rpgCheck(false,"cities and capital built in time");Aetheria.LOGGER.info("[RpgQA] COMPLETE failed={}",lockFailed);c.scheduleStop();return;}
            if(a%300==0)command(c,"aetheria capital report");
            if(a%300==40&&lv>=100000){pfBuilt=a;perfAsk(c,"tick");}
            return;
        }
        int b=a-pfBuilt;
        if(b==60){rpgCheck(lv<5000,"worst server tick while the cities and capital were built: "+lv+" ms");perfAsk(c,"tick reset");command(c,"aetheria capital tp overview");}
        if(b==160){c.options.hudHidden=true;capture(c,"perf-capital-overview.png");c.options.hudHidden=false;}
        // A própria capital: frames e ticks do servidor sobre a cidade com seus cidadãos, a partir da visão geral.
        if(b==180)perfAsk(c,"tick reset");
        if(b>=180&&b<480){pfCityFps+=c.getCurrentFps();pfCityFrames++;}
        if(b==480){Aetheria.LOGGER.info("[PerfQA] capital avgFps={} citizens={}",pfCityFps/Math.max(1,pfCityFrames),c.world.getEntitiesByClass(com.aetheria.entity.CitizenEntity.class,c.player.getBoundingBox().expand(128),e->true).size());perfAsk(c,"tick");}
        // Fauna: uma floresta vanilla de dia, a mesma à noite, depois dois biomas de reino que acabaram de ganhar fauna própria.
        // Cada visita começa 3 km mais a leste, em terra nunca gerada: os animais vanilla aparecem com os chunks novos, como no jogo.
        String[][] visits={{"minecraft:forest","day"},{"minecraft:forest","midnight"},{"aetheria:mata_fechada","day"},{"aetheria:dunas_de_ossos,aetheria:charco_profundo,aetheria:selva_esmeralda,aetheria:desfiladeiro_rubro","day"},{"aetheria:prism_forest,aetheria:moonlit_forest","day"}};
        if(b==500)perfStage(0,b);
        if(pfStage>=0&&pfStage<visits.length){
            int s=b-pfStageAt;var v=visits[pfStage];
            if(s==1){command(c,"gamerule doMobSpawning false");command(c,"time set "+v[1]);if(pfStage!=1)command(c,"tp @s ~3000 200 ~");}
            if(s==20)perfAsk(c,"goto "+v[0]);
            if(s==600){rpgCheck(lv==1,"found "+v[0]);c.player.getAbilities().flying=false;command(c,"gamerule doMobSpawning true");perfAsk(c,"tick reset");}
            if(s==2600)perfAsk(c,"spawns 96");
            if(s==2660){
                int custom=lv/1000,vanilla=lv%1000;
                Aetheria.LOGGER.info("[PerfQA] visit {} {} custom={} vanilla={}",v[0],v[1],custom,vanilla);
                if(pfStage==0||pfStage==2)rpgCheck(custom>0&&vanilla>=custom/2,v[0]+" land creatures: Aetheria ("+custom+") without crowding out vanilla animals ("+vanilla+")");
                if(pfStage==1)rpgCheck(custom+vanilla>0,"forest at night keeps its wildlife ("+custom+"+"+vanilla+")");
                if(pfStage>=3)rpgCheck(custom+vanilla>0,v[0]+" has wildlife ("+custom+"+"+vanilla+")");
                c.options.hudHidden=true;capture(c,"perf-wildlife-"+pfStage+".png");c.options.hudHidden=false;
                perfAsk(c,"tick");
            }
            if(s==2720){rpgCheck(lv<1000,"worst tick while wildlife spawned around "+v[0]+": "+lv+" ms");perfStage(pfStage+1,b);}
            return;
        }
        // Renderização: quarenta criaturas, dois chefes de reino, o leviatã, a serpente da maré e um NPC da história à vista.
        if(pfStage==visits.length){
            int s=b-pfStageAt;
            if(s==1){command(c,"gamerule doMobSpawning false");command(c,"kill @e[type=!player]");command(c,"time set noon");command(c,"tp @s ~ ~6 ~ 0 20");c.player.getAbilities().flying=true;}
            if(s==20){
                int n=0;for(var spec:com.aetheria.wildlife.CreatureCatalog.SPECS){if(spec.aquatic()||spec.flying())continue;if(n>=40)break;double ang=n*Math.PI*2/40,r=8+(n%3)*4;command(c,String.format(java.util.Locale.ROOT,"summon aetheria:%s ~%.1f ~ ~%.1f {PersistenceRequired:1b,Invulnerable:1b}",spec.id(),Math.cos(ang)*r*.6,8+Math.abs(Math.sin(ang))*r));n++;}
                command(c,"summon aetheria:astral_sentinel ~-6 ~ ~22 {NoAI:1b}");command(c,"summon aetheria:cinder_archon ~6 ~ ~22 {NoAI:1b}");command(c,"summon aetheria:tide_serpent ~0 ~2 ~14");command(c,"summon aetheria:abyssal_leviathan ~0 ~3 ~34 {NoAI:1b}");command(c,"aetheria npc spawn iara");
            }
            if(s>=120&&s<720){pfFpsSum+=c.getCurrentFps();pfFrames++;}
            if(s==280)command(c,"tp @s ~ ~9 ~-14 0 32");if(s==300){c.options.hudHidden=true;capture(c,"perf-render-crowd.png");c.options.hudHidden=false;}
            if(s==720){
                int fps=(int)(pfFpsSum/Math.max(1,pfFrames));var crowd=c.world.getEntitiesByClass(net.minecraft.entity.mob.MobEntity.class,c.player.getBoundingBox().expand(64),e->true);int shown=crowd.size();
                {var present=new java.util.HashSet<String>();for(var e:crowd)present.add(net.minecraft.registry.Registries.ENTITY_TYPE.getId(e.getType()).getPath());var missing=new java.util.ArrayList<String>();int k=0;for(var spec:com.aetheria.wildlife.CreatureCatalog.SPECS){if(spec.aquatic()||spec.flying())continue;if(k++>=40)break;if(!present.contains(spec.id()))missing.add(spec.id());}
                 Aetheria.LOGGER.info("[PerfQA] crowd missing={}",missing);}
                Aetheria.LOGGER.info("[PerfQA] render crowd mobs={} avgFps={}",shown,fps);
                var kinds=new java.util.TreeMap<String,Integer>();int live=0;
                for(var q:((com.aetheria.mixin.ParticleManagerAccessor)c.particleManager).aetheria$particles().values())for(var pt:q){kinds.merge(pt.getClass().getSimpleName(),1,Integer::sum);live++;}
                Aetheria.LOGGER.info("[PerfQA] particles live={} byClass={}",live,kinds);
                rpgCheck(shown>=40,"a crowd of "+shown+" animated mobs is in view");rpgCheck(fps>=20,"crowd renders at "+fps+" fps");
                perfAsk(c,"tick");
            }
            if(s==760)command(c,"foeqa crypts");
            if(s==780){rpgCheck(lv<1000,"worst tick with the crowd: "+lv+" ms");Aetheria.LOGGER.info("[RpgQA] COMPLETE failed={}",lockFailed);c.scheduleStop();}
        }
    }
    private int cpAge,cpReady=-1;
    private com.aetheria.entity.CitizenEntity keeper(MinecraftClient c,String word){return citizens(c,20).stream().filter(e->e.getCustomName()!=null&&e.getCustomName().getString().contains(word)).findFirst().orElse(null);}
    /** Valcoroa: construída num mundo novo, seu nome ao entrar, casas densas de todas as alturas, os grandes lugares, lojas com lojistas que negociam. */
    private void capital(MinecraftClient c){
        c.inGameHud.getChatHud().clear(false);
        if(c.currentScreen instanceof net.minecraft.client.gui.screen.GameMenuScreen||c.currentScreen instanceof com.aetheria.client.CharacterScreen)c.setScreen(null);
        if(tick==20)net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.aetheria.network.CharacterActionPayload("create","warrior","human"));
        if(tick==40){c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);command(c,"gamemode creative");command(c,"time set noon");command(c,"gamerule doDaylightCycle false");command(c,"gamerule doMobSpawning false");command(c,"gamerule sendCommandFeedback false");}
        if(tick<80)return;
        if(c.player.getAbilities().allowFlying&&!(c.currentScreen instanceof net.minecraft.client.gui.screen.ingame.MerchantScreen))c.player.getAbilities().flying=true;
        int a=++cpAge;
        if(cpReady<0){
            if(a>56000){rpgCheck(false,"the capital is built in time");Aetheria.LOGGER.info("[RpgQA] COMPLETE failed={}",lockFailed);c.scheduleStop();return;}
            if(a%300==0)command(c,"aetheria capital report");
            if(a%300==40){int lv=c.player.experienceLevel;if(lv>=100000){cpReady=a;command(c,"aetheria capital tp overview");}else if(lv>0&&a%1200==40)command(c,"aetheria capital tp overview");}
            return;
        }
        int b=a-cpReady;c.options.hudHidden=true;
        if(b==100)capture(c,"capital-overview.png");
        if(b==110)command(c,"aetheria capital tp gate");
        if(b==170)capture(c,"capital-gate.png");
        if(b==180){c.options.hudHidden=false;command(c,"aetheria capital tp inside");}
        if(b>180&&b<240&&"Valcoroa".equals(com.aetheria.client.CityTitleHud.current())&&cpTitle<0){cpTitle=b;c.options.hudHidden=false;}
        if(b>=180&&b<=215)c.options.hudHidden=false;
        if(b==215){capture(c,"capital-title.png");}
        if(b==240)rpgCheck(cpTitle>0,"entering Valcoroa shows its name");
        if(b==250)command(c,"aetheria capital tp high");
        if(b==320)capture(c,"capital-high.png");
        if(b==330)command(c,"aetheria capital tp plaza");
        if(b==400)capture(c,"capital-plaza.png");
        String[] places={"palace","temple","market","park","wall"};
        for(int i=0;i<places.length;i++){if(b==410+i*70)command(c,"aetheria capital tp "+places[i]);if(b==470+i*70)capture(c,"capital-"+places[i]+".png");}
        for(int i=0;i<4;i++){if(b==760+i*60)command(c,"aetheria capital tp street "+i);if(b==810+i*60)capture(c,"capital-street-"+i+".png");}
        for(int i=0;i<8;i++){if(b==1000+i*60)command(c,"aetheria capital tp lot "+(i*47+3));if(b==1050+i*60)capture(c,"capital-lot-"+i+".png");}
        // Dentro de cada uma das sete lojas; a essa altura os lojistas estão nos balcões.
        for(int i=0;i<7;i++){if(b==1500+i*80)command(c,"aetheria capital tp shop "+i);if(b==1560+i*80)capture(c,"capital-shop-"+i+".png");}
        if(b==2080){command(c,"aetheria capital report");}
        if(b==2110){int lv=c.player.experienceLevel;rpgCheck(lv%1000>=250,"a dense city: at least 250 lots of houses and shops ("+lv%1000+")");rpgCheck(lv/1000%100==7,"all seven shops have their keeper behind the counter ("+lv/1000%100+")");}
        if(b==2120){command(c,"aetheria capital tp plaza");}
        if(b==2180){int smoke=0,frames,stands,banners=0,lamps=0;var o=c.player.getBlockPos();
            for(var at:net.minecraft.util.math.BlockPos.iterate(o.getX()-120,o.getY()-6,o.getZ()-140,o.getX()+120,o.getY()+40,o.getZ()+100)){var st=c.world.getBlockState(at);
                if(st.isOf(net.minecraft.block.Blocks.CAMPFIRE))smoke++;else if(st.getBlock() instanceof net.minecraft.block.AbstractBannerBlock)banners++;else if(st.isOf(net.minecraft.block.Blocks.LANTERN))lamps++;}
            var box=c.player.getBoundingBox().expand(130,40,130);
            frames=c.world.getEntitiesByClass(net.minecraft.entity.decoration.ItemFrameEntity.class,box,e->true).size();stands=c.world.getEntitiesByClass(net.minecraft.entity.decoration.ArmorStandEntity.class,box,e->true).size();
            var folk=c.world.getEntitiesByClass(com.aetheria.entity.CitizenEntity.class,box,e->e.isAlive());
            rpgCheck(smoke>=200,"hundreds of houses, each with a smoking chimney ("+smoke+")");
            rpgCheck(banners>=40,"banners in Valcoroa's arms on towers, gates and the plaza ("+banners+")");
            rpgCheck(lamps>=300,"lit streets, doors and rooms ("+lamps+" lanterns)");
            rpgCheck(frames>=60&&stands>=13,"goods on show: item frames and armour stands in gem armour ("+frames+" frames, "+stands+" stands)");
            rpgCheck(folk.size()>=35,"a crowded capital ("+folk.size()+" citizens)");}
        // Comércio: o joalheiro vende anéis e máscaras, e dá para comprar um anel.
        if(b==2210)cpShop=0;
        if(b>=2210&&b<2900&&cpShop>=0&&cpShop<7){int k=b-2210-cpShop*90;
            if(k==0)command(c,"aetheria capital tp shop "+cpShop);
            if(k==40){var e=keeper(c,"Joalheir");if(e!=null&&e.distanceTo(c.player)<12){var d=c.player.getPos().subtract(e.getPos()).multiply(1,0,1).normalize().multiply(2.2);
                command(c,"tp @s "+(e.getX()+d.x)+" "+e.getY()+" "+(e.getZ()+d.z));cpFound=true;}}
            if(k==60&&cpFound){var e=keeper(c,"Joalheir");if(e!=null){c.player.lookAt(net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES,e.getEyePos());c.interactionManager.interactEntity(c.player,e,net.minecraft.util.Hand.MAIN_HAND);}}
            if(k==80){if(cpFound)cpShop=99;else cpShop++;}}
        if(b==2900){var ok=c.currentScreen instanceof net.minecraft.client.gui.screen.ingame.MerchantScreen m&&m.getScreenHandler().getRecipes().size()>=19;
            rpgCheck(ok,"the jeweller opens a shop of rings and masks");capture(c,"capital-jeweler-trade.png");
            command(c,"give @s minecraft:emerald 64");}
        if(b==2920&&c.currentScreen instanceof net.minecraft.client.gui.screen.ingame.MerchantScreen m){var h=m.getScreenHandler();
            h.setRecipeIndex(0);h.switchTo(0);c.getNetworkHandler().sendPacket(new net.minecraft.network.packet.c2s.play.SelectMerchantTradeC2SPacket(0));}
        if(b==2940&&c.currentScreen instanceof net.minecraft.client.gui.screen.ingame.MerchantScreen m)c.interactionManager.clickSlot(m.getScreenHandler().syncId,2,0,net.minecraft.screen.slot.SlotActionType.QUICK_MOVE,c.player);
        if(b==2970){var ring=net.minecraft.registry.Registries.ITEM.get(net.minecraft.util.Identifier.of("aetheria","ring_strength"));
            rpgCheck(c.player.getInventory().count(ring)>=1,"a ring bought with emeralds lands in the bag");c.player.closeHandledScreen();}
        if(b==2990){command(c,"time set 18000");command(c,"aetheria capital tp high");}
        if(b==3080)capture(c,"capital-night.png");
        if(b==3090){command(c,"aetheria capital tp plaza");}
        if(b==3160)capture(c,"capital-plaza-night.png");
        // Às duas da manhã os moradores já foram para casa: a maioria tem uma casa e fica à porta dela.
        if(b==3180){c.options.hudHidden=false;command(c,"time set 20000");command(c,"aetheria capital homes");}
        if(b==4300)command(c,"aetheria capital homes");
        if(b==4320){int lv=c.player.experienceLevel;rpgCheck(lv/100>=20&&lv%100>=lv/100/2,"by two in the morning most are home ("+lv%100+" of "+lv/100+")");}
        if(b==4330){command(c,"time set 1000");command(c,"aetheria capital tp plaza");}
        if(b==4350)command(c,"classqa contracts");
        if(b==4370)command(c,"classqa capitalboard");
        if(b==4400){rpgCheck(c.currentScreen instanceof com.aetheria.client.GuildContractScreen,"Valcoroa's contract board opens");capture(c,"capital-contracts.png");}
        if(b==4420){c.setScreen(null);Aetheria.LOGGER.info("[RpgQA] COMPLETE failed={}",lockFailed);c.scheduleStop();}
    }
    private int cpTitle=-1,cpShop=-1;private boolean cpFound;
    private int abAge;private boolean abFought;
    /** Um Santuário Abissal natural sob um oceano fundo: montado em muitas peças, seco por dentro, com o altar, a escotilha, o portão, as salas e o Coração vistos, e o Vigia desperta junto ao seu tesouro. */
    private void abyss(MinecraftClient c){
        c.inGameHud.getChatHud().clear(false);
        if(c.currentScreen instanceof net.minecraft.client.gui.screen.GameMenuScreen||c.currentScreen instanceof com.aetheria.client.CharacterScreen)c.setScreen(null);
        if(tick==20)net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.aetheria.network.CharacterActionPayload("create","warrior","human"));
        if(tick==40){c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);command(c,"gamemode spectator");command(c,"time set noon");command(c,"gamerule doDaylightCycle false");command(c,"gamerule doMobSpawning false");command(c,"gamerule sendCommandFeedback false");}
        if(tick<80)return;
        int a=++abAge;
        if(a>1060&&!abFought)abFought=c.world.getEntitiesByClass(com.aetheria.lair.BeastBossEntity.class,c.player.getBoundingBox().expand(48),e->e.isAlive()&&e.attack()>0).size()>0;
        if(a==20)command(c,"aetheria lairscan aetheria:santuario_abissal");
        if(a==340)command(c,"aetheria lairhere aetheria:santuario_abissal");
        if(a==440){command(c,"effect give @s minecraft:night_vision 9999 0 true");command(c,"aetheria abyss tp outside");}
        if(a==500)capture(c,"abyss-shrine.png");
        if(a==510)command(c,"aetheria abyss report");
        if(a==590){int lv=c.player.experienceLevel; // peças, +1000 com a descida e o Coração, +10000 se o mar entrou
            rpgCheck(lv%1000>=8,"a natural sanctuary is laid out in many pieces ("+lv%1000+")");
            rpgCheck(lv%10000>=1000,"the stairway down and the Heart of the Abyss are always placed");
            rpgCheck(lv<10000,"no sea water gets into the dry halls");
            command(c,"aetheria abyss tp hatch");}
        if(a==640)capture(c,"abyss-hatch.png");
        if(a==650)command(c,"aetheria abyss tp gate");
        if(a==690)capture(c,"abyss-gate.png");
        for(int i=0;i<6;i++){if(a==700+i*50)command(c,"aetheria abyss tp room "+i);if(a==740+i*50)capture(c,"abyss-room-"+i+".png");}
        if(a==1010)command(c,"aetheria abyss tp heart");
        if(a==1050)capture(c,"abyss-heart.png");
        if(a==1060){command(c,"gamemode survival");command(c,"effect give @s minecraft:resistance 999 3 true");command(c,"effect give @s minecraft:regeneration 999 3 true");command(c,"effect give @s minecraft:water_breathing 9999 0 true");command(c,"aetheria treasure");}
        if(a==1200){var b=c.world.getEntitiesByClass(com.aetheria.lair.BeastBossEntity.class,c.player.getBoundingBox().expand(48),e->e.isAlive()).stream().findFirst().orElse(null);
            rpgCheck(b!=null&&b.kind()==3,"the Vigia das Profundezas awakens beside its treasure");if(b!=null)c.player.lookAt(net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES,b.getEyePos());capture(c,"abyss-vigia.png");}
        if(a==1310){var b=c.world.getEntitiesByClass(com.aetheria.lair.BeastBossEntity.class,c.player.getBoundingBox().expand(48),e->e.isAlive()).stream().findFirst().orElse(null);
            if(b!=null){c.player.lookAt(net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES,b.getEyePos());rpgCheck(abFought,"the Vigia fights (an attack seen)");}capture(c,"abyss-vigia-fight.png");}
        if(a==1410){var b=c.world.getEntitiesByClass(com.aetheria.lair.BeastBossEntity.class,c.player.getBoundingBox().expand(48),e->e.isAlive()).stream().findFirst().orElse(null);
            if(b!=null)c.player.lookAt(net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES,b.getEyePos());capture(c,"abyss-vigia-fight-2.png");}
        if(a==1430)command(c,"damage @e[type=aetheria:forest_beast,limit=1] 2000 minecraft:player_attack by @s");
        if(a==1490){command(c,"gamemode creative");command(c,"tp @s ~ ~ ~-30");}
        if(a==1530){command(c,"gamemode survival");command(c,"tp @s ~ ~ ~30");}
        if(a==1630){rpgCheck(c.world.getEntitiesByClass(com.aetheria.lair.BeastBossEntity.class,c.player.getBoundingBox().expand(48),e->e.isAlive()).isEmpty(),"a beaten sanctuary stays quiet");command(c,"gamemode creative");}
        if(a==1650){Aetheria.LOGGER.info("[RpgQA] COMPLETE failed={}",lockFailed);c.scheduleStop();}
    }
    private int qtAge,qtReady=-1,qtCity;private double qtX,qtY,qtZ;
    /** Os bairros de casas, torres, estandartes e o novo povo de cada cidade, uma por vez, com vistas do alto, da rua, de dentro de uma loja e do povo de perto. */
    private boolean tgCleared;private int tgAge,tgTarget,tgPhase,tgSince;private double tgX,tgY,tgZ;private final double[] tgView=new double[3];
    /**
     * Como as cidades se assentam no terreno: cada uma das quatro nos biomas da própria seed (depois dos distritos externos), depois cidades
     * reconstruídas em outros biomas (deserto, taiga nevada, floresta escura, colinas, badlands). Para cada uma, a auditoria de terreno do servidor
     * (nada pode ficar flutuando: troncos, folhas, terra, plantas) e vistas da borda por fora.
     */
    private static final String[][] TG_TARGETS={{"limiar",""},{"vidral",""},{"forjaluto",""},{"mare_vela",""},
        {"limiar","minecraft:desert"},{"vidral","minecraft:snowy_plains"},{"forjaluto","minecraft:dark_forest"},{"limiar","minecraft:windswept_hills"},{"vidral","minecraft:badlands"}};
    /** As cidades realocadas que também fazem crescer seus distritos externos (as demais mostram o próprio entorno). */
    private static boolean wantsOuter(String id,String biome){return biome.endsWith("desert")||biome.endsWith("snowy_plains");}
    private void terrain(MinecraftClient c){
        c.inGameHud.getChatHud().clear(false);
        if(c.currentScreen instanceof net.minecraft.client.gui.screen.GameMenuScreen||c.currentScreen instanceof com.aetheria.client.CharacterScreen)c.setScreen(null);
        if(tick==20)net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.aetheria.network.CharacterActionPayload("create","warrior","human"));
        if(tick==40){c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);command(c,"gamemode creative");command(c,"time set noon");command(c,"gamerule doDaylightCycle false");command(c,"gamerule doMobSpawning false");command(c,"gamerule sendCommandFeedback false");command(c,"weather clear");}
        if(tick<80)return;
        if(c.player.getAbilities().allowFlying)c.player.getAbilities().flying=true;
        int a=++tgAge;
        if(tgTarget>=TG_TARGETS.length||a>60000){if(tgTarget<TG_TARGETS.length)rpgCheck(false,"every terrain target finished in time (stopped at "+tgTarget+")");c.options.hudHidden=false;Aetheria.LOGGER.info("[RpgQA] COMPLETE failed={}",lockFailed);c.scheduleStop();return;}
        String id=TG_TARGETS[tgTarget][0],biome=TG_TARGETS[tgTarget][1];boolean moved=!biome.isEmpty();
        String tag=tgTarget+"-"+id+(moved?"-"+biome.substring(biome.indexOf(':')+1):"");
        int b=a-tgSince;
        // O comando de auditoria responde no nível: 1 + 100000 se construída + 200000 com os distritos externos + coisas que ficaram flutuando.
        int lv=c.player.experienceLevel;boolean built=lv%200000>=100000,expanded=lv>=200000;int floating=lv%100000-1;
        switch(tgPhase){
            case 0->{ // (re)constrói onde foi pedido, depois espera
                if(b==1&&moved)command(c,"aetheria city relocate "+id+" "+biome+" "+wantsOuter(id,biome));
                if(b==20)command(c,"aetheria perf tick reset"); // pior tick do servidor enquanto esta cidade é construída (depois da busca de bioma)
                if(b>=40&&b%100==40)command(c,"aetheria city status "+id);
                if(b>=40&&b%100==80&&!built)tgCleared=true; // a reconstrução começou (status: não construída, ou 0 enquanto na fila)
                if(b>=40&&b%100==80&&built&&(!moved||tgCleared)){tgCleared=false;tgPhase=1;tgSince=a;command(c,"aetheria city tp "+id);}
                if(b>9000){rpgCheck(false,tag+": built in time");tgTarget++;tgSince=a;}
            }
            case 1->{ // fica no portão sul; para as cidades da própria seed, espera também os distritos externos (começam com um jogador perto)
                if(b==60){tgX=c.player.getX()-.5;tgY=c.player.getY()-1;tgZ=c.player.getZ()-54.5;}
                boolean wantOuter=!moved||wantsOuter(id,biome);
                if(b>=100&&b%100==0)command(c,"aetheria city status "+id);
                if(b>=100&&b%100==50&&(!wantOuter||expanded||b>9000)){
                    if(wantOuter)rpgCheck(expanded,tag+": outer districts built");
                    Aetheria.LOGGER.info("[RpgQA] terrain target {} built; worst tick follows",tag);command(c,"aetheria perf tick");
                    command(c,"aetheria city terrain "+id);tgPhase=3;tgSince=a;}
            }
            case 3->{if(b==60){rpgCheck(floating==0,tag+": nothing left floating around the city ("+floating+")");tgPhase=2;tgSince=a;}}
            default->{ // vistas da borda por fora: alto sobre um canto, a borda oeste, a estrada sul saindo do portão
                c.options.hudHidden=true;
                double r=expanded?104:64;
                // deslocamento da câmera a partir do centro, altura acima do terreno ali, e o ponto observado (deslocamento a partir do centro)
                double[][] views={{r+34,r+34,46,r*0.55,r*0.55},{-r-40,10,20,-r+6,0},{6,r+42,14,0,r-4}};String[] names={"corner","west","gate"};
                int k=b/120,s=b%120;
                if(k>=views.length){c.options.hudHidden=false;tgTarget++;tgPhase=0;tgSince=a;return;}
                double vx=tgX+views[k][0],vz=tgZ+views[k][1];
                if(s==1)command(c,"tp @s "+vx+" "+(tgY+80)+" "+vz);
                if(s==50){int top=c.world.getTopY(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING,(int)Math.floor(vx),(int)Math.floor(vz));
                    double y=Math.max(tgY,top)+views[k][2];
                    command(c,"tp @s "+vx+" "+y+" "+vz+" facing "+(tgX+views[k][3])+" "+(tgY+2)+" "+(tgZ+views[k][4]));}
                if(s==110)capture(c,"terrain-"+tag+"-"+names[k]+".png");
            }
        }
    }
    private void quarters(MinecraftClient c){
        c.inGameHud.getChatHud().clear(false);
        if(c.currentScreen instanceof net.minecraft.client.gui.screen.GameMenuScreen||c.currentScreen instanceof com.aetheria.client.CharacterScreen)c.setScreen(null);
        if(tick==20)net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.aetheria.network.CharacterActionPayload("create","warrior","human"));
        if(tick==40){c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);command(c,"gamemode creative");command(c,"time set noon");command(c,"gamerule doDaylightCycle false");command(c,"gamerule doMobSpawning false");command(c,"gamerule sendCommandFeedback false");}
        if(tick<80)return;
        if(c.player.getAbilities().allowFlying)c.player.getAbilities().flying=true;
        c.options.hudHidden=qtReady>=0;
        int a=++qtAge;String[] ids={"limiar","vidral","forjaluto","mare_vela"};String[] names={"Limiar","Vidral","Forjaluto","Maré-Vela"};
        if(qtCity>=ids.length||a>48000){if(qtCity<ids.length)rpgCheck(false,"every city built in time");c.options.hudHidden=false;Aetheria.LOGGER.info("[RpgQA] COMPLETE failed={}",lockFailed);c.scheduleStop();return;}
        String id=ids[qtCity];
        if(qtReady<0){
            if(a%200==0)command(c,"aetheria city tp "+id);
            if(a%200==150&&citizens(c,110).stream().filter(e->e.getCustomName()!=null&&e.getCustomName().getString().endsWith(names[qtCity])).count()>=16&&c.world.getBlockState(c.player.getBlockPos().down()).isSolidBlock(c.world,c.player.getBlockPos().down())){
                qtReady=a;qtX=c.player.getX()-.5;qtY=c.player.getY()-1;qtZ=c.player.getZ()-54.5;}
            return;
        }
        int b=a-qtReady;
        if(b==40){int smoke=0,rods=0,banners=0,signs=0;net.minecraft.util.math.BlockPos sign=null;
            for(var at:net.minecraft.util.math.BlockPos.iterate((int)qtX-68,(int)qtY,(int)qtZ-68,(int)qtX+68,(int)qtY+30,(int)qtZ+68)){var st=c.world.getBlockState(at);
                if(st.isOf(net.minecraft.block.Blocks.CAMPFIRE)&&at.getY()>qtY+8)smoke++;
                if(st.isOf(net.minecraft.block.Blocks.LIGHTNING_ROD))rods++;
                if(st.getBlock() instanceof net.minecraft.block.AbstractBannerBlock)banners++;
                if(st.isOf(net.minecraft.block.Blocks.SPRUCE_WALL_HANGING_SIGN)){signs++;if(sign==null)sign=at.toImmutable();}}
            rpgCheck(smoke>=8,id+": new town houses with smoking chimneys ("+smoke+")");
            rpgCheck(rods>=12,id+": four corner towers and eight gate towers ("+rods+")");
            rpgCheck(banners>=12,id+": banners in the city's arms ("+banners+")");
            rpgCheck(signs>=2,id+": shop signs over the doors ("+signs+")");
            var folk=citizens(c,110).stream().filter(e->e.getCustomName()!=null&&e.getCustomName().getString().endsWith(names[qtCity])).toList();
            long looked=folk.stream().filter(e->e.looks()!=null).count(),women=folk.stream().filter(com.aetheria.entity.CitizenEntity::female).count();
            long skins=folk.stream().map(e->e.looks()==null?"":e.looks().id()).distinct().count();
            long helmets=folk.stream().filter(e->!e.getEquippedStack(net.minecraft.entity.EquipmentSlot.HEAD).isEmpty()).count();
            rpgCheck(looked==folk.size()&&folk.size()>=16,id+": every citizen has a look of their own ("+looked+" of "+folk.size()+")");
            rpgCheck(skins>=8,id+": varied faces and clothes ("+skins+" different)");
            rpgCheck(women>=2,id+": men and women in the streets ("+women+" women)");
            rpgCheck(helmets==0,id+": guards wear their own kettle helmets, not iron armour ("+helmets+")");
            if(sign!=null){qtSign=sign;}}
        if(b==50)command(c,"tp @s "+(qtX-40)+" "+(qtY+22)+" "+(qtZ-34)+" -45 32");
        if(b==110)capture(c,"quarters-"+id+"-above.png");
        if(b==120)command(c,"tp @s "+(qtX+48)+" "+(qtY+30)+" "+(qtZ+48)+" 135 30");
        if(b==180)capture(c,"quarters-"+id+"-towers.png");
        if(b==190&&qtSign!=null){var d=net.minecraft.util.math.Direction.SOUTH;var st=c.world.getBlockState(qtSign);
            // fica na rua em frente à loja, olhando para ela
            for(var dir:net.minecraft.util.math.Direction.Type.HORIZONTAL)if(c.world.getBlockState(qtSign.offset(dir)).isSolidBlock(c.world,qtSign.offset(dir))&&!(c.world.getBlockState(qtSign.offset(dir)).getBlock() instanceof net.minecraft.block.FenceBlock)){d=dir.getOpposite();break;}
            var at=qtSign.offset(d,6).down(1);command(c,"tp @s "+(at.getX()+.5)+" "+(at.getY()+.2)+" "+(at.getZ()+.5)+" "+d.getOpposite().asRotation()+" -8");qtFacing=d;}
        if(b==250)capture(c,"quarters-"+id+"-street.png");
        if(b==260&&qtSign!=null){var door=qtSign.offset(qtFacing.getOpposite()).down(2).offset(qtFacing.rotateYClockwise());
            var in=door.offset(qtFacing.getOpposite(),1);command(c,"tp @s "+(in.getX()+.5)+" "+(in.getY())+" "+(in.getZ()+.5)+" "+qtFacing.getOpposite().asRotation()+" 15");}
        if(b==320)capture(c,"quarters-"+id+"-inside.png");
        if(b==330){command(c,"tp @s "+qtX+" "+(qtY+2)+" "+(qtZ+24)+" 180 5");}
        if(b==340){var near=citizens(c,30);if(!near.isEmpty()){var e=near.get(0);command(c,"tp @s "+(e.getX())+" "+(e.getY())+" "+(e.getZ()+3.2)+" 180 8");}}
        if(b==380)capture(c,"quarters-"+id+"-folk.png");
        if(b==390&&qtCity==0){var g=citizens(c,120).stream().filter(com.aetheria.entity.CitizenEntity::guard).findFirst().orElse(null);if(g!=null)command(c,"tp @s "+(g.getX()+2.2)+" "+g.getY()+" "+(g.getZ()+2.2)+" 135 8");}
        if(b==430&&qtCity==0)capture(c,"quarters-limiar-guard.png");
        if(b==440&&qtCity==0){command(c,"time set 18000");command(c,"tp @s "+(qtX-40)+" "+(qtY+22)+" "+(qtZ-34)+" -45 32");}
        if(b==520&&qtCity==0)capture(c,"quarters-limiar-night.png");
        if(b==530){command(c,"time set noon");qtCity++;qtReady=-1;qtSign=null;}
    }
    private net.minecraft.util.math.BlockPos qtSign;private net.minecraft.util.math.Direction qtFacing=net.minecraft.util.math.Direction.SOUTH;
    private int stAge,stReady=-1,stCity;private double stX,stY,stZ;
    /** As novas ruas de cada cidade, uma por vez: postes de luz e nenhuma lamparina antiga, depois vistas do alto, no nível da rua e de um cruzamento; Limiar também à noite. */
    private void streets(MinecraftClient c){
        c.inGameHud.getChatHud().clear(false);
        if(c.currentScreen instanceof net.minecraft.client.gui.screen.GameMenuScreen||c.currentScreen instanceof com.aetheria.client.CharacterScreen)c.setScreen(null);
        if(tick==20)net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.aetheria.network.CharacterActionPayload("create","warrior","human"));
        if(tick==40){c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);command(c,"gamemode creative");command(c,"time set noon");command(c,"gamerule doDaylightCycle false");command(c,"gamerule doMobSpawning false");command(c,"gamerule sendCommandFeedback false");}
        if(tick<80)return;
        if(c.player.getAbilities().allowFlying)c.player.getAbilities().flying=true;
        c.options.hudHidden=stReady>=0;
        int a=++stAge;String[] ids={"limiar","vidral","forjaluto","mare_vela"};
        if(stCity>=ids.length||a>40000){if(stCity<ids.length)rpgCheck(false,"every city built in time");c.options.hudHidden=false;Aetheria.LOGGER.info("[RpgQA] COMPLETE failed={}",lockFailed);c.scheduleStop();return;}
        String id=ids[stCity];
        if(stReady<0){
            if(a%200==0)command(c,"aetheria city tp "+id);
            // Os cidadãos só aparecem quando a cidade termina, com o nome dela (o povo da última cidade não pode contar); o tp cai no portão sul.
            if(a%200==150&&citizens(c,110).stream().filter(e->e.getCustomName()!=null&&e.getCustomName().getString().endsWith(new String[]{"Limiar","Vidral","Forjaluto","Maré-Vela"}[stCity])).count()>=12&&c.world.getBlockState(c.player.getBlockPos().down()).isSolidBlock(c.world,c.player.getBlockPos().down())){
                stReady=a;stX=c.player.getX()-.5;stY=c.player.getY()-1;stZ=c.player.getZ()-54.5;}
            return;
        }
        int b=a-stReady;
        if(b==2){int hanging=0,old=0;
            for(var at:net.minecraft.util.math.BlockPos.iterate((int)stX-61,(int)stY,(int)stZ-61,(int)stX+61,(int)stY+5,(int)stZ+61)){var st=c.world.getBlockState(at);
                if(st.isOf(net.minecraft.block.Blocks.LANTERN)&&st.get(net.minecraft.block.LanternBlock.HANGING))hanging++;
                if(st.isOf(net.minecraft.block.Blocks.LANTERN)&&c.world.getBlockState(at.down()).isOf(net.minecraft.block.Blocks.STONE_BRICK_WALL)&&c.world.getBlockState(at.down(2)).isOf(net.minecraft.block.Blocks.STONE_BRICK_WALL))old++;}
            rpgCheck(hanging>=30,id+": lamp posts with hanging lanterns line the streets ("+hanging+")");
            rpgCheck(old==0,id+": no old stone-wall lamps remain ("+old+")");
            if(id.equals("limiar")){int paved=0,road=0;
                for(int z=-50;z<=50;z++)for(int dx=-1;dx<=1;dx++){var st=c.world.getBlockState(net.minecraft.util.math.BlockPos.ofFloored(stX-30+dx,stY,stZ+z));road++;
                    if(st.isOf(net.minecraft.block.Blocks.COBBLESTONE)||st.isOf(net.minecraft.block.Blocks.STONE_BRICKS)||st.isOf(net.minecraft.block.Blocks.ANDESITE)||st.isOf(net.minecraft.block.Blocks.POLISHED_ANDESITE)
                        ||st.isOf(net.minecraft.block.Blocks.MOSSY_COBBLESTONE)||st.isOf(net.minecraft.block.Blocks.CRACKED_STONE_BRICKS)||st.isOf(net.minecraft.block.Blocks.CHISELED_STONE_BRICKS)||st.isOf(net.minecraft.block.Blocks.TUFF))paved++;}
                rpgCheck(paved>=road*8/10,"limiar: the street is paved in Limiar's stone ("+paved+" of "+road+")");}}
        if(b==10)command(c,"tp @s "+(stX-38)+" "+(stY+16)+" "+(stZ-30)+" -45 35");
        if(b==60)capture(c,"streets-"+id+"-above.png");
        if(b==70)command(c,"tp @s "+(stX-30)+" "+(stY+2.2)+" "+(stZ-50)+" 0 8");
        if(b==120)capture(c,"streets-"+id+"-level.png");
        if(b==130)command(c,"tp @s "+(stX-35)+" "+(stY+4)+" "+(stZ-28)+" -45 30");
        if(b==180)capture(c,"streets-"+id+"-crossing.png");
        if(b==190&&id.equals("limiar")){command(c,"time set 18000");command(c,"tp @s "+(stX-30)+" "+(stY+2.2)+" "+(stZ-50)+" 0 8");}
        if(b==260&&id.equals("limiar"))capture(c,"streets-limiar-night.png");
        if(b==270){command(c,"time set noon");stCity++;stReady=-1;}
    }
    private int csAge;
    /** Oito criptas naturais geradas num mundo novo: nenhuma pode ter água. */
    private void cryptSurvey(MinecraftClient c){
        c.inGameHud.getChatHud().clear(false);
        if(c.currentScreen instanceof net.minecraft.client.gui.screen.GameMenuScreen||c.currentScreen instanceof com.aetheria.client.CharacterScreen)c.setScreen(null);
        if(tick==20)net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.aetheria.network.CharacterActionPayload("create","warrior","human"));
        if(tick==40){command(c,"gamemode creative");command(c,"gamerule doMobSpawning false");command(c,"gamerule sendCommandFeedback false");}
        if(tick<80)return;
        int a=++csAge;
        if(a==20)command(c,"aetheria crypt survey 8");
        // O levantamento gera uma cripta por segundo; espera pelo nível que ele informa no final.
        if(a>60&&a%40==0&&c.player.experienceLevel>0||a==12000){int lv=c.player.experienceLevel;
            rpgCheck(lv%100>=8,"eight natural crypts generated ("+lv%100+")");rpgCheck(lv<100,"no crypt holds water ("+lv/100+" with water)");
            Aetheria.LOGGER.info("[RpgQA] COMPLETE failed={}",lockFailed);c.scheduleStop();}
    }
    private int dlAge;
    /** As terras próprias dos dragões verdejante e de areia: cada uma é encontrada num mundo novo e pertence ao seu dragão. */
    private void dragonLands(MinecraftClient c){
        c.inGameHud.getChatHud().clear(false);
        if(c.currentScreen instanceof net.minecraft.client.gui.screen.GameMenuScreen||c.currentScreen instanceof com.aetheria.client.CharacterScreen)c.setScreen(null);
        if(tick==20)net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.aetheria.network.CharacterActionPayload("create","warrior","human"));
        if(tick==40){command(c,"gamemode creative");command(c,"time set noon");command(c,"gamerule doDaylightCycle false");command(c,"gamerule doMobSpawning false");command(c,"gamerule sendCommandFeedback false");}
        if(tick<80)return;
        if(c.player.getAbilities().allowFlying)c.player.getAbilities().flying=true;
        int a=++dlAge;
        String[] lands={"selva_esmeralda","desfiladeiro_rubro"};String[] dragons={"verdant","sand"};
        for(int i=0;i<lands.length;i++){int base=20+i*700;
            if(a==base)command(c,"aetheria dragonland "+lands[i]);
            if(a==base+300){int el=java.util.Arrays.asList(com.aetheria.dragon.ElementalDragonEntity.ELEMENTS).indexOf(dragons[i]);
                rpgCheck(c.player.experienceLevel==el+1,lands[i]+" is found and is the "+dragons[i]+" dragon's land (level "+c.player.experienceLevel+")");
                var biome=c.world.getBiome(c.player.getBlockPos()).getKey().map(k->k.getValue().getPath()).orElse("?");
                Aetheria.LOGGER.info("[RpgQA] standing over {}",biome);capture(c,"dragonland-"+lands[i]+".png");}
            if(a==base+320)command(c,"tp @s ~ ~-20 ~20 180 15");
            if(a==base+400)capture(c,"dragonland-"+lands[i]+"-ground.png");
            if(a==base+420)command(c,"aetheria dragon "+dragons[i]);
            if(a==base+500){var d=c.world.getEntitiesByClass(com.aetheria.dragon.ElementalDragonEntity.class,c.player.getBoundingBox().expand(64),e->true).stream().findFirst().orElse(null);
                if(d!=null)command(c,"tp @s "+(d.getX()-10)+" "+(d.getY()+4)+" "+d.getZ()+" facing "+d.getX()+" "+(d.getY()+1.5)+" "+d.getZ());}
            if(a==base+540){capture(c,"dragonland-"+lands[i]+"-dragon.png");command(c,"kill @e[type=aetheria:elemental_dragon]");}}
        if(a==1460){Aetheria.LOGGER.info("[RpgQA] COMPLETE failed={}",lockFailed);c.scheduleStop();}
    }
    private int cbAge,cbReady=-1,cbMost;private net.minecraft.util.math.Vec3d cbGate;
    /** Noite em Limiar: monstros se juntam do lado de fora do portão sul, o sino toca, os guardas correm para lá e os derrubam. */
    private void cityBell(MinecraftClient c){
        c.inGameHud.getChatHud().clear(false);
        if(c.currentScreen instanceof net.minecraft.client.gui.screen.GameMenuScreen||c.currentScreen instanceof com.aetheria.client.CharacterScreen)c.setScreen(null);
        if(tick==20)net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.aetheria.network.CharacterActionPayload("create","warrior","human"));
        if(tick==40){c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);command(c,"gamemode creative");command(c,"time set noon");command(c,"gamerule doDaylightCycle false");command(c,"gamerule doMobSpawning false");command(c,"gamerule sendCommandFeedback false");}
        if(tick<80)return;
        if(c.player.getAbilities().allowFlying)c.player.getAbilities().flying=true;
        int a=++cbAge;
        if(cbReady<0){
            if(a%200==0)command(c,"aetheria city tp limiar");
            if(a%200==150&&citizens(c,110).size()>=12){cbReady=a;cbGate=c.player.getPos().add(0,0,9.5);}
            if(a>12000){rpgCheck(false,"Limiar is peopled within ten minutes");Aetheria.LOGGER.info("[RpgQA] COMPLETE failed={}",lockFailed);c.scheduleStop();}
            return;
        }
        int b=a-cbReady;
        if(b==1){command(c,"time set 18000");for(int i=-1;i<=1;i++)command(c,"summon minecraft:husk "+(cbGate.x+i*2)+" "+cbGate.y+" "+(cbGate.z+10));}
        if(b==20)command(c,"tp @s "+cbGate.x+" "+(cbGate.y+12)+" "+(cbGate.z-8)+" 0 40");
        if(b==60){boolean bell=false;for(var at:net.minecraft.util.math.BlockPos.iterate(net.minecraft.util.math.BlockPos.ofFloored(cbGate).add(-8,0,-2),net.minecraft.util.math.BlockPos.ofFloored(cbGate).add(8,8,2)))if(c.world.getBlockState(at).isOf(net.minecraft.block.Blocks.BELL))bell=true;
            rpgCheck(bell,"a bell hangs on the wall by the gate");}
        // O alarme dura enquanto o sino toca e mais 20 s, então conta o máximo de guardas vistos no portão nesse tempo.
        if(b>=40&&b<=900&&b%20==0){int g=0;for(var e:citizens(c,140))if(e.guard()&&e.getPos().distanceTo(cbGate)<20)g++;
            if(g>cbMost){cbMost=g;Aetheria.LOGGER.info("[RpgQA] {} guards at the gate after {} ticks",g,b);if(g>=3)capture(c,"citybell-gate.png");}}
        if(b==900)rpgCheck(cbMost>=3,"the bell calls the guards to the gate (at most "+cbMost+" of 4 there)");
        if(b==1400){rpgCheck(c.world.getEntitiesByClass(net.minecraft.entity.mob.HuskEntity.class,c.player.getBoundingBox().expand(64),e->e.isAlive()).isEmpty(),"the guards cut down the monsters at the gate");capture(c,"citybell-after.png");}
        if(b==1420){Aetheria.LOGGER.info("[RpgQA] COMPLETE failed={}",lockFailed);c.scheduleStop();}
    }
    private int acAge,acCity,acPhase,acSince;
    /** Cada cidade, uma por vez, conforme fica pronta: seu cemitério e catacumbas, depois suas ruas e seu povo. */
    private void allCities(MinecraftClient c){
        c.inGameHud.getChatHud().clear(false);
        if(c.currentScreen instanceof net.minecraft.client.gui.screen.GameMenuScreen||c.currentScreen instanceof com.aetheria.client.CharacterScreen)c.setScreen(null);
        if(tick==20)net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.aetheria.network.CharacterActionPayload("create","warrior","human"));
        if(tick==40){c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);command(c,"gamemode creative");command(c,"time set noon");command(c,"gamerule doDaylightCycle false");command(c,"gamerule doMobSpawning false");command(c,"gamerule sendCommandFeedback false");}
        if(tick<80)return;
        if(c.player.getAbilities().allowFlying)c.player.getAbilities().flying=true;
        int a=++acAge;String[] ids={"limiar","vidral","forjaluto","mare_vela"};
        if(acCity>=ids.length||a>30000){if(acCity<ids.length)rpgCheck(false,"all four cities finished in time (stopped at "+ids[acCity]+")");Aetheria.LOGGER.info("[RpgQA] COMPLETE failed={}",lockFailed);c.scheduleStop();return;}
        String id=ids[acCity];int b=a-acSince;
        if(acPhase==0){ // espera as catacumbas: elas são feitas logo depois que a cidade termina
            if(b%200==1)command(c,"aetheria city catacombs "+id); // primeiro o comando, depois a leitura: nunca um nível deixado pela cidade anterior
            if(b%200==61&&c.player.experienceLevel>=1000){command(c,"aetheria crypt report");}
            if(b%200==101&&c.player.experienceLevel>=1000){int lv=c.player.experienceLevel; // definido por crypt report: peças, +1000 com a Cripta dos Fundadores
                rpgCheck(lv%1000>=8,id+": catacombs in many pieces ("+lv%1000+") down to the Founders' Crypt");
                command(c,"aetheria city catacombs "+id);acPhase=1;acSince=a;}
            return;
        }
        if(acPhase==1){
            if(b==60)capture(c,"allcities-"+id+"-graveyard.png");
            if(b==80){command(c,"aetheria city tp "+id);}
            if(b>=100&&b%100==0&&citizens(c,110).size()>=12||b>=1600){
                int[] n=new int[3];for(var e:citizens(c,110))n[Math.min(e.kind(),2)]++;
                rpgCheck(n[0]>=4&&n[1]>=2&&n[2]>=6,id+": at least 4 guards, 2 merchants and 6 townsfolk ("+n[0]+"/"+n[1]+"/"+n[2]+")");
                command(c,"tp @s ~ ~14 ~-24 180 28");acPhase=2;acSince=a;clStart.clear();for(var e:citizens(c,110))clStart.put(e.getId(),e.getPos());}
            return;
        }
        if(b==60)capture(c,"allcities-"+id+"-streets.png");
        if(b==500){int moved=0;for(var e:citizens(c,140)){var st=clStart.get(e.getId());if(st!=null&&st.distanceTo(e.getPos())>6)moved++;}
            rpgCheck(moved>=6,id+": citizens walk about ("+moved+" moved)");acCity++;acPhase=0;acSince=a;}
    }
    private int clAge,clReady=-1;private double clX,clZ;private final java.util.Map<Integer,net.minecraft.util.math.Vec3d> clStart=new java.util.HashMap<>();
    private java.util.List<com.aetheria.entity.CitizenEntity> citizens(MinecraftClient c,double r){return c.world.getEntitiesByClass(com.aetheria.entity.CitizenEntity.class,c.player.getBoundingBox().expand(r),e->e.isAlive());}
    /** As ruas de Limiar: guardas, mercadores e moradores aparecem e andam; um guarda luta; um mercador negocia; à noite o povo se reúne. */
    private void cityLife(MinecraftClient c){
        c.inGameHud.getChatHud().clear(false);
        if(c.currentScreen instanceof net.minecraft.client.gui.screen.GameMenuScreen||c.currentScreen instanceof com.aetheria.client.CharacterScreen)c.setScreen(null);
        if(tick==20)net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.aetheria.network.CharacterActionPayload("create","warrior","human"));
        if(tick==40){c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);command(c,"gamemode creative");command(c,"time set noon");command(c,"gamerule doDaylightCycle false");command(c,"gamerule doMobSpawning false");command(c,"gamerule sendCommandFeedback false");}
        if(tick<80)return;
        if(c.player.getAbilities().allowFlying)c.player.getAbilities().flying=true; // segura a câmera onde ela foi posta
        int a=++clAge;
        if(clReady<0){
            if(a%200==0)command(c,"aetheria city tp limiar");
            if(a%200==150&&citizens(c,110).size()>=12){clReady=a;clX=c.player.getX();clZ=c.player.getZ()-54.5;Aetheria.LOGGER.info("[RpgQA] Limiar peopled after {} ticks",a);}
            if(a>12000){rpgCheck(false,"Limiar is peopled within ten minutes");Aetheria.LOGGER.info("[RpgQA] COMPLETE failed={}",lockFailed);c.scheduleStop();}
            return;
        }
        int b=a-clReady;
        if(b==1){var all=citizens(c,110);int[] n=new int[3];for(var e:all){n[Math.min(e.kind(),2)]++;clStart.put(e.getId(),e.getPos());}
            rpgCheck(n[0]>=4&&n[1]>=2&&n[2]>=6,"the city keeps at least 4 guards, 2 merchants and 6 townsfolk ("+n[0]+"/"+n[1]+"/"+n[2]+")");
            rpgCheck(all.stream().anyMatch(e->e.guard()&&e.getMainHandStack().isOf(net.minecraft.item.Items.BOW)),"the watch has archers among its swordsmen");
            command(c,"tp @s "+clX+" "+(c.player.getY()+14)+" "+(clZ+30)+" 180 28");}
        if(b==60)capture(c,"citylife-streets.png");
        if(b==500){int moved=0;for(var e:citizens(c,140)){var s=clStart.get(e.getId());if(s!=null&&s.distanceTo(e.getPos())>6)moved++;}
            rpgCheck(moved>=6,"citizens walk about the city ("+moved+" moved more than 6 blocks in 25 s)");
            var g=citizens(c,140).stream().filter(com.aetheria.entity.CitizenEntity::guard).findFirst().orElse(null);
            if(g!=null)command(c,"tp @s "+(g.getX()+6)+" "+(g.getY()+3)+" "+g.getZ()+" 90 20");}
        if(b==520)command(c,"execute as @e[tag=aetheria_citizen_guard,limit=1,sort=nearest] at @s run summon minecraft:husk ~3 ~ ~");
        if(b==560){var g=citizens(c,30).stream().filter(com.aetheria.entity.CitizenEntity::guard).findFirst().orElse(null);if(g!=null)c.player.lookAt(net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES,g.getEyePos());capture(c,"citylife-guard-fight.png");}
        if(b==1100){rpgCheck(c.world.getEntitiesByClass(net.minecraft.entity.mob.HuskEntity.class,c.player.getBoundingBox().expand(64),e->e.isAlive()).isEmpty(),"a guard cuts down a monster inside the walls");
            command(c,"execute as @e[tag=aetheria_citizen_merchant,limit=1,sort=nearest] at @s run tp @p ~ ~ ~2");}
        if(b==1140){var m=citizens(c,12).stream().filter(com.aetheria.entity.CitizenEntity::merchant).findFirst().orElse(null);
            if(m!=null){c.player.lookAt(net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES,m.getEyePos());c.interactionManager.interactEntity(c.player,m,net.minecraft.util.Hand.MAIN_HAND);}}
        if(b==1180){rpgCheck(c.currentScreen instanceof com.aetheria.client.DialogueScreen,"a merchant opens a conversation with wares to buy");capture(c,"citylife-merchant.png");}
        if(b==1200){c.setScreen(null);command(c,"time set 18000");command(c,"tp @s "+clX+" "+(c.player.getY()+16)+" "+(clZ+26)+" 180 35");}
        if(b==2000){int near=0;for(var e:citizens(c,140))if(e.kind()>=2&&Math.hypot(e.getX()-clX,e.getZ()-clZ)<18)near++;
            rpgCheck(near>=4,"at night the townsfolk gather around the plaza ("+near+" of 6)");capture(c,"citylife-night.png");
            long lamps=citizens(c,140).stream().filter(e->e.guard()&&e.getOffHandStack().isOf(net.minecraft.item.Items.LANTERN)).count();
            rpgCheck(lamps>=1,"the night rounds carry lanterns ("+lamps+" guards)");}
        if(b==2020){Aetheria.LOGGER.info("[RpgQA] COMPLETE failed={}",lockFailed);c.scheduleStop();}
    }
    private int ccAge,ccReady=-1;
    /** Espera Limiar ser construída, depois visita o cemitério e percorre as catacumbas até a Cripta dos Fundadores. */
    private void cityCrypts(MinecraftClient c){
        c.inGameHud.getChatHud().clear(false);
        if(c.currentScreen instanceof net.minecraft.client.gui.screen.GameMenuScreen||c.currentScreen instanceof com.aetheria.client.CharacterScreen)c.setScreen(null);
        if(tick==20)net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.aetheria.network.CharacterActionPayload("create","warrior","human"));
        if(tick==40){c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);command(c,"gamemode spectator");command(c,"time set noon");command(c,"gamerule doDaylightCycle false");command(c,"gamerule doMobSpawning false");command(c,"gamerule sendCommandFeedback false");}
        if(tick<80)return;
        int a=++ccAge;
        if(ccReady<0){
            if(a%200==0){command(c,"experience set @s 0 levels");command(c,"aetheria city catacombs limiar");}
            if(a%200==60)command(c,"aetheria crypt report");
            if(a%200==100&&c.player.experienceLevel>=1000){ccReady=a;Aetheria.LOGGER.info("[RpgQA] Limiar catacombs ready after {} ticks",a);}
            if(a>12000){rpgCheck(false,"Limiar's catacombs were laid within ten minutes");Aetheria.LOGGER.info("[RpgQA] COMPLETE failed={}",lockFailed);c.scheduleStop();}
            return;
        }
        int b=a-ccReady,lv=c.player.experienceLevel;
        if(b==1){rpgCheck(lv%1000>=8,"Limiar's catacombs are laid out in many pieces ("+lv%1000+")");rpgCheck(lv>=1000,"the stairway reaches the Founders' Crypt");command(c,"aetheria city catacombs limiar");}
        if(b==60)capture(c,"citycrypt-graveyard.png");
        if(b==70)command(c,"aetheria crypt tp outside");
        if(b==110)capture(c,"citycrypt-mausoleum.png");
        if(b==120){command(c,"effect give @s minecraft:night_vision 9999 0 true");command(c,"aetheria crypt tp stairs");}
        if(b==160)capture(c,"citycrypt-stairwell.png");
        for(int i=0;i<3;i++){if(b==170+i*50)command(c,"aetheria crypt tp room "+i);if(b==210+i*50)capture(c,"citycrypt-room-"+i+".png");}
        if(b==330)command(c,"aetheria crypt tp hall");
        if(b==370)capture(c,"citycrypt-founders.png");
        if(b==380){command(c,"aetheria city tp limiar");}
        if(b==440){command(c,"tp @s ~ ~30 ~ 225 30");}
        if(b==480)capture(c,"citycrypt-from-city.png");
        if(b==500){Aetheria.LOGGER.info("[RpgQA] COMPLETE failed={}",lockFailed);c.scheduleStop();}
    }
    private int drgAge;private double drgY;private boolean drgSawTarget;
    private void dragons(MinecraftClient c){
        c.inGameHud.getChatHud().clear(false);
        if(c.currentScreen instanceof net.minecraft.client.gui.screen.GameMenuScreen||c.currentScreen instanceof com.aetheria.client.CharacterScreen)c.setScreen(null);
        if(tick==20)net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.aetheria.network.CharacterActionPayload("create","warrior","human"));
        if(tick==40){c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);command(c,"gamemode creative");command(c,"time set noon");command(c,"gamerule doDaylightCycle false");command(c,"gamerule doMobSpawning false");command(c,"gamerule sendCommandFeedback false");command(c,"tp @s 0.5 -55 -14 0 10");}
        if(tick<80)return;
        int a=++drgAge;
        var screen=c.currentScreen instanceof com.aetheria.client.DialogueScreen d?d:null;
        var dragon=c.world.getEntitiesByClass(com.aetheria.dragon.ElementalDragonEntity.class,c.player.getBoundingBox().expand(80),e->e.isAlive()).stream().findFirst().orElse(null);
        if(a==10)for(int i=0;i<com.aetheria.dragon.ElementalDragonEntity.ELEMENTS.length;i++)command(c,"execute positioned "+(-36+i*8)+" -60 "+(i%2==0?6:14)+" run aetheria dragon "+com.aetheria.dragon.ElementalDragonEntity.ELEMENTS[i]);
        if(a==60){rpgCheck(c.world.getEntitiesByClass(com.aetheria.dragon.ElementalDragonEntity.class,c.player.getBoundingBox().expand(60),e->true).size()==com.aetheria.dragon.ElementalDragonEntity.ELEMENTS.length,"all "+com.aetheria.dragon.ElementalDragonEntity.ELEMENTS.length+" elemental dragons");capture(c,"dragons-lineup.png");}
        if(a==70){command(c,"kill @e[type=aetheria:elemental_dragon]");command(c,"gamemode survival");command(c,"effect give @s minecraft:resistance 999 4 true");command(c,"effect give @s minecraft:regeneration 999 4 true");command(c,"execute positioned 0.5 -60 12 run aetheria dragon frost");}
        if(a==120)rpgCheck(c.world.getEntitiesByClass(com.aetheria.dragon.ElementalDragonEntity.class,c.player.getBoundingBox().expand(80),e->e.isAlive()).size()==1,"/kill removes the dragons ("+c.world.getEntitiesByClass(com.aetheria.dragon.ElementalDragonEntity.class,c.player.getBoundingBox().expand(80),e->e.isAlive()).size()+" left)");
        if(a==200){rpgCheck(dragon!=null&&dragon.flying(),"the wild dragon takes to the air when a player comes near");capture(c,"dragon-wild.png");}
        if(a==300)capture(c,"dragon-attack.png");
        if(a==420){command(c,"damage @e[type=aetheria:elemental_dragon,limit=1] 1000 minecraft:player_attack by @s");}
        if(a==520){rpgCheck(dragon!=null&&dragon.isAlive()&&dragon.subdued(),"brought down, the dragon surrenders instead of dying");if(dragon!=null)command(c,"tp @s "+dragon.getX()+" "+dragon.getY()+" "+(dragon.getZ()-5)+" 0 20");}
        if(a==540&&dragon!=null){c.player.lookAt(net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES,dragon.getPos().add(0,1.5,0));c.interactionManager.interactEntity(c.player,dragon,net.minecraft.util.Hand.MAIN_HAND);}
        if(a==620){rpgCheck(screen!=null&&screen.dialogue().tags().contains("dragon:spare"),"the choice opens: spare or slay");capture(c,"dragon-choice.png");if(screen!=null)screen.action("dragon:spare");}
        if(a==680){rpgCheck(dragon!=null&&dragon.ally(),"spared, the dragon becomes an ally");c.setScreen(null);capture(c,"dragon-ally.png");}
        if(a==684&&dragon!=null)c.interactionManager.interactEntity(c.player,dragon,net.minecraft.util.Hand.MAIN_HAND);
        if(a==688){rpgCheck(c.player.getVehicle()==null,"an unsaddled dragon cannot be ridden");command(c,"item replace entity @s weapon.mainhand with minecraft:saddle");}
        if(a==692&&dragon!=null)c.interactionManager.interactEntity(c.player,dragon,net.minecraft.util.Hand.MAIN_HAND);
        if(a==694)command(c,"item replace entity @s weapon.mainhand with minecraft:diamond_horse_armor");
        if(a==696&&dragon!=null)c.interactionManager.interactEntity(c.player,dragon,net.minecraft.util.Hand.MAIN_HAND);
        if(a==698){rpgCheck(dragon!=null&&dragon.saddled()&&dragon.armorTier()==3,"saddle and diamond armour fitted");capture(c,"dragon-armored.png");command(c,"item replace entity @s weapon.mainhand with minecraft:air");}
        if(a==700&&dragon!=null)c.interactionManager.interactEntity(c.player,dragon,net.minecraft.util.Hand.MAIN_HAND);
        if(a==720){rpgCheck(c.player.getVehicle()==dragon&&dragon!=null,"the owner mounts the dragon");drgY=c.player.getY();c.player.setPitch(-35);c.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);c.options.forwardKey.setPressed(true);}
        if(a>720&&a<840)c.player.setPitch(-35);
        if(a==800)capture(c,"dragon-flight.png");
        if(a==840){c.options.forwardKey.setPressed(false);rpgCheck(c.player.getY()>drgY+8,"riding, the dragon flies where the rider looks (+"+Math.round(c.player.getY()-drgY)+" blocks)");}
        if(a==850){c.player.setPitch(0);command(c,"execute at @s anchored eyes run summon zombie ^ ^ ^10 {NoAI:1b,NoGravity:1b,PersistenceRequired:1b,Tags:[\"breath_target\"]}");}
        var target=c.world.getEntitiesByClass(net.minecraft.entity.mob.ZombieEntity.class,c.player.getBoundingBox().expand(40),e->true).stream().findFirst().orElse(null);
        if(a==870&&target!=null){drgSawTarget=true;c.player.lookAt(net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES,target.getPos().add(0,1,0));com.aetheria.client.DragonRiderKeys.breathe(c);}
        if(a>870&&a<930&&target!=null)c.player.lookAt(net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES,target.getPos().add(0,1,0));
        if(a==890)capture(c,"dragon-rider-breath.png");
        if(a==892)c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);
        if(a==900)capture(c,"dragon-rider-breath-first-person.png");
        if(a==940)rpgCheck(drgSawTarget&&(target==null||target.getHealth()<target.getMaxHealth()),"the rider's breath burns a hostile mob ("+(target==null?"dead":Math.round(target.getHealth())+" hp")+")");
        String[] pages={"dragon_frost","dragon_crystal","dragon_shadow","dragon_verdant","dragon_sand","beast_naja"};
        for(int i=0;i<pages.length;i++){
            if(a==960+i*30){var bs=new com.aetheria.client.BestiaryScreen();bs.select(com.aetheria.client.BestiaryScreen.indexOf(pages[i]));c.setScreen(bs);}
            if(a==980+i*30){rpgCheck(c.currentScreen instanceof com.aetheria.client.BestiaryScreen b&&b.renderedIndex()==com.aetheria.client.BestiaryScreen.indexOf(pages[i]),"bestiary page "+pages[i]);capture(c,"bestiary-"+pages[i]+".png");}
        }
        if(a==960+pages.length*30){c.setScreen(null);Aetheria.LOGGER.info("[RpgQA] COMPLETE failed={}",lockFailed);c.scheduleStop();}
    }
    private int wildAge;
    /** Câmera lateral que segue a criatura filmada (espectador, para nunca bloquear nem ser atacada). */
    private void wildFollow(MinecraftClient c,net.minecraft.entity.Entity e,double dist,double up){
        if(e==null)return;var at=e.getLerpedPos(1);
        float bodyYaw=e instanceof net.minecraft.entity.LivingEntity l?l.bodyYaw:e.getYaw();
        var side=net.minecraft.util.math.Vec3d.fromPolar(0,bodyYaw+90).multiply(dist);
        var cam=at.add(side).add(0,up,0);
        command(c,String.format(java.util.Locale.ROOT,"tp @s %.2f %.2f %.2f",cam.x,cam.y,cam.z));
        c.player.lookAt(net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES,at.add(0,e.getHeight()*.5,0));
    }
    private <E extends net.minecraft.entity.Entity> E wildFind(MinecraftClient c,Class<E> type){
        return c.world.getEntitiesByClass(type,c.player.getBoundingBox().expand(64),e->e.isAlive()).stream().findFirst().orElse(null);
    }
    /** As criaturas da floresta animadas à mão: o cervo pastando e fugindo, o espreitador correndo, mordendo e enraizando, o pássaro saltitando e voando. */
    private void wild(MinecraftClient c){
        c.inGameHud.getChatHud().clear(false);c.inGameHud.setOverlayMessage(net.minecraft.text.Text.empty(),false);
        if(c.currentScreen instanceof net.minecraft.client.gui.screen.GameMenuScreen||c.currentScreen instanceof com.aetheria.client.CharacterScreen)c.setScreen(null);
        if(tick==20)net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.aetheria.network.CharacterActionPayload("create","warrior","human"));
        if(tick==40){c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);c.options.hudHidden=true;command(c,"gamemode spectator");command(c,"time set noon");command(c,"gamerule doDaylightCycle false");command(c,"gamerule doMobSpawning false");command(c,"gamerule sendCommandFeedback false");}
        if(tick<80)return;
        int a=++wildAge;
        var deer=wildFind(c,com.aetheria.entity.CrystalDeerEntity.class);var bird=wildFind(c,com.aetheria.entity.SongbirdEntity.class);var st=wildFind(c,com.aetheria.entity.RootStalkerEntity.class);
        // cervo: parado (ciclo de pastar), depois fugindo após um golpe
        if(a==5)command(c,"summon aetheria:crystal_deer 0.5 -60 0.5");
        if(a>5&&a<230&&deer!=null&&a%2==0)wildFollow(c,deer,3.6,.6);
        for(int k=0;k<4;k++)if(a==60+k*30)capture(c,"wild-deer-idle-"+k+".png");
        if(a==180)command(c,"damage @e[type=aetheria:crystal_deer,limit=1] 1 minecraft:generic");
        for(int k=0;k<4;k++)if(a==186+k*3)capture(c,"wild-deer-flee-"+k+".png");
        if(a==230)command(c,"kill @e[type=aetheria:crystal_deer]");
        // pássaro canoro: no chão, depois em voo
        if(a==240)command(c,"summon aetheria:songbird 0.5 -60 0.5");
        if(a>240&&a<420&&bird!=null&&a%2==0)wildFollow(c,bird,1.8,.3);
        for(int k=0;k<3;k++)if(a==280+k*20)capture(c,"wild-bird-ground-"+k+".png");
        if(a==345)command(c,"tp @e[type=aetheria:songbird] ~ ~6 ~");
        for(int k=0;k<4;k++)if(a==352+k*3)capture(c,"wild-bird-flight-"+k+".png");
        if(a==420)command(c,"kill @e[type=aetheria:songbird]");
        // espreitador de raízes: perseguindo um aldeão pelo campo, mordendo-o, chamando as raízes
        if(a==430){command(c,"summon aetheria:root_stalker 0.5 -60 0.5");command(c,"summon minecraft:villager 7.5 -60 0.5 {NoAI:1b}");command(c,"effect give @e[type=minecraft:villager] minecraft:resistance 999 255 true");command(c,"effect give @e[type=minecraft:villager] minecraft:regeneration 999 255 true");}
        if(a==432)command(c,"execute as @e[type=aetheria:root_stalker] run damage @s 0 minecraft:mob_attack by @e[type=minecraft:villager,limit=1]");
        if(a>430&&a<640&&st!=null&&a%2==0)wildFollow(c,st,4.5,1.2);
        for(int k=0;k<3;k++)if(a==445+k*5)capture(c,"wild-stalker-walk-"+k+".png");
        if(a==470)rpgCheck(st!=null,"the root stalker is present");
        if(st!=null&&st.rooting()&&!wildRootSeen&&a>470){wildRootSeen=true;capture(c,"wild-stalker-rooting.png");}
        if(st!=null&&st.handSwinging&&!wildBiteSeen&&a>470){wildBiteSeen=true;capture(c,"wild-stalker-bite.png");}
        if(a==650){rpgCheck(wildRootSeen,"the stalker's root wind-up reaches the client");rpgCheck(wildBiteSeen,"the stalker bites");Aetheria.LOGGER.info("[RpgQA] COMPLETE failed={}",lockFailed);c.scheduleStop();}
    }
    private boolean wildRootSeen,wildBiteSeen;
    private int mntAge;private double mntStart;
    private void mounts(MinecraftClient c){
        c.inGameHud.getChatHud().clear(false);
        if(c.currentScreen instanceof net.minecraft.client.gui.screen.GameMenuScreen||c.currentScreen instanceof com.aetheria.client.CharacterScreen)c.setScreen(null);
        if(tick==20)net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.aetheria.network.CharacterActionPayload("create","warrior","human"));
        if(tick==40){c.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);command(c,"gamemode survival");command(c,"time set noon");command(c,"gamerule doDaylightCycle false");command(c,"gamerule doMobSpawning false");command(c,"gamerule sendCommandFeedback false");command(c,"effect give @s minecraft:resistance 999 4 true");command(c,"tp @s 0.5 -60 0.5 0 10");}
        if(tick<80)return;
        int a=++mntAge;
        var ibex=c.world.getEntitiesByClass(com.aetheria.wildlife.AetherCreatureEntity.class,c.player.getBoundingBox().expand(12),e->e.spec().id().equals("rune_ibex")).stream().findFirst().orElse(null);
        if(a==10){command(c,"summon aetheria:rune_ibex 0.5 -60 3.5 {NoAI:0b}");command(c,"item replace entity @s hotbar.0 with minecraft:wheat 64");command(c,"item replace entity @s hotbar.1 with minecraft:saddle 1");c.player.getInventory().selectedSlot=0;}
        if(a>=30&&a<=230&&a%10==0&&ibex!=null&&!ibex.tamed()){c.player.lookAt(net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES,ibex.getEyePos());c.interactionManager.interactEntity(c.player,ibex,net.minecraft.util.Hand.MAIN_HAND);}
        if(a==240){rpgCheck(ibex!=null&&ibex.tamed(),"the rune ibex is tamed with wheat");capture(c,"mount-tamed.png");c.player.getInventory().selectedSlot=1;}
        if(a==250&&ibex!=null)c.interactionManager.interactEntity(c.player,ibex,net.minecraft.util.Hand.MAIN_HAND);
        if(a==270){rpgCheck(ibex!=null&&ibex.saddled(),"the saddle goes on");c.player.getInventory().selectedSlot=2;}
        if(a==280&&ibex!=null)c.interactionManager.interactEntity(c.player,ibex,net.minecraft.util.Hand.MAIN_HAND);
        if(a==300){rpgCheck(c.player.getVehicle()==ibex&&ibex!=null,"the player rides the ibex");mntStart=c.player.getPos().horizontalLength();c.player.setYaw(0);c.options.forwardKey.setPressed(true);}
        if(a==360)capture(c,"mount-riding.png");
        if(a==400){c.options.forwardKey.setPressed(false);double moved=Math.abs(c.player.getPos().horizontalLength()-mntStart);rpgCheck(moved>6,"riding forward carries the player ("+Math.round(moved)+" blocks)");}
        if(a==420){Aetheria.LOGGER.info("[RpgQA] COMPLETE failed={}",lockFailed);c.scheduleStop();}
    }
    // ---------- classes-: todas as habilidades das 15 classes lançadas em bonecos, conferidas pelo servidor ----------
    private int clsAge;
    private static final int CLS_STEP=84; // longo o bastante para explosões atrasadas (paradoxo, explosão atrasada: 3 s)
    /** classe de abertura, habilidade de abertura, classe de finalização, habilidade de finalização (ordem de ClassTestCommands.COMBOS). */
    private static final String[][] COMBO_STEPS={{"mage","mage_0_0","mage","mage_2_0"},{"mage","mage_1_0","mage","mage_0_0"},{"mage","mage_1_0","warrior","warrior_initiate"},{"berserker","berserker_1_0","berserker","berserker_0_1"},{"mage","mage_2_0","stormcaller","stormcaller_initiate"}};
    private void classes(MinecraftClient c){
        c.inGameHud.getChatHud().clear(false);c.getToastManager().clear();
        if(c.currentScreen instanceof net.minecraft.client.gui.screen.GameMenuScreen||c.currentScreen instanceof com.aetheria.client.CharacterScreen)c.setScreen(null);
        if(tick==40){command(c,"gamemode creative");command(c,"gamerule keepInventory true");command(c,"gamerule doDaylightCycle false");command(c,"gamerule doMobSpawning false");command(c,"gamerule sendCommandFeedback false");command(c,"time set midnight");command(c,"weather clear");command(c,"forceload add -24 -16 24 40");command(c,"fill -24 109 -16 24 109 40 minecraft:polished_andesite");command(c,"fill -24 110 -16 24 130 40 minecraft:air");command(c,"tp @s 0.5 110 0.5 0 0");c.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);}
        if(tick<100)return;
        int a=++clsAge;var all=com.aetheria.character.CharacterCatalog.abilities();int n=all.size();
        if(a<=n*CLS_STEP){
            int i=(a-1)/CLS_STEP,phase=(a-1)%CLS_STEP;var ab=all.get(i);boolean first=i==0||!all.get(i-1).owner().equals(ab.owner());
            if(phase==0){if(first){command(c,"classqa "+ab.owner());c.setScreen(null);}command(c,"classqa targets");}
            if(phase==4)command(c,"classqa ready");
            if(phase==8){c.player.setYaw(0);c.player.setPitch(4);net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.aetheria.network.CastSkillPayload(ab.id()));}
            if(phase==8+Math.max(6,com.aetheria.util.AbilityMath.windupTicks(ab.effect())+4))capture(c,String.format("cast-%03d-%s-%s.png",i,ab.owner(),ab.effect()));
            if(phase==CLS_STEP-4)command(c,"classqa check "+ab.id());
            return;
        }
        int b=a-n*CLS_STEP;var classes=com.aetheria.character.CharacterCatalog.classes();
        if(b<=classes.size()*30){int i=(b-1)/30,phase=(b-1)%30;var v=classes.get(i);
            if(phase==0){c.setScreen(null);command(c,"classqa "+v.id());}
            if(phase==8){var s=new com.aetheria.client.ClassTreeScreen();s.selectNode(v.id()+"_b0_6");c.setScreen(s);}
            if(phase==22)capture(c,"tree-"+v.id()+".png");
            return;
        }
        int d=b-classes.size()*30;
        if(d==5){c.setScreen(null);command(c,"classqa respec");}
        if(d==15)command(c,"classqa combinations");
        // Cada combo de propósito: abertura (classe, habilidade), depois finalização (classe, habilidade) no mesmo boneco.
        if(d>=40&&d<40+COMBO_STEPS.length*90){int i=(d-40)/90,k=(d-40)%90;var st=COMBO_STEPS[i];
            if(k==0){command(c,"classqa "+st[0]);command(c,"classqa targets");}
            if(k==4){command(c,"classqa ready");command(c,"classqa combo "+i+" base");}
            if(k==8){c.player.setYaw(0);c.player.setPitch(4);net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.aetheria.network.CastSkillPayload(st[1]));}
            if(k==30){c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);capture(c,"combo-"+i+"-state.png");c.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);}
            if(k==36&&!st[2].equals(st[0]))command(c,"classqa "+st[2]);
            if(k==40)command(c,"classqa ready");
            if(k==44){c.player.setYaw(0);c.player.setPitch(4);net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.aetheria.network.CastSkillPayload(st[3]));}
            if(k==58)capture(c,"combo-"+i+".png");
            if(k==85)command(c,"classqa combo "+i+" check");}
        int e=d-COMBO_STEPS.length*90;
        if(e==60)command(c,"classqa summary");
        if(e==80)c.scheduleStop();
    }
    // ---------- bigfoes-: o Leviatã da Maré no seu santuário e o Guardião das Raízes em Raizfundia, enfrentados até o fim ----------
    private int bfAge,bfIndex,bfHurts,bfShots;private final java.util.Set<Integer> bfAttacks=new java.util.TreeSet<>();private int bfLast,bfMaxPhase;private float bfHealthSeen=-1;
    private net.minecraft.entity.LivingEntity bfBoss(MinecraftClient c){
        Class<? extends net.minecraft.entity.LivingEntity> type=bfIndex==0?com.aetheria.ocean.LeviathanEntity.class:com.aetheria.entity.RootWardenEntity.class;
        return c.world.getEntitiesByClass(type,c.player.getBoundingBox().expand(70),e->true).stream().findFirst().orElse(null);
    }
    private void bigFoes(MinecraftClient c){
        c.inGameHud.getChatHud().clear(false);c.getToastManager().clear();
        if(c.currentScreen instanceof net.minecraft.client.gui.screen.GameMenuScreen||c.currentScreen instanceof com.aetheria.client.CharacterScreen)c.setScreen(null);
        if(tick==20)net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.aetheria.network.CharacterActionPayload("create","warrior","human"));
        if(tick==40){command(c,"gamemode creative");command(c,"time set day");command(c,"gamerule doDaylightCycle false");command(c,"gamerule doMobSpawning false");command(c,"gamerule sendCommandFeedback false");command(c,"weather clear");c.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);}
        if(tick<80)return;
        if(bfIndex>=2){if(bfAge++==0){Aetheria.LOGGER.info("[RpgQA] COMPLETE failed={}",lockFailed);c.scheduleStop();}return;}
        int a=++bfAge;String name=bfIndex==0?"Leviathan":"Root Warden";
        // Preparação: a arena autoral a partir do seu template, depois o encontro aberto do jeito que um jogador o abre.
        if(bfIndex==0){
            if(a==1){command(c,"forceload add 0 0 80 80");command(c,"effect give @s night_vision 100000 0 true");command(c,"effect give @s water_breathing 100000 0 true");command(c,"tp @s 32 110 0");}
            if(a==30)command(c,"place template aetheria:ocean/tidal_sanctum 0 80 0");
            if(a==80){command(c,"gamemode survival");command(c,"oceanqa seals");}
        }else{
            if(a==1){command(c,"gamemode creative");command(c,"forceload remove all");command(c,"forceload add 0 0 80 80");command(c,"tp @s 39.5 110 17.5");}
            if(a==30)command(c,"place template aetheria:dungeon_forest/base 0 100 0");
            if(a==60)command(c,"tp @s 39.5 101 17.5 0 0");
            if(a==80){command(c,"gamemode survival");command(c,"foeqa warden");}
        }
        if(a==82){command(c,"effect give @s resistance 100000 2 true");command(c,"effect give @s regeneration 100000 2 true");command(c,"effect give @s saturation 100000 0 true");
            command(c,"item replace entity @s hotbar.0 with minecraft:netherite_sword");bfAttacks.clear();bfHurts=0;bfShots=0;bfLast=0;bfMaxPhase=1;}
        if(a<100)return;
        var boss=bfBoss(c);
        if(a==100)rpgCheck(boss!=null,name+" wakes in its arena");
        if(boss!=null&&boss.isAlive()){
            int attack=boss instanceof com.aetheria.ocean.LeviathanEntity l?l.attack():((com.aetheria.entity.RootWardenEntity)boss).visualAttack();
            if(attack!=0&&attack!=bfLast){bfAttacks.add(attack);if(bfShots<4&&a>140){bfShots++;capture(c,String.format("%s-attack-%d-%d.png",bfIndex==0?"leviathan":"warden",attack,a));}}
            bfLast=attack;
            int phase=boss instanceof com.aetheria.entity.RootWardenEntity w?w.phase():com.aetheria.util.CombatRules.phase(boss.getHealth(),boss.getMaxHealth());bfMaxPhase=Math.max(bfMaxPhase,phase);
            if(c.player.hurtTime==9)bfHurts++;
            // Fica na luta: encara e golpeia quando está perto (o guardião fica protegido até as âncoras caírem).
            c.player.lookAt(net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES,boss.getBoundingBox().getCenter());
            if(a%12==0&&c.player.distanceTo(boss)<4.5)c.interactionManager.attackEntity(c.player,boss);
            if(c.player.getHealth()<8&&a%20==0)command(c,"effect give @s instant_health 1 1 true");
        }
        if(bfIndex==1&&a%60==0&&a>=120&&a<1500)command(c,"foeqa anchors");
        // Quarenta segundos do jeito que ele quiser, depois a vida empurrada pelas fases.
        if(a==900){rpgCheck(bfAttacks.size()>=2,name+" varies its attacks ("+bfAttacks+")");command(c,"foeqa status");
            command(c,"data merge entity @e[type=aetheria:"+(bfIndex==0?"abyssal_leviathan":"root_warden")+",limit=1] {Health:"+(bfIndex==0?"300":"210")+".0f}");}
        if(a==1200)command(c,"data merge entity @e[type=aetheria:"+(bfIndex==0?"abyssal_leviathan":"root_warden")+",limit=1] {Health:"+(bfIndex==0?"130":"100")+".0f}");
        if(a==1500){command(c,"foeqa status");rpgCheck(bfMaxPhase>=3,name+" reaches its third phase ("+bfMaxPhase+")");rpgCheck(bfHurts>=1,name+" lands blows on the player ("+bfHurts+" hits)");}
        if(a==1510){if(bfIndex==0)command(c,"oceanqa boss");
            command(c,"data merge entity @e[type=aetheria:"+(bfIndex==0?"abyssal_leviathan":"root_warden")+",limit=1] {Health:1.0f}");}
        if(a==1515&&bfIndex==1)command(c,"foeqa anchors");
        if(a==1520)command(c,"damage @e[type=aetheria:"+(bfIndex==0?"abyssal_leviathan":"root_warden")+",limit=1] 10 minecraft:player_attack by @s");
        if(a==1600){rpgCheck(boss==null||!boss.isAlive(),name+" falls");capture(c,(bfIndex==0?"leviathan":"warden")+"-defeated.png");}
        if(a==1700){
            if(bfIndex==0){boolean heart=!c.world.getEntitiesByClass(net.minecraft.entity.ItemEntity.class,c.player.getBoundingBox().expand(40),i->i.getStack().isOf(com.aetheria.ocean.OceanContent.HEART)).isEmpty()||c.player.getInventory().count(com.aetheria.ocean.OceanContent.HEART)>0;
                rpgCheck(heart,"the Leviathan leaves the heart of the tides");}
            else rpgCheck(c.player.getInventory().count(com.aetheria.worldcontent.WorldContent.ANCIENT_HEART)>0,"the Root Warden's victory gives the ancient heart");
            rpgCheck(!BossMusic.playing(),name+": the battle music ends with the fight");
            Aetheria.LOGGER.info("[FoeQA] {} attacks={} hits={} maxPhase={}",name,bfAttacks,bfHurts,bfMaxPhase);
            bfIndex++;bfAge=0;command(c,"gamemode creative");command(c,"effect clear @s");}
    }
    // ---------- trees-: derrubar uma árvore inteira pela base, um bloco só quando agachado, nunca uma cabana de troncos ----------
    private int trAge;
    private void trees(MinecraftClient c){
        c.inGameHud.getChatHud().clear(false);c.getToastManager().clear();
        if(c.currentScreen instanceof net.minecraft.client.gui.screen.GameMenuScreen||c.currentScreen instanceof com.aetheria.client.CharacterScreen)c.setScreen(null);
        if(tick==20)net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.aetheria.network.CharacterActionPayload("create","warrior","human"));
        if(tick==40){command(c,"gamemode creative");command(c,"time set noon");command(c,"gamerule doDaylightCycle false");command(c,"gamerule doMobSpawning false");command(c,"gamerule sendCommandFeedback false");command(c,"tp @s 0.5 -60 0.5 -90 10");}
        if(tick<80)return;
        int a=++trAge;
        if(a==20)command(c,"forceload add -16 -32 96 32");
        if(a==60)command(c,"treeqa build");
        if(a==120){command(c,"tp @s 30 -52 -14 0 25");c.options.hudHidden=true;}
        if(a==170)capture(c,"trees-before.png");
        if(a==176)command(c,"tp @s 0.5 -60 0.5 -90 10");
        if(a==178)command(c,"treeqa run");
        if(a==180)command(c,"tp @s 30 -52 -14 0 25");
        if(a==184)capture(c,"trees-falling.png");
        if(a==200)capture(c,"trees-fallen.png");
        if(a==420)capture(c,"trees-after.png");
        if(a==430){c.options.hudHidden=false;command(c,"treeqa check");}
        if(a==460){Aetheria.LOGGER.info("[RpgQA] COMPLETE failed={}",lockFailed);c.scheduleStop();}
    }
    // ---------- qol-: mineração de veio, colheita rápida, organizar a mochila e coletar para a mochila nas costas, ponto de morte ----------
    private int qlAge;
    private void qolClick(MinecraftClient c,BlockPos pos){c.interactionManager.interactBlock(c.player,Hand.MAIN_HAND,new net.minecraft.util.hit.BlockHitResult(Vec3d.ofCenter(pos),Direction.UP,pos,false));}
    private void qolShot(MinecraftClient c,String name){c.getToastManager().clear();ScreenshotRecorder.saveScreenshot(c.runDirectory,"round-"+round+"-"+name,c.getFramebuffer(),m->Aetheria.LOGGER.info("[BossQA] screenshot {}",m.getString()));}
    private void qol(MinecraftClient c){
        if(qlAge<415)c.inGameHud.getChatHud().clear(false);
        c.getToastManager().clear();
        if(qlAge==0&&(c.currentScreen instanceof net.minecraft.client.gui.screen.GameMenuScreen||c.currentScreen instanceof com.aetheria.client.CharacterScreen))c.setScreen(null);
        if(!c.player.isAlive()){c.player.requestRespawn();c.setScreen(null);}
        if(tick==20)net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.aetheria.network.CharacterActionPayload("create","warrior","human"));
        if(tick==40){command(c,"gamemode survival");command(c,"time set noon");command(c,"gamerule doDaylightCycle false");command(c,"gamerule doMobSpawning false");command(c,"gamerule sendCommandFeedback false");command(c,"effect give @s resistance 100000 4 true");command(c,"tp @s 0.5 -60 0.5 0 0");}
        if(tick<80)return;
        int a=++qlAge;
        if(a==10){c.player.getInventory().selectedSlot=0;command(c,"clear @s");}
        if(a==20)command(c,"forceload add -16 -16 64 64");
        // Mineração de veio: sete veios a leste do início, quebrados pelo caminho real de sobrevivência no servidor.
        if(a==40)command(c,"qolqa vein build");
        if(a==60){command(c,"tp @s 26 -55 -12 0 16");c.options.hudHidden=true;}
        if(a==90)qolShot(c,"qol-vein-before.png");
        if(a==100)command(c,"qolqa vein run");
        if(a==120)qolShot(c,"qol-vein-after.png");
        if(a==130){c.options.hudHidden=false;command(c,"qolqa vein check");}
        // Colheita rápida: cliques direitos reais numa fileira de plantações maduras; a segunda da direita agachado, uma ainda verde.
        if(a==140)command(c,"tp @s 0.5 -60 0.5 0 40");
        if(a==150)command(c,"qolqa crops build");
        if(a==175)qolShot(c,"qol-crops-grown.png");
        int[] row={-3,-2,-1,0,1,3};
        for(int i=0;i<row.length;i++)if(a==180+i*4)qolClick(c,new BlockPos(row[i],-60,3));
        if(a==206)c.options.sneakKey.setPressed(true);
        if(a==218)qolClick(c,new BlockPos(2,-60,3));
        if(a==224)c.options.sneakKey.setPressed(false);
        if(a==240)qolShot(c,"qol-crops-harvested.png");
        if(a==245)command(c,"qolqa crops check");
        // Mochila: uma mochila bagunçada nas costas, aberta e organizada com o botão Organizar.
        if(a==260)command(c,"qolqa pack prep");
        if(a==270)command(c,"packqa open");
        if(a==300){rpgCheck(c.currentScreen instanceof com.aetheria.client.backpack.BackpackScreen,"the worn pack opens for sorting");qolShot(c,"qol-pack-before.png");}
        if(a==305){var button=c.currentScreen==null?null:c.currentScreen.children().stream().filter(w->w instanceof net.minecraft.client.gui.widget.ButtonWidget).map(w->(net.minecraft.client.gui.widget.ButtonWidget)w).findFirst().orElse(null);
            rpgCheck(button!=null&&button.getMessage().getString().equals(net.minecraft.text.Text.translatable("backpack.aetheria.sort").getString()),"the backpack screen has the sort button");if(button!=null)button.onPress();}
        if(a==325)qolShot(c,"qol-pack-sorted.png");
        if(a==330)c.player.closeHandledScreen();
        if(a==340)command(c,"qolqa pack check");
        // Um inventário cheio pegando diamantes: eles vão para a mochila nas costas; uma mochila no chão não recebe.
        if(a==350)command(c,"qolqa pack fill");
        if(a==400)command(c,"qolqa pack pickup");
        // Ponto de morte: morre em 40 -60 40, renasce, lê a mensagem e o HUD, depois anda até o local.
        if(a==410)command(c,"tp @s 40.5 -60 40.5");
        if(a==420)command(c,"kill @s");
        if(a==480){command(c,"qolqa death check");rpgCheck(com.aetheria.client.comfort.DeathPointHud.active(),"the death hint is on after respawn");c.player.setPitch(10);}
        if(a==490)qolShot(c,"qol-death-hud.png");
        if(a==500)command(c,"tp @s 40.5 -60 42");
        if(a==530){command(c,"qolqa death near");rpgCheck(!com.aetheria.client.comfort.DeathPointHud.active(),"the death hint goes once within 4 blocks");}
        if(a==540)qolShot(c,"qol-death-cleared.png");
        if(a==560){Aetheria.LOGGER.info("[RpgQA] COMPLETE failed={}",lockFailed);c.scheduleStop();}
    }
    // ---------- audit-: todo item, bloco, criatura e som do Aetheria conferido quanto a modelo, nome e arquivo de som; o guia de teclas e a tela de acessórios capturados ----------
    private int auAge;
    private void registryAudit(MinecraftClient c){
        var missingModel=new java.util.ArrayList<String>();var unnamed=new java.util.ArrayList<String>();var noTab=new java.util.ArrayList<String>();var noSound=new java.util.ArrayList<String>();
        var missing=c.getBakedModelManager().getMissingModel();
        net.minecraft.item.ItemGroups.updateDisplayContext(c.player.networkHandler.getEnabledFeatures(),true,c.world.getRegistryManager());
        var tabbed=new java.util.HashSet<net.minecraft.item.Item>();
        for(var g:net.minecraft.item.ItemGroups.getGroups())for(var s:g.getDisplayStacks())tabbed.add(s.getItem());
        int items=0,blocks=0,entities=0,sounds=0,effects=0;
        for(var id:net.minecraft.registry.Registries.ITEM.getIds()){if(!id.getNamespace().equals("aetheria"))continue;items++;var item=net.minecraft.registry.Registries.ITEM.get(id);var stack=new net.minecraft.item.ItemStack(item);
            if(c.getItemRenderer().getModels().getModel(stack)==missing)missingModel.add("item:"+id.getPath());
            if(!net.minecraft.client.resource.language.I18n.hasTranslation(item.getTranslationKey()))unnamed.add(item.getTranslationKey());
            if(!tabbed.contains(item))noTab.add(id.getPath());}
        for(var id:net.minecraft.registry.Registries.BLOCK.getIds()){if(!id.getNamespace().equals("aetheria"))continue;blocks++;var block=net.minecraft.registry.Registries.BLOCK.get(id);
            for(var state:block.getStateManager().getStates())if(state.getRenderType()==net.minecraft.block.BlockRenderType.MODEL&&c.getBlockRenderManager().getModel(state)==missing){missingModel.add("block:"+state);break;}
            if(!net.minecraft.client.resource.language.I18n.hasTranslation(block.getTranslationKey()))unnamed.add(block.getTranslationKey());}
        for(var id:net.minecraft.registry.Registries.ENTITY_TYPE.getIds()){if(!id.getNamespace().equals("aetheria"))continue;entities++;var type=net.minecraft.registry.Registries.ENTITY_TYPE.get(id);
            if(!net.minecraft.client.resource.language.I18n.hasTranslation(type.getTranslationKey()))unnamed.add(type.getTranslationKey());}
        for(var id:net.minecraft.registry.Registries.STATUS_EFFECT.getIds()){if(!id.getNamespace().equals("aetheria"))continue;effects++;var e=net.minecraft.registry.Registries.STATUS_EFFECT.get(id);
            if(!net.minecraft.client.resource.language.I18n.hasTranslation(e.getTranslationKey()))unnamed.add(e.getTranslationKey());}
        for(var id:net.minecraft.registry.Registries.SOUND_EVENT.getIds()){if(!id.getNamespace().equals("aetheria"))continue;sounds++;
            var set=c.getSoundManager().get(id);if(set==null||set.getSound(net.minecraft.util.math.random.Random.create())==net.minecraft.client.sound.SoundManager.MISSING_SOUND)noSound.add(id.getPath());}
        Aetheria.LOGGER.info("[AuditQA] checked items={} blocks={} entities={} effects={} sounds={}",items,blocks,entities,effects,sounds);
        Aetheria.LOGGER.info("[AuditQA] missing models {} {}",missingModel.size(),missingModel);
        Aetheria.LOGGER.info("[AuditQA] untranslated {} {}",unnamed.size(),unnamed);
        Aetheria.LOGGER.info("[AuditQA] not in a creative tab {} {}",noTab.size(),noTab);
        Aetheria.LOGGER.info("[AuditQA] sounds without a file {} {}",noSound.size(),noSound);
        rpgCheck(missingModel.isEmpty(),"every Aetheria item and block has a model ("+missingModel.size()+" missing)");
        rpgCheck(unnamed.isEmpty(),"every Aetheria name is translated ("+unnamed.size()+" missing)");
        rpgCheck(noSound.isEmpty(),"every Aetheria sound event has a sound file ("+noSound.size()+" missing)");
    }
    private void audit(MinecraftClient c){
        c.inGameHud.getChatHud().clear(false);c.getToastManager().clear();
        if(auAge==0&&(c.currentScreen instanceof net.minecraft.client.gui.screen.GameMenuScreen||c.currentScreen instanceof com.aetheria.client.CharacterScreen))c.setScreen(null);
        if(tick==20)net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.aetheria.network.CharacterActionPayload("create","warrior","human"));
        if(tick==40){command(c,"gamemode creative");command(c,"time set noon");command(c,"gamerule doDaylightCycle false");command(c,"gamerule doMobSpawning false");command(c,"gamerule sendCommandFeedback false");}
        if(tick<80)return;
        int a=++auAge;
        if(a==10)registryAudit(c);
        if(a==30){c.setScreen(new com.aetheria.client.journey.TravelerDiaryScreen(com.aetheria.journey.DiaryRules.Section.CONTROLS));}
        if(a==50)capture(c,"audit-key-guide.png");
        if(a==60){c.setScreen(null);command(c,"give @s aetheria:ring_strength");command(c,"give @s aetheria:mask_owl");}
        if(a==70)com.aetheria.client.accessory.AccessoryClient.open();
        if(a==90)capture(c,"audit-accessories.png");
        if(a==100)c.setScreen(null);
        // Num mundo gerado: uma árvore da floresta derrubada pela base.
        boolean wild=c.runDirectory.getName().contains("world-");
        if(wild&&a==110)command(c,"effect give @s resistance 100000 4 true");
        if(wild&&a==130)command(c,"aetheria perf goto minecraft:forest,minecraft:birch_forest");
        if(wild&&a==400){command(c,"gamemode survival");command(c,"treeqa natural");}
        if(wild&&a==405)capture(c,"audit-natural-felling.png");
        if(wild&&a==640)capture(c,"audit-natural-felled.png");
        if(a==(wild?660:120)){Aetheria.LOGGER.info("[RpgQA] COMPLETE failed={}",lockFailed);c.scheduleStop();}
    }
    // ---------- flyers-: pássaros continuam voando (ou pousam e ficam de pé), nunca parados no ar; NPCs da história com suas skins pintadas ----------
    private int flAge,flSamples,flStalled,flPerched,flAir;private double flHeight;
    private void flyers(MinecraftClient c){
        c.inGameHud.getChatHud().clear(false);c.getToastManager().clear();
        if(flAge==0&&(c.currentScreen instanceof net.minecraft.client.gui.screen.GameMenuScreen||c.currentScreen instanceof com.aetheria.client.CharacterScreen))c.setScreen(null);
        if(tick==20)net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.aetheria.network.CharacterActionPayload("create","warrior","human"));
        if(tick==40){command(c,"gamemode creative");command(c,"time set noon");command(c,"gamerule doDaylightCycle false");command(c,"gamerule doMobSpawning false");command(c,"gamerule sendCommandFeedback false");command(c,"tp @s 0.5 -60 0.5 0 0");}
        if(tick<80)return;
        int a=++flAge;
        if(a==10){command(c,"kill @e[type=!player]");command(c,"fill -30 -60 -30 30 -40 30 air");}
        if(a==20){int n=0;for(var spec:com.aetheria.wildlife.CreatureCatalog.SPECS){if(!spec.flying()||spec.hostile()||spec.elite())continue;if(n>=10)break;
            command(c,String.format(java.util.Locale.ROOT,"summon aetheria:%s %d -55 %d {PersistenceRequired:1b}",spec.id(),-8+(n%5)*4,10+(n/5)*4));n++;}
            Aetheria.LOGGER.info("[FlyQA] summoned {} flyers",n);}
        if(a>=200&&a<1400&&a%10==0){
            for(var e:c.world.getEntitiesByClass(com.aetheria.wildlife.AetherCreatureEntity.class,c.player.getBoundingBox().expand(96),e->e.spec()!=null&&e.spec().flying())){
                flSamples++;double speed=e.getVelocity().length();boolean ground=e.isOnGround();
                if(ground)flPerched++;else{flAir++;flHeight+=e.getY()-(-60);if(speed<.012&&!e.resting())flStalled++;}
            }}
        if(a==300){c.options.hudHidden=true;command(c,"tp @s 0.5 -52 -14 0 20");}
        if(a==320)capture(c,"flyers-1.png");
        if(a==700)capture(c,"flyers-2.png");
        if(a==1400){c.options.hudHidden=false;
            double stalled=flAir==0?1:flStalled/(double)flAir;
            Aetheria.LOGGER.info("[FlyQA] samples={} air={} perched={} stalledInAir={} ({}%) meanHeight={}",flSamples,flAir,flPerched,flStalled,Math.round(stalled*100),flAir==0?0:Math.round(flHeight/flAir));
            rpgCheck(flSamples>500,"flyers watched ("+flSamples+" samples)");
            rpgCheck(stalled<.1,"flyers rarely hang still in the air ("+Math.round(stalled*100)+"% of airborne samples)");
            rpgCheck(flPerched>0,"flyers land and stand on the ground sometimes ("+flPerched+" samples)");
            command(c,"kill @e[type=!player]");}
        if(a>=1420&&a<1428&&a%2==0){String[] who={"nilo","iara","vespera","orun"};int i=(a-1420)/2;command(c,"tp @s "+(-3+i*2)+".5 -60 4.5 180 0");command(c,"aetheria npc spawn "+who[i]);}
        if(a==1440){command(c,"tp @s 0.5 -60 -1.5 0 5");command(c,"effect give @e[type=!player] slowness 100 255 true");}
        if(a==1480)c.options.hudHidden=true;
        if(a==1500)capture(c,"npcs-skins.png");
        if(a==1510){var npcs=c.world.getEntitiesByClass(com.aetheria.entity.StoryNpcEntity.class,c.player.getBoundingBox().expand(32),e->true);
            rpgCheck(npcs.size()>=4,"story NPCs spawned ("+npcs.size()+")");
            for(var n:npcs)rpgCheck(c.getEntityRenderDispatcher().getRenderer(n) instanceof com.aetheria.client.model.StoryNpcRenderer,n.identity()+" uses the painted-skin renderer");
            c.options.hudHidden=false;}
        if(a==1530){Aetheria.LOGGER.info("[RpgQA] COMPLETE failed={}",lockFailed);c.scheduleStop();}
    }
    // ---------- packs-: mochilas de todos os níveis, usadas sobre um peitoral, abertas pela tecla e pela mão ----------
    private int pkAge;
    private void packs(MinecraftClient c){
        c.inGameHud.getChatHud().clear(false);c.getToastManager().clear();
        if(pkAge==0&&(c.currentScreen instanceof net.minecraft.client.gui.screen.GameMenuScreen||c.currentScreen instanceof com.aetheria.client.CharacterScreen))c.setScreen(null);
        if(tick==20)net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.aetheria.network.CharacterActionPayload("create","warrior","human"));
        if(tick==40){command(c,"gamemode survival");command(c,"time set noon");command(c,"gamerule doDaylightCycle false");command(c,"gamerule doMobSpawning false");command(c,"gamerule sendCommandFeedback false");command(c,"effect give @s resistance 100000 4 true");command(c,"tp @s 0.5 -60 0.5 0 0");}
        if(tick<80)return;
        int a=++pkAge;
        if(a==10){c.player.getInventory().selectedSlot=0;command(c,"clear @s");}
        if(a==20)command(c,"packqa give obsidian");
        if(a==30)command(c,"packqa equip");
        if(a==40)command(c,"packqa check");
        // O caminho da tecla de abrir: a mochila nas costas, oito fileiras.
        if(a==60)command(c,"packqa open");
        if(a==90){rpgCheck(c.currentScreen instanceof com.aetheria.client.backpack.BackpackScreen,"the worn obsidian backpack opens");capture(c,"pack-screen-obsidian.png");}
        if(a==100)c.player.closeHandledScreen();
        // Na mão: clique direito abre, com o slot travado.
        if(a==110){c.player.getInventory().selectedSlot=0;command(c,"packqa give copper");}
        if(a==125)c.interactionManager.interactItem(c.player,net.minecraft.util.Hand.MAIN_HAND);
        if(a==150){rpgCheck(c.currentScreen instanceof com.aetheria.client.backpack.BackpackScreen,"right click opens the backpack in the hand");capture(c,"pack-screen-hand.png");}
        if(a==160)c.player.closeHandledScreen();
        if(a==170)command(c,"clear @s aetheria:copper_backpack");
        // Vista nas costas: sem armadura, sobre um peitoral de ferro, agachado e de lado.
        if(a==180){c.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);c.player.setYaw(0);c.player.setPitch(15);}
        if(a==200)capture(c,"pack-back.png");
        if(a==205)command(c,"item replace entity @s armor.chest with minecraft:iron_chestplate");
        if(a==230)capture(c,"pack-back-chestplate.png");
        if(a==235)c.options.sneakKey.setPressed(true);
        if(a==255)capture(c,"pack-back-sneaking.png");
        if(a==260){c.options.sneakKey.setPressed(false);c.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_FRONT);c.player.setYaw(90);}
        if(a==285)capture(c,"pack-side.png");
        // O slot extra na tela de acessórios, ao lado dos anéis e da máscara.
        if(a==295){c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);com.aetheria.client.accessory.AccessoryClient.open();}
        if(a==320)capture(c,"pack-accessory-slot.png");
        if(a==330)c.player.closeHandledScreen();
        // A tecla de vestir: das costas para a mão vazia, depois de volta.
        if(a==334)command(c,"packqa cycle");
        if(a==336)c.player.getInventory().selectedSlot=1;
        if(a==340)command(c,"packqa toggle");
        if(a==355)rpgCheck(c.player.getMainHandStack().getItem() instanceof com.aetheria.backpack.BackpackItem,"the wear key takes the pack off into the hand");
        if(a==360)command(c,"packqa toggle");
        if(a==375)rpgCheck(c.player.getMainHandStack().isEmpty(),"the wear key puts it back on");
        if(a==380)command(c,"packqa check");
        if(a==400){Aetheria.LOGGER.info("[RpgQA] COMPLETE failed={}",lockFailed);c.scheduleStop();}
    }
    private int behAge;private final java.util.Map<Integer,float[]> beh=new java.util.HashMap<>();
    private void behavior(MinecraftClient c){
        c.inGameHud.getChatHud().clear(false);
        if(c.currentScreen instanceof net.minecraft.client.gui.screen.GameMenuScreen||c.currentScreen instanceof com.aetheria.client.CharacterScreen)c.setScreen(null);
        if(tick==20)net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.aetheria.network.CharacterActionPayload("create","warrior","human"));
        if(tick==40){command(c,"gamemode spectator");command(c,"time set noon");command(c,"gamerule doDaylightCycle false");command(c,"gamerule doMobSpawning false");command(c,"gamerule sendCommandFeedback false");command(c,"tp @s -10 10 50 0 60");}
        if(tick<80)return;
        int a=++behAge;
        // Uma piscina funda para nadadores (x 0..80), campo aberto para andarilhos e voadores (x -90..-10).
        if(a==5)for(int x=0;x<=80;x+=20)command(c,"fill "+x+" -60 0 "+Math.min(80,x+19)+" -45 80 minecraft:stone");
        if(a==15)for(int x=1;x<=79;x+=20)command(c,"fill "+x+" -59 1 "+Math.min(79,x+19)+" -46 79 minecraft:water");
        if(a==30)command(c,"aetheria zoo");
        if(a>=100&&a<=1300)for(var e:c.world.getEntitiesByClass(com.aetheria.wildlife.AetherCreatureEntity.class,c.player.getBoundingBox().expand(300),x->true)){
            var st=beh.computeIfAbsent(e.getId(),k->new float[]{e.bodyYaw,0,(float)e.getX(),(float)e.getZ(),0});
            st[1]+=Math.abs(net.minecraft.util.math.MathHelper.wrapDegrees(e.bodyYaw-st[0]));st[0]=e.bodyYaw;
            st[4]=(float)Math.max(st[4],Math.hypot(e.getX()-st[2],e.getZ()-st[3]));}
        if(a==700)capture(c,"behavior-pool.png");
        if(a==1310){int spinners=0;
            for(var e:c.world.getEntitiesByClass(com.aetheria.wildlife.AetherCreatureEntity.class,c.player.getBoundingBox().expand(300),x->true)){var st=beh.get(e.getId());if(st==null)continue;
                float perSec=st[1]/60F;boolean spin=perSec>45&&st[4]<6;if(spin)spinners++;
                Aetheria.LOGGER.info("[Behavior] {} turn={}deg/s travel={} {}",e.spec().id(),Math.round(perSec),Math.round(st[4]),spin?"SPIN":"ok");}
            rpgCheck(spinners==0,"no creature spins in place ("+spinners+")");}
        if(a==1320){Aetheria.LOGGER.info("[RpgQA] COMPLETE failed={}",lockFailed);c.scheduleStop();}
    }
    private int natAge;
    private void natural(MinecraftClient c){
        c.inGameHud.getChatHud().clear(false);
        if(c.currentScreen instanceof net.minecraft.client.gui.screen.GameMenuScreen||c.currentScreen instanceof com.aetheria.client.CharacterScreen)c.setScreen(null);
        if(tick==20)net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.aetheria.network.CharacterActionPayload("create","warrior","human"));
        if(tick==40){command(c,"gamemode spectator");command(c,"time set noon");command(c,"gamerule doDaylightCycle false");command(c,"gamerule sendCommandFeedback false");}
        if(tick<80)return;
        int a=++natAge;
        String[] list=c.runDirectory.getName().contains("lairs")?new String[]{"minecraft:desert_pyramid","arena_minotauro","labirinto_naja"}
            :c.runDirectory.getName().contains("regions")?new String[]{"desert_sanctuary","frozen_lookout","mountain_workshop","jungle_ruin","swamp_waystation","forest_sanctuary"}
            :new String[]{"plains_waystation","plains_lookout","plains_workshop"};
        for(int i=0;i<list.length;i++){int base=20+i*500;
            if(a==base)command(c,(c.runDirectory.getName().contains("lairs")?"aetheria lairscan ":"aetheria goto ")+(list[i].contains(":")?list[i]:"aetheria:"+list[i]));
            if(a==base+300)command(c,"aetheria lairhere "+(list[i].contains(":")?list[i]:"aetheria:"+list[i]));
            if(a==base+420)capture(c,"natural-"+list[i].replace(":","_")+".png");
            if(a==base+425)command(c,"tp @s ~ ~30 ~18 0 89");
            if(a==base+490)capture(c,"natural-"+list[i].replace(":","_")+"-top.png");}
        if(a==20+list.length*500){Aetheria.LOGGER.info("[RpgQA] COMPLETE failed={}",lockFailed);c.scheduleStop();}
    }
    private int compAge;
    private void compounds(MinecraftClient c){
        c.inGameHud.getChatHud().clear(false);
        if(c.currentScreen instanceof net.minecraft.client.gui.screen.GameMenuScreen||c.currentScreen instanceof com.aetheria.client.CharacterScreen)c.setScreen(null);
        if(tick==20)net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.aetheria.network.CharacterActionPayload("create","warrior","human"));
        if(tick==40){c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);command(c,"gamemode creative");command(c,"time set noon");command(c,"gamerule doDaylightCycle false");command(c,"gamerule doMobSpawning false");command(c,"gamerule sendCommandFeedback false");}
        if(tick<80)return;
        int a=++compAge;
        String[] list={"plains_waystation","desert_sanctuary","frozen_lookout","forest_workshop","jungle_ruin","caves_sanctuary","mountain_vault"};
        for(int i=0;i<list.length;i++){int base=20+i*140,x=200+i*80;
            if(a==base){command(c,"gamemode spectator");command(c,"tp @s "+(x+14)+" 26 -25 0 30");command(c,"fill "+(x-8)+" 0 -8 "+(x+48)+" 4 48 minecraft:dirt");command(c,"fill "+(x-8)+" 5 -8 "+(x+48)+" 5 48 minecraft:grass_block");}
            if(a==base+40)command(c,"place template aetheria:regional/"+list[i]+" "+x+" 0 0");
            if(a==base+60){int chests=0;for(int dx=0;dx<40;dx++)for(int dz=0;dz<40;dz++)for(int y=0;y<12;y++){var st=c.world.getBlockState(new net.minecraft.util.math.BlockPos(x+dx,y,dz));if(st.isOf(net.minecraft.block.Blocks.CHEST))chests++;}rpgCheck(chests>=1,list[i]+" has a hidden cellar chest ("+chests+")");}
            if(a==base+75)capture(c,"compound-"+list[i]+".png");
            if(a==base+80)command(c,"tp @s "+(x+34)+" 18 34 135 25");
            if(a==base+110)capture(c,"compound-"+list[i]+"-side.png");}
        if(a==1020){command(c,"gamemode spectator");command(c,"tp @s -120 -48 -150 0 30");}
        if(a==1030)for(int i=0;i<16;i++)command(c,"place feature aetheria:landscape_detail "+(-140+(i%4)*12)+" -60 "+(-130+(i/4)*12));
        if(a==1050)capture(c,"compound-landscape.png");
        if(a==1060){command(c,"gamemode creative");command(c,"tp @s -40 -59 -40 0 10");}
        if(a==1080){String[] mobs={"rune_ibex","feathered_wyrm","river_crab","walking_sapling","ember_drake","glade_pixie"};for(int i=0;i<mobs.length;i++)command(c,"summon aetheria:"+mobs[i]+" "+(-46+i*2.5)+" -60 -30 {NoAI:0b}");}
        if(a==1100){command(c,"damage @e[type=aetheria:rune_ibex,limit=1] 1 minecraft:generic");capture(c,"compound-creatures-hurt.png");}
        if(a==1160){capture(c,"compound-creatures.png");rpgCheck(c.world.getEntitiesByClass(com.aetheria.wildlife.AetherCreatureEntity.class,c.player.getBoundingBox().expand(24),e->true).size()>=5,"creatures animate with the life layer");}
        if(a==1180){Aetheria.LOGGER.info("[RpgQA] COMPLETE failed={}",lockFailed);c.scheduleStop();}
    }
    private int worldAge;
    private void worldTour(MinecraftClient c){
        if(c.currentScreen instanceof net.minecraft.client.gui.screen.GameMenuScreen||c.currentScreen instanceof com.aetheria.client.CharacterScreen)c.setScreen(null);
        if(tick==20)net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.aetheria.network.CharacterActionPayload("create","warrior","human"));
        if(tick==40){c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);command(c,"gamemode spectator");command(c,"time set noon");command(c,"gamerule doDaylightCycle false");command(c,"gamerule sendCommandFeedback false");command(c,"tp @s 0 190 0 45 35");}
        if(tick<60)return;
        int a=++worldAge;
        c.inGameHud.getChatHud().clear(false);
        // Relevo: quatro vistas do alto sobre o spawn.
        for(int i=0;i<4;i++){if(a==400+i*60)command(c,"tp @s 0 190 0 "+(i*90+45)+" 28");if(a==450+i*60)capture(c,"world-relief-"+(i+1)+".png");}
        if(a==620){command(c,"gamemode creative");command(c,"aetheria forest");}
        if(a==640)command(c,"effect give @s minecraft:night_vision 999 0 true");
        if(a==900){rpgCheck(com.aetheria.expansion.ForestLife.forest(c.world.getBiome(c.player.getBlockPos()).getKey().map(k->k.getValue().getPath()).orElse("")),"the tour reaches a forest ("+c.world.getBiome(c.player.getBlockPos()).getKey().map(k->k.getValue().toString()).orElse("?")+")");command(c,"tp @s ~ ~ ~ 0 5");}
        if(a==920)capture(c,"world-forest-1.png");
        if(a==930)command(c,"tp @s ~ ~ ~ 120 5");
        if(a==950)capture(c,"world-forest-2.png");
        if(a==960)command(c,"tp @s ~ ~25 ~ 200 25");
        if(a==990)capture(c,"world-forest-above.png");
        // Cada classe de tamanho numa fileira de teste limpa e plana, longe da floresta.
        if(a==1000){command(c,"tp @s 400 120 400");}
        if(a==1100){command(c,"fill 380 99 380 440 99 420 minecraft:grass_block");command(c,"fill 380 100 380 440 160 420 minecraft:air");}
        if(a==1130){String[] s={"bush","small","medium","great","giant"};for(int i=0;i<s.length;i++)command(c,"execute positioned "+(384+i*12)+" 100 400 run aetheria tree "+s[i]);}
        if(a==1160){command(c,"tp @s 410 112 372 0 12");}
        if(a==1200)capture(c,"world-tree-sizes.png");
        if(a==1210){int chests=0;for(int x=430;x<=434;x++)for(int z=398;z<=404;z++)for(int y=99;y<=103;y++)if(c.world.getBlockState(new net.minecraft.util.math.BlockPos(x,y,z)).isOf(net.minecraft.block.Blocks.CHEST))chests++;rpgCheck(chests==1,"the giant hides one chest in its hollow ("+chests+")");command(c,"tp @s 432 101 392 0 10");}
        if(a==1240)capture(c,"world-giant-hollow.png");
        if(a==1250){command(c,"aetheria forest");}
        if(a==1400){command(c,"gamemode survival");command(c,"effect give @s minecraft:resistance 999 4 true");command(c,"execute positioned ^ ^ ^3 run aetheria traveler hermit");command(c,"execute positioned ^2 ^ ^4 run aetheria traveler herbalist");}
        if(a==1430){var t=c.world.getEntitiesByClass(com.aetheria.entity.TravelerEntity.class,c.player.getBoundingBox().expand(8),e->e.kindId().equals("hermit")).stream().findFirst().orElse(null);rpgCheck(t!=null,"a hermit lives in the woods");if(t!=null){c.player.lookAt(net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES,t.getEyePos());c.interactionManager.interactEntity(c.player,t,net.minecraft.util.Hand.MAIN_HAND);}}
        if(a==1480){var screen=c.currentScreen instanceof com.aetheria.client.DialogueScreen d?d:null;rpgCheck(screen!=null,"the hermit talks");capture(c,"world-hermit.png");if(screen!=null)screen.action("special");}
        if(a==1560){var screen=c.currentScreen instanceof com.aetheria.client.DialogueScreen d?d:null;rpgCheck(screen!=null&&screen.dialogue().text().length()>20,"the hermit shares a secret: "+(screen==null?"":screen.dialogue().text()));capture(c,"world-hermit-secret.png");c.setScreen(null);}
        String[] compounds={"plains_waystation","desert_sanctuary","frozen_lookout"};
        for(int i=0;i<compounds.length;i++){int base=1580+i*160,x=-600-i*80;
            if(a==base){c.setScreen(null);command(c,"gamemode spectator");command(c,"tp @s "+x+" 140 -600");}
            if(a==base+50){command(c,"fill "+(x-5)+" 99 -605 "+(x+40)+" 99 -560 minecraft:grass_block");command(c,"fill "+(x-5)+" 100 -605 "+(x+40)+" 140 -560 minecraft:air");command(c,"fill "+(x-5)+" 89 -605 "+(x+40)+" 98 -560 minecraft:dirt");}
            if(a==base+70)command(c,"place template aetheria:regional/"+compounds[i]+" "+x+" 95 -600");
            if(a==base+90)command(c,"tp @s "+(x+14)+" 118 -625 0 32");
            if(a==base+120)capture(c,"world-compound-"+compounds[i]+".png");
            if(a==base+130)command(c,"tp @s "+(x+14)+" 112 -585 180 30");
            if(a==base+155)capture(c,"world-compound-"+compounds[i]+"-back.png");}
        if(a==2070){command(c,"tp @s 0 160 0 45 20");}
        if(a==2250)capture(c,"world-relief-late-1.png");
        if(a==2260)command(c,"tp @s 0 160 0 225 20");
        if(a==2330)capture(c,"world-relief-late-2.png");
        if(a==2340){command(c,"tp @s -900 101 -600 0 15");command(c,"fill -910 99 -600 -890 99 -580 minecraft:grass_block");command(c,"fill -910 100 -600 -890 110 -580 minecraft:air");}
        if(a==2360){String[] mobs={"rune_ibex","feathered_wyrm","river_crab","walking_sapling","ember_drake","glade_pixie"};for(int i=0;i<mobs.length;i++)command(c,"summon aetheria:"+mobs[i]+" "+(-906+i*2.5)+" 100 -590");}
        if(a==2380)command(c,"damage @e[type=aetheria:rune_ibex,limit=1] 1 minecraft:generic");
        if(a==2382)capture(c,"world-creatures-hurt.png");
        if(a==2440){capture(c,"world-creatures.png");rpgCheck(c.world.getEntitiesByClass(com.aetheria.wildlife.AetherCreatureEntity.class,c.player.getBoundingBox().expand(24),e->true).size()>=5,"creatures animate with the life layer");}
        if(a==2460){Aetheria.LOGGER.info("[RpgQA] COMPLETE failed={}",lockFailed);c.scheduleStop();}
    }
    private int uiAge;
    private void uiTheme(MinecraftClient c){
        c.inGameHud.getChatHud().clear(false);
        int a=++uiAge;
        if(a==60){if(!(c.currentScreen instanceof com.aetheria.client.CharacterScreen))c.setScreen(new com.aetheria.client.CharacterScreen());}
        if(a==90)capture(c,"ui-character.png");
        if(a==100){c.setScreen(null);net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.aetheria.network.CharacterActionPayload("create","warrior","human"));}
        if(a==140){c.setScreen(null);command(c,"gamemode creative");command(c,"time set noon");command(c,"gamerule sendCommandFeedback false");}
        if(a==160)c.setScreen(new com.aetheria.client.QuestScreen());
        if(a==190)capture(c,"ui-quests.png");
        if(a==200)c.setScreen(new com.aetheria.client.ClassTreeScreen());
        if(a==230)capture(c,"ui-talents.png");
        if(a==240)c.setScreen(new com.aetheria.client.StatsScreen());
        if(a==270)capture(c,"ui-stats.png");
        if(a==280)c.setScreen(new com.aetheria.client.BestiaryScreen());
        if(a==310)capture(c,"ui-bestiary.png");
        if(a==320){c.setScreen(null);command(c,"summon minecraft:villager ^ ^ ^3 {NoAI:1b,VillagerData:{profession:\"minecraft:librarian\",level:2}}");}
        if(a==345){var v=c.world.getEntitiesByClass(net.minecraft.entity.passive.VillagerEntity.class,c.player.getBoundingBox().expand(8),e->true).stream().findFirst().orElse(null);if(v!=null){c.player.lookAt(net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES,v.getEyePos());c.interactionManager.interactEntity(c.player,v,net.minecraft.util.Hand.MAIN_HAND);}}
        if(a==420)capture(c,"ui-dialogue.png");
        if(a==430){c.setScreen(null);capture(c,"ui-hud.png");}
        if(a==435)c.setScreen(new com.aetheria.client.HudSettingsScreen());
        if(a==445){capture(c,"ui-hud-settings.png");c.setScreen(null);}
        if(a==455){Aetheria.LOGGER.info("[RpgQA] COMPLETE failed={}",lockFailed);c.scheduleStop();}
    }
    private int endAge,endLanded=-1;
    private void endFinal(MinecraftClient c){
        c.inGameHud.getChatHud().clear(false);
        if(c.currentScreen instanceof net.minecraft.client.gui.screen.GameMenuScreen||c.currentScreen instanceof com.aetheria.client.CharacterScreen)c.setScreen(null);
        if(tick==20)net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.aetheria.network.CharacterActionPayload("create","warrior","human"));
        if(tick==40){c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);command(c,"gamemode creative");command(c,"gamerule sendCommandFeedback false");command(c,"execute in minecraft:the_end run tp @s 0.5 75 44 180 -12");}
        if(tick<120)return;
        int a=++endAge;
        var boss=c.world.getEntitiesByClass(RealmBossEntity.class,c.player.getBoundingBox().expand(160),b->b.finalBoss()).stream().findFirst().orElse(null);
        if(a==1)rpgCheck(c.world.getRegistryKey()==net.minecraft.world.World.END,"player is in the End");
        // O final: o Santuário do Fim se constrói sozinho, um pilar sobe do centro, Herobrine aparece no topo.
        // O observador fica no caminho processional, olhando para o sul através do santuário até o portão.
        if(a==60){command(c,"tp @s 9.5 ~ 4 24 -8");command(c,"kill @e[type=minecraft:ender_dragon]");}
        if(a>60&&a<endLanded2&&boss==null){
            int displays=c.world.getEntitiesByClass(net.minecraft.entity.decoration.DisplayEntity.BlockDisplayEntity.class,c.player.getBoundingBox().expand(64),d->true).size();
            if(displays>100&&endRiseAt<0){endRiseAt=a;Aetheria.LOGGER.info("[RpgQA] pillar displays={} at a={}",displays,a);}
            if(a==150){command(c,"tp @s 9.5 ~ 4 24 -8");}
            if(a==190)capture(c,"end-sanctuary-building.png");
            if(endRiseAt>0&&a==endRiseAt+5)capture(c,"end-sanctuary.png");
            if(endRiseAt>0&&a==endRiseAt+70)capture(c,"end-pillar-rising-1.png");
            if(endRiseAt>0&&a==endRiseAt+140)capture(c,"end-pillar-rising-2.png");
            if(a==700)rpgCheck(false,"the pillar rose and Herobrine appeared within 700 ticks");
        }
        if(boss!=null&&endTop<0){endTop=a;rpgCheck(endRiseAt>0,"a pillar of "+(endRiseAt>0?"block displays":"nothing")+" rose before him");
            rpgCheck(boss.attack()==10&&boss.pillarEntrance()&&boss.getY()>c.player.getY()+10,"Herobrine comes down from the sky above the risen pillar ("+(int)boss.getY()+" vs player "+(int)c.player.getY()+")");endTopY=boss.getY();}
        if(endTop>0){
            int e=a-endTop;
            if(e==10)rpgCheck(BossMusic.playing(),"the entrance theme is playing");
            if(e==60)capture(c,"end-herobrine-descending.png");
            if(e==252)capture(c,"end-herobrine-summit-landing.png");
            if(e==300&&boss!=null)rpgCheck(boss.attack()==10&&Math.abs(boss.getY()-(endTopY-RealmBossEntity.PERCH_DROP))<.3,"he stands on the summit of the pillar ("+String.format("%.2f",boss.getY())+" vs summit "+String.format("%.2f",endTopY-RealmBossEntity.PERCH_DROP)+")");
            if(e==400)capture(c,"end-herobrine-revelation.png");
            if(e==535)capture(c,"end-herobrine-crouch.png");
            if(e==578){capture(c,"end-herobrine-leap.png");if(boss!=null)rpgCheck(boss.attack()==10&&boss.getY()<endTopY-RealmBossEntity.PERCH_DROP+6,"he leaps from the summit down into the sanctuary ("+(int)boss.getY()+")");}
        }
        if(boss!=null&&endLanded<0&&endTop>0&&boss.attack()!=10){endLanded=a;endLanded2=a;capture(c,"end-landing.png");}
        if(endLanded>0&&a==endLanded+100){rpgCheck(boss!=null&&Math.abs(boss.getY()-c.player.getY())<16,"he lands in the sanctuary ("+(boss==null?"none":(int)boss.getY())+")");command(c,"gamemode survival");command(c,"effect give @s minecraft:resistance 120 4 true");command(c,"effect give @s minecraft:regeneration 120 4 true");}
        if(endLanded>0&&a==endLanded+200){rpgCheck(boss!=null&&boss.isAlive()&&boss.attack()!=10&&BossMusic.playing(),"the final fight begins");capture(c,"end-fight.png");}
        // O ciclo aéreo: vê ele subir, conjurar do ar, descer de volta e provocar, uma captura de cada.
        if(endLanded>0&&a>=endLanded&&a<endKill&&boss!=null&&boss.isAlive()){
            c.player.lookAt(net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES,boss.getEyePos());
            // Os padrões no chão são lidos de cima: terceira pessoa, olhando para o piso marcado enquanto são avisados.
            if(a>endLanded+100&&(a-endLanded)%2000==0){command(c,"effect give @s minecraft:resistance 120 4 true");command(c,"effect give @s minecraft:regeneration 120 4 true");}
            int atk=boss.attack();boolean floor=atk==1||atk==3||atk==5||atk==7||atk==8;
            c.options.setPerspective(floor?net.minecraft.client.option.Perspective.THIRD_PERSON_BACK:net.minecraft.client.option.Perspective.FIRST_PERSON);
            if(floor)c.player.setPitch(58);
            if(floor&&boss.animationSeconds(0)*20>=com.aetheria.util.FinalEncounterRules.warning(boss.phase())-6&&boss.animationSeconds(0)*20<com.aetheria.util.FinalEncounterRules.warning(boss.phase())-3)endShot(c,"end-floor-warn-"+atk+".png");
            if(floor&&boss.animationSeconds(0)*20>=com.aetheria.util.FinalEncounterRules.warning(boss.phase())+1&&boss.animationSeconds(0)*20<com.aetheria.util.FinalEncounterRules.warning(boss.phase())+4)endShot(c,"end-floor-hit-"+atk+".png");
            int f=boss.flight();float ft=boss.flightTicks(0);
            if(f!=endFlight){Aetheria.LOGGER.info("[RpgQA] flight {} -> {} at a={} y={} hp={}",endFlight,f,a,(int)boss.getY(),boss.getHealth());endFlight=f;}
            if(f==RealmBossEntity.LANDING&&ft>=24)endShot(c,"end-landing-behold.png");
            if(f==RealmBossEntity.RISE&&ft>=4&&ft<6)endShot(c,"end-rise-crouch.png");
            if(f==RealmBossEntity.RISE&&ft>=12)endShot(c,"end-rise-launch.png");
            if(f==RealmBossEntity.AIR&&boss.attack()==0&&ft>=20)endShot(c,"end-air.png");
            if(f==RealmBossEntity.AIR&&boss.attack()!=0&&boss.animationSeconds(0)*20>=com.aetheria.util.FinalEncounterRules.warning(1)-2)endShot(c,"end-air-cast-"+boss.attack()+".png");
            if(f==RealmBossEntity.FALL&&ft>=35)endShot(c,"end-fall.png");
            float cast=boss.animationSeconds(0)*20,warn=com.aetheria.util.FinalEncounterRules.warning(boss.phase());
            if(boss.attack()==2&&cast>=warn+2&&cast<warn+8)endShot(c,"end-laser-fire.png");
            if(boss.attack()==4&&cast>=warn+16)endShot(c,"end-seekers.png");
            if(boss.attack()==3&&cast>=warn+3&&cast<warn+8)endShot(c,"end-wave.png");
            if(f==RealmBossEntity.GROUND&&boss.taunt()!=0&&boss.tauntTicks(0)>=22)endShot(c,"end-taunt-"+boss.taunt()+".png");
            // Pressiona ele no chão em rajadas: três golpes rápidos devem provocar um contra-ataque avisado (combo ou onda).
            if(a>endLanded+220&&f==RealmBossEntity.GROUND&&boss.attack()==0&&a%8==0&&(a/200)%2==0)command(c,"damage @e[type=aetheria:herobrine,limit=1] 3 minecraft:player_attack by @s");
            if(f==RealmBossEntity.GROUND&&(boss.attack()==5||boss.attack()==3)&&boss.animationSeconds(0)*20>=com.aetheria.util.FinalEncounterRules.warning(boss.phase())-3)endShot(c,"end-ground-counter-"+boss.attack()+".png");
            if(endShots.contains("end-fall.png")&&endShots.stream().anyMatch(n->n.startsWith("end-ground-counter-"))&&endShots.stream().filter(n->n.startsWith("end-floor-hit-")).count()>=3&&endShots.contains("end-air.png")&&endShots.contains("end-rise-launch.png"))endKill=Math.min(endKill,a+60);
            if(a==endKill-1)rpgCheck(endShots.contains("end-air.png")&&endShots.contains("end-fall.png"),"he rises, casts from the air and sinks back down ("+endShots+")");
        }
        if(a==endKill-1)rpgCheck(endShots.stream().anyMatch(n->n.startsWith("end-ground-counter-")),"pressed on the ground, he counters ("+endShots+")");
        if(a==endKill){c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);command(c,"gamemode creative");command(c,"kill @e[type=aetheria:herobrine]");}
        // A lâmina dele cai, e o seu Passo das Sombras leva o portador para a frente.
        if(a==endKill+30)rpgCheck(!c.world.getEntitiesByClass(net.minecraft.entity.ItemEntity.class,c.player.getBoundingBox().expand(64),e->e.getStack().isOf(com.aetheria.expansion.RealmBosses.UNWRITTEN_BLADE)).isEmpty(),"Herobrine drops the Blade of the Unwritten End");
        if(a==endKill+32){command(c,"clear @s");command(c,"give @s aetheria:unwritten_blade");command(c,"gamemode survival");}
        if(a==endKill+40){c.player.getInventory().selectedSlot=0;c.player.lookAt(net.minecraft.command.argument.EntityAnchorArgumentType.EntityAnchor.EYES,new Vec3d(.5,c.player.getEyeY(),24));bladeFrom=c.player.getPos();c.interactionManager.interactItem(c.player,net.minecraft.util.Hand.MAIN_HAND);}
        if(a==endKill+50){double moved=c.player.getPos().distanceTo(bladeFrom);rpgCheck(c.player.getMainHandStack().isOf(com.aetheria.expansion.RealmBosses.UNWRITTEN_BLADE)&&moved>3,"the blade's Shadow Step moves the bearer ("+String.format("%.1f",moved)+" blocks)");capture(c,"end-blade-step.png");}
        if(a==endKill+80){capture(c,"end-epilogue.png");Aetheria.LOGGER.info("[RpgQA] COMPLETE failed={}",lockFailed);c.scheduleStop();}
    }
    private Vec3d bladeFrom=Vec3d.ZERO;
    private int endFlight=-1,endKill=5200,endRiseAt=-1,endTop=-1,endLanded2=Integer.MAX_VALUE;private double endTopY;private final java.util.Set<String> endShots=new java.util.LinkedHashSet<>();
    private void endShot(MinecraftClient c,String name){if(endShots.add(name))capture(c,name);}
    private int rpgAge;private float rpgBase;
    private void rpgCheck(boolean ok,String what){if(ok)Aetheria.LOGGER.info("[RpgQA] PASS {}",what);else{Aetheria.LOGGER.error("[RpgQA] FAIL {}",what);lockFailed=true;}}
    private <T extends net.minecraft.entity.Entity> T rpgNearest(MinecraftClient c,Class<T> type){return c.world.getEntitiesByClass(type,c.player.getBoundingBox().expand(16),e->true).stream().min(java.util.Comparator.comparingDouble(e->e.squaredDistanceTo(c.player))).orElse(null);}
    private void rpg(MinecraftClient c){
        c.inGameHud.getChatHud().clear(false);
        if(c.currentScreen instanceof net.minecraft.client.gui.screen.GameMenuScreen||c.currentScreen instanceof com.aetheria.client.CharacterScreen)c.setScreen(null);
        if(tick==20)net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.aetheria.network.CharacterActionPayload("create","warrior","human"));
        if(tick==40){c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);command(c,"gamemode creative");command(c,"time set noon");command(c,"gamerule doDaylightCycle false");command(c,"gamerule doMobSpawning false");command(c,"gamerule sendCommandFeedback false");command(c,"tp @s 0.5 -60 0.5 0 5");}
        if(tick<80)return;
        int a=++rpgAge;var screen=c.currentScreen instanceof com.aetheria.client.DialogueScreen d?d:null;
        if(a==1){String[][] row={{"plains","farmer"},{"desert","librarian"},{"snow","cleric"},{"taiga","armorer"},{"swamp","butcher"},{"jungle","fletcher"},{"savanna","cartographer"}};
            for(int i=0;i<row.length;i++)command(c,"summon minecraft:villager "+(i*1.6-4.3)+" -60 5.5 {NoAI:1b,Silent:1b,Rotation:[180f,0f],VillagerData:{type:\"minecraft:"+row[i][0]+"\",profession:\"minecraft:"+row[i][1]+"\",level:2}}");}
        if(a==50)capture(c,"rpg-villagers.png");
        if(a==55){command(c,"kill @e[type=minecraft:villager]");String[] kinds={"bard","knight","scholar","ranger","pilgrim","peddler"};for(int i=0;i<kinds.length;i++)command(c,"execute positioned "+(i*1.6-3.5)+" -60 5.5 rotated 180 0 run aetheria traveler "+kinds[i]);}
        if(a==100){rpgCheck(c.world.getEntitiesByClass(com.aetheria.entity.TravelerEntity.class,c.player.getBoundingBox().expand(16),e->true).size()==6,"six traveler kinds spawned");capture(c,"rpg-travelers.png");}
        if(a==105){command(c,"kill @e[type=aetheria:traveler]");command(c,"summon minecraft:villager 0.5 -60 3 {NoAI:1b,Rotation:[180f,0f],VillagerData:{type:\"minecraft:plains\",profession:\"minecraft:farmer\",level:2}}");}
        if(a==125){var v=rpgNearest(c,net.minecraft.entity.passive.VillagerEntity.class);if(v!=null)c.interactionManager.interactEntity(c.player,v,net.minecraft.util.Hand.MAIN_HAND);}
        if(a==185){rpgCheck(screen!=null&&!screen.dialogue().choices().isEmpty(),"right click on a villager opens a conversation with answers "+(screen==null?"":screen.dialogue().choices()));capture(c,"rpg-dialogue-villager.png");if(screen!=null)screen.action("errand");}
        if(a==240){rpgCheck(screen!=null&&screen.dialogue().tags().stream().anyMatch(t->t.startsWith("quest_start")||t.startsWith("quest_brief")||t.equals("root")),"errand page answers");capture(c,"rpg-dialogue-errand.png");if(screen!=null)screen.action("accept");}
        if(a==290){rpgCheck(ClientQuests.get().active().stream().anyMatch(q->q.startsWith("err_")),"accepting started a village errand "+ClientQuests.get().active());capture(c,"rpg-dialogue-accepted.png");c.setScreen(null);}
        if(a==300)c.options.sneakKey.setPressed(true);
        if(a==306){var v=rpgNearest(c,net.minecraft.entity.passive.VillagerEntity.class);if(v!=null)c.interactionManager.interactEntity(c.player,v,net.minecraft.util.Hand.MAIN_HAND);}
        if(a==330){c.options.sneakKey.setPressed(false);rpgCheck(c.currentScreen instanceof net.minecraft.client.gui.screen.ingame.MerchantScreen,"sneak + right click goes straight to trading");capture(c,"rpg-trade.png");c.setScreen(null);}
        if(a==340){command(c,"kill @e[type=minecraft:villager]");command(c,"execute positioned 0.5 -60 3 rotated 180 0 run aetheria traveler bard");}
        if(a==360){var t=rpgNearest(c,com.aetheria.entity.TravelerEntity.class);if(t!=null)c.interactionManager.interactEntity(c.player,t,net.minecraft.util.Hand.MAIN_HAND);}
        if(a==420){rpgCheck(screen!=null&&screen.getTitle().getString().length()>1,"a traveler talks");capture(c,"rpg-dialogue-traveler.png");c.setScreen(null);}
        if(a==425){command(c,"kill @e[type=aetheria:traveler]");command(c,"execute positioned 0.5 -60 3 rotated 180 0 run aetheria npc spawn iara");}
        if(a==445){var n=rpgNearest(c,com.aetheria.entity.StoryNpcEntity.class);if(n!=null)c.interactionManager.interactEntity(c.player,n,net.minecraft.util.Hand.MAIN_HAND);}
        if(a==505){rpgCheck(screen!=null&&screen.dialogue().choices().contains("dialogue.aetheria.story.who"),"Iara offers topics");capture(c,"rpg-dialogue-iara.png");if(screen!=null)screen.action("about");}
        if(a==545){capture(c,"rpg-dialogue-iara-about.png");c.setScreen(null);command(c,"gamemode survival");command(c,"item replace entity @s hotbar.0 with aetheria:semente_de_vida 4");c.player.getInventory().selectedSlot=0;rpgBase=c.player.getMaxHealth();}
        if(a>=560&&a<=575&&a%5==0)c.interactionManager.interactItem(c.player,net.minecraft.util.Hand.MAIN_HAND);
        if(a==600){rpgCheck(Math.abs(c.player.getMaxHealth()-rpgBase-2)<.01,"four Seeds of Life grant one more heart (max health "+rpgBase+" -> "+c.player.getMaxHealth()+")");capture(c,"rpg-heart.png");}
        if(a==620){Aetheria.LOGGER.info("[RpgQA] COMPLETE failed={}",lockFailed);c.scheduleStop();}
    }
    private void sealGuardians(MinecraftClient c){
        if(c.player==null||c.world==null)return;
        c.inGameHud.getChatHud().clear(false);if(c.currentScreen!=null&&!(c.currentScreen instanceof net.minecraft.client.gui.screen.ChatScreen))c.setScreen(null);
        if(tick==20)net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.aetheria.network.CharacterActionPayload("create","warrior","human"));
        if(tick==40){command(c,"gamemode creative");command(c,"time set day");command(c,"gamerule doDaylightCycle false");command(c,"gamerule sendCommandFeedback false");}
        if(tick<80)return;
        String[] chapters={"hist_05_selo_mare","hist_06_selo_raiz","hist_07_selo_vazio"},types={"tide_warden","root_herald","void_echo"};
        if(sealIndex>=3){if(sealAge++==0){try{java.nio.file.Files.writeString(c.runDirectory.toPath().resolve("seal-guardians-pass.txt"),"Guardians of seals 3-5 woke at their sanctuaries.\n");}catch(java.io.IOException e){throw new IllegalStateException(e);}Aetheria.LOGGER.info("[SealGuardianQA] COMPLETE");}if(sealAge==40)c.scheduleStop();return;}
        int n=sealIndex+3;sealAge++;
        if(sealAge==1){for(int i=1;i<sealIndex+5;i++)command(c,"aetheria quest complete "+List.of("hist_01_despertar","hist_02_mapa_partido","hist_03_selo_memoria","hist_04_selo_cinza","hist_05_selo_mare","hist_06_selo_raiz").get(i-1));}
        if(sealAge==10){command(c,"aetheria quest activate "+chapters[sealIndex]);}
        if(sealAge==20)command(c,"aetheria quest debug "+chapters[sealIndex]+" 0 1");
        if(sealAge>=30&&sealAge%40==30&&sealSeen==0)command(c,"aetheria seal tp "+n);
        var guardian=c.world.getEntitiesByClass(RealmBossEntity.class,c.player.getBoundingBox().expand(48),e->e.isAlive()&&net.minecraft.registry.Registries.ENTITY_TYPE.getId(e.getType()).getPath().equals(types[sealIndex])).stream().findFirst().orElse(null);
        if(guardian!=null&&sealSeen==0){sealSeen=sealAge;Aetheria.LOGGER.info("[SealGuardianQA] PASS seal={} chapter={} guardian={} hp={} dimension={} pos={}",n,chapters[sealIndex],types[sealIndex],guardian.getHealth(),c.world.getRegistryKey().getValue(),guardian.getBlockPos());command(c,"tp @s "+guardian.getX()+" "+(guardian.getY()+1)+" "+(guardian.getZ()+9)+" 180 10");}
        if(sealSeen>0&&sealAge==sealSeen+60)capture(c,"seal-guardian-"+n+"-"+types[sealIndex]+".png");
        if(sealSeen>0&&sealAge==sealSeen+80){command(c,"kill @e[type=aetheria:"+types[sealIndex]+"]");command(c,"aetheria quest complete "+chapters[sealIndex]);sealIndex++;sealAge=0;sealSeen=0;}
        if(sealSeen==0&&sealAge>6000){Aetheria.LOGGER.error("[SealGuardianQA] FAIL seal={} no guardian after 300 s",n);capture(c,"seal-guardian-"+n+"-FAIL.png");sealIndex++;sealAge=0;}
    }
    private static String guardianQa(MinecraftClient c){for(String id:List.of("tide_warden","root_herald","void_echo"))if(c.runDirectory.getName().contains("guardian-"+id))return id;return null;}
    private void start(MinecraftClient c){boss=null;fightTick=0;damage=0;eating=false;eatRecovery=0;stalled=0;lastBossHp=-1;minimumHp=c.player.getHealth();fightStart=System.nanoTime();lastHealth=c.player.getHealth()+c.player.getAbsorptionAmount();phases.clear();attacks.clear();pictures.clear();lastAttack=0;Aetheria.LOGGER.info("[BossLoop] loadout round={} stage={} apples={} armor={} main={} offhand={} maxHp={}",round,stage,(hasApple(c.player.getInventory().getStack(1))?c.player.getInventory().getStack(1).getCount():0),c.player.getArmor(),c.player.getMainHandStack(),c.player.getOffHandStack(),c.player.getMaxHealth());musicStart=BossMusic.starts()-(BossMusic.playing()?1:0);}
    private void fight(MinecraftClient c){
        fightTick++;
        if(boss==null){boss=c.world.getEntitiesByClass(RealmBossEntity.class,c.player.getBoundingBox().expand(50),e->e.isAlive()&&(finalStory?e.finalBoss():!e.finalBoss()&&(stage==1?!e.fire():e.fire()))).stream().findFirst().orElse(null);if(boss==null){if(fightTick>100)finish(c,"NO_BOSS");return;}}
        minimumHp=Math.min(minimumHp,c.player.getHealth());
        float hp=c.player.getHealth()+c.player.getAbsorptionAmount();if(hp<lastHealth)damage+=lastHealth-hp;lastHealth=hp;
        if(!c.player.isAlive()){lostWait=0;finish(c,"PLAYER_DIED");c.player.requestRespawn();return;}
        // Only a boss that died is a victory; one that left sight with life left (a portal, a lost chunk) is not.
        // The server sends a boss home the moment its player dies, so the client may see the boss leave a tick before
        // its own death: a boss gone with life left waits a second for that death before it counts as lost from sight.
        if(!boss.isAlive()||boss.isRemoved()){if(boss.getHealth()>0&&lostWait++<20)return;lostWait=0;finish(c,boss.getHealth()>0?"LOST_SIGHT":"VICTORY");return;}
        if(fightTick>(finalStory?9000:7200)){finish(c,"TIMEOUT");if(!storyMode){command(c,"gamemode creative");command(c,"kill @e[type=aetheria:"+(stage==2?"astral_sentinel":"cinder_archon")+"]");}return;}
        if(boss.getHealth()==lastBossHp)stalled++;else stalled=0;lastBossHp=boss.getHealth();
        if(stalled>1200&&!BossMusic.playing()){finish(c,"STALLED");return;}
        phases.add(observedPhase());
        if(finalStory){if(capturedPhase!=observedPhase()){capturedPhase=observedPhase();phaseCaptureDelay=20;}if(phaseCaptureDelay>0&&--phaseCaptureDelay==0)capture(c,"herobrine-phase-"+capturedPhase+"-speech.png");}
        int attack=boss.attack();if(attack!=0&&attack!=9){attacks.add(attack);if(lastAttack!=attack)Aetheria.LOGGER.info("[BossQA] observed stage={} attack={} hp={} phase={} fightTick={}",stage,attack,boss.getHealth(),observedPhase(),fightTick);}
        lastAttack=attack;
        // Revisão do guardião do selo: um frame de preparação por padrão e um frame a cada 15 s para pegar a mecânica da arena.
        if(guardianQa(c)!=null){int ph=Math.min(3,observedPhase()),w=com.aetheria.util.BossEncounterRules.windup(Math.max(1,Math.min(6,attack)),ph),at=(int)(boss.animationSeconds(0)*20);if(attack>0&&at>=w-3&&at<w&&pictures.add(500+attack))capture(c,"guardian-"+guardianQa(c)+"-pose-"+attack+".png");if(fightTick%300==150&&pictures.add(600+fightTick/300))capture(c,"guardian-"+guardianQa(c)+"-"+(fightTick/300)+".png");}
        int age=(int)(boss.animationSeconds(0)*20);
        if(finalStory&&observedPhase()==4&&attack==8)for(int i=0;i<3;i++)if(age>=com.aetheria.util.FinalEncounterRules.warning(4)+com.aetheria.util.FinalEncounterRules.silenceGap(4)*i+3&&pictures.add(370+i))capture(c,"herobrine-phase-4-silence-impact-"+(i+1)+".png");
        // Um frame de preparação e um de golpe por padrão final, mais a transição de fase, para revisar a coreografia.
        if(finalStory&&attack>0&&attack<9){int w=com.aetheria.util.FinalEncounterRules.warning(observedPhase());if(age>=w-3&&age<w&&pictures.add(400+attack))capture(c,"herobrine-pose-"+attack+"-windup.png");if(age>=w+2&&age<w+5&&pictures.add(420+attack))capture(c,"herobrine-pose-"+attack+"-strike.png");}
        if(finalStory&&attack==9&&age>=16&&pictures.add(409))capture(c,"herobrine-pose-9-transition.png");
        if(attack!=0&&age>=7&&pictures.add(attack)){capture(c,"boss-"+stage+"-attack-"+attack+"-warning.png");}
        // F5: the frame the blow lands on (the release at the end of the warning), to check the pose is the strike.
        if(!finalStory&&attack>0&&attack<=6){int w=com.aetheria.util.BossEncounterRules.windup(attack,Math.min(3,observedPhase()));if(age>=w&&age<=w+1&&pictures.add(700+stage*10+attack))capture(c,"boss-"+stage+"-attack-"+attack+"-contact.png");}
        // F5: the later blows of the beam (two more pulses) and of the combo (arcs 2-4) each burst the body: one frame two
        // ticks before each (the last burst spent) and one just after (the new one at its height).
        if(!finalStory&&(attack==BossEncounterRules.BEAM||attack==BossEncounterRules.COMBO)){int p=Math.min(3,observedPhase()),w=BossEncounterRules.windup(attack,p),gap=attack==BossEncounterRules.BEAM?14:BossEncounterRules.comboGap(p),n=attack==BossEncounterRules.BEAM?2:p;
            for(int k=1;k<=n;k++){int b=w+gap*k;if(age>=b-2&&age<b&&pictures.add(800+stage*40+attack*5+k))capture(c,"boss-"+stage+"-attack-"+attack+"-blow-"+(k+1)+"-before.png");if(age>=b+1&&age<=b+2&&pictures.add(820+stage*40+attack*5+k))capture(c,"boss-"+stage+"-attack-"+attack+"-blow-"+(k+1)+".png");}}
        if(attack!=0&&age>=(finalStory?com.aetheria.util.FinalEncounterRules.warning(observedPhase()):BossEncounterRules.windup(attack,observedPhase()))+2&&pictures.add(attack+20))capture(c,"boss-"+stage+"-attack-"+attack+"-impact.png");
        var orb=c.world.getEntitiesByClass(com.aetheria.entity.EchoBoltEntity.class,c.player.getBoundingBox().expand(40),e->e.isAlive()&&e.getOwner()==boss&&e.age>=9).stream().findFirst().orElse(null);
        if(orb!=null&&pictures.add(54))capture(c,"boss-"+stage+"-attack-4-orbs.png");
        if(attack!=0&&age>=(finalStory?com.aetheria.util.FinalEncounterRules.warning(observedPhase()):BossEncounterRules.windup(attack,observedPhase()))+26&&pictures.add(attack+60))capture(c,"boss-"+stage+"-attack-"+attack+"-followup.png");
        if(fightTick%100==0)Aetheria.LOGGER.info("[BossQA] status stage={} tick={} playerHp={} bossHp={} displays={} musicPlaying={} gain={} fps={} apples={}",stage,fightTick,c.player.getHealth(),boss.getHealth(),CombatEffects.activeDisplays(),BossMusic.playing(),BossMusic.gain(),c.getCurrentFps(),hasApple(c.player.getInventory().getStack(1))?c.player.getInventory().getStack(1).getCount():0);
        releaseKeys(c);
        // Come uma maçã dourada de verdade quando ferido, usando interação e inventário normais.
        if(eatRecovery>0)eatRecovery--;
        int count=c.player.getInventory().getStack(1).getCount();
        if(eating&&(count<appleCount||!hasApple(c.player.getInventory().getStack(1)))){eating=false;eatRecovery=8;if(c.player.isUsingItem())c.interactionManager.stopUsingItem(c.player);}
        if((!controls||finalStory)&&!eating&&eatRecovery==0&&c.player.getHealth()<11&&hasApple(c.player.getInventory().getStack(1))){eating=true;appleCount=count;}
        boolean eat=eating;
        c.player.getInventory().selectedSlot=eat?1:0;
        // A tecla de usar nunca é solta entre dois ticks deste bot: um escudo erguido para o combo ficava erguido para sempre
        // quando a vida caía abaixo da marca de comer no mesmo instante, a maçã nunca era mordida e o bot ficava
        // ali até morrer com maçãs no bolso (três das doze lutas das regressões de 10/11 e 26/11).
        if(eat&&c.player.isUsingItem()&&!hasApple(c.player.getActiveItem()))c.interactionManager.stopUsingItem(c.player);
        Vec3d look=boss.getBoundingBox().getCenter().subtract(c.player.getEyePos());
        c.player.setYaw((float)(Math.atan2(look.z,look.x)*180/Math.PI)-90);c.player.setPitch((float)(-Math.atan2(look.y,Math.sqrt(look.x*look.x+look.z*look.z))*180/Math.PI));
        double distance=c.player.distanceTo(boss);
        c.options.forwardKey.setPressed(distance>2.9&&!eat);c.options.backKey.setPressed(eat&&(finalStory?c.player.distanceTo(boss)<12:Math.abs(c.player.getX())<17&&Math.abs(c.player.getZ())<17));c.options.rightKey.setPressed(attack!=0||eat);c.options.sprintKey.setPressed(true);
        c.options.jumpKey.setPressed(attack==3&&age>=12&&age<=30);
        // Around the risen pillar and the columns: walking at him and not moving for a second, it steps aside and hops.
        if(finalStory){if(fightTick%20==0){if(stuckAt!=null&&c.options.forwardKey.isPressed()&&distance>3.5&&c.player.getPos().subtract(stuckAt).horizontalLength()<.6)sidestep=24;stuckAt=c.player.getPos();}
            if(sidestep>0){sidestep--;c.options.rightKey.setPressed(true);c.options.leftKey.setPressed(false);c.options.jumpKey.setPressed(true);}}
        // In the End it keeps off the exit portal as a player would: inside 8 blocks it turns away and walks out.
        if(finalStory&&c.world.getRegistryKey()==net.minecraft.world.World.END){double px=c.player.getX()-.5,pz=c.player.getZ()-.5;
            if(px*px+pz*pz<8*8){c.player.setYaw((float)(Math.atan2(pz,px)*180/Math.PI)-90);c.options.forwardKey.setPressed(true);c.options.backKey.setPressed(false);c.options.rightKey.setPressed(false);}}
        c.options.useKey.setPressed(eat||(!controls||finalStory)&&attack==5&&age>=15&&age<60);
        if(!eat&&!c.player.isUsingItem()&&distance<=3.2&&fightTick%25==0&&c.player.canSee(boss)){c.interactionManager.attackEntity(c.player,boss);c.player.swingHand(Hand.MAIN_HAND);}
    }
    private void finish(MinecraftClient c,String result){releaseKeys(c);if(storyMode)storyResult=result;if(!storyMode&&!result.equals("VICTORY")&&boss!=null)command(c,"kill "+boss.getUuid());Aetheria.LOGGER.info("[BossQA] result stage={} result={} clientTicks={} seconds={} healthLossPlusAbsorption={} phases={} attacks={} musicStarted={} remainingHp={}",stage,result,fightTick,fightTick/20.0,damage,phases,attacks,BossMusic.starts()>musicStart,c.player.getHealth());Aetheria.LOGGER.info("[BossLoop] result round={} boss={} controls={} result={} wallSeconds={} nominalSeconds={} minimumHp={} maxHp={} phases={} attacks={}",round,finalStory?"herobrine":stage==1?"astral_sentinel":"cinder_archon",controls,result,(System.nanoTime()-fightStart)/1e9,fightTick/20.0,minimumHp,c.player.getMaxHealth(),phases,attacks);capture(c,"boss-"+stage+"-result-"+result+".png");stage++;wait=0;}
}

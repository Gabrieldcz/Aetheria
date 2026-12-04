package com.aetheria.audit;

import com.aetheria.Aetheria;
import com.aetheria.arsenal.*;
import com.aetheria.resources.*;
import com.aetheria.skills.SkillDataAttachment;
import com.google.gson.GsonBuilder;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.Blocks;
import net.minecraft.entity.*;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.passive.CowEntity;
import net.minecraft.item.*;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** QA de desenvolvimento opcional, só em mundos descartáveis. Chama os caminhos reais de uso/término/soltura de itens. */
public final class ArsenalTestCommands {
    private static UUID tester;
    private static int index,step;
    private static float beforeHealth,enemyHealth,cowHealth;
    private static double beforeMana,beforeVigor;
    private static net.minecraft.entity.mob.PathAwareEntity target;
    private static CowEntity cow;
    private static final List<Entity> entities=new ArrayList<>();
    private static final List<Map<String,Object>> results=new ArrayList<>();
    private static final Set<String> observed=new HashSet<>();
    private static final List<net.minecraft.entity.mob.PillagerEntity> chainTargets=new ArrayList<>();
    private static boolean failed;
    private static UUID enchantPlayer;
    private static int enchantIndex,enchantStep;
    private static double attributeBefore;
    private static final String[] ENCHANTMENTS={"rime_edge","venom_edge","star_sight","surefoot","divers_touch","steadfast"};
    private static final List<Map<String,Object>> enchantResults=new ArrayList<>();
    private static void check(boolean value,String message){if(!value)throw new IllegalStateException(message);}
    public static void init(){
        if(Boolean.getBoolean("aetheria.arsenalMultiplayerTest"))ArsenalMultiplayerTest.init();
        CommandRegistrationCallback.EVENT.register((d,r,e)->d.register(CommandManager.literal("arsenalqa").requires(s->s.hasPermissionLevel(4))
            .then(CommandManager.literal("start").executes(c->{
                check(Boolean.getBoolean("aetheria.isolatedQa"),"Requires isolated QA run");
                var p=c.getSource().getPlayerOrThrow();tester=p.getUuid();index=0;step=0;failed=false;results.clear();
                p.changeGameMode(GameMode.SURVIVAL);var w=p.getServerWorld();w.setTimeOfDay(18000);w.getGameRules().get(GameRules.DO_DAYLIGHT_CYCLE).set(false,p.getServer());
                w.getEntitiesByClass(net.minecraft.entity.decoration.ArmorStandEntity.class,new net.minecraft.util.math.Box(-14,100,-14,15,110,15),v->true).forEach(Entity::discard);
                w.getGameRules().get(GameRules.DO_MOB_SPAWNING).set(false,p.getServer());w.getGameRules().get(GameRules.DO_TILE_DROPS).set(false,p.getServer());
                w.getGameRules().get(GameRules.FALL_DAMAGE).set(false,p.getServer());
                for(int x=-14;x<=14;x++)for(int z=-14;z<=14;z++){w.setBlockState(new BlockPos(x,100,z),Blocks.STONE_BRICKS.getDefaultState(),3);for(int y=101;y<=106;y++)w.setBlockState(new BlockPos(x,y,z),Blocks.AIR.getDefaultState(),3);}
                Aetheria.LOGGER.info("[ArsenalQA] started {} actual item definitions",Arsenal.SPECS.size());return 1;
            }))
            .then(CommandManager.literal("enchants").executes(c->{check(Boolean.getBoolean("aetheria.isolatedQa"),"Requires isolated QA");enchantPlayer=c.getSource().getPlayerOrThrow().getUuid();enchantIndex=0;enchantStep=0;enchantResults.clear();return 1;}))
            .then(CommandManager.literal("scope").executes(c->{c.getSource().getPlayerOrThrow().setStackInHand(Hand.MAIN_HAND,new ItemStack(Arsenal.ITEMS.get("surveyor_scope")));return 1;}))
            .then(CommandManager.literal("gallery").executes(c->{gallery(c.getSource().getPlayerOrThrow());return 1;}))));
        ServerTickEvents.END_SERVER_TICK.register(server->{
            if(enchantPlayer!=null)tickEnchantments(server);
            if(tester==null)return;var p=server.getPlayerManager().getPlayer(tester);if(p==null)return;
            try {
                if(index>=Arsenal.SPECS.size()){finish(p);return;}
                var s=Arsenal.SPECS.get(index);
                if(step==0)prepare(p,s);
                if(s.action().equals("weaver"))p.fallDistance=4;
                if(s.action().equals("drink_salve")&&step==40)check(!p.isOnFire(),"Salve did not extinguish before natural fire expiry");
                observe(p);
                if(step==100){verify(p,s);index++;step=0;}else step++;
            }catch(Exception failure){failed=true;Aetheria.LOGGER.error("[ArsenalQA] FAIL index={} step={}",index,step,failure);finish(p);}
        });
    }
    private static void reset(ServerPlayerEntity p,Arsenal.Spec s){
        SkillDataAttachment.set(p,SkillDataAttachment.get(p).withCooldown(s.cooldownGroup(),0));
        for(var def:Arsenal.SPECS)p.getItemCooldownManager().remove(Arsenal.ITEMS.get(def.id()));
    }
    private static void prepare(ServerPlayerEntity p,Arsenal.Spec s){
        entities.forEach(Entity::discard);entities.clear();chainTargets.clear();observed.clear();p.clearStatusEffects();
        for(var slot:List.of(EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET))p.equipStack(slot,ItemStack.EMPTY);
        p.getInventory().clear();p.teleport(p.getServerWorld(),.5,101,.5,0,0);p.setVelocity(net.minecraft.util.math.Vec3d.ZERO);p.setHealth(p.getMaxHealth()*.5F);p.getHungerManager().setFoodLevel(12);
        ResourceService.refill(p);reset(p,s);
        var item=Arsenal.ITEMS.get(s.id());p.setStackInHand(Hand.MAIN_HAND,new ItemStack(item, s.kind().equals("consumable")?2:1));
        p.getInventory().setStack(9,new ItemStack(Items.ARROW,8));
        target=s.action().equals("bow_nature")?new net.minecraft.entity.mob.PillagerEntity(EntityType.PILLAGER,p.getServerWorld()):new ZombieEntity(EntityType.ZOMBIE,p.getServerWorld());target.refreshPositionAndAngles(.5,101,3.5,180,0);target.setAiDisabled(true);target.setPersistent();
        target.getAttributeInstance(net.minecraft.entity.attribute.EntityAttributes.GENERIC_MAX_HEALTH).setBaseValue(80);target.setHealth(80);target.getAttributeInstance(net.minecraft.entity.attribute.EntityAttributes.GENERIC_ARMOR).setBaseValue(0);
        p.getServerWorld().spawnEntity(target);entities.add(target);
        if(Set.of("sword_storm","staff_storm").contains(s.action()))for(int i=0;i<(s.kind().equals("staff")?3:2);i++){
            var extra=new net.minecraft.entity.mob.PillagerEntity(EntityType.PILLAGER,p.getServerWorld());extra.refreshPositionAndAngles(i==0?2:i==1?-1:.5,101,i==2?7:5,180,0);extra.setAiDisabled(true);p.getServerWorld().spawnEntity(extra);entities.add(extra);chainTargets.add(extra);
        }
        cow=new CowEntity(EntityType.COW,p.getServerWorld());cow.refreshPositionAndAngles(2,101,3,0,0);cow.setAiDisabled(true);p.getServerWorld().spawnEntity(cow);entities.add(cow);
        beforeHealth=p.getHealth();enemyHealth=target.getHealth();cowHealth=cow.getHealth();beforeMana=ResourcesAttachment.get(p).mana();beforeVigor=ResourcesAttachment.get(p).vigor();
        check(p.getServer().getRecipeManager().get(Arsenal.id(s.id())).isPresent(),"Recipe unavailable: "+s.id());
        if(s.kind().equals("armor")){
            for(var def:Arsenal.SPECS)if(def.kind().equals("armor")&&def.action().equals(s.action())){var armor=(ArmorItem)Arsenal.ITEMS.get(def.id());p.equipStack(armor.getSlotType(),new ItemStack(armor));}
            check(Arsenal.pieces(p,s.action())==4,"Armor set count");
            if(s.action().equals("weaver")){var r=ResourcesAttachment.get(p);ResourcesAttachment.set(p,r.withMana(0,ResourceService.maxMana(p)));double expected=ResourceService.MANA_REGEN_STILL_PER_TICK*com.aetheria.character.CharacterService.regen(p,true)+.08;ResourceService.tickPlayer(p,p.getServerWorld().getTime());check(Math.abs(ResourcesAttachment.get(p).mana()-expected)<.00001,"Actual four-piece mana regeneration");}
        } else if(s.kind().equals("consumable")) {
            if(s.action().equals("drink_antidote")){for(var effect:List.of(StatusEffects.POISON,StatusEffects.WEAKNESS,StatusEffects.NAUSEA,StatusEffects.SPEED))p.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(effect,200,0));}
            if(s.action().equals("drink_salve"))p.setOnFireFor(4);
            if(s.action().equals("drink_mana")){var r=ResourcesAttachment.get(p);ResourcesAttachment.set(p,r.withMana(0,ResourceService.maxMana(p)));}
            if(s.action().equals("drink_vigor")){var r=ResourcesAttachment.get(p);ResourcesAttachment.set(p,r.withVigor(0,ResourceService.maxVigor(p)));}
            // O cliente real envia um packet interactItem comum e segura o uso por 32 ticks.
        } else if(s.kind().equals("bow")) {
            p.setCurrentHand(Hand.MAIN_HAND);item.onStoppedUsing(p.getMainHandStack(),p.getWorld(),p,item.getMaxUseTime(p.getMainHandStack(),p)-20);p.stopUsingItem();
            check(p.getInventory().getStack(9).getCount()==7,"Bow did not consume exactly one arrow");
        } else if(s.action().equals("scope")) {
            item.use(p.getWorld(),p,Hand.MAIN_HAND);check(p.isUsingItem()&&p.isUsingSpyglass(),"Scope native zoom not active");p.stopUsingItem();
        } else if(s.action().equals("locate")) {
            // A busca é cara e este cenário de mundo plano não contém nenhuma masmorra gerada.
            // Um destino salvo e específico da dimensão exercita a leitura/navegação normal sem falsa evidência de geração.
            p.getMainHandStack().set(net.minecraft.component.DataComponentTypes.LODESTONE_TRACKER,new net.minecraft.component.type.LodestoneTrackerComponent(Optional.of(net.minecraft.util.math.GlobalPos.create(p.getWorld().getRegistryKey(),new BlockPos(120,101,80))),false));
            item.use(p.getWorld(),p,Hand.MAIN_HAND);
        } else {
            var result=item.use(p.getWorld(),p,Hand.MAIN_HAND);check(result.getResult().isAccepted(),"Power rejected: "+s.id());
            double expected=s.mana()?beforeMana-ResourcesAttachment.get(p).mana():beforeVigor-ResourcesAttachment.get(p).vigor();check(Math.abs(expected-s.cost())<.0001,"Actual cost does not match definition");
            check(!ArsenalCombat.cast(p,s,Hand.MAIN_HAND),"Immediate repeat bypassed cooldown");
        }
    }
    private static void observe(ServerPlayerEntity p){
        if(target!=null){if(target.isOnFire())observed.add("burning");if(target.getHealth()<enemyHealth)observed.add("damage");for(var e:List.of(StatusEffects.SLOWNESS,StatusEffects.POISON,StatusEffects.WEAKNESS,StatusEffects.GLOWING))if(target.hasStatusEffect(e))observed.add(e.getIdAsString());}
        if(p.getHealth()>beforeHealth)observed.add("healing");
        for(var e:List.of(StatusEffects.SPEED,StatusEffects.RESISTANCE,StatusEffects.FIRE_RESISTANCE,StatusEffects.WATER_BREATHING,StatusEffects.NIGHT_VISION,StatusEffects.INVISIBILITY,StatusEffects.REGENERATION,StatusEffects.ABSORPTION,StatusEffects.SLOW_FALLING))if(p.hasStatusEffect(e))observed.add(e.getIdAsString());
    }
    private static void verify(ServerPlayerEntity p,Arsenal.Spec s){
        boolean attacks=s.kind().equals("sword")||s.kind().equals("bow")||s.kind().equals("staff")&&!Set.of("staff_nature","staff_tide").contains(s.action());
        if(attacks)check(observed.contains("damage"),"No actual damage: "+s.id());
        if(!chainTargets.isEmpty())check(chainTargets.stream().allMatch(e->e.getHealth()<e.getMaxHealth()),"Chain failed to reach each declared target: "+s.id());
        check(cow.getHealth()==cowHealth,"Power harmed peaceful bystander");
        if(s.kind().equals("consumable")){
            check(p.getMainHandStack().isOf(Arsenal.ITEMS.get(s.id()))&&p.getMainHandStack().getCount()==1,"Real use did not consume exactly one supply");
            if(s.action().equals("eat_ration"))check(p.getHungerManager().getFoodLevel()==18,"Ration hunger gain");
            if(s.action().equals("drink_antidote"))check(!p.hasStatusEffect(StatusEffects.POISON)&&!p.hasStatusEffect(StatusEffects.WEAKNESS)&&!p.hasStatusEffect(StatusEffects.NAUSEA)&&p.hasStatusEffect(StatusEffects.SPEED),"Antidote selective cleansing");
            if(s.action().equals("drink_mana"))check(ResourcesAttachment.get(p).mana()>=Math.min(30,ResourceService.maxMana(p)),"Mana restoration through real use");
            if(s.action().equals("drink_vigor"))check(ResourcesAttachment.get(p).vigor()>=Math.min(40,ResourceService.maxVigor(p)),"Vigor restoration through real use");
        }
        String required=switch(s.action()) {
            case "sword_fire","staff_fire","bow_fire"->"burning";
            case "sword_frost","sword_nature","staff_frost","bow_frost"->"minecraft:slowness";
            case "sword_light"->"minecraft:absorption";
            case "sword_shadow","staff_shadow","staff_nature","staff_tide","relic_heal","drink_heal"->"healing";
            case "bow_nature"->"minecraft:poison";
            case "bow_light","relic_reveal"->"minecraft:glowing";
            case "bow_shadow","relic_bell"->"minecraft:weakness";
            case "relic_air","drink_water"->"minecraft:water_breathing";
            case "relic_wind"->"minecraft:slow_falling";
            case "relic_ward"->"minecraft:resistance";
            case "drink_salve"->"minecraft:regeneration";
            case "drink_fire"->"minecraft:fire_resistance";
            case "drink_night"->"minecraft:night_vision";
            case "drink_smoke"->"minecraft:invisibility";
            default->"";
        };
        if(!required.isEmpty())check(observed.contains(required),"Missing mechanical effect "+required+" for "+s.id()+": "+observed);
        if(s.kind().equals("armor")&&s.action().equals("wayfarer"))check(observed.contains("minecraft:speed"),"Wayfarer bonus missing");
        if(s.kind().equals("armor")&&s.action().equals("sentinel"))check(observed.contains("minecraft:resistance"),"Sentinel bonus missing");
        if(s.kind().equals("armor")&&s.action().equals("weaver"))check(observed.contains("minecraft:slow_falling"),"Weaver falling bonus missing");
        results.add(Map.of("id",s.id(),"status","pass","recipe_loaded",true,"observed",Set.copyOf(observed),"damage_to_fixture",enemyHealth-target.getHealth(),"peaceful_bystander_untouched",true));
        Aetheria.LOGGER.info("[ArsenalQA] PASS {}/{} {} effects={}",index+1,Arsenal.SPECS.size(),s.id(),observed);
    }
    private static void finish(ServerPlayerEntity p){
        tester=null;entities.forEach(Entity::discard);entities.clear();
        try{Path path=Path.of("../docs/runtime-audit/arsenal-game-test.json");Files.createDirectories(path.toAbsolutePath().getParent());Files.writeString(path,new GsonBuilder().setPrettyPrinting().create().toJson(Map.of("passed",results.size(),"target",Arsenal.SPECS.size(),"failed",failed,"results",results,"limits",List.of("One real dedicated-server client; not the required two-client compatibility test.","Compass saved destination tested; discovery generation separately tested in 0.9.","Armor visual review recorded separately in actual day/night model screenshots."))),StandardCharsets.UTF_8);}catch(Exception e){throw new RuntimeException(e);}
        Aetheria.LOGGER.info("[ArsenalQA] COMPLETE passed={} failed={}",results.size(),failed);gallery(p);
    }
    private static void gallery(ServerPlayerEntity p){
        p.clearStatusEffects();p.changeGameMode(GameMode.CREATIVE);p.getServerWorld().setTimeOfDay(6000);p.teleport(p.getServerWorld(),.5,101,-8,0,0);
        var w=p.getServerWorld();w.getEntitiesByClass(net.minecraft.entity.decoration.ArmorStandEntity.class,new net.minecraft.util.math.Box(-14,100,-14,15,110,15),v->true).forEach(Entity::discard);
        for(int x=-7;x<=7;x++)for(int y=101;y<=105;y++)w.setBlockState(new BlockPos(x,y,0),net.minecraft.registry.Registries.BLOCK.get(Arsenal.id("carved_limestone")).getDefaultState(),3);
        for(int y=101;y<=106;y++)for(int x:List.of(-7,7))w.setBlockState(new BlockPos(x,y,0),Blocks.STRIPPED_DARK_OAK_LOG.getDefaultState(),3);
        for(int x=-7;x<=7;x++)w.setBlockState(new BlockPos(x,106,0),Blocks.DARK_OAK_SLAB.getDefaultState(),3);
        for(int x:List.of(-5,5))w.setBlockState(new BlockPos(x,101,-3),Blocks.LANTERN.getDefaultState(),3);
        int n=0;for(String family:List.of("wayfarer","sentinel","weaver")){
            var stand=new net.minecraft.entity.decoration.ArmorStandEntity(p.getServerWorld(),(n++-1)*3+.5,101,-2);
            stand.setYaw(180);stand.setBodyYaw(180);stand.setHeadYaw(180);stand.setShowArms(true);
            for(var s:Arsenal.SPECS)if(s.kind().equals("armor")&&s.action().equals(family)){var item=(ArmorItem)Arsenal.ITEMS.get(s.id());stand.equipStack(item.getSlotType(),new ItemStack(item));}
            p.getServerWorld().spawnEntity(stand);
        }
        p.setStackInHand(Hand.MAIN_HAND,new ItemStack(Arsenal.ITEMS.get("tempest_staff")));
    }
    private static void tickEnchantments(net.minecraft.server.MinecraftServer server){
        var p=server.getPlayerManager().getPlayer(enchantPlayer);if(p==null){enchantPlayer=null;return;}
        try{
            if(enchantIndex>=ENCHANTMENTS.length){
                var path=Path.of("../docs/runtime-audit/enchantment-game-test.json");Files.writeString(path,new GsonBuilder().setPrettyPrinting().create().toJson(Map.of("passed",enchantResults.size(),"results",enchantResults,"method","Loaded native enchantment definitions, real server effect dispatch and equipment attribute ticks; not a full acquisition/progression playtest.")),StandardCharsets.UTF_8);enchantPlayer=null;Aetheria.LOGGER.info("[ArsenalQA] nativeEnchantments=6/6 PASS");return;
            }
            String name=ENCHANTMENTS[enchantIndex];var entry=p.getRegistryManager().get(net.minecraft.registry.RegistryKeys.ENCHANTMENT).getEntry(Arsenal.id(name)).orElseThrow();
            var attribute=enchantIndex==3?net.minecraft.entity.attribute.EntityAttributes.GENERIC_STEP_HEIGHT:enchantIndex==4?net.minecraft.entity.attribute.EntityAttributes.PLAYER_SUBMERGED_MINING_SPEED:net.minecraft.entity.attribute.EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE;
            if(enchantStep==0){
                p.clearStatusEffects();for(var slot:List.of(EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET))p.equipStack(slot,ItemStack.EMPTY);
                if(enchantIndex<3){
                    var stack=new ItemStack(Arsenal.ITEMS.get(enchantIndex==2?"dawn_bow":"ember_blade"));stack.addEnchantment(entry,2);p.setStackInHand(Hand.MAIN_HAND,stack);
                    check(net.minecraft.enchantment.EnchantmentHelper.getLevel(entry,stack)==2,"Enchantment failed to attach");
                    var victim=new net.minecraft.entity.mob.PillagerEntity(EntityType.PILLAGER,p.getServerWorld());victim.refreshPositionAndAngles(.5,101,3.5,180,0);victim.setAiDisabled(true);p.getServerWorld().spawnEntity(victim);
                    var effect=enchantIndex==0?StatusEffects.SLOWNESS:enchantIndex==1?StatusEffects.POISON:StatusEffects.GLOWING;
                    net.minecraft.entity.projectile.ArrowEntity arrow=null;
                    if(enchantIndex==2){arrow=new net.minecraft.entity.projectile.ArrowEntity(p.getServerWorld(),p,new ItemStack(Items.ARROW),stack);arrow.setOwner(p);}
                    var source=arrow==null?p.getDamageSources().playerAttack(p):p.getDamageSources().arrow(arrow,p);
                    for(int n=0;n<100&&!victim.hasStatusEffect(effect);n++)net.minecraft.enchantment.EnchantmentHelper.onTargetDamaged(p.getServerWorld(),victim,source,stack);
                    check(victim.hasStatusEffect(effect),"Native post-attack effect missing: "+name);victim.discard();if(arrow!=null)arrow.discard();
                    if(enchantIndex<2){var fire=p.getRegistryManager().get(net.minecraft.registry.RegistryKeys.ENCHANTMENT).getEntry(net.minecraft.enchantment.Enchantments.FIRE_ASPECT).orElseThrow();check(!net.minecraft.enchantment.Enchantment.canBeCombined(entry,fire),"Fire Aspect incompatibility absent");}
                }
            }
            if(enchantStep==2&&enchantIndex>=3){attributeBefore=p.getAttributeValue(attribute);var item=enchantIndex==3?Items.LEATHER_BOOTS:enchantIndex==4?Items.LEATHER_HELMET:Items.LEATHER_CHESTPLATE;var stack=new ItemStack(item);stack.addEnchantment(entry,2);p.equipStack(((ArmorItem)item).getSlotType(),stack);}
            if(enchantStep==5){
                if(enchantIndex>=3){double expected=enchantIndex==3?.4:enchantIndex==4?.3:.1;check(Math.abs(p.getAttributeValue(attribute)-attributeBefore-expected)<.00001,"Native equipment attribute does not match declared level II: "+name);}
                enchantResults.add(Map.of("id",name,"level",2,"status","pass"));Aetheria.LOGGER.info("[ArsenalQA] enchantment={} levelII=PASS",name);enchantIndex++;enchantStep=0;
            }else enchantStep++;
        }catch(Exception error){enchantPlayer=null;Aetheria.LOGGER.error("[ArsenalQA] native enchantment FAIL",error);}
    }
    private ArsenalTestCommands() { }
}

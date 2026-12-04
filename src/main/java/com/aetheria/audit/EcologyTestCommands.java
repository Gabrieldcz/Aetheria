package com.aetheria.audit;

import com.aetheria.wildlife.*;
import com.google.gson.GsonBuilder;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.block.Blocks;
import net.minecraft.entity.SpawnReason;
import net.minecraft.item.*;
import net.minecraft.recipe.*;
import net.minecraft.recipe.input.CraftingRecipeInput;
import net.minecraft.registry.*;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import java.nio.file.*;
import java.util.*;

/** Só teste isolado explícito. A correspondência de receitas roda no gerenciador de receitas real do servidor. */
public final class EcologyTestCommands {
    private static final Map<String,Object> RESULTS=new LinkedHashMap<>();
    private static void check(boolean pass,String key){RESULTS.put(key,pass?"pass":"FAIL");if(!pass){save();throw new IllegalStateException(key);}}
    private static void save(){try{var path=Path.of("../docs/runtime-audit/ecology-game-test.json");Files.createDirectories(path.toAbsolutePath().getParent());Files.writeString(path,new GsonBuilder().setPrettyPrinting().create().toJson(RESULTS));}catch(java.io.IOException e){throw new java.io.UncheckedIOException(e);}}
    private static void start(ServerPlayerEntity player){
        var w=player.getServerWorld();RESULTS.clear();w.getGameRules().get(net.minecraft.world.GameRules.DO_MOB_SPAWNING).set(false,player.getServer());w.getGameRules().get(net.minecraft.world.GameRules.DO_DAYLIGHT_CYCLE).set(false,player.getServer());w.setTimeOfDay(1000);
        player.changeGameMode(net.minecraft.world.GameMode.CREATIVE);player.teleport(w,0,100,0,0,0);player.getAbilities().flying=true;player.sendAbilitiesUpdate();
        for(var pos:BlockPos.iterate(-8,99,-8,8,99,8))w.setBlockState(pos,Blocks.STONE_BRICKS.getDefaultState(),3);
        for(var s:CreatureCatalog.SPECS){
            var type=CreatureCatalog.TYPES.get(s.id());var entity=type.create(w);check(entity!=null,s.id()+"_create");check(Math.abs(entity.getMaxHealth()-s.health())<.001,s.id()+"_health");
            var profile=EcologyCatalog.profile(s.id());
            // Despertados só por eventos (os campeões elementais): nenhum reagente e nenhuma receita para checar.
            if(profile.drop().isEmpty()){check(com.aetheria.util.WorldEventRules.CHAMPION_SPECIES.containsValue(s.id()),s.id()+"_only_champions_lack_a_reagent");continue;}
            check(Registries.ITEM.containsId(Identifier.of("aetheria",profile.drop())),s.id()+"_reagent_registered");
            if((profile.medium().equals("water")||profile.amphibious())&&!profile.airBreather())check(entity.canBreatheInWater(),s.id()+"_native_water_breathing_tag");
            if(profile.airBreather())check(!entity.canBreatheInWater(),s.id()+"_must_surface_for_air");
            var entry=w.getRecipeManager().get(Identifier.of("aetheria",profile.recipe()));check(entry.isPresent(),s.id()+"_recipe_loaded");
            var recipe=(CraftingRecipe)entry.orElseThrow().value();var stacks=new ArrayList<ItemStack>();for(var ingredient:recipe.getIngredients())stacks.add(ingredient.getMatchingStacks()[0].copyWithCount(1));while(stacks.size()<9)stacks.add(ItemStack.EMPTY);
            var input=CraftingRecipeInput.create(3,3,stacks);var matched=w.getRecipeManager().getFirstMatch(RecipeType.CRAFTING,input,w);var expected=EcologyContent.BY_SPECIES.get(s.id());
            check(matched.isPresent()&&matched.get().id().equals(entry.get().id()),s.id()+"_actual_crafting_match");var result=recipe.craft(input,w.getRegistryManager());
            check(result.isOf(Registries.ITEM.get(Identifier.of("aetheria",expected.result())))&&result.getCount()==expected.result_count(),s.id()+"_actual_crafting_result");
        }
        check(EcologyCatalog.BIOMES.size()==67,"all_67_habitat_plans");
        var first=CreatureCatalog.TYPES.get("crow").create(w);first.refreshPositionAndAngles(2,100,2,0,0);first.initialize(w,w.getLocalDifficulty(first.getBlockPos()),SpawnReason.COMMAND,null);w.spawnEntity(first);
        var before=FieldJournal.get(player);FieldJournal.observe(player,"crow",false);FieldJournal.observe(player,"crow",false);check(FieldJournal.get(player).discovered().contains("crow"),"server_observation_persistent");
        check(FieldJournal.sample(player,first),"first_peaceful_sample");check(!FieldJournal.sample(player,first),"same_species_second_sample_rejected");
        player.setAttached(FieldJournal.NOTES,before);FieldJournal.sync(player);first.discard();save();com.aetheria.Aetheria.LOGGER.info("[EcologyQA] {} assertions passed",RESULTS.size());
    }
    public static void init(){EcologyBehaviorTest.init();CommandRegistrationCallback.EVENT.register((dispatcher,access,environment)->dispatcher.register(CommandManager.literal("ecologyqa").then(CommandManager.literal("start").executes(c->{start(c.getSource().getPlayerOrThrow());return 1;})).then(CommandManager.literal("behaviors").executes(c->{EcologyBehaviorTest.start(c.getSource().getPlayerOrThrow());return 1;}))));}
    private EcologyTestCommands(){}
}

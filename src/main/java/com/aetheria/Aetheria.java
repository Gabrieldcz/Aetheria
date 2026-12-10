package com.aetheria;

import com.aetheria.entity.ModEntities;
import com.aetheria.network.ModNetworking;
import com.aetheria.quests.QuestCommand;
import com.aetheria.quests.QuestService;
import com.aetheria.region.BiomeValidator;
import com.aetheria.region.RegionCommand;
import com.aetheria.registry.ModBlocks;
import com.aetheria.registry.ModItemGroups;
import com.aetheria.registry.ModItems;
import com.aetheria.resources.ResourceService;
import com.aetheria.skills.SkillCommand;
import com.aetheria.skills.SkillService;
import com.aetheria.stats.StatsCommand;
import com.aetheria.stats.StatsService;
import com.aetheria.tree.TreeCommand;
import com.aetheria.trial.TrialDataAttachment;
import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Ponto de entrada principal do mod Ecos de Aetheria.
 *
 * <p>Ordem de inicializacao importa: itens precisam existir antes dos grupos criativos
 * que os referenciam.</p>
 */
public final class Aetheria implements ModInitializer {
    public static final String MOD_ID = "aetheria";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        com.aetheria.arsenal.ArsenalGameRules.init();
        com.aetheria.felling.TreeFelling.init();if(net.fabricmc.loader.api.FabricLoader.getInstance().isDevelopmentEnvironment())com.aetheria.felling.TreeFellingTestCommands.init();
        if(net.fabricmc.loader.api.FabricLoader.getInstance().isDevelopmentEnvironment())com.aetheria.expansion.WoodlandsTestCommands.init();
        com.aetheria.audit.ContentAudit.init();
        if(com.aetheria.util.DevelopmentChecks.enabled("aetheria.structureSiteAudit"))com.aetheria.audit.NaturalStructureTestCommands.init();
        if(net.fabricmc.loader.api.FabricLoader.getInstance().isDevelopmentEnvironment())com.aetheria.audit.AuditTestCommands.init();
        if(com.aetheria.util.DevelopmentChecks.enabled("aetheria.arsenalSmokeTest"))com.aetheria.audit.ArsenalTestCommands.init();
        if(com.aetheria.util.DevelopmentChecks.enabled("aetheria.woodworkSmokeTest"))com.aetheria.audit.WoodworkTestCommands.init();
        if(com.aetheria.util.DevelopmentChecks.enabled("aetheria.ecologySmokeTest"))com.aetheria.audit.EcologyTestCommands.init();
        if(com.aetheria.util.DevelopmentChecks.enabled("aetheria.ecologyPopulationSmokeTest"))com.aetheria.audit.EcologyNaturalSpawnSmokeTest.init();
        if(com.aetheria.util.DevelopmentChecks.enabled("aetheria.ecologySpawnPlacementTest"))com.aetheria.audit.EcologySpawnPlacementTest.init();
        ModItems.register();
        ModBlocks.register();
        ModItemGroups.register();
        ModEntities.register();
        com.aetheria.quests.StoryNpcs.init();
        com.aetheria.dialogue.TravelerTalk.init();
        com.aetheria.worldcontent.FantasyDecor.init();
        com.aetheria.wildlife.CreatureCatalog.init();
        com.aetheria.registry.ModSounds.init();
        com.aetheria.expansion.RealmBosses.init();
        com.aetheria.underworld.UnderworldContent.init();
        com.aetheria.city.FinalConvergence.init();
        com.aetheria.quests.FinalCampaign.init();
        com.aetheria.expansion.EndDescent.init();
        com.aetheria.dragon.Dragons.init();
        com.aetheria.lair.BeastLairs.init();
        com.aetheria.expansion.RealmNature.init();
        com.aetheria.expansion.DesertNight.init();
        com.aetheria.expansion.SunTemple.init();
        com.aetheria.expansion.ArtisanBlocks.init();
        com.aetheria.expansion.RealmCommands.init();
        com.aetheria.expansion.MoonArchivePuzzle.init();
        com.aetheria.city.FoundersPuzzle.init();
        com.aetheria.vault.VaultLockPuzzle.init();
        com.aetheria.ocean.OceanContent.init();
        net.minecraft.registry.Registry.register(net.minecraft.registry.Registries.STRUCTURE_TYPE,
                net.minecraft.util.Identifier.of(MOD_ID,"nether_cavern"),
                com.aetheria.worldcontent.RegionalTerrainStructure.LEGACY_NETHER_TYPE);
        net.minecraft.registry.Registry.register(net.minecraft.registry.Registries.STRUCTURE_TYPE,
                net.minecraft.util.Identifier.of(MOD_ID,"regional_terrain"),
                com.aetheria.worldcontent.RegionalTerrainStructure.TYPE);
        net.minecraft.registry.Registry.register(net.minecraft.registry.Registries.STRUCTURE_TYPE,
                net.minecraft.util.Identifier.of(MOD_ID,"dry_jigsaw"),
                com.aetheria.lair.DryJigsawStructure.TYPE);
        com.aetheria.expansion.LivingBiomes.init();
        com.aetheria.expansion.ForestLife.init();
        com.aetheria.expansion.StructureRepairs.init();
        StatsService.init();
        StatsCommand.init();
        if(com.aetheria.util.DevelopmentChecks.enabled("aetheria.respawnQa"))com.aetheria.audit.RespawnRegression.init();
        ResourceService.init();
        SkillService.init();
        SkillCommand.init();
        TreeCommand.init();
        QuestService.init();
        QuestCommand.init();
        BiomeValidator.init();
        RegionCommand.init();
        // The wave trials run in the dungeons (dungeon/DungeonCoreBlockEntity); this keeps players' trial history loading.
        TrialDataAttachment.init();
        ModNetworking.init();
        com.aetheria.city.CityTitles.init();
        com.aetheria.city.CityDiscovery.init();
        com.aetheria.city.CityReputation.init();
        com.aetheria.city.CityFestivals.init();
        com.aetheria.city.CityServices.init();
        com.aetheria.city.CityTravel.init();
        com.aetheria.atlantis.Atlantis.init();
        com.aetheria.dialogue.DialogueService.init();
        com.aetheria.audit.PerfAudit.init();
        com.aetheria.audit.MobQa.init();
        if (!com.aetheria.util.DevelopmentChecks.enabled("aetheria.finalDirectQa")) { com.aetheria.city.CityGenerator.init(); com.aetheria.city.CitySites.init(); com.aetheria.city.CityStreetLife.init(); com.aetheria.city.CapitalCity.init(); com.aetheria.city.CityDefense.init(); com.aetheria.city.CityRaids.init(); com.aetheria.city.CityEmbellishment.init(); }
        com.aetheria.social.Clans.init();
        com.aetheria.worldcontent.ElementalTerrainService.init();
        com.aetheria.character.CharacterService.init();
        com.aetheria.character.Dodge.init();
        com.aetheria.exploration.VillageContracts.init();
        if(net.fabricmc.loader.api.FabricLoader.getInstance().isDevelopmentEnvironment())com.aetheria.character.ClassTestCommands.init();
        if(com.aetheria.util.DevelopmentChecks.enabled("aetheria.elementalQa"))com.aetheria.character.ElementalQaCommands.init();
        if(com.aetheria.util.DevelopmentChecks.enabled("aetheria.rodadaReiQa"))com.aetheria.city.RodadaReiQaCommands.init();
        com.aetheria.worldcontent.WorldContent.init();
        com.aetheria.arsenal.Arsenal.init();
        com.aetheria.accessory.Accessories.init();
        com.aetheria.backpack.Backpacks.init();
        com.aetheria.comfort.Comforts.init();
        com.aetheria.gear.GemGear.init();
        com.aetheria.gear.ElementalGear.init();
        com.aetheria.worldevents.WorldEvents.init();
        com.aetheria.wildlife.EcologyContent.init();
        com.aetheria.wildlife.FieldJournal.init();
        com.aetheria.journey.TravelerDiary.init();
        com.aetheria.wildlife.EcologyPopulation.init();
        com.aetheria.dungeon.DungeonService.init();
        com.aetheria.exploration.GuideService.init();
        com.aetheria.exploration.ExplorationMaps.init();
        com.aetheria.exploration.AetheriaAdvancements.init();
        com.aetheria.exploration.ExplorationCommands.init();
        if (net.fabricmc.loader.api.FabricLoader.getInstance().isDevelopmentEnvironment()) com.aetheria.exploration.AdventureTestCommands.init();
        if (net.fabricmc.loader.api.FabricLoader.getInstance().isDevelopmentEnvironment()) com.aetheria.expansion.RealmTestCommands.init();
        if (net.fabricmc.loader.api.FabricLoader.getInstance().isDevelopmentEnvironment()) { com.aetheria.ocean.OceanTestCommands.init(); com.aetheria.audit.FoeTestCommands.init(); }
        LOGGER.info("[Aetheria] Inicializado. Aetheria 0.12.0-dev: ecologia e diário de campo em validação.");
    }
}

package com.aetheria.entity;

import com.aetheria.Aetheria;
import com.aetheria.region.Region;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.util.Identifier;
import net.minecraft.world.biome.Biome;

/**
 * Registro das entidades do mod.
 *
 * <p>O spawn natural e limitado pela tag de bioma da regiao, nunca por lista de biomas
 * fixa: assim uma regiao nova (ou um data pack) nao exige mudanca de codigo.</p>
 */
public final class ModEntities {

    public static final EntityType<RootStalkerEntity> ROOT_STALKER = register("root_stalker",
            EntityType.Builder.create(RootStalkerEntity::new, SpawnGroup.MONSTER)
                    .dimensions(1.1F, 1.1F)
                    .eyeHeight(.8F)
                    .maxTrackingRange(5)
                    .build());

    public static final EntityType<CrystalDeerEntity> CRYSTAL_DEER = register("crystal_deer",
            EntityType.Builder.create(CrystalDeerEntity::new, SpawnGroup.CREATURE)
                    .dimensions(0.9F, 1.4F)
                    .eyeHeight(1.3F)
                    .maxTrackingRange(5)
                    .build());

    /** Chefe da Regiao 1. Nao spawna naturalmente: so nasce do portao do chefe. */
    public static final EntityType<RootWardenEntity> ROOT_WARDEN = register("root_warden",
            EntityType.Builder.create(RootWardenEntity::new, SpawnGroup.MONSTER)
                    .dimensions(1.8F, 4.6F)
                    .eyeHeight(3.7F)
                    .maxTrackingRange(8)
                    .build());

    public static final EntityType<EchoBoltEntity> ECHO_BOLT = register("echo_bolt",
            EntityType.Builder.<EchoBoltEntity>create(EchoBoltEntity::new, SpawnGroup.MISC).dimensions(.3F,.3F).maxTrackingRange(5).trackingTickInterval(1).build());
    /** O torrão de terra que um Geomante arremessa; carrega o estado de bloco de onde foi arrancado. */
    public static final EntityType<EarthBoulderEntity> EARTH_BOULDER = register("earth_boulder",
            EntityType.Builder.<EarthBoulderEntity>create(EarthBoulderEntity::new, SpawnGroup.MISC).dimensions(.8F,.8F).maxTrackingRange(6).trackingTickInterval(1).build());
    public static final EntityType<SongbirdEntity> SONGBIRD = register("songbird",
            EntityType.Builder.create(SongbirdEntity::new, SpawnGroup.CREATURE).dimensions(.35F,.45F).eyeHeight(.35F).maxTrackingRange(4).build());
    public static final EntityType<SongbirdEntity> GLOWFINCH = register("glowfinch",
            EntityType.Builder.create(SongbirdEntity::new, SpawnGroup.CREATURE).dimensions(.35F,.45F).eyeHeight(.35F).maxTrackingRange(4).build());
    public static final EntityType<EchoGuideEntity> ECHO_GUIDE = register("echo_guide",
            EntityType.Builder.create(EchoGuideEntity::new, SpawnGroup.MISC).dimensions(.6F,1.95F).eyeHeight(1.62F).maxTrackingRange(5).build());

    /** Viajantes da estrada (dialogue/TravelerTalk os faz surgir de dia). */
    public static final EntityType<TravelerEntity> TRAVELER = register("traveler",
            EntityType.Builder.create(TravelerEntity::new, SpawnGroup.MISC).dimensions(.6F,1.8F).eyeHeight(1.62F).maxTrackingRange(8).build());

    /** Moradores da cidade: guardas, mercadores e moradores (city/CityStreetLife mantém cada cidade povoada). */
    public static final EntityType<CitizenEntity> CITIZEN = register("citizen",
            EntityType.Builder.create(CitizenEntity::new, SpawnGroup.MISC).dimensions(.6F,1.8F).eyeHeight(1.62F).maxTrackingRange(8).build());

    /** Boneco de treino imortal do pátio dos guardas para testar builds, habilidades de classe e reações elementais. */
    public static final EntityType<TrainingDummyEntity> TRAINING_DUMMY = register("training_dummy",
            EntityType.Builder.create(TrainingDummyEntity::new, SpawnGroup.MISC).dimensions(.7F,1.95F).eyeHeight(1.55F).maxTrackingRange(6).build());

    private static <T extends Entity> EntityType<T> register(String name, EntityType<T> type) {
        return Registry.register(Registries.ENTITY_TYPE, Identifier.of(Aetheria.MOD_ID, name), type);
    }

    public static void register() {
        FabricDefaultAttributeRegistry.register(ROOT_STALKER, RootStalkerEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(CRYSTAL_DEER, CrystalDeerEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(ROOT_WARDEN, RootWardenEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(SONGBIRD, net.minecraft.entity.passive.ParrotEntity.createParrotAttributes());
        FabricDefaultAttributeRegistry.register(GLOWFINCH, net.minecraft.entity.passive.ParrotEntity.createParrotAttributes());
        FabricDefaultAttributeRegistry.register(ECHO_GUIDE, net.minecraft.entity.passive.VillagerEntity.createVillagerAttributes());
        FabricDefaultAttributeRegistry.register(TRAVELER, TravelerEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(CITIZEN, CitizenEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(TRAINING_DUMMY, TrainingDummyEntity.createAttributes());
        net.minecraft.entity.SpawnRestriction.register(SONGBIRD, net.minecraft.entity.SpawnLocationTypes.ON_GROUND,
                net.minecraft.world.Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, net.minecraft.entity.passive.AnimalEntity::isValidNaturalSpawn);
        net.minecraft.entity.SpawnRestriction.register(GLOWFINCH, net.minecraft.entity.SpawnLocationTypes.ON_GROUND,
                net.minecraft.world.Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, net.minecraft.entity.passive.AnimalEntity::isValidNaturalSpawn);

        // Espreitadores das raízes surgem do chão de florestas escuras como qualquer monstro noturno; cervos cristalinos pastam na grama de dia.
        net.minecraft.entity.SpawnRestriction.register(ROOT_STALKER, net.minecraft.entity.SpawnLocationTypes.ON_GROUND,
                net.minecraft.world.Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, net.minecraft.entity.mob.HostileEntity::canSpawnInDark);
        net.minecraft.entity.SpawnRestriction.register(CRYSTAL_DEER, net.minecraft.entity.SpawnLocationTypes.ON_GROUND,
                net.minecraft.world.Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, net.minecraft.entity.passive.AnimalEntity::isValidNaturalSpawn);

        TagKey<Biome> forest = TagKey.of(RegistryKeys.BIOME,
                Identifier.of(Aetheria.MOD_ID, Region.FOREST.tagPath()));

        BiomeModifications.addSpawn(context -> context.hasTag(forest),
                SpawnGroup.MONSTER, ROOT_STALKER, 40, 1, 2);
        BiomeModifications.addSpawn(context -> context.hasTag(forest),
                SpawnGroup.CREATURE, CRYSTAL_DEER, 5, 1, 3);
        BiomeModifications.addSpawn(context -> context.hasTag(forest), SpawnGroup.CREATURE, SONGBIRD, 8, 2, 4);
        BiomeModifications.addSpawn(context -> context.hasTag(forest), SpawnGroup.CREATURE, GLOWFINCH, 4, 1, 3);

        Aetheria.LOGGER.info("[Aetheria] Entidades registradas: root_stalker, crystal_deer.");
    }

    private ModEntities() {
    }
}

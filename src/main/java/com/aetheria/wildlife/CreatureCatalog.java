package com.aetheria.wildlife;

import com.google.gson.Gson;
import com.aetheria.Aetheria;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.entity.*;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.*;
import net.minecraft.registry.*;
import net.minecraft.util.Identifier;
import net.minecraft.world.Heightmap;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** O mesmo catálogo comanda o spawn, os ovos, o comportamento no servidor e a geometria no cliente. */
public final class CreatureCatalog {
    public record Spec(String id,String name,String habitat,String movement,String role,String ability,
                       float width,float height,float scale,float health,float damage,float speed,String license,String source) {
        public boolean flying(){return movement.equals("fly");}
        public boolean aquatic(){return movement.equals("swim");}
        public boolean hostile(){return role.equals("hostile") || elite();}
        public boolean elite(){return role.equals("elite");}
    }
    public static final List<Spec> SPECS=read();
    public static final Map<String,Spec> BY_ID=SPECS.stream().collect(java.util.stream.Collectors.toUnmodifiableMap(Spec::id,s->s));
    public static final Map<String,EntityType<AetherCreatureEntity>> TYPES=new LinkedHashMap<>();
    private static final Map<EntityType<?>,Spec> BY_TYPE=new IdentityHashMap<>();
    private static List<Spec> read(){
        try(var in=CreatureCatalog.class.getResourceAsStream("/aetheria_creatures.json")){
            if(in==null)throw new IllegalStateException("Creature catalog missing");
            return CreatureDefinitionRules.validate(List.of(new Gson().fromJson(new InputStreamReader(in,StandardCharsets.UTF_8),Spec[].class)));
        }catch(IOException e){throw new IllegalStateException(e);}
    }
    public static Spec spec(EntityType<?> type){return BY_TYPE.get(type);}
    public static void init(){
        for(Spec s:SPECS){
            var profile=Objects.requireNonNull(EcologyCatalog.profile(s.id()),"Missing ecology for "+s.id());
            SpawnGroup group=s.hostile()?SpawnGroup.MONSTER:s.aquatic()?(s.height()<1?SpawnGroup.WATER_AMBIENT:SpawnGroup.WATER_CREATURE):s.flying()&&s.height()<1?SpawnGroup.AMBIENT:SpawnGroup.CREATURE;
            var type=Registry.register(Registries.ENTITY_TYPE,Identifier.of("aetheria",s.id()),EntityType.Builder.create(AetherCreatureEntity::new,group)
                    .dimensions(s.width(),s.height()).eyeHeight(s.height()*.8F).maxTrackingRange(5).build());
            TYPES.put(s.id(),type);BY_TYPE.put(type,s);
            FabricDefaultAttributeRegistry.register(type,MobEntity.createMobAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH,s.health()).add(EntityAttributes.GENERIC_MOVEMENT_SPEED,s.speed())
                .add(EntityAttributes.GENERIC_FLYING_SPEED,.35).add(EntityAttributes.GENERIC_ATTACK_DAMAGE,s.damage())
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE,s.elite()?30:20).add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE,s.elite()?.65:0));
            SpawnRestriction.register(type,s.flying()||profile.medium().equals("lava")||profile.amphibious()?SpawnLocationTypes.UNRESTRICTED:s.aquatic()?SpawnLocationTypes.IN_WATER:SpawnLocationTypes.ON_GROUND,
                Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,AetherCreatureEntity::canSpawn);
            // Um bioma lista dez ou mais espécies; com peso cheio elas abafavam vacas, coelhos e morcegos nos limites compartilhados.
            // A fauna pacífica faz spawn natural com um quarto do peso, e o EcologyPopulation completa os habitats visitados.
            int weight=s.hostile()?profile.weight():Math.max(1,profile.weight()/4);
            BiomeModifications.addSpawn(context -> EcologyCatalog.matches(s.id(),context.getBiomeKey().getValue()),group,type,weight,profile.groupMin(),profile.groupMax());
            var egg=Registry.register(Registries.ITEM,Identifier.of("aetheria",s.id()+"_spawn_egg"),new SpawnEggItem(type,0x273548,(s.id().hashCode()&0x7f7f7f)|0x606060,new Item.Settings()));
            ItemGroupEvents.modifyEntriesEvent(ItemGroups.SPAWN_EGGS).register(entries -> entries.add(egg));
        }
        Aetheria.LOGGER.info("[Aetheria] {} distinct creatures registered with credited geometry.",SPECS.size());
    }
    private CreatureCatalog(){}
}

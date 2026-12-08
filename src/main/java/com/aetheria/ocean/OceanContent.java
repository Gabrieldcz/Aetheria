package com.aetheria.ocean;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.block.*;
import net.minecraft.block.entity.*;
import net.minecraft.entity.*;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.effect.*;
import net.minecraft.item.*;
import net.minecraft.registry.*;
import net.minecraft.util.*;
import net.minecraft.world.World;
import com.aetheria.worldcontent.EchoToolMaterial;

public final class OceanContent {
    public static final EntityType<LeviathanEntity> LEVIATHAN=Registry.register(Registries.ENTITY_TYPE,id("abyssal_leviathan"),EntityType.Builder.create(LeviathanEntity::new,SpawnGroup.MONSTER).dimensions(8F,3.4F).eyeHeight(1.7F).maxTrackingRange(8).build());
    public static final Block ALTAR=block("tide_altar",new TideAltarBlock(AbstractBlock.Settings.copy(Blocks.REINFORCED_DEEPSLATE).luminance(s->10)));
    public static final Block SEAL_PEARL=block("tide_seal_pearl",new TideSealBlock(0,AbstractBlock.Settings.copy(Blocks.REINFORCED_DEEPSLATE).luminance(s->8)));
    public static final Block SEAL_CORAL=block("tide_seal_coral",new TideSealBlock(1,AbstractBlock.Settings.copy(Blocks.REINFORCED_DEEPSLATE).luminance(s->8)));
    public static final Block SEAL_STORM=block("tide_seal_storm",new TideSealBlock(2,AbstractBlock.Settings.copy(Blocks.REINFORCED_DEEPSLATE).luminance(s->8)));
    public static final Block TILES=block("tidal_tiles",new Block(AbstractBlock.Settings.copy(Blocks.PRISMARINE)));
    public static final Block MASONRY=block("tidal_masonry",new Block(AbstractBlock.Settings.copy(Blocks.PRISMARINE_BRICKS)));
    /** F10: the abyssal sanctuary's Pressure Gate: two valves, a drain and the hidden core in the hall floor. */
    public static final Block VALVE_LEFT=block("pressure_valve_left",new PressureValveBlock(0,AbstractBlock.Settings.copy(Blocks.REINFORCED_DEEPSLATE).luminance(s->6)));
    public static final Block VALVE_RIGHT=block("pressure_valve_right",new PressureValveBlock(1,AbstractBlock.Settings.copy(Blocks.REINFORCED_DEEPSLATE).luminance(s->6)));
    public static final Block VALVE_DRAIN=block("pressure_drain",new PressureValveBlock(2,AbstractBlock.Settings.copy(Blocks.REINFORCED_DEEPSLATE).luminance(s->4)));
    public static final Block PRESSURE_CORE=block("pressure_core",new PressureCoreBlock(AbstractBlock.Settings.copy(Blocks.REINFORCED_DEEPSLATE)));
    public static final BlockEntityType<PressureGateBlockEntity> PRESSURE=Registry.register(Registries.BLOCK_ENTITY_TYPE,id("pressure_core"),BlockEntityType.Builder.create(PressureGateBlockEntity::new,PRESSURE_CORE).build(null));
    public static final BlockEntityType<TideAltarBlockEntity> CORE=Registry.register(Registries.BLOCK_ENTITY_TYPE,id("tide_altar"),BlockEntityType.Builder.create(TideAltarBlockEntity::new,ALTAR).build(null));
    public static final Item HEART=item("heart_of_tides",new Item(new Item.Settings().rarity(Rarity.EPIC)));
    public static final Item AMULET=item("tide_amulet",new Item(new Item.Settings().maxCount(1).rarity(Rarity.RARE)){
        @Override public TypedActionResult<ItemStack> use(World w,net.minecraft.entity.player.PlayerEntity p,Hand h){
            if(!w.isClient){p.addStatusEffect(new StatusEffectInstance(StatusEffects.WATER_BREATHING,2400,0));p.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION,2400,0));p.addStatusEffect(new StatusEffectInstance(StatusEffects.DOLPHINS_GRACE,400,0));p.getItemCooldownManager().set(this,600);}
            return TypedActionResult.success(p.getStackInHand(h),w.isClient);
        }
    });
    public static final Item SPEAR=item("tide_spear",new SwordItem(EchoToolMaterial.AETHERITE,new Item.Settings().rarity(Rarity.EPIC).attributeModifiers(SwordItem.createAttributeModifiers(EchoToolMaterial.AETHERITE,5,-2.7F))){
        @Override public boolean postHit(ItemStack stack,LivingEntity target,LivingEntity attacker){if(!attacker.getWorld().isClient&&attacker.isTouchingWater())target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS,60,1));return super.postHit(stack,target,attacker);}
    });
    public static Identifier id(String s){return Identifier.of("aetheria",s);}
    private static Item item(String s,Item i){return Registry.register(Registries.ITEM,id(s),i);}
    private static Block block(String s,Block b){Registry.register(Registries.BLOCK,id(s),b);item(s,new BlockItem(b,new Item.Settings()));return b;}
    public static void init(){
        Registry.register(Registries.STRUCTURE_TYPE,id("submerged_sanctum"),SubmergedSanctumStructure.TYPE);
        Registry.register(Registries.STRUCTURE_TYPE,id("submerged_regional"),SubmergedRegionalStructure.TYPE);
        OceanLife.init();
        PuzzleQa.init();
        FabricDefaultAttributeRegistry.register(LEVIATHAN,HostileEntity.createHostileAttributes().add(EntityAttributes.GENERIC_MAX_HEALTH,520).add(EntityAttributes.GENERIC_MOVEMENT_SPEED,.3).add(EntityAttributes.GENERIC_ATTACK_DAMAGE,6).add(EntityAttributes.GENERIC_FOLLOW_RANGE,40).add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE,1));
        ItemGroupEvents.modifyEntriesEvent(RegistryKey.of(RegistryKeys.ITEM_GROUP,id("general"))).register(e->{for(var v:java.util.List.of(ALTAR,SEAL_PEARL,SEAL_CORAL,SEAL_STORM,TILES,MASONRY,VALVE_LEFT,VALVE_RIGHT,VALVE_DRAIN))e.add(v);e.add(HEART);e.add(AMULET);e.add(SPEAR);});
    }
    private OceanContent(){}
}

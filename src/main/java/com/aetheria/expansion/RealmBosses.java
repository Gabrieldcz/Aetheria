package com.aetheria.expansion;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.entity.*;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.item.*;
import net.minecraft.registry.*;
import net.minecraft.util.Identifier;
import net.minecraft.util.Rarity;
import com.aetheria.worldcontent.*;

public final class RealmBosses {
    public static final net.minecraft.sound.SoundEvent BATTLE_MUSIC=Registry.register(Registries.SOUND_EVENT,Identifier.of("aetheria","music.boss_battle"),net.minecraft.sound.SoundEvent.of(Identifier.of("aetheria","music.boss_battle")));
    public static final net.minecraft.sound.SoundEvent VICTORY=net.minecraft.sound.SoundEvent.of(Identifier.of("aetheria","music.victory"));
    public static final EntityType<RealmBossEntity> HEROBRINE=type("herobrine",2.4F);
    public static final EntityType<RealmBossEntity> ASTRAL=type("astral_sentinel",2.8F);
    public static final EntityType<RealmBossEntity> CINDER=type("cinder_archon",2.7F);
    // Os guardiões dos selos de Maré, Raiz e Vazio compartilham o encontro de padrões comprometidos, com mecânicas de arena próprias.
    public static final EntityType<RealmBossEntity> TIDE=type("tide_warden",2.9F);
    public static final EntityType<RealmBossEntity> ROOT=type("root_herald",3F);
    public static final EntityType<RealmBossEntity> VOID=type("void_echo",3.3F);
    public static final Item ASTRAL_SIGIL=item("astral_sigil",new Item(new Item.Settings().rarity(Rarity.EPIC)));
    public static final Item CINDER_SIGIL=item("cinder_sigil",new Item(new Item.Settings().rarity(Rarity.EPIC).fireproof()));
    // F5: the seal guardians of Maré, Raiz and Vazio leave their own sigil too, and each opens its own relic blade.
    public static final Item TIDE_SIGIL=item("tide_sigil",new Item(new Item.Settings().rarity(Rarity.EPIC)));
    public static final Item ROOT_SIGIL=item("root_sigil",new Item(new Item.Settings().rarity(Rarity.EPIC)));
    public static final Item VOID_SIGIL=item("void_sigil",new Item(new Item.Settings().rarity(Rarity.EPIC).fireproof()));
    public static final Item MOONBLADE=item("moonblade",new RelicSword(0));
    public static final Item TIDEBLADE=item("tideblade",new RelicSword(2));
    public static final Item ROOTBLADE=item("rootblade",new RelicSword(3));
    public static final Item VOIDBLADE=item("voidblade",new RelicSword(4));
    /** A lâmina do próprio Herobrine: dropada por ele, traz o seu Passo Sombrio. */
    public static final Item UNWRITTEN_BLADE=item("unwritten_blade",new UnwrittenBlade());
    public static final Item SUNBLADE=item("sunblade",new RelicSword(1));
    private static EntityType<RealmBossEntity> type(String id,float height){
        return Registry.register(Registries.ENTITY_TYPE,Identifier.of("aetheria",id),EntityType.Builder.create(RealmBossEntity::new,SpawnGroup.MONSTER).dimensions(1.1F,height).eyeHeight(height*.88F).maxTrackingRange(8).trackingTickInterval(id.equals("herobrine")?1:2).build()); // o servidor faz Herobrine voar: todo tick chega ao cliente
    }
    private static Item item(String id,Item item){return Registry.register(Registries.ITEM,Identifier.of("aetheria",id),item);}
    public static void init(){
        for(String track:java.util.List.of("herobrine_descent","final_1","final_2","final_3","final_4","sentinel_battle","archon_battle","tide_battle","root_battle","void_battle","hades_battle","zeus_battle","cronos_battle","cerberus_battle","charon_battle","medusa_battle","brood_battle","headless_battle","wendigo_battle","hag_battle","scorpion_battle","leviathan_battle","warden_battle","lair_battle","dragon_battle","elemental_battle","region_prism","region_cinder","region_moonlit","city_theme","city_limiar","city_vidral","city_forjaluto","city_mare_vela","city_valcoroa")){var id=Identifier.of("aetheria","music."+track);Registry.register(Registries.SOUND_EVENT,id,net.minecraft.sound.SoundEvent.of(id));}
        Registry.register(Registries.SOUND_EVENT,VICTORY.getId(),VICTORY);
        if(com.aetheria.util.DevelopmentChecks.enabled("aetheria.bossBattleQa")){
            net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DAMAGE.register((victim,source,base,taken,blocked)->{
                if(victim instanceof net.minecraft.server.network.ServerPlayerEntity p && source.getAttacker() instanceof net.minecraft.entity.mob.VexEntity v && v.getOwner() instanceof RealmBossEntity b && taken>0 && !blocked)com.aetheria.Aetheria.LOGGER.info("[BossLoop] minionHit boss={} attack=6 hp={}",b.finalBoss()?"herobrine":b.fire()?"cinder_archon":"astral_sentinel",p.getHealth());
                if(victim instanceof net.minecraft.server.network.ServerPlayerEntity p)com.aetheria.Aetheria.LOGGER.info("[BossQA] playerDamage tick={} hp={} absorption={} raw={} taken={} blocked={} type={}",p.getWorld().getTime(),p.getHealth(),p.getAbsorptionAmount(),base,taken,blocked,source.getName());
            });
        }
        for(var type:java.util.List.of(ASTRAL,CINDER,HEROBRINE,TIDE,ROOT,VOID))FabricDefaultAttributeRegistry.register(type,HostileEntity.createHostileAttributes().add(EntityAttributes.GENERIC_MAX_HEALTH,type==HEROBRINE?840:com.aetheria.util.BossEncounterRules.guardianHealth(type==CINDER?1:type==TIDE?2:type==ROOT?3:type==VOID?4:0)).add(EntityAttributes.GENERIC_MOVEMENT_SPEED,.24).add(EntityAttributes.GENERIC_ATTACK_DAMAGE,6).add(EntityAttributes.GENERIC_FOLLOW_RANGE,40).add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE,.9));
        ItemGroupEvents.modifyEntriesEvent(RegistryKey.of(RegistryKeys.ITEM_GROUP,Identifier.of("aetheria","general"))).register(e->{e.add(ASTRAL_SIGIL);e.add(CINDER_SIGIL);e.add(TIDE_SIGIL);e.add(ROOT_SIGIL);e.add(VOID_SIGIL);e.add(MOONBLADE);e.add(UNWRITTEN_BLADE);e.add(SUNBLADE);e.add(TIDEBLADE);e.add(ROOTBLADE);e.add(VOIDBLADE);});
    }
    /** The relic blades of the seal guardians: one stat line, one touch of the guardian's element on each hit. */
    private static class RelicSword extends SwordItem {
        /** 0 Sentinela (slows), 1 Arconte (burns), 2 Maré (pushes back), 3 Raiz (heals the wielder), 4 Vazio (withers). */
        private final int element;
        RelicSword(int element){super(EchoToolMaterial.EMBERSTEEL,new Item.Settings().fireproof().rarity(Rarity.EPIC).attributeModifiers(SwordItem.createAttributeModifiers(EchoToolMaterial.EMBERSTEEL,4,-2.6F)));this.element=element;}
        @Override public boolean postHit(ItemStack stack,LivingEntity target,LivingEntity attacker){
            if(!attacker.getWorld().isClient)switch(element){
                case 1->target.setOnFireFor(3);
                case 2->target.takeKnockback(.6,attacker.getX()-target.getX(),attacker.getZ()-target.getZ());
                case 3->attacker.heal(1);
                case 4->target.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.WITHER,40,0));
                default->target.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.SLOWNESS,40,0));
            }
            return super.postHit(stack,target,attacker);
        }
        @Override public void appendTooltip(ItemStack stack,TooltipContext context,java.util.List<net.minecraft.text.Text> tooltip,net.minecraft.item.tooltip.TooltipType type){
            tooltip.add(net.minecraft.text.Text.translatable("tooltip.aetheria.relic_blade."+element).formatted(net.minecraft.util.Formatting.GRAY));
        }
    }
    private RealmBosses(){}
}

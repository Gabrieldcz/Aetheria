package com.aetheria.underworld;

import com.aetheria.expansion.BossEffects;
import com.aetheria.util.AbilityTargets;
import com.aetheria.util.UnderworldRules;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.component.type.FoodComponent;
import net.minecraft.entity.*;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.*;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.recipe.Ingredient;
import net.minecraft.registry.*;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.*;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import java.util.List;
import java.util.Map;

/** Registro do arco do Submundo: Hades, Cérbero, Caronte, os dois errantes e o que eles deixam para trás. */
public final class UnderworldContent {
    public static final EntityType<HadesEntity> HADES=type("hades",HadesEntity::new,1.3F,3.6F,true);
    public static final EntityType<MiniBosses.Cerberus> CERBERUS=type("cerberus",MiniBosses.Cerberus::new,2.2F,2.4F,true);
    public static final EntityType<MiniBosses.Charon> CHARON=type("charon",MiniBosses.Charon::new,.9F,2.7F,true);
    public static final EntityType<MiniBosses.BroodMother> BROOD_MOTHER=type("brood_mother",MiniBosses.BroodMother::new,2.8F,1.7F,false);
    public static final EntityType<MiniBosses.HeadlessKnight> HEADLESS_KNIGHT=type("headless_knight",MiniBosses.HeadlessKnight::new,.9F,2.3F,true);
    public static final EntityType<MiniBosses.Wendigo> WENDIGO=type("wendigo",MiniBosses.Wendigo::new,1.2F,3.2F,false);
    public static final EntityType<MiniBosses.SwampHag> SWAMP_HAG=type("swamp_hag",MiniBosses.SwampHag::new,.9F,2.3F,false);
    public static final EntityType<ZeusEntity> ZEUS=type("zeus",ZeusEntity::new,1.3F,3.4F,true);
    public static final EntityType<MiniBosses.ScorpionKing> SCORPION_KING=type("scorpion_king",MiniBosses.ScorpionKing::new,2.8F,2.1F,false);
    public static final EntityType<CronosEntity> CRONOS=type("cronos",CronosEntity::new,1.6F,4.2F,true);
    public static final EntityType<MedusaEntity> MEDUSA=type("medusa",MedusaEntity::new,1.1F,2.6F,false);

    public static final RegistryEntry<ArmorMaterial> DARKNESS_ARMOR=Registry.registerReference(Registries.ARMOR_MATERIAL,id("helm_of_darkness"),new ArmorMaterial(
        Map.of(ArmorItem.Type.HELMET,4,ArmorItem.Type.CHESTPLATE,8,ArmorItem.Type.LEGGINGS,6,ArmorItem.Type.BOOTS,3,ArmorItem.Type.BODY,8),18,
        SoundEvents.ITEM_ARMOR_EQUIP_NETHERITE,()->Ingredient.ofItems(Items.NETHERITE_SCRAP),List.of(new ArmorMaterial.Layer(id("helm_of_darkness"))),3.5F,.1F));

    public static final RegistryEntry<ArmorMaterial> HERMES_ARMOR=Registry.registerReference(Registries.ARMOR_MATERIAL,id("hermes_sandals"),new ArmorMaterial(
        Map.of(ArmorItem.Type.HELMET,2,ArmorItem.Type.CHESTPLATE,5,ArmorItem.Type.LEGGINGS,4,ArmorItem.Type.BOOTS,3,ArmorItem.Type.BODY,5),22,
        SoundEvents.ITEM_ARMOR_EQUIP_GOLD,()->Ingredient.ofItems(Items.FEATHER),List.of(new ArmorMaterial.Layer(id("hermes_sandals"))),2F,0F));
    public static final Item OBOL=item("obol",new Obol());
    public static final Item POMEGRANATE=item("pomegranate",new Item(new Item.Settings().rarity(Rarity.UNCOMMON).food(new FoodComponent.Builder().nutrition(5).saturationModifier(.8F).alwaysEdible()
        .statusEffect(new StatusEffectInstance(StatusEffects.FIRE_RESISTANCE,1200,0),1).statusEffect(new StatusEffectInstance(StatusEffects.REGENERATION,100,0),1).build())));
    public static final Item HADES_BIDENT=item("hades_bident",new Bident());
    public static final Item HELM_OF_DARKNESS=item("helm_of_darkness",new HelmOfDarkness());
    public static final Item CERBERUS_FANG=item("cerberus_fang",new CerberusFang());
    public static final Item CHARON_OAR=item("charon_oar",new CharonOar());
    public static final Item VENOM_DAGGER=item("venom_dagger",new VenomDagger());
    public static final Item HAUNTED_LANTERN=item("haunted_lantern",new HauntedLantern());
    public static final Item ROYAL_STINGER=item("royal_stinger",new RoyalStinger());
    public static final Item THUNDERBOLT=item("thunderbolt",new Thunderbolt());
    public static final Item HERMES_SANDALS=item("hermes_sandals",new HermesSandals());
    public static final Item FROST_HEART=item("frost_heart",new FrostHeart());
    public static final Item HAG_CAULDRON_BREW=item("hag_brew",new HagBrew());
    public static final Item CRONOS_SCYTHE=item("cronos_scythe",new CronosScythe());
    public static final Item CRONOS_HOURGLASS=item("cronos_hourglass",new Hourglass());
    public static final Item MEDUSA_HEAD=item("medusa_head",new MedusaHead());
    public static final Item CRONOS_SPAWN_EGG=item("cronos_spawn_egg",new SpawnEggItem(CRONOS,0x2A2438,0xE0B84A,new Item.Settings()));
    public static final Item MEDUSA_SPAWN_EGG=item("medusa_spawn_egg",new SpawnEggItem(MEDUSA,0x3E6A3A,0xC8E05A,new Item.Settings()));
    public static final Item WENDIGO_SPAWN_EGG=item("wendigo_spawn_egg",new SpawnEggItem(WENDIGO,0x8A847C,0x7CDCFF,new Item.Settings()));
    public static final Item SWAMP_HAG_SPAWN_EGG=item("swamp_hag_spawn_egg",new SpawnEggItem(SWAMP_HAG,0x2C3224,0x7CE03C,new Item.Settings()));
    public static final Item ZEUS_SPAWN_EGG=item("zeus_spawn_egg",new SpawnEggItem(ZEUS,0xE6E6EE,0xFFD24A,new Item.Settings()));
    public static final Item HADES_SPAWN_EGG=item("hades_spawn_egg",new SpawnEggItem(HADES,0x1C1A2A,0x58D6FF,new Item.Settings()));
    public static final Item CERBERUS_SPAWN_EGG=item("cerberus_spawn_egg",new SpawnEggItem(CERBERUS,0x2A1A16,0xFF7A1E,new Item.Settings()));
    public static final Item CHARON_SPAWN_EGG=item("charon_spawn_egg",new SpawnEggItem(CHARON,0x1A1C20,0x5ACBE6,new Item.Settings()));
    public static final Item BROOD_MOTHER_SPAWN_EGG=item("brood_mother_spawn_egg",new SpawnEggItem(BROOD_MOTHER,0x22161E,0xD81E32,new Item.Settings()));
    public static final Item HEADLESS_KNIGHT_SPAWN_EGG=item("headless_knight_spawn_egg",new SpawnEggItem(HEADLESS_KNIGHT,0x3C3E46,0xE88A1E,new Item.Settings()));
    public static final Item SCORPION_KING_SPAWN_EGG=item("scorpion_king_spawn_egg",new SpawnEggItem(SCORPION_KING,0x8C5C28,0xA6E03C,new Item.Settings()));

    static Identifier id(String path){return Identifier.of("aetheria",path);}
    private static <T extends UnderworldBoss> EntityType<T> type(String id,EntityType.EntityFactory<T> factory,float w,float h,boolean fireproof){
        var b=EntityType.Builder.create(factory,SpawnGroup.MONSTER).dimensions(w,h).eyeHeight(h*.86F).maxTrackingRange(8).trackingTickInterval(2);
        if(fireproof)b=b.makeFireImmune();
        return Registry.register(Registries.ENTITY_TYPE,id(id),b.build());
    }
    private static Item item(String id,Item item){return Registry.register(Registries.ITEM,id(id),item);}
    public static void init(){
        attributes(HADES,.27,8);attributes(CERBERUS,.33,6);attributes(CHARON,.25,6);attributes(BROOD_MOTHER,.32,5);attributes(HEADLESS_KNIGHT,.3,6);attributes(SCORPION_KING,.3,6);attributes(ZEUS,.28,8);attributes(WENDIGO,.32,6);attributes(SWAMP_HAG,.25,4);attributes(CRONOS,.26,10);attributes(MEDUSA,.28,5);
        ItemGroupEvents.modifyEntriesEvent(RegistryKey.of(RegistryKeys.ITEM_GROUP,id("general"))).register(e->{
            for(var i:List.of(OBOL,POMEGRANATE,HADES_BIDENT,HELM_OF_DARKNESS,CERBERUS_FANG,CHARON_OAR,VENOM_DAGGER,HAUNTED_LANTERN,ROYAL_STINGER,THUNDERBOLT,HERMES_SANDALS,FROST_HEART,HAG_CAULDRON_BREW,CRONOS_SCYTHE,CRONOS_HOURGLASS,MEDUSA_HEAD,CRONOS_SPAWN_EGG,MEDUSA_SPAWN_EGG,ZEUS_SPAWN_EGG,WENDIGO_SPAWN_EGG,SWAMP_HAG_SPAWN_EGG,HADES_SPAWN_EGG,CERBERUS_SPAWN_EGG,CHARON_SPAWN_EGG,BROOD_MOTHER_SPAWN_EGG,HEADLESS_KNIGHT_SPAWN_EGG,SCORPION_KING_SPAWN_EGG))e.add(i);
        });
        AsphodelCitadel.init();
        OlympusTemple.init();
        OlympusSky.init();
        TartarusPit.init();
        // A memória da ampulheta de onde cada jogador esteve: descartada quando ele sai.
        net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.register((h,srv)->Hourglass.TRAIL.remove(h.player.getUuid()));
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(srv->Hourglass.TRAIL.clear());
        WanderingBosses.init();
    }
    private static void attributes(EntityType<? extends UnderworldBoss> type,double speed,double attack){
        String id=Registries.ENTITY_TYPE.getId(type).getPath();
        FabricDefaultAttributeRegistry.register(type,HostileEntity.createHostileAttributes().add(EntityAttributes.GENERIC_MAX_HEALTH,UnderworldRules.health(id)).add(EntityAttributes.GENERIC_MOVEMENT_SPEED,speed)
            .add(EntityAttributes.GENERIC_ATTACK_DAMAGE,attack).add(EntityAttributes.GENERIC_FOLLOW_RANGE,40).add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE,.9).add(EntityAttributes.GENERIC_ARMOR,id.equals("headless_knight")?8:4));
    }
    static void tip(List<Text> t,String key,Object... args){t.add(Text.translatable("item.aetheria."+key,args).formatted(Formatting.GRAY));}

    /** A moeda de Caronte: paga o pedágio dele e, no Nether, aponta o caminho para a cidadela de Asfódelo. */
    static final class Obol extends Item {
        Obol(){super(new Item.Settings().rarity(Rarity.UNCOMMON).maxCount(64));}
        @Override public TypedActionResult<ItemStack> use(World w,PlayerEntity p,Hand hand){
            var stack=p.getStackInHand(hand);
            if(w.isClient)return TypedActionResult.success(stack);
            var sp=(ServerPlayerEntity)p;
            if(w.getRegistryKey()!=World.NETHER){sp.sendMessage(Text.translatable("item.aetheria.obol.silent").formatted(Formatting.GRAY),true);return TypedActionResult.fail(stack);}
            var site=AsphodelCitadel.center(sp.getServer());
            if(site==null){sp.sendMessage(Text.translatable("item.aetheria.obol.waiting").formatted(Formatting.GRAY),true);return TypedActionResult.fail(stack);}
            double dx=site.getX()+.5-p.getX(),dz=site.getZ()+.5-p.getZ();
            String dir=(dz<-3?"N":dz>3?"S":"")+(dx>3?"L":dx<-3?"O":"");
            sp.sendMessage(Text.translatable("item.aetheria.obol.points",dir.isEmpty()?"·":dir,Math.round(Math.hypot(dx,dz))).formatted(Formatting.GOLD),true);
            Vec3d f=new Vec3d(dx,0,dz).normalize();
            for(int i=1;i<8;i++)((ServerWorld)w).spawnParticles(ParticleTypes.SOUL_FIRE_FLAME,p.getX()+f.x*i*.6,p.getEyeY()-.3,p.getZ()+f.z*i*.6,1,0,0,0,0);
            w.playSound(null,p.getBlockPos(),SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME,SoundCategory.PLAYERS,1,.7F);
            p.getItemCooldownManager().set(this,20);
            return TypedActionResult.success(stack);
        }
        @Override public void appendTooltip(ItemStack s,TooltipContext c,List<Text> t,TooltipType type){tip(t,"obol.desc");}
    }

    /** O bidente de Hades: uma arma pesada de netherite; o clique direito lança à frente uma faixa do fogo do Flegetonte. */
    static final class Bident extends SwordItem {
        static final int COOLDOWN=160;
        Bident(){super(ToolMaterials.NETHERITE,new Item.Settings().fireproof().rarity(Rarity.EPIC).attributeModifiers(SwordItem.createAttributeModifiers(ToolMaterials.NETHERITE,6,-2.8F)));}
        @Override public TypedActionResult<ItemStack> use(World w,PlayerEntity p,Hand hand){
            var stack=p.getStackInHand(hand);
            if(w.isClient)return TypedActionResult.success(stack);
            var sw=(ServerWorld)w;var sp=(ServerPlayerEntity)p;
            Vec3d dir=new Vec3d(p.getRotationVec(1).x,0,p.getRotationVec(1).z);if(dir.lengthSquared()<1e-4)return TypedActionResult.fail(stack);dir=dir.normalize();
            Vec3d a=p.getPos().add(dir),b=p.getPos().add(dir.multiply(11));
            BossEffects.lane(sw,a,b,1.2,BossEffects.FIRE,0);
            for(double k=0;k<=1.001;k+=1/3.0)BossEffects.pillar(sw,a.lerp(b,k),.9,3,BossEffects.FIRE,0);
            for(var e:sw.getEntitiesByClass(LivingEntity.class,new Box(a,b).expand(1.5,2,1.5),e->AbilityTargets.valid(sp,e)&&UnderworldBoss.segment(e.getPos(),a,b)<1.5)){
                e.damage(p.getDamageSources().playerAttack(p),8);e.setOnFireFor(4);
            }
            w.playSound(null,p.getBlockPos(),SoundEvents.ITEM_FIRECHARGE_USE,SoundCategory.PLAYERS,1,.6F);
            p.getItemCooldownManager().set(this,p.isCreative()?10:COOLDOWN);stack.damage(2,p,LivingEntity.getSlotForHand(hand));
            return TypedActionResult.consume(stack);
        }
        @Override public boolean postHit(ItemStack s,LivingEntity target,LivingEntity attacker){if(!attacker.getWorld().isClient)target.setOnFireFor(3);return super.postHit(s,target,attacker);}
        @Override public void appendTooltip(ItemStack s,TooltipContext c,List<Text> t,TooltipType type){super.appendTooltip(s,c,t,type);tip(t,"hades_bident.desc");t.add(Text.translatable("item.aetheria.hades_bident.use",COOLDOWN/20).formatted(Formatting.DARK_AQUA));}
    }

    /** O elmo das trevas: fique agachado e parado por um momento e você some; os monstros por perto te perdem de vista. */
    static final class HelmOfDarkness extends ArmorItem {
        static final int COOLDOWN=900,STILL=30;
        HelmOfDarkness(){super(DARKNESS_ARMOR,ArmorItem.Type.HELMET,new Item.Settings().fireproof().rarity(Rarity.EPIC).maxDamage(ArmorItem.Type.HELMET.getMaxDamage(40)));}
        @Override public void inventoryTick(ItemStack stack,World w,Entity e,int slot,boolean selected){
            if(w.isClient||!(e instanceof ServerPlayerEntity p)||p.getEquippedStack(EquipmentSlot.HEAD)!=stack)return;
            if(p.isSneaking()&&p.getVelocity().horizontalLengthSquared()<.002&&!p.getItemCooldownManager().isCoolingDown(this)){
                // O contador de imobilidade fica num mapa por jogador, não no stack (nada de atualizar o item a cada tick).
                int n=sneakTicks(p)+1;setSneak(p,n);
                if(n>=STILL){
                    setSneak(p,0);p.addStatusEffect(new StatusEffectInstance(StatusEffects.INVISIBILITY,160,0,false,false,true));
                    for(var m:w.getEntitiesByClass(MobEntity.class,p.getBoundingBox().expand(16),m->m.getTarget()==p))m.setTarget(null);
                    ((ServerWorld)w).spawnParticles(ParticleTypes.LARGE_SMOKE,p.getX(),p.getY()+1,p.getZ(),20,.3,.6,.3,.02);
                    w.playSound(null,p.getBlockPos(),SoundEvents.ENTITY_ILLUSIONER_MIRROR_MOVE,SoundCategory.PLAYERS,1,.6F);
                    p.getItemCooldownManager().set(this,p.isCreative()?40:COOLDOWN);
                }
            }else if(sneakTicks(p)!=0)setSneak(p,0);
        }
        private static final java.util.Map<java.util.UUID,Integer> SNEAK=new java.util.HashMap<>();
        private static int sneakTicks(PlayerEntity p){return SNEAK.getOrDefault(p.getUuid(),0);}
        private static void setSneak(PlayerEntity p,int n){if(n==0)SNEAK.remove(p.getUuid());else SNEAK.put(p.getUuid(),n);}
        @Override public void appendTooltip(ItemStack s,TooltipContext c,List<Text> t,TooltipType type){super.appendTooltip(s,c,t,type);tip(t,"helm_of_darkness.desc");t.add(Text.translatable("item.aetheria.helm_of_darkness.use",8,COOLDOWN/20).formatted(Formatting.DARK_PURPLE));}
    }

    /** A presa de Cérbero: carregada na mão secundária, o fogo não te queima, e queimar te deixa mais forte. */
    static final class CerberusFang extends Item {
        CerberusFang(){super(new Item.Settings().fireproof().rarity(Rarity.RARE).maxCount(1));}
        @Override public void inventoryTick(ItemStack stack,World w,Entity e,int slot,boolean selected){
            if(w.isClient||!(e instanceof PlayerEntity p)||p.getOffHandStack()!=stack||p.age%40!=0)return;
            p.addStatusEffect(new StatusEffectInstance(StatusEffects.FIRE_RESISTANCE,80,0,true,false,true));
            if(p.isOnFire()||p.isInLava())p.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH,80,0,true,false,true));
        }
        @Override public void appendTooltip(ItemStack s,TooltipContext c,List<Text> t,TooltipType type){tip(t,"cerberus_fang.desc");}
    }

    /** O remo de Caronte: um golpe pesado; o clique direito lança o Estige para fora, empurrando e deixando lento tudo ao redor. */
    static final class CharonOar extends SwordItem {
        static final int COOLDOWN=120;
        CharonOar(){super(ToolMaterials.DIAMOND,new Item.Settings().fireproof().rarity(Rarity.EPIC).attributeModifiers(SwordItem.createAttributeModifiers(ToolMaterials.DIAMOND,5,-3F)));}
        @Override public TypedActionResult<ItemStack> use(World w,PlayerEntity p,Hand hand){
            var stack=p.getStackInHand(hand);
            if(w.isClient)return TypedActionResult.success(stack);
            var sw=(ServerWorld)w;var sp=(ServerPlayerEntity)p;
            BossEffects.ripple(sw,p.getPos().add(0,.05,0),5.5,BossEffects.TIDE,0,10);
            for(var e:sw.getEntitiesByClass(LivingEntity.class,p.getBoundingBox().expand(5.5,2,5.5),e->AbilityTargets.valid(sp,e)&&e.squaredDistanceTo(p)<5.5*5.5)){
                e.damage(p.getDamageSources().playerAttack(p),6);
                Vec3d d=e.getPos().subtract(p.getPos()).multiply(1,0,1);if(d.lengthSquared()>1e-4){d=d.normalize().multiply(1.3);e.addVelocity(d.x,.35,d.z);e.velocityModified=true;}
                e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS,60,1),p);
            }
            w.playSound(null,p.getBlockPos(),SoundEvents.ENTITY_PLAYER_SPLASH_HIGH_SPEED,SoundCategory.PLAYERS,1,.6F);
            p.getItemCooldownManager().set(this,p.isCreative()?10:COOLDOWN);stack.damage(2,p,LivingEntity.getSlotForHand(hand));
            return TypedActionResult.consume(stack);
        }
        @Override public void appendTooltip(ItemStack s,TooltipContext c,List<Text> t,TooltipType type){super.appendTooltip(s,c,t,type);tip(t,"charon_oar.desc");t.add(Text.translatable("item.aetheria.charon_oar.use",COOLDOWN/20).formatted(Formatting.DARK_AQUA));}
    }

    /** A presa da Matriarca transformada em adaga: rápida, e todo golpe envenena. */
    static final class VenomDagger extends SwordItem {
        VenomDagger(){super(ToolMaterials.IRON,new Item.Settings().rarity(Rarity.RARE).attributeModifiers(SwordItem.createAttributeModifiers(ToolMaterials.IRON,1,-1.6F)));}
        @Override public boolean postHit(ItemStack s,LivingEntity target,LivingEntity attacker){if(!attacker.getWorld().isClient)target.addStatusEffect(new StatusEffectInstance(StatusEffects.POISON,60,0),attacker);return super.postHit(s,target,attacker);}
        @Override public void appendTooltip(ItemStack s,TooltipContext c,List<Text> t,TooltipType type){super.appendTooltip(s,c,t,type);tip(t,"venom_dagger.desc");}
    }

    /** A lanterna do cavaleiro sem cabeça: na mão secundária, deixa você enxergar no escuro. */
    static final class HauntedLantern extends Item {
        HauntedLantern(){super(new Item.Settings().rarity(Rarity.RARE).maxCount(1));}
        @Override public void inventoryTick(ItemStack stack,World w,Entity e,int slot,boolean selected){
            if(w.isClient||!(e instanceof PlayerEntity p)||p.getOffHandStack()!=stack&&p.getMainHandStack()!=stack||p.age%40!=0)return;
            p.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION,260,0,true,false,true));
        }
        @Override public void appendTooltip(ItemStack s,TooltipContext c,List<Text> t,TooltipType type){tip(t,"haunted_lantern.desc");}
    }
    /** O ferrão do Rei Escorpião: o clique direito açoita com veneno o primeiro inimigo à frente (8 blocos). */
    static final class RoyalStinger extends Item {
        static final int COOLDOWN=60;
        RoyalStinger(){super(new Item.Settings().rarity(Rarity.RARE).maxDamage(250));}
        @Override public TypedActionResult<ItemStack> use(World w,PlayerEntity p,Hand hand){
            var stack=p.getStackInHand(hand);
            if(w.isClient)return TypedActionResult.success(stack);
            var sw=(ServerWorld)w;var sp=(ServerPlayerEntity)p;
            Vec3d eye=p.getEyePos(),look=p.getRotationVec(1);LivingEntity best=null;double bestD=9;
            for(var e:sw.getEntitiesByClass(LivingEntity.class,p.getBoundingBox().expand(8),e->AbilityTargets.valid(sp,e)&&p.canSee(e))){
                Vec3d to=e.getBoundingBox().getCenter().subtract(eye);double d=to.length();if(d>8||d<.1||to.normalize().dotProduct(look)<.94)continue;if(d<bestD){bestD=d;best=e;}
            }
            Vec3d end=best!=null?best.getBoundingBox().getCenter():eye.add(look.multiply(8));
            for(double k=0;k<1;k+=.08){Vec3d at=eye.lerp(end,k);sw.spawnParticles(ParticleTypes.ITEM_SLIME,at.x,at.y-.2,at.z,1,0,0,0,0);}
            if(best!=null){best.damage(p.getDamageSources().playerAttack(p),4);best.addStatusEffect(new StatusEffectInstance(StatusEffects.POISON,80,1),p);}
            w.playSound(null,p.getBlockPos(),SoundEvents.ENTITY_BEE_STING,SoundCategory.PLAYERS,1,.6F);
            p.getItemCooldownManager().set(this,p.isCreative()?10:COOLDOWN);stack.damage(1,p,LivingEntity.getSlotForHand(hand));
            return TypedActionResult.consume(stack);
        }
        @Override public void appendTooltip(ItemStack s,TooltipContext c,List<Text> t,TooltipType type){tip(t,"royal_stinger.desc",COOLDOWN/20);}
    }
    /** O raio de Zeus: o clique direito o arremessa ao longo de uma faixa; o que estiver nela é atingido, e o céu responde no final. */
    static final class Thunderbolt extends Item {
        static final int COOLDOWN=200;
        Thunderbolt(){super(new Item.Settings().fireproof().rarity(Rarity.EPIC).maxDamage(300));}
        @Override public TypedActionResult<ItemStack> use(World w,PlayerEntity p,Hand hand){
            var stack=p.getStackInHand(hand);
            if(w.isClient)return TypedActionResult.success(stack);
            var sw=(ServerWorld)w;var sp=(ServerPlayerEntity)p;
            Vec3d dir=new Vec3d(p.getRotationVec(1).x,0,p.getRotationVec(1).z);if(dir.lengthSquared()<1e-4)return TypedActionResult.fail(stack);dir=dir.normalize();
            Vec3d a=p.getPos().add(dir),b=p.getPos().add(dir.multiply(16));
            var hit=sw.raycast(new net.minecraft.world.RaycastContext(p.getEyePos(),p.getEyePos().add(dir.multiply(16)),net.minecraft.world.RaycastContext.ShapeType.COLLIDER,net.minecraft.world.RaycastContext.FluidHandling.NONE,p));
            if(hit.getType()!=net.minecraft.util.hit.HitResult.Type.MISS)b=new Vec3d(hit.getPos().x,p.getY(),hit.getPos().z);
            final Vec3d s0=a,s1=b;
            BossEffects.laser(sw,a.add(0,1.2,0),b.add(0,1.2,0),BossEffects.STORM,0);
            for(var e:sw.getEntitiesByClass(LivingEntity.class,new Box(s0,s1).expand(1.5,2,1.5),e->AbilityTargets.valid(sp,e)&&UnderworldBoss.segment(e.getPos(),s0,s1)<1.4)){
                e.damage(p.getDamageSources().playerAttack(p),9);e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS,30,2),p);
            }
            var bolt=EntityType.LIGHTNING_BOLT.create(sw);if(bolt!=null){bolt.refreshPositionAfterTeleport(b.x,b.y,b.z);bolt.setCosmetic(true);sw.spawnEntity(bolt);}
            p.getItemCooldownManager().set(this,p.isCreative()?10:COOLDOWN);stack.damage(3,p,LivingEntity.getSlotForHand(hand));
            return TypedActionResult.consume(stack);
        }
        @Override public void appendTooltip(ItemStack s,TooltipContext c,List<Text> t,TooltipType type){tip(t,"thunderbolt.desc",COOLDOWN/20);}
    }
    /** As sandálias de Hermes: calçadas, dão velocidade e impulso, e nenhuma queda te machuca. */
    static final class HermesSandals extends ArmorItem {
        HermesSandals(){super(HERMES_ARMOR,ArmorItem.Type.BOOTS,new Item.Settings().rarity(Rarity.EPIC).maxDamage(ArmorItem.Type.BOOTS.getMaxDamage(30)));}
        @Override public void inventoryTick(ItemStack stack,World w,Entity e,int slot,boolean selected){
            if(!(e instanceof PlayerEntity p)||p.getEquippedStack(EquipmentSlot.FEET)!=stack)return;
            p.fallDistance=0;
            if(w.isClient||p.age%40!=0)return;
            p.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED,80,0,true,false,true));
            p.addStatusEffect(new StatusEffectInstance(StatusEffects.JUMP_BOOST,80,1,true,false,true));
        }
        @Override public void appendTooltip(ItemStack s,TooltipContext c,List<Text> t,TooltipType type){super.appendTooltip(s,c,t,type);tip(t,"hermes_sandals.desc");}
    }
    /** O coração congelado do wendigo: na mão secundária, você nunca congela e o frio não te deixa lento. */
    static final class FrostHeart extends Item {
        FrostHeart(){super(new Item.Settings().rarity(Rarity.RARE).maxCount(1));}
        @Override public void inventoryTick(ItemStack stack,World w,Entity e,int slot,boolean selected){
            if(w.isClient||!(e instanceof PlayerEntity p)||p.getOffHandStack()!=stack)return;
            p.setFrozenTicks(0);
            if(p.age%40==0&&p.hasStatusEffect(StatusEffects.SLOWNESS))p.removeStatusEffect(StatusEffects.SLOWNESS);
        }
        @Override public void appendTooltip(ItemStack s,TooltipContext c,List<Text> t,TooltipType type){tip(t,"frost_heart.desc");}
    }
    /** A poção da bruxa: bebida, cura todo efeito ruim e recupera um pouco de vida. */
    static final class HagBrew extends Item {
        HagBrew(){super(new Item.Settings().rarity(Rarity.UNCOMMON).maxCount(16).food(new FoodComponent.Builder().nutrition(2).saturationModifier(.2F).alwaysEdible().build()));}
        @Override public ItemStack finishUsing(ItemStack stack,World w,LivingEntity user){
            if(!w.isClient){for(var effect:List.copyOf(user.getStatusEffects()))if(effect.getEffectType().value().getCategory()==net.minecraft.entity.effect.StatusEffectCategory.HARMFUL)user.removeStatusEffect(effect.getEffectType());
                user.heal(6);user.setFrozenTicks(0);user.extinguish();}
            return super.finishUsing(stack,w,user);
        }
        @Override public UseAction getUseAction(ItemStack s){return UseAction.DRINK;}
        @Override public void appendTooltip(ItemStack s,TooltipContext c,List<Text> t,TooltipType type){tip(t,"hag_brew.desc");}
    }
    /** A foice de Cronos: uma lâmina pesada de ceifar que deixa lento; o clique direito abre ao seu redor uma fenda de tempo parado. */
    static final class CronosScythe extends SwordItem {
        static final int COOLDOWN=300;
        CronosScythe(){super(ToolMaterials.NETHERITE,new Item.Settings().fireproof().rarity(Rarity.EPIC).attributeModifiers(SwordItem.createAttributeModifiers(ToolMaterials.NETHERITE,7,-3F)));}
        @Override public TypedActionResult<ItemStack> use(World w,PlayerEntity p,Hand hand){
            var stack=p.getStackInHand(hand);
            if(w.isClient)return TypedActionResult.success(stack);
            var sw=(ServerWorld)w;var sp=(ServerPlayerEntity)p;
            BossEffects.vortex(sw,p.getPos().add(0,.05,0),7,BossEffects.ARCANE,0,30);BossEffects.ripple(sw,p.getPos().add(0,.05,0),7,BossEffects.ARCANE,0,12);
            for(var e:sw.getEntitiesByClass(LivingEntity.class,p.getBoundingBox().expand(7,3,7),e->AbilityTargets.valid(sp,e)&&e.squaredDistanceTo(p)<49)){
                e.damage(p.getDamageSources().playerAttack(p),6);
                e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS,100,3),p);e.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS,100,0),p);
            }
            p.addStatusEffect(new StatusEffectInstance(StatusEffects.HASTE,100,1));p.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED,100,1));
            w.playSound(null,p.getBlockPos(),SoundEvents.BLOCK_BELL_RESONATE,SoundCategory.PLAYERS,1,.6F);
            p.getItemCooldownManager().set(this,p.isCreative()?10:COOLDOWN);stack.damage(2,p,LivingEntity.getSlotForHand(hand));
            return TypedActionResult.consume(stack);
        }
        @Override public boolean postHit(ItemStack s,LivingEntity target,LivingEntity attacker){if(!attacker.getWorld().isClient)target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS,40,1),attacker);return super.postHit(s,target,attacker);}
        @Override public void appendTooltip(ItemStack s,TooltipContext c,List<Text> t,TooltipType type){super.appendTooltip(s,c,t,type);tip(t,"cronos_scythe.desc");t.add(Text.translatable("item.aetheria.cronos_scythe.use",COOLDOWN/20).formatted(Formatting.LIGHT_PURPLE));}
    }

    /**
     * A ampulheta de Cronos: carregada, ela lembra onde você esteve nos últimos cinco segundos (uma marca a cada meio segundo,
     * guardadas num pequeno buffer circular por jogador, não no stack); use-a para voltar à marca mais antiga, com a vida que você tinha
     * naquele momento, se era maior.
     */
    static final class Hourglass extends Item {
        static final int COOLDOWN=1200,MARKS=10;
        record Mark(RegistryKey<World> world,Vec3d pos,float health,int age){}
        static final java.util.Map<java.util.UUID,java.util.ArrayDeque<Mark>> TRAIL=new java.util.HashMap<>();
        Hourglass(){super(new Item.Settings().fireproof().rarity(Rarity.EPIC).maxCount(1));}
        @Override public void inventoryTick(ItemStack stack,World w,Entity e,int slot,boolean selected){
            if(w.isClient||!(e instanceof ServerPlayerEntity p)||p.age%10!=0)return;
            var trail=TRAIL.computeIfAbsent(p.getUuid(),k->new java.util.ArrayDeque<>());
            if(!trail.isEmpty()&&trail.peekLast().age()==p.age)return; // duas ampulhetas: só uma marca
            trail.addLast(new Mark(w.getRegistryKey(),p.getPos(),p.getHealth(),p.age));
            while(trail.size()>MARKS)trail.removeFirst();
        }
        @Override public TypedActionResult<ItemStack> use(World w,PlayerEntity p,Hand hand){
            var stack=p.getStackInHand(hand);
            if(w.isClient)return TypedActionResult.success(stack);
            var sp=(ServerPlayerEntity)p;var trail=TRAIL.get(p.getUuid());
            Mark back=trail==null?null:trail.stream().filter(m->m.world()==w.getRegistryKey()).findFirst().orElse(null);
            if(back==null){sp.sendMessage(Text.translatable("item.aetheria.cronos_hourglass.empty").formatted(Formatting.GRAY),true);return TypedActionResult.fail(stack);}
            var sw=(ServerWorld)w;
            sw.spawnParticles(ParticleTypes.REVERSE_PORTAL,p.getX(),p.getY()+1,p.getZ(),40,.3,.8,.3,.05);
            sp.requestTeleport(back.pos().x,back.pos().y,back.pos().z);p.fallDistance=0;
            if(back.health()>p.getHealth())p.setHealth(Math.min(p.getMaxHealth(),back.health()));
            sw.spawnParticles(ParticleTypes.REVERSE_PORTAL,back.pos().x,back.pos().y+1,back.pos().z,40,.3,.8,.3,.05);
            w.playSound(null,p.getBlockPos(),SoundEvents.BLOCK_BELL_USE,SoundCategory.PLAYERS,1,1.6F);
            trail.clear();p.getItemCooldownManager().set(this,p.isCreative()?20:COOLDOWN);
            return TypedActionResult.consume(stack);
        }
        @Override public void appendTooltip(ItemStack s,TooltipContext c,List<Text> t,TooltipType type){tip(t,"cronos_hourglass.desc",COOLDOWN/20);}
    }

    /** A cabeça da Medusa: clique direito, e o que estiver à frente e cruzar o olhar dela vira pedra por um tempo. */
    static final class MedusaHead extends Item {
        static final int COOLDOWN=400;
        MedusaHead(){super(new Item.Settings().rarity(Rarity.EPIC).maxCount(1));}
        @Override public TypedActionResult<ItemStack> use(World w,PlayerEntity p,Hand hand){
            var stack=p.getStackInHand(hand);
            if(w.isClient)return TypedActionResult.success(stack);
            var sw=(ServerWorld)w;var sp=(ServerPlayerEntity)p;Vec3d look=p.getRotationVec(1),eye=p.getEyePos();
            var stone=new net.minecraft.particle.BlockStateParticleEffect(ParticleTypes.BLOCK,net.minecraft.block.Blocks.STONE.getDefaultState());
            int n=0;
            for(var e:sw.getEntitiesByClass(LivingEntity.class,p.getBoundingBox().expand(12),e->AbilityTargets.valid(sp,e)&&p.canSee(e))){
                Vec3d to=e.getBoundingBox().getCenter().subtract(eye);double d=to.length();if(d>12||d<.1||to.normalize().dotProduct(look)<.8)continue;
                e.damage(p.getDamageSources().indirectMagic(p,p),4);
                e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS,100,5),p);e.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS,100,1),p);
                if(e instanceof MobEntity m)m.getNavigation().stop();
                sw.spawnParticles(stone,e.getX(),e.getY()+e.getHeight()/2,e.getZ(),24,e.getWidth()/2,e.getHeight()/3,e.getWidth()/2,.1);n++;
            }
            for(double k=1;k<10;k+=1.5){Vec3d at=eye.add(look.multiply(k));sw.spawnParticles(ParticleTypes.GLOW,at.x,at.y,at.z,1,.2,.2,.2,0);}
            w.playSound(null,p.getBlockPos(),SoundEvents.ENTITY_CAT_HISS,SoundCategory.PLAYERS,1,.6F);
            if(n>0)w.playSound(null,p.getBlockPos(),SoundEvents.BLOCK_STONE_PLACE,SoundCategory.PLAYERS,1,.6F);
            p.getItemCooldownManager().set(this,p.isCreative()?10:COOLDOWN);
            return TypedActionResult.consume(stack);
        }
        @Override public void appendTooltip(ItemStack s,TooltipContext c,List<Text> t,TooltipType type){tip(t,"medusa_head.desc",COOLDOWN/20);}
    }
    private UnderworldContent(){}
}

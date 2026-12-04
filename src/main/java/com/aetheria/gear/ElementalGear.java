package com.aetheria.gear;

import com.aetheria.Aetheria;
import com.aetheria.accessory.Accessories;
import com.aetheria.accessory.AccessoryItem;
import com.aetheria.character.AbilityFx;
import com.aetheria.character.ClassCombat;
import com.aetheria.registry.ModSounds;
import com.aetheria.resources.CostType;
import com.aetheria.resources.ResourceService;
import com.aetheria.util.AbilityMath;
import com.aetheria.util.AbilityTargets;
import com.aetheria.util.ComboRules;
import com.aetheria.util.ElementalGearRules;
import com.aetheria.worldevents.WorldEvents;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.component.type.AttributeModifierSlot;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.SwordItem;
import net.minecraft.item.ToolMaterials;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.Rarity;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The elemental equipment: four essences (left by the elemental champions, sealed rifts and Orun's caravan), four
 * weapons forged from them, and the sum of what rings, the Mask of Convergence, weapons and inscriptions add to the
 * abilities of an element. The rings and the mask themselves are accessories (accessory/Accessories); the four
 * inscriptions are data (data/aetheria/enchantment).
 *
 * <p>Each weapon strikes with a passive of its element and has an active on the use button, paid in vigor (mana for
 * the staff) and on a cooldown of its own. Actives only ever touch what class abilities may touch: never pets,
 * townsfolk or clanmates (com.aetheria.util.AbilityTargets).</p>
 */
public final class ElementalGear {
    public static final int EARTH=0xD9A45B,FIRE=0xFF7A2E,WATER=0x3F9BFF,AIR=0xBFF5E0;
    /** Essence item per element ("earth", "fire", "water", "air"); filled by {@link #init()}. */
    public static final Map<String,Item> ESSENCES=new LinkedHashMap<>();
    /** Weapon per element. */
    public static final Map<String,ElementalWeapon> WEAPONS=new LinkedHashMap<>();
    /** Reusable elemental catalyst given by Iara for elem_05_convergencia so all 21 classes can trigger reactions solo. */
    public static Item CONVERGENCE_VIAL;
    private static final java.util.Set<java.util.UUID> INSCRIPTION_LOCK=new java.util.HashSet<>();

    public static Item essence(String element){return ESSENCES.get(element);}

    // ---------------------------------------------------------------- what equipment adds to an element
    public static int inscription(ItemStack stack,String id){
        if(stack.isEmpty())return 0;
        for(var entry:stack.getEnchantments().getEnchantmentEntries())if(entry.getKey().matchesId(Identifier.of(Aetheria.MOD_ID,id)))return entry.getIntValue();
        return 0;
    }
    /** The multiplier a player's equipment gives to abilities of {@code element}: 1 with nothing elemental worn, capped safely. */
    public static double power(ServerPlayerEntity p,String element){
        if(element==null||element.isEmpty())return 1;
        List<String> rings=null;boolean mask=false;
        double infusionBonus=0;
        for(int i=0;i<Accessories.RINGS;i++){
            var rs=Accessories.stack(p,i);
            if(rs.getItem() instanceof AccessoryItem ring&&!ring.mask()&&ElementalGearRules.RING_ELEMENT.containsKey(ring.power())){
                if(rings==null)rings=new ArrayList<>(4);
                rings.add(ring.power());
                String rEl=ElementalGearRules.RING_ELEMENT.get(ring.power());
                if(element.equals(rEl)||ElementalGearRules.kin(rEl,element)){
                    infusionBonus+=ElementalInfusion.accessoryAbilityBonus(ElementalInfusion.level(rs));
                }
            }
        }
        var ms=Accessories.stack(p,Accessories.MASK);
        if(ms.getItem() instanceof AccessoryItem worn&&worn.mask()&&worn.power().equals(ElementalGearRules.MASK)){
            mask=true;
            infusionBonus+=ElementalInfusion.accessoryAbilityBonus(ElementalInfusion.level(ms));
        }
        var hand=p.getMainHandStack();String weapon=hand.getItem() instanceof ElementalWeapon w?w.element:null;
        if(weapon!=null&&(weapon.equals(element)||ElementalGearRules.kin(weapon,element))){
            infusionBonus+=ElementalInfusion.weaponAbilityBonus(ElementalInfusion.level(hand));
        }
        String enchant=null;int level=0;
        for(var e:ElementalGearRules.ENCHANT_ELEMENT.entrySet()){
            if(!e.getValue().equals(element))continue;
            // The stride is cut into boots; the other three into the weapon in hand.
            level=inscription(e.getKey().equals("zephyr_stride")?p.getEquippedStack(EquipmentSlot.FEET):hand,e.getKey());
            if(level>0)enchant=e.getValue();
        }
        double base=ElementalGearRules.power(element,rings,mask,weapon,enchant,level);
        return Math.min(ElementalInfusion.GLOBAL_ABILITY_CAP,base+infusionBonus);
    }
    /**
     * Everything outside the caster's class that scales an ability: equipment and the elemental storm over the place
     * where it lands. This is the one call the class combat makes (1 for an ability of no element).
     */
    public static double abilityPower(ServerPlayerEntity p,Vec3d at,String effect){
        String element=AbilityMath.element(effect);
        return element.isEmpty()?1:power(p,element)*WorldEvents.power(p.getServerWorld(),at,element);
    }

    // ---------------------------------------------------------------- items
    private static final class Essence extends Item {
        private final String element;
        Essence(String element){super(new Settings().rarity(Rarity.UNCOMMON));this.element=element;}
        @Override public void appendTooltip(ItemStack s,TooltipContext c,List<Text> t,TooltipType type){
            t.add(Text.translatable("item.aetheria.essence_"+element+".desc").formatted(Formatting.GRAY));
            t.add(Text.translatable("item.aetheria.essence.source").formatted(Formatting.DARK_GRAY));
        }
    }
    private static Vec3d flat(Vec3d v){var h=new Vec3d(v.x,0,v.z);return h.lengthSquared()<1e-6?new Vec3d(0,0,1):h.normalize();}
    private static List<LivingEntity> around(ServerWorld w,ServerPlayerEntity p,Vec3d c,double r){
        return w.getEntitiesByClass(LivingEntity.class,new Box(c,c).expand(r,2.5,r),e->AbilityTargets.valid(p,e)&&Math.hypot(e.getX()-c.x,e.getZ()-c.z)<=r+e.getWidth()*.5);
    }
    private static void strike(ServerPlayerEntity p,LivingEntity e,float amount){e.timeUntilRegen=0;e.damage(p.getDamageSources().playerAttack(p),amount);}
    private static String number(double n){return n==Math.rint(n)?Integer.toString((int)n):String.format(Locale.ROOT,"%.1f",n);}

    /** A weapon of one element: a passive on every blow, an active on the use button. */
    public abstract static class ElementalWeapon extends SwordItem {
        public final String element;final String id;final int cooldown;final double cost;final boolean mana;
        ElementalWeapon(String id,String element,AttributeModifiersComponent attributes,int durability,int cooldown,double cost,boolean mana){
            super(ToolMaterials.DIAMOND,new Settings().maxDamage(durability).rarity(Rarity.RARE).attributeModifiers(attributes));
            this.id=id;this.element=element;this.cooldown=cooldown;this.cost=cost;this.mana=mana;
        }
        abstract void unleash(ServerWorld w,ServerPlayerEntity p,float mult);
        abstract void struck(ServerWorld w,ServerPlayerEntity p,LivingEntity target,float mult);
        @Override public TypedActionResult<ItemStack> use(World world,PlayerEntity player,Hand hand){
            var stack=player.getStackInHand(hand);
            if(world.isClient)return TypedActionResult.success(stack);
            var p=(ServerPlayerEntity)player;
            if(p.getItemCooldownManager().isCoolingDown(this))return TypedActionResult.fail(stack);
            if(!ResourceService.spend(p,mana?CostType.MANA:CostType.VIGOR,cost,world.getTime())){
                p.sendMessage(Text.translatable(mana?"message.aetheria.gear.no_mana":"message.aetheria.gear.no_vigor").formatted(Formatting.RED),true);return TypedActionResult.fail(stack);
            }
            unleash((ServerWorld)world,p,ElementalInfusion.weaponDamageMultiplier(ElementalInfusion.level(stack)));
            p.getItemCooldownManager().set(this,cooldown);
            stack.damage(1,p,hand==Hand.MAIN_HAND?EquipmentSlot.MAINHAND:EquipmentSlot.OFFHAND);
            ResourceService.syncToClient(p);
            return TypedActionResult.consume(stack);
        }
        @Override public boolean postHit(ItemStack stack,LivingEntity target,LivingEntity attacker){
            if(attacker instanceof ServerPlayerEntity p&&p.getWorld() instanceof ServerWorld w&&target.isAlive()){
                float mult=ElementalInfusion.weaponDamageMultiplier(ElementalInfusion.level(stack));
                struck(w,p,target,mult);
                ClassCombat.applyElementalTouch(p,target,element,3.0F*mult);
            }
            return super.postHit(stack,target,attacker);
        }
        @Override public void appendTooltip(ItemStack s,TooltipContext c,List<Text> t,TooltipType type){
            ElementalInfusion.appendTooltip(s,t);
            t.add(Text.translatable("item.aetheria."+id+".passive").formatted(Formatting.GRAY));
            t.add(Text.translatable("item.aetheria."+id+".active").formatted(Formatting.DARK_AQUA));
            t.add(Text.translatable("gear.aetheria.elemental.cost",number(cost),Text.translatable(mana?"hud.aetheria.mana":"hud.aetheria.vigor"),number(cooldown/20.0)).formatted(Formatting.DARK_GRAY));
            t.add(Text.translatable("gear.aetheria.elemental.attuned",Text.translatable("gear.aetheria.element."+element),Math.round(ElementalGearRules.WEAPON*100)).formatted(Formatting.DARK_GRAY));
        }
    }
    /** Tectonic Hammer: slow, heavy; every blow slows and shakes those beside the target; the active is a slam that throws them up. */
    static final class Hammer extends ElementalWeapon {
        Hammer(){super("tectonic_hammer","earth",SwordItem.createAttributeModifiers(ToolMaterials.DIAMOND,6,-3.15F),1400,ElementalGearRules.HAMMER_COOLDOWN,ElementalGearRules.HAMMER_COST,false);}
        @Override void struck(ServerWorld w,ServerPlayerEntity p,LivingEntity target,float mult){
            target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS,40,1));
            for(var e:around(w,p,target.getPos(),2.2))if(e!=target)strike(p,e,ElementalGearRules.HAMMER_TREMOR*mult);
            AbilityFx.ring(w,target.getPos().add(0,.1,0),2.2,EARTH,8);
        }
        @Override void unleash(ServerWorld w,ServerPlayerEntity p,float mult){
            Vec3d dir=flat(p.getRotationVector()),c=p.getPos().add(dir.multiply(2));
            for(var e:around(w,p,c,ElementalGearRules.HAMMER_RADIUS)){
                strike(p,e,ElementalGearRules.HAMMER_SLAM*mult);e.addVelocity(0,.45,0);e.velocityModified=true;e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS,60,1));
                ClassCombat.applyElementalTouch(p,e,"earth",ElementalGearRules.HAMMER_SLAM*mult);
            }
            AbilityFx.fissure(w,p.getPos().add(dir.multiply(.8)),p.getPos().add(dir.multiply(5)),1.3,EARTH,0,5,14);AbilityFx.ring(w,c.add(0,.1,0),ElementalGearRules.HAMMER_RADIUS,EARTH,12);AbilityFx.shake(w,c,12,7,.6F);
            ModSounds.play(w,c,ModSounds.first("earth_fissure","earth_quake"),SoundCategory.PLAYERS,1.1F,.9F);
        }
    }
    /** Ember Catalyst: a light staff whose touch kindles; the active is a dart of fire along the line of sight (never a burning block). */
    static final class Staff extends ElementalWeapon {
        Staff(){super("ember_catalyst","fire",SwordItem.createAttributeModifiers(ToolMaterials.DIAMOND,1,-2.4F),900,ElementalGearRules.STAFF_COOLDOWN,ElementalGearRules.STAFF_COST,true);}
        @Override void struck(ServerWorld w,ServerPlayerEntity p,LivingEntity target,float mult){target.setOnFireFor(4);}
        @Override void unleash(ServerWorld w,ServerPlayerEntity p,float mult){
            Vec3d eye=p.getEyePos(),look=p.getRotationVector(),end=eye.add(look.multiply(ElementalGearRules.STAFF_RANGE));
            var wall=w.raycast(new RaycastContext(eye,end,RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,p));
            Vec3d stop=wall.getType()==HitResult.Type.MISS?end:wall.getPos();
            var hit=ProjectileUtil.raycast(p,eye,stop,new Box(eye,stop).expand(1),e->e instanceof LivingEntity l&&AbilityTargets.valid(p,l),eye.squaredDistanceTo(stop));
            Vec3d at=hit==null?stop:hit.getPos();
            if(hit!=null&&hit.getEntity() instanceof LivingEntity l){
                l.timeUntilRegen=0;l.damage(p.getDamageSources().indirectMagic(p,p),ElementalGearRules.STAFF_BOLT*mult);l.setOnFireFor(5);
                ClassCombat.applyElementalTouch(p,l,"fire",ElementalGearRules.STAFF_BOLT*mult);
            }
            AbilityFx.beam(w,eye.add(look.multiply(.7)).add(0,-.25,0),at,.22,FIRE,false,8);AbilityFx.burst(w,at,1.2,FIRE);
            w.spawnParticles(ParticleTypes.FLAME,at.x,at.y,at.z,12,.25,.25,.25,.04);
            ModSounds.play(w,p.getPos(),ModSounds.first("flame_torrent","fire_burst"),SoundCategory.PLAYERS,.9F,1.2F);
        }
    }
    /** Tide Trident: a long spear; it quenches a burning foe in a burst of steam; the active is a thrust that carries its wielder through a line of foes. */
    static final class Trident extends ElementalWeapon {
        Trident(){super("tide_trident","water",SwordItem.createAttributeModifiers(ToolMaterials.DIAMOND,4,-2.7F)
            .with(EntityAttributes.PLAYER_ENTITY_INTERACTION_RANGE,new EntityAttributeModifier(Identifier.of(Aetheria.MOD_ID,"tide_trident_reach"),1.0,EntityAttributeModifier.Operation.ADD_VALUE),AttributeModifierSlot.MAINHAND),
            1300,ElementalGearRules.TRIDENT_COOLDOWN,ElementalGearRules.TRIDENT_COST,false);}
        @Override void struck(ServerWorld w,ServerPlayerEntity p,LivingEntity target,float mult){
            if(target.isOnFire()){
                target.extinguish();strike(p,target,ElementalGearRules.TRIDENT_STEAM*mult);
                w.spawnParticles(ParticleTypes.CLOUD,target.getX(),target.getBodyY(.6),target.getZ(),14,.3,.4,.3,.04);
                ModSounds.play(w,target.getPos(),ModSounds.first("react_steam","water_splash"),SoundCategory.PLAYERS,.9F,1);
            }else target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS,30,0));
        }
        @Override void unleash(ServerWorld w,ServerPlayerEntity p,float mult){
            boolean wet=p.isTouchingWaterOrRain();Vec3d dir=flat(p.getRotationVector()),a=p.getPos(),b=a.add(dir.multiply(ElementalGearRules.TRIDENT_REACH+(wet?1.5:0)));
            for(var e:w.getEntitiesByClass(LivingEntity.class,new Box(a,b).expand(2,2.5,2),e->AbilityTargets.valid(p,e)&&ElementalGearRules.toSegment(e.getX(),e.getZ(),a.x,a.z,b.x,b.z)<=1.4+e.getWidth()*.5)){
                strike(p,e,(ElementalGearRules.TRIDENT_THRUST+(wet?2:0))*mult);e.addVelocity(dir.x*.8,.25,dir.z*.8);e.velocityModified=true;e.extinguish();e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS,60,0));
                ClassCombat.applyElementalTouch(p,e,"water",ElementalGearRules.TRIDENT_THRUST*mult);
            }
            double speed=wet?1.4:1.0;p.setVelocity(dir.x*speed,p.isOnGround()?.2:p.getVelocity().y,dir.z*speed);p.velocityModified=true;p.fallDistance=0;
            AbilityFx.wave(w,p,p.getPos(),dir.multiply(.6),1.3,WATER,1,10);
            ModSounds.play(w,p.getPos(),ModSounds.first("wave_crash","water_splash"),SoundCategory.PLAYERS,1,1.1F);
        }
    }
    /** Zephyr Blade: a quick blade whose hits quicken its wielder; the active is a gust that throws foes back and its wielder up and forward. */
    static final class Blade extends ElementalWeapon {
        Blade(){super("zephyr_blade","air",SwordItem.createAttributeModifiers(ToolMaterials.DIAMOND,2,-1.9F),1200,ElementalGearRules.BLADE_COOLDOWN,ElementalGearRules.BLADE_COST,false);}
        @Override void struck(ServerWorld w,ServerPlayerEntity p,LivingEntity target,float mult){p.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED,40,0,true,false,true));}
        @Override void unleash(ServerWorld w,ServerPlayerEntity p,float mult){
            Vec3d look=p.getRotationVector(),c=p.getPos();
            for(var e:around(w,p,c,ElementalGearRules.BLADE_RADIUS)){
                strike(p,e,ElementalGearRules.BLADE_GUST*mult);Vec3d out=flat(e.getPos().subtract(c));e.addVelocity(out.x,.35,out.z);e.velocityModified=true;
                ClassCombat.applyElementalTouch(p,e,"air",ElementalGearRules.BLADE_GUST*mult);
            }
            p.setVelocity(look.x*.9,Math.max(.55,look.y*.9+.35),look.z*.9);p.velocityModified=true;p.fallDistance=0;
            p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOW_FALLING,50,0,true,false,true));
            AbilityFx.arc(w,p,flat(look),ElementalGearRules.BLADE_RADIUS,AIR,AbilityFx.ARC_WIND,2,8);AbilityFx.ring(w,c.add(0,.1,0),ElementalGearRules.BLADE_RADIUS,AIR,10);
            ModSounds.play(w,c,ModSounds.first("wind_slice","wind_gust"),SoundCategory.PLAYERS,1,1);
        }
    }

    /**
     * Frasco de Convergência: reusable elemental prism given by Iara when starting {@code elem_05_convergencia}
     * (and craftable), letting any of the 21 classes prime and detonate genuine elemental reactions solo.
     */
    static final class ConvergenceVial extends Item {
        ConvergenceVial(){super(new Settings().maxCount(1).rarity(Rarity.RARE));}
        @Override public TypedActionResult<ItemStack> use(World world,PlayerEntity player,Hand hand){
            var stack=player.getStackInHand(hand);
            if(world.isClient)return TypedActionResult.success(stack);
            var p=(ServerPlayerEntity)player;
            if(p.getItemCooldownManager().isCoolingDown(this))return TypedActionResult.fail(stack);
            ServerWorld w=(ServerWorld)world;
            Vec3d eye=p.getEyePos(),look=p.getRotationVector(),end=eye.add(look.multiply(12));
            var wall=w.raycast(new RaycastContext(eye,end,RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,p));
            Vec3d stop=wall.getType()==HitResult.Type.MISS?end:wall.getPos();
            var hit=ProjectileUtil.raycast(p,eye,stop,new Box(eye,stop).expand(1.2),e->e instanceof LivingEntity l&&AbilityTargets.valid(p,l),eye.squaredDistanceTo(stop));
            LivingEntity target=hit!=null&&hit.getEntity() instanceof LivingEntity l?l:null;
            if(target==null){
                var near=around(w,p,p.getPos().add(flat(look).multiply(3)),4.5);
                if(!near.isEmpty())target=near.getFirst();
            }
            String chosen="water";
            if(target!=null){
                var present=ClassCombat.statesFor(target);
                if(present.contains(ComboRules.State.SOAKED))chosen="fire";
                else if(present.contains(ComboRules.State.BURN))chosen="water";
                else if(present.contains(ComboRules.State.FRACTURED))chosen="fire";
                else if(present.contains(ComboRules.State.WINDSWEPT))chosen="fire";
                else if(present.contains(ComboRules.State.CHILL))chosen="fire";
                else if(present.contains(ComboRules.State.SHOCK))chosen="fire";
                else chosen=ElementalGearRules.ELEMENTS.get(Math.floorMod((int)(w.getTime()/20),ElementalGearRules.ELEMENTS.size()));
            }
            int color=switch(chosen){case "earth"->EARTH;case "fire"->FIRE;case "air"->AIR;default->WATER;};
            Vec3d at=target!=null?target.getBoundingBox().getCenter():stop;
            AbilityFx.beam(w,eye.add(look.multiply(.6)).add(0,-.2,0),at,.18,color,false,8);
            AbilityFx.burst(w,at,1.1,color);
            ModSounds.play(w,p.getPos(),ModSounds.first("arcane_ping","water_splash"),SoundCategory.PLAYERS,.8F,1.25F);
            if(target!=null){
                strike(p,target,2.0F);
                ClassCombat.applyElementalTouch(p,target,chosen,3.5F);
            }
            p.getItemCooldownManager().set(this,30);
            return TypedActionResult.consume(stack);
        }
        @Override public void appendTooltip(ItemStack s,TooltipContext c,List<Text> t,TooltipType type){
            t.add(Text.translatable("item.aetheria.convergence_vial.desc").formatted(Formatting.AQUA));
        }
    }

    /** Runtime combat effects for the 4 elemental inscriptions on melee blows. */
    private static void onInscriptionHit(LivingEntity victim,net.minecraft.entity.damage.DamageSource source,float amount){
        if(amount<=0||!victim.isAlive()||!(source.getAttacker() instanceof ServerPlayerEntity p)||!(victim.getWorld() instanceof ServerWorld w))return;
        if(source.getSource()!=p||!AbilityTargets.valid(p,victim))return;
        if(!INSCRIPTION_LOCK.add(victim.getUuid()))return;
        try{
            var hand=p.getMainHandStack();
            int tec=inscription(hand,"tectonic_edge");
            if(tec>0&&victim.isOnGround()){
                if(tec>=2)victim.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS,30,0));
                AbilityFx.ring(w,victim.getPos().add(0,.08,0),1.4,EARTH,6);
                ClassCombat.applyElementalTouch(p,victim,"earth",2.0F*tec);
            }
            int emb=inscription(hand,"ember_brand");
            if(emb>0&&(victim.isOnFire()||ClassCombat.statesFor(victim).contains(ComboRules.State.BURN))){
                victim.setOnFireFor(2+emb);
                w.spawnParticles(ParticleTypes.FLAME,victim.getX(),victim.getBodyY(.5),victim.getZ(),8,.25,.3,.25,.04);
                ClassCombat.applyElementalTouch(p,victim,"fire",2.5F*emb);
            }
            int und=inscription(hand,"undertow");
            if(und>0){
                if(victim.getMaxHealth()<AbilityMath.BOSS_HEALTH_THRESHOLD){
                    Vec3d pull=p.getPos().subtract(victim.getPos());
                    Vec3d h=new Vec3d(pull.x,0,pull.z);
                    if(h.lengthSquared()>0.25){Vec3d u=h.normalize().multiply(0.16*und);victim.addVelocity(u.x,0.06,u.z);victim.velocityModified=true;}
                }
                w.spawnParticles(ParticleTypes.SPLASH,victim.getX(),victim.getBodyY(.5),victim.getZ(),10,.3,.3,.3,.05);
                ClassCombat.applyElementalTouch(p,victim,"water",2.0F*und);
            }
            int zep=inscription(p.getEquippedStack(EquipmentSlot.FEET),"zephyr_stride");
            if(zep>0&&(p.isSprinting()||!p.isOnGround())){
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED,30,0,true,false,true));
                w.spawnParticles(ParticleTypes.CLOUD,victim.getX(),victim.getBodyY(.5),victim.getZ(),6,.25,.25,.25,.03);
                ClassCombat.applyElementalTouch(p,victim,"air",1.5F*zep);
            }
        }finally{INSCRIPTION_LOCK.remove(victim.getUuid());}
    }

    private static <T extends Item> T register(String id,T item){return Registry.register(Registries.ITEM,Identifier.of(Aetheria.MOD_ID,id),item);}
    public static void init(){
        for(String element:ElementalGearRules.ELEMENTS)ESSENCES.put(element,register("essence_"+element,new Essence(element)));
        WEAPONS.put("earth",register("tectonic_hammer",new Hammer()));
        WEAPONS.put("fire",register("ember_catalyst",new Staff()));
        WEAPONS.put("water",register("tide_trident",new Trident()));
        WEAPONS.put("air",register("zephyr_blade",new Blade()));
        CONVERGENCE_VIAL=register("convergence_vial",new ConvergenceVial());
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity,source,base,taken,blocked)->{if(!blocked)onInscriptionHit(entity,source,taken);});
        ElementalInfusion.init();
        ItemGroupEvents.modifyEntriesEvent(RegistryKey.of(RegistryKeys.ITEM_GROUP,Identifier.of(Aetheria.MOD_ID,"gems"))).register(entries->{
            ESSENCES.values().forEach(entries::add);WEAPONS.values().forEach(entries::add);entries.add(CONVERGENCE_VIAL);});
        // QA and curiosity: what the executing player's equipment and the storm overhead add to each element.
        CommandRegistrationCallback.EVENT.register((dispatcher,registry,environment)->dispatcher.register(CommandManager.literal("aetheria").requires(src->src.hasPermissionLevel(2))
            .then(CommandManager.literal("elemental").executes(c->{
                var p=c.getSource().getPlayerOrThrow();var line=new StringBuilder();
                for(String element:new String[]{"earth","fire","water","air","ice","void"})
                    line.append(element).append('=').append(String.format(Locale.ROOT,"%.2f",power(p,element))).append('x').append(String.format(Locale.ROOT,"%.2f",WorldEvents.power(p.getServerWorld(),p.getPos(),element))).append(' ');
                Aetheria.LOGGER.info("[ElementalGear] report {} (equipment x storm)",line.toString().trim());
                c.getSource().sendFeedback(()->Text.literal(line.toString().trim()),false);return 1;})
                // Everything of this phase in the inventory at once, for trying it out: essences, the four weapons, the rings and the mask.
                .then(CommandManager.literal("kit").executes(c->{
                    var p=c.getSource().getPlayerOrThrow();int given=0;
                    for(var essence:ESSENCES.values()){p.getInventory().offerOrDrop(new ItemStack(essence,8));given++;}
                    for(var weapon:WEAPONS.values()){p.getInventory().offerOrDrop(new ItemStack(weapon));given++;}
                    for(var entry:Accessories.ITEMS.entrySet())if(entry.getKey().endsWith("_ring")||entry.getKey().equals(ElementalGearRules.MASK+"_mask")){p.getInventory().offerOrDrop(new ItemStack(entry.getValue()));given++;}
                    Aetheria.LOGGER.info("[ElementalGear] kit of {} stacks given to {}",given,p.getName().getString());return given;})))));
        Aetheria.LOGGER.info("[ElementalGear] {} essences, {} weapons, 4 rings and the Mask of Convergence",ESSENCES.size(),WEAPONS.size());
    }
    private ElementalGear(){}
}

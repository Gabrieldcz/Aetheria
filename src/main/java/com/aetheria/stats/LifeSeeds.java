package com.aetheria.stats;

import com.aetheria.Aetheria;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.loot.LootPool;
import net.minecraft.loot.condition.RandomChanceLootCondition;
import net.minecraft.loot.entry.ItemEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;
import java.util.Map;

/**
 * Sementes da Vida: encontradas em baús antigos e dadas por gentileza. Cada quatro plantadas no coração concedem mais um coração,
 * até seis corações extras. A contagem sobrevive à morte; o bônus é reaplicado na entrada e no respawn.
 */
public final class LifeSeeds {
    public static final int PER_HEART=4,MAX=24;
    private static final Identifier MODIFIER=Identifier.of(Aetheria.MOD_ID,"life_seeds");
    public static final AttachmentType<Integer> SEEDS=AttachmentRegistry.<Integer>create(Identifier.of(Aetheria.MOD_ID,"life_seeds"),
        b->b.persistent(Codec.INT).copyOnDeath().initializer(()->0));
    /** Chance de uma semente em baús que já guardam tesouro. */
    private static final Map<String,Float> CHESTS=Map.ofEntries(
        Map.entry("chests/simple_dungeon",.08F),Map.entry("chests/abandoned_mineshaft",.06F),Map.entry("chests/desert_pyramid",.1F),
        Map.entry("chests/jungle_temple",.12F),Map.entry("chests/buried_treasure",.2F),Map.entry("chests/shipwreck_treasure",.1F),
        Map.entry("chests/ruined_portal",.06F),Map.entry("chests/pillager_outpost",.08F),Map.entry("chests/woodland_mansion",.15F),
        Map.entry("chests/stronghold_corridor",.08F),Map.entry("chests/ancient_city",.12F),Map.entry("chests/igloo_chest",.15F),
        Map.entry("chests/bastion_treasure",.15F),Map.entry("chests/end_city_treasure",.12F),Map.entry("chests/trail_ruins_reward",.1F));

    public static int count(ServerPlayerEntity p){return p.getAttachedOrCreate(SEEDS);}
    public static int hearts(int seeds){return Math.min(seeds,MAX)/PER_HEART;}

    public static void apply(ServerPlayerEntity p){
        var attribute=p.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH);
        if(attribute==null)return;
        attribute.removeModifier(MODIFIER);
        int hearts=hearts(count(p));
        if(hearts>0)attribute.addPersistentModifier(new EntityAttributeModifier(MODIFIER,hearts*2,EntityAttributeModifier.Operation.ADD_VALUE));
    }

    public static TypedActionResult<ItemStack> use(World world,net.minecraft.entity.player.PlayerEntity user,Hand hand){
        var stack=user.getStackInHand(hand);
        if(!(user instanceof ServerPlayerEntity p))return TypedActionResult.success(stack,true);
        int seeds=count(p);
        if(seeds>=MAX){p.sendMessage(Text.translatable("message.aetheria.life_seed.full").formatted(Formatting.GRAY),true);return TypedActionResult.fail(stack);}
        p.setAttached(SEEDS,++seeds);
        if(!p.isCreative())stack.decrement(1);
        apply(p);
        if(seeds%PER_HEART==0){
            p.heal(2);
            com.aetheria.registry.ModSounds.song(p,"heart");
            p.sendMessage(Text.translatable("message.aetheria.life_seed.heart",10+hearts(seeds)).formatted(Formatting.LIGHT_PURPLE),false);
        }else{
            com.aetheria.registry.ModSounds.play(p.getServerWorld(),p.getPos(),"heal_sparkle",SoundCategory.PLAYERS,.8F,1.2F);
            p.sendMessage(Text.translatable("message.aetheria.life_seed.rooted",seeds%PER_HEART,PER_HEART).formatted(Formatting.GREEN),true);
        }
        return TypedActionResult.consume(stack);
    }

    public static void init(Item seed){
        ServerPlayConnectionEvents.JOIN.register((handler,sender,server)->apply(handler.player));
        ServerPlayerEvents.AFTER_RESPAWN.register((old,fresh,alive)->apply(fresh));
        LootTableEvents.MODIFY.register((key,builder,source,registries)->{
            var id=key.getValue();
            if(!source.isBuiltin()||!id.getNamespace().equals("minecraft"))return;
            Float chance=CHESTS.get(id.getPath());
            if(chance==null)return;
            builder.pool(LootPool.builder().conditionally(RandomChanceLootCondition.builder(chance)).with(ItemEntry.builder(seed)));
        });
    }

    private LifeSeeds(){}
}

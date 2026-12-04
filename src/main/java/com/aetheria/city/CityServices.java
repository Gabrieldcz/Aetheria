package com.aetheria.city;

import com.aetheria.Aetheria;
import com.aetheria.city.CityReputation.Rank;
import com.aetheria.resources.ResourceService;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.entity.effect.StatusEffectCategory;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.Rarity;

import java.util.List;
import java.util.function.BiPredicate;

/**
 * Serviços urbanos de NPCs em todas as cidades:
 * - Descanso com o estalajadeiro: HP/Mana/Vigor cheios, purificação e 15 minutos de "Bem Descansado" (+10% de regen de Mana/Vigor e +10% de XP).
 * - Reparo com o ferreiro: repara o item na mão por uma taxa em esmeraldas proporcional ao dano e à raridade, sem a penalidade de XP da bigorna.
 * - Gancho opcional de infusão elemental do ferreiro (ligado na Fase 6).
 */
public final class CityServices {
    public static final String INNKEEPER_SHOP = "service_inn";
    public static final String BLACKSMITH_SHOP = "service_smith";
    public static final int INN_BASE_COST = 3;
    public static final long WELL_RESTED_TICKS = 18_000L; // 15 minutos
    public static final double WELL_RESTED_REGEN_MULTIPLIER = 1.10;
    public static final double WELL_RESTED_XP_MULTIPLIER = 1.10;

    public record RestData(long untilTick) {
        public static final Codec<RestData> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.LONG.optionalFieldOf("untilTick", 0L).forGetter(RestData::untilTick)
        ).apply(i, RestData::new));
    }

    private static final AttachmentType<RestData> REST = AttachmentRegistry.create(
            Identifier.of(Aetheria.MOD_ID, "well_rested"),
            b -> b.persistent(RestData.CODEC).copyOnDeath().initializer(() -> new RestData(0L))
    );

    /** Gancho para a ElementalInfusion da Fase 6 no ferreiro da cidade. */
    private static volatile BiPredicate<ServerPlayerEntity, String> infusionHandler;

    public static void setInfusionHandler(BiPredicate<ServerPlayerEntity, String> handler) {
        infusionHandler = handler;
    }

    public static boolean hasInfusionHandler() {
        return infusionHandler != null;
    }

    public static boolean tryInfuse(ServerPlayerEntity player, String cityId) {
        var h = infusionHandler;
        return h != null && h.test(player, cityId);
    }

    public static void init() {
        // Attachment registrado estaticamente.
    }

    /** Verdadeiro enquanto o buff "Bem Descansado" da estalagem estiver ativo no jogador. */
    public static boolean isWellRested(ServerPlayerEntity player) {
        if (player == null) return false;
        long until = player.getAttachedOrCreate(REST).untilTick();
        return until > player.getServerWorld().getTime();
    }

    public static double regenMultiplier(ServerPlayerEntity player) {
        return isWellRested(player) ? WELL_RESTED_REGEN_MULTIPLIER : 1.0;
    }

    public static int applyXpBonus(ServerPlayerEntity player, int baseXp) {
        if (baseXp <= 0 || !isWellRested(player)) return baseXp;
        return (int) Math.round(baseXp * WELL_RESTED_XP_MULTIPLIER);
    }

    // ---------------------------------------------------------------- fórmulas puras de taxa

    /** Custo do descanso na estalagem: grátis para o Campeão da Cidade ou no modo Criativo; senão, a taxa base com desconto. */
    public static int innCost(Rank rank, boolean creative) {
        if (creative || rank == Rank.CHAMPION) return 0;
        return CityReputation.discountPrice(INN_BASE_COST, rank);
    }

    /**
     * Taxa pura de reparo do ferreiro, proporcional à fração de durabilidade perdida e ao nível de raridade (0=comum..3=épico),
     * com desconto pela reputação na cidade, nunca passando de 32 esmeraldas.
     */
    public static int repairCost(int damage, int maxDamage, int rarityTier, Rank rank, boolean creative) {
        if (damage <= 0 || maxDamage <= 0) return 0;
        if (creative) return 0;
        double fraction = Math.min(1.0, damage / (double) maxDamage);
        int rarityBase = switch (Math.clamp(rarityTier, 0, 3)) {
            case 3 -> 14;
            case 2 -> 9;
            case 1 -> 5;
            default -> 3;
        };
        int raw = Math.max(1, (int) Math.ceil(rarityBase * (0.35 + 0.65 * fraction)));
        return Math.min(32, CityReputation.discountPrice(raw, rank));
    }

    public static int repairCost(ItemStack stack, Rank rank, boolean creative) {
        if (stack.isEmpty() || !stack.isDamageable() || !stack.isDamaged()) return 0;
        Rarity r = stack.getRarity();
        int tier = switch (r) {
            case EPIC -> 3;
            case RARE -> 2;
            case UNCOMMON -> 1;
            default -> 0;
        };
        return repairCost(stack.getDamage(), stack.getMaxDamage(), tier, rank, creative);
    }

    // ---------------------------------------------------------------- ações

    public static boolean rest(ServerPlayerEntity player, String cityId) {
        ServerWorld world = player.getServerWorld();
        Rank rank = CityReputation.rank(world, cityId, player.getUuid());
        int cost = innCost(rank, player.isCreative());
        if (cost > 0 && !spendEmeralds(player, cost)) {
            player.sendMessage(Text.translatable("message.aetheria.service.no_emeralds", cost).formatted(Formatting.RED), true);
            return false;
        }
        player.setHealth(player.getMaxHealth());
        player.getHungerManager().setFoodLevel(Math.max(player.getHungerManager().getFoodLevel(), 20));
        player.getHungerManager().setSaturationLevel(Math.max(player.getHungerManager().getSaturationLevel(), 10.0F));
        for (var effect : List.copyOf(player.getStatusEffects())) {
            if (effect.getEffectType().value().getCategory() == StatusEffectCategory.HARMFUL) {
                player.removeStatusEffect(effect.getEffectType());
            }
        }
        player.extinguish();
        player.setFrozenTicks(0);
        ResourceService.refill(player);
        ResourceService.syncToClient(player);
        player.setAttached(REST, new RestData(world.getTime() + WELL_RESTED_TICKS));
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 120, 0, true, false, true));
        world.playSound(null, player.getBlockPos(), SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.PLAYERS, 0.9F, 1.1F);
        world.spawnParticles(ParticleTypes.HAPPY_VILLAGER, player.getX(), player.getY() + 1.0, player.getZ(), 14, 0.5, 0.7, 0.5, 0.02);
        player.sendMessage(Text.translatable("message.aetheria.service.well_rested").formatted(Formatting.GREEN), false);
        Aetheria.LOGGER.info("[CityServices] rest player={} city={} cost={}", player.getName().getString(), cityId, cost);
        return true;
    }

    public static boolean repairHeld(ServerPlayerEntity player, String cityId) {
        ItemStack held = player.getMainHandStack();
        if (held.isEmpty() || !held.isDamageable()) {
            player.sendMessage(Text.translatable("message.aetheria.service.not_repairable").formatted(Formatting.RED), true);
            return false;
        }
        if (!held.isDamaged()) {
            player.sendMessage(Text.translatable("message.aetheria.service.already_repaired").formatted(Formatting.GRAY), true);
            return false;
        }
        ServerWorld world = player.getServerWorld();
        Rank rank = CityReputation.rank(world, cityId, player.getUuid());
        int cost = repairCost(held, rank, player.isCreative());
        if (cost > 0 && !spendEmeralds(player, cost)) {
            player.sendMessage(Text.translatable("message.aetheria.service.no_emeralds", cost).formatted(Formatting.RED), true);
            return false;
        }
        held.setDamage(0);
        world.playSound(null, player.getBlockPos(), SoundEvents.BLOCK_ANVIL_USE, SoundCategory.PLAYERS, 0.85F, 1.15F);
        world.spawnParticles(ParticleTypes.WAX_ON, player.getX(), player.getY() + 1.1, player.getZ(), 10, 0.4, 0.4, 0.4, 0.05);
        player.sendMessage(Text.translatable("message.aetheria.service.repaired", held.getName(), cost).formatted(Formatting.GOLD), false);
        Aetheria.LOGGER.info("[CityServices] repair player={} item={} city={} cost={}", player.getName().getString(), held.getItem(), cityId, cost);
        return true;
    }

    public static boolean spendEmeralds(ServerPlayerEntity player, int amount) {
        if (amount <= 0 || player.isCreative()) return true;
        if (player.getInventory().count(Items.EMERALD) < amount) return false;
        int left = amount;
        for (int slot = 0; slot < player.getInventory().size() && left > 0; slot++) {
            ItemStack s = player.getInventory().getStack(slot);
            if (s.isOf(Items.EMERALD)) {
                int take = Math.min(left, s.getCount());
                s.decrement(take);
                left -= take;
            }
        }
        return true;
    }

    private CityServices() {
    }
}

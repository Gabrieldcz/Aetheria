package com.aetheria.gear;

import com.aetheria.Aetheria;
import com.aetheria.accessory.AccessoryItem;
import com.aetheria.character.AbilityFx;
import com.aetheria.city.CityReputation;
import com.aetheria.city.CityServices;
import com.aetheria.quests.QuestService;
import com.aetheria.util.ElementalGearRules;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;

import java.util.List;

/**
 * Infusão de Equipamento Elemental (+1 / +2 / +3):
 * Permite que os jogadores, com o Ferreiro de qualquer cidade (via {@link CityServices#setInfusionHandler}), reforcem armas elementais,
 * anéis elementais e a Máscara da Convergência usando Essências Elementais, gemas de Aetheria, Fragmentos de Eco e esmeraldas.
 * Guardada como um inteiro opcional em {@link DataComponentTypes#CUSTOM_DATA} ({@code aetheria_infusion}), para que itens
 * e saves já existentes continuem 100% compatíveis.
 */
public final class ElementalInfusion {
    public static final int MAX_LEVEL = 3;
    public static final String NBT_KEY = "aetheria_infusion";
    /** Teto global de segurança para o multiplicador elemental total de habilidades (teto base do equipamento 1,40 + margem limitada da infusão). */
    public static final double GLOBAL_ABILITY_CAP = 1.48;

    public record Cost(String element, int nextLevel, int essences, String gemId, int gems, int echoShards, int emeralds) {
    }

    // ---------------------------------------------------------------- regras puras (com teste unitário)

    public static int clampLevel(int level) {
        return Math.clamp(level, 0, MAX_LEVEL);
    }

    /** Multiplicador de dano nas passivas e ativas das armas elementais: +6% / +12% / +18%. */
    public static float weaponDamageMultiplier(int level) {
        return 1.0F + 0.06F * clampLevel(level);
    }

    /** Multiplicador extra de habilidade elemental dado por uma arma elemental infundida: +2% / +4% / +6%. */
    public static double weaponAbilityBonus(int level) {
        return 0.02 * clampLevel(level);
    }

    /** Multiplicador extra de habilidade elemental dado por um anel elemental infundido ou pela Máscara da Convergência: +1,5% / +3% / +4,5%. */
    public static double accessoryAbilityBonus(int level) {
        return 0.015 * clampLevel(level);
    }

    public static String stars(int level) {
        int lv = clampLevel(level);
        return lv <= 0 ? "" : "★".repeat(lv);
    }

    public static String gemIdForElement(String element) {
        if (element == null) return "ruby";
        return switch (element) {
            case "fire", "convergence" -> "ruby";
            case "water" -> "sapphire";
            case "earth", "air" -> "topaz";
            default -> "ruby";
        };
    }

    /** Custo puro de melhoria para avançar de {@code currentLevel} para {@code currentLevel + 1}. */
    public static Cost costFor(String element, int currentLevel, CityReputation.Rank rank, boolean creative) {
        int next = currentLevel + 1;
        if (element == null || element.isEmpty() || next < 1 || next > MAX_LEVEL) return null;
        int essences = next * 2; // 2, 4, 6
        int gems = next;         // 1, 2, 3
        int echoes = next == 1 ? 0 : (next == 2 ? 1 : 2);
        int baseEmeralds = next == 1 ? 4 : (next == 2 ? 8 : 14);
        int emeralds = creative ? 0 : CityReputation.discountPrice(baseEmeralds, rank == null ? CityReputation.Rank.OUTSIDER : rank);
        return new Cost(element, next, essences, gemIdForElement(element), gems, echoes, emeralds);
    }

    // ---------------------------------------------------------------- auxiliares de pilha

    public static int level(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return 0;
        NbtComponent custom = stack.get(DataComponentTypes.CUSTOM_DATA);
        if (custom == null) return 0;
        return clampLevel(custom.copyNbt().getInt(NBT_KEY));
    }

    public static void setLevel(ItemStack stack, int level) {
        if (stack == null || stack.isEmpty()) return;
        int lv = clampLevel(level);
        NbtComponent.set(DataComponentTypes.CUSTOM_DATA, stack, nbt -> {
            if (lv > 0) nbt.putInt(NBT_KEY, lv);
            else nbt.remove(NBT_KEY);
        });
        if (lv > 0) stack.set(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
        else stack.remove(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE);
    }

    /** Devolve a chave do elemento ("earth"/"fire"/"water"/"air"/"convergence") se puder receber infusão; senão, null. */
    public static String elementOf(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        Item item = stack.getItem();
        if (item instanceof ElementalGear.ElementalWeapon w) return w.element;
        if (item instanceof AccessoryItem acc) {
            if (!acc.mask()) return ElementalGearRules.RING_ELEMENT.get(acc.power());
            if (ElementalGearRules.MASK.equals(acc.power())) return ElementalGearRules.MASK;
        }
        return null;
    }

    public static boolean infusible(ItemStack stack) {
        return elementOf(stack) != null;
    }

    public static void appendTooltip(ItemStack stack, List<Text> tooltip) {
        int lv = level(stack);
        if (lv <= 0) return;
        boolean weapon = stack.getItem() instanceof ElementalGear.ElementalWeapon;
        int pct = weapon ? Math.round((weaponDamageMultiplier(lv) - 1.0F) * 100.0F)
                : (int) Math.round(accessoryAbilityBonus(lv) * 100.0);
        tooltip.add(Text.translatable(
                weapon ? "gear.aetheria.infusion.weapon_line" : "gear.aetheria.infusion.accessory_line",
                stars(lv), lv, pct).formatted(Formatting.GOLD));
    }

    // ---------------------------------------------------------------- ação do ferreiro

    private static Item gemItem(String gemId) {
        String id = ("sapphire".equals(gemId) || "topaz".equals(gemId)) ? gemId : "ruby";
        return Registries.ITEM.get(Identifier.of(Aetheria.MOD_ID, id));
    }

    private static Item essenceItem(String element) {
        if ("convergence".equals(element)) return ElementalGear.essence("fire");
        return ElementalGear.essence(element);
    }

    private static int countAnyEssence(ServerPlayerEntity player) {
        int total = 0;
        for (Item ess : ElementalGear.ESSENCES.values()) total += player.getInventory().count(ess);
        return total;
    }

    private static void consumeItem(ServerPlayerEntity player, Item item, int count) {
        int left = count;
        for (int slot = 0; slot < player.getInventory().size() && left > 0; slot++) {
            ItemStack s = player.getInventory().getStack(slot);
            if (s.isOf(item)) {
                int take = Math.min(left, s.getCount());
                s.decrement(take);
                left -= take;
            }
        }
    }

    private static void consumeAnyEssence(ServerPlayerEntity player, int count) {
        int left = count;
        for (Item ess : ElementalGear.ESSENCES.values()) {
            if (left <= 0) break;
            int has = player.getInventory().count(ess);
            int take = Math.min(left, has);
            if (take > 0) {
                consumeItem(player, ess, take);
                left -= take;
            }
        }
    }

    private static int colorForElement(String element) {
        return switch (element) {
            case "earth" -> ElementalGear.EARTH;
            case "fire" -> ElementalGear.FIRE;
            case "water" -> ElementalGear.WATER;
            case "air" -> ElementalGear.AIR;
            default -> 0xFFE8C46A;
        };
    }

    /** Ponto de entrada da infusão no Ferreiro, ligado em {@link CityServices#setInfusionHandler}. */
    public static boolean infuseHeld(ServerPlayerEntity player, String cityId) {
        ItemStack held = player.getMainHandStack();
        String element = elementOf(held);
        if (element == null) {
            player.sendMessage(Text.translatable("message.aetheria.infusion.not_infusible").formatted(Formatting.RED), true);
            return false;
        }
        int cur = level(held);
        if (cur >= MAX_LEVEL) {
            player.sendMessage(Text.translatable("message.aetheria.infusion.max_level", held.getName()).formatted(Formatting.GOLD), true);
            return false;
        }
        ServerWorld world = player.getServerWorld();
        CityReputation.Rank rank = cityId == null || cityId.isEmpty()
                ? CityReputation.Rank.OUTSIDER
                : CityReputation.rank(world, cityId, player.getUuid());
        Cost cost = costFor(element, cur, rank, player.isCreative());
        if (cost == null) return false;

        boolean convergence = "convergence".equals(element);
        Item ess = essenceItem(element);
        Item gem = gemItem(cost.gemId());

        if (!player.isCreative()) {
            int haveEss = convergence ? countAnyEssence(player) : (ess != null ? player.getInventory().count(ess) : 0);
            int haveGem = player.getInventory().count(gem);
            int haveEcho = player.getInventory().count(Items.ECHO_SHARD);
            int haveEm = player.getInventory().count(Items.EMERALD);
            if (haveEss < cost.essences() || haveGem < cost.gems() || haveEcho < cost.echoShards() || haveEm < cost.emeralds()) {
                Text essName = convergence
                        ? Text.translatable("message.aetheria.infusion.any_essence")
                        : (ess != null ? ess.getName() : Text.translatable("message.aetheria.infusion.any_essence"));
                player.sendMessage(Text.translatable("message.aetheria.infusion.missing_materials",
                        cost.essences(), essName, cost.gems(), gem.getName(), cost.echoShards(), cost.emeralds())
                        .formatted(Formatting.RED), false);
                return false;
            }
            if (convergence) consumeAnyEssence(player, cost.essences());
            else if (ess != null) consumeItem(player, ess, cost.essences());
            consumeItem(player, gem, cost.gems());
            if (cost.echoShards() > 0) consumeItem(player, Items.ECHO_SHARD, cost.echoShards());
            if (cost.emeralds() > 0) CityServices.spendEmeralds(player, cost.emeralds());
        }

        setLevel(held, cost.nextLevel());
        QuestService.recordCraft(player, held.getItem(), 1);
        if (cost.nextLevel() >= MAX_LEVEL) {
            com.aetheria.exploration.AetheriaAdvancements.grant(player, "infuse_max");
        }
        world.playSound(null, player.getBlockPos(), SoundEvents.BLOCK_ANVIL_USE, SoundCategory.PLAYERS, 0.9F, 1.15F + 0.08F * cost.nextLevel());
        world.playSound(null, player.getBlockPos(), SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.PLAYERS, 1.0F, 1.1F + 0.1F * cost.nextLevel());
        AbilityFx.burst(world, player.getPos().add(0, 1.1, 0), 1.4, colorForElement(element));
        world.spawnParticles(ParticleTypes.ENCHANT, player.getX(), player.getY() + 1.2, player.getZ(), 24, 0.5, 0.6, 0.5, 0.4);
        player.sendMessage(Text.translatable("message.aetheria.infusion.upgraded",
                held.getName(), stars(cost.nextLevel()), cost.nextLevel()).formatted(Formatting.GOLD), false);
        Aetheria.LOGGER.info("[ElementalInfusion] player={} item={} element={} level=+{} city={}",
                player.getName().getString(), held.getItem(), element, cost.nextLevel(), cityId);
        return true;
    }

    public static void init() {
        CityServices.setInfusionHandler(ElementalInfusion::infuseHeld);
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, env) ->
                dispatcher.register(CommandManager.literal("aetheria")
                        .requires(src -> src.hasPermissionLevel(2))
                        .then(CommandManager.literal("infuse")
                                .executes(c -> infuseHeld(c.getSource().getPlayerOrThrow(), "") ? 1 : 0)
                                .then(CommandManager.argument("level", IntegerArgumentType.integer(0, MAX_LEVEL))
                                        .executes(c -> {
                                            var p = c.getSource().getPlayerOrThrow();
                                            var held = p.getMainHandStack();
                                            if (!infusible(held)) {
                                                p.sendMessage(Text.translatable("message.aetheria.infusion.not_infusible").formatted(Formatting.RED), true);
                                                return 0;
                                            }
                                            int lv = IntegerArgumentType.getInteger(c, "level");
                                            setLevel(held, lv);
                                            p.sendMessage(Text.translatable("message.aetheria.infusion.upgraded",
                                                    held.getName(), stars(lv), lv).formatted(Formatting.GOLD), false);
                                            return 1;
                                        })))));
    }

    private ElementalInfusion() {
    }
}

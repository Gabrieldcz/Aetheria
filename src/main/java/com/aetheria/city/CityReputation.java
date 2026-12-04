package com.aetheria.city;

import com.aetheria.Aetheria;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.command.CommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.UUID;
import java.util.function.BiPredicate;

import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

/**
 * Per-city reputation/gratitude progression built directly on {@link CityWorldState#gratitude}.
 * Grants progressive merchant discounts (0% / 10% / 20% / 30%, min 1 emerald), exclusive shop tiers,
 * free inn stays at Champion rank, and dynamic citizen greetings.
 */
public final class CityReputation {
    public enum Rank {
        OUTSIDER(0, 0, "reputation.aetheria.rank.outsider", Formatting.GRAY),
        FRIEND(25, 10, "reputation.aetheria.rank.friend", Formatting.GREEN),
        PROTECTOR(75, 20, "reputation.aetheria.rank.protector", Formatting.AQUA),
        CHAMPION(150, 30, "reputation.aetheria.rank.champion", Formatting.GOLD);

        public final int threshold;
        public final int discountPercent;
        public final String translationKey;
        public final Formatting color;

        Rank(int threshold, int discountPercent, String translationKey, Formatting color) {
            this.threshold = threshold;
            this.discountPercent = discountPercent;
            this.translationKey = translationKey;
            this.color = color;
        }

        public static Rank of(int points) {
            if (points >= CHAMPION.threshold) return CHAMPION;
            if (points >= PROTECTOR.threshold) return PROTECTOR;
            if (points >= FRIEND.threshold) return FRIEND;
            return OUTSIDER;
        }

        public boolean atLeast(Rank min) {
            return ordinal() >= min.ordinal();
        }
    }

    /** Optional festival hook (set by CityFestivals in Phase 3) granting +15% reputation during festivals. */
    private static volatile BiPredicate<ServerWorld, String> festivalCheck = (w, city) -> false;

    public static void setFestivalCheck(BiPredicate<ServerWorld, String> check) {
        festivalCheck = check != null ? check : (w, city) -> false;
    }

    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, env) ->
                dispatcher.register(literal("aetheria").requires(s -> s.hasPermissionLevel(2))
                        .then(literal("city").then(literal("rep")
                                .then(argument("id", StringArgumentType.word())
                                        .suggests((c, b) -> CommandSource.suggestMatching(CityDiscovery.KNOWN_DESTINATIONS, b))
                                        .then(argument("points", IntegerArgumentType.integer(-500, 1000))
                                                .executes(c -> {
                                                    var p = c.getSource().getPlayerOrThrow();
                                                    String id = StringArgumentType.getString(c, "id");
                                                    int pts = IntegerArgumentType.getInteger(c, "points");
                                                    int total = award(p.getServerWorld(), id, p, pts);
                                                    c.getSource().sendFeedback(() -> Text.translatable("message.aetheria.reputation.status",
                                                            CityDiscovery.displayName(id),
                                                            Text.translatable(Rank.of(total).translationKey),
                                                            total).formatted(Rank.of(total).color), false);
                                                    return total;
                                                })))))));
    }

    /** Pure emerald discount calculator (always >= 1 emerald). */
    public static int discountPrice(int baseEmeralds, Rank rank) {
        if (baseEmeralds <= 1 || rank == null || rank.discountPercent <= 0) return Math.max(1, baseEmeralds);
        int discounted = (int) Math.round(baseEmeralds * (100.0 - rank.discountPercent) / 100.0);
        return Math.max(1, Math.min(64, discounted));
    }

    /** Applies the +15% festival bonus (rounded up, minimum +1 when delta > 0). */
    public static int adjustedGain(int baseDelta, boolean festivalActive) {
        if (baseDelta <= 0 || !festivalActive) return baseDelta;
        return baseDelta + Math.max(1, (int) Math.round(baseDelta * 0.15));
    }

    public static int points(ServerWorld world, String cityId, UUID player) {
        if (world == null || cityId == null || cityId.isBlank() || player == null) return 0;
        return Math.max(0, CityDefense.gratitude(world.getServer().getOverworld(), cityId, player));
    }

    public static Rank rank(ServerWorld world, String cityId, UUID player) {
        return Rank.of(points(world, cityId, player));
    }

    public static int award(ServerWorld world, String cityId, ServerPlayerEntity player, int baseDelta) {
        if (world == null || cityId == null || cityId.isBlank() || player == null || baseDelta == 0) {
            return points(world, cityId, player == null ? null : player.getUuid());
        }
        ServerWorld overworld = world.getServer().getOverworld();
        int before = Math.max(0, CityDefense.gratitude(overworld, cityId, player.getUuid()));
        Rank oldRank = Rank.of(before);
        int delta = adjustedGain(baseDelta, festivalCheck.test(overworld, cityId));
        var state = CityWorldState.get(overworld);
        String key = cityId + "/" + player.getUuid();
        int after = Math.max(0, before + delta);
        state.gratitude.put(key, after);
        state.markDirty();
        Rank newRank = Rank.of(after);
        if (newRank.ordinal() > oldRank.ordinal()) {
            overworld.playSound(null, player.getBlockPos(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.PLAYERS, 0.85F, 1.15F);
            player.sendMessage(Text.translatable("message.aetheria.reputation.rank_up",
                    CityDiscovery.displayName(cityId),
                    Text.translatable(newRank.translationKey).formatted(newRank.color),
                    newRank.discountPercent).formatted(Formatting.GOLD), false);
            Aetheria.LOGGER.info("[Reputation] player={} city={} rank={} points={}", player.getName().getString(), cityId, newRank.name(), after);
        }
        if (newRank == Rank.CHAMPION) {
            com.aetheria.exploration.AetheriaAdvancements.grant(player, "city_champion");
        }
        return after;
    }

    /** Finds the nearest built city within {@code maxDistance} blocks of (x, z), or null. */
    public static String nearestCity(ServerWorld overworld, double x, double z, double maxDistance) {
        String best = null;
        double bestD2 = maxDistance * maxDistance;
        for (CityRegion r : CityWorldState.get(overworld).cities.values()) {
            if (!r.built()) continue;
            double dx = r.x() - x, dz = r.z() - z;
            double d2 = dx * dx + dz * dz;
            if (d2 < bestD2) {
                bestD2 = d2;
                best = r.id();
            }
        }
        return best;
    }

    private CityReputation() {
    }
}

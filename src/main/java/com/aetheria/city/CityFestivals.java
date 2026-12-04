package com.aetheria.city;

import com.aetheria.Aetheria;
import com.aetheria.entity.CitizenEntity;
import com.aetheria.registry.ModSounds;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.command.CommandSource;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;

import java.util.*;

import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

/**
 * Festivais de verdade na praça de todas as cidades construídas, nas noites agendadas de {@link CitizenSchedule#festa(long)}
 * (ticks 12500..19500) ou disparados à mão via {@code /aetheria city festival <id>}.
 * Oferece um clima dourado na praça, fogos de artifício só cosméticos e sem dano, vivas festivos dos moradores,
 * um agrado diário grátis do estalajadeiro e +15% nos ganhos de reputação da cidade via {@link CityReputation}.
 */
public final class CityFestivals {
    public static final long FESTIVAL_START_TOD = 12_500L;
    public static final long FESTIVAL_END_TOD = 19_500L;
    public static final long MANUAL_DURATION_TICKS = 2_400L; // 2 minutos de tempo real

    /** Id da cidade -> tick do overworld até o fim de um festival disparado à mão. */
    private static final Map<String, Long> FORCED_UNTIL = new HashMap<>();
    /** Id da cidade -> id da sessão de anúncio (número do dia ou serial manual negativo). */
    private static final Map<String, Long> ANNOUNCED = new HashMap<>();
    /** "cidade/uuidDoJogador" -> id da sessão de festival em que o jogador pegou o agrado grátis do estalajadeiro. */
    private static final Map<String, Long> TREAT_CLAIMED = new HashMap<>();
    private static long manualSerial = 1L;

    public static void init() {
        CityReputation.setFestivalCheck(CityFestivals::active);
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
            FORCED_UNTIL.clear();
            ANNOUNCED.clear();
            TREAT_CLAIMED.clear();
        });
        ServerTickEvents.END_SERVER_TICK.register(CityFestivals::tick);
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, env) ->
                dispatcher.register(literal("aetheria").requires(s -> s.hasPermissionLevel(2))
                        .then(literal("city").then(literal("festival")
                                .then(argument("id", StringArgumentType.word())
                                        .suggests((c, b) -> CommandSource.suggestMatching(List.of("limiar", "vidral", "forjaluto", "mare_vela", "valcoroa"), b))
                                        .executes(c -> {
                                            ServerWorld w = c.getSource().getServer().getOverworld();
                                            String id = StringArgumentType.getString(c, "id");
                                            if (!startManual(w, id)) {
                                                c.getSource().sendError(Text.translatable("command.aetheria.festival.not_built", id));
                                                return 0;
                                            }
                                            c.getSource().sendFeedback(() -> Text.translatable("command.aetheria.festival.started",
                                                    CityDiscovery.displayName(id)).formatted(Formatting.GOLD), true);
                                            return 1;
                                        })
                                        .then(literal("stop").executes(c -> {
                                            String id = StringArgumentType.getString(c, "id");
                                            stopManual(id);
                                            c.getSource().sendFeedback(() -> Text.translatable("command.aetheria.festival.stopped",
                                                    CityDiscovery.displayName(id)).formatted(Formatting.YELLOW), false);
                                            return 1;
                                        })))))));
    }

    /** Checagem pura de calendário: noite de festival agendada no ciclo de dias do overworld. */
    public static boolean isScheduledFestival(long timeOfDay) {
        long day = Math.floorDiv(timeOfDay, 24_000L);
        long tod = Math.floorMod(timeOfDay, 24_000L);
        return CitizenSchedule.festa(day) && tod >= FESTIVAL_START_TOD && tod < FESTIVAL_END_TOD;
    }

    public static boolean isForced(ServerWorld overworld, String cityId) {
        if (overworld == null || cityId == null) return false;
        Long until = FORCED_UNTIL.get(cityId);
        if (until == null) return false;
        if (overworld.getTime() >= until) {
            FORCED_UNTIL.remove(cityId);
            return false;
        }
        return true;
    }

    public static boolean active(ServerWorld overworld, String cityId) {
        if (overworld == null || cityId == null || cityId.isBlank()) return false;
        return isForced(overworld, cityId) || isScheduledFestival(overworld.getTimeOfDay());
    }

    /** Chave de sessão que identifica de forma única a instância atual do festival (para anúncios e controle do agrado grátis). */
    public static long sessionKey(ServerWorld overworld, String cityId) {
        if (isForced(overworld, cityId)) {
            return -(FORCED_UNTIL.getOrDefault(cityId, 1L) / MANUAL_DURATION_TICKS + 1L);
        }
        return Math.floorDiv(overworld.getTimeOfDay(), 24_000L);
    }

    public static boolean startManual(ServerWorld overworld, String cityId) {
        CityRegion r = CityWorldState.get(overworld).cities.get(cityId);
        if (r == null || !r.built()) return false;
        long serial = ++manualSerial;
        FORCED_UNTIL.put(cityId, overworld.getTime() + MANUAL_DURATION_TICKS);
        ANNOUNCED.remove(cityId);
        // Dá logo um empurrão nas comemorações da praça e acorda os cidadãos próximos rumo à praça.
        announceAndCelebrate(overworld, r, -serial);
        Aetheria.LOGGER.info("[Festivals] manual festival started in {} for {} ticks", cityId, MANUAL_DURATION_TICKS);
        return true;
    }

    public static void stopManual(String cityId) {
        FORCED_UNTIL.remove(cityId);
        ANNOUNCED.remove(cityId);
    }

    public static boolean canClaimTreat(ServerWorld world, String cityId, UUID playerId) {
        ServerWorld overworld = world.getServer().getOverworld();
        if (!active(overworld, cityId)) return false;
        long key = sessionKey(overworld, cityId);
        Long claimed = TREAT_CLAIMED.get(cityId + "/" + playerId);
        return claimed == null || claimed != key;
    }

    /** Dá um ensopado festivo e uma sidra temperada grátis, uma vez por festival, no Estalajadeiro da cidade. */
    public static boolean claimTreat(ServerPlayerEntity player, String cityId) {
        ServerWorld overworld = player.getServer().getOverworld();
        if (!canClaimTreat(overworld, cityId, player.getUuid())) return false;
        TREAT_CLAIMED.put(cityId + "/" + player.getUuid(), sessionKey(overworld, cityId));

        ItemStack stew = new ItemStack(Items.RABBIT_STEW);
        stew.set(DataComponentTypes.CUSTOM_NAME, Text.translatable("item.aetheria.festival_stew", CityDiscovery.displayName(cityId)).formatted(Formatting.GOLD));
        ItemStack cider = new ItemStack(Items.HONEY_BOTTLE);
        cider.set(DataComponentTypes.CUSTOM_NAME, Text.translatable("item.aetheria.festival_cider", CityDiscovery.displayName(cityId)).formatted(Formatting.YELLOW));
        if (!player.giveItemStack(stew)) player.dropItem(stew, false);
        if (!player.giveItemStack(cider)) player.dropItem(cider, false);

        player.addStatusEffect(new StatusEffectInstance(StatusEffects.SATURATION, 40, 0, true, false, true));
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 1200, 0, true, false, true));
        ServerWorld w = player.getServerWorld();
        w.playSound(null, player.getBlockPos(), SoundEvents.ENTITY_PLAYER_BURP, SoundCategory.PLAYERS, 0.7F, 1.1F);
        w.playSound(null, player.getBlockPos(), SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.PLAYERS, 0.9F, 1.25F);
        w.spawnParticles(ParticleTypes.HAPPY_VILLAGER, player.getX(), player.getY() + 1.0, player.getZ(), 14, 0.5, 0.6, 0.5, 0.04);
        player.sendMessage(Text.translatable("message.aetheria.festival.treat_claimed", CityDiscovery.displayName(cityId)).formatted(Formatting.GOLD), false);
        com.aetheria.exploration.AetheriaAdvancements.grant(player, "festival_night");
        Aetheria.LOGGER.info("[Festivals] treat claimed player={} city={}", player.getName().getString(), cityId);
        return true;
    }

    private static void tick(MinecraftServer server) {
        if (server.getTicks() % 20 != 9) return;
        ServerWorld overworld = server.getOverworld();
        long now = overworld.getTime();
        FORCED_UNTIL.entrySet().removeIf(e -> now >= e.getValue());

        for (CityRegion r : CityWorldState.get(overworld).cities.values()) {
            if (!r.built() || !active(overworld, r.id())) continue;
            if (overworld.getClosestPlayer(r.x(), r.y(), r.z(), r.radius() + 32, false) == null) continue;
            long session = sessionKey(overworld, r.id());
            if (!Objects.equals(ANNOUNCED.get(r.id()), session)) {
                announceAndCelebrate(overworld, r, session);
            }
            spawnPlazaAmbience(overworld, r, now);
            if (now % 100 == 9) {
                spawnCosmeticFirework(overworld, r);
            }
            if (now % 140 == 9) {
                cheerCrowd(overworld, r, now);
            }
        }
    }

    private static void announceAndCelebrate(ServerWorld w, CityRegion r, long session) {
        ANNOUNCED.put(r.id(), session);
        for (ServerPlayerEntity p : w.getPlayers(pl -> Math.abs(pl.getX() - r.x()) <= r.radius() + 32 && Math.abs(pl.getZ() - r.z()) <= r.radius() + 32)) {
            p.sendMessage(Text.translatable("message.aetheria.festival.start", CityDiscovery.displayName(r.id())).formatted(Formatting.GOLD), false);
            ModSounds.song(p, "heart");
        }
        spawnCosmeticFirework(w, r);
        spawnCosmeticFirework(w, r);
        // Empurra já os cidadãos da cidade que não são lojistas rumo à praça.
        Box cityBox = new Box(r.x() - r.radius(), r.y() - 10, r.z() - r.radius(), r.x() + r.radius(), r.y() + 32, r.z() + r.radius());
        for (CitizenEntity c : w.getEntitiesByClass(CitizenEntity.class, cityBox, e -> e.isAlive() && e.city().equals(r.id()) && !e.guard() && e.shop() == null && !e.talking())) {
            c.getNavigation().stop();
        }
    }

    /** Faíscas douradas de lanterna e notas musicais em volta da praça central. */
    private static void spawnPlazaAmbience(ServerWorld w, CityRegion r, long now) {
        var rnd = w.random;
        int radius = CapitalCity.ID.equals(r.id()) ? 14 : 9;
        for (int i = 0; i < 6; i++) {
            double angle = rnd.nextDouble() * Math.PI * 2.0;
            double dist = 3.0 + rnd.nextDouble() * radius;
            double px = r.x() + 0.5 + Math.cos(angle) * dist;
            double pz = r.z() + 0.5 + Math.sin(angle) * dist;
            double py = r.y() + 1.5 + rnd.nextDouble() * 4.5;
            w.spawnParticles(i % 2 == 0 ? ParticleTypes.WAX_ON : ParticleTypes.END_ROD, px, py, pz, 1, 0.15, 0.2, 0.15, 0.01);
        }
        if (now % 40 == 9) {
            double angle = (now * 0.17) % (Math.PI * 2.0);
            double px = r.x() + 0.5 + Math.cos(angle) * 5.5;
            double pz = r.z() + 0.5 + Math.sin(angle) * 5.5;
            w.spawnParticles(ParticleTypes.NOTE, px, r.y() + 2.8, pz, 2, 0.5, 0.4, 0.5, 0.5);
            w.playSound(null, BlockPos.ofFloored(px, r.y() + 2, pz), SoundEvents.BLOCK_NOTE_BLOCK_CHIME.value(),
                    SoundCategory.AMBIENT, 0.45F, 0.9F + rnd.nextFloat() * 0.45F);
        }
    }

    /** Explosão de fogos no alto, sobre a praça, feita só de partículas e som e segura (zero dano a entidades). */
    private static void spawnCosmeticFirework(ServerWorld w, CityRegion r) {
        var rnd = w.random;
        double ox = r.x() + 0.5 + (rnd.nextDouble() - 0.5) * 14.0;
        double oz = r.z() + 0.5 + (rnd.nextDouble() - 0.5) * 14.0;
        double topY = r.y() + 14.0 + rnd.nextDouble() * 6.0;
        // Rastro subindo
        for (int step = 0; step < 6; step++) {
            w.spawnParticles(ParticleTypes.FIREWORK, ox, r.y() + 3.0 + step * 1.8, oz, 2, 0.08, 0.15, 0.08, 0.02);
        }
        // Estouro em estrela no ápice
        w.spawnParticles(ParticleTypes.FIREWORK, ox, topY, oz, 32, 0.6, 0.6, 0.6, 0.26);
        w.spawnParticles(ParticleTypes.END_ROD, ox, topY, oz, 14, 0.5, 0.5, 0.5, 0.18);
        w.spawnParticles(ParticleTypes.GLOW, ox, topY, oz, 12, 1.2, 1.0, 1.2, 0.02);
        BlockPos soundPos = BlockPos.ofFloored(ox, topY, oz);
        w.playSound(null, soundPos, SoundEvents.ENTITY_FIREWORK_ROCKET_LAUNCH, SoundCategory.AMBIENT, 0.85F, 1.05F);
        w.playSound(null, soundPos, SoundEvents.ENTITY_FIREWORK_ROCKET_TWINKLE, SoundCategory.AMBIENT, 0.9F, 1.0F + rnd.nextFloat() * 0.2F);
    }

    /** Os moradores da praça acenam e de vez em quando soltam um viva festivo. */
    private static void cheerCrowd(ServerWorld w, CityRegion r, long now) {
        int rad = CapitalCity.ID.equals(r.id()) ? 20 : 14;
        Box plazaBox = new Box(r.x() - rad, r.y() - 2, r.z() - rad, r.x() + rad, r.y() + 8, r.z() + rad);
        var folk = w.getEntitiesByClass(CitizenEntity.class, plazaBox,
                e -> e.isAlive() && e.city().equals(r.id()) && !e.guard() && e.shop() == null && !e.talking());
        if (folk.isEmpty()) return;
        for (int i = 0; i < Math.min(3, folk.size()); i++) {
            CitizenEntity c = folk.get(w.random.nextInt(folk.size()));
            c.swingHand(Hand.MAIN_HAND);
            w.spawnParticles(ParticleTypes.NOTE, c.getX(), c.getY() + 2.2, c.getZ(), 1, 0.1, 0.1, 0.1, 0.4);
        }
        CitizenEntity speaker = folk.get(w.random.nextInt(folk.size()));
        String key = CitizenTalk.festivalCheerKey(now + speaker.getId());
        CityStreetLife.sayText(w, speaker, Text.translatable(key, CityDiscovery.displayName(r.id())), 16, false);
    }

    private CityFestivals() {
    }
}

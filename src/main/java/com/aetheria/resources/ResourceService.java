package com.aetheria.resources;

import com.aetheria.Aetheria;
import com.aetheria.network.ResourcesSyncPayload;
import com.aetheria.stats.StatMath;
import com.aetheria.stats.StatsAttachment;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;

/**
 * Regeneracao e gasto de vigor e mana.
 *
 * <p>Toda validacao acontece no servidor. O cliente so pede; quem decide se ha recurso
 * para pagar e este servico.</p>
 */
public final class ResourceService {

    /** Vigor regenerado por tick apos o periodo de descanso. */
    public static final double VIGOR_REGEN_PER_TICK = 0.25;
    /** Ticks sem usar habilidade antes de o vigor voltar a regenerar. */
    public static final int VIGOR_REGEN_DELAY_TICKS = 30;
    /** Mana regenerada por tick em movimento. */
    public static final double MANA_REGEN_PER_TICK = 0.10;
    /** Mana regenerada por tick parado. */
    public static final double MANA_REGEN_STILL_PER_TICK = 0.15;

    /** Intervalo de sincronizacao do HUD. 5 ticks = 4 vezes por segundo, suficiente e barato. */
    public static final int SYNC_INTERVAL_TICKS = 5;

    public static double maxVigor(ServerPlayerEntity player) {
        return com.aetheria.character.CharacterService.get(player).chosen()?com.aetheria.character.CharacterService.maxVigor(player):StatMath.MAX_VIGOR;
    }

    public static double maxMana(ServerPlayerEntity player) {
        return com.aetheria.character.CharacterService.get(player).chosen()?com.aetheria.character.CharacterService.maxMana(player):StatMath.maxMana(StatsAttachment.get(player).arcane());
    }

    public static boolean canSpend(ServerPlayerEntity player, CostType type, double amount) {
        return canPay(ResourcesAttachment.get(player), type, amount);
    }

    /**
     * Verificacao pura de saldo, sem depender de entidade.
     *
     * <p>Existe para poder testar a regra sem servidor rodando.</p>
     */
    public static boolean canPay(PlayerResources resources, CostType type, double amount) {
        return switch (type) {
            case NONE -> true;
            case VIGOR -> resources.vigor() >= amount;
            case MANA -> resources.mana() >= amount;
        };
    }

    /**
     * Tenta pagar o custo.
     *
     * @return {@code true} se pagou; {@code false} se nao havia recurso (nada e descontado)
     */
    public static boolean spend(ServerPlayerEntity player, CostType type, double amount, long now) {
        if (amount <= 0 || type == CostType.NONE) {
            return true;
        }
        if (!canSpend(player, type, amount)) {
            return false;
        }
        PlayerResources resources = ResourcesAttachment.get(player);
        PlayerResources updated = switch (type) {
            case VIGOR -> resources.withVigor(resources.vigor() - amount, maxVigor(player))
                    .withLastUseTick(now);
            case MANA -> resources.withMana(resources.mana() - amount, maxMana(player));
            case NONE -> resources;
        };
        ResourcesAttachment.set(player, updated);
        return true;
    }

    /** Regeneracao por tick. Chamado para cada jogador online. */
    public static void tickPlayer(ServerPlayerEntity player, long now) {
        PlayerResources resources = ResourcesAttachment.get(player);
        double maxV = maxVigor(player);
        double maxM = maxMana(player);

        double rested = com.aetheria.city.CityServices.regenMultiplier(player);
        double vigor = resources.vigor();
        if (now - resources.lastUseTick() >= VIGOR_REGEN_DELAY_TICKS) {
            vigor += VIGOR_REGEN_PER_TICK * com.aetheria.character.CharacterService.regen(player,false) * rested;
        }

        boolean standingStill = player.getVelocity().horizontalLengthSquared() < 1.0E-4;
        double mana = resources.mana() + (standingStill ? MANA_REGEN_STILL_PER_TICK : MANA_REGEN_PER_TICK) * com.aetheria.character.CharacterService.regen(player,true) * rested
                + com.aetheria.arsenal.ArsenalRules.manaBonus(com.aetheria.arsenal.Arsenal.pieces(player,"weaver"));

        if (vigor > maxV) {
            vigor = maxV;
        }
        if (mana > maxM) {
            mana = maxM;
        }
        // Full and resting: nothing to write.
        if (vigor == resources.vigor() && mana == resources.mana()) {
            return;
        }
        ResourcesAttachment.set(player, new PlayerResources(vigor, mana, resources.lastUseTick()));
    }

    public static void refill(ServerPlayerEntity player) {
        ResourcesAttachment.set(player,
                new PlayerResources(maxVigor(player), maxMana(player), PlayerResources.NO_RECENT_USE));
    }

    public static void init() {
        ResourcesAttachment.init();
        ServerTickEvents.END_SERVER_TICK.register(ResourceService::tickServer);
        Aetheria.LOGGER.info("[Aetheria] Servico de recursos ativo.");
    }

    private static void tickServer(MinecraftServer server) {
        int now = server.getTicks();
        boolean syncTick = now % SYNC_INTERVAL_TICKS == 0;
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            tickPlayer(player, player.getServerWorld().getTime());
            if (syncTick) {
                syncIfChanged(player, now);
            }
        }
    }

    /** O que cada jogador viu por ultimo no HUD; jogador novo (entrada, renascimento) recebe de novo. */
    private static final java.util.Map<ServerPlayerEntity, double[]> SENT = new java.util.WeakHashMap<>();

    /** Envia so quando algo mudou, com um lembrete a cada segundo. */
    private static void syncIfChanged(ServerPlayerEntity player, int now) {
        PlayerResources resources = ResourcesAttachment.get(player);
        double[] values = {resources.vigor(), maxVigor(player), resources.mana(), maxMana(player)};
        double[] last = SENT.get(player);
        if (last != null && now % 20 != 0 && java.util.Arrays.equals(last, values)) {
            return;
        }
        SENT.put(player, values);
        ServerPlayNetworking.send(player, new ResourcesSyncPayload(values[0], values[1], values[2], values[3]));
    }

    /** Envia vigor e mana ao HUD do cliente. */
    public static void syncToClient(ServerPlayerEntity player) {
        PlayerResources resources = ResourcesAttachment.get(player);
        ServerPlayNetworking.send(player, new ResourcesSyncPayload(
                resources.vigor(), maxVigor(player), resources.mana(), maxMana(player)));
    }

    private ResourceService() {
    }
}

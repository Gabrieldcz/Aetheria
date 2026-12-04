package com.aetheria.city;

import com.aetheria.Aetheria;
import com.aetheria.atlantis.AtlantisState;
import com.aetheria.block.CityWaystoneBlock;
import com.aetheria.character.ClassCombat;
import com.aetheria.character.ClassCompanions;
import com.aetheria.city.CityReputation.Rank;
import com.aetheria.dragon.ElementalDragonEntity;
import com.aetheria.network.TravelRequestPayload;
import com.aetheria.network.TravelSyncPayload;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Rede de viagem rápida que liga as cidades descobertas e Atlantis via {@link CityWaystoneBlock}.
 * Garante a descoberta, verifica o bloqueio de combate, cobra passagens em esmeraldas com desconto por reputação e transporta com segurança companheiros/dragões aliados.
 */
public final class CityTravel {
    public static void init() {
        PayloadTypeRegistry.playS2C().register(TravelSyncPayload.ID, TravelSyncPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(TravelRequestPayload.ID, TravelRequestPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(TravelRequestPayload.ID, (payload, ctx) ->
                ctx.server().execute(() -> handleRequest(ctx.player(), payload.destination())));
        CityWaystoneBlock.setTravelOpener(CityTravel::open);
    }

    /** Fórmula pura da passagem: 0 no criativo; senão, 2..12 esmeraldas proporcionais à distância, com desconto pelo posto na origem. */
    public static int fare(int distanceBlocks, Rank originRank, boolean creative) {
        if (creative || distanceBlocks <= 0) return 0;
        int base = Math.clamp(2 + distanceBlocks / 300, 2, 12);
        return CityReputation.discountPrice(base, originRank);
    }

    /** Abre a tela de viagem rápida no cliente com todos os destinos descobertos e construídos. */
    public static void open(ServerPlayerEntity player, String fromCityId) {
        if (player.getServerWorld().getRegistryKey() != World.OVERWORLD) {
            player.sendMessage(Text.translatable("message.aetheria.travel.overworld_only").formatted(Formatting.RED), true);
            return;
        }
        if (!player.isCreative() && ClassCombat.inCombat(player)) {
            player.sendMessage(Text.translatable("message.aetheria.travel.in_combat").formatted(Formatting.RED), true);
            return;
        }
        ServerWorld overworld = player.getServer().getOverworld();
        Rank originRank = CityReputation.rank(overworld, fromCityId, player.getUuid());
        List<TravelSyncPayload.Entry> entries = new ArrayList<>();
        for (String id : CityDiscovery.discovered(player)) {
            BlockPos dest = arrivalPos(overworld, id);
            if (dest == null) continue;
            int dist = (int) Math.round(Math.hypot(dest.getX() - player.getX(), dest.getZ() - player.getZ()));
            boolean here = id.equals(fromCityId);
            int cost = here ? 0 : fare(dist, originRank, player.isCreative());
            Rank destRank = CityReputation.rank(overworld, id, player.getUuid());
            entries.add(new TravelSyncPayload.Entry(id, dist, cost, destRank.ordinal(), here));
        }
        if (ServerPlayNetworking.canSend(player, TravelSyncPayload.ID)) {
            ServerPlayNetworking.send(player, new TravelSyncPayload(fromCityId == null ? "" : fromCityId, entries));
        }
    }

    public static boolean handleRequest(ServerPlayerEntity player, String destinationId) {
        if (!player.isAlive() || player.isSpectator() || player.isRemoved()) return false;
        if (player.getServerWorld().getRegistryKey() != World.OVERWORLD) {
            player.sendMessage(Text.translatable("message.aetheria.travel.overworld_only").formatted(Formatting.RED), true);
            return false;
        }
        if (!player.isCreative() && ClassCombat.inCombat(player)) {
            player.sendMessage(Text.translatable("message.aetheria.travel.in_combat").formatted(Formatting.RED), true);
            return false;
        }
        ServerWorld overworld = player.getServer().getOverworld();
        String originId = CityDiscovery.cityAt(overworld, player.getBlockPos());
        if (originId == null) {
            player.sendMessage(Text.translatable("message.aetheria.travel.need_waystone").formatted(Formatting.RED), true);
            return false;
        }
        if (originId.equals(destinationId)) return false;
        if (!CityDiscovery.hasDiscovered(player, destinationId)) {
            player.sendMessage(Text.translatable("message.aetheria.travel.undiscovered").formatted(Formatting.RED), true);
            return false;
        }
        BlockPos dest = arrivalPos(overworld, destinationId);
        if (dest == null) {
            player.sendMessage(Text.translatable("message.aetheria.travel.unavailable").formatted(Formatting.RED), true);
            return false;
        }
        int dist = (int) Math.round(Math.hypot(dest.getX() - player.getX(), dest.getZ() - player.getZ()));
        Rank originRank = CityReputation.rank(overworld, originId, player.getUuid());
        int cost = fare(dist, originRank, player.isCreative());
        if (cost > 0 && !CityServices.spendEmeralds(player, cost)) {
            player.sendMessage(Text.translatable("message.aetheria.service.no_emeralds", cost).formatted(Formatting.RED), true);
            return false;
        }
        // Efeitos de partida
        overworld.playSound(null, player.getBlockPos(), SoundEvents.ENTITY_ENDERMAN_TELEPORT, SoundCategory.PLAYERS, 0.85F, 1.15F);
        overworld.spawnParticles(ParticleTypes.PORTAL, player.getX(), player.getY() + 1.0, player.getZ(), 28, 0.5, 0.9, 0.5, 0.15);

        // Junta os dragões aliados e pets domados por perto antes de mover o jogador
        Box nearby = player.getBoundingBox().expand(24, 12, 24);
        var dragons = overworld.getEntitiesByClass(ElementalDragonEntity.class, nearby,
                d -> d.isAlive() && d.ally() && player.getUuid().equals(d.owner()) && !d.staying() && !d.hasPassengers());
        var pets = overworld.getEntitiesByClass(TameableEntity.class, nearby,
                t -> t.isAlive() && player.getUuid().equals(t.getOwnerUuid()) && !t.isSitting());
        var companions = overworld.getEntitiesByClass(net.minecraft.entity.mob.MobEntity.class, nearby,
                m -> m.isAlive() && m instanceof ClassCompanions.Companion c && player.getUuid().equals(c.getOwnerUuid()));

        // Carrega o chunk de destino e teleporta com segurança ao lado do waystone
        overworld.getChunk(dest.getX() >> 4, dest.getZ() >> 4);
        player.stopRiding();
        player.teleport(overworld, dest.getX() + 0.5, dest.getY(), dest.getZ() + 0.5, Set.of(), player.getYaw(), 0.0F);
        player.fallDistance = 0.0F;

        // Traz os aliados junto com segurança
        Vec3d base = Vec3d.ofBottomCenter(dest);
        for (var dragon : dragons) {
            Vec3d spot = com.aetheria.util.MobSense.beside(player, dragon, 8);
            Vec3d target = spot != null ? spot : base.add(3, 0, 3);
            dragon.getNavigation().stop();
            dragon.refreshPositionAndAngles(target.x, target.y, target.z, dragon.getYaw(), 0.0F);
            dragon.fallDistance = 0.0F;
        }
        for (var pet : pets) {
            pet.getNavigation().stop();
            pet.refreshPositionAndAngles(base.x + 1.5, base.y, base.z + 1.5, pet.getYaw(), 0.0F);
        }
        for (var comp : companions) {
            comp.getNavigation().stop();
            comp.refreshPositionAndAngles(base.x - 1.5, base.y, base.z + 1.5, comp.getYaw(), 0.0F);
        }

        // Efeitos de chegada
        overworld.playSound(null, dest, SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.PLAYERS, 1.0F, 1.25F);
        overworld.spawnParticles(ParticleTypes.END_ROD, dest.getX() + 0.5, dest.getY() + 1.2, dest.getZ() + 0.5, 32, 0.7, 0.8, 0.7, 0.05);
        player.sendMessage(Text.translatable("message.aetheria.travel.arrived", CityDiscovery.displayName(destinationId)).formatted(Formatting.AQUA), true);
        Aetheria.LOGGER.info("[CityTravel] player={} from={} to={} cost={} allies={}",
                player.getName().getString(), originId, destinationId, cost, dragons.size() + pets.size() + companions.size());
        return true;
    }

    /** Posição segura de chegada logo ao lado do Waystone da cidade de destino (ou da cúpula de Atlantis). */
    public static BlockPos arrivalPos(ServerWorld overworld, String cityId) {
        if ("atlantida".equals(cityId)) {
            AtlantisState st = AtlantisState.get(overworld);
            if (!st.built || st.center == null) return null;
            return new BlockPos(st.center.getX(), st.center.getY() + 1, st.center.getZ() - 18);
        }
        CityRegion r = CityWorldState.get(overworld).cities.get(cityId);
        if (r == null || !r.built()) return null;
        if (CapitalCity.ID.equals(cityId)) {
            return new BlockPos(r.x() - 9, r.y() + 1, r.z() + 15);
        }
        return new BlockPos(r.x() - 8, r.y() + 1, r.z() + 10);
    }

    private CityTravel() {
    }
}

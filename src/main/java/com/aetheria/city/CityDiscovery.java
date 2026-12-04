package com.aetheria.city;

import com.aetheria.Aetheria;
import com.aetheria.atlantis.AtlantisSite;
import com.aetheria.atlantis.AtlantisState;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Registro persistente, por jogador, das cidades e pedras de passagem de Atlântida descobertas.
 * Usado tanto para celebrar a primeira chegada a uma pedra de passagem quanto para liberar a rede de viagem rápida.
 */
public final class CityDiscovery {
    public static final List<String> KNOWN_DESTINATIONS = List.of("limiar", "vidral", "forjaluto", "mare_vela", "valcoroa", "atlantida");

    public record Data(List<String> cities) {
        public static final Codec<Data> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.listOf().optionalFieldOf("cities", List.of()).forGetter(Data::cities)
        ).apply(i, Data::new));

        public Data {
            cities = sanitize(cities);
        }

        public boolean has(String cityId) {
            return cityId != null && cities.contains(cityId);
        }

        public Data with(String cityId) {
            if (cityId == null || cityId.isBlank() || has(cityId)) return this;
            var next = new ArrayList<>(cities);
            next.add(cityId);
            return new Data(next);
        }
    }

    static List<String> sanitize(List<String> raw) {
        if (raw == null || raw.isEmpty()) return List.of();
        Set<String> clean = new LinkedHashSet<>();
        for (String id : raw) {
            if (id != null && !id.isBlank()) clean.add(id);
        }
        return List.copyOf(clean);
    }

    private static final AttachmentType<Data> ATTACHMENT = AttachmentRegistry.create(
            Identifier.of(Aetheria.MOD_ID, "city_discovery"),
            b -> b.persistent(Data.CODEC).copyOnDeath().initializer(() -> new Data(List.of()))
    );

    public static void init() {
        // Attachment registrado estaticamente; mantido como entrada de init explícita por simetria do ciclo de vida.
    }

    public static Data get(ServerPlayerEntity player) {
        return player.getAttachedOrCreate(ATTACHMENT);
    }

    public static boolean hasDiscovered(ServerPlayerEntity player, String cityId) {
        return get(player).has(cityId);
    }

    public static List<String> discovered(ServerPlayerEntity player) {
        return get(player).cities();
    }

    /**
     * Marca um destino como descoberto para o jogador.
     * Devolve true só na primeira vez em que é desbloqueado.
     */
    public static boolean discover(ServerPlayerEntity player, String cityId, boolean announce) {
        if (cityId == null || cityId.isBlank()) return false;
        Data current = get(player);
        if (current.has(cityId)) return false;
        player.setAttached(ATTACHMENT, current.with(cityId));
        com.aetheria.exploration.AetheriaAdvancements.onCityDiscovered(player, cityId);
        if (announce) {
            ServerWorld w = player.getServerWorld();
            w.playSound(null, player.getBlockPos(), SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.PLAYERS, 0.9F, 1.15F);
            w.playSound(null, player.getBlockPos(), SoundEvents.BLOCK_BEACON_POWER_SELECT, SoundCategory.PLAYERS, 0.55F, 1.35F);
            w.spawnParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 1.2, player.getZ(), 24, 0.7, 0.8, 0.7, 0.04);
            player.sendMessage(Text.translatable("message.aetheria.waystone.discovered", displayName(cityId)).formatted(Formatting.AQUA), false);
            Aetheria.LOGGER.info("[CityDiscovery] player={} discovered={}", player.getName().getString(), cityId);
        }
        return true;
    }

    public static Text displayName(String cityId) {
        if ("atlantida".equals(cityId)) return Text.translatable("city.aetheria.atlantida");
        if (KNOWN_DESTINATIONS.contains(cityId)) return Text.translatable("city.aetheria." + cityId);
        return Text.literal(CityStreetLife.cityName(cityId));
    }

    /** Identifica qual cidade (ou Atlântida) contém {@code pos}, ou null se estiver nos ermos. */
    public static String cityAt(ServerWorld world, BlockPos pos) {
        if (world.getRegistryKey() != World.OVERWORLD) return null;
        for (CityRegion r : CityWorldState.get(world).cities.values()) {
            if (r.built() && r.contains(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5)) return r.id();
        }
        AtlantisState atl = AtlantisState.get(world);
        if (atl.built && atl.center != null && AtlantisSite.inside(world, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5)) {
            return "atlantida";
        }
        return null;
    }

    private CityDiscovery() {
    }
}
